package com.wexpa.liquidglass

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/** One resolved drawing transform, shared by a bar's material and both ink variants.
 * This never participates in measuring, placement, semantics or pointer coordinates. */
internal data class GlassMaterialDrawing(
    val pull: GlassPullDeformation = GlassPullDeformation.None,
    val pressX: Float = 1f,
    val pressY: Float = 1f,
    val centre: Offset = Offset.Zero,
    val footprint: ImageBitmap? = null,
    /** Pixel origin of bar (0, 0) inside [footprint]; (1, 1) for the plain 1-px-bordered footprint. */
    val footprintOrigin: Offset = Offset(1f, 1f),
    /** The transform the material's content follows: the press and pull without the reach toward
     * the finger ([GlassInteraction.pressReach]), which shapes the outline only. On iOS the held
     * bar's icons follow its plain press scale while its edge reaches for the finger (video2,
     * held at Calls: selected ink at 204 px, the 1.05 scale's position, 2026-10-14). */
    val contentPull: GlassPullDeformation = pull,
    val contentPressX: Float = pressX,
)

@Stable
internal class GlassMaterialDrawingState {
    var drawing by mutableStateOf(GlassMaterialDrawing())
}

/**
 * Connects a free glass button to the bar it fuses with ([GlassTabBarAccessory.link]): the button's
 * [liquidGlass] publishes its animated press growth and pull, and the bar's outline reaches for
 * where the button is drawn, not where it is laid out. iOS 26's Phone search button joins the bar
 * through a neck while pressed and breaks away from it when pulled (IMG_6756, 2026-10-15).
 */
@Stable
class GlassAccessoryLink internal constructor() {
    internal val drawing = GlassMaterialDrawingState()
    internal var barState: LiquidGlassState? by mutableStateOf(null)
    /**
     * The bar's laid-out body while it reaches for this accessory through a neck, in the accessory's own frame (px):
     * centre x and y relative to the accessory's laid-out centre, half width, half height, corner radius, and the
     * fusion width. Null while there is no neck. The accessory's glass reads it while drawing, grows it by the bar's
     * own press ([neckBar]) and leaves its contour, rim light and edge shade out where the two bodies have joined,
     * so the pair reads as one silhouette.
     */
    internal var neck: List<Float>? by mutableStateOf(null)
    /** The bar's drawn press and pull, for [neck]; null draws the neck against the bar as laid out. */
    internal var neckBar: GlassMaterialDrawingState? by mutableStateOf(null)

    /** [neck] as the bar is drawn now: centre x, y, half width, half height, radius, fusion width; null without one. */
    internal fun drawnNeck(): FloatArray? {
        val n = neck ?: return null
        val d = neckBar?.drawing
        val px = d?.pressX ?: 1f; val py = d?.pressY ?: 1f
        return floatArrayOf(n[0] + (d?.pull?.translationX ?: 0f), n[1] + (d?.pull?.translationY ?: 0f),
            n[2] * px, n[3] * py, n[4] * py, n[5])
    }
    /**
     * The accessory glass's own rendering and where it sits (in the glass region's frame), for a held lens that
     * reaches over it (#107): the lens refracts what the button draws, as it refracts the bar. Recorded by the
     * button's overlay only while [captured] (the bar sets it when its lens yields to this accessory).
     */
    internal var capture: androidx.compose.ui.graphics.layer.GraphicsLayer? by mutableStateOf(null)
    internal var captureOrigin: Offset by mutableStateOf(Offset.Zero)
    internal var captured: Boolean by mutableStateOf(false)

    /**
     * The bar that published [bar] has left, or let go of this link: takes back all it said, or the accessory would go
     * on drawing itself against a bar that is not there. A bar that has taken the link over since keeps its own.
     */
    internal fun release(bar: LiquidGlassState) {
        if (barState !== bar) return
        barState = null
        neck = null
        neckBar = null
        captured = false
    }
}

/** A [GlassAccessoryLink] that survives recomposition. */
@Composable
fun rememberGlassAccessoryLink(): GlassAccessoryLink = remember { GlassAccessoryLink() }

/**
 * The accessory's drawn body around its laid-out centre: centre offset, then its radius along x
 * and along y (px). For a body stretched at a slant these are its reach along each axis, not its
 * bounding box, so a shape built on them stays inside it.
 */
