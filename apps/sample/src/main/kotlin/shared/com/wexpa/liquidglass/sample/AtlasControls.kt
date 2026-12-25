package com.wexpa.liquidglass.sample

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.IndicationNodeFactory
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.node.DelegatableNode
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import com.wexpa.liquidglass.*
import kotlinx.coroutines.launch
import kotlin.math.pow
import kotlin.math.roundToInt

/**
 * Whether the last input was a key. The platform's input mode starts as the keyboard's on the desktop and a click does
 * not change it, so a clicked control kept its ring.
 */
internal val LocalKeyboardInUse = staticCompositionLocalOf<State<Boolean>> { mutableStateOf(false) }

/** Shades a control while it is held. The default also shades the one last clicked, until something else is. */
internal class PressShade(private val colour: Color) : IndicationNodeFactory {
    override fun create(interactionSource: InteractionSource): DelegatableNode = Node(interactionSource, colour)
    override fun equals(other: Any?) = other is PressShade && other.colour == colour
    override fun hashCode() = colour.hashCode()

    private class Node(private val interactions: InteractionSource, private val colour: Color) : Modifier.Node(), DrawModifierNode {
        private val held = mutableStateListOf<PressInteraction.Press>()
        override fun onAttach() {
            coroutineScope.launch {
                interactions.interactions.collect { when (it) {
                    is PressInteraction.Press -> held += it
                    is PressInteraction.Release -> held -= it.press
                    is PressInteraction.Cancel -> held -= it.press
                } }
            }
        }
        override fun onDetach() = held.clear()
        override fun ContentDrawScope.draw() {
            if (held.isNotEmpty()) drawRect(colour)
            drawContent()
        }
    }
}

/** A ring round the control the keyboard is on. A pointer never shows it. */
internal fun Modifier.keyboardRing(colour: Color, corner: Dp = 100.dp): Modifier = composed {
    var focused by remember { mutableStateOf(false) }
    val keyboard = LocalKeyboardInUse.current
    onFocusChanged { focused = it.hasFocus }.drawWithContent {
        drawContent()
        if (focused && keyboard.value) {
            val w = 2.dp.toPx()
            val r = minOf(corner.toPx(), size.minDimension / 2f)
            drawRoundRect(colour, Offset(w, w), Size(size.width - 2 * w, size.height - 2 * w), CornerRadius(r), style = Stroke(w))
        }
    }
}

@Composable
internal fun Words(text: String, size: Int, colour: Color, modifier: Modifier = Modifier, weight: FontWeight = FontWeight.Normal,
                   leading: Float = 1.35f, maxLines: Int = Int.MAX_VALUE) {
    BasicText(text, modifier, maxLines = maxLines, overflow = TextOverflow.Ellipsis,
        style = TextStyle(color = colour, fontSize = size.sp, fontWeight = weight, lineHeight = (size * leading).sp))
}

/**
 * The glass text stands on here. Dark glass at the usual tint lets a bright planet through until white letters on it
 * read at 2:1, so in the dark it is as opaque as iOS's Tinted setting makes it, which keeps them above 4.5:1.
 */
internal fun atlasGlass(dark: Boolean, toolbar: Boolean): Glass = when {
    !dark -> if (toolbar) Glass.Toolbar else Glass.Regular
    toolbar -> Glass(GlassStyle.toolbar(dark = true, tintAmount = 100f))
    else -> Glass(GlassStyle.inApp(dark = true, tintAmount = 100f))
}

/** The planet's name, as large as [size] and never wider than its column. It grows less than other text, being large already. */
@Composable
internal fun PlanetName(planet: Planet, size: Int, ink: AtlasInk) {
    val scale = LocalDensity.current.fontScale
    val largest = (size * minOf(scale, 1.2f) / scale).sp
    BasicText(planet.title, Modifier.semantics { heading() }.testTag("planet-name"), maxLines = 1, softWrap = false,
        autoSize = TextAutoSize.StepBased(minFontSize = minOf(18f, largest.value).sp, maxFontSize = largest, stepSize = 1.sp),
        style = TextStyle(color = ink.ink, fontSize = largest, fontWeight = FontWeight.SemiBold, letterSpacing = (-.02f).em, lineHeight = 1.12.em))
}

