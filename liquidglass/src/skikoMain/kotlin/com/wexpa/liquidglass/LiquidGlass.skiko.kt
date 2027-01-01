package com.wexpa.liquidglass

import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.asSkiaBitmap
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import org.jetbrains.skia.FilterTileMode
import org.jetbrains.skia.ImageFilter
import org.jetbrains.skia.RuntimeEffect
import org.jetbrains.skia.RuntimeShaderBuilder

/**
 * The sampled distance field, read bilinearly. It is stored at half resolution on the premise that
 * bilinear sampling puts back what the halving takes out (GlassPathField.kt); Skia's default
 * sampling is nearest, which would read it in two-pixel steps at the rim.
 */
private fun pathFieldShader(bitmap: androidx.compose.ui.graphics.ImageBitmap): org.jetbrains.skia.Shader =
    org.jetbrains.skia.Image.makeFromBitmap(bitmap.asSkiaBitmap()).makeShader(
        FilterTileMode.CLAMP,
        FilterTileMode.CLAMP,
        org.jetbrains.skia.FilterMipmap(org.jetbrains.skia.FilterMode.LINEAR, org.jetbrains.skia.MipmapMode.NONE),
    )

actual object LiquidGlassSupport {
    /** Desktop renders through Skia, which runs SkSL everywhere. */
    actual val hasShaders: Boolean = true
    actual val hasBackdropBlur: Boolean = true
}

internal actual val glassLayerGrid: Int = 0

/**
 * Skia adds a transparent pixel on each side of a filtered layer and rounds its texture up to a power of two, or halfway
 * to the next one above 1024. Read off the first presses of the web demo (#78): a 58 px lens with its 2 px pads made a
 * layer of 62, filled a 64 px texture and linked the material again.
 */
internal actual fun glassSideFillsTexture(side: Int): Boolean {
    val texture = side + 2
    val power = texture.takeHighestOneBit()
    return texture >= 16 && (texture == power || power >= 1024 && texture == power + power / 2)
}

internal actual val glassHasRestingProgram: Boolean = false

internal actual val supportsGlassEndpointInputs: Boolean = true

/**
 * One opaque pixel, so the `field` child is always bound even when nothing samples it. Premultiplied,
 * like the real field (GlassPathField.skiko.kt): children of the same alpha type let Skia reuse one
 * compiled glass program whether or not a field is bound (#78).
 */
private val placeholderFieldShader: org.jetbrains.skia.Shader by lazy {
    org.jetbrains.skia.Image.makeRaster(
        org.jetbrains.skia.ImageInfo(
            1,
            1,
            org.jetbrains.skia.ColorType.RGBA_8888,
            org.jetbrains.skia.ColorAlphaType.PREMUL,
        ),
        byteArrayOf(0, 0, 0, -1),
        4,
    ).makeShader(FilterTileMode.CLAMP, FilterTileMode.CLAMP)
}

/**
 * The uniforms only a selector sets: its body, the endpoint it is composited to and the tint footprint under
 * it. The bodiless program declares them as constants, taken from the list Android's resting program uses. Lazy: that
 * list's file loads this one while it is itself still loading, when it is the first of the library to be touched
 * (`GlassClassLoadTest`).
 */
internal val GLASS_BODY_CONSTANTS: List<GlassShaderConstant> by lazy {
    setOf("uBodyKind", "uBody", "uBodyY", "uEndpointAlpha", "uTintMaskX", "uTintMaskY").let { names ->
        GLASS_RESTING_CONSTANTS.filter { it.name in names }.also { check(it.size == names.size) { "Glass body uniforms changed" } }
    }
}

private val GLASS_BODY_CONSTANT_NAMES: Set<String> by lazy { GLASS_BODY_CONSTANTS.mapTo(HashSet()) { it.name } }

/**
 * [GLASS_SHADER_SOURCE] for glass without a body (#78): every panel, bar, button and loupe. Direct3D links it in
 * about half the time of the full text. Generated, so the two cannot drift; `GlassBodilessProgramTest` holds them to equal pixels.
 */
internal val GLASS_BODILESS_SHADER_SOURCE: String by lazy { glassShaderWithConstants(GLASS_SHADER_SOURCE, GLASS_BODY_CONSTANTS) }