internal fun GlassMaterialDrawing.accessoryExtents(halfWidth: Float, halfHeight: Float): FloatArray {
    val a = pull.angleDegrees * (kotlin.math.PI.toFloat() / 180f)
    val c = cos(a); val s = sin(a)
    // The pressed body stretched along the pull (half axis A) and thinned across it (B).
    val r = (halfWidth * pressX + halfHeight * pressY) / 2f
    val along = r * pull.along; val across = r * pull.across
    fun reach(cx: Float, sx: Float) = 1f / kotlin.math.sqrt((cx * cx) / (along * along) + (sx * sx) / (across * across))
    return floatArrayOf(pull.translationX, pull.translationY, reach(c, s), reach(s, c))
}

/**
 * The largest stadium (half extents and corner radius, px) inside an axis-aligned ellipse with
 * half axes [a], [b]: a bar fusing with a stretched round accessory must not show its rounded-rect
 * copy past the accessory's elliptical body. Equal axes give the circle itself.
 */
internal fun glassInscribedStadium(a: Float, b: Float): FloatArray {
    if (a <= 0f || b <= 0f) return floatArrayOf(a, b, min(a, b))
    val long = maxOf(a, b); val short = min(a, b)
    if (long - short < 1e-3f) return floatArrayOf(a, b, short)
    fun inside(c: Float, r: Float): Boolean {
        // The cap circle centred on the long axis at c, radius r, sampled every 7.5 degrees.
        for (i in 0..12) {
            val t = i * (kotlin.math.PI.toFloat() / 24f)
            val x = c + r * cos(t); val y = r * sin(t)
            if ((x * x) / (long * long) + (y * y) / (short * short) > 1.0001f) return false
        }
        return true
    }
    var best = floatArrayOf(short, short, 0f); var bestArea = -1f
    for (i in 0..8) {
        val r = short * (0.6f + 0.05f * i)
        var lo = 0f; var hi = long - r
        if (!inside(0f, r)) continue
        repeat(14) { val mid = (lo + hi) / 2f; if (inside(mid, r)) lo = mid else hi = mid }
        val area = 4f * lo * r + kotlin.math.PI.toFloat() * r * r
        // 3% inside, for the slant the axis-aligned stadium cannot follow.
        if (area > bestArea) { bestArea = area; best = floatArrayOf((lo + r) * .97f, r * .97f, r * .97f) }
    }
    return if (a >= b) floatArrayOf(best[0], best[1], best[2]) else floatArrayOf(best[1], best[0], best[2])
}

/** Where the material's content draws the point [x], [y] (its own frame): the forward map of
 * [glassMaterialForeground]'s transform, the press and pull without the reach. */
internal fun GlassMaterialDrawing.contentPoint(x: Float, y: Float): Offset {
    val pull = contentPull
    var px = (x - centre.x) * contentPressX
    var py = (y - centre.y) * pressY
    val a = pull.angleDegrees * kotlin.math.PI / 180.0
    val c = kotlin.math.cos(a).toFloat(); val s = kotlin.math.sin(a).toFloat()
    // R(a) S R(-a), as withGlassMaterialPull applies it, then the translation.
    val u = (c * px + s * py) * pull.along
    val v = (-s * px + c * py) * pull.across
    px = c * u - s * v
    py = s * u + c * v
    return Offset(centre.x + px + pull.translationX, centre.y + py + pull.translationY)
}

/**
 * How far inside a circular-ended capsule the resting bar's outline runs at [x], [y] from its centre: the Kotlin twin
 * of the material shader's `capEase` (GlassShaderSource.kt holds the measurement). Zero for anything but a long capsule.
 */
internal fun glassCapEase(x: Float, y: Float, halfWidth: Float, halfHeight: Float, radius: Float): Float {
    if (halfHeight <= 0f || halfWidth <= 2f * halfHeight || radius < .95f * halfHeight) return 0f
    val u = ((abs(x) - halfWidth) / halfHeight + .88f) / .40f
    if (abs(u) >= 1f) return 0f
    val v = 1f - u * u
    val t = (abs(y) / halfHeight / .6f).coerceIn(0f, 1f)
    return .0183f * halfHeight * v * v * t * t * (3f - 2f * t)
}

