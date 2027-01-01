@file:OptIn(LiquidGlassDiagnosticApi::class)

package com.wexpa.liquidglass.material3

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.shape.CornerSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.addOutline
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.offset
import com.wexpa.liquidglass.GlassExit
import com.wexpa.liquidglass.GlassForComponents
import com.wexpa.liquidglass.GlassForComponents.leavingAs
import com.wexpa.liquidglass.LiquidGlassDiagnosticApi
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/*
 * How menus come and go, read from pictures of a menu on an iPhone 13 with iOS 27.4 (30 December 2026: two sweeps in dark, one in light, which moves
 * the same; one picture for each press, dated by the page's own clock). All of it is a function of the milliseconds since the menu was opened or closed, so there is one clock and nothing to keep in step.
 */

/** A spring from 0 to 1 at rest, after [millis]: [omega] in radians a second, [damping] below 1. */
internal fun springAt(millis: Float, omega: Float, damping: Float): Float {
    val t = millis.coerceAtLeast(0f) / 1000f
    val swing = omega * sqrt(1f - damping * damping)
    return 1f - exp(-damping * omega * t) * (cos(swing * t) + damping * omega / swing * sin(swing * t))
}

/** The straight lines between ([millis], value) [points]; the first and the last value outside them. */
internal fun along(millis: Float, vararg points: Pair<Float, Float>): Float {
    val next = points.indexOfFirst { it.first > millis }
    if (next == 0) return points.first().second
    if (next < 0) return points.last().second
    val (t0, a) = points[next - 1]
    val (t1, b) = points[next]
    return a + (b - a) * (millis - t0) / (t1 - t0)
}

/**
 * A menu's opening. A drop hangs out of the button, grows on one spring in width, height and place, 2.5 % past its size and back, and rises to where the
 * menu stands. Measured, but for the words, whose moment is measured and whose fade is authored.
 */
internal object MenuOpening {
    const val Millis = 480
    /** What the drop is of the menu when it is first seen: 127 of 251 pt wide and 100 of 272 high. */
    private const val Width = .505f
    private const val Height = .368f

    fun spring(millis: Float) = if (millis >= Millis) 1f else springAt(millis, omega = 19.3f, damping = .70f)
    fun width(millis: Float) = Width + (1f - Width) * spring(millis)
    fun height(millis: Float) = Height + (1f - Height) * spring(millis)
    /** How far the middle is still on the way from the button's to the menu's. */
    fun towardsButton(millis: Float) = .52f * (1f - spring(millis))
    /** How far the drop hangs below its place, as a share of the menu's height. */
    fun hangs(millis: Float) = along(millis, 13f to -.015f, 32f to 0f, 62f to .054f, 95f to .101f, 131f to .103f, 165f to .071f, 205f to .035f, 251f to .010f, 300f to 0f)
    /** 1 while the ends are half circles, 0 with the menu's own corners. */
    fun round(millis: Float) = along(millis, 100f to 1f, 157f to .53f, 205f to .24f, 251f to .08f, 300f to 0f)
    fun alpha(millis: Float) = along(millis, 0f to .22f, 62f to .49f, 98f to .69f, 165f to .98f, 180f to 1f)
    /** The words: seen from 60 ms on, whole at 190. */
    fun content(millis: Float) = along(millis, 50f to 0f, 190f to 1f)
}

/** The light row under a finger on a menu, measured on iOS 27.4: it fades in within about 200 ms and goes to the next row without a swing. */
internal object MenuRowLight {
    val In = tween<Float>(200, easing = LinearOutSlowInEasing)
    /** Not measured: iOS's menu closes as the finger lifts. */
    val Out = tween<Float>(100)
    /** Critically damped at 50/s, MEASURED: 22, 54, 75, 87 and 94 % of the way after one to five frames of 1/60 s. */
    val Move = spring<Float>(dampingRatio = 1f, stiffness = 2500f)
}

/** A menu's closing, measured: it shrinks about its own middle without a swing, and its opacity is the cube of its size. It has run for 30 ms when it is first seen. */
internal val MenuExit = GlassExit(140, scale = { menuSizeAfter(it) }, alpha = { menuSizeAfter(it).let { size -> size * size * size } })

private fun menuSizeAfter(millis: Float): Float {
    fun size(at: Float) = (24.4f * at / 1000f).let { (1f + it) * exp(-it) }
    return size(millis + 30f) / size(30f)
}

/** How far a panel's shadow reaches past it, generously. */
internal val ShadowRoom = 48.dp