/**
 * Whether [uniforms] draw with the bodiless program. A selector composites to the endpoint from its first frame
 * and no other surface ever has a body or an endpoint, so nothing a press, a fuse, a held lens, a custom shape or an accessibility mode moves changes the answer: a
 * second link in the middle of a gesture would freeze a web page for seconds.
 */
internal fun glassIsBodiless(uniforms: GlassUniforms): Boolean = GLASS_BODY_CONSTANTS.all { it.isConstant(uniforms) }

private val runtimeEffect: RuntimeEffect? by lazy {
    runCatching { RuntimeEffect.makeForShader(GLASS_SHADER_SOURCE) }.getOrNull()
}

private val bodilessRuntimeEffect: RuntimeEffect? by lazy {
    runCatching { RuntimeEffect.makeForShader(GLASS_BODILESS_SHADER_SOURCE) }.getOrNull()
}

private val lensRuntimeEffect: RuntimeEffect? by lazy {
    runCatching { RuntimeEffect.makeForShader(GLASS_LENS_SHADER_SOURCE) }.getOrNull()
}

private val wideRuntimeEffect: RuntimeEffect by lazy {
    RuntimeEffect.makeForShader(glassShaderWithWideInput(GLASS_SHADER_SOURCE))
}

private val wideBodilessRuntimeEffect: RuntimeEffect by lazy {
    RuntimeEffect.makeForShader(glassShaderWithWideInput(GLASS_BODILESS_SHADER_SOURCE))
}

/**
 * Sets a program's uniforms by name, leaving out the names that program declares as constants
 * ([GLASS_RESTING_CONSTANT_NAMES] for the resting program, the body's for the bodiless one): Skia rejects a name the effect does not declare.
 */
private class GlassProgramUniforms(private val builder: RuntimeShaderBuilder, private val constants: Set<String>) {
    fun uniform(name: String, a: Float) { if (name !in constants) builder.uniform(name, a) }
    fun uniform(name: String, a: Float, b: Float) { if (name !in constants) builder.uniform(name, a, b) }
    fun uniform(name: String, a: Float, b: Float, c: Float) { if (name !in constants) builder.uniform(name, a, b, c) }
    fun uniform(name: String, a: Float, b: Float, c: Float, d: Float) { if (name !in constants) builder.uniform(name, a, b, c, d) }
    fun child(name: String, shader: org.jetbrains.skia.Shader) = builder.child(name, shader)
}

/**
 * [GlassProgram.Resting] is Android's choice and is not used here. The web links each distinct program for seconds (#78),
 * and resting glass shares its program with bars that fuse, so the resting program would be one more link, not a cheaper
 * one. What splits the panels without adding a link is whether they have a body. A clear lens is worth a further link: its
 * program is small, and without one a switch's lens linked a whole material under the finger that first held it.
 */
internal actual fun createGlassRenderEffect(
    uniforms: GlassUniforms,
    program: GlassProgram,
): androidx.compose.ui.graphics.RenderEffect? =
    glassMaterialFilter(uniforms, bodiless = glassIsBodiless(uniforms), lens = program == GlassProgram.Lens)?.asComposeRenderEffect()

/** The material's filter with the program named by [bodiless] or [lens]; the tests draw one panel with both. Caller owns the filter. */
internal fun glassMaterialFilter(uniforms: GlassUniforms, bodiless: Boolean, lens: Boolean = false): ImageFilter? {
    val useWideInput = uniforms.wideStrip >= 1f && uniforms.wideScale > 0f
    val effect = when {
        lens -> lensRuntimeEffect
        useWideInput -> if (bodiless) wideBodilessRuntimeEffect else wideRuntimeEffect
        else -> if (bodiless) bodilessRuntimeEffect else runtimeEffect
    } ?: return null
    if (uniforms.width <= 0f || uniforms.height <= 0f) return null
    val builder = glassShaderBuilder(effect, uniforms, useWideInput, when {
        lens -> GLASS_LENS_CONSTANT_NAMES
        bodiless -> GLASS_BODY_CONSTANT_NAMES
        else -> emptySet()
    })

    // See the Android actual: only backdropBlur pre-blurs; the interior blur lives in the
    // shader so the rim keeps its detail. Skia's blur takes a sigma directly, so a named sigma
    // is passed as is and a legacy radius is passed as the radius it always was.
    val sigma = if (uniforms.backdropSigma > 0f) uniforms.backdropSigma else uniforms.backdropBlur
    val prepared = if (sigma > 0f) {
        ImageFilter.makeBlur(sigma, sigma, FilterTileMode.CLAMP)
    } else {
        null
    }
    if (useWideInput) return glassWideInputFilter(builder, uniforms.wideStrip, uniforms.wideScale, prepared, blurred = prepared != null,
        extent = glassLayerExtent(uniforms.width, uniforms.pad, uniforms.wideStrip, uniforms.wideScale))
        .keptToLayer(uniforms.width, uniforms.height, uniforms.pad, strip = prepared == null)
    return ImageFilter.makeRuntimeShader(runtimeShaderBuilder = builder, shaderName = "content", input = prepared)
        .keptToLayer(uniforms.width, uniforms.height, uniforms.pad, strip = false)
}

