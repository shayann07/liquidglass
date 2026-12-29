package com.wexpa.liquidglass.sample.web

import androidx.compose.runtime.*
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.window.ComposeViewport
import com.wexpa.liquidglass.LiquidGlassDiagnosticApi
import com.wexpa.liquidglass.LiquidGlassDiagnostics
import com.wexpa.liquidglass.sample.LocalPlanetPictures
import com.wexpa.liquidglass.sample.LoupeScreen
import com.wexpa.liquidglass.sample.MaterialShowcase
import kotlin.js.ExperimentalWasmJsInterop
import kotlin.js.JsAny
import kotlin.js.Promise
import kotlin.js.js
import kotlinx.browser.document
import kotlinx.browser.window
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.first
import org.w3c.dom.events.Event

/**
 * The live demo: the planets app, built from `liquidglass-material3` (also at `#material3`, its address
 * before it opened first), or Atlas Studio at `#atlas`. Each links to the other. index.html shows a loader until [awaitSettledFrames] returns.
 */
@OptIn(ExperimentalWasmJsInterop::class, LiquidGlassDiagnosticApi::class)
fun main() {
    // The Wasm has downloaded and started; what is left is the first frames.
    document.getElementById("loader-title")?.textContent = "Preparing the glass"
    // The loader's long-wait notice reads this: before it, the wait is the download, after it the shader compile (#78).
    document.getElementById("loader")?.setAttribute("data-stage", "started")
    // Skia's runtime goes on loading meanwhile. An error in there reaches the loader as an unhandled rejection.
    glassBegun().then<JsAny?> {
        // While the browser compiles the glass in the background, the app is there already, on the plain surfaces of a device without shaders.
        if (document.getElementById("loader")?.getAttribute("data-glass") == "linking") {
            LiquidGlassDiagnostics.standIn = true
            document.getElementById("loader")?.setAttribute("data-surface", "plain")
            glassReady().then<JsAny?> { LiquidGlassDiagnostics.standIn = false; null }
        }
        showApp(); null
    }
}

/** index.html's promise that the large glass programs are linking, or that they will not be linked ahead. It never rejects (#78). */
@OptIn(ExperimentalWasmJsInterop::class)
private fun glassBegun(): Promise<JsAny?> = js("window.glassBegun || Promise.resolve()")

/** That they are linked, or that the wait for them is over. It never rejects either. */
@OptIn(ExperimentalWasmJsInterop::class)
private fun glassReady(): Promise<JsAny?> = js("window.glassReady || Promise.resolve()")

/**
 * Holds the focus in an unseen field until the search's own takes it a few frames after the tap: Safari on an iPhone gives a field its caret and keyboard
 * only within a tap, or from another field that has them.
 */
@OptIn(ExperimentalWasmJsInterop::class)
private fun expectTyping(): Unit = js(
    """(function () {
        var held = document.createElement('input');
        held.setAttribute('aria-hidden', 'true'); held.autocomplete = 'off';
        held.style.cssText = 'position:fixed;left:0;top:0;width:1px;height:1px;border:0;padding:0;opacity:0;font-size:16px;pointer-events:none';
        document.body.appendChild(held); held.focus({ preventScroll: true });
        setTimeout(function () { held.remove(); }, 1000);
    })()""")

@OptIn(ExperimentalComposeUiApi::class, LiquidGlassDiagnosticApi::class)
private fun showApp() {
    // Not the body: Compose replaces its container's children, and the loader must outlive the first frames.
    ComposeViewport(document.getElementById("app")!!) {
        LaunchedEffect(Unit) {
            if (!awaitSettledFrames()) println("LiquidGlass demo: no frame settled within $SettleFrameCap frames; showing the app anyway")
            // A failure index.html reported while the frames settled stays on screen.
            val loader = document.getElementById("loader")
            if (loader?.getAttribute("data-state") != "failed") loader?.setAttribute("data-state", "ready")
            if (loader?.getAttribute("data-surface") == "plain") {
                snapshotFlow { LiquidGlassDiagnostics.standIn }.first { !it }
                awaitSettledFrames()
                loader.setAttribute("data-surface", "glass")
            }
        }
        AnswerWhenAsked()
        val pictures = remember { fetchedPlanetPictures() }
        var atlas by remember { mutableStateOf(window.location.hash == "#atlas") }
        // The browser's Back button moves between the two apps as well.
        DisposableEffect(Unit) {
            val follow: (Event) -> Unit = { atlas = window.location.hash == "#atlas" }
            window.addEventListener("hashchange", follow)
            onDispose { window.removeEventListener("hashchange", follow) }
        }
        CompositionLocalProvider(LocalPlanetPictures provides pictures) {
            if (atlas) LoupeScreen(onSwitchScreen = { window.location.hash = "material3" }) else MaterialShowcase(onSwitchScreen = { window.location.hash = "atlas" },
                reduceMotion = remember { window.matchMedia("(prefers-reduced-motion: reduce)").matches },
                onThemeShown = { dark -> document.documentElement?.setAttribute("data-theme", if (dark) "dark" else "light") },
                onSearchTap = ::expectTyping)
        }
    }
}

/** index.html asks after an uncaught error whether the app still runs. It says so in a frame of its own: a Compose that has stopped has none. */
@Composable
private fun AnswerWhenAsked() = LaunchedEffect(Unit) {
    val asked = Channel<Unit>(Channel.CONFLATED)
    val ask: (Event) -> Unit = { asked.trySend(Unit) }
    window.addEventListener("liquidglass-ask", ask)
    try {
        var answers = 0
        for (question in asked) { withFrameNanos { }; document.getElementById("loader")?.setAttribute("data-alive", "${++answers}") }
    } finally { window.removeEventListener("liquidglass-ask", ask) }
}

private const val SettleFrameCap = 60

/** Consecutive quick frames that count as settled: one quick frame can come before a slow one. */
private const val SettledFrames = 3

/**
 * True once [SettledFrames] frames in a row each follow the previous one within 100 ms; false after
 * [SettleFrameCap] frames without that. On a first visit the opening frames compile the glass shaders,
 * about 2 s each on a laptop's integrated GPU (review/atlas/web-demo-load-2026-10-20); the page would
 * show them as a black or half-drawn canvas. False still reveals the app: a device that never draws
 * frames that fast (a slow GPU, a heavy scene) would otherwise keep the loader up for good.
 */
private suspend fun awaitSettledFrames(): Boolean {
    var last = withFrameNanos { it }
    var quick = 0
    repeat(SettleFrameCap) {
        val now = withFrameNanos { it }
        quick = if (now - last < 100_000_000L) quick + 1 else 0
        if (quick >= SettledFrames) return true
        last = now
    }
    return false
}
