package com.wexpa.liquidglass

import android.content.Context
import android.os.StrictMode
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext

private var asked = false

/** Beside Android's own store of linked programs: the system empties this folder with an update of the app, as it does that store. */
private fun linkedOnce(context: Context) = File(context.codeCacheDir, "liquidglass-linked")

/**
 * On the first start after an install the page comes first, then the glass in view, then the programs that only a touch needs.
 * All in the first frame, they kept a phone with a Mali-G57 on its start screen for 4.4 s and on a black one for 3.5 more.
 */
@Composable
internal actual fun GlassAfterThePage() {
    if (LocalInspectionMode.current) return
    val context = LocalContext.current.applicationContext ?: return
    if (!asked) {
        asked = true
        if (LiquidGlassSupport.hasShaders && !isLinked(context)) glassFirstStart = GlassFirstStart.Page
    }
    if (glassFirstStart != GlassFirstStart.Done) LaunchedEffect(Unit) {
        // Two frames each: the first may be the one this was composed for.
        repeat(2) { withFrameNanos {} }
        if (glassFirstStart == GlassFirstStart.Page) glassFirstStart = GlassFirstStart.Glass
        repeat(2) { withFrameNanos {} }
        glassFirstStart = GlassFirstStart.Done
        // Done takes this effect out of the composition, which must not take the note with it.
        // An empty container has linked nothing: the next start is a first one still.
        if (glassHasDrawn) withContext(NonCancellable + Dispatchers.IO) {
            // Where it cannot be written, the next start is another first one.
            runCatching { linkedOnce(context).createNewFile() }.isSuccess
        }
    }
}

/** One look at one file, once in a process. */
private fun isLinked(context: Context): Boolean {
    val policy = StrictMode.allowThreadDiskReads()
    try {
        return runCatching { linkedOnce(context).exists() }.getOrDefault(true)
    } finally {
        StrictMode.setThreadPolicy(policy)
    }
}
