package com.wexpa.liquidglass

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue

/**
 * A platform setting that glass follows, read through [read]. [watch] subscribes to the platform's change notice and
 * returns what unsubscribes again: once for all the readers on screen, and only while there are any.
 */
internal class GlassWatchedSetting<T : Any>(
    private val read: () -> T,
    private val watch: (onChange: () -> Unit) -> (() -> Unit),
) {
    /** The latest value while something reads it, null otherwise, so that a reader who comes later never gets an old one. */
    private var live by mutableStateOf<T?>(null)
    private var readers = 0
    private var unwatch: (() -> Unit)? = null

    /** The setting now, and again whenever it changes. A new [key] (such as a configuration change) also reads it again. */
    @Composable
    fun current(key: Any? = null): T {
        val entered = remember(this, key) { read() }
        DisposableEffect(this, key) {
            // A notice that was already on its way may still arrive after the last reader left.
            if (readers++ == 0) unwatch = watch { if (readers > 0) live = read() }
            // The setting may have changed since [entered] was read, before anyone watched it.
            live = read()
            onDispose {
                if (--readers == 0) {
                    unwatch?.invoke()
                    unwatch = null
                    live = null
                }
            }
        }
        return live ?: entered
    }
}
