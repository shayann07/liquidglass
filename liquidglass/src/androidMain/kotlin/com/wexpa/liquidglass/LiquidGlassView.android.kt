@file:JvmName("LiquidGlassViews")

package com.wexpa.liquidglass

import android.content.Context
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.Drawable
import android.util.AttributeSet
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.ViewTreeObserver
import android.widget.FrameLayout
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.absolutePadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.BiasAbsoluteAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import java.util.WeakHashMap

/**
 * Liquid Glass for a screen built from Views: a [FrameLayout] whose children can be glass.
 *
 * Wrap the part of the screen the glass should refract in a `LiquidGlassView`, then mark the children
 * that are glass, in XML or with [glassBackground]:
 *
 * ```xml
 * <com.wexpa.liquidglass.LiquidGlassView
 *     android:layout_width="match_parent" android:layout_height="match_parent">
 *     <androidx.recyclerview.widget.RecyclerView
 *         android:layout_width="match_parent" android:layout_height="match_parent" />
 *     <LinearLayout
 *         android:layout_width="wrap_content" android:layout_height="56dp"
 *         android:layout_gravity="bottom|center_horizontal" android:layout_margin="16dp"
 *         app:layout_liquidGlass="regular" />
 * </com.wexpa.liquidglass.LiquidGlassView>
 * ```
 *
 * A glass child refracts everything this view draws below it: its other children and its background.
 * Nothing outside this view is seen by the glass, so put the content it should refract inside.
 *
 * Children are laid out as a [FrameLayout] lays them out (`layout_gravity`, margins, `match_parent`,
 * `wrap_content`, fixed sizes) and keep their ids, clicks, focus and accessibility. Once the view is
 * attached they are hosted inside its own Compose content, so [getChildAt] and [getChildCount] do not
 * report them: reach a child with `findViewById` or keep the reference. A glass child should have no
 * opaque background of its own, since its own drawing goes on top of the glass. The host must be a
 * `ComponentActivity` (`AppCompatActivity` is one) or a Fragment, as for any `ComposeView`.
 *
 * On Android 13 and newer the glass is the library's full shader; below it, the tinted stand-in
 * [LiquidGlassTheme] draws everywhere. Glass is drawn above the children that are not glass.
 */