@Composable
private fun StepButton(by: Int, enabled: Boolean, ink: AtlasInk, onStep: (Int) -> Unit) {
    Box(Modifier.size(48.dp).testTag(if (by < 0) "planet-previous" else "planet-next").keyboardRing(ink.ink).clip(CircleShape)
        .clickable(enabled, role = Role.Button) { onStep(by) }
        .semantics { contentDescription = if (by < 0) "Previous planet" else "Next planet" }, contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(20.dp)) {
            val x = size.width * if (by < 0) .62f else .38f
            val tip = size.width * if (by < 0) .34f else .66f
            val colour = ink.ink.copy(alpha = if (enabled) 1f else .35f)
            val w = 2.dp.toPx()
            drawLine(colour, Offset(x, size.height * .2f), Offset(tip, size.height / 2f), w, StrokeCap.Round)
            drawLine(colour, Offset(tip, size.height / 2f), Offset(x, size.height * .8f), w, StrokeCap.Round)
        }
    }
}

/**
 * Where the planet is from the Sun, and the way to every other planet: by name where there is room (the four
 * rocky ones, then the four giants), otherwise as a row of dots, larger for larger planets, to tap or slide along.
 */
@Composable
internal fun PlanetChooser(selected: Planet, named: Boolean, dots: Dp, ink: AtlasInk, onChoose: (Planet) -> Unit, onStep: (Int) -> Unit) {
    val accent = ink.accent(selected)
    if (named) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Words(selected.place, 20, ink.quiet, Modifier.weight(1f))
            StepButton(-1, selected.ordinal > 0, ink, onStep)
            StepButton(1, selected.ordinal < Planet.entries.lastIndex, ink, onStep)
        }
        Column(Modifier.selectableGroup().padding(top = 8.dp)) {
            for (row in Planet.entries.chunked(4)) Row {
                for (planet in row) {
                    val on = planet == selected
                    Box(Modifier.weight(1f).heightIn(min = 48.dp).testTag("planet-${planet.name.lowercase()}").keyboardRing(ink.ink, 12.dp)
                        .clip(RoundedCornerShape(12.dp)).selectable(on, role = Role.Tab) { onChoose(planet) },
                        contentAlignment = Alignment.CenterStart) {
                        Words(planet.title, 16, if (on) accent else ink.quiet, weight = if (on) FontWeight.SemiBold else FontWeight.Normal, maxLines = 1)
                    }
                }
            }
        }
        return
    }
    Words(selected.place, 16, ink.quiet)
    // The button's glyph, not its touch area, lines up with the text above.
    Row(Modifier.offset(x = (-14).dp).wrapContentWidth(Alignment.Start, unbounded = true), verticalAlignment = Alignment.CenterVertically) {
        StepButton(-1, selected.ordinal > 0, ink, onStep)
        val choose by rememberUpdatedState(onChoose)
        Canvas(Modifier.size(width = dots, height = 48.dp).testTag("planet-index")
            .semantics {
                contentDescription = "Planet"
                stateDescription = "${selected.title}, ${selected.ordinal + 1} of ${Planet.entries.size}"
                progressBarRangeInfo = ProgressBarRangeInfo(selected.ordinal.toFloat(), 0f..7f, 6)
                setProgress { value -> choose(Planet.entries[value.roundToInt().coerceIn(0, 7)]); true }
            }
            .pointerInput(Unit) {
                awaitEachGesture {
                    fun pick(x: Float) = choose(Planet.entries[(x / size.width * 8).toInt().coerceIn(0, 7)])
                    val down = awaitFirstDown()
                    down.consume()
                    pick(down.position.x)
                    while (true) {
                        val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) break
                        change.consume()
                        pick(change.position.x)
                    }
                }
            }) {
            val pitch = size.width / 8f
            for (planet in Planet.entries) {
                val on = planet == selected
                // The cube root keeps Mercury visible beside Jupiter.
                val r = 5.5.dp.toPx() * (planet.diameterKm / 142_984f).pow(1f / 3f)
                val centre = Offset(pitch * (planet.ordinal + .5f), size.height / 2f)
                drawCircle(if (on) accent else ink.ink.copy(alpha = .6f), r, centre)
                if (on) drawCircle(accent, r + 4.dp.toPx(), centre, style = Stroke(1.5.dp.toPx()))
            }
        }
        StepButton(1, selected.ordinal < Planet.entries.lastIndex, ink, onStep)
    }
}

