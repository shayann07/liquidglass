@file:OptIn(ExperimentalMaterial3Api::class, LiquidGlassDiagnosticApi::class)

package com.wexpa.liquidglass.material3

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.material.ripple.RippleAlpha
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LocalRippleConfiguration
import androidx.compose.material3.RippleConfiguration
import androidx.compose.material3.RippleDefaults
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.isPrimaryPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.dp
import com.wexpa.liquidglass.GlassForComponents
import com.wexpa.liquidglass.LiquidGlassDiagnosticApi
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

/**
 * The light row under a finger on a menu, and picking by lifting it, as iOS's pull-down menu does: the finger goes down on an item,
 * slides, the light follows it from row to row, and lifting picks the row it is on. A disabled item gets no light and is not picked;
 * a finger lifted beside the menu picks nothing. An ordinary tap, the keyboard and a screen reader still go to the item itself.
 *
 * The row's look is MEASURED on iOS 27.4's pull-down menu (31 December 2026, one clip in each appearance): a capsule as high as a row
 * and 10 pt in from the menu's sides; in the dark it adds 34 levels of light to what is under it, in the light it takes 32 away.
 */
internal class MenuRows {
    /** Watched: the light looks for its row before the first of them is there. */
    val rows = mutableStateListOf<MenuRow>()
    /** Where the menu's own content is, which the pointer's positions and the light are measured in. */
    var menu: LayoutCoordinates? = null
    /** The row that carries the light now. */
    var lit by mutableStateOf<MenuRow?>(null)
    /** The row the light belongs to: the finger's, or else the one a mouse is over, or the keyboard's focus is on. */
    val shown: MenuRow? get() = lit ?: rows.firstOrNull { it.hovered } ?: rows.firstOrNull { it.focused }
    /**
     * A pointer is down on an item. The press would give that item the focus, whose shade stays when the finger slides on (and lies
     * square under the light until then), so no item takes the focus meanwhile. The keyboard's focus is not touched.
     */
    var touching = false

    /** [clipped] to what of it is in sight. */
    fun boundsOf(row: MenuRow, clipped: Boolean = true): Rect? {
        val menu = menu?.takeIf { it.isAttached } ?: return null
        val at = row.at?.takeIf { it.isAttached } ?: return null
        return menu.localBoundingBoxOf(at, clipped)
    }

    fun rowAt(position: Offset): MenuRow? = rows.firstOrNull { boundsOf(it)?.contains(position) == true }
}

/** One item of the menu, as the finger that slides over them knows it. */
internal class MenuRow {
    var at: LayoutCoordinates? = null
    var enabled = true
    var hovered by mutableStateOf(false)
    var focused by mutableStateOf(false)
    var onClick: () -> Unit = {}
}

internal val LocalMenuRows = staticCompositionLocalOf<MenuRows?> { null }

/** The capsule's distance from the menu's sides, MEASURED: 31 px at 3x. */
internal val MenuRowInset = 10.dp

/** The room above the first row and below the last. A menu that scrolls shows its rows between the two, and its light too. */
internal val MenuEndPadding = 8.dp

/** What the light adds to the dark menu and takes from the light one, MEASURED, in levels of 255. */
private const val DarkRowLevels = 34
private const val LightRowLevels = 32

