package com.wexpa.liquidglass

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.inset
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.isSpecified

/** One panel taking part in a container's merged field. */
@Stable
internal class GlassMember internal constructor() : GlassPlaced {
    override var placed: Boolean by mutableStateOf(false)
    internal var bounds: Rect by mutableStateOf(Rect.Zero)
    internal var radius: Float by mutableStateOf(0f)
    internal var shape: Shape by mutableStateOf(CapsuleShape)
    /** Set by [glassEffectID]: while it runs, the member is drawn at the morph's bounds. */
    internal var morph: GlassMorphHandle? = null

    /** The bounds to draw in the container's coordinates, [container] being where it is in the root. */
    internal fun drawn(container: Offset): Rect = morph?.tracker?.shown?.translate(-container) ?: bounds
}

/** Marks children that should be fused into the container's single body of glass. */
internal interface LiquidGlassContainerScope {
    /** Registers this element's bounds with the container. It draws no material of its own. */
    fun Modifier.glassMember(shape: Shape, morph: GlassMorphHandle? = null): Modifier
}

/**
 * Renders several panels as one body of glass.
 *
 * Members inside this container do not each get their own material. Their shapes are combined
 * into a single distance field with a smooth minimum, so panels that come within
 * [mergeDistance] of each other grow a neck and fuse, then separate again as they move apart.
 * The merge is geometry, not an animation, so it behaves correctly at any speed — which is
 * what makes it read as liquid rather than as two rectangles cross-fading.
 *
 * Requires the shader path; see [LiquidGlassSupport.hasShaders]. Without it each member is painted
 * as its own plain surface, which does not fuse.
 */
