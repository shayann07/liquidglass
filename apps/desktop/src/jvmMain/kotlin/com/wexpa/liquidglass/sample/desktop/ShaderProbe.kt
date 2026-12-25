@file:OptIn(androidx.compose.ui.InternalComposeUiApi::class)

package com.wexpa.liquidglass.sample.desktop

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.wexpa.liquidglass.material3.*

internal var probeTab by mutableStateOf(0)

@Composable
private fun Bar() = NavigationBar(accessory = { Text("S") }, onAccessoryClick = {}) {
    for (i in 0..2) NavigationBarItem(probeTab == i, { probeTab = i }, icon = { Text("o") }, label = { Text("t$i") })
}

private val cases: List<Pair<String, @Composable () -> Unit>> = listOf(
    "nothing" to {}, "iconbutton" to { IconButton({}) { Text("i") } }, "button" to { Button({}) { Text("b") } },
    "chip-off" to { FilterChip(false, {}, { Text("c") }) }, "chip-on" to { FilterChip(true, {}, { Text("c") }) },
    "card" to { Card({}) { Text("card", Modifier.padding(40.dp)) } }, "bar" to { Bar() },
)

internal fun CaptureStage.probe() {
    for (dark in listOf(false, true)) for (ground in listOf(false, true)) for ((name, case) in cases) {
        probeTab = 0
        val label = "$name dark=$dark ground=$ground"
        fun mark(what: String) { Thread.sleep(700); println("PROBE $label $what"); System.err.println("PROBE $label $what"); System.out.flush(); Thread.sleep(300) }
        mark("start")
        scene(390, 400, dark, { Scaffold { Box(Modifier.fillMaxSize(), Alignment.Center) {
            if (ground) Canvas(Modifier.fillMaxSize()) { drawRect(androidx.compose.ui.graphics.Color(0xFFDBE3E6)) }
            case()
        } } }) { frames ->
            frames(40); write(draw(), "probe-$name-$dark-$ground")
            mark("still done")
            if (name == "bar") { probeTab = 2; frames(60); mark("moved") }
        }
    }
}