/** No less than either side of the layer a panel is recorded in, with its margin and the strip below it. */
private fun glassLayerExtent(width: Float, pad: Float, strip: Float, scale: Float): Float =
    maxOf(width + 2f * pad, strip * (1f + scale)) + 8f

/**
 * [effect] with every uniform of the material set from [uniforms], except the names in [constants], which that
 * program declares as constants. `content` is left for the caller to bind.
 */
internal fun glassShaderBuilder(
    effect: RuntimeEffect,
    uniforms: GlassUniforms,
    wideInput: Boolean,
    constants: Set<String> = emptySet(),
): RuntimeShaderBuilder {
    val shader = RuntimeShaderBuilder(effect)
    val builder = GlassProgramUniforms(shader, constants)
    if (wideInput) builder.child("wideContent", placeholderFieldShader)
    builder.uniform("uSize", uniforms.width, uniforms.height)
    builder.uniform(
        "uRadii",
        uniforms.radii.getOrElse(0) { 0f },
        uniforms.radii.getOrElse(1) { 0f },
        uniforms.radii.getOrElse(2) { 0f },
        uniforms.radii.getOrElse(3) { 0f },
    )
    builder.uniform(
        "uFuse",
        uniforms.fuse.getOrElse(0) { 0f },
        uniforms.fuse.getOrElse(1) { 0f },
        uniforms.fuse.getOrElse(2) { 0f },
        uniforms.fuse.getOrElse(3) { 0f },
    )
    builder.uniform("uFuseShape", uniforms.fuseRadius, uniforms.fuseWidth)
    builder.uniform("uLayer", uniforms.layerScale, uniforms.fuseAnchored)
    builder.uniform("uRefractBand", uniforms.refractBand)
    builder.uniform("uBandBottom", uniforms.bandBottom)
    builder.uniform("uAberration", uniforms.aberration)
    builder.uniform("uIor", uniforms.ior)
    builder.uniform("uBevelPower", uniforms.bevelPower)
    builder.uniform("uCornerPower", uniforms.cornerPower)
    builder.uniform("uShapeKind", uniforms.shapeKind)
    builder.uniform("uFieldRange", uniforms.fieldRange)
    builder.uniform("uFieldScale", uniforms.fieldScale)
    // See the Android actual: the child must be bound even when unread.
    builder.child("field", uniforms.field?.let(::pathFieldShader) ?: placeholderFieldShader)
    builder.uniform("uTouch", uniforms.touchX, uniforms.touchY)
    builder.uniform("uTouchAmt", uniforms.touchAmount)
    builder.uniform("uPressGrade", uniforms.pressGrade)
    builder.uniform("uPressWhite", uniforms.pressWhite)
    builder.uniform("uMaterialize", uniforms.materialize)
    builder.uniform("uFrost", uniforms.frost)
    builder.uniform("uContrast", uniforms.contrast)
    builder.uniform("uContrastSolid", uniforms.contrastSolid[0], uniforms.contrastSolid[1], uniforms.contrastSolid[2], uniforms.contrastSolid[3])
    builder.uniform("uMirror", uniforms.mirror)
    builder.uniform("uFresnel", uniforms.fresnel)
    builder.uniform("uHiChroma", uniforms.highlightChroma)
    builder.uniform("uLegibility", uniforms.legibility)
    builder.uniform("uBlur", uniforms.blurRadius)
    builder.uniform(
        "uBase",
        uniforms.background.red,
        uniforms.background.green,
        uniforms.background.blue,
    )
    builder.uniform(
        "uBackdrop",
        uniforms.backdrop[0],
        uniforms.backdrop[1],
        uniforms.backdrop[2],
        uniforms.backdrop[3],
    )
    builder.uniform("uPad", uniforms.pad)
    builder.uniform("uDebugCoverage", uniforms.debugCoverage)
    builder.uniform("uScale", uniforms.scale)
    builder.uniform("uFlip", uniforms.flip)
    builder.uniform("uRefractDepth", uniforms.refractDepth)
    builder.uniform("uBevel", uniforms.bevel)
    builder.uniform("uLight", uniforms.lightX, uniforms.lightY)
    builder.uniform("uSpecular", uniforms.specular)
    builder.uniform("uSpecularPow", uniforms.specularPower)
    builder.uniform("uCounterLight", uniforms.counterLight)
    builder.uniform("uEdgeShadow", uniforms.edgeShadow)
    builder.uniform("uCapEdgeShadow", uniforms.capEdgeShadow)
    builder.uniform("uTopShade", uniforms.topShade, uniforms.topShadeReach)
    builder.uniform("uFingerLight", uniforms.fingerLight, uniforms.fingerLightReach)
    builder.uniform("uOuterContour", uniforms.outerContour, uniforms.outerContourFloor)
    builder.uniform("uRimSoft", uniforms.rimSoft)
    builder.uniform("uTintAbsorb", uniforms.tintAbsorb)
    builder.uniform("uTintMaskX", uniforms.tintMaskX[0], uniforms.tintMaskX[1], uniforms.tintMaskX[2], uniforms.tintMaskX[3])
    builder.uniform("uTintMaskY", uniforms.tintMaskY[0], uniforms.tintMaskY[1], uniforms.tintMaskY[2], uniforms.tintMaskY[3])
    builder.uniform("uEdgeLight", uniforms.edgeLight)
    builder.uniform("uBevelPeak", uniforms.bevelPeak)
    builder.uniform(
        "uTint",
        uniforms.tint.red,
        uniforms.tint.green,
        uniforms.tint.blue,
        uniforms.tint.alpha,
    )
    builder.uniform("uInnerShadow", uniforms.innerShadow)
    builder.uniform("uAdaptive", uniforms.adaptivity)
    builder.uniform("uProfile", uniforms.profile)
    builder.uniform("uFormation", uniforms.formation)
    builder.uniform("uFoldCorners", uniforms.foldCorners)
    builder.uniform("uRimMirror", uniforms.rimMirror)
    builder.uniform("uRimMirrorGain", uniforms.rimMirrorGain)
    builder.uniform("uHeldLens", uniforms.heldLens)
    builder.uniform("uHeldMagnification", uniforms.heldMagnification)
    builder.uniform("uHeldGlow", uniforms.heldGlow)
    builder.uniform("uHeldGlowReach", uniforms.heldGlowReach)
    builder.uniform("uHeldEdgeRecovery", uniforms.heldEdgeRecovery)
    builder.uniform("uHeldEdgeTone", uniforms.heldEdgeTone)
    builder.uniform("uHeldFree", uniforms.heldFree[0], uniforms.heldFree[1], uniforms.heldFree[2], uniforms.heldFree[3])
    builder.uniform("uHeldGlowFloor", uniforms.heldGlowFloor)
    builder.uniform("uSoftDetail", uniforms.softDetail)
    builder.uniform("uDetailLift", uniforms.detailLift)
    builder.uniform("uToneCurve", uniforms.toneCurve)
    builder.uniform("uDetailCross", uniforms.detailCross)
    builder.uniform("uChromaGain", uniforms.chroma[0], uniforms.chroma[1], uniforms.chroma[2])
    builder.uniform("uChromaSlope", uniforms.chroma[3], uniforms.chroma[4], uniforms.chroma[5])
    builder.uniform("uChromaWeight", uniforms.chroma[6])
    builder.uniform("uRestMap", uniforms.restMap)
    builder.uniform(
        "uBody",
        uniforms.body.getOrElse(0) { 0f },
        uniforms.body.getOrElse(1) { 0f },
        uniforms.body.getOrElse(2) { 0f },
        uniforms.body.getOrElse(3) { 0f },
    )
    builder.uniform("uBodyY", uniforms.bodyY)
    builder.uniform("uBodyKind", uniforms.bodyKind)
    builder.uniform("uPoseA", uniforms.poseA[0], uniforms.poseA[1], uniforms.poseA[2], uniforms.poseA[3])
    builder.uniform("uPoseAInv", uniforms.poseAInv[0], uniforms.poseAInv[1], uniforms.poseAInv[2], uniforms.poseAInv[3])
    builder.uniform("uPoseC", uniforms.poseC[0], uniforms.poseC[1], uniforms.poseC[2], uniforms.poseC[3])
    builder.uniform("uPoseD", uniforms.poseD[0], uniforms.poseD[1], uniforms.poseD[2], uniforms.poseD[3])
    builder.uniform("uPoseE", uniforms.poseE[0], uniforms.poseE[1], uniforms.poseE[2], uniforms.poseE[3])
    builder.uniform("uEndpointAlpha", uniforms.endpointAlpha)
    builder.uniform("uEdgeFold", uniforms.edgeFold)
    builder.uniform("uWideStrip", uniforms.wideStrip)
    builder.uniform("uWideScale", uniforms.wideScale)
    builder.uniform("uFineShare", uniforms.fineShare)
    builder.uniform("uWideKernel", uniforms.wideKernel)
    builder.uniform("uLift", uniforms.tintLift)
    builder.uniform("uLiftAdapt", uniforms.liftAdapt)
    return shader
}

