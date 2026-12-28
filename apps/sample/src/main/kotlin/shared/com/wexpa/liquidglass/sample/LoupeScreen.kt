package com.wexpa.liquidglass.sample

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.animate
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusTarget
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.key.*
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.wexpa.liquidglass.*
import kotlinx.coroutines.launch
import kotlin.math.ceil
import kotlin.math.roundToInt

private val Scenes = listOf("Planets", "Type", "Lines")
private val BarHeight = 62.dp
private val BarBottom = 24.dp
private val BarGap = 8.dp

/** Normalized canvas coordinates: independent of sidebars, DPI and window resizing. */
internal fun boundedLens(position: Offset, size: IntSize, radius: Float, margin: Float): Offset {
    fun axis(value: Float, extent: Int): Float {
        val inset = (radius + margin).coerceAtMost(extent / 2f)
        return value.coerceIn(inset, (extent - inset).coerceAtLeast(inset))
    }
    return Offset(axis(position.x, size.width), axis(position.y, size.height))
}

/**
 * What the magnifier rests on when nobody has moved it, from the planet's centre in planet radii: the
 * crater, the spot or the rings that each picture is known by. Read off our own renders.
 */
private val Planet.sight: Offset get() = when (this) {
    Planet.Mercury -> Offset(.03f, -.31f)
    Planet.Venus -> Offset(-.35f, -.38f)
    Planet.Earth -> Offset(.10f, -.15f)
    Planet.Mars -> Offset(-.22f, .38f)
    Planet.Jupiter -> Offset(0f, .335f)
    Planet.Saturn -> Offset(-1.10f, .42f)
    Planet.Uranus -> Offset(-.26f, .17f)
    Planet.Neptune -> Offset(.28f, -.10f)
}

/** The three arrangements: text beside the planet in large type, beside it in small type, or above it. */
internal enum class AtlasShape { Wide, Side, Tall }

/** Where everything goes in a window of [width] x [height] with [scale] times the usual text size. */
@Immutable
internal class AtlasLayout(val width: Dp, val height: Dp, val scale: Float, val inset: PaddingValues) {
    val shape = when {
        width >= 720.dp && height >= 600.dp && width >= height && scale <= 1.5f -> AtlasShape.Wide
        width > height * 1.15f -> AtlasShape.Side
        else -> AtlasShape.Tall
    }
    val top = inset.calculateTopPadding()
    val barTop = height - inset.calculateBottomPadding() - BarBottom - BarHeight
    val textMargin = if (shape == AtlasShape.Wide) 64.dp else 24.dp
    val textStart = textMargin + inset.calculateLeftPadding(LayoutDirection.Ltr)
    /** The name's column. The control rail stands beside it on a tall window. */
    val textWidth = when (shape) {
        AtlasShape.Wide -> 352.dp
        AtlasShape.Side -> (width * .42f).coerceIn(240.dp, 320.dp)
        AtlasShape.Tall -> (width - 24.dp - 16.dp - 56.dp - 8.dp).coerceAtLeast(120.dp)
    }
    val cardWidth = if (shape == AtlasShape.Tall) minOf(width - 32.dp, 420.dp) else minOf(textWidth, 330.dp)
    /** An estimate, for composing the picture round texts that are measured later. */
    private fun lines(letters: Int, size: Int, room: Dp) = ceil(letters * .5f * size * scale / room.value)
    /** The height of the name, the place and the chooser. */
    private val header = if (shape == AtlasShape.Wide) 260.dp
        else (44 * 1.12f * minOf(scale, 1.2f) + 16 * 1.35f * scale * lines(20, 16, textWidth) + 48).dp
    /** The dots of the small chooser: 24 dp for each planet where the control rail leaves them. */
    val dots = if (textWidth >= 264.dp) 192.dp else 184.dp
    private val cardLines = barTop - top - 16.dp - header - 12.dp - 32.dp - (18 * 1.35f * scale).dp
    /** On a short window the card first drops the sentence about itself, then goes. */
    val cardFits = shape != AtlasShape.Side || cardLines >= (15 * 1.35f * scale + 2).dp
    val cardExplains = when (shape) {
        AtlasShape.Wide -> true
        AtlasShape.Side -> cardLines >= (15 * 1.35f * scale * 3 + 4).dp
        AtlasShape.Tall -> scale <= 1.5f
    }
    private val cardTop = (cardWidth - 48.dp).let { room ->
        val body = lines(28, 15, room) + if (cardExplains) lines(34, 15, room) else 0f
        barTop - 16.dp - (36 + 1.35f * scale * (18 * lines(18, 18, room) + 15 * body)).dp
    }
    /** Where the page fades to its ground, behind the card on a tall window and behind the bar on the others. */
    val fade = if (shape == AtlasShape.Tall) minOf(height * .66f, cardTop - 40.dp) to minOf(height * .86f, cardTop + 40.dp) else height * .66f to height * .86f
    /** Where the page's own text ends: from the start on a wide window, from the top on a tall one. */
    val textEnd = if (shape == AtlasShape.Tall) top + 16.dp + header else textStart + textWidth

