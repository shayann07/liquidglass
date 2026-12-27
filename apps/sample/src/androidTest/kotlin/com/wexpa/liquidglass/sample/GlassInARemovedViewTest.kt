package com.wexpa.liquidglass.sample

import android.os.SystemClock
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.ComposeView
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.wexpa.liquidglass.LiquidGlassTheme
import com.wexpa.liquidglass.material3.Button
import com.wexpa.liquidglass.material3.Scaffold
import java.lang.ref.WeakReference
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

/**
 * A Compose screen taken out of a window that stays, as a Fragment's is: nothing of it may hang on to the window. Readable text listens to
 * the window's draws, and the view it finds the window by is detached before the composition is disposed.
 */
@RunWith(AndroidJUnit4::class)
class GlassInARemovedViewTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()

    @Test fun aRemovedScreenIsLetGo() {
        ActivityScenario.launch(XmlInteropActivity::class.java).use { scenario ->
            val screens = List(4) { show(scenario) }
            // The window has to go on drawing: a listener left behind is called then.
            repeat(20) {
                scenario.onActivity { it.window.decorView.invalidate() }
                SystemClock.sleep(50)
            }
            // The last one may still be the window's last focus or touch target.
            val before = screens.dropLast(1)
            for (attempt in 1..20) {
                if (before.all { it.get() == null }) break
                Runtime.getRuntime().gc()
                System.runFinalization()
                SystemClock.sleep(100)
            }
            assertEquals("screens still held after they were removed", 0, before.count { it.get() != null })
        }
    }

    /** Puts a screen with a glass button over the activity for long enough to read the page, and takes it out again. */
    private fun show(scenario: ActivityScenario<XmlInteropActivity>): WeakReference<ComposeView> {
        lateinit var held: WeakReference<ComposeView>
        scenario.onActivity { activity ->
            val screen = ComposeView(activity)
            screen.setContent {
                LiquidGlassTheme {
                    Scaffold { _ ->
                        Box(Modifier.fillMaxSize().background(Color(0xFF6C1D5C))) { Button(onClick = {}) { Text("Glass") } }
                    }
                }
            }
            activity.findViewById<FrameLayout>(android.R.id.content).addView(screen,
                ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
            held = WeakReference(screen)
        }
        instrumentation.waitForIdleSync()
        SystemClock.sleep(700)
        scenario.onActivity { it.findViewById<FrameLayout>(android.R.id.content).removeView(held.get()) }
        instrumentation.waitForIdleSync()
        return held
    }
}
