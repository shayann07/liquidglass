package com.wexpa.liquidglass

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.modifier.ModifierLocalConsumer
import androidx.compose.ui.modifier.ModifierLocalReadScope
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.launch

/**
 * Text and icons on glass take a colour that can be read over what is behind the glass. **Off by default.** Provide `true`
 * above the theme, and [GlassForeground] and what is built on it follow the page:
 *
 * ```kotlin
 * CompositionLocalProvider(LocalGlassAdaptiveForeground provides true) {
 *     LiquidGlassTheme { App() }
 * }
 * ```
 *
 * The glass itself never changes: only what is drawn on it does. The page is read back very small and at most four times
 * a second, once for all the glass on it, and not at all while nothing moves (once a second on the desktop and the web). A
 * change of colour comes up to half a second after the page's. Android 13 and later, the desktop and the web read the
 * page; the stand-in of older versions is nearly opaque in the theme's own colour and needs no change. At full Increase
 * Contrast the glass is a solid made for the theme's colours, and nothing is read either.
 */
val LocalGlassAdaptiveForeground: ProvidableCompositionLocal<Boolean> = staticCompositionLocalOf { false }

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
 * The function returns its colour unchanged while [LocalGlassAdaptiveForeground] is off, and where there is no glass
 * under this element. All the elements on one piece of glass change together. Call the function where the colour is used,
 * so that only that part is composed or drawn again while a colour changes.
 */
@Composable
fun GlassForeground(modifier: Modifier = Modifier, content: @Composable (readable: (Color) -> Color) -> Unit) {
    val seat = if (LocalGlassAdaptiveForeground.current) rememberGlassInkSeat() else null
    Box(if (seat == null) modifier else modifier.then(GlassUnderInk(seat)), propagateMinConstraints = true) {
        content(seat?.readable ?: Unchanged)
    }
}

private val Unchanged: (Color) -> Color = { it }

/** One [GlassForeground]: finds the glass it lies on and keeps that glass's page read while it is on screen. */
@Composable
private fun rememberGlassInkSeat(): GlassInkSeat {
    val seat = remember { GlassInkSeat() }
    val host = seat.host
    val region = LocalGlassRegion.current
    val follows = host?.ground?.followsThePage == true
    DisposableEffect(region, host, follows) {
        if (region == null || host == null || !follows) return@DisposableEffect onDispose { }
        val leave = region.probeFor(host)
        onDispose { leave() }
    }
    return seat
}

@Stable
internal class GlassInkSeat {
    var host: GlassMorphHandle? by mutableStateOf(null)
    /** One object for the seat's life: whoever calls it reads the states behind it, and is composed or drawn again with them. */
    val readable: (Color) -> Color = { colour ->
        val ground = host?.ground
        if (ground == null || !ground.followsThePage) colour else host!!.ink.readable(colour, ground.dark)
    }
}

/** Finds the [glassEffect] that [seat]'s content lies on, as [GlassWithin] does for a lens. */
private data class GlassUnderInk(val seat: GlassInkSeat) : ModifierLocalConsumer {
    override fun onModifierLocalsUpdated(scope: ModifierLocalReadScope) {
        val host = with(scope) { ModifierLocalGlassMorph.current }
        Snapshot.withoutReadObservation { if (seat.host !== host) seat.host = host }
    }
}

/** What a piece of glass is made of and where, as far as the ink on it is concerned. */
@Immutable
internal data class GlassInkGround(val style: GlassStyle, val state: LiquidGlassState, val dark: Boolean) {
    /** False where the ink never depends on the page: under the stand-in, on the solid of full Increase Contrast, on a lens. */
    val followsThePage: Boolean get() = glassDrawsWithShaders && state.contrast < 1f && style.profile != GlassProfile.Lens
}

/** The one decision all the content on a piece of glass shares. */
@Stable
internal class GlassInk {
    /** The appearance the decision was made for: in the other one the app hands over other colours, and it says nothing yet. */
    private var dark by mutableStateOf(true)
    private val fade = Animatable(0f)
    private var choice: GlassInkChoice? = null

    /** Takes what the glass over the page was predicted to look like at [now], in milliseconds. */
    fun judge(levels: GlassInkLevels, themeDark: Boolean, now: Long, scope: CoroutineScope, fadeWith: FiniteAnimationSpec<Float>) {
        val known = choice?.takeIf { it.themeDark == themeDark }
        val next = known ?: GlassInkChoice(themeDark).also { choice = it; dark = themeDark }
        val other = next.judge(levels, now)
        val target = if (other) 1f else 0f
        if (fade.targetValue == target) return
        // Undispatched: the first answer is there at once.
        scope.launch(start = CoroutineStart.UNDISPATCHED) { if (known == null) fade.snapTo(target) else fade.animateTo(target, fadeWith) }
    }

    fun readable(colour: Color, themeDark: Boolean): Color {
        val f = fade.value
        return if (f == 0f || dark != themeDark) colour else lerp(colour, colour.mirrored(), f)
    }
}

/** Where glass is on the page and what it is made of, read on the main thread for a prediction off it. */
@Immutable
internal class GlassInkView(val bounds: Rect, val ground: GlassInkGround, val frost: Float, val contrast: Float, val sizeFactor: Float)