/** The eased capsule as a path, one point per pixel through its ends; null for any outline but a circular-ended capsule. */
internal fun glassEasedCapsule(outline: Outline, size: Size): Path? {
    val round = (outline as? Outline.Rounded)?.roundRect ?: return null
    val hw = size.width / 2f; val hh = size.height / 2f
    if (hw <= 2f * hh) return null
    if (abs(round.left) > .5f || abs(round.top) > .5f || abs(round.right - size.width) > .5f || abs(round.bottom - size.height) > .5f) return null
    // Both components of every corner: an elliptical end is not this capsule and keeps its own outline.
    val circular = listOf(round.topLeftCornerRadius, round.topRightCornerRadius, round.bottomLeftCornerRadius, round.bottomRightCornerRadius)
        .all { it.x in .95f * hh..1.05f * hh && it.y in .95f * hh..1.05f * hh }
    if (!circular) return null
    // Half the outline's height at a distance in from the bar's end.
    fun halfAt(inset: Float): Float {
        val dx = (hh - inset).coerceAtLeast(0f)
        val y = kotlin.math.sqrt((hh * hh - dx * dx).coerceAtLeast(0f))
        return (y - glassCapEase(hw - inset, y, hw, hh, hh) * hh / y.coerceAtLeast(1f)).coerceAtLeast(0f)
    }
    val steps = ceil(1.3f * hh).toInt().coerceAtLeast(8)
    val insets = (0..steps).map { val t = it.toFloat() / steps; 1.3f * hh * t * t }
    return Path().apply {
        moveTo(0f, hh)
        insets.forEach { lineTo(it, hh - halfAt(it)) }
        insets.asReversed().forEach { lineTo(size.width - it, hh - halfAt(it)) }
        insets.forEach { lineTo(size.width - it, hh + halfAt(it)) }
        insets.asReversed().forEach { lineTo(it, hh + halfAt(it)) }
        close()
    }
}

/** Independent native-resolution alpha input. A transparent border makes out-of-bounds
 * samples empty; no read from offscreen storage in another shader's dynamic input.
 * [easedCaps] is the shader's own gate for `capEase` ([GlassStyle.capFold] above 0): the mask follows the drawn outline. */
@Composable
internal fun rememberGlassFootprint(shape: Shape, size: Size, density: Density,
                                   direction: LayoutDirection, enabled: Boolean, easedCaps: Boolean): ImageBitmap? =
    remember(shape, size, density, direction, enabled, easedCaps) {
        if (!enabled || size.width <= 0f || size.height <= 0f) return@remember null
        ImageBitmap(ceil(size.width).toInt()+2,ceil(size.height).toInt()+2).also { bitmap ->
            val canvas=Canvas(bitmap)
            canvas.translate(1f,1f)
            val outline=shape.createOutline(size,direction,density)
            val paint=Paint().apply { color=Color.White }
            val eased=if (easedCaps) glassEasedCapsule(outline,size) else null
            if (eased!=null) canvas.drawPath(eased,paint) else canvas.drawOutline(outline,paint)
        }
    }

/** Cache for the joined bar + smin neck + accessory footprint bitmap so active frames reuse one allocation. */
private class GlassFusedFootprintCache {
    var bitmap: ImageBitmap? = null
    var lastSize: Size = Size.Zero
    var lastFuse: FloatArray? = null
    var lastDark: Boolean = true
    var lastEased: Boolean = false
    var origin: Offset = Offset(1f, 1f)
}

/**
 * When a bar has joined its linked accessory through a neck (k > gap), builds a single-surface footprint covering
 * bar + smin neck + accessory: alpha 1.0 over the bar transitioning crisply along the bar's own rounded cap
 * (~4.5 px meniscus) to 0.62 over a dark accessory (1.0 on light glass), and 0.0 outside the smin union.
 * When unjoined (all resting frames, k <= gap), returns [base] at (1, 1) untouched.
 */
