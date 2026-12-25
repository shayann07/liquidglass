package com.wexpa.liquidglass.sample

import android.util.Log
import androidx.activity.ComponentActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.wexpa.liquidglass.LiquidGlassDiagnosticApi
import com.wexpa.liquidglass.LiquidGlassDiagnostics

/**
 * The theme's own resolution steps for a measurement run (#250): logs each one under the tag "GlassAdaptive" while this
 * screen is in front, and returns whether it should adapt (`--ez adaptive false` turns it off).
 */
internal fun ComponentActivity.adaptiveQuality(): Boolean {
    logAdaptiveQuality()
    return intent?.getBooleanExtra("adaptive", true) ?: true
}

/** The listener is the whole process's, so a screen has it only while it is in front. */
@OptIn(LiquidGlassDiagnosticApi::class)
internal fun ComponentActivity.logAdaptiveQuality() {
    val screen = javaClass.simpleName
    lifecycle.addObserver(LifecycleEventObserver { _, event ->
        when (event) {
            Lifecycle.Event.ON_RESUME -> LiquidGlassDiagnostics.adaptiveQualityListener = { Log.i("GlassAdaptive", "factor $it $screen") }
            Lifecycle.Event.ON_PAUSE -> LiquidGlassDiagnostics.adaptiveQualityListener = null
            else -> {}
        }
    })
}