internal actual fun platformBlurRadiusForSigma(sigma: Float): Float = sigma

internal actual fun createWideKernelEffect(sigmaPx: Float): androidx.compose.ui.graphics.RenderEffect? =
    ImageFilter.makeBlur(sigmaPx, sigmaPx, FilterTileMode.CLAMP).asComposeRenderEffect()

private val contentEffect: RuntimeEffect? by lazy {
    runCatching { RuntimeEffect.makeForShader(GLASS_CONTENT_SHADER_SOURCE) }.getOrNull()
}

internal actual fun createGlassContentRenderEffect(
    uniforms: GlassUniforms,
): androidx.compose.ui.graphics.RenderEffect? {
    val effect = contentEffect ?: return null
    if (uniforms.width <= 0f || uniforms.height <= 0f) return null

    val builder = RuntimeShaderBuilder(effect)
    builder.uniform("uSize", uniforms.width, uniforms.height)
    builder.uniform("uPad", uniforms.pad)
    builder.uniform("uCrop", uniforms.cropX, uniforms.cropY)
    builder.uniform(
        "uRadii",
        uniforms.radii.getOrElse(0) { 0f },
        uniforms.radii.getOrElse(1) { 0f },
        uniforms.radii.getOrElse(2) { 0f },
        uniforms.radii.getOrElse(3) { 0f },
    )
    builder.uniform("uCornerPower", uniforms.cornerPower)
    builder.uniform("uShapeKind", uniforms.shapeKind)
    builder.uniform("uFieldRange", uniforms.fieldRange)
    builder.uniform("uFieldScale", uniforms.fieldScale)
    builder.child("field", uniforms.field?.let(::pathFieldShader) ?: placeholderFieldShader)
    builder.uniform(
        "uFuse",
        uniforms.fuse.getOrElse(0) { 0f },
        uniforms.fuse.getOrElse(1) { 0f },
        uniforms.fuse.getOrElse(2) { 0f },
        uniforms.fuse.getOrElse(3) { 0f },
    )
    builder.uniform("uFuseShape", uniforms.fuseRadius, uniforms.fuseWidth)
    builder.uniform("uRefractBand", uniforms.refractBand)
    builder.uniform("uBandBottom", uniforms.bandBottom)
    builder.uniform("uRefractDepth", uniforms.refractDepth)
    builder.uniform("uIor", uniforms.ior)
    builder.uniform("uBevelPower", uniforms.bevelPower)
    builder.uniform("uAberration", uniforms.aberration)
    builder.uniform("uScale", uniforms.scale)
    builder.uniform("uMaterialize", uniforms.materialize)
    builder.uniform("uTouch", uniforms.touchX, uniforms.touchY)
    builder.uniform("uTouchAmt", uniforms.touchAmount)
    builder.uniform("uProfile", uniforms.profile)
    builder.uniform("uFormation", uniforms.formation)
    builder.uniform("uFoldCorners", uniforms.contentFoldCorners)
    builder.uniform("uRimMirror", uniforms.rimMirror)
    builder.uniform("uRimMirrorGain", uniforms.rimMirrorGain)
    builder.uniform("uHeldLens", uniforms.heldLens)
    builder.uniform("uHeldMagnification", uniforms.heldMagnification)
    builder.uniform("uRestMap", uniforms.restMap)
    builder.uniform(
        "uBody",
        uniforms.body.getOrElse(0) { 0f },
        uniforms.body.getOrElse(1) { 0f },
        uniforms.body.getOrElse(2) { 0f },
        uniforms.body.getOrElse(3) { 0f },
    )
    builder.uniform("uBodyY", uniforms.bodyY)
    builder.uniform("uBodyKind", uniforms.bodyKind)
    builder.uniform("uPoseA", uniforms.poseA[0], uniforms.poseA[1], uniforms.poseA[2], uniforms.poseA[3])
    builder.uniform("uPoseAInv", uniforms.poseAInv[0], uniforms.poseAInv[1], uniforms.poseAInv[2], uniforms.poseAInv[3])
    builder.uniform("uPoseC", uniforms.poseC[0], uniforms.poseC[1], uniforms.poseC[2], uniforms.poseC[3])
    builder.uniform("uPoseD", uniforms.poseD[0], uniforms.poseD[1], uniforms.poseD[2], uniforms.poseD[3])
    builder.uniform("uPoseE", uniforms.poseE[0], uniforms.poseE[1], uniforms.poseE[2], uniforms.poseE[3])
    builder.uniform("uEndpointAlpha", uniforms.endpointAlpha)
    builder.uniform("uEdgeFold", uniforms.edgeFold)
    builder.uniform("uInkSplit", uniforms.inkSplit)
    builder.uniform("uHeldInk", uniforms.heldInk)
    return ImageFilter.makeRuntimeShader(
        runtimeShaderBuilder = builder,
        shaderName = "content",
        input = null,
    ).keptToLayer(uniforms.width, uniforms.height, uniforms.pad, strip = false).asComposeRenderEffect()
}