    /** The Type page's letters: as wide as the page, but on a short window low enough to leave the card their sentence. */
    val letters = ((width - textMargin * 2).coerceAtLeast(1.dp) * .245f).let { if (shape == AtlasShape.Side) minOf(it, height * .30f) else it }
    val lettersTop = if (shape == AtlasShape.Side) .05f else .14f

    val lens: Dp = minOf(if (shape == AtlasShape.Wide) 224.dp else 200.dp, minOf(width, height) * .42f)

    /** The planet's centre and radius in dp. */
    fun planet(planet: Planet): Pair<DpOffset, Dp> {
        val beside = textStart + textWidth
        if (planet == Planet.Saturn) return when (shape) {
            // Its rings reach 2.1 radii to each side, and stay clear of the planets' names.
            AtlasShape.Wide -> minOf(height * .32f, width * .20f).let { DpOffset(maxOf(width * .76f, beside + it * 2.1f), height * .45f) to it }
            AtlasShape.Side -> (height * .36f).let { DpOffset(maxOf(width * .72f, beside + it * 1.1f), height * .42f) to it }
            AtlasShape.Tall -> (width * .36f).let { DpOffset(width * .56f, (top + 16.dp + header + cardTop) / 2) to it }
        }
        return when (shape) {
            AtlasShape.Wide -> (height * .55f).let { DpOffset(maxOf(width * .71f, beside + 24.dp + it), height * .57f) to it }
            AtlasShape.Side -> (height * .72f).let { DpOffset(maxOf(width * .70f, beside + 8.dp + it), height * .60f) to it }
            AtlasShape.Tall -> (width * .76f).coerceAtMost(height * .5f).let { DpOffset(width * .58f, top + header + 24.dp + it) to it }
        }
    }

    val orbits = when (shape) {
        AtlasShape.Tall -> OrbitPlan(.5f, (textEnd + cardTop) / 2 / height, width * .80f / 30.1f)
        else -> OrbitPlan(.68f, if (shape == AtlasShape.Wide) .46f else .42f, width * .46f / 30.1f)
    }

    /** The magnifier's own place in a scene, clear of the bar, the card, the text and the control rail. */
    fun lensHome(scene: Int, planet: Planet): DpOffset {
        val at = when (scene) {
            0 -> planet(planet).let { (centre, r) -> DpOffset(centre.x + r * planet.sight.x, centre.y + r * planet.sight.y) }
            // On the last letters of a name.
            1 -> when (shape) {
                AtlasShape.Tall -> DpOffset(width * .56f, height * .32f)
                AtlasShape.Side -> DpOffset(textMargin + letters * 2.6f, height * .28f)
                AtlasShape.Wide -> DpOffset(textMargin + letters * 2.6f, height * .36f)
            }
            else -> DpOffset(width * orbits.sunX, height * orbits.sunY)
        }
        val r = lens / 2
        val floor = (if (shape == AtlasShape.Tall) cardTop else barTop) - 12.dp - r
        val left = if (shape == AtlasShape.Tall || scene == 1) 0.dp else textStart + textWidth
        return DpOffset(at.x.coerceIn(left + r, maxOf(left + r, width - 72.dp - r)), at.y.coerceAtMost(floor))
    }
}

private val OffsetSaver = listSaver<MutableState<Offset?>, Float>({ s -> s.value?.let { listOf(it.x, it.y) } ?: emptyList() },
    { mutableStateOf(if (it.size == 2) Offset(it[0], it[1]) else null) })