class LiquidGlassView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0,
) : FrameLayout(context, attrs, defStyleAttr) {
    private val hosted = mutableStateListOf<View>()
    private val backdrop = mutableStateOf<Drawable?>(null)
    private val backdropTick = mutableIntStateOf(0)
    private val layoutTick = mutableIntStateOf(0)
    private val darkState = mutableStateOf<Boolean?>(null)
    private val clarityState = mutableFloatStateOf(0f)
    private val xmlSpecs = WeakHashMap<ViewGroup.LayoutParams, GlassViewSpec>()
    private var layoutSignature = 0

    // A view that is not visible draws nothing, and neither does its glass. No callback says that one was hidden, so it
    // is read before each frame of the window; [GlassViewSlot] makes sure that hiding one brings a frame.
    private val hidden = mutableStateOf(emptySet<View>())
    private var observed: ViewTreeObserver? = null
    private val readHidden = ViewTreeObserver.OnPreDrawListener {
        val now = hosted.filterTo(HashSet()) { it.visibility != View.VISIBLE }
        if (now != hidden.value) hidden.value = now
        true
    }
    private val host = ComposeView(context)

    // False while the superclass constructor runs (it applies android:background before this class's
    // fields exist), true from the end of init.
    private var ready = false

    /** The appearance the glass draws in: true dark, false light, null to follow the system. */
    var dark: Boolean?
        get() = darkState.value
        set(value) { darkState.value = value }

    /**
     * How clear the glass in this view is, as [LiquidGlassTheme]'s `clarity`: 0 regular, 1 clear, down to -1 more solid than regular. A child with a
     * clarity of its own (`app:layout_liquidGlassClarity`, or [Glass.clarity] in [glassBackground]) keeps it. In XML: `app:liquidGlassClarity`.
     */
    var clarity: Float
        get() = clarityState.floatValue
        set(value) { clarityState.floatValue = value }

    init {
        if (attrs != null) {
            val a = context.obtainStyledAttributes(attrs, R.styleable.LiquidGlassView, defStyleAttr, 0)
            darkState.value = when (a.getInt(R.styleable.LiquidGlassView_liquidGlassAppearance, 0)) {
                1 -> false
                2 -> true
                else -> null
            }
            clarityState.floatValue = a.getFloat(R.styleable.LiquidGlassView_liquidGlassClarity, 0f)
            a.recycle()
        }
        // A background set by the superclass constructor moves into the recording, where the glass sees it.
        super.getBackground()?.let { initial ->
            super.setBackgroundDrawable(null)
            adoptBackdrop(initial)
        }
        super.addView(host, -1, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
        // The composition outlives a detach, so the children stay hosted, and found by id, until the
        // screen itself goes away.
        host.setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
        host.setContent { Content() }
        ready = true
    }

    @Composable
    private fun Content() {
        val isDark = darkState.value ?: isSystemInDarkTheme()
        val page = backdrop.value
        LiquidGlassTheme(dark = isDark, background = pageColor(page, isDark), clarity = clarityState.floatValue) {
            Box(
                Modifier.drawBehind {
                    backdropTick.intValue
                    val drawable = page ?: return@drawBehind
                    drawable.setBounds(0, 0, size.width.toInt(), size.height.toInt())
                    drawIntoCanvas { drawable.draw(it.nativeCanvas) }
                },
            ) {
                val tick = layoutTick.intValue
                for (child in hosted) key(child) { Hosted(child, tick) }
            }
        }
    }

    @Composable
    @Suppress("UNUSED_PARAMETER")
    private fun BoxScope.Hosted(child: View, layoutTick: Int) {
        val spec = glassSpecState(child).value.takeIf { child !in hidden.value }
        val params = child.layoutParams as? LayoutParams
        val density = LocalDensity.current.density
        params?.resolveLayoutDirection(layoutDirection)
        val gravity = params?.gravity?.takeIf { it != LayoutParams.UNSPECIFIED_GRAVITY } ?: (Gravity.TOP or Gravity.START)
        val absolute = Gravity.getAbsoluteGravity(gravity, layoutDirection)
        val horizontal = absolute and Gravity.HORIZONTAL_GRAVITY_MASK
        val vertical = gravity and Gravity.VERTICAL_GRAVITY_MASK
        var modifier = Modifier.align(
            BiasAbsoluteAlignment(
                when (horizontal) { Gravity.RIGHT -> 1f; Gravity.CENTER_HORIZONTAL, Gravity.FILL_HORIZONTAL -> 0f; else -> -1f },
                when (vertical) { Gravity.BOTTOM -> 1f; Gravity.CENTER_VERTICAL, Gravity.FILL_VERTICAL -> 0f; else -> -1f },
            ),
        )
        if (horizontal == Gravity.FILL_HORIZONTAL) modifier = modifier.fillMaxWidth()
        if (vertical == Gravity.FILL_VERTICAL) modifier = modifier.fillMaxHeight()
        if (params != null) {
            modifier = modifier.absolutePadding(
                (params.leftMargin / density).dp, (params.topMargin / density).dp,
                (params.rightMargin / density).dp, (params.bottomMargin / density).dp,
            )
        }
        if (spec != null) {
            modifier = modifier.glassEffect(
                spec.glass,
                if (spec.cornerRadiusDp < 0f) CapsuleShape else RoundedCornerShape(spec.cornerRadiusDp.dp),
            )
        }
        AndroidView(
            factory = {
                detach(child)
                GlassViewSlot(child)
            },
            modifier = modifier,
        )
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        observed = viewTreeObserver.also { it.addOnPreDrawListener(readHidden) }
    }

    override fun onDetachedFromWindow() {
        // The observer of an attached view belongs to its window; the one it was added to may be merged away by now.
        observed?.takeIf { it.isAlive }?.removeOnPreDrawListener(readHidden)
        viewTreeObserver.removeOnPreDrawListener(readHidden)
        observed = null
        super.onDetachedFromWindow()
    }

    private fun pageColor(page: Drawable?, dark: Boolean): Color {
        if (page is ColorDrawable) return Color(page.color)
        val value = TypedValue()
        if (context.theme.resolveAttribute(android.R.attr.colorBackground, value, true) &&
            value.type >= TypedValue.TYPE_FIRST_COLOR_INT && value.type <= TypedValue.TYPE_LAST_COLOR_INT
        ) return Color(value.data)
        return if (dark) Color.Black else Color.White
    }

    private fun adoptBackdrop(drawable: Drawable?) {
        backdrop.value?.callback = null
        drawable?.callback = this
        backdrop.value = drawable
        backdropTick.intValue++
    }

    // The background is drawn inside the recording, below the children, so the glass refracts it.
    @Deprecated("Deprecated in Java")
    override fun setBackgroundDrawable(background: Drawable?) {
        if (!ready) {
            @Suppress("DEPRECATION")
            super.setBackgroundDrawable(background)
            return
        }
        adoptBackdrop(background)
    }

    override fun setBackgroundColor(color: Int) {
        if (!ready) super.setBackgroundColor(color) else adoptBackdrop(ColorDrawable(color))
    }

    override fun getBackground(): Drawable? = if (ready) backdrop.value else super.getBackground()

    override fun verifyDrawable(who: Drawable): Boolean = (ready && who === backdrop.value) || super.verifyDrawable(who)

    override fun invalidateDrawable(drawable: Drawable) {
        if (ready && drawable === backdrop.value) backdropTick.intValue++ else super.invalidateDrawable(drawable)
    }

    override fun generateLayoutParams(attrs: AttributeSet): LayoutParams {
        val params = super.generateLayoutParams(attrs)
        val a = context.obtainStyledAttributes(attrs, R.styleable.LiquidGlassView_Layout)
        val glass = when (a.getInt(R.styleable.LiquidGlassView_Layout_layout_liquidGlass, 0)) {
            1 -> Glass.Regular
            2 -> Glass.Clear
            3 -> Glass.Toolbar
            4 -> Glass.TabBar
            else -> null
        }?.let {
            val own = R.styleable.LiquidGlassView_Layout_layout_liquidGlassClarity
            if (a.hasValue(own)) it.clarity(a.getFloat(own, 0f)) else it
        }
        if (glass != null) {
            val radiusPx = a.getDimension(R.styleable.LiquidGlassView_Layout_layout_liquidGlassCornerRadius, -1f)
            val interactive = a.getBoolean(R.styleable.LiquidGlassView_Layout_layout_liquidGlassInteractive, false)
            xmlSpecs[params] = GlassViewSpec(
                if (interactive) glass.interactive() else glass,
                if (radiusPx < 0f) -1f else radiusPx / resources.displayMetrics.density,
            )
        }
        a.recycle()
        return params
    }

    override fun addView(child: View, index: Int, params: ViewGroup.LayoutParams?) {
        val own = when {
            params == null -> generateDefaultLayoutParams()
            checkLayoutParams(params) -> params
            else -> generateLayoutParams(params)
        }
        detach(child)
        xmlSpecs.remove(own)?.let { glassSpecState(child).value = it }
        hosted.remove(child)
        hosted.add(if (index < 0 || index > hosted.size) hosted.size else index, child)
        // Until the composition takes it (at the first frame, or the next one), the child is an ordinary
        // child of this view, so `findViewById` reaches it straight after inflation. It sits below the
        // host and is not drawn there ([drawChild]). The host stays the last child: the composition
        // takes the others away while the host is being attached, which is only safe behind them.
        super.addView(child, indexOfChild(host).coerceAtLeast(0), own)
    }

    /** Takes [child] out of whatever holds it: this view (before the composition has it) or its Compose holder. */
    private fun detach(child: View) {
        val parent = child.parent as? ViewGroup ?: return
        if (parent === this) super.removeView(child) else parent.removeView(child)
    }

    private fun release(child: View) {
        // The composition lets go of the view a frame later; detach it now so it can be added elsewhere at once.
        detach(child)
    }

    // Only the host draws: a child waiting for the composition is drawn there, not here.
    override fun drawChild(canvas: android.graphics.Canvas, child: View, drawingTime: Long): Boolean =
        if (child === host) super.drawChild(canvas, child, drawingTime) else false

    override fun removeView(view: View) {
        if (hosted.remove(view)) release(view) else if (view !== host) super.removeView(view)
    }

    override fun removeViewInLayout(view: View) = removeView(view)

    override fun removeViewAt(index: Int) {
        if (index in hosted.indices) release(hosted.removeAt(index))
    }

    override fun removeViews(start: Int, count: Int) {
        repeat(count) { if (start in hosted.indices) release(hosted.removeAt(start)) }
    }

    override fun removeViewsInLayout(start: Int, count: Int) = removeViews(start, count)

    override fun removeAllViews() {
        val all = hosted.toList()
        hosted.clear()
        all.forEach(::release)
    }

    override fun removeAllViewsInLayout() = removeAllViews()

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        // A child's gravity or margins changed since the last pass: place it again.
        var signature = 17
        for (child in hosted) {
            val p = child.layoutParams as? LayoutParams ?: continue
            signature = signature * 31 + p.gravity
            signature = signature * 31 + p.leftMargin
            signature = signature * 31 + p.topMargin
            signature = signature * 31 + p.rightMargin
            signature = signature * 31 + p.bottomMargin
            signature = signature * 31 + p.marginStart
            signature = signature * 31 + p.marginEnd
        }
        if (signature != layoutSignature) {
            layoutSignature = signature
            layoutTick.intValue++
        }
        super.onMeasure(widthMeasureSpec, heightMeasureSpec)
    }

    override fun getAccessibilityClassName(): CharSequence = FrameLayout::class.java.name
}

