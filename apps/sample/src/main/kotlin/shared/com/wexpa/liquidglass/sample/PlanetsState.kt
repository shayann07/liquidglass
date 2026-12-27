package com.wexpa.liquidglass.sample

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Rect

internal enum class PlanetsTab { Planets, Moons, Saved }

/** Everything the planets app remembers besides the page, which its pager keeps. It survives a rotation. */
@Stable
internal class PlanetsState(tab: PlanetsTab = PlanetsTab.Planets, sheet: Boolean = false, darkChoice: Boolean? = null) {
    var tab by mutableStateOf(tab)
    var sheet by mutableStateOf(sheet)
    /** Which half of the sheet's segmented control shows. */
    var sheetMoons by mutableStateOf(false)
    var searching by mutableStateOf(false)
    var query by mutableStateOf("")
    /** The planet whose moons are listed; null lists them all. */
    var moonsOf by mutableStateOf<Planet?>(null)
    /** The theme the user chose; null follows the system. */
    var darkChoice by mutableStateOf(darkChoice)
    var zoom by mutableFloatStateOf(1f)
    val saved = mutableStateListOf<Planet>()
    /** Whether the planet stands beside its text; null until that page is laid out. Not kept: the window decides it. */
    var beside by mutableStateOf<Boolean?>(null)
    /** Where the open sheet's content is, in px in the window. Not kept: the sheet reports it. */
    var sheetBounds by mutableStateOf(Rect.Zero)

    fun toggleSaved(planet: Planet) { if (!saved.remove(planet)) saved.add(planet) }

    fun closeSearch() { searching = false; query = "" }

    companion object {
        val ZoomRange = .8f..1.2f

        val Saver = listSaver<PlanetsState, Any>(
            save = { s ->
                listOf(s.tab.ordinal, s.sheet, s.sheetMoons, s.searching, s.query, s.moonsOf?.ordinal ?: -1,
                    when (s.darkChoice) { null -> -1; false -> 0; true -> 1 }, s.zoom, s.saved.joinToString(",") { it.name })
            },
            restore = { v ->
                PlanetsState(PlanetsTab.entries[v[0] as Int], v[1] as Boolean, when (v[6] as Int) { 0 -> false; 1 -> true; else -> null }).apply {
                    sheetMoons = v[2] as Boolean; searching = v[3] as Boolean; query = v[4] as String
                    moonsOf = Planet.entries.getOrNull(v[5] as Int); zoom = v[7] as Float
                    (v[8] as String).split(',').mapNotNullTo(saved) { name -> Planet.entries.find { it.name == name } }
                }
            },
        )
    }
}

/** What a search for [query] finds: planets first, then moons with the planet they circle. An empty query lists the planets. */
internal fun searchPlanets(query: String): List<Pair<Planet, Moon?>> {
    val text = query.trim()
    val planets = Planet.entries.filter { it.title.contains(text, ignoreCase = true) }.map { it to null }
    if (text.isEmpty()) return planets
    return planets + Planet.entries.flatMap { p -> p.moons.filter { it.name.contains(text, ignoreCase = true) }.map { p to it } }
}

/** [km] with thousands separated, as every figure in the app is written: "142,984 km". */
internal fun kilometres(km: Int): String = km.toString().reversed().chunked(3).joinToString(",").reversed() + " km"
