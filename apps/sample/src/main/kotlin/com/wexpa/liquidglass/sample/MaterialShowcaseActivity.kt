package com.wexpa.liquidglass.sample

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.CompositionLocalProvider

/** The planets app, the sample's first screen, shared with the desktop app and the web demo. See [MaterialShowcase]. */
@OptIn(com.wexpa.liquidglass.LiquidGlassDiagnosticApi::class)
class MaterialShowcaseActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        com.wexpa.liquidglass.LiquidGlassDiagnostics.off = intent?.getIntExtra("off", 0) ?: 0
        val adaptive = adaptiveQuality()
        // The system's "Remove animations" switch sets the animator scale to 0.
        val reduceMotion = Settings.Global.getFloat(contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
        setContent {
            CompositionLocalProvider(LocalPlanetPictures provides planetPictures(this), com.wexpa.liquidglass.LocalGlassAdaptiveQuality provides adaptive) {
                MaterialShowcase(
                    onSwitchScreen = { startActivity(Intent(this, LoupeActivity::class.java)) },
                    reduceMotion = reduceMotion,
                    onThemeShown = ::matchSystemBars,
                )
            }
        }
    }

    /** The system bars' icons follow the app's theme, which the user can set apart from the system's. */
    private fun matchSystemBars(dark: Boolean) {
        val style = if (dark) SystemBarStyle.dark(Color.TRANSPARENT) else SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
        enableEdgeToEdge(style, style)
    }
}