private val endpointEffect: RuntimeEffect? by lazy {
    runCatching { RuntimeEffect.makeForShader(GLASS_ENDPOINT_SHADER_SOURCE) }.getOrNull()
}

internal actual fun createGlassEndpointRenderEffect(
    uniforms: GlassUniforms,
): androidx.compose.ui.graphics.RenderEffect? {
    val effect = endpointEffect ?: return null
    if (uniforms.width <= 0f || uniforms.height <= 0f) return null

    val builder = RuntimeShaderBuilder(effect)
    builder.uniform("uContour", uniforms.outerContour, uniforms.outerContourFloor, uniforms.lightX, uniforms.lightY)
    builder.uniform("uSize", uniforms.width, uniforms.height)
    builder.uniform("uPad", uniforms.pad)
    builder.uniform("uCrop", uniforms.cropX, uniforms.cropY)
    builder.uniform("uInkStrip", uniforms.inkStrip)
    builder.child("ink", placeholderFieldShader)
    builder.uniform(
        "uRadii",
        uniforms.radii.getOrElse(0) { 0f },
        uniforms.radii.getOrElse(1) { 0f },
        uniforms.radii.getOrElse(2) { 0f },
        uniforms.radii.getOrElse(3) { 0f },
    )
    builder.uniform(
        "uFuse",
        uniforms.fuse.getOrElse(0) { 0f },
        uniforms.fuse.getOrElse(1) { 0f },
        uniforms.fuse.getOrElse(2) { 0f },
        uniforms.fuse.getOrElse(3) { 0f },
    )
    builder.uniform("uFuseShape", uniforms.fuseRadius, uniforms.fuseWidth)
    builder.uniform("uLayer", uniforms.layerScale, uniforms.fuseAnchored)
    builder.uniform("uCornerPower", uniforms.cornerPower)
    builder.uniform("uShapeKind", uniforms.shapeKind)
    builder.uniform("uFieldRange", uniforms.fieldRange)
    builder.uniform("uFieldScale", uniforms.fieldScale)
    builder.child("field", uniforms.field?.let(::pathFieldShader) ?: placeholderFieldShader)
    builder.uniform(
        "uBody",
        uniforms.body.getOrElse(0) { 0f },
        uniforms.body.getOrElse(1) { 0f },
        uniforms.body.getOrElse(2) { 0f },
        uniforms.body.getOrElse(3) { 0f },
    )
    builder.uniform("uBodyY", uniforms.bodyY)
    builder.uniform("uBodyKind", uniforms.bodyKind)
    builder.uniform("uPoseA", uniforms.poseA[0], uniforms.poseA[1], uniforms.poseA[2], uniforms.poseA[3])
    builder.uniform("uPoseAInv", uniforms.poseAInv[0], uniforms.poseAInv[1], uniforms.poseAInv[2], uniforms.poseAInv[3])
    builder.uniform("uPoseC", uniforms.poseC[0], uniforms.poseC[1], uniforms.poseC[2], uniforms.poseC[3])
    builder.uniform("uPoseD", uniforms.poseD[0], uniforms.poseD[1], uniforms.poseD[2], uniforms.poseD[3])
    builder.uniform("uPoseE", uniforms.poseE[0], uniforms.poseE[1], uniforms.poseE[2], uniforms.poseE[3])
    return glassEndpointInputFilter(builder, uniforms.inkStrip)
        .keptToLayer(uniforms.width, uniforms.height, uniforms.pad, strip = false).asComposeRenderEffect()
}

