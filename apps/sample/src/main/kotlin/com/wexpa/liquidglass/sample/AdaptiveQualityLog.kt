package com.wexpa.liquidglass.sample

import android.content.Intent
import android.util.Log
import com.wexpa.liquidglass.LiquidGlassDiagnosticApi
import com.wexpa.liquidglass.LiquidGlassDiagnostics

/**
 * The theme's own resolution steps for a measurement run (#250): logs each one under the tag "GlassAdaptive" and
 * returns whether the screen should adapt (`--ez adaptive false` turns it off).
 */
@OptIn(LiquidGlassDiagnosticApi::class)
internal fun Intent?.adaptiveQuality(): Boolean {
    LiquidGlassDiagnostics.adaptiveQualityListener = { Log.i("GlassAdaptive", "factor $it") }
    return this?.getBooleanExtra("adaptive", true) ?: true
}
