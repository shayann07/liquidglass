package com.wexpa.liquidglass.material3

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventTimeoutCancellationException
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.isPrimaryPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.findRootCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first

/** Authored, by hand on a phone: how long a finger rests on the button before its menu opens. For a menu's button iOS was not measured; .2 s, its wait on a held switch, felt too quick. */
private const val MenuHoldMillis = 300L

/**
 * On the button that opens a [DropdownMenu]: a finger held on it opens the menu, slides on to an item and picks it by lifting, all in
 * one movement, as on iOS. Lifted where it went down, it leaves the menu open.
 *
 * ```kotlin
 * Box {
 *     IconButton(onClick = { open = true }, Modifier.opensMenu { open = true }) { Icon(Icons.Default.MoreVert, "More") }
 *     DropdownMenu(open, { open = false }) { DropdownMenuItem({ Text("Share") }, { share() }) }
 * }
 * ```
 *
 * The button keeps its own `onClick` for a tap, the keyboard and a screen reader; a finger that opened the menu does not click it too.
 * Give the button and the menu the same parent, and keep the button in the composition while the menu is open.
 *
 * @param enabled false leaves the button as it is without this. A disabled button needs false here too.
 * @param onOpen show the menu; called once for each hold.
 */
fun Modifier.opensMenu(enabled: Boolean = true, onOpen: () -> Unit): Modifier = if (!enabled) this else composed {
    val open by rememberUpdatedState(onOpen)
    val button = remember { ButtonPlace() }
    onGloballyPositioned { button.at = it }.pointerInput(button) {
        awaitEachGesture {
            // Before the button takes it. A finger that stops a list on the move is the list's: it comes consumed.
            val down = awaitFirstDown(requireUnconsumed = true, pass = PointerEventPass.Initial)
            if (down.type == PointerType.Mouse && !currentEvent.buttons.isPrimaryPressed) return@awaitEachGesture
            var last = down.position
            try {
                // A tap, a scroll or a pull at the button ends it before the time is up.
                withTimeout(MenuHoldMillis) {
                    while (true) {
                        val change = awaitPointerEvent(PointerEventPass.Final).changes.firstOrNull { it.id == down.id }
                        if (change == null || !change.pressed || (change.position - down.position).getDistance() > viewConfiguration.touchSlop) return@withTimeout
                        last = change.position
                    }
                }
                return@awaitEachGesture
            } catch (_: PointerEventTimeoutCancellationException) {
            }
            val finger = MenuFinger(button)
            MenuFinger.held = finger
            try {
                open()
                var slid = false
                while (true) {
                    // Before the button: this finger is the menu's now, and lifting it does not click.
                    val change = awaitPointerEvent(PointerEventPass.Initial).changes.firstOrNull { it.id == down.id } ?: break
                    // A gesture the system took away ends as a lift that is consumed already: it picks nothing.
                    val cancelled = change.isConsumed
                    change.consume()
                    if ((change.position - last).getDistance() > viewConfiguration.touchSlop) slid = true
                    if (!change.pressed) {
                        if (slid && !cancelled) finger.pick(change.position)
                        break
                    }
                    if (slid) finger.moveTo(change.position)
                }
            } finally {
                finger.leave()
                if (MenuFinger.held === finger) MenuFinger.held = null
            }
        }
    }
}

/** Where a button with [opensMenu] is. */
internal class ButtonPlace {
    var at: LayoutCoordinates? = null
}

/** A finger that opened a menu from its button and is still down. The menu that opens takes it on ([TakesFinger]). */
internal class MenuFinger(private val button: ButtonPlace) {
    var menu: MenuRows? = null

    /** Whether the button is within [anchor], the menu's parent, of the same window as [beside]. */
    fun isOn(anchor: Rect, beside: LayoutCoordinates): Boolean {
        val at = button.at?.takeIf { it.isAttached } ?: return false
        return beside.isAttached && at.findRootCoordinates() === beside.findRootCoordinates() && anchor.inflate(1f).contains(at.boundsInRoot().center)
    }

    private fun rowUnder(position: Offset): MenuRow? {
        val rows = menu ?: return null
        val to = rows.menu?.takeIf { it.isAttached } ?: return null
        val from = button.at?.takeIf { it.isAttached } ?: return null
        return rows.rowAt(to.localPositionOf(from, position))?.takeIf { it.enabled }
    }

    fun moveTo(position: Offset) {
        val rows = menu ?: return
        rows.touching = true
        rows.lit = rowUnder(position)
    }

    fun pick(position: Offset) {
        rowUnder(position)?.onClick?.invoke()
    }

    fun leave() {
        val rows = menu ?: return
        rows.touching = false
        rows.lit = null
        menu = null
    }

    companion object {
        /** There is one at a time: the first finger's. */
        var held by mutableStateOf<MenuFinger?>(null)
    }
}

/** In an open menu: takes on the finger that opened it from a button within [anchor]. */
@Composable
internal fun TakesFinger(rows: MenuRows, anchor: () -> Rect?, beside: () -> LayoutCoordinates?) {
    val finger = remember { MenuFinger.held }
    if (finger == null) return
    LaunchedEffect(finger, rows) {
        // A menu that is composed only while it is open does not know its place yet.
        val at = snapshotFlow { anchor() }.filterNotNull().first()
        val near = beside()
        if (MenuFinger.held === finger && near != null && finger.isOn(at, near)) finger.menu = rows
    }
    DisposableEffect(finger, rows) { onDispose { if (finger.menu === rows) finger.leave() } }
}