/** Shared by the actual render effect and the clipped-surface regression. Caller owns the filter. */
internal fun glassEndpointInputFilter(builder: RuntimeShaderBuilder, inkStrip: Float): ImageFilter {
    if (inkStrip > 0f) {
        // RuntimeShader's zero-radius overload only promises same-coordinate sampling.
        // Declare the ink translation in the filter graph, where Skia can propagate bounds.
        // Sampling the strip with a shader offset drops offscreen ink on the native GPU.
        return ImageFilter.makeOffset(0f, -inkStrip, null, null).closing { shiftedInk ->
            ImageFilter.makeRuntimeShader(builder, arrayOf("endpoint", "ink"), arrayOf(null, shiftedInk))
        }
    }
    return ImageFilter.makeRuntimeShader(builder, "endpoint", null)
}

internal actual fun Shape.cornerRadiiPx(
    size: Size,
    layoutDirection: LayoutDirection,
    density: Density,
): FloatArray = when (val outline = createOutline(size, layoutDirection, density)) {
    is Outline.Rounded -> outline.roundRect.toRadii()
    is Outline.Rectangle -> FloatArray(4)
    is Outline.Generic -> FloatArray(4)
}

private fun RoundRect.toRadii(): FloatArray = floatArrayOf(
    topLeftCornerRadius.x,
    topRightCornerRadius.x,
    bottomRightCornerRadius.x,
    bottomLeftCornerRadius.x,
)

