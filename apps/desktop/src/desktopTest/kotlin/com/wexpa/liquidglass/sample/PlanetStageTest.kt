package com.wexpa.liquidglass.sample

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import kotlin.math.hypot
import kotlin.test.Test
import kotlin.test.assertTrue

/** Where the planets stand and how they travel, on a phone and in a wide window (px at density 1, texts as measured there). */
class PlanetStageTest {
    private class Page(val name: String, val size: Size, val layout: PageLayout, val beside: Boolean)

    private val pages = listOf(
        Page("phone", Size(390f, 844f), PageLayout(Rect(24f, 24f, 210f, 83f), Rect(24f, 83f, 190f, 105f), Rect(16f, 674f, 374f, 758f)), false),
        Page("small phone", Size(360f, 640f), PageLayout(Rect(24f, 24f, 210f, 83f), Rect(24f, 83f, 190f, 105f), Rect(16f, 470f, 344f, 554f)), false),
        Page("wide", Size(1200f, 750f), PageLayout(Rect(64f, 120f, 440f, 243f), Rect(64f, 243f, 280f, 270f), Rect(64f, 564f, 394f, 648f)), true),
        Page("full hd", Size(1920f, 1080f), PageLayout(Rect(64f, 173f, 440f, 296f), Rect(64f, 296f, 280f, 323f), Rect(64f, 894f, 394f, 978f)), true),
        Page("landscape phone", Size(844f, 390f), PageLayout(Rect(24f, 16f, 210f, 75f), Rect(24f, 75f, 190f, 97f), Rect(24f, 220f, 354f, 304f)), true),
    )

    private fun Page.place(planet: Planet, zoom: Float = 1f) = planetPlace(planet, size, layout, beside, 78f, zoom)

    @Test fun neighboursNeverTouchAndTheLeavingOneIsGone() {
        for (page in pages) for ((a, b) in Planet.entries.zipWithNext()) for (zoom in listOf(.8f, 1f, 1.2f)) {
            val from = page.place(a, zoom); val to = page.place(b, zoom)
            val travel = planetTravel(from, to, page.size.width)
            assertTrue(from.end - travel <= .01f, "${page.name}: $a still shows when $b has arrived")
            assertTrue(to.start + travel >= page.size.width - .01f, "${page.name}: $b already shows before the swipe")
            assertTrue(to.start + travel >= from.end - .01f, "${page.name}: $a and $b overlap")
        }
    }

    @Test fun everyDiscReachesTheGlassAndLeavesTheNameFree() {
        for (page in pages) for (planet in Planet.entries) {
            val place = page.place(planet)
            assertTrue(place.centre.y + place.radius >= page.size.height - 78f + 8f, "${page.name}: $planet ends above the tab bar")
            val card = page.layout.card
            assertTrue(place.start < card.right && place.end > card.left, "${page.name}: $planet passes beside the card")
            for (text in listOf(page.layout.name, page.layout.place)) {
                val near = hypot((place.centre.x - text.right).coerceAtLeast(0f), (place.centre.y - text.bottom).coerceAtLeast(0f))
                assertTrue(near >= place.radius, "${page.name}: $planet lies behind its text ($near < ${place.radius})")
            }
        }
    }
}