@Composable
internal fun LiquidGlassContainer(
    state: LiquidGlassState,
    modifier: Modifier = Modifier,
    style: GlassStyle = DefaultGlassStyle,
    light: GlassLight = GlassLight.Default,
    mergeDistance: Dp = 24.dp,
    content: @Composable LiquidGlassContainerScope.() -> Unit,
) {
    val members = remember { mutableStateListOf<GlassMember>() }
    val glassLayer = rememberGraphicsLayer()
    // The wide tone kernel's strip; see Modifier.liquidGlass.
    val wideLayer = rememberGraphicsLayer()
    // The page under the members, frosted; see Modifier.liquidGlass.
    val frostLayer = rememberGraphicsLayer()
    val effects = remember { GlassEffectCache() }
    var coordinates by remember { mutableStateOf<LayoutCoordinates?>(null) }
    val themeDark = LocalGlassDefaults.current.dark

    GlassAfterThePage()
    val standIn = GlassStandInSettings(LocalGlassDefaults.current.dark, state.frost, state.contrast)
    // Without a theme there is never a backdrop. Under one, a frame without it is only the first.
    val noBackdrop = LocalGlassRegion.current == null

    val scope = remember(members) {
        object : LiquidGlassContainerScope {
            override fun Modifier.glassMember(shape: Shape, morph: GlassMorphHandle?): Modifier = composed {
                val member = remember { GlassMember().also { members += it } }
                member.morph = morph
                member.shape = shape
                // A member that leaves composition takes its body with it; otherwise its last
                // bounds stay fused into the container and every re-entry adds another slot.
                DisposableEffect(member) { onDispose { members -= member } }
                // Captured in composition: onGloballyPositioned runs outside any of them.
                val density = LocalDensity.current
                val direction = LocalLayoutDirection.current
                tracksPlacement(member).onGloballyPositioned { coords ->
                    val container = coordinates
                    val topLeft = if (container != null && container.isAttached && coords.isAttached) {
                        container.localPositionOf(coords, Offset.Zero)
                    } else {
                        Offset.Zero
                    }
                    val size = Size(coords.size.width.toFloat(), coords.size.height.toFloat())
                    member.bounds = Rect(topLeft, size)
                    member.radius = shape.glassRadii(size, direction, density)
                        .firstOrNull() ?: 0f
                }
            }
        }
    }

    Box(
        modifier = modifier
            .onGloballyPositioned { coordinates = it }
            .drawWithContent {
                val source = state.layer
                val origin = coordinates?.takeIf { it.isAttached }?.positionInRoot() ?: Offset.Zero
                val active = members.filter { it.placed && !it.bounds.isEmpty }.map { m -> m.drawn(origin) to m.radius }

                val delta = panelOffsetInSource(state.sourceCoordinates, coordinates)

                // Solid under Reduce Transparency at full ([glassIsSolid]): each member is painted on its own below, and nothing joins.
                if (source != null && delta != null &&
                    glassDrawsWithShaders && active.isNotEmpty() && !glassIsSolid(style, state.frost)
                ) {
                    glassHasDrawn = true
                    // Whole layer pixels, as recordPad gives a single panel: the layer is sized
                    // with the integer pad, so a fractional one would leave the translate, uPad
                    // and the sample bounds reaching past the recording on the right and bottom.
                    val pad = kotlin.math.ceil(style.padPx(this))
                    val bounds = sampleBounds(pad, delta, size, state.sourceSize)
                    if (!hasSampleRegion(bounds)) {
                        drawContent()
                        return@drawWithContent
                    }
                    val padPx = pad.toInt()
                    val paddedSize = IntSize(
                        (size.width.toInt() + padPx * 2).coerceAtLeast(1),
                        (size.height.toInt() + padPx * 2).coerceAtLeast(1),
                    )
                    val wideKernelPx = if (style.wideKernel.isSpecified) style.wideKernel.toPx() else 0f
                    val useWide = style.profile != GlassProfile.Legacy && wideKernelPx >= 1f
                    val wideScale = 0.25f
                    val stripSize = if (useWide) {
                        IntSize(
                            kotlin.math.ceil(paddedSize.width * wideScale).toInt().coerceAtLeast(1),
                            kotlin.math.ceil(paddedSize.height * wideScale).toInt().coerceAtLeast(1),
                        )
                    } else {
                        IntSize.Zero
                    }
                    // The frost is baked into the recording of the page, as a single panel's is (#262).
                    val frostSigmaPx = if (style.backdropSigma.isSpecified && style.backdropSigma.value > 0f) style.backdropSigma.toPx() else 0f
                    val frostRadiusPx = style.backdropBlur.toPx()
                    val frosted = frostSigmaPx > 0f || frostRadiusPx > 0f
                    val effect = createGlassContainerRenderEffect(
                        GlassContainerUniforms(
                            width = size.width,
                            height = size.height,
                            pad = pad,
                            backdrop = bounds,
                            background = state.background,
                            rects = FloatArray(MAX_GLASS_MEMBERS * 4).also { out ->
                                active.take(MAX_GLASS_MEMBERS).forEachIndexed { i, (b, _) ->
                                    out[i * 4] = b.left
                                    out[i * 4 + 1] = b.top
                                    out[i * 4 + 2] = b.width
                                    out[i * 4 + 3] = b.height
                                }
                            },
                            radii = FloatArray(MAX_GLASS_MEMBERS).also { out ->
                                active.take(MAX_GLASS_MEMBERS).forEachIndexed { i, (_, r) ->
                                    out[i] = r
                                }
                            },
                            count = active.size.coerceAtMost(MAX_GLASS_MEMBERS).toFloat(),
                            merge = mergeDistance.toPx(),
                            // A derived band follows the measured rule from the largest member.
                            refractBand = if (style.refractionBand.isSpecified) style.refractionBand.toPx()
                                else GlassMaterial.BEVEL_RATIO * (active.maxOfOrNull { it.second } ?: 0f),
                            profile = minOf(style.profile.uniform, 1f),
                            restMap = style.restMap.uniform,
                            wideKernel = wideKernelPx,
                            wideStrip = if (useWide) paddedSize.height.toFloat() else 0f,
                            wideScale = wideScale,
                            fineShare = style.fineShare,
                            detailLift = style.detailLift.coerceIn(-1f, 1f),
                            toneCurve = style.toneCurve,
                            // The panel's rule (Modifier.liquidGlass): the four-tap kernel only at the lab reach.
                            detailCross = if (GlassMaterial.usesDetailCross(style.blurRadius)) 1f else 0f,
                            tintLift = style.tintLift,
                            liftAdapt = style.liftAdaptivity,
                            chroma = GlassMaterial.chromaOf(style.detailLift.coerceIn(-1f, 1f), style.chromaGain),
                            contrast = state.contrast,
                            contrastSolid = glassContrastSolid(style, state.contrast, themeDark),
                            backdropSigma = 0f,
                            refractDepth = style.refractionDepth.toPx(),
                            aberration = style.dispersion,
                            ior = style.indexOfRefraction,
                            bevelPower = style.bevelPower,
                            fresnel = style.fresnel,
                            highlightChroma = style.highlightChroma,
                            bevel = style.bevel.toPx(),
                            lightX = light.x,
                            lightY = light.y,
                            specular = style.specular,
                            specularPower = style.specularPower,
                            tint = style.tint,
                            innerShadow = style.innerShadow,
                            adaptivity = style.adaptivity,
                            blurRadius = style.blurRadius.toPx(),
                            backdropBlur = 0f,
                            counterLight = style.counterLight,
                            edgeShadow = style.edgeShadow,
                            outerContour = style.outerContour,
                            outerContourFloor = style.outerContourFloor,
                            rimSoft = style.rimSoftness.toPx(),
                            tintAbsorb = style.tintAbsorption,
                            legibility = style.legibility,
                            softDetail = style.softDetail.coerceIn(0f, 1f),
                            edgeLight = style.edgeLight,
                            bevelPeak = style.bevelPeak,
                        )
                    )
                    if (effect != null) {
                        if (useWide) {
                            wideLayer.record(size = stripSize) {
                                drawRect(state.background)
                                scale(wideScale, wideScale, pivot = Offset.Zero) {
                                    translate(-delta.x + pad, -delta.y + pad) { drawLayer(source) }
                                }
                            }
                            wideLayer.renderEffect = createWideKernelEffect(wideKernelPx * wideScale)
                        }
                        // See the note in Modifier.liquidGlass: the blur needs an
                        // opaque image or the fused body grows a halo.
                        val page: DrawScope.() -> Unit = {
                            drawRect(state.background)
                            translate(-delta.x + pad, -delta.y + pad) { drawLayer(source) }
                        }
                        if (frosted) {
                            frostLayer.record(size = paddedSize) { page() }
                            frostLayer.renderEffect = effects.frost(frostSigmaPx, frostRadiusPx)
                        }
                        glassLayer.record(
                            size = IntSize(paddedSize.width, paddedSize.height + stripSize.height).offGrid(),
                        ) {
                            if (frosted) drawLayer(frostLayer) else page()
                            // The strip goes in last, or the ground fill above covers it.
                            if (useWide) {
                                translate(0f, paddedSize.height.toFloat()) { drawLayer(wideLayer) }
                            }
                        }
                        glassLayer.renderEffect = effect
                        translate(-pad, -pad) { drawLayer(glassLayer) }
                    }
                } else if (!glassDrawsWithShaders || glassIsSolid(style, state.frost) || (noBackdrop && source == null)) {
                    drawMemberStandIns(members, origin, style, light, standIn)
                }
                drawContent()
            },
    ) {
        scope.content()
    }
}

