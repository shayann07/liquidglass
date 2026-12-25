package com.wexpa.liquidglass

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Duration.Companion.minutes

/** A system setting changed while the app is open reaches the glass, and nothing stays registered afterwards. */
@OptIn(ExperimentalTestApi::class)
class GlassWatchedSettingTest {
    /** A platform setting with its change notice, as Android's animator duration scale has. */
    private class Platform(var value: Boolean) {
        val listeners = mutableListOf<() -> Unit>()
        var registrations = 0
        var onRegister: () -> Unit = {}
        val setting = GlassWatchedSetting(read = { value }, watch = { onChange ->
            registrations++; listeners += onChange; onRegister()
            val stop: () -> Unit = { listeners -= onChange }
            stop
        })
        fun change(to: Boolean) { value = to; listeners.toList().forEach { it() } }
    }

    @Test fun aChangeWhileOpenReachesTheReader() = runComposeUiTest {
        val p = Platform(false)
        var seen = false
        setContent { seen = p.setting.current() }
        runOnIdle { assertEquals(false, seen); p.change(true) }
        runOnIdle { assertEquals(true, seen, "turned on while open"); p.change(false) }
        runOnIdle { assertEquals(false, seen, "turned off again while open") }
    }

    @Test fun manyReadersShareOneRegistrationAndTheLastOneEndsIt() = runComposeUiTest {
        val p = Platform(false)
        var readers by mutableIntStateOf(3)
        val seen = BooleanArray(3)
        setContent { repeat(readers) { seen[it] = p.setting.current() } }
        runOnIdle { assertEquals(1, p.listeners.size, "three readers, one registration"); readers = 1 }
        runOnIdle { assertEquals(1, p.listeners.size, "still one reader"); p.change(true) }
        runOnIdle { assertEquals(true, seen[0]); readers = 0 }
        runOnIdle { assertEquals(0, p.listeners.size, "left registered after the last reader went"); p.change(false); readers = 1 }
        runOnIdle {
            assertEquals(false, seen[0], "a reader that comes back must not see the value from before")
            assertEquals(1, p.listeners.size)
            assertEquals(2, p.registrations)
        }
    }

    /** The setting may change between the first composition's read and the registration; that change raises no notice. */
    @Test fun aChangeJustBeforeTheRegistrationIsSeen() = runComposeUiTest {
        val p = Platform(false)
        p.onRegister = { p.value = true }
        var seen = false
        setContent { seen = p.setting.current() }
        runOnIdle { assertEquals(true, seen) }
    }

    /** The setting's default reaches a bar that is already on screen: its search opens without travel from then on. */
    @Test fun aBarOnScreenFollowsReduceMotionTurnedOnLater() = runComposeUiTest(testTimeout = 4.minutes) {
        var system by mutableStateOf(GlassSystemAccessibility())
        val state = GlassSearchState()
        setContent {
            CompositionLocalProvider(LocalDensity provides Density(1f), LocalGlassSystemAccessibility provides system, LocalGlassSearchKeyboard provides 1f) {
                LiquidGlassTheme(dark = true, background = Color.Black, renderScale = .25f) {
                    Box(Modifier.size(400.dp, 160.dp).background(Color.Black)) {
                        GlassTabBar(3, 1, {}, state, {}, Modifier.width(372.dp)) { _, _ -> }
                    }
                }
            }
        }
        waitForIdle()
        mainClock.autoAdvance = false
        state.expand()
        mainClock.advanceTimeBy(48, ignoreFrameDuration = true)
        assertEquals(true, state.fraction < 1f, "with motion the search opens over time, was ${state.fraction} after 48 ms")
        mainClock.advanceTimeBy(1000)
        system = GlassSystemAccessibility(reduceMotion = true)
        mainClock.advanceTimeBy(48)
        state.collapse()
        mainClock.advanceTimeBy(48)
        assertEquals(0f, state.fraction, 1e-6f, "with Reduce Motion on it closes at once")
    }
}