/**
 * Atlas Studio, shared by Android, the desktop and the web: a planet that fills the window and a clear glass
 * magnifier to drag across it. The tab bar is the only scene switcher: Planets, Type (the planets' names in
 * letters as wide as the page) and Lines (their orbits to one scale). The round button puts the magnifier
 * away, and brings it back over the planet's best-known feature.
 *
 * The theme follows the system until it is toggled; [startDark] fixes it for captures. The scenes drift
 * slowly. [animateBackdrop] = false stops that (tests, screenshots), as does Reduce Motion, and it rests while
 * the window is hidden. Optional diagnostics report untransformed navigation bounds in root pixels and actual
 * scene-selection callbacks; they do not control the library's input, material or animation. [onSwitchScreen]
 * adds a button that leaves for the app's other screen, where there is no system back.
 */
@Composable
fun LoupeScreen(reduceMotion: Boolean = false, modifier: Modifier = Modifier,
                loupeStyle: GlassStyle = GlassStyle.clearLens(1.4f).copy(specular = .55f, bevel = 2.dp, contactShadow = .35f), initialScene: Int = 0,
                onNavigationLayout: ((Rect) -> Unit)? = null,
                onSceneObserved: ((Int) -> Unit)? = null,
                animateBackdrop: Boolean = true,
                startDark: Boolean? = null,
                initialPlanet: Planet = Planet.Jupiter,
                onDarkChange: ((Boolean) -> Unit)? = null,
                onSwitchScreen: (() -> Unit)? = null) {
    val scope = rememberCoroutineScope()
    var scene by rememberSaveable { mutableIntStateOf(initialScene.coerceIn(0, 2)) }
    var motion by rememberSaveable { mutableStateOf(true) }
    var chosenDark by rememberSaveable { mutableStateOf(startDark) }
    var magnification by rememberSaveable { mutableFloatStateOf(1.8f) }
    var lensVisible by rememberSaveable { mutableStateOf(true) }
    // In shares of the window, so that it survives rotation and resizing; null is the magnifier's own place.
    var lensAt by rememberSaveable(saver = OffsetSaver) { mutableStateOf<Offset?>(null) }
    val carousel = rememberSaveable(saver = listSaver({ listOf(it.selected.ordinal) }, { PlanetCarousel(Planet.entries[it[0]]) })) { PlanetCarousel(initialPlanet) }
    val drift = rememberSaveable(saver = listSaver({ listOf(it.typeAt) }, { AtlasDrift(it[0]) })) { AtlasDrift(initialPlanet.ordinal.toFloat()) }

    // Honor later host accessibility changes; the in-app toggle can always reduce further.
    val moving = motion && !reduceMotion
    val dark = chosenDark ?: isSystemInDarkTheme()
    val ink = remember(dark) { AtlasInk(dark) }
    val planet = carousel.selected
    val accent = ink.accent(planet)
    LaunchedEffect(dark) { onDarkChange?.invoke(dark) }

    if (moving && animateBackdrop) {
        val lifecycle = LocalLifecycleOwner.current.lifecycle
        LaunchedEffect(lifecycle) {
            // A minimised window, a hidden browser tab and an app in the background are all stopped.
            lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
                val clock = DriftClock(withFrameNanos { it })
                while (true) withFrameNanos { now ->
                    val drifted = clock.step(now)
                    if (drifted > 0f) {
                        drift.seconds += drifted
                        if (scene == 1) drift.typeAt += drifted * TypeDrift
                    }
                }
            }
        }
    }

    val choose: (Planet) -> Unit = { target ->
        carousel.choose(target, scope, moving)
        val from = drift.typeAt
        // The nearest pass of that planet: the page repeats every eight.
        val to = target.ordinal + 8f * ((from - target.ordinal) / 8f).roundToInt()
        if (moving && scene == 1) scope.launch { animate(from, to, animationSpec = AtlasMotion.Arrive) { v, _ -> drift.typeAt = v } }
        else drift.typeAt = to
    }
    val step: (Int) -> Unit = { by -> Planet.entries.getOrNull(planet.ordinal + by)?.let(choose) }
    val zoom: (Int) -> Unit = { by -> magnification = ((magnification * 10).roundToInt() + by).coerceIn(10, 25) / 10f }
    val selectScene: (Int) -> Unit = { scene = it; onSceneObserved?.invoke(it) }

    val keyboard = remember { mutableStateOf(false) }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    val press = remember(ink) { PressShade(ink.ink.copy(alpha = .14f)) }
    // Around the theme, not in it: glass content is composed in the theme's overlay, and its unused keys come here.
    // The page is one drawing, with the planet, its features and the magnifier at places of their own: it is not mirrored.
    CompositionLocalProvider(LocalKeyboardInUse provides keyboard, LocalIndication provides press,
        LocalLayoutDirection provides LayoutDirection.Ltr) { Box(modifier.fillMaxSize().pointerInput(Unit) {
        awaitPointerEventScope { while (true) if (awaitPointerEvent(PointerEventPass.Initial).type == PointerEventType.Press) keyboard.value = false }
    }.onPreviewKeyEvent { keyboard.value = true; false }.onKeyEvent { event ->
        if (event.type != KeyEventType.KeyDown) return@onKeyEvent false
        when (event.key) {
            Key.DirectionLeft -> step(-1)
            Key.DirectionRight -> step(1)
            Key.Plus, Key.Equals, Key.NumPadAdd -> zoom(1)
            Key.Minus, Key.NumPadSubtract -> zoom(-1)
            else -> return@onKeyEvent false
        }
        true
    }.focusRequester(focus).focusTarget(), propagateMinConstraints = true) {
        LiquidGlassTheme(dark = dark, background = ink.ground) {
            BoxWithConstraints(Modifier.fillMaxSize().testTag("atlas-canvas")) {
                val density = LocalDensity.current
                val insets = WindowInsets.safeDrawing.asPaddingValues()
                val viewport = IntSize(constraints.maxWidth, constraints.maxHeight)
                val layout = remember(maxWidth, maxHeight, density.fontScale, insets.calculateTopPadding(), insets.calculateBottomPadding()) {
                    AtlasLayout(maxWidth, maxHeight, density.fontScale, insets)
                }
                val release by rememberUpdatedState { projected: Float ->
                    carousel.release(projected, scope, moving)
                    // A swipe is a choice like any other, so the Type page follows it.
                    drift.typeAt = carousel.selected.ordinal.toFloat()
                }
                AtlasBackdrop(scene, carousel, drift, ink, layout, Modifier.pageDrag(scene, carousel, drift, viewport) { release(it) })
                // The page's text is under the magnifier, which shows it enlarged; the card and the controls are over it.
                val stack = remember { TextStack() }
                if (scene != 1) AtlasHeader(planet, ink, layout, stack, choose, step)
                // Under the other glass: a lens shows the page and not the glass it lies on, so over the card it would
                // cut a hole in it. It stays composed while it is away, because glass is drawn in the order it arrives.
                Magnifier(loupeStyle, magnification, lensVisible, layout, viewport, ink, at = { lensAt }, home = layout.lensHome(scene, planet),
                    onMove = { lensAt = it }, onZoom = zoom)
                AtlasNote(scene, planet, ink, layout, stack, moving)
                ControlRail(magnification, moving, !reduceMotion, ink,
                    Modifier.align(if (layout.shape == AtlasShape.Wide) Alignment.CenterEnd else Alignment.TopEnd)
                        .safeDrawingPadding().padding(if (layout.shape == AtlasShape.Wide) 24.dp else 16.dp),
                    onZoom = zoom, onMotion = { motion = it }, onDark = { chosenDark = it }, onSwitchScreen = onSwitchScreen)

                // The bar's size and place are measured by the motion capture and the replay: keep them.
                val barStyle = GlassTabBarStyle.Calm(dark).copy(height = BarHeight)
                val maxBar = maxWidth - 32.dp - BarHeight - BarGap
                val barWidth = minOf(300.dp, maxBar).coerceAtLeast(180.dp)
                Row(Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = BarBottom),
                    verticalAlignment = Alignment.CenterVertically) {
                    GlassTabBar(Scenes.size, scene, selectScene,
                        modifier = Modifier.width(barWidth).testTag("atlas-navigation").onGloballyPositioned { onNavigationLayout?.invoke(it.boundsInRoot()) },
                        style = barStyle, motionEnabled = moving,
                        trailingAccessory = GlassTabBarAccessory(BarHeight, gap = BarGap, yieldsToLens = true)) { index, selected ->
                        // As iOS's do, the labels stop growing where they would leave the bar; a held tab shows itself large.
                        CompositionLocalProvider(LocalDensity provides Density(density.density, minOf(density.fontScale, 1.3f))) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                SceneGlyph(index, if (selected) accent else ink.ink)
                                Words(Scenes[index], 10, if (selected) accent else ink.ink, weight = FontWeight.SemiBold, leading = 1.4f)
                            }
                        }
                    }
                    Spacer(Modifier.width(BarGap))
                    Box(Modifier.size(BarHeight).testTag("lens-toggle")
                        .glassEffect(Glass(barStyle.bar, light = barStyle.light), CircleShape).keyboardRing(ink.ink)
                        .clip(CircleShape).clickable(role = Role.Switch) {
                            // Brought back where there is something to look at, wherever it was left.
                            if (!lensVisible) { lensAt = null; drift.linesPan = Offset.Zero }
                            lensVisible = !lensVisible
                        }
                        .semantics { contentDescription = if (lensVisible) "Hide magnifier" else "Show magnifier" },
                        contentAlignment = Alignment.Center) { MagnifierGlyph(if (lensVisible) accent else ink.ink) }
                }
            }
        }
    } }
}