/**
 * Holds one child between its Compose holder and the child itself, at the child's size. When a child becomes
 * `INVISIBLE`, Android asks its parent to draw again; Compose drops that request when the parent is its own holder, so
 * the hidden child, and its glass, would stay on the screen. From here the request reaches the holder as any other.
 */
private class GlassViewSlot(private val child: View) : ViewGroup(child.context) {
    init {
        clipChildren = false
        clipToPadding = false
        val params = child.layoutParams
        addView(child, params ?: LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT))
    }

    // The holder sizes its view by these: they stay the child's own, with whatever is changed on them later.
    override fun getLayoutParams(): LayoutParams? = if (child.parent === this) child.layoutParams else super.getLayoutParams()

    override fun checkLayoutParams(p: LayoutParams?): Boolean = p != null

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        if (child.parent !== this || child.visibility == GONE) {
            setMeasuredDimension(0, 0)
            return
        }
        child.measure(widthMeasureSpec, heightMeasureSpec)
        setMeasuredDimension(child.measuredWidth, child.measuredHeight)
    }

    override fun onLayout(changed: Boolean, l: Int, t: Int, r: Int, b: Int) {
        if (child.parent === this && child.visibility != GONE) child.layout(0, 0, r - l, b - t)
    }

    override fun shouldDelayChildPressedState(): Boolean = false
}

