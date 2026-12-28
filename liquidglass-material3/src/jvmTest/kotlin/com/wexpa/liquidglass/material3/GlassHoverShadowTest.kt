package com.wexpa.liquidglass.material3

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.runDesktopComposeUiTest
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.minutes

/** Material lifts what a mouse hovers over. Glass has its own depth, and a Material shadow would show through it. */
@OptIn(ExperimentalTestApi::class)
class GlassHoverShadowTest {
    /** The largest change of a channel, in levels, round the piece when a mouse comes over it. */
    private fun changeRound(dark: Boolean, piece: @Composable (Modifier) -> Unit): Float {
        var most = 0f
        runDesktopComposeUiTest(300, 200, testTimeout = 6.minutes) {
            setContent {
                CompositionLocalProvider(LocalDensity provides Density(1f)) {
                    MaterialTheme(colorScheme = if (dark) darkColorScheme() else lightColorScheme()) {
                        Scaffold(Modifier.size(300.dp, 200.dp)) { _ ->
                            Box(Modifier.size(300.dp, 200.dp).background(Color(0xFF8090A0)), Alignment.Center) { piece(Modifier.testTag("piece")) }
                        }
                    }
                }
            }
            waitForIdle()
            val box = onNodeWithTag("piece").fetchSemanticsNode().boundsInRoot
            val rest = onRoot().captureToImage().toPixelMap()
            onNodeWithTag("piece").performMouseInput { moveTo(center) }
            waitForIdle()
            val hovered = onRoot().captureToImage().toPixelMap()
            for (y in 0 until rest.height) for (x in 0 until rest.width) {
                if (x + .5f in box.left - 1f..box.right + 1f && y + .5f in box.top - 1f..box.bottom + 1f) continue
                val a = rest[x, y]; val b = hovered[x, y]
                most = maxOf(most, abs(a.red - b.red) * 255f, abs(a.green - b.green) * 255f, abs(a.blue - b.blue) * 255f)
            }
        }
        return most
    }

    @Test fun aHoveredPieceCastsNoMaterialShadow() {
        for (dark in listOf(false, true)) {
            val pieces = mapOf<String, @Composable (Modifier) -> Unit>(
                "card" to { m -> Card(onClick = {}, modifier = m.size(160.dp, 90.dp)) {} },
                "button" to { m -> Button(onClick = {}, modifier = m) { Box(Modifier.size(60.dp, 20.dp)) } },
                "floating button" to { m -> FloatingActionButton(onClick = {}, modifier = m) { Box(Modifier.size(20.dp)) } },
                "chip" to { m -> AssistChip(onClick = {}, label = { Box(Modifier.size(60.dp, 20.dp)) }, modifier = m) },
            )
            for ((name, piece) in pieces) {
                val change = changeRound(dark, piece)
                println("dark $dark, $name: $change levels")
                assertTrue(change < 1f, "dark $dark: the page round a hovered $name changes by $change levels")
            }
        }
    }
}