/** The magnifier's zoom, the drift, the theme and, where there is another screen, the way to it, on one piece of glass. */
@Composable
internal fun ControlRail(magnification: Float, moving: Boolean, motionAllowed: Boolean, ink: AtlasInk, modifier: Modifier = Modifier,
                         onZoom: (Int) -> Unit, onMotion: (Boolean) -> Unit, onDark: (Boolean) -> Unit, onSwitchScreen: (() -> Unit)?) {
    val density = LocalDensity.current
    Column(modifier.glassEffect(remember(ink.dark) { atlasGlass(ink.dark, toolbar = true) }, CapsuleShape).padding(vertical = 4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        RailButton("zoom-in", ink, { onZoom(1) }, Modifier.semantics { contentDescription = "Increase magnification" }) { plus(it, upright = true) }
        // Like the bar's labels it stops growing early: wider, the rail would lie over the planet's name on a phone.
        CompositionLocalProvider(LocalDensity provides Density(density.density, minOf(density.fontScale, 1.3f))) {
            Words("${(magnification * 10).roundToInt() / 10f}×", 14, ink.ink, Modifier.padding(horizontal = 6.dp).testTag("zoom-value")
                .semantics { contentDescription = "Magnification ${(magnification * 100).roundToInt()} percent" }, FontWeight.SemiBold, maxLines = 1)
        }
        RailButton("zoom-out", ink, { onZoom(-1) }, Modifier.semantics { contentDescription = "Decrease magnification" }) { plus(it, upright = false) }
        RailSwitch("motion", "Motion", moving, motionAllowed, if (moving) "On" else "Reduced", ink, onMotion) { if (moving) pause(it) else play(it) }
        RailSwitch("theme", "Dark theme", ink.dark, true, if (ink.dark) "On" else "Off", ink, onDark) { if (ink.dark) sun(it) else crescent(it) }
        if (onSwitchScreen != null) RailButton("switch-screen", ink, onSwitchScreen, Modifier.semantics { contentDescription = "Open the planets app" }) { leave(it) }
    }
}

@Composable
private fun RailButton(tag: String, ink: AtlasInk, onClick: () -> Unit, modifier: Modifier, glyph: DrawScope.(Color) -> Unit) {
    Box(Modifier.size(48.dp).testTag(tag).keyboardRing(ink.ink).clip(CircleShape).clickable(role = Role.Button, onClick = onClick).then(modifier),
        contentAlignment = Alignment.Center) { Canvas(Modifier.size(22.dp)) { glyph(ink.ink) } }
}

@Composable
private fun RailSwitch(tag: String, name: String, on: Boolean, enabled: Boolean, state: String, ink: AtlasInk, onChange: (Boolean) -> Unit,
                       glyph: DrawScope.(Color) -> Unit) {
    Box(Modifier.size(48.dp).testTag(tag).keyboardRing(ink.ink).clip(CircleShape)
        .toggleable(on, enabled = enabled, role = Role.Switch, onValueChange = onChange)
        .semantics { contentDescription = name; stateDescription = state }, contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(22.dp)) { glyph(if (enabled) ink.ink else ink.ink.copy(alpha = .4f)) }
    }
}

private fun DrawScope.plus(colour: Color, upright: Boolean) {
    val w = 2.dp.toPx()
    drawLine(colour, Offset(size.width * .16f, center.y), Offset(size.width * .84f, center.y), w, StrokeCap.Round)
    if (upright) drawLine(colour, Offset(center.x, size.height * .16f), Offset(center.x, size.height * .84f), w, StrokeCap.Round)
}

private fun DrawScope.pause(colour: Color) {
    for (x in listOf(.34f, .66f)) drawLine(colour, Offset(size.width * x, size.height * .22f), Offset(size.width * x, size.height * .78f), 3.dp.toPx(), StrokeCap.Round)
}

private fun DrawScope.play(colour: Color) {
    drawPath(Path().apply {
        moveTo(size.width * .30f, size.height * .18f); lineTo(size.width * .82f, center.y); lineTo(size.width * .30f, size.height * .82f); close()
    }, colour)
}

/** A page with an arrow leaving it. */
private fun DrawScope.leave(colour: Color) {
    val w = 2.dp.toPx()
    val (a, b, far) = Triple(size.width * .16f, size.width * .80f, size.width * .88f)
    val page = Path().apply { moveTo(size.width * .46f, size.height - b); lineTo(a, size.height - b); lineTo(a, size.height - a); lineTo(b, size.height - a); lineTo(b, size.height * .54f) }
    drawPath(page, colour, style = Stroke(w, cap = StrokeCap.Round))
    drawLine(colour, Offset(size.width * .48f, size.height * .52f), Offset(far, size.height - far), w, StrokeCap.Round)
    drawLine(colour, Offset(size.width * .62f, size.height - far), Offset(far, size.height - far), w, StrokeCap.Round)
    drawLine(colour, Offset(far, size.height * .38f), Offset(far, size.height - far), w, StrokeCap.Round)
}

