package com.wexpa.liquidglass.sample

import android.os.Bundle
import android.provider.Settings
import android.graphics.Color
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.CompositionLocalProvider

/**
 * Loupe, the sample's launcher screen: a planet under a glass magnifier.
 * See [LoupeScreen].
 *
 *     adb shell am start -n com.wexpa.liquidglass.sample/.LoupeActivity
 */
class LoupeActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        // The system's "Remove animations" switch sets the animator scale to 0.
        val reduceMotion = Settings.Global.getFloat(contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
        setContent { CompositionLocalProvider(LocalPlanetPictures provides planetPictures(this)) { LoupeScreen(reduceMotion = reduceMotion,
            // The status bar's icons follow the screen's own theme, which can differ from the system's.
            onDarkChange = { dark -> SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { dark }.let { enableEdgeToEdge(it, it) } }) } }
    }
}