/** Planets the Type page passes in a second. */
private const val TypeDrift = .03f

/**
 * How long the backdrop has drifted between frames, from the time of the first on, [last].
 *
 * On Linux a frame drawn at once is timed by another clock, and the next one by the first again. A step back or a long one may be that: it adds
 * nothing, and the time to count from stays until the next frame says the same.
 */
internal class DriftClock(private var last: Long) {
    private var odd = false

    /** The seconds to drift on by at [now]; 0 until [AtlasMotion.DriftStep] has passed. */
    fun step(now: Long): Float {
        val passed = (now - last) / 1e9f
        if (passed in 0f..OtherClockSeconds) {
            odd = false
            if (passed < AtlasMotion.DriftStep) return 0f
            last = now
            return passed.coerceAtMost(.1f)
        }
        if (odd) last = now
        odd = !odd
        return 0f
    }

    private companion object { const val OtherClockSeconds = .5f }
}

/** Drags the page itself: a swipe between planets, a scroll through the Type page, a push of the Lines drawing. */
private fun Modifier.pageDrag(scene: Int, carousel: PlanetCarousel, drift: AtlasDrift, viewport: IntSize,
                              onRelease: (Float) -> Unit): Modifier = pointerInput(scene, viewport) {
    val page = viewport.width.coerceAtLeast(1) * PageWidth
    val velocity = VelocityTracker()
    fun release() { if (scene == 0) onRelease(carousel.shift + velocity.calculateVelocity().x * .18f / page) }
    detectDragGestures(onDragStart = { velocity.resetTracking() }, onDragEnd = ::release, onDragCancel = ::release) { change, amount ->
        change.consume()
        velocity.addPosition(change.uptimeMillis, change.position)
        when (scene) {
            0 -> carousel.drag(amount.x / page)
            1 -> drift.typeAt -= amount.y / (viewport.width * .5f)
            else -> drift.linesPan = (drift.linesPan + amount).let {
                Offset(it.x.coerceIn(-viewport.width * .4f, viewport.width * .4f), it.y.coerceIn(-viewport.height * .4f, viewport.height * .4f))
            }
        }
    }
}

