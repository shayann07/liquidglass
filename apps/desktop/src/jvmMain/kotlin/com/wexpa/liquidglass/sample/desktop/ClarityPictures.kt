package com.wexpa.liquidglass.sample.desktop

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.wexpa.liquidglass.GlassTabBar
import com.wexpa.liquidglass.LiquidGlassTheme
import com.wexpa.liquidglass.glassEffect
import com.wexpa.liquidglass.material3.AssistChip
import com.wexpa.liquidglass.material3.Button
import com.wexpa.liquidglass.material3.Card
import com.wexpa.liquidglass.material3.FilledTonalButton
import com.wexpa.liquidglass.material3.FilterChip
import com.wexpa.liquidglass.material3.GlassMaterialDefaults
import com.wexpa.liquidglass.material3.SegmentedButton
import com.wexpa.liquidglass.material3.SegmentedButtonDefaults
import com.wexpa.liquidglass.material3.SingleChoiceSegmentedButtonRow
import com.wexpa.liquidglass.material3.Slider
import com.wexpa.liquidglass.material3.Switch
import com.wexpa.liquidglass.sample.Planet
import com.wexpa.liquidglass.sample.PlanetScene
import com.wexpa.liquidglass.sample.planetColors
import com.wexpa.liquidglass.sample.planetGround

/** One page with every kind of component, and the app's own sheet and menu, at regular glass, halfway and clear: the README's picture of `clarity`. */
internal fun clarityPictures(stage: CaptureStage) {
    for ((name, clarity) in listOf("regular" to 0f, "half" to .5f, "clear" to 1f)) for (dark in listOf(true, false)) {
        val theme = if (dark) "dark" else "light"
        stage.show(390, 844, 2f, dark, Planet.Jupiter, content = { EveryComponent(dark, clarity) }) { save("every-$name-$theme") }
        stage.app(390, 844, 2f, dark, Planet.Jupiter) {
            state.clarity = clarity; run(20)
            state.sheet = true; run(60); save("sheet-$name-$theme")
        }
        stage.app(390, 844, 2f, dark, Planet.Jupiter) {
            state.clarity = clarity; state.tab = com.wexpa.liquidglass.sample.PlanetsTab.Moons; run(60)
            tap("settings"); run(60); save("menu-$name-$theme")
        }
    }
}

@Composable
private fun EveryComponent(dark: Boolean, clarity: Float) {
    val planet = Planet.Jupiter
    MaterialTheme(colorScheme = planetColors(planet, dark)) {
        LiquidGlassTheme(dark = dark, background = planetGround(dark), clarity = clarity) {
            Box(Modifier.fillMaxSize().background(planetGround(dark))) {
                PlanetScene(planet, dark, Modifier.fillMaxSize()) { size -> Offset(size.width * .5f, size.height * .47f) to size.width * .78f }
                Column(Modifier.fillMaxSize().padding(horizontal = 20.dp).padding(top = 60.dp), Arrangement.spacedBy(18.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Button({}) { Text("Visit") }
                        FilledTonalButton({}) { Text("Share") }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        FilterChip(true, {}, { Text("Rings") })
                        FilterChip(false, {}, { Text("Moons") })
                        AssistChip({}, { Text("Nearby") })
                    }
                    Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(28.dp)) {
                        Column(Modifier.padding(20.dp), Arrangement.spacedBy(16.dp)) {
                            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) { Text("Great Red Spot"); Switch(true, {}) }
                            Slider(.6f, {})
                            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                                listOf("Facts", "Moons", "Maps").forEachIndexed { i, label ->
                                    SegmentedButton(i == 0, {}, SegmentedButtonDefaults.itemShape(i, 3)) { Text(label) }
                                }
                            }
                        }
                    }
                    Box(Modifier.fillMaxWidth().glassEffect(GlassMaterialDefaults.menu, RoundedCornerShape(24.dp)).padding(20.dp)) {
                        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) { Text("Copy", color = ink(dark)); Text("Save the picture", color = ink(dark)) }
                    }
                }
                GlassTabBar(3, 0, {}, Modifier.align(Alignment.BottomCenter).padding(horizontal = 20.dp).padding(bottom = 24.dp)) { index, selected ->
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(Modifier.size(22.dp).background(if (selected) planet.accent(dark) else ink(dark), RoundedCornerShape(if (index == 1) 6.dp else 11.dp)))
                        Text(listOf("Planets", "Moons", "Saved")[index], color = if (selected) planet.accent(dark) else ink(dark), style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }
    }
}

private fun ink(dark: Boolean) = if (dark) Color.White else Color(0xFF101418)