/** Each member's own surface, where it would have been part of the merged body. */
private fun DrawScope.drawMemberStandIns(members: List<GlassMember>, container: Offset, style: GlassStyle, light: GlassLight,
                                         settings: GlassStandInSettings) {
    for (m in members) {
        if (!m.placed || m.bounds.isEmpty) continue
        val at = m.drawn(container)
        inset(at.left, at.top, size.width - at.right, size.height - at.bottom) { drawGlassFallback(style, light, m.shape, settings) }
    }
}

@Stable
internal class GlassContainerUniforms(
    val width: Float,
    val height: Float,
    val pad: Float,
    val backdrop: FloatArray,
    val background: androidx.compose.ui.graphics.Color,
    val rects: FloatArray,
    val radii: FloatArray,
    val count: Float,
    val merge: Float,
    val refractBand: Float,
    val refractDepth: Float,
    val aberration: Float,
    val ior: Float,
    val bevelPower: Float,
    val fresnel: Float,
    /** Crossfade from an additive white highlight to an Oklab lightness lift. */
    val highlightChroma: Float,
    val bevel: Float,
    val lightX: Float,
    val lightY: Float,
    val specular: Float,
    val specularPower: Float,
    val tint: androidx.compose.ui.graphics.Color,
    val innerShadow: Float,
    val adaptivity: Float,
    val blurRadius: Float,
    val backdropBlur: Float,
    val counterLight: Float,
    val edgeLight: Float,
    val bevelPeak: Float,
    val edgeShadow: Float,
    /** [GlassStyle.outerContour] and [GlassStyle.outerContourFloor]. */
    val outerContour: Float = 0f,
    val outerContourFloor: Float = 0f,
    val rimSoft: Float,
    val tintAbsorb: Float,
    /** [GlassStyle.legibility]. */
    val legibility: Float = 0f,
    /** [GlassStyle.softDetail]: 1 scatters the soft copy unrotated. */
    val softDetail: Float = 0f,
    /** 0 the legacy Snell bevel, 1 the measured fold lens. */
    val profile: Float = 0f,
    /** Resting-corner source map: 0 legacy, 1 the measured table ([GlassRestMap]). */
    val restMap: Float = 0f,
    /** Sigma of the wide tone kernel, px; 0 disables it. */
    val wideKernel: Float = 0f,
    /** Layer row where the quarter-scale blurred copy starts; 0 when there is none. */
    val wideStrip: Float = 0f,
    val wideScale: Float = 0.25f,
    val fineShare: Float = 1f,
    /** [GlassStyle.detailLift]. */
    val detailLift: Float = 0f,
    /** [GlassStyle.toneCurve]. */
    val toneCurve: Float = 0f,
    /** 1 the four-tap detail kernel ([GlassMaterial.usesDetailCross]), 0 the scatter. */
    val detailCross: Float = 0f,
    val tintLift: Float = 0f,
    val liftAdapt: Float = 0f,
    /** Gaussian sigma of the pre-blur, px; 0 means use [backdropBlur] as the platform radius. */
    val backdropSigma: Float = 0f,
    /** The measured colour transfer: gain (R, G, B), slope (R, G, B), weight, from [GlassMaterial.chromaOf]. */
    val chroma: FloatArray = FloatArray(7),
    /** Increase Contrast, 0 to 1, and its solid ([glassContrastSolid]). */
    val contrast: Float = 0f,
    val contrastSolid: FloatArray = FloatArray(4),
)

internal expect fun createGlassContainerRenderEffect(
    uniforms: GlassContainerUniforms,
): androidx.compose.ui.graphics.RenderEffect?