@Composable
private fun AtlasBackdrop(scene: Int, carousel: PlanetCarousel, drift: AtlasDrift, ink: AtlasInk, layout: AtlasLayout, modifier: Modifier) {
    val planet = carousel.selected
    Box(modifier.fillMaxSize().semantics { contentDescription = when (scene) {
        0 -> "${planet.title}, our own render"
        1 -> "${planet.title}. ${planet.sentence()}"
        else -> "The orbits of the eight planets, their distances to one scale"
    } }) {
        when (scene) {
            0 -> PlanetsBackdrop(carousel, drift, ink) { p, size ->
                val (centre, radius) = layout.planet(p)
                val unit = size.width / layout.width.value
                Offset(centre.x.value * unit, centre.y.value * unit) to radius.value * unit
            }
            1 -> TypeBackdrop(planet, drift, ink, layout.width, layout.textMargin, layout.letters, layout.lettersTop,
                // Clear of the control rail on a phone.
                sentence = if (layout.shape == AtlasShape.Tall) layout.textWidth + 8.dp else minOf(layout.width - layout.textMargin * 2, 620.dp))
            else -> LinesBackdrop(planet, drift, ink, layout.orbits, layout.textEnd, above = layout.shape == AtlasShape.Tall)
        }
        Canvas(Modifier.fillMaxSize()) {
            if (scene == 2) drawClearing(ink, layout.textEnd.toPx(), above = layout.shape == AtlasShape.Tall)
            // The light ground is close to the light planets, so less of it does, except on a phone, where the card and
            // the whole bar lie on the planet.
            val strength = if (scene == 1) .80f else if (ink.dark) .74f else if (layout.shape == AtlasShape.Tall) .60f else .35f
            drawFade(ink, strength, layout.fade.first.toPx(), layout.fade.second.toPx())
        }
    }
}

