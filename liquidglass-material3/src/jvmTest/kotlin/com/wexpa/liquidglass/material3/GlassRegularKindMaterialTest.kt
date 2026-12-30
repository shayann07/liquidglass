package com.wexpa.liquidglass.material3

import androidx.compose.ui.unit.dp
import com.wexpa.liquidglass.Glass
import com.wexpa.liquidglass.GlassLight
import com.wexpa.liquidglass.GlassStyle
import kotlin.test.Test
import kotlin.test.assertEquals

/** The Material components' glass is the library's own with iOS 27's rim, and a card's page is blurred first: nothing else is changed, field by field. */
class GlassRegularKindMaterialTest {
    /** iOS 27's rim, written out here so that a change to how the glasses are built cannot change what they are. */
    private fun GlassStyle.ios27(dark: Boolean) = copy(
        bevel = 1.6.dp, bevelPeak = 0f, specular = 0.27f, specularPower = 2.6f,
        outerContour = if (dark) 0.61f else -0.30f, outerContourFloor = if (dark) 0f else 0.13f, dispersion = 0f,
    )

    private fun check(name: String, glass: Glass, style: (Boolean) -> GlassStyle) {
        for (dark in listOf(true, false)) {
            assertEquals(style(dark).ios27(dark), glass.style(dark), "$name, dark=$dark")
            assertEquals(GlassLight(0f, -1f), glass.light(dark), "$name's light, dark=$dark")
        }
    }

    @Test fun everyGlassIsTheLibrarysWithIos27sRim() {
        check("control", GlassMaterialDefaults.control) { Glass.Regular.style(it)!! }
        check("toolbar", GlassMaterialDefaults.toolbar) { Glass.Regular.style(it)!! }
        check("menu", GlassMaterialDefaults.menu) { GlassStyle.menu(it) }
        check("sheet", GlassMaterialDefaults.sheet) { GlassStyle.sheet(it) }
        check("panel", GlassMaterialDefaults.panel) { Glass.Regular.style(it)!!.copy(backdropSigma = 7.7.dp) }
    }

    /** A toolbar and a button are the same glass: iOS's toolbar was found to be plain in-app glass (#200). */
    @Test fun aToolbarIsAControl() = assertEquals(GlassMaterialDefaults.control, GlassMaterialDefaults.toolbar)
}
