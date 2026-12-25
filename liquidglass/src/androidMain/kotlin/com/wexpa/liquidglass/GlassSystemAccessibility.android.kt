package com.wexpa.liquidglass

import android.app.UiModeManager
import android.content.Context
import android.database.ContentObserver
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext

@Composable
internal actual fun rememberGlassSystemAccessibility(): GlassSystemAccessibility {
    val context = LocalContext.current
    // A configuration change (which a contrast change raises) reads the settings again.
    val configuration = LocalConfiguration.current
    val reduceMotion = removeAnimations(context).current(configuration)
    return remember(context, configuration, reduceMotion) {
        val contrast = if (Build.VERSION.SDK_INT >= 34) {
            runCatching { context.getSystemService(UiModeManager::class.java)?.contrast ?: 0f }.getOrDefault(0f)
        } else 0f
        GlassSystemAccessibility(reduceMotion = reduceMotion, increaseContrast = contrast > 0f)
    }
}

/** Remove animations: the animator duration scale is 0. One for the process, so every glass element shares one observer. */
private var removeAnimations: GlassWatchedSetting<Boolean>? = null

private fun removeAnimations(context: Context): GlassWatchedSetting<Boolean> = removeAnimations ?: run {
    // The application's resolver, so that no activity is held. A preview may have no application.
    val resolver = (context.applicationContext ?: context).contentResolver
    GlassWatchedSetting(
        read = { runCatching { Settings.Global.getFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) }.getOrDefault(1f) == 0f },
        watch = { onChange ->
            val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
                override fun onChange(selfChange: Boolean) = onChange()
            }
            val watching = runCatching {
                resolver.registerContentObserver(Settings.Global.getUriFor(Settings.Global.ANIMATOR_DURATION_SCALE), false, observer)
            }.isSuccess
            val stop: () -> Unit = { if (watching) resolver.unregisterContentObserver(observer) }
            stop
        },
    ).also { removeAnimations = it }
}