private fun DrawScope.sun(colour: Color) {
    drawCircle(colour, size.width * .19f, style = Stroke(2.dp.toPx()))
    for (i in 0 until 8) rotate(i * 45f) {
        drawLine(colour, Offset(center.x, size.height * .04f), Offset(center.x, size.height * .14f), 2.dp.toPx(), StrokeCap.Round)
    }
}

private fun DrawScope.crescent(colour: Color) {
    fun disc(centre: Offset, r: Float) = Path().apply { addOval(androidx.compose.ui.geometry.Rect(centre, r)) }
    val r = size.width * .40f
    val moon = Path().apply { op(disc(center, r), disc(center + Offset(r * .62f, -r * .42f), r * .86f), PathOperation.Difference) }
    drawPath(moon, colour, style = Stroke(2.dp.toPx()))
}

/** What the card says in a scene: a title, a fact, and what the card itself does. */
@Immutable
internal class CardText(val title: String, val fact: String, val about: String?)

/** [scale]: the length of ten of Earth's distances from the Sun, ruled above the Lines scene's words. */
@Composable
internal fun AtlasCard(text: CardText, ink: AtlasInk, scale: Dp?, modifier: Modifier = Modifier) {
    Column(modifier.testTag("glass-note").glassEffect(remember(ink.dark) { atlasGlass(ink.dark, toolbar = false) }.interactive(), RoundedCornerShape(28.dp))
        .semantics(mergeDescendants = true) {}.padding(horizontal = 24.dp, vertical = 16.dp)) {
        Words(text.title, 18, ink.ink, weight = FontWeight.SemiBold)
        if (scale != null) Canvas(Modifier.padding(top = 8.dp, bottom = 4.dp).size(scale, 10.dp)) {
            val w = 2.dp.toPx()
            drawLine(ink.ink, Offset(0f, center.y), Offset(size.width, center.y), w)
            for (i in 0..10) {
                val x = w / 2 + (size.width - w) * i / 10f
                val half = size.height * if (i % 5 == 0) .5f else .25f
                drawLine(ink.ink, Offset(x, center.y - half), Offset(x, center.y + half), if (i % 5 == 0) w else w / 2)
            }
        }
        Words(text.fact, 15, ink.onGlass, Modifier.padding(top = 2.dp))
        if (text.about != null) Words(text.about, 15, ink.onGlass, Modifier.padding(top = 2.dp))
    }
}

/** A tab's picture, drawn on 18 dp in the height of its old glyph's line, so the bar's labels stay where they were. */
@Composable
internal fun SceneGlyph(index: Int, colour: Color) {
    if (index == 1) { Words("Aa", 18, colour, leading = 1.4f); return }
    val line = with(LocalDensity.current) { (18 * 1.4f).sp.toDp() }
    Canvas(Modifier.size(width = 22.dp, height = line)) {
        val w = 1.7.dp.toPx()
        if (index == 0) {
            drawCircle(colour, 5.5.dp.toPx(), style = Stroke(w))
            rotate(-24f) {
                val ring = Size(21.dp.toPx(), 7.dp.toPx())
                // The ring passes behind the planet: only its near half and its ends show.
                drawArc(colour, -28f, 236f, false, center - Offset(ring.width / 2, ring.height / 2), ring, style = Stroke(w, cap = StrokeCap.Round))
            }
        } else {
            for (r in listOf(3.4f, 8.6f)) drawCircle(colour, r.dp.toPx(), style = Stroke(w))
            drawCircle(colour, 2.4.dp.toPx(), center + Offset(8.6.dp.toPx() * .82f, -8.6.dp.toPx() * .57f))
        }
    }
}

@Composable
internal fun MagnifierGlyph(colour: Color) = Canvas(Modifier.size(24.dp)) {
    val r = size.minDimension * .34f
    val c = Offset(size.width * .44f, size.height * .44f)
    drawCircle(colour, r, c, style = Stroke(2.2.dp.toPx()))
    drawLine(colour, c + Offset(r * .72f, r * .72f), Offset(size.width * .9f, size.height * .9f), 2.6.dp.toPx())
}
