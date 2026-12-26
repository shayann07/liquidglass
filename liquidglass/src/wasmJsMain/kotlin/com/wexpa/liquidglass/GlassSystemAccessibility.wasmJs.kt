package com.wexpa.liquidglass

import androidx.compose.runtime.Composable

private fun mediaMatches(query: String): Boolean = js("window.matchMedia(query).matches")

/** Calls [onChange] whenever the media [query]'s answer changes; the result is what [stopWatching] takes. */
private fun watchMedia(query: String, onChange: () -> Unit): JsAny = js(
    """{
        const list = window.matchMedia(query);
        const listener = () => onChange();
        list.addEventListener('change', listener);
        return () => list.removeEventListener('change', listener);
    }"""
)

private fun stopWatching(watching: JsAny): Unit = js("watching()")

private fun mediaSetting(query: String) = GlassWatchedSetting(
    read = { mediaMatches(query) },
    watch = { onChange ->
        val watching = watchMedia(query, onChange)
        val stop: () -> Unit = { stopWatching(watching) }
        stop
    },
)

private val reducedMotion = mediaSetting("(prefers-reduced-motion: reduce)")
private val reducedTransparency = mediaSetting("(prefers-reduced-transparency: reduce)")
private val moreContrast = mediaSetting("(prefers-contrast: more)")

@Composable
internal actual fun rememberGlassSystemAccessibility(): GlassSystemAccessibility = GlassSystemAccessibility(
    reduceMotion = reducedMotion.current(),
    reduceTransparency = reducedTransparency.current(),
    increaseContrast = moreContrast.current(),
)