/** One opening of a menu: its clock, and what the layout of the panel has to know. */
@Stable
internal class MenuMotion(reduced: Boolean) {
    private val clock = Animatable(if (reduced) Millis.toFloat() else 0f)
    private val fade = Animatable(if (reduced) 0f else 1f)
    val millis: Float get() = clock.value
    /** The menu's own size, which it is laid out at from the first frame on. */
    private var full = IntSize.Zero
    private var given = Constraints()
    /** The button's middle and the menu's own in the window, and whether the menu stands above the button. */
    private var button = 0f
    private var middle = 0f
    private var above = false

    suspend fun run() {
        if (fade.value < 1f) fade.animateTo(1f, tween(160)) else clock.animateTo(Millis.toFloat(), tween(Millis, easing = LinearEasing))
    }

    /** Both are told as the menu is placed, before [body] places the panel in it: asked for its place, the panel does not know it in the first frame. */
    fun comesFrom(button: Float, above: Boolean) { this.button = button; this.above = above }
    fun standsAt(middle: Float) { this.middle = middle }

    /** The panel at its present size and place, within the room the whole menu takes. Outside the glass. */
    fun Modifier.body(): Modifier = layout { measurable, constraints ->
        val room = 2 * ShadowRoom.roundToPx()
        val placeable = measurable.measure(constraints.offset(room, room))
        layout(full.width, full.height) {
            val now = millis
            val towards = (button - middle) * MenuOpening.towardsButton(now)
            val hangs = MenuOpening.hangs(now) * full.height * if (above) -1f else 1f
            val x = (full.width - placeable.width) / 2f + towards
            val y = (full.height - placeable.height) / 2f + hangs
            val alpha = fade.value * MenuOpening.alpha(now)
            // A layer that is see-through is cut at its bounds, which must leave the shadow in.
            if (alpha >= 1f) placeable.place(x.roundToInt(), y.roundToInt()) else placeable.placeWithLayer(x.roundToInt(), y.roundToInt()) { this.alpha = alpha }
        }
    }.layout { measurable, constraints ->
        val room = ShadowRoom.roundToPx()
        val own = constraints.offset(-2 * room, -2 * room)
        given = own
        // Smaller than the menu as it opens, and a little larger as it swings.
        fun most(size: Int) = if (size == Constraints.Infinity) size else size + size / 10
        val placeable = measurable.measure(Constraints(maxWidth = most(own.maxWidth), maxHeight = most(own.maxHeight)))
        layout(placeable.width + 2 * room, placeable.height + 2 * room) { placeable.place(room, room) }
    }

    /** The menu's content at its full size, in the middle of the panel and cut by [shape]. Inside the glass. */
    fun Modifier.content(shape: Shape): Modifier {
        val outline = Path()
        return drawWithContent {
            if (millis >= Millis) drawContent()
            else { outline.reset(); outline.addOutline(shape.createOutline(size, layoutDirection, this)); clipPath(outline) { this@drawWithContent.drawContent() } }
        }.layout { measurable, _ ->
            val placeable = measurable.measure(given)
            full = IntSize(placeable.width, placeable.height)
            val now = millis
            val width = if (now >= Millis) full.width else (full.width * MenuOpening.width(now)).roundToInt()
            val height = if (now >= Millis) full.height else (full.height * MenuOpening.height(now)).roundToInt()
            layout(width, height) {
                val x = (width - full.width) / 2
                val y = (height - full.height) / 2
                val alpha = MenuOpening.content(millis)
                if (alpha >= 1f) placeable.place(x, y) else placeable.placeWithLayer(x, y) { this.alpha = alpha }
            }
        }
    }

    /** [shape] with the drop's round ends while it opens. Another shape than a [RoundedCornerShape] is only cut to size. */
    fun shape(shape: Shape): Shape {
        if (shape !is RoundedCornerShape) return shape
        fun corner(own: CornerSize) = object : CornerSize {
            override fun toPx(shapeSize: Size, density: Density): Float {
                val rest = own.toPx(shapeSize, density)
                return rest + (shapeSize.minDimension / 2f - rest) * MenuOpening.round(millis)
            }
        }
        return RoundedCornerShape(corner(shape.topStart), corner(shape.topEnd), corner(shape.bottomEnd), corner(shape.bottomStart))
    }

    private companion object {
        const val Millis = MenuOpening.Millis
    }
}

@Composable
internal fun rememberMenuMotion(): MenuMotion {
    val reduced = GlassForComponents.reducesMotion()
    val motion = remember { MenuMotion(reduced) }
    LaunchedEffect(motion) { motion.run() }
    return motion
}

