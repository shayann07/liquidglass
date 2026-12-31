package com.wexpa.liquidglass

import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * The menu over colour. iOS 27.4's pull-down menu keeps about 0.9 (dark) and 0.82 (light) of the blurred page's colour about its luma
 * (one clip in each appearance over a coloured picture, 31 December 2026); the tone over the luma is the grey one of [GlassMenuModelTest].
 * Over flat colour, where the blur changes nothing, the menu is therefore `tone(Y) + g (colour - Y)`.
 */
class GlassMenuColourTest {
    private val colours = listOf(Triple(221, 128, 60), Triple(200, 50, 30), Triple(60, 110, 200), Triple(225, 215, 200), Triple(90, 60, 40), Triple(128, 128, 128))

    /** The fitted grey tone of the menu, 0 to 1 in and levels out: dark `53.14 + 170.52 x - 95.22 x^2`, light `135.06 + 159.10 x - 35.25 x^2`. */
    private fun tone(x: Double, dark: Boolean) = if (dark) 53.14 + 170.52 * x - 95.22 * x * x else 135.06 + 159.10 * x - 35.25 * x * x

    @Test fun theMenuKeepsThePagesColour() {
        val wrong = ArrayList<String>()
        for (dark in listOf(true, false)) GlassLabScene(GlassStyle.menu(dark)).use { scene ->
            val gain = if (dark) 0.9 else 0.82
            for ((r, g, b) in colours) {
                val out = scene.render(IntArray(scene.width * scene.height) { (0xFF shl 24) or (r shl 16) or (g shl 8) or b })
                val middle = (scene.pillY + scene.pillH / 2) * scene.width + scene.pillX + scene.pillW / 2
                val got = listOf(16, 8, 0).map { (out[middle] ushr it) and 0xFF }
                val y = 0.2126 * r + 0.7152 * g + 0.0722 * b
                val want = listOf(r, g, b).map { (tone(y / 255, dark) + gain * (it - y)).roundToInt().coerceIn(0, 255) }
                val line = "${if (dark) "dark" else "light"} over ($r, $g, $b): $got, expected $want"
                println("MENU_COLOUR $line")
                if (got.indices.any { abs(got[it] - want[it]) > 3 }) wrong += line
            }
        }
        assertTrue(wrong.isEmpty(), wrong.joinToString("\n"))
    }
}