private val containerEffect: RuntimeEffect? by lazy {
    runCatching { RuntimeEffect.makeForShader(GLASS_CONTAINER_SHADER_SOURCE) }.getOrNull()
}

private val wideContainerEffect: RuntimeEffect by lazy {
    RuntimeEffect.makeForShader(glassShaderWithWideInput(GLASS_CONTAINER_SHADER_SOURCE))
}

internal actual fun createGlassContainerRenderEffect(
    uniforms: GlassContainerUniforms,
): androidx.compose.ui.graphics.RenderEffect? {
    val useWideInput = uniforms.wideStrip >= 1f && uniforms.wideScale > 0f
    val effect = (if (useWideInput) wideContainerEffect else containerEffect) ?: return null
    if (uniforms.width <= 0f || uniforms.height <= 0f) return null

    val builder = RuntimeShaderBuilder(effect)
    if (useWideInput) builder.child("wideContent", placeholderFieldShader)
    builder.uniform("uSize", uniforms.width, uniforms.height)
    builder.uniform("uRect", uniforms.rects)
    builder.uniform("uRadius", uniforms.radii)
    builder.uniform("uCount", uniforms.count)
    builder.uniform("uMerge", uniforms.merge)
    builder.uniform("uIor", uniforms.ior)
    builder.uniform("uBevelPower", uniforms.bevelPower)
    builder.uniform("uFresnel", uniforms.fresnel)
    builder.uniform("uHiChroma", uniforms.highlightChroma)
    builder.uniform("uPad", uniforms.pad)
    builder.uniform("uAberration", uniforms.aberration)
    builder.uniform("uBlur", uniforms.blurRadius)
    builder.uniform(
        "uBase",
        uniforms.background.red,
        uniforms.background.green,
        uniforms.background.blue,
    )
    builder.uniform(
        "uBackdrop",
        uniforms.backdrop[0],
        uniforms.backdrop[1],
        uniforms.backdrop[2],
        uniforms.backdrop[3],
    )
    builder.uniform("uRefractBand", uniforms.refractBand)
    builder.uniform("uRefractDepth", uniforms.refractDepth)
    builder.uniform("uBevel", uniforms.bevel)
    builder.uniform("uLight", uniforms.lightX, uniforms.lightY)
    builder.uniform("uSpecular", uniforms.specular)
    builder.uniform("uSpecularPow", uniforms.specularPower)
    builder.uniform("uCounterLight", uniforms.counterLight)
    builder.uniform("uEdgeShadow", uniforms.edgeShadow)
    builder.uniform("uOuterContour", uniforms.outerContour, uniforms.outerContourFloor)
    builder.uniform("uRimSoft", uniforms.rimSoft)
    builder.uniform("uTintAbsorb", uniforms.tintAbsorb)
    builder.uniform("uLegibility", uniforms.legibility)
    builder.uniform("uSoftDetail", uniforms.softDetail)
    builder.uniform("uEdgeLight", uniforms.edgeLight)
    builder.uniform("uBevelPeak", uniforms.bevelPeak)
    builder.uniform(
        "uTint",
        uniforms.tint.red,
        uniforms.tint.green,
        uniforms.tint.blue,
        uniforms.tint.alpha,
    )
    builder.uniform("uInnerShadow", uniforms.innerShadow)
    builder.uniform("uAdaptive", uniforms.adaptivity)
    builder.uniform("uProfile", uniforms.profile)
    builder.uniform("uFormation", 0f)
    builder.uniform("uHeldLens", 0f)
    builder.uniform("uRestMap", uniforms.restMap)
    builder.uniform("uWideStrip", uniforms.wideStrip)
    builder.uniform("uWideScale", uniforms.wideScale)
    builder.uniform("uFineShare", uniforms.fineShare)
    builder.uniform("uDetailLift", uniforms.detailLift)
    builder.uniform("uToneCurve", uniforms.toneCurve)
    builder.uniform("uDetailCross", uniforms.detailCross)
    builder.uniform("uWideKernel", uniforms.wideKernel)
    builder.uniform("uLift", uniforms.tintLift)
    builder.uniform("uLiftAdapt", uniforms.liftAdapt)
    builder.uniform("uChromaGain", uniforms.chroma[0], uniforms.chroma[1], uniforms.chroma[2])
    builder.uniform("uChromaSlope", uniforms.chroma[3], uniforms.chroma[4], uniforms.chroma[5])
    builder.uniform("uChromaWeight", uniforms.chroma[6])
    builder.uniform("uContrast", uniforms.contrast)
    builder.uniform("uContrastSolid", uniforms.contrastSolid[0], uniforms.contrastSolid[1], uniforms.contrastSolid[2], uniforms.contrastSolid[3])

    // See the Android actual: only backdropBlur pre-blurs; the interior blur lives in the
    // shader so the rim keeps its detail.
    val sigma = if (uniforms.backdropSigma > 0f) uniforms.backdropSigma else uniforms.backdropBlur
    val prepared = if (sigma > 0f) {
        ImageFilter.makeBlur(sigma, sigma, FilterTileMode.CLAMP)
    } else {
        null
    }
    if (useWideInput) {
        return glassWideInputFilter(builder, uniforms.wideStrip, uniforms.wideScale, prepared,
            extent = glassLayerExtent(uniforms.width, uniforms.pad, uniforms.wideStrip, uniforms.wideScale))
            .keptToLayer(uniforms.width, uniforms.height, uniforms.pad, strip = prepared == null).asComposeRenderEffect()
    }
    return ImageFilter.makeRuntimeShader(
        runtimeShaderBuilder = builder,
        shaderName = "content",
        input = prepared,
    ).keptToLayer(uniforms.width, uniforms.height, uniforms.pad, strip = false).asComposeRenderEffect()
}