/**
 * How a dialog comes and goes, as iOS 27.4's system glass alert does (iPhone 13, 31 December 2026, 60 frames a second): it comes down from 1.2 of its size
 * and fades in, on one critically damped spring of 24.4/s without an overshoot, and goes by fading alone on the same spring. MEASURED: 24.3/s in dark and
 * about 26 in light; one figure for both is fitted.
 */
internal object PanelOpening {
    const val Millis = 350
    private const val Omega = 24.4f
    /** How much of the spring's way is done after [millis]: all of it from [Millis] on. */
    fun spring(millis: Float): Float {
        if (millis >= Millis) return 1f
        val x = Omega * millis.coerceAtLeast(0f) / 1000f
        return 1f - (1f + x) * exp(-x)
    }
    fun scale(millis: Float) = 1.2f - .2f * spring(millis)
    /** A clock below zero is a reader's who wants less motion: a short straight fade. AUTHORED. */
    fun alpha(clock: Float) = if (clock >= 0f) spring(clock) else (-clock / 140f).coerceAtMost(1f)
}

/** And how it goes: by fading alone, at its size. */
internal val PanelExit = GlassExit(PanelOpening.Millis, scale = { 1f }, alpha = { 1f - PanelOpening.spring(it) })

/** A dialog's scrim, which fades with it. */
internal val ScrimExit = GlassExit(PanelOpening.Millis, scale = { 1f }, alpha = { 1f - PanelOpening.spring(it) })

/** The clock of one dialog, in milliseconds. */
@Composable
internal fun rememberPanelClock(): () -> Float {
    val reduced = GlassForComponents.reducesMotion()
    val clock = remember { Animatable(0f) }
    LaunchedEffect(clock) { clock.animateTo(PanelOpening.Millis.toFloat(), tween(PanelOpening.Millis, easing = LinearEasing)) }
    // With less motion the panel is at its size at once and fades in alone.
    return remember(clock, reduced) { { if (reduced && clock.value < PanelOpening.Millis) -1f - clock.value else clock.value } }
}

/**
 * A tooltip is there at once, whole and at its size, and leaves by fading alone: 340 ms, ease-in-out. iPhones have no tooltips: the figures are MEASURED on
 * the date picker's bubble, the nearest relative (iPhone 13, iOS 27.4, 31 December 2026: no opening animation in 61 openings; the fade fitted as
 * cubic-bezier(.42, 0, .58, 1) over 339 ms in dark, seven closings, and 342 ms in light, one).
 */
internal object TooltipLeaving {
    const val Millis = 340
    private val Ease = CubicBezierEasing(.42f, 0f, .58f, 1f)
    fun alpha(millis: Float) = 1f - Ease.transform((millis / Millis).coerceIn(0f, 1f))
}

private val TooltipExit = GlassExit(TooltipLeaving.Millis, scale = { 1f }, alpha = { TooltipLeaving.alpha(it) })

/** A tooltip's way in and out, with the room its shadow needs in the picture of it that leaves. */
@Composable
internal fun Modifier.opensAsTooltip(): Modifier = leavingAs(TooltipExit, ShadowRoom).layout { measurable, constraints ->
    val room = ShadowRoom.roundToPx()
    val placeable = measurable.measure(constraints.offset(2 * room, 2 * room))
    layout((placeable.width - 2 * room).coerceAtLeast(0), (placeable.height - 2 * room).coerceAtLeast(0)) { placeable.place(-room, -room) }
}.layout { measurable, constraints ->
    val room = ShadowRoom.roundToPx()
    val placeable = measurable.measure(constraints.offset(-2 * room, -2 * room))
    layout(placeable.width + 2 * room, placeable.height + 2 * room) { placeable.place(room, room) }
}

/** A panel that opens by [clock] and goes as [PanelExit] says. */
@Composable
internal fun Modifier.opensAsPanel(clock: () -> Float): Modifier = leavingAs(PanelExit, ShadowRoom).layout { measurable, constraints ->
    val room = ShadowRoom.roundToPx()
    val placeable = measurable.measure(constraints.offset(2 * room, 2 * room))
    layout((placeable.width - 2 * room).coerceAtLeast(0), (placeable.height - 2 * room).coerceAtLeast(0)) {
        val now = clock()
        if (now >= PanelOpening.Millis) placeable.place(-room, -room) else placeable.placeWithLayer(-room, -room) {
            alpha = PanelOpening.alpha(now)
            val scale = if (now < 0f) 1f else PanelOpening.scale(now)
            scaleX = scale
            scaleY = scale
        }
    }
}.layout { measurable, constraints ->
    val room = ShadowRoom.roundToPx()
    val placeable = measurable.measure(constraints.offset(-2 * room, -2 * room))
    layout(placeable.width + 2 * room, placeable.height + 2 * room) { placeable.place(room, room) }
}
