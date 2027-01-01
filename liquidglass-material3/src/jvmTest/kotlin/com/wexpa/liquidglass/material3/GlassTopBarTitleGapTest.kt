@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalTestApi::class)

package com.wexpa.liquidglass.material3

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.runDesktopComposeUiTest
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertTrue

/** A small top bar's title stands clear of the round glass button before it, in both directions. */
class GlassTopBarTitleGapTest {
    private fun gap(direction: LayoutDirection): Float {
        var gap = 0f
        runDesktopComposeUiTest(400, 200) {
            setContent {
                CompositionLocalProvider(LocalDensity provides Density(1f), LocalLayoutDirection provides direction) {
                    MaterialTheme {
                        Scaffold(topBar = {
                            TopAppBar({ Text("Library", Modifier.testTag("title")) }, navigationIcon = { Box(Modifier.size(24.dp).testTag("icon")) })
                        }) { _ -> }
                    }
                }
            }
            waitForIdle()
            fun bounds(tag: String) = onNodeWithTag(tag, useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
            val title = bounds("title"); val icon = bounds("icon")
            // The button reaches (its height - the icon) / 2 beyond the icon.
            val beyond = (GlassButtonHeight.value - icon.width) / 2
            gap = if (direction == LayoutDirection.Ltr) title.left - icon.right - beyond else icon.left - beyond - title.right
        }
        println("TITLE_GAP $direction $gap")
        return gap
    }

    @Test fun theTitleStandsClearOfTheButton() = assertTrue(gap(LayoutDirection.Ltr) in 10f..14f)
    @Test fun rightToLeftToo() = assertTrue(gap(LayoutDirection.Rtl) in 10f..14f)
}