/** Follows a finger over the menu's items. A menu that [scroll]s keeps its drag for scrolling, and only the row under the finger lights. */
internal fun Modifier.slidesOverItems(menu: MenuRows, scroll: ScrollState): Modifier = pointerInput(menu, scroll) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        if (down.type == PointerType.Mouse && !currentEvent.buttons.isPrimaryPressed) return@awaitEachGesture
        // Only a gesture that began on an item: a slider or a switch of the app's own in the menu is left alone.
        val start = menu.rowAt(down.position) ?: return@awaitEachGesture
        val scrolls = scroll.maxValue > 0
        var slid = false
        menu.lit = start.takeIf { it.enabled }
        menu.touching = true
        try {
            while (true) {
                val first = awaitPointerEvent(PointerEventPass.Initial)
                val lifting = first.changes.firstOrNull { it.id == down.id } ?: break
                if (!lifting.pressed) {
                    // Lifted where it went down, the item's own click takes it. After a slide it is ours, and the item's is called off.
                    if (slid && !lifting.isConsumed) {
                        lifting.consume()
                        menu.rowAt(lifting.position)?.takeIf { it.enabled }?.onClick?.invoke()
                    }
                    break
                }
                val change = awaitPointerEvent(PointerEventPass.Main).changes.firstOrNull { it.id == down.id } ?: break
                // Something inside took the drag (a slider in an item), or the menu is scrolling.
                if (change.isConsumed) break
                val row = menu.rowAt(change.position)
                if (row !== start) {
                    if (scrolls) break
                    slid = true
                }
                menu.lit = row?.takeIf { it.enabled }
            }
        } finally {
            menu.touching = false
            menu.lit = null
        }
    }
}

/**
 * Draws the light under the items. In [MenuRows.menu]'s coordinates, so it goes on the same place in the chain. The light is drawn where
 * its row is now, so it goes along when the menu [scroll]s, as it does when the keyboard's focus moves to a row that was out of sight.
 */
@Composable
internal fun Modifier.rowLight(menu: MenuRows, scroll: ScrollState, dark: Boolean): Modifier {
    val reduced = GlassForComponents.reducesMotion()
    val shown = remember { Animatable(0f) }
    // How far the light still is from its row, on its way from the one before.
    val behind = remember { Animatable(0f) }
    var on by remember { mutableStateOf<MenuRow?>(null) }
    LaunchedEffect(menu, reduced) {
        // collectLatest: the next row takes over from where the light is.
        snapshotFlow { menu.shown }.collectLatest { row ->
            val to = row?.let { menu.boundsOf(it, clipped = false) }
            if (row == null || to == null) shown.animateTo(0f, MenuRowLight.Out)
            else coroutineScope {
                val from = on?.let { menu.boundsOf(it, clipped = false) }
                val start = if (from == null || shown.value == 0f || reduced) 0f else from.top + behind.value - to.top
                behind.snapTo(start)
                on = row
                if (start != 0f) launch { behind.animateTo(0f, MenuRowLight.Move) }
                shown.animateTo(1f, MenuRowLight.In)
            }
        }
    }
    return onGloballyPositioned { menu.menu = it }.drawBehind {
        val alpha = shown.value
        if (alpha <= 0f) return@drawBehind
        // Drawn again whenever the menu scrolls: its rows move without being laid out.
        scroll.value
        val row = on?.let { menu.boundsOf(it, clipped = false) } ?: return@drawBehind
        val inset = MenuRowInset.toPx()
        val levels = if (dark) DarkRowLevels else LightRowLevels
        // Plus adds the grey's levels; Difference with a grey darker than everything under it takes them away, as nothing else here does.
        val ends = MenuEndPadding.toPx()
        clipRect(top = ends, bottom = size.height - ends) {
            drawRoundRect(Color(levels, levels, levels), Offset(inset, row.top + behind.value), Size(size.width - 2 * inset, row.height), CornerRadius(row.height / 2f),
                alpha = alpha, blendMode = if (dark) BlendMode.Plus else BlendMode.Difference)
        }
    }
}

/**
 * The item's own shades for a press, a mouse over it and the keyboard's focus are squares as wide as the menu, which stand past its round corners in the
 * first and the last row. They are left out: the capsule shows all three.
 */
@Composable
internal fun WithoutOwnShade(content: @Composable () -> Unit) {
    val own = LocalRippleConfiguration.current
    if (own == null) return content()
    val usual = own.rippleAlpha ?: RippleDefaults.RippleAlpha
    CompositionLocalProvider(LocalRippleConfiguration provides RippleConfiguration(own.color,
        RippleAlpha(usual.draggedAlpha, 0f, 0f, 0f)), content = content)
}
