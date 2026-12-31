package com.wexpa.liquidglass

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.isUnspecified
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.modifier.ModifierLocalConsumer
import androidx.compose.ui.modifier.ModifierLocalReadScope
import androidx.compose.ui.platform.LocalInspectionMode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.launch
import kotlin.math.abs

/**
 * Text and icons on glass take a colour that can be read over what is behind the glass: in a [GlassForeground] and
 * in what is built on it, the Material components among them. **On by default.** To turn it off, provide `false` above the theme:
 *
 * ```kotlin
 * CompositionLocalProvider(LocalGlassAdaptiveForeground provides false) {
 *     LiquidGlassTheme { App() }
 * }
 * ```
 *
 * The glass itself never changes: only what is drawn on it does. The page is read back very small and at most four times
 * a second, once for all the glass on it, and not at all while nothing moves (once a second on the desktop and the web). Glass that comes
 * later starts with the page as it was last read. Before a theme's first reading, what is on such glass is not drawn: it fades in once its colour is known,
 * or in the theme's colour once the wait has run out (5 frames, 100 ms at most); touch, layout and screen readers do not wait. A
 * change of colour comes up to half a second after the page's; on Android 13, and on a device that cannot keep up with what
 * moves, it comes when the page rests. The stand-in of older versions and the solid of full Increase Contrast look the same
 * over any page, so nothing is read there.
 */
val LocalGlassAdaptiveForeground: ProvidableCompositionLocal<Boolean> = staticCompositionLocalOf { true }

/**
 * Text or icons on a [glassEffect] that stay readable over any page: [content] gets a function that returns a readable
 * version of a colour.
 *
 * ```kotlin
 * Box(Modifier.glassEffect()) {
 *     GlassForeground { readable -> BasicText("Edit", color = { readable(Color.White) }) }
 * }
 * ```
 *
 * White, black and greys become light or dark with the glass. A grey or a colour gets as much lighter or darker as a contrast of
 * 4.5:1 takes, or 3:1 for an [icon], and keeps its hue; see-through text stays as see-through as it was. Where glass lies half over a
 * black page and half over a white one, no colour reaches that everywhere.
 *
 * The function returns its colour unchanged while [LocalGlassAdaptiveForeground] is off, and where there is no glass
 * under this element. All the elements on one piece of glass change together; on a tab bar, those on its selection and the
 * others each do. Call the function where the colour is used,
 * so that only that part is composed or drawn again while a colour changes.
 *
 * @param icon true for an icon or another graphic, which can be recognised at less contrast than text and so keeps more of
 *   its colour. Give text and icons a [GlassForeground] each.
 */
@Composable
fun GlassForeground(modifier: Modifier = Modifier, icon: Boolean = false, content: @Composable (readable: (Color) -> Color) -> Unit) {
    val seat = if (LocalGlassAdaptiveForeground.current) rememberGlassInkSeat() else null
    Box(if (seat == null) modifier else modifier.then(GlassUnderInk(seat)), propagateMinConstraints = true) {
        content(if (seat == null) Unchanged else if (icon) seat.readableIcon else seat.readable)
    }
}

private val Unchanged: (Color) -> Color = { it }

/** One [GlassForeground]: finds the glass it lies on and keeps that glass's page read while it is on screen. */
@Composable
private fun rememberGlassInkSeat(): GlassInkSeat {
    val seat = remember { GlassInkSeat() }
    val host = seat.host
    val region = LocalGlassRegion.current
    seat.region = region
    // A preview reads no page, so it has nothing to wait for.
    seat.waits = !LocalInspectionMode.current
    val follows = host?.ground?.followsThePage == true
    // The ink on a selection also follows the bar's, which nothing else may ask for: an app can colour the selected tab only.
    val bar = host?.raise?.host
    DisposableEffect(region, host, bar, follows) {
        if (region == null || host == null || !follows) return@DisposableEffect onDispose { }
        val leave = listOfNotNull(host, bar).map { region.probeFor(it) }
        onDispose { leave.forEach { it() } }
    }
    return seat
}

@Stable
internal class GlassInkSeat {
    var host: GlassMorphHandle? by mutableStateOf(null)
    /** Where the page is read; it is there before [host] is. */
    var region: GlassRegion? = null
    /** Whether the content on the glass may be held back until the page was read ([GlassInkHold]). */
    var waits = false
    /** One object each for the seat's life: whoever calls it reads the states behind it, and is composed or drawn again with them. */
    val readable: (Color) -> Color = { colour -> readable(colour, GlassInkChoice.Aimed) }
    val readableIcon: (Color) -> Color = { colour -> readable(colour, GlassInkChoice.ReadableIcon) }

