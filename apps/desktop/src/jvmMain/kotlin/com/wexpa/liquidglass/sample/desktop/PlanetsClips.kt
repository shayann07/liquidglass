package com.wexpa.liquidglass.sample.desktop

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.wexpa.liquidglass.Glass
import com.wexpa.liquidglass.GlassEffectContainer
import com.wexpa.liquidglass.GlassSearchState
import com.wexpa.liquidglass.GlassTabBar
import com.wexpa.liquidglass.LiquidGlassTheme
import com.wexpa.liquidglass.glassEffect
import com.wexpa.liquidglass.material3.NavigationBar
import com.wexpa.liquidglass.material3.NavigationBarItem
import com.wexpa.liquidglass.sample.Planet
import com.wexpa.liquidglass.sample.PlanetIcons
import com.wexpa.liquidglass.sample.PlanetsState
import com.wexpa.liquidglass.sample.PlanetsTab
import com.wexpa.liquidglass.sample.planetColors
import com.wexpa.liquidglass.sample.planetGround
import com.wexpa.liquidglass.sample.rememberPlanetPicture
import org.jetbrains.skia.IRect
import kotlin.math.roundToInt

/** Width and density of every clip: a phone of 390 dp. */
private const val ClipWidth = 390
private const val ClipDensity = 2f

/**
 * The README's short loops, each one idea under one finger, every frame of 1/60 s: `clip-<name>-<frame>.png`. A clip
 * ends as it began, so that it loops. The rest of the phone is cropped away.
 */
internal val planetsClips: Map<String, CaptureStage.() -> Unit> = linkedMapOf(
    "melt" to {
        clip("melt", top = 210, bottom = 600) {
            show(ClipWidth, 844, ClipDensity, true, Planet.Saturn, content = { MeltScene() }) {
                val from = bounds("drop").center
                val y = from.y
                run(10, "melt")
                press(from); run(6, "melt")
                // Past the disc that stays: they reach for each other, melt together and part on the other side.
                glide(Offset(from.x + 172f * ClipDensity, y), 95, "melt"); run(14, "melt")
                glide(from, 95, "melt"); run(4, "melt")
                lift(); run(16, "melt")
            }
        }
    },
    "pull" to {
        clip("pull", top = 454, bottom = 844) {
            app(ClipWidth, 844, ClipDensity, true, Planet.Saturn) {
                val card = bounds("card-Saturn").center
                run(12, "pull")
                press(card); run(16, "pull")
                glide(card + Offset(0f, -170f * ClipDensity), 42, "pull"); run(24, "pull")
                glide(card + Offset(0f, 60f * ClipDensity), 46, "pull"); run(14, "pull")
                glide(card + Offset(0f, -110f * ClipDensity), 22, "pull")
                lift(); run(70, "pull")
            }
        }
    },
    "search" to {
        clip("search", top = 594, bottom = 844) {
            val search = GlassSearchState()
            show(ClipWidth, 844, ClipDensity, true, Planet.Neptune, content = { SearchScene(search) }) {
                val bar = bounds("search-bar")
                val round = Offset(bar.right - 31f * ClipDensity, bar.bottom - 31f * ClipDensity)
                run(20, "search")
                press(round); run(8, "search"); lift(); run(95, "search")
                press(round); run(8, "search"); lift(); run(95, "search")
            }
        }
    },
    "sheet" to {
        clip("sheet", top = 224, bottom = 844) {
            app(ClipWidth, 844, ClipDensity, true, Planet.Jupiter) {
                run(12, "sheet")
                press(bounds("card-Jupiter").center); run(6, "sheet"); lift(); run(60, "sheet")
                val slider = bounds("zoom")
                fun at(share: Float) = Offset(slider.left + 12f * ClipDensity + (slider.width - 24f * ClipDensity) * share, slider.center.y)
                press(at(.5f)); run(10, "sheet"); glide(at(.97f), 36, "sheet"); run(8, "sheet"); glide(at(.1f), 56, "sheet"); run(6, "sheet")
                // The knob follows from where the drag began to count, so the finger goes that much further to bring it back.
                val range = PlanetsState.ZoomRange
                val behind = (state.zoom - range.start) / (range.endInclusive - range.start) - .1f
                glide(at(.5f - behind), 34, "sheet"); run(4, "sheet"); lift(); run(24, "sheet")
                val grip = Offset(195f * ClipDensity, bounds("sheet").top + 14f * ClipDensity)
                press(grip); run(4, "sheet")
                // Let go while it still moves: a flick down closes it.
                rush(grip + Offset(0f, 260f * ClipDensity), 14, "sheet"); lift(); run(60, "sheet")
            }
        }
    },
    "menu" to {
        clip("menu", top = 0, bottom = 390) {
            app(ClipWidth, 844, ClipDensity, true, Planet.Mars) {
                state.saved += listOf(Planet.Jupiter, Planet.Saturn)
                state.tab = PlanetsTab.Moons; run(60)
                val button = bounds("settings").center
                run(14, "menu")
                // A short press: the tooltip's 500 ms run on the clock on the wall, and a slow machine draws eight frames in more than that.
                press(button); run(5, "menu"); lift(); run(83, "menu")
                press(Offset(60f * ClipDensity, 340f * ClipDensity)); run(5, "menu"); lift(); run(70, "menu")
            }
        }
    },
    "ink" to {
        clip("ink", top = 344, bottom = 844) {
            show(ClipWidth, 844, ClipDensity, true, Planet.Uranus, content = { InkScene() }) {
                val start = Offset(195f * ClipDensity, 640f * ClipDensity)
                run(14, "ink")
                press(start); glide(start - Offset(0f, 250f * ClipDensity), 90, "ink"); run(40, "ink")
                glide(start, 90, "ink"); run(8, "ink"); lift(); run(40, "ink")
            }
        }
    },
    "theme" to {
        clip("theme", top = 0, bottom = 390) {
            app(ClipWidth, 844, ClipDensity, true, Planet.Earth) {
                state.tab = PlanetsTab.Moons; run(60)
                press(bounds("settings").center); run(6); lift(); run(80)
                val row = text("Dark theme")
                val switch = Offset(bounds("settings").right - 34f * ClipDensity, row.center.y)
                run(16, "theme")
                press(switch); run(9, "theme"); lift(); run(76, "theme")
                press(switch); run(9, "theme"); lift(); run(76, "theme")
            }
        }
    },
    "swipe" to {
        clip("swipe", top = 224, bottom = 844) {
            app(ClipWidth, 844, ClipDensity, true, Planet.Saturn) {
                val right = Offset(330f * ClipDensity, 470f * ClipDensity)
                val left = Offset(70f * ClipDensity, 470f * ClipDensity)
                run(12, "swipe")
                press(right); rush(left, 26, "swipe"); lift(); run(52, "swipe")
                press(right); rush(left, 26, "swipe"); lift(); run(52, "swipe")
                press(left); rush(right, 22, "swipe"); lift(); run(40, "swipe")
                press(left); rush(right, 22, "swipe"); lift(); run(52, "swipe")
            }
        }
    },
    "lens" to {
        clip("lens", top = 594, bottom = 844) {
            app(ClipWidth, 844, ClipDensity, false, Planet.Uranus) {
                val bar = bounds("tab-bar"); val first = text("Planets").center.x; val last = text("Saved").center.x
                fun tab(at: Float) = Offset(first + (last - first) * at / 2f, bar.center.y)
                run(12, "lens")
                press(tab(0f)); run(20, "lens"); glide(tab(2f), 80, "lens"); run(10, "lens"); glide(tab(.9f), 40, "lens"); run(8, "lens")
                // Thrown at the bar's end, still moving when it is let go.
                rush(tab(0f), 9, "lens"); lift(); run(80, "lens")
            }
        }
    },
)

