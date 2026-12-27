package com.wexpa.liquidglass.sample

import android.graphics.Bitmap
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionOnScreen
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.wexpa.liquidglass.GlassForeground
import com.wexpa.liquidglass.glassEffect
import com.wexpa.liquidglass.material3.Scaffold
import java.lang.ref.WeakReference
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * What readable text does with the window it is in: it reads the page on the window's draws, lets go of a window it has left, and leaves the
 * window's own drawing alone. Nothing below Android 13 reads the page.
 */
@RunWith(AndroidJUnit4::class)
class ReadableTextOnDeviceTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private lateinit var scenario: ActivityScenario<XmlInteropActivity>

    private var page by mutableStateOf(Color.Black)
    private var moved by mutableStateOf(false)
    private var shownAlpha by mutableStateOf(1f)
    /** White as [GlassForeground] hands it on. */
    private var ink by mutableStateOf(Color.Unspecified)
    private var boxAt = Offset.Zero
    /** Stays in the window while screens come and go in it, as a Fragment's container does: Compose stops for good with the window's own child. */
    private lateinit var container: FrameLayout

    @Before fun launch() {
        assumeTrue(Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU)
        scenario = ActivityScenario.launch(XmlInteropActivity::class.java)
        scenario.onActivity {
            container = FrameLayout(it)
            it.findViewById<FrameLayout>(android.R.id.content).addView(container, fill())
        }
    }

    @After fun close() { if (::scenario.isInitialized) scenario.close() }

    /** A page of one colour with a red square on it, and glass whose content asks for readable white. */
    private fun screen(activity: XmlInteropActivity) = ComposeView(activity).apply {
        setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnLifecycleDestroyed(activity.lifecycle))
        setContent { PageWithGlass() }
    }

    @androidx.compose.runtime.Composable private fun PageWithGlass() {
        // The Scaffold takes its glass from Material's theme.
        MaterialTheme(darkColorScheme()) {
            Scaffold { _ ->
                Box(Modifier.fillMaxSize().background(page)) {
                    Box(Modifier.align(Alignment.Center).onGloballyPositioned { boxAt = it.positionOnScreen() }
                        .graphicsLayer { translationY = if (moved) 2f * size.height else 0f }.size(48.dp).background(Color.Red))
                    Box(Modifier.size(8.dp).graphicsLayer { alpha = shownAlpha }.background(Color.Blue))
                    Box(Modifier.align(Alignment.BottomCenter).size(200.dp, 64.dp).glassEffect()) {
                        GlassForeground { readable -> Box(Modifier.size(40.dp).background(readable(Color.White).also { ink = it })) }
                    }
                }
            }
        }
    }

    private fun ActivityScenario<XmlInteropActivity>.add(view: (XmlInteropActivity) -> ComposeView) = onActivity {
        container.addView(view(it), fill())
    }

    private fun ActivityScenario<XmlInteropActivity>.remove(view: ComposeView) = onActivity { container.removeView(view) }

    private fun fill() = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)

    private fun inkTurns(dark: Boolean, what: String) {
        val until = SystemClock.uptimeMillis() + 5000
        while (SystemClock.uptimeMillis() < until) {
            if (ink != Color.Unspecified && (ink.luminance() < .2f) == dark) return
            SystemClock.sleep(50)
        }
        assertTrue("$what: the ink is $ink", false)
    }

    @Test fun textFollowsThePageAlsoAfterItsViewCameBack() {
        lateinit var view: ComposeView
        scenario.add { activity -> screen(activity).also { view = it } }
        inkTurns(dark = false, "on a black page")
        scenario.onActivity { page = Color.White }
        inkTurns(dark = true, "on a white page")
        scenario.remove(view)
        SystemClock.sleep(300)
        scenario.add { view }
        scenario.onActivity { page = Color.Black }
        inkTurns(dark = false, "on a black page, after the view came back")
        scenario.onActivity { page = Color.White }
        inkTurns(dark = true, "on a white page, after the view came back")
    }

    /** Of its own, so that no register of a test that is still running keeps what was asked about. */
    private fun isHeld(screen: WeakReference<ComposeView>) = screen.get() != null

    /**
     * As a Fragment's screen goes: the view the window is found by is detached before the composition is disposed, so that a listener asked for
     * then is another window's.
     */
    @Test fun aRemovedScreenIsLetGo() {
        val screens = List(4) {
            lateinit var held: WeakReference<ComposeView>
            // Disposed as it leaves the window, which is what a ComposeView does unless told otherwise.
            scenario.add { activity -> ComposeView(activity).apply { setContent { PageWithGlass() } }.also { held = WeakReference(it) } }
            instrumentation.waitForIdleSync()
            SystemClock.sleep(700)
            scenario.onActivity { container.removeView(held.get()) }
            instrumentation.waitForIdleSync()
            held
        }
        // The window has to go on drawing: a listener left behind is called then.
        repeat(20) {
            scenario.onActivity { it.window.decorView.invalidate() }
            SystemClock.sleep(50)
        }
        // The last one may still be the window's last focus or touch target.
        val before = screens.dropLast(1)
        for (attempt in 1..20) {
            if (before.none(::isHeld)) break
            Runtime.getRuntime().gc()
            System.runFinalization()
            SystemClock.sleep(100)
        }
        assertEquals("screens still held after they were removed", emptyList<Int>(), before.indices.filter { isHeld(before[it]) })
    }

    /**
     * The page is read as a frame is handed over, and again 250 ms later if another was drawn in between. A layer that changes in one step just
     * before that second reading, which no frame of the window goes with, must still be drawn by the window.
     */
    @Test fun aChangeJustBeforeAReadIsDrawn() {
        scenario.add { activity -> screen(activity) }
        inkTurns(dark = false, "on a black page")
        val main = Handler(Looper.getMainLooper())
        val lost = mutableListOf<String>()
        // The second reading comes 250 ms after the first frame was drawn, which takes up to two frames from here.
        for (wait in 240L..300L) {
            val changed = CountDownLatch(1)
            instrumentation.runOnMainSync {
                shownAlpha = if (shownAlpha == 1f) .5f else 1f
                main.postDelayed({ shownAlpha = if (shownAlpha == 1f) .5f else 1f }, 80)
                main.postDelayed({ moved = !moved; Log.d("ReadableText", "changed at ${SystemClock.uptimeMillis()}"); changed.countDown() }, wait)
            }
            // A slow phone may change it later than asked.
            assertTrue(changed.await(5, TimeUnit.SECONDS))
            SystemClock.sleep(350)
            val shot = instrumentation.uiAutomation.takeScreenshot().copy(Bitmap.Config.ARGB_8888, false)
            val x = boxAt.x.toInt() + 20
            val y = boxAt.y.toInt() + 20
            val red = Color(shot.getPixel(x, y)).let { it.red > .8f && it.green < .3f }
            shot.recycle()
            if (red == moved) lost += "$wait ms"
        }
        assertEquals("changes that never reached the screen", emptyList<String>(), lost)
    }
}
