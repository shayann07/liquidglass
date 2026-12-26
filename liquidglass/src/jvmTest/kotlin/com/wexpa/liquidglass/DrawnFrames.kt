package com.wexpa.liquidglass

import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.invalidateDraw
import java.awt.image.BufferedImage

/**
 * Draws a scene while [on] and only records it while not, as [recordedOnly] does: for a test that looks at a few frames of a
 * movement. [modifier] belongs outside everything under test, outside [LiquidGlassTheme] too, whose overlay draws the glass.
 *
 * Off, not one pixel is drawn: the padding of glass near the scene's corner reaches the pixel [recordedOnly] leaves, and that pixel
 * costs a good part of the whole glass.
 *
 * Switching has the scene drawn again and does nothing else. A state would do it as well, but the test clock then runs one more
 * frame before the picture is taken.
 */
internal class DrawnFrames {
    private var node: Node? = null
    val modifier: Modifier = Element(this)

    var on = false
        set(value) { field = value; node?.invalidateDraw() }

    /** The part of the scene drawn while [on], all of it when null. Its pixels are the whole picture's: in 80 of GlassLabelPullTest's one pixel differed. */
    var part: Rect? = null
        set(value) { field = value; node?.invalidateDraw() }

    private data class Element(val frames: DrawnFrames) : ModifierNodeElement<Node>() {
        override fun create() = Node(frames)
        override fun update(node: Node) = Unit
    }

    private class Node(val frames: DrawnFrames) : Modifier.Node(), DrawModifierNode {
        override fun onAttach() { frames.node = this }
        override fun onDetach() { frames.node = null }
        override fun ContentDrawScope.draw() {
            val part = if (frames.on) frames.part else Rect.Zero
            if (part == null) drawContent() else clipRect(part.left, part.top, part.right, part.bottom) { this@draw.drawContent() }
        }
    }
}

/**
 * This picture of a scene with an opaque page, once it is certain that it was drawn: two frames that were only recorded are empty
 * and would compare as equal.
 */
internal fun BufferedImage.checkedDrawn(): BufferedImage = apply {
    check(getRGB(0, 0, width, height, null, 0, width).all { it ushr 24 == 0xFF }) { "This frame was recorded, not drawn" }
}