internal fun CaptureStage.play(name: String) = (planetsClips[name] ?: error("Unknown set or clip $name"))(this)

/** Runs [block] with the finger shown and the frames cut to the rows from [top] to [bottom] dp. */
private fun CaptureStage.clip(name: String, top: Int, bottom: Int, block: CaptureStage.() -> Unit) {
    fingerSize = 40f * ClipDensity
    crop = IRect.makeLTRB(0, (top * ClipDensity).toInt(), (ClipWidth * ClipDensity).toInt(), (bottom * ClipDensity).toInt())
    block()
    crop = null; fingerSize = 0f
    println("PLANETS clip $name")
}

private fun Capture.press(at: Offset) { this.at = at; pointer(PointerEventType.Press, at, true) }

private fun Capture.lift() = pointer(PointerEventType.Release, at, false)

/** Moves the finger to [to] in [frames] frames, slow at both ends as a hand does. */
private fun Capture.glide(to: Offset, frames: Int, record: String) = move(to, frames, record) { it * it * (3 - 2 * it) }

/** Moves the finger to [to] and arrives at speed. */
private fun Capture.rush(to: Offset, frames: Int, record: String) = move(to, frames, record) { it * (1 + it) / 2 }

private fun Capture.move(to: Offset, frames: Int, record: String, pace: (Float) -> Float) {
    val from = at
    repeat(frames) { i ->
        at = from + (to - from) * pace((i + 1f) / frames)
        pointer(PointerEventType.Move, at, true)
        run(1, record)
    }
}