/** The heights in px of the header and the card, which stand under one another without being in one column (see [LoupeScreen]). */
private class TextStack {
    var header by mutableIntStateOf(0)
    var card by mutableIntStateOf(0)
}

private val AtlasLayout.cardGap get() = if (shape == AtlasShape.Wide) 24.dp else 12.dp

/** Where the page's text begins: a wide window centres the header and the card together, the others start at the top. */
private fun BoxScope.textPlace(layout: AtlasLayout): Modifier = if (layout.shape == AtlasShape.Wide)
    Modifier.align(Alignment.CenterStart).safeDrawingPadding().padding(start = layout.textMargin, top = 16.dp, bottom = BarBottom)
else Modifier.align(Alignment.TopStart).safeDrawingPadding().padding(start = layout.textMargin, top = 16.dp)

/** The name and the chooser. The Type scene is made of names already and has neither. */
@Composable
private fun BoxScope.AtlasHeader(planet: Planet, ink: AtlasInk, layout: AtlasLayout, stack: TextStack, choose: (Planet) -> Unit, step: (Int) -> Unit) {
    val wide = layout.shape == AtlasShape.Wide
    Column(textPlace(layout).offset { IntOffset(0, if (wide) -(layout.cardGap.roundToPx() + stack.card) / 2 else 0) }
        .onSizeChanged { stack.header = it.height }.width(layout.textWidth)) {
        PlanetName(planet, if (wide) 92 else 44, ink)
        PlanetChooser(planet, wide, layout.dots, ink, choose, step)
    }
}

/** The card, with what it says in this scene. */
@Composable
private fun BoxScope.AtlasNote(scene: Int, planet: Planet, ink: AtlasInk, layout: AtlasLayout, stack: TextStack, moving: Boolean) {
    if (!layout.cardFits) return
    val text = when (scene) {
        0 -> CardText(planet.highlight, planet.detail, "Drag this card and watch its edge.")
        1 -> CardText("Two kinds of glass", "This card frosts the words behind it.", "The magnifier keeps them sharp.")
        else -> CardText("Distances to scale", "Ten times Earth's distance from the Sun.", "Drag this card along the lines.")
    }.let { if (layout.cardExplains) it else CardText(it.title, it.fact, null) }
    val scale = if (scene == 2) layout.orbits.unit * 10 else null
    val place = when {
        layout.shape == AtlasShape.Tall -> Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = BarBottom + BarHeight + 16.dp)
        scene == 1 -> Modifier.align(Alignment.BottomStart).safeDrawingPadding()
            .padding(start = layout.textMargin, bottom = if (layout.width >= 1200.dp) BarBottom else BarBottom + BarHeight + 16.dp)
        else -> textPlace(layout).offset {
            val below = stack.header + layout.cardGap.roundToPx()
            IntOffset(0, if (layout.shape == AtlasShape.Wide) below / 2 else below)
        }
    }
    DraggableCard(place.onSizeChanged { stack.card = it.height }, layout, moving) { AtlasCard(text, ink, scale, Modifier.width(layout.cardWidth)) }
}