private class GlassViewSpec(val glass: Glass, val cornerRadiusDp: Float)

// Main thread only, as every View call is.
private val glassSpecs = WeakHashMap<View, MutableState<GlassViewSpec?>>()

private fun glassSpecState(view: View): MutableState<GlassViewSpec?> = glassSpecs.getOrPut(view) { mutableStateOf(null) }

/**
 * Draws this view as Liquid Glass while it is a direct child of a [LiquidGlassView]: what that view
 * draws below this one is refracted through the view's bounds, with the view's own drawing on top.
 *
 * ```kotlin
 * findViewById<View>(R.id.bar).glassBackground()                       // regular glass, a capsule
 * findViewById<View>(R.id.card).glassBackground(Glass.Clear, 24f)      // clear glass, 24 dp corners
 * findViewById<View>(R.id.chip).glassBackground(Glass.Regular.clarity(0.5f))      // halfway between the two
 * ```
 *
 * It can be called before or after the view is added, and again to change the glass. The same is
 * available in XML as `app:layout_liquidGlass` on the child.
 *
 * @param glass what to draw; null or [Glass.Identity] takes the glass away.
 * @param cornerRadiusDp the corner radius in dp; a capsule when negative.
 */
@JvmOverloads
fun View.glassBackground(glass: Glass? = Glass.Regular, cornerRadiusDp: Float = -1f) {
    glassSpecState(this).value = if (glass == null || glass.isIdentity) null else GlassViewSpec(glass, cornerRadiusDp)
}