    /** [colour] brought to a contrast of [ratio] on this glass, as far as it can be. */
    fun readable(colour: Color, ratio: Float): Color {
        val host = host
        val ground = host?.ground ?: return colour
        if (colour.isUnspecified) return colour
        if (ground.followsThePage && host.ink.isMadeFor(ground.dark)) return host.ink.readable(colour, ground.dark, ratio, host.raise)
        // Before it is judged: over the page as that was last read, and before that as if there were only the app's background under the glass.
        val seen = if (ground.followsThePage) region?.lastLevels(host, ground) else null
        val levels = seen ?: ground.fixedLevels() ?: return colour
        val choice = if (ground.followsThePage) host.ink.before(levels, ground, host.raise?.bar?.takeIf { seen != null })
            else GlassInkChoice(ground.dark, ground.startsLight).also { it.judge(levels, 0L) }
        return colour.onGlass(choice.white, ratio) { if (choice.white) choice.whiteReach else choice.blackReach }
    }
}

/** Finds the [glassEffect] that [seat]'s content lies on, as [GlassWithin] does for a lens. */
private data class GlassUnderInk(val seat: GlassInkSeat) : ModifierLocalConsumer {
    override fun onModifierLocalsUpdated(scope: ModifierLocalReadScope) {
        val host = with(scope) { ModifierLocalGlassMorph.current }
        Snapshot.withoutReadObservation {
            if (seat.host !== host) seat.host = host
            val region = seat.region
            // Before the first frame is drawn, which is why it is here and not where the page is asked for.
            if (seat.waits && region != null && host?.ground?.followsThePage == true) region.inkHold.ask(host) { region.probes.any { it.last != null } }
        }
    }
}

/**
 * What a piece of glass is made of, as far as the ink on it is concerned. [pill] is what lies on it under this ink, a tab bar's
 * selection: the ink is chosen for that, wherever on the glass it is, and on the stand-in's plain surfaces for both, since nothing
 * there leads a held selection over to the bar. [alike] is a control's thumb: the words on it and beside it take one colour
 * wherever one can be read on both ([together]). [topShade] darkens the upper part of the glass.
 */
@Immutable
internal data class GlassInkGround(val style: GlassStyle, val state: LiquidGlassState, val dark: Boolean, val pill: GlassStyle? = null, val topShade: GlassTopShade? = null,
                                    val alike: GlassStyle? = null) {
    /** False where the ink never depends on the page: under the stand-in, on the solid of full Increase Contrast, on a lens. */
    val followsThePage: Boolean get() = glassDrawsWithShaders && state.contrast < 1f && style.hasInk

    /** What glass looks like that looks the same over any page, and other glass over the app's background; null on a lens. */
    fun fixedLevels(): GlassInkLevels? {
        if (!style.hasInk) return null
        val own = if (glassDrawsWithShaders) glassLevel(style, state.background, 0f, state.frost, 1f, dark)
            else glassStandInSurface(style, GlassStandInSettings(dark, state.frost, state.contrast)).copy(alpha = 1f)
        val level = own.luminance()
        val onPill = (if (glassDrawsWithShaders) onPill(own, state.frost, pill ?: alike)
            else (pill ?: alike)?.let { glassSelectorStandIn(it, style, dark, shaders = false).fallbackSurface.compositeOver(own) })?.luminance() ?: level
        return if (pill == null && alike != null) together(GlassInkLevels(level, level), GlassInkLevels(onPill, onPill))
            else GlassInkLevels(minOf(level, onPill), maxOf(level, onPill))
    }

    /** The colour of [pill] where this glass has the colour [own]; null without one. Increase Contrast puts no solid on it. */
    fun onPill(own: Color, frost: Float, pill: GlassStyle? = this.pill): Color? = pill?.let { glassLevel(it, own, 0f, frost, 0f, dark) }

    /**
     * What a control's word is chosen for: [own], which it lies on itself, and [other], which the words beside it lie on, as one, unless that costs a word
     * its contrast. It does where one is best read in white and the other in black, and neither colour reads on both.
     */
    fun together(own: GlassInkLevels, other: GlassInkLevels): GlassInkLevels {
        fun GlassInkLevels.best() = maxOf(reach(white = true), reach(white = false))
        val both = GlassInkLevels(minOf(own.low, other.low), maxOf(own.high, other.high))
        return if (both.best() >= minOf(GlassInkChoice.Readable, own.best(), other.best())) both else own
    }

    /**
     * The side the content starts on. A strong tint says it: an app's purple button has a white label in a light theme too, and
     * keeps it for as long as it can be read.
     */
    val startsLight: Boolean get() = if (style.tint.alpha >= StrongTint) style.tint.luminance() < .179f else dark

    private val GlassStyle.hasInk get() = profile != GlassProfile.Lens
}