/** Moves [content] with the finger, a little behind it: the lag is a pull, and the glass stretches with it. */
@Composable
private fun DraggableCard(modifier: Modifier, layout: AtlasLayout, moving: Boolean, content: @Composable () -> Unit) {
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    // In dp from its own place, and bounded where it is drawn, so a rotation cannot lose it.
    var target by rememberSaveable(saver = OffsetSaver) { mutableStateOf<Offset?>(null) }
    val drawn = remember { Animatable(target ?: Offset.Zero, Offset.VectorConverter) }
    var home by remember { mutableStateOf(Rect.Zero) }
    fun bounded(offset: Offset): Offset = with(density) {
        if (home.isEmpty) return offset
        val m = 8.dp.toPx()
        fun axis(v: Float, low: Float, high: Float) = if (low <= high) v.coerceIn(low, high) else 0f
        Offset(axis(offset.x.dp.toPx(), m - home.left, layout.width.toPx() - m - home.right).toDp().value,
            axis(offset.y.dp.toPx(), m + layout.top.toPx() - home.top, layout.barTop.toPx() - m - home.bottom).toDp().value)
    }
    Box(modifier.onGloballyPositioned { home = it.boundsInRoot() }) {
        Box(Modifier.absoluteOffset { bounded(drawn.value).let { IntOffset(it.x.dp.roundToPx(), it.y.dp.roundToPx()) } }.pointerInput(layout, moving) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                while (true) {
                    // Not consumed: the glass follows the same finger, and gives up its stretch when another node takes it.
                    val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                    if (!change.pressed) break
                    val by = change.positionChange()
                    if (by == Offset.Zero) continue
                    val next = bounded((target ?: Offset.Zero) + Offset(by.x.toDp().value, by.y.toDp().value))
                    target = next
                    scope.launch { if (moving) drawn.animateTo(next, AtlasMotion.Follow) else drawn.snapTo(next) }
                }
            }
        }) { content() }
    }
}

@Composable
private fun BoxScope.Magnifier(style: GlassStyle, magnification: Float, visible: Boolean, layout: AtlasLayout, viewport: IntSize, ink: AtlasInk,
                               at: () -> Offset?, home: DpOffset, onMove: (Offset) -> Unit, onZoom: (Int) -> Unit) {
    val density = LocalDensity.current
    val radius = with(density) { layout.lens.toPx() / 2f }
    val margin = with(density) { 12.dp.toPx() }
    val homePx = with(density) { Offset(home.x.toPx(), home.y.toPx()) }
    fun centre(): Offset = boundedLens(at()?.let { Offset(it.x * viewport.width, it.y * viewport.height) } ?: homePx, viewport, radius, margin)
    fun move(by: Offset) {
        val next = boundedLens(centre() + by, viewport, radius, margin)
        onMove(Offset(next.x / viewport.width.coerceAtLeast(1), next.y / viewport.height.coerceAtLeast(1)))
    }
    val moveBy by rememberUpdatedState(::move)
    val zoomBy by rememberUpdatedState(onZoom)
    // Not placed while it is away, which takes its glass off the screen. What is composed after the glass may come
    // and go; a modifier before it that did would make the glass a new one, on top of the others.
    val use = if (!visible) Modifier else Modifier.testTag("atlas-lens")
        .semantics { contentDescription = "Magnifier, ${(magnification * 100).roundToInt()} percent" }
        .onKeyEvent { event ->
            if (event.type != KeyEventType.KeyDown) return@onKeyEvent false
            val s = with(density) { 16.dp.toPx() }
            when (event.key) {
                Key.DirectionLeft -> moveBy(Offset(-s, 0f))
                Key.DirectionRight -> moveBy(Offset(s, 0f))
                Key.DirectionUp -> moveBy(Offset(0f, -s))
                Key.DirectionDown -> moveBy(Offset(0f, s))
                else -> return@onKeyEvent false
            }
            true
        }
    val touch = if (!visible) Modifier else Modifier.keyboardRing(ink.ink).focusable()
        .pointerInput(viewport, radius) { detectDragGestures { change, amount -> change.consume(); moveBy(amount) } }
        .pointerInput(Unit) {
            awaitPointerEventScope {
                while (true) {
                    val event = awaitPointerEvent()
                    val turn = if (event.type == PointerEventType.Scroll) event.changes.first().scrollDelta.y else 0f
                    if (turn != 0f) { zoomBy(if (turn < 0f) 1 else -1); event.changes.forEach { it.consume() } }
                }
            }
        }
    Box(Modifier.align(AbsoluteAlignment.TopLeft).layout { measurable, constraints ->
        val lens = measurable.measure(constraints)
        layout(lens.width, lens.height) { if (visible) centre().let { lens.place((it.x - radius).roundToInt(), (it.y - radius).roundToInt()) } }
    }.size(layout.lens).then(use).glassEffect(Glass(style.copy(heldMagnification = 1f - 1f / magnification)), CircleShape).then(touch))
}
