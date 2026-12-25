package com.wexpa.liquidglass.sample

import android.os.Bundle
import android.util.Log
import androidx.compose.runtime.CompositionLocalProvider
import com.wexpa.liquidglass.LiquidGlassDiagnosticApi
import com.wexpa.liquidglass.LiquidGlassDiagnostics
import com.wexpa.liquidglass.LocalGlassAdaptiveQuality
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import com.wexpa.liquidglass.rememberGlassSearchState
import com.wexpa.liquidglass.GlassTabBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag

/**
 * The Calm navigation comparison scene ([PhoneScene], the one the desktop replay renders) on a
 * device or emulator, for Android verification of the current Calm selector.
 *
 * `adb shell am start -n com.wexpa.liquidglass.sample/.PhoneActivity [--ez natural true] [--ez clear true] [--es flat 28|r,g,b] [--ei select 2] [--ez search true]`
 *
 * "search": the search button opens the library's search mode (#112), with the field kept above the keyboard and the
 * system's back closing it. Off by default, so comparisons render the scene as before.
 */
@OptIn(LiquidGlassDiagnosticApi::class)
class PhoneActivity : ComponentActivity() {
    /** "adaptiveDeadlineScale", applied only while this screen is in front: the setting is the whole process's. */
    private var deadlineScale: Float? = null

    override fun onResume() { super.onResume(); LiquidGlassDiagnostics.adaptiveDeadlineScale = deadlineScale }

    override fun onPause() { LiquidGlassDiagnostics.adaptiveDeadlineScale = null; super.onPause() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val natural = intent?.getBooleanExtra("natural", true) ?: true
        // "light": light Calm over the light palette (measured on the owner's light recording, 17 October).
        val light = intent?.getBooleanExtra("light", false) ?: false
        // "renderScale": record the glass at a fraction of full resolution (performance comparisons).
        val renderScale = intent?.getFloatExtra("renderScale", 1f) ?: 1f
        // "adaptive": LocalGlassAdaptiveQuality on (#118). "adaptiveDeadlineScale": count a frame as missed past this
        // fraction of its deadline, to drive the governor on a phone that meets its deadlines. Steps are logged
        // under the tag "GlassAdaptive".
        val adaptive = intent?.getBooleanExtra("adaptive", false) ?: false
        // "clear": the CalmClear bar (App Store / WhatsApp). "flat": a flat page under the bar, a grey level "28" or
        // "r,g,b" (#203 device check of the bar's tone). "select": the tab selected at start.
        val clear = intent?.getBooleanExtra("clear", false) ?: false
        // Rejected as a whole unless it is exactly one or three integers in 0..255, so a typo never draws a wrong page.
        val flat = intent?.getStringExtra("flat")?.split(',')?.map { it.trim().toIntOrNull()?.takeIf { v -> v in 0..255 } }
            ?.takeIf { v -> (v.size == 1 || v.size == 3) && v.all { it != null } }?.map { it!! }?.let { v ->
                if (v.size == 1) Color(v[0], v[0], v[0]) else Color(v[0], v[1], v[2])
            }
        val initial = intent?.getIntExtra("select", 0) ?: 0
        val search = intent?.getBooleanExtra("search", false) ?: false
        // "appstore": the App Store scene's five-tab bar instead of the Phone scene (#70 device check).
        val appStore = intent?.getBooleanExtra("appstore", false) ?: false
        if (adaptive) {
            deadlineScale = intent?.getFloatExtra("adaptiveDeadlineScale", 1f)?.takeIf { it != 1f }
            LiquidGlassDiagnostics.adaptiveQualityListener = { Log.i("GlassAdaptive", "factor $it") }
        }
        setContent {
            var selected by remember { mutableIntStateOf(initial) }
            val searchState = if (search) rememberGlassSearchState() else null
            BackHandler(enabled = searchState?.expanded == true) { searchState?.collapse() }
            val palette = if (light) PhonePalette.Light else if (natural) PhonePalette.Natural else PhonePalette.Recorded
            CompositionLocalProvider(LocalGlassAdaptiveQuality provides adaptive) {
            Box(Modifier.fillMaxSize().background(flat ?: palette.page), contentAlignment = Alignment.BottomCenter) {
                // The whole scene rides up with the keyboard: the search row sits at a fixed place inside it.
                val ime = if (search) Modifier.imePadding() else Modifier
                if (appStore) AppStoreScene(selected, { selected = it }, Modifier.navigationBarsPadding(), light = light,
                    style = AppStoreGeometry.style(GlassTabBarStyle.CalmClear(dark = !light), light))
                else PhoneScene(selected, { selected = it }, Modifier.navigationBarsPadding().then(ime).testTag("phone-scene"),
                    searchState = searchState, palette = palette,
                    style = PhoneGeometry.style(if (clear) GlassTabBarStyle.CalmClear(dark = !light) else GlassTabBarStyle.Calm(dark = !light)),
                    renderScale = renderScale, callsBadge = if (flat != null) 0 else 2, flatPage = flat)
            }
            }
        }
    }
}