/** From this opacity a tint is the glass's own colour rather than its frost: the weakest tint of a prominent button. Authored. */
private const val StrongTint = .6f

/**
 * The bar's own ink, for the ink on its selection, and how much the selection looks like the bar now: a pill at rest is darker or
 * lighter than the bar, and the lens it becomes under a finger is not.
 */
internal class GlassInkRaise(val host: GlassMorphHandle, val share: State<Float>) { val bar: GlassInk get() = host.ink }

/** The one decision all the content on a piece of glass shares. */
@Stable
internal class GlassInk {
    /** The appearance the decision was made for, null before there is one. In the other one the app hands over other colours. */
    private var madeFor: Boolean? by mutableStateOf(null)
    private var choice: GlassInkChoice? = null
    /** 1 for light content. */
    private val white = Animatable(1f)
    private val whiteReach = Animatable(0f)
    private val blackReach = Animatable(0f)
    /** Whether an accent was asked for: nothing else shows the reaches, and then they need no frames to fade in. */
    private var accents = false
    /** The side the content was shown on before the first answer, light or not; null where none has asked. No state, as [accents] is none. */
    private var shown: Boolean? = null
    private var early: Early? = null

    /** What the glass was found to look like before it was judged, over which reading of the page. */
    private class Early(val page: GlassLastPage, val ground: GlassInkGround, val placed: Boolean, val levels: GlassInkLevels?)

    /** What [look] finds, asked once for each [page], [ground] and [placed]: all the content on the glass asks. */
    fun early(page: GlassLastPage, ground: GlassInkGround, placed: Boolean, look: () -> GlassInkLevels?): GlassInkLevels? {
        early?.let { if (it.page === page && it.ground === ground && it.placed == placed) return it.levels }
        return look().also { early = Early(page, ground, placed, it) }
    }

    /** The choice until this glass is judged, on [levels] that are a guess. A selection starts on its [bar]'s side, as in [judge]. */
    fun before(levels: GlassInkLevels, ground: GlassInkGround, bar: GlassInk?): GlassInkChoice {
        val side = bar?.let { if (it.madeFor == ground.dark) it.white.targetValue == 1f else it.shown }
        val choice = GlassInkChoice(ground.dark, side ?: ground.startsLight, keeps = side != null)
        shown = choice.judge(levels, 0L)
        return choice
    }

    fun isMadeFor(themeDark: Boolean) = madeFor == themeDark
    /** Ends a change of side that is under way. */
    suspend fun arrive() = white.snapTo(white.targetValue)
    /** How far the content still is from the side it is going to, 0 to 1. */
    val unsettled: Float get() = abs(white.value - white.targetValue)
    val undecided: Boolean get() = choice?.undecided == true
    /** Glass that is nowhere on the page waits for nothing: it starts again when it is back. */
    fun drop() { choice = null; madeFor = null }

    /** Glass that has just come takes the page as it was last read, until the next sample decides as the first one does; where that is another answer, it fades in. */
    fun guess(levels: GlassInkLevels, ground: GlassInkGround, scope: CoroutineScope, bar: GlassInk? = null) {
        if (madeFor == ground.dark) return
        judge(levels, ground.dark, 0L, scope, GlassMotion.Ink, ground.startsLight, bar)
        choice = null
    }