@Composable
internal fun rememberFusedGlassFootprint(
    base: ImageBitmap?,
    size: Size,
    fuseMat: FloatArray?,
    density: Density,
    direction: LayoutDirection,
    darkAccessory: Boolean = true,
    /** As in [rememberGlassFootprint]. */
    easedCaps: Boolean,
): Pair<ImageBitmap?, Offset> {
    val cache = remember { GlassFusedFootprintCache() }
    if (base == null || fuseMat == null || size.width <= 0f || size.height <= 0f) {
        return base to Offset(1f, 1f)
    }
    val hw = size.width / 2f
    val hh = size.height / 2f
    val ax = fuseMat[0]
    val ay = fuseMat[1]
    val aw = fuseMat[2]
    val ah = fuseMat[3]
    val ar = min(fuseMat[4], min(aw, ah))
    val k = fuseMat[5]
    val gap = abs(ax) - hw - aw
    if (k <= gap || k <= 0.01f || abs(ax) <= hw || aw <= 0f || ah <= 0f) {
        return base to Offset(1f, 1f)
    }
    val prev = cache.lastFuse
    val same = cache.bitmap != null && cache.lastSize == size && cache.lastDark == darkAccessory &&
        cache.lastEased == easedCaps && prev != null &&
        (0..5).all { abs(prev[it] - fuseMat[it]) <= 0.25f }
    if (same) return cache.bitmap to cache.origin

    val leftX = min(0f, hw + ax - aw)
    val rightX = max(size.width, hw + ax + aw)
    val topY = min(0f, hh + ay - ah)
    val botY = max(size.height, hh + ay + ah)
    val originX = (-leftX).coerceAtLeast(0f) + 2f
    val originY = (-topY).coerceAtLeast(0f) + 2f
    val reqW = ceil(originX + rightX + 2f).toInt().coerceAtLeast(4)
    val reqH = ceil(originY + botY + 2f).toInt().coerceAtLeast(4)
    val bitmap = cache.bitmap?.takeIf { it.width >= reqW && it.height >= reqH }
        ?: ImageBitmap(reqW + 16, reqH + 8).also { cache.bitmap = it }

    val r1 = min(hw, hh)
    fun sdRR(px: Float, py: Float, bw: Float, bh: Float, br: Float): Float {
        val qx = abs(px) - bw + br
        val qy = abs(py) - bh + br
        return min(max(qx, qy), 0f) + hypot(max(qx, 0f), max(qy, 0f)) - br
    }
    fun sdUnion(x: Float, y: Float): Float {
        val d1 = sdRR(x, y, hw, hh, r1) + if (easedCaps) glassCapEase(x, y, hw, hh, r1) else 0f
        val d2 = sdRR(x - ax, y - ay, aw, ah, ar)
        val h = (0.5f + 0.5f * (d2 - d1) / k).coerceIn(0f, 1f)
        return d2 * (1f - h) + d1 * h - k * h * (1f - h)
    }

    val xMin = min(-hw, ax - aw)
    val xMax = max(hw, ax + aw)
    val yLoBound = min(-hh, ay - ah) - k * 0.5f - 2f
    val yHiBound = max(hh, ay + ah) + k * 0.5f + 2f
    val sign = if (ax >= 0f) 1f else -1f
    val capX = sign * (hw - r1)
    // Build x-samples: coarse along the bar's straight run, dense (~2 px) across both caps and the neck.
    val xs = ArrayList<Float>(160)
    fun addRange(a: Float, b: Float, n: Int) {
        if (b <= a) return
        for (i in 0..n) xs += a + (b - a) * (i.toFloat() / n)
    }
    if (ax >= 0f) {
        addRange(xMin, -hw + r1, 20)
        addRange(-hw + r1 + 4f, capX - 4f, 12)
        addRange(capX, xMax, 96)
    } else {
        addRange(xMin, capX, 96)
        addRange(capX + 4f, hw - r1 - 4f, 12)
        addRange(hw - r1, xMax, 20)
    }
    val topPts = ArrayList<Offset>(xs.size)
    val botPts = ArrayList<Offset>(xs.size)
    val cx = originX + hw
    val cy = originY + hh
    val span = (ax - capX).let { if (abs(it) < 1e-3f) sign else it }
    for (x in xs) {
        val tMid = ((x - capX) / span).coerceIn(0f, 1f)
        val yMid = ay * tMid
        if (sdUnion(x, yMid) > 0f) continue
        var lo = yLoBound; var hi = yMid
        repeat(11) { val m = 0.5f * (lo + hi); if (sdUnion(x, m) <= 0f) hi = m else lo = m }
        topPts += Offset(cx + x, cy + hi)
        lo = yMid; hi = yHiBound
        repeat(11) { val m = 0.5f * (lo + hi); if (sdUnion(x, m) <= 0f) lo = m else hi = m }
        botPts += Offset(cx + x, cy + lo)
    }
    val unionPath = Path().apply {
        if (topPts.isNotEmpty()) {
            moveTo(topPts[0].x, topPts[0].y)
            for (i in 1 until topPts.size) lineTo(topPts[i].x, topPts[i].y)
            for (i in botPts.size - 1 downTo 0) lineTo(botPts[i].x, botPts[i].y)
            close()
        }
    }

    val drawSize = Size(bitmap.width.toFloat(), bitmap.height.toFloat())
    CanvasDrawScope().draw(density, direction, Canvas(bitmap), drawSize) {
        drawRect(Color.Transparent, blendMode = BlendMode.Clear)
        clipPath(unionPath) {
            val accAlpha = if (darkAccessory) 0.62f else 1f
            if (accAlpha >= 0.999f) {
                drawRect(Color.White, blendMode = BlendMode.Src)
            } else {
                drawRect(Color.White.copy(alpha = accAlpha), blendMode = BlendMode.Src)
                val capBx = cx + capX
                val capBy = cy
                if (ax >= 0f) {
                    drawRect(Color.White, Offset.Zero, Size(capBx, drawSize.height), blendMode = BlendMode.Src)
                } else {
                    drawRect(Color.White, Offset(capBx, 0f), Size(drawSize.width - capBx, drawSize.height), blendMode = BlendMode.Src)
                }
                // Smooth ~12 px bar-cap meniscus (d_bar in -6.0..+6.0 px): 49 -> 45 -> 38 -> 33 -> 31 across the joined waist.
                val outerR = (r1 + 6.0f).coerceAtLeast(1f)
                val f0 = ((r1 - 6.0f).coerceAtLeast(0f) / outerR).coerceIn(0f, 0.985f)
                fun stopAt(t: Float): Pair<Float, Color> {
                    val s = t * t * (3f - 2f * t)
                    return (f0 + (1f - f0) * t) to Color.White.copy(alpha = 1f + (accAlpha - 1f) * s)
                }
                val brush = Brush.radialGradient(
                    colorStops = arrayOf(
                        0f to Color.White,
                        f0 to Color.White,
                        stopAt(0.25f),
                        stopAt(0.50f),
                        stopAt(0.75f),
                        1f to Color.White.copy(alpha = accAlpha),
                    ),
                    center = Offset(capBx, capBy),
                    radius = outerR,
                )
                if (ax >= 0f) {
                    clipRect(capBx, 0f, drawSize.width, drawSize.height) {
                        drawCircle(brush = brush, radius = outerR, center = Offset(capBx, capBy), blendMode = BlendMode.Src)
                    }
                } else {
                    clipRect(0f, 0f, capBx, drawSize.height) {
                        drawCircle(brush = brush, radius = outerR, center = Offset(capBx, capBy), blendMode = BlendMode.Src)
                    }
                }
            }
        }
    }
    cache.lastSize = size
    cache.lastFuse = fuseMat.copyOf()
    cache.lastDark = darkAccessory
    cache.lastEased = easedCaps
    cache.origin = Offset(originX, originY)
    return bitmap to cache.origin
}

