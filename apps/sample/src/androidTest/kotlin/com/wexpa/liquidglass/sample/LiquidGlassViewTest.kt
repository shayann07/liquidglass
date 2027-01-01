package com.wexpa.liquidglass.sample

import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Rect
import android.graphics.drawable.ColorDrawable
import android.os.Build
import android.os.SystemClock
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.wexpa.liquidglass.LiquidGlassView
import com.wexpa.liquidglass.glassBackground
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlin.math.abs
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * `LiquidGlassView` on a device (#140): the sample's XML screen (`XmlInteropActivity`) laid out, clicked,
 * scrolled, detached and faded. The pixel checks read a screenshot of the composited screen; the ones that
 * need the shader are skipped below Android 13, where the library draws its tinted stand-in.
 */
@RunWith(AndroidJUnit4::class)
class LiquidGlassViewTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private lateinit var scenario: ActivityScenario<XmlInteropActivity>
    private lateinit var activity: XmlInteropActivity

    private val animationScales = listOf("window_animation_scale", "transition_animation_scale")
    private val savedScales = HashMap<String, String>()

    private fun shell(command: String): String =
        android.os.ParcelFileDescriptor.AutoCloseInputStream(instrumentation.uiAutomation.executeShellCommand(command))
            .bufferedReader().use { it.readText().trim() }

    @Before fun launch() {
        // A screen still sliding in or out would be what the screenshots catch: no window animations while
        // the tests run. The device's own values are put back in [close].
        for (scale in animationScales) {
            savedScales[scale] = shell("settings get global $scale")
            shell("settings put global $scale 0")
        }
        scenario = ActivityScenario.launch(XmlInteropActivity::class.java)
        scenario.onActivity { activity = it }
        settle()
        SystemClock.sleep(700)
        settle()
    }

    @After fun close() {
        scenario.close()
        for ((scale, value) in savedScales) {
            if (value.isEmpty() || value == "null") shell("settings delete global $scale") else shell("settings put global $scale $value")
        }
    }

    /** Lets the main thread go idle, then waits for the frames that follow to be drawn. */
    private fun settle() {
        instrumentation.waitForIdleSync()
        repeat(2) {
            val drawn = CountDownLatch(1)
            onUi {
                var left = 4
                val callback = object : android.view.Choreographer.FrameCallback {
                    override fun doFrame(frameTimeNanos: Long) {
                        if (--left <= 0) drawn.countDown() else android.view.Choreographer.getInstance().postFrameCallback(this)
                    }
                }
                android.view.Choreographer.getInstance().postFrameCallback(callback)
            }
            drawn.await(3, TimeUnit.SECONDS)
            instrumentation.waitForIdleSync()
        }
        SystemClock.sleep(300)
    }

    private fun onUi(block: () -> Unit) = instrumentation.runOnMainSync(block)

    private fun <T : View> view(id: Int): T = activity.findViewById(id)

    private fun onScreen(view: View): Rect {
        val at = IntArray(2)
        view.getLocationOnScreen(at)
        return Rect(at[0], at[1], at[0] + view.width, at[1] + view.height)
    }

    /** The screen as it is composited, in screen coordinates. */
    private fun capture(): Bitmap {
        val shot = instrumentation.uiAutomation.takeScreenshot()
        assertNotNull("no screenshot", shot)
        return shot.copy(Bitmap.Config.ARGB_8888, false)
    }

    private fun luma(pixel: Int): Float = 0.2126f * Color.red(pixel) + 0.7152f * Color.green(pixel) + 0.0722f * Color.blue(pixel)

    /** The largest step in luma between vertically adjacent pixels down one column. */
    private fun sharpestStep(bitmap: Bitmap, x: Int, top: Int, bottom: Int): Float {
        var best = 0f
        for (y in top until bottom - 1) best = maxOf(best, abs(luma(bitmap.getPixel(x, y + 1)) - luma(bitmap.getPixel(x, y))))
        return best
    }

    private fun meanLuma(bitmap: Bitmap, area: Rect): Float {
        var sum = 0f
        var count = 0
        for (y in area.top until area.bottom step 2) for (x in area.left until area.right step 2) {
            sum += luma(bitmap.getPixel(x, y)); count++
        }
        return sum / count
    }

    private fun meanDifference(a: Bitmap, b: Bitmap, area: Rect): Float {
        var sum = 0f
        var count = 0
        for (y in area.top until area.bottom step 2) for (x in area.left until area.right step 2) {
            sum += abs(luma(a.getPixel(x, y)) - luma(b.getPixel(x, y))); count++
        }
        return sum / count
    }

    private fun tap(view: View) {
        val area = onScreen(view)
        val x = area.exactCenterX()
        val y = area.exactCenterY()
        val down = SystemClock.uptimeMillis()
        instrumentation.sendPointerSync(MotionEvent.obtain(down, down, MotionEvent.ACTION_DOWN, x, y, 0))
        instrumentation.sendPointerSync(MotionEvent.obtain(down, down + 60, MotionEvent.ACTION_UP, x, y, 0))
        settle()
    }

    /** The part of a glass child well inside its rim. */
    private fun inside(view: View): Rect = onScreen(view).apply { inset(width() / 5, height() / 4) }

    @Test fun xmlChildrenAreFoundByIdAndLaidOutAsAFrameLayoutWould() {
        val root = view<LiquidGlassView>(R.id.xml_glass_root)
        val bar = view<View>(R.id.xml_bar)
        val button = view<View>(R.id.xml_button)
        val card = view<View>(R.id.xml_card)
        val density = activity.resources.displayMetrics.density
        val rootArea = onScreen(root)
        for (child in listOf(bar, button, card)) assertTrue("a hosted child is not shown", child.isShown && child.width > 0)

        val barArea = onScreen(bar)
        assertEquals("bar: centred horizontally", rootArea.exactCenterX(), barArea.exactCenterX(), 1.5f)
        assertEquals("bar: 32 dp above the bottom", rootArea.bottom - 32 * density, barArea.bottom.toFloat(), 1.5f)
        assertEquals("bar: 64 dp tall", 64 * density, barArea.height().toFloat(), 1.5f)

        val buttonArea = onScreen(button)
        assertEquals("button: 16 dp from the end", rootArea.right - 16 * density, buttonArea.right.toFloat(), 1.5f)
        assertEquals("button: 56 dp below the top", rootArea.top + 56 * density, buttonArea.top.toFloat(), 1.5f)

        val cardArea = onScreen(card)
        assertEquals("card: centred", rootArea.exactCenterX(), cardArea.exactCenterX(), 1.5f)
        assertEquals("card: centred", rootArea.exactCenterY(), cardArea.exactCenterY(), 1.5f)
        assertEquals("card: 220 dp wide", 220 * density, cardArea.width().toFloat(), 1.5f)
    }

    @Test fun aRightToLeftLayoutPutsTheChildrenOnTheOtherSide() {
        val root = view<LiquidGlassView>(R.id.xml_glass_root)
        val button = view<TextView>(R.id.xml_button)
        val density = activity.resources.displayMetrics.density
        val was = onScreen(button)
        onUi { activity.window.decorView.layoutDirection = View.LAYOUT_DIRECTION_RTL }
        settle()
        val rootArea = onScreen(root)
        val area = onScreen(button)
        assertEquals("button: 16 dp from the end, which is on the left", rootArea.left + 16 * density, area.left.toFloat(), 1.5f)
        assertEquals("button: as wide as before", was.width().toFloat(), area.width().toFloat(), 1.5f)
        assertEquals("bar: still centred", rootArea.exactCenterX(), onScreen(view(R.id.xml_bar)).exactCenterX(), 1.5f)
        tap(button)
        assertEquals("the click did not move with the button", "1", button.text.toString())

        val added = TextView(activity).apply { text = "added"; setTextColor(Color.WHITE) }
        onUi {
            root.addView(added, FrameLayout.LayoutParams((120 * density).toInt(), (48 * density).toInt(),
                Gravity.START or Gravity.CENTER_VERTICAL).apply { marginStart = (12 * density).toInt() })
            added.glassBackground()
        }
        settle()
        assertEquals("12 dp from the start, which is on the right", rootArea.right - 12 * density, onScreen(added).right.toFloat(), 1.5f)
    }

    @Test fun aGlassChildKeepsItsOwnClick() {
        val button = view<TextView>(R.id.xml_button)
        tap(button)
        assertEquals("the glass button's own click listener did not run", "1", button.text.toString())
        tap(button)
        assertEquals("2", button.text.toString())
    }

    @Test fun aChildAddedInCodeIsPlacedAndARemovedOneIsFreeAtOnce() {
        val root = view<LiquidGlassView>(R.id.xml_glass_root)
        val density = activity.resources.displayMetrics.density
        val added = TextView(activity).apply { text = "added"; setTextColor(Color.WHITE) }
        onUi {
            root.addView(added, FrameLayout.LayoutParams((120 * density).toInt(), (48 * density).toInt(),
                Gravity.START or Gravity.CENTER_VERTICAL).apply { marginStart = (12 * density).toInt() })
            added.glassBackground()
        }
        settle()
        val rootArea = onScreen(root)
        val area = onScreen(added)
        assertTrue("the added child is not shown", added.isShown)
        assertEquals("12 dp from the start", rootArea.left + 12 * density, area.left.toFloat(), 1.5f)
        assertEquals("centred vertically", rootArea.exactCenterY(), area.exactCenterY(), 1.5f)

        val elsewhere = FrameLayout(activity)
        onUi {
            root.removeView(added)
            assertNull("a removed child still has a parent", added.parent)
            elsewhere.addView(added)
        }
        assertNotNull(added.parent)
    }

    @Test fun takingTheGlassAwayChangesWhatTheChildShows() {
        val bar = view<View>(R.id.xml_bar)
        val with = capture()
        onUi { bar.glassBackground(null) }
        settle()
        val without = capture()
        val area = inside(bar)
        assertTrue("the bar looks the same with and without its glass: ${meanDifference(with, without, area)}",
            meanDifference(with, without, area) > 4f)
        onUi { bar.glassBackground() }
        settle()
        assertTrue("the glass did not come back", meanDifference(with, capture(), area) < 3f)
    }

    @Test fun aHiddenChildTakesItsGlassWithIt() {
        val bar = view<View>(R.id.xml_bar)
        val shown = capture()
        onUi { bar.visibility = View.INVISIBLE }
        settle()
        val hidden = capture()
        onUi { bar.glassBackground(null) }
        settle()
        val bare = capture()
        val area = inside(bar)
        assertTrue("the bar and the bare page look the same: ${meanDifference(shown, bare, area)}", meanDifference(shown, bare, area) > 4f)
        assertTrue("a hidden child still shows its glass: ${meanDifference(hidden, bare, area)}", meanDifference(hidden, bare, area) < 1f)
        onUi { bar.glassBackground(); bar.visibility = View.VISIBLE }
        settle()
        assertTrue("the glass did not come back", meanDifference(shown, capture(), area) < 3f)
    }

    @Test fun glassBlursTheRowsBelowIt() {
        assumeTrue("needs the shader (Android 13)", Build.VERSION.SDK_INT >= 33)
        val bar = view<View>(R.id.xml_bar)
        val frame = capture()
        val area = onScreen(bar)
        // A column through the bar ahead of its first label, against the same rows beside the bar. The rows
        // are 24 dp tall, so the middle half of a 64 dp bar always crosses an edge between two of them.
        val through = sharpestStep(frame, area.left + area.width() / 12, area.top + area.height() / 4, area.bottom - area.height() / 4)
        val beside = sharpestStep(frame, maxOf(2, area.left - area.width() / 6), area.top + area.height() / 4, area.bottom - area.height() / 4)
        assertTrue("no hard row edge beside the bar to compare with: $beside", beside > 40f)
        assertTrue("the rows are as sharp through the glass ($through) as beside it ($beside)", through < beside * 0.5f)
    }

    @Test fun scrollingTheListRedrawsTheGlass() {
        assumeTrue("needs the shader (Android 13)", Build.VERSION.SDK_INT >= 33)
        val bar = view<View>(R.id.xml_bar)
        val scroll = view<ScrollView>(R.id.xml_scroll)
        val before = capture()
        // Half the eight-colour cycle (96 of 192 dp): every band under the bar changes colour.
        onUi { scroll.scrollBy(0, (96 * activity.resources.displayMetrics.density).toInt()) }
        settle()
        val after = capture()
        val area = inside(bar)
        assertTrue("the glass did not follow the list: ${meanDifference(before, after, area)}", meanDifference(before, after, area) > 3f)
    }

    @Test fun detachingAndReattachingKeepsTheChildrenAndTheirClicks() {
        val root = view<LiquidGlassView>(R.id.xml_glass_root)
        val parent = root.parent as ViewGroup
        val before = capture()
        onUi { parent.removeView(root) }
        settle()
        onUi { parent.addView(root) }
        settle()
        val bar = view<View>(R.id.xml_bar)
        val button = view<TextView>(R.id.xml_button)
        assertTrue("children are not shown after a reattach", bar.isShown && button.isShown)
        assertTrue("the screen changed across a detach and reattach: ${meanDifference(before, capture(), inside(bar))}",
            meanDifference(before, capture(), inside(bar)) < 3f)
        tap(button)
        assertEquals("the click was lost across a reattach", "1", button.text.toString())
    }

    @Test fun theViewsAlphaFadesGlassAndContentTogether() {
        val root = view<LiquidGlassView>(R.id.xml_glass_root)
        val card = view<View>(R.id.xml_card)
        onUi { activity.window.setBackgroundDrawable(ColorDrawable(Color.BLACK)) }
        settle()
        val full = meanLuma(capture(), inside(card))
        onUi { root.alpha = 0.5f }
        settle()
        val half = meanLuma(capture(), inside(card))
        assertTrue("the card is too dark to judge: $full", full > 30f)
        assertEquals("half alpha over black should halve the card: $full -> $half", 0.5f, half / full, 0.12f)
    }
}
