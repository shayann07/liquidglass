package com.wexpa.liquidglass.sample

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import kotlin.test.Test
import kotlin.test.assertTrue

/** Where the planets stand and how they travel, on a phone and in a wide window (px at density 1, texts as measured there). */
class PlanetStageTest {
    private class Page(val name: String, val size: Size, val layout: PageLayout, val beside: Boolean)

    private val pages = listOf(
        Page("phone", Size(390f, 844f), PageLayout(Rect(24f, 24f, 210f, 83f), Rect(24f, 83f, 190f, 105f), Rect(16f, 674f, 374f, 758f)), false),
        Page("small phone", Size(360f, 640f), PageLayout(Rect(24f, 24f, 210f, 83f), Rect(24f, 83f, 190f, 105f), Rect(16f, 470f, 344f, 554f)), false),
        Page("wide", Size(1200f, 750f), PageLayout(Rect(64f, 240f, 394f, 363f), Rect(64f, 363f, 280f, 390f), Rect(64f, 430f, 394f, 514f)), true),
        Page("full hd", Size(1920f, 1080f), PageLayout(Rect(64f, 405f, 394f, 528f), Rect(64f, 528f, 280f, 555f), Rect(64f, 595f, 394f, 679f)), true),
        Page("ultra wide", Size(2560f, 1080f), PageLayout(Rect(64f, 405f, 394f, 528f), Rect(64f, 528f, 280f, 555f), Rect(64f, 595f, 394f, 679f)), true),
        Page("landscape phone", Size(844f, 390f), PageLayout(Rect(24f, 73f, 210f, 132f), Rect(24f, 132f, 190f, 154f), Rect(24f, 170f, 304f, 254f)), true),
    )

    private fun Page.place(planet: Planet, zoom: Float = 1f) = planetPlace(planet, size, layout, beside, 78f, 400f, zoom)

    @Test fun neighboursNeverTouchAndTheLeavingOneIsGone() {
        for (page in pages) for ((a, b) in Planet.entries.zipWithNext()) for (zoom in listOf(.8f, 1f, 1.2f)) {
            val from = page.place(a, zoom); val to = page.place(b, zoom)
            val travel = planetTravel(from, to, page.size.width)
            assertTrue(from.end - travel <= .01f, "${page.name}: $a still shows when $b has arrived")
            assertTrue(to.start + travel >= page.size.width - .01f, "${page.name}: $b already shows before the swipe")
            for (y in 0..page.size.height.toInt()) {
                assertTrue(to.startAt(y.toFloat()) + travel > from.endAt(y.toFloat()), "${page.name}: $a and $b touch at $y")
            }
        }
    }

    /** On a phone a planet runs behind the card and the bar; beside the text, behind most of the bar and the search button only. */
    @Test fun everyPlanetReachesTheGlassAndLeavesTheTextFree() {
        for (page in pages) for (planet in Planet.entries) for (zoom in listOf(.8f, 1f, 1.2f)) {
            val place = page.place(planet, zoom)
            val bar = page.size.height - 78f + 8f
            assertTrue(place.centre.y + place.radius >= bar, "${page.name}: $planet ends above the tab bar")
            val card = page.layout.card
            if (page.beside) {
                val width = page.size.width
                assertTrue(place.startAt(bar) <= width / 2f - 200f + 400f * .32f, "${page.name}: $planet misses the tab bar")
                assertTrue(place.endAt(bar) >= width / 2f + 200f, "${page.name}: $planet misses the search button")
                assertTrue(place.centre.x - place.radius > card.right - 1f, "${page.name}: $planet's disc lies behind the text")
            } else assertTrue(place.start < card.right && place.end > card.left, "${page.name}: $planet passes beside the card")
            for (text in listOf(page.layout.name, page.layout.place)) for (y in text.top.toInt()..text.bottom.toInt()) {
                assertTrue(place.startAt(y.toFloat()) > text.right, "${page.name}: $planet lies behind its text at $y")
            }
        }
    }
}
