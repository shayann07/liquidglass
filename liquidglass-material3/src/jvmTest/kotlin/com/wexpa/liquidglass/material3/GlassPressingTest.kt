package com.wexpa.liquidglass.material3

import androidx.compose.ui.graphics.Color
import com.wexpa.liquidglass.Glass
import com.wexpa.liquidglass.GlassInteraction
import com.wexpa.liquidglass.GlassStyle
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals

/** A pressed component gives its glass the library's press, and leaves one the app has chosen alone. */
class GlassPressingTest {
    private val plain = listOf(Glass.Regular, Glass.Clear, Glass.Regular.clarity(.5f), Glass.Regular.tint(Color.Red), GlassMaterialDefaults.control, GlassMaterialDefaults.panel, Glass(GlassStyle()))

    @Test fun glassWithoutAPressGetsTheLibrarys() {
        for (glass in plain) { assertEquals(glass.interactive(), glass.pressing(), "$glass"); assertNotEquals(glass, glass.pressing(), "$glass") }
    }

    @Test fun aPressTheAppHasChosenStays() {
        for (glass in plain) for (response in listOf(GlassInteraction.Calm, GlassInteraction.QuickAction)) {
            val own = glass.interactive(response = response)
            assertEquals(own, own.pressing(), "$glass")
        }
        assertEquals(Glass.ControlCenterTile, Glass.ControlCenterTile.pressing())
    }
}