/** Exact inverse of withGlassMaterialPull, with selector-local -> bar-local translation.
 * Returns two affine rows; bitmap coordinates remain native even at reduced material scale. */
internal fun GlassMaterialDrawing.footprintMap(originInBar: Offset): Pair<FloatArray,FloatArray> {
    val radians=pull.angleDegrees * (kotlin.math.PI.toFloat()/180f)
    val c=cos(radians);val s=sin(radians)
    val a=1f/pull.along.coerceAtLeast(.001f);val b=1f/pull.across.coerceAtLeast(.001f)
    val m00=(c*c*a+s*s*b)/pressX.coerceAtLeast(.001f)
    val m01=(c*s*(a-b))/pressX.coerceAtLeast(.001f)
    val m10=(c*s*(a-b))/pressY.coerceAtLeast(.001f)
    val m11=(s*s*a+c*c*b)/pressY.coerceAtLeast(.001f)
    val dx=originInBar.x-centre.x-pull.translationX
    val dy=originInBar.y-centre.y-pull.translationY
    return floatArrayOf(m00,m01,centre.x+m00*dx+m01*dy+footprintOrigin.x,1f) to
        floatArrayOf(m10,m11,centre.y+m10*dx+m11*dy+footprintOrigin.y,0f)
}

/** [origin] maps this drawing node into the bar's coordinate frame. Selected ink lives
 * in a moving selector node, but must use the same BAR pivot as ordinary ink. */
internal fun Modifier.glassMaterialForeground(
    state: GlassMaterialDrawingState?, origin: Offset = Offset.Zero,
    /** How much of the drawing the content follows, 0 to 1, read at draw time; null follows all of it. */
    share: (() -> Float)? = null,
): Modifier = if (state == null) this else drawWithContent {
    val frame = state.drawing
    val k = share?.invoke()?.coerceIn(0f, 1f) ?: 1f
    if (k <= 0f) { this@drawWithContent.drawContent(); return@drawWithContent }
    val p = frame.contentPull
    val pull = if (k >= 1f) p else GlassPullDeformation(1f + (p.along - 1f) * k, 1f + (p.across - 1f) * k,
        p.angleDegrees, p.translationX * k, p.translationY * k)
    withGlassMaterialPull(pull, 1f + (frame.contentPressX - 1f) * k, 1f + (frame.pressY - 1f) * k,
        pivot = frame.centre - origin) { this@drawWithContent.drawContent() }
}