    /** Takes what the glass over the page was predicted to look like at [now], in milliseconds. */
    fun judge(levels: GlassInkLevels, themeDark: Boolean, now: Long, scope: CoroutineScope, fadeWith: FiniteAnimationSpec<Float>, startsLight: Boolean = themeDark, bar: GlassInk? = null) {
        val known = choice?.takeIf { it.themeDark == themeDark }
        // A selection has the bar's side unless the other one is clearly better: black and white tabs side by side only where they must be.
        val side = bar?.takeIf { it.madeFor == themeDark }?.let { it.white.targetValue == 1f }
        val next = known ?: GlassInkChoice(themeDark, side ?: startsLight, keeps = side != null).also { choice = it }
        next.judge(levels, now)
        // Content that was shown on the other side until now, by a guess or before one could be made, goes over as it does later. Else the first answer is there at once.
        val guessed = known != null || madeFor == themeDark
        val from = shown?.takeIf { !guessed && it != next.white }?.let { if (it) 1f else 0f }
        fun Animatable<Float, *>.follow(target: Float, fades: Boolean, from: Float? = null) {
            // Undispatched: what does not fade is there at once.
            // A fade stops where it is when the probe that ran it goes: the next one takes it on.
            if (from != null || targetValue != target || !isRunning && value != target) scope.launch(start = CoroutineStart.UNDISPATCHED) {
                if (from != null) snapTo(from)
                if (fades) animateTo(target, fadeWith) else snapTo(target)
            }
        }
        white.follow(if (next.white) 1f else 0f, guessed || from != null, from)
        whiteReach.follow(next.whiteReach, guessed && accents)
        blackReach.follow(next.blackReach, guessed && accents)
        madeFor = themeDark
        shown = null
        early = null
    }

    fun readable(colour: Color, themeDark: Boolean, ratio: Float, raise: GlassInkRaise? = null): Color {
        if (madeFor != themeDark) return colour
        val bar = raise?.bar?.takeIf { it.madeFor == themeDark } ?: return readable(colour, ratio, null, 0f)
        // Where one side reads on both, nothing changes under a finger: an accent takes the lesser contrast of the two.
        val apart = abs(white.value - bar.white.value)
        val own = readable(colour, ratio, bar, 1f - apart)
        if (apart == 0f) return own
        val share = raise.share.value
        return if (share == 0f) own else lerp(own, bar.readable(colour, ratio, this, 1f - apart), share)
    }

    /** [colour] on this glass, with [alike] of the way to the lesser contrast of this one and [other]. */
    private fun readable(colour: Color, ratio: Float, other: GlassInk?, alike: Float): Color {
        val w = white.value
        fun reach(own: Animatable<Float, *>, others: Animatable<Float, *>?) = own.value.let { if (others == null || alike == 0f) it else it + (minOf(it, others.value) - it) * alike }
        val pale = { accents = true; other?.accents = true; reach(whiteReach, other?.whiteReach) }
        val dark = { accents = true; other?.accents = true; reach(blackReach, other?.blackReach) }
        // A reach is read only where it shows: white text composes and draws nothing again when only the reach has changed.
        return when (w) {
            1f -> colour.onGlass(true, ratio, pale)
            0f -> colour.onGlass(false, ratio, dark)
            else -> lerp(colour.onGlass(false, ratio, dark), colour.onGlass(true, ratio, pale), w)
        }
    }
}

/**
 * Where glass is on the page and what it is made of, read on the main thread for a prediction off it: [blur] is how far it
 * blurs the page, in the page's pixels, [under] the glass it lies on, lowest first, [shade] what its [GlassTopShade] takes off so many pixels
 * below its top, and [edge] the page's edge near it. [inset] is how far in the middle of its content is at least, from the sides and
 * from the top and bottom: only what is under [content] is looked at.
 */
@Immutable
internal class GlassInkView(
    val bounds: Rect, val ground: GlassInkGround, val sizeFactor: Float, val blur: Float = 0f, val under: List<GlassInkView> = emptyList(),
    val frost: Float = ground.state.frost, val contrast: Float = ground.state.contrast,
    val shade: ((fromTop: Float) -> Float)? = null, val edge: GlassPageEdge? = null, val inset: Size = Size.Zero,
    /** Which of [GlassPagePixels.layers] this glass is in; null for the uppermost. */
    val layer: Int? = null,
) {
    /**
     * The part of the glass its content lies on: a line of text or an icon reaches as far again as half of [inset] beyond its middle (authored). Along
     * its edges the glass shows more of what is beside it, and nothing is written there.
     */
    val content: Rect get() = Rect(bounds.left + inset.width / 2f, bounds.top + inset.height / 2f, bounds.right - inset.width / 2f, bounds.bottom - inset.height / 2f)

    /** The places of [within], a part of the glass, drawn in to where the middle of its content is. */
    fun contentPlace(x: Float, y: Float, within: Rect = bounds) = Offset(drawnIn(x, within.left, within.right, bounds.width / 2f - inset.width),
        drawnIn(y, within.top, within.bottom, bounds.height / 2f - inset.height))

    /** [at], between [from] and [to], as far from the middle as it is when that is [reach] at most. */
    private fun drawnIn(at: Float, from: Float, to: Float, reach: Float) = (from + to) / 2f + (at - (from + to) / 2f) * (2f * reach / (to - from)).coerceAtLeast(0f)
}
