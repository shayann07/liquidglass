package com.wexpa.liquidglass

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember

/**
 * A platform setting that glass follows, read through [read]. [watch] subscribes to the platform's change notice and
 * returns what unsubscribes again.
 */
internal class GlassWatchedSetting<T : Any>(
    private val read: () -> T,
    private val watch: (onChange: () -> Unit) -> (() -> Unit),
) {
    /** The setting now. A new [key] (such as a configuration change) reads it again. */
    @Composable
    fun current(key: Any? = null): T = remember(this, key) { read() }
}