/** [planet], [size] dp wide with its centre at [x], [y] dp. */
@Composable
private fun Disc(planet: Planet, dark: Boolean, size: Int, x: Int, y: Int) {
    val picture = rememberPlanetPicture(planet.picture(dark)) ?: return
    Box(Modifier.fillMaxSize()) { Image(picture, null, Modifier.offset((x - size / 2).dp, (y - size / 2).dp).requiredSize(size.dp)) }
}

@Composable
private fun Stage(planet: Planet, dark: Boolean, content: @Composable () -> Unit) =
    MaterialTheme(colorScheme = remember(planet, dark) { planetColors(planet, dark) }) {
        LiquidGlassTheme(dark, planetGround(dark)) {
            Box(Modifier.fillMaxSize().background(planetGround(dark)).clipToBounds()) {
                CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onSurface) { content() }
            }
        }
    }

/** Two glass discs over Saturn: one stays, a finger carries the other across it. */
@Composable
private fun MeltScene() = Stage(Planet.Saturn, true) {
    Disc(Planet.Saturn, true, 620, 195, 405)
    var at by remember { mutableStateOf(Offset.Zero) }
    GlassEffectContainer(Modifier.fillMaxSize(), spacing = 34.dp) {
        Box(Modifier.fillMaxSize()) {
            Box(Modifier.offset(151.dp, 361.dp).size(88.dp).glassEffect(Glass.Regular, CircleShape), Alignment.Center) {
                Icon(PlanetIcons.Moon, null, Modifier.size(30.dp))
            }
            Box(
                Modifier.offset { IntOffset(at.x.roundToInt(), at.y.roundToInt()) }.offset(24.dp, 370.dp).size(70.dp).testTag("drop")
                    // From the first pixel: a drag that waits for its threshold ends beside where it began, and the clip must loop.
                    .pointerInput(Unit) { awaitEachGesture { drag(awaitFirstDown().id) { at += it.positionChange(); it.consume() } } }
                    .glassEffect(Glass.Regular, CircleShape),
                Alignment.Center,
            ) { Icon(PlanetIcons.Star, null, Modifier.size(26.dp)) }
        }
    }
}

/** The bar whose search button opens into a field, over Neptune. */
@Composable
private fun SearchScene(search: GlassSearchState) = Stage(Planet.Neptune, true) {
    Disc(Planet.Neptune, true, 560, 150, 640)
    var selected by remember { mutableIntStateOf(0) }
    val ink = MaterialTheme.colorScheme.onSurface
    val accent = MaterialTheme.colorScheme.primary
    Box(Modifier.fillMaxSize().padding(16.dp)) {
        GlassTabBar(3, selected, { selected = it }, search, {
            BasicTextField("", {}, Modifier.fillMaxWidth(), textStyle = TextStyle(ink, 17.sp), cursorBrush = SolidColor(accent), decorationBox = { field ->
                Box { BasicText("Planets and moons", style = TextStyle(ink.copy(alpha = .7f), 17.sp)); field() }
            })
        }, Modifier.align(Alignment.BottomCenter).fillMaxWidth().testTag("search-bar")) { index, isSelected ->
            val tab = PlanetsTab.entries[index]
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                val color = if (isSelected) accent else ink
                Icon(tab.icon, null, Modifier.size(24.dp), tint = color)
                BasicText(tab.name, style = TextStyle(color, 11.sp, FontWeight.SemiBold))
            }
        }
    }
}

/** A page of a night half and a day half that scrolls under the bar; the bar's writing turns with it. */
@Composable
private fun InkScene() = Stage(Planet.Uranus, true) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        listOf(true, false).forEach { dark -> Box(Modifier.fillMaxWidth().height((if (dark) 884 else 300).dp).background(planetGround(dark)).clipToBounds()) {
            if (dark) Disc(Planet.Uranus, true, 460, 300, 630)
            Text(if (dark) "Night side" else "Day side", Modifier.padding(start = 24.dp, top = (if (dark) 370 else 60).dp),
                color = if (dark) planetGround(false) else planetGround(true), fontSize = 34.sp, fontWeight = FontWeight.SemiBold)
        } }
    }
    var selected by remember { mutableIntStateOf(0) }
    Box(Modifier.fillMaxSize().padding(bottom = 16.dp), Alignment.BottomCenter) {
        NavigationBar(accessory = { Icon(PlanetIcons.Search, "Search") }, onAccessoryClick = {}) {
            PlanetsTab.entries.forEach { tab ->
                NavigationBarItem(selected = selected == tab.ordinal, onClick = { selected = tab.ordinal }, icon = { Icon(tab.icon, null) }, label = { Text(tab.name) })
            }
        }
    }
}

private val PlanetsTab.icon get() = when (this) {
    PlanetsTab.Planets -> PlanetIcons.Globe
    PlanetsTab.Moons -> PlanetIcons.Moon
    PlanetsTab.Saved -> PlanetIcons.Star
}
