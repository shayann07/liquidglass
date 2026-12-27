package com.wexpa.liquidglass

import org.jetbrains.skia.ColorChannel
import org.jetbrains.skia.IRect
import org.jetbrains.skia.ImageFilter
import org.jetbrains.skia.Matrix33
import org.jetbrains.skia.RuntimeShaderBuilder
import org.jetbrains.skia.SamplingMode
import kotlin.math.ceil

/**
 * Keep the portable shader contract intact. The desktop filter needs a separate, transformed
 * input for the packed tone strip: Skiko's RuntimeShader overload assumes same-coordinate
 * sampling, so moving/clipping a nested panel can discard the strip before wideAt reads it.
 * Both production material shaders share this exact sampling block. Fail on contract drift.
 */
internal fun glassShaderWithWideInput(source: String): String {
    val declaration = "uniform shader content;"
    val packedSample = "float2 c = float2(q.x * uWideScale, uWideStrip + q.y * uWideScale);\n" +
        "    half4 s = content.eval(c);"
    for (part in listOf(declaration, packedSample)) {
        check(source.indexOf(part) >= 0 && source.indexOf(part) == source.lastIndexOf(part)) {
            "Glass wide-input shader contract changed"
        }
    }
    return source.replace(declaration, "$declaration\nuniform shader wideContent;\nuniform shader wholeLayer;")
        .replace(packedSample, "half4 s = wideContent.eval(q);")
}

/**
 * Caller owns the result; [input] remains borrowed. No readback or second blur is introduced.
 *
 * [blurred]: Skia keeps a wide blur at reduced size and scales it up while the material samples it. Where a panel is drawn
 * again into a small layer, as a card is behind the lens of a switch on it, that image ends within half a texel of the
 * layer's edge, and Skia then links the whole material a second time with a soft edge around the sample (#78: 10 s in the
 * first press). An identity transform with linear sampling asks for one more pixel of blur, as the strip's own transform does.
 *
 * [extent]: at least the longer side of the padded layer with its strip, in pixels; see [wholeLayerInput].
 */
internal fun glassWideInputFilter(
    builder: RuntimeShaderBuilder,
    strip: Float,
    scale: Float,
    input: ImageFilter?,
    blurred: Boolean = false,
    extent: Float = 0f,
): ImageFilter {
    if (blurred) {
        return ImageFilter.makeMatrixTransform(Matrix33.IDENTITY, SamplingMode.LINEAR, input).closing { margined ->
            glassWideInputFilter(builder, strip, scale, input, margined, extent)
        }
    }
    return glassWideInputFilter(builder, strip, scale, input, input, extent)
}

private fun glassWideInputFilter(
    builder: RuntimeShaderBuilder,
    strip: Float,
    scale: Float,
    input: ImageFilter?,
    content: ImageFilter?,
    extent: Float,
): ImageFilter {
    // Inverse mapping of the old lookup: sample(q * scale + (0, strip)). Declaring
    // both transforms here lets Skia map destination clips back to the storage rectangle.
    return ImageFilter.makeOffset(0f, -strip, input, null).closing { shifted ->
        ImageFilter.makeMatrixTransform(Matrix33.makeScale(1f / scale), SamplingMode.LINEAR, shifted).closing { wide ->
            wholeLayerInput(input, extent).closing { whole ->
                ImageFilter.makeRuntimeShader(builder, arrayOf("content", "wideContent", "wholeLayer"), arrayOf(content, wide, whole))
            }
        }
    }
}

/**
 * An input the shader never samples, which makes Skia record a panel's whole layer however the panel is clipped.
 *
 * Skia records only what the clip needs. A tab bar or segmented row is drawn again into the backdrop of its own selector,
 * so the recorded part changes width with every pixel the selector moves, and on the frame where it filled its texture
 * exactly Skia linked the whole material again: 4-9 s under a finger on the web (#78). A whole layer keeps one size, and
 * `offGrid` keeps that size off the texture's. A displacement asks for [extent] pixels on every side of what it draws,
 * and with nothing to displace by it moves the layer by as much. The crop to the panel's own layer leaves nothing of that copy:
 * it must return no picture, or Skia declares a texture for it and links a second program for frosted panels, which have none.
 *
 * A blurred panel ([blur] not null) samples the blur's image instead of the layer; its input here is empty as well, so both
 * use one program. A panel over [WHOLE_LAYER_LIMIT] is recorded as before, only where it shows: whole, it could be larger
 * than a GPU's largest texture and then not be drawn at all.
 */
private fun wholeLayerInput(blur: ImageFilter?, extent: Float): ImageFilter {
    // Cropped to a pixel no panel reaches, so it asks for nothing. An offset as far away would ask for a layer that reaches there,
    // which is too large to draw where the layer is saved without bounds.
    val nothing = ImageFilter.makeOffset(0f, 0f, null, IRect.makeLTRB(-1_000_001, -1_000_001, -1_000_000, -1_000_000))
    if (blur != null || extent <= 0f || extent > WHOLE_LAYER_LIMIT) return nothing
    val side = ceil(extent).toInt()
    return nothing.closing { ImageFilter.makeDisplacementMap(ColorChannel.R, ColorChannel.G, 2f * side, it, null, IRect.makeWH(side, side)) }
}

/** Authored: the texture side that WebGL 2 devices of today have at least, in pixels. */
internal const val WHOLE_LAYER_LIMIT = 4096f

/** False draws as before [keptToLayer], over all that the clip shows; the tests compare the two. */
internal var glassKeptToLayer = true

/**
 * This filter, drawing no further than the layer of a panel [width] x [height] with [pad] pixels round it. Takes over the receiver.
 *
 * A runtime shader may draw anywhere, so Skia ran it for all that the clip shows: the whole material over the whole window for every
 * button. It also asked whether the page's copy and its strip reach that far, and linked the material anew for each answer. The web demo's
 * first sheet, which draws the page's glass again into its own small layer, linked it four times, for 2 to 12 s each on a laptop. Inside
 * the layer both always do, wherever the clip is.
 *
 * [strip]: the page's strip is drawn four times its size, and its outermost texel fades out over half of that. The layer's edge lies
 * two pixels inside its own margin there, where no panel draws.
 */
internal fun ImageFilter.keptToLayer(width: Float, height: Float, pad: Float, strip: Boolean): ImageFilter {
    if (!glassKeptToLayer) return this
    val inset = if (strip) minOf(STRIP_EDGE, pad.toInt()) else 0
    val layer = IRect.makeLTRB(inset, inset, maxOf((width + 2f * pad).toInt() - inset, inset + 1), maxOf((height + 2f * pad).toInt() - inset, inset + 1))
    return closing { ImageFilter.makeOffset(0f, 0f, it, layer) }
}

/** Half a texel of the quarter-size strip in the layer's pixels, and one for Skia's rounding. */
private const val STRIP_EDGE = 3

/** `use` for Skia objects on every Skiko target: Wasm's Skia objects are not `AutoCloseable`. */
internal inline fun <T : org.jetbrains.skia.impl.Managed, R> T.closing(block: (T) -> R): R =
    try { block(this) } finally { close() }
