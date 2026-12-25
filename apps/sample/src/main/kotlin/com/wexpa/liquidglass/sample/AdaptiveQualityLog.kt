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

/** The screens in front, in the order they came: more than one in split screen. */
private val screensInFront = LinkedHashSet<ComponentActivity>()

/**
 * The listener is the whole process's, so it is there only while a measured screen is in front. A line names the screens
 * in front, not the one that stepped: a step does not say whose it is, and a screen behind may still recover its scale.
 */
@OptIn(LiquidGlassDiagnosticApi::class)
internal fun ComponentActivity.logAdaptiveQuality() {
    lifecycle.addObserver(LifecycleEventObserver { _, event ->
        when (event) {
            Lifecycle.Event.ON_RESUME -> screensInFront += this
            Lifecycle.Event.ON_PAUSE -> screensInFront -= this
            else -> return@LifecycleEventObserver
        }
        LiquidGlassDiagnostics.adaptiveQualityListener = if (screensInFront.isEmpty()) null else { factor ->
            Log.i("GlassAdaptive", "factor $factor, in front: ${screensInFront.joinToString { it.javaClass.simpleName }}")
        }
    })
}
