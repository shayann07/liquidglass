package com.wexpa.liquidglass

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.LocalSaveableStateRegistry
import androidx.compose.runtime.saveable.SaveableStateRegistry
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.runComposeUiTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotSame

/** Search mode survives the activity being recreated (a rotation): saved and restored as Android does it. */
@OptIn(ExperimentalTestApi::class)
class GlassSearchStateRestoreTest {
    /** Composes [rememberGlassSearchState], lets [act] change it, then recreates it from what was saved. */
    private fun ComposeUiTest.recreated(initiallyExpanded: Boolean, act: (GlassSearchState) -> Unit): GlassSearchState {
        // Only what a Bundle can hold may be saved.
        var registry by mutableStateOf(SaveableStateRegistry(null) { it is Boolean || it is String || it is Number })
        var shown by mutableStateOf(true)
        lateinit var state: GlassSearchState
        setContent {
            CompositionLocalProvider(LocalSaveableStateRegistry provides registry) {
                if (shown) state = rememberGlassSearchState(initiallyExpanded)
            }
        }
        waitForIdle()
        val first = state
        act(first)
        waitForIdle()
        val saved = registry.performSave()
        shown = false
        waitForIdle()
        registry = SaveableStateRegistry(saved) { it is Boolean || it is String || it is Number }
        shown = true
        waitForIdle()
        assertNotSame(first, state, "the state was not recreated, so this proves nothing")
        return state
    }

    @Test fun openSearchStaysOpen() = runComposeUiTest {
        val state = recreated(initiallyExpanded = false) { it.expand() }
        assertEquals(true, state.expanded, "a rotation closed the search")
        assertEquals(1f, state.fraction, "it comes back open, without opening again")
    }

    @Test fun closedSearchStaysClosedEvenIfItStartedOpen() = runComposeUiTest {
        val state = recreated(initiallyExpanded = true) { it.collapse() }
        assertEquals(false, state.expanded, "a rotation opened a search the user had closed")
        assertEquals(0f, state.fraction)
    }
}
