package com.wexpa.liquidglass.sample.desktop

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.PixelMap
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextPainter
import kotlin.math.abs
import kotlin.math.roundToInt

/** One text of a render: its contrast against the page or glass round its letters, and whether any of it is cut off. */
internal class TextOnRender(val text: String, val contrast: Float, val cut: Boolean, val bounds: Rect)

/**
 * Every text in [nodes] measured on [pixels], a render of them. The ink is the text's own colour, because a letter's
 * pixels are antialiased; the ground is the pixels one to four from a letter, and the contrast is that of the 2 %
 * least readable of them, so that one bright star beside a word is no loss.
 *
 * A tab bar composes each label twice, plain and in the selected colour, and shows one of the two. Of texts that are
 * the same and in the same place, the one whose colour the letters in the render have is measured.
 */
internal fun measureTexts(nodes: List<SemanticsNode>, pixels: PixelMap): List<TextOnRender> =
    nodes.mapNotNull { measureText(it, pixels) }.groupBy { Triple(it.first.text, it.first.bounds.left.roundToInt(), it.first.bounds.top.roundToInt()) }
        .values.map { copies -> copies.minBy { it.second }.first }

/** The text of [node], and how far the pixels inside its letters are from its colour. */
private fun measureText(node: SemanticsNode, pixels: PixelMap): Pair<TextOnRender, Float>? {
    val layouts = ArrayList<TextLayoutResult>()
    node.config.getOrNull(SemanticsActions.GetTextLayoutResult)?.action?.invoke(layouts)
    val layout = layouts.firstOrNull() ?: return null
    val text = layout.layoutInput.text.text
    val (w, h) = layout.size.width to layout.size.height
    if (w < 1 || h < 1) return null
    // The letters are looked for from the node's corner: padding inside the node would shift them onto their own ink.
    check(abs(node.size.width - w) <= 1 && abs(node.size.height - h) <= 1) { "'$text' does not fill its node: ${node.size} for ${layout.size}" }
    val mask = ImageBitmap(w, h).also { TextPainter.paint(Canvas(it), layout) }.toPixelMap()
    fun covered(x: Int, y: Int, reach: Int): Boolean {
        for (j in maxOf(0, y - reach)..minOf(h - 1, y + reach)) for (i in maxOf(0, x - reach)..minOf(w - 1, x + reach))
            if (mask[i, j].alpha > .02f) return true
        return false
    }
    val at = node.positionInRoot
    val ink: Color = layout.layoutInput.style.color
    val ratios = ArrayList<Float>()
    var off = 0f
    var inside = 0
    for (y in 0 until h) for (x in 0 until w) {
        val px = (at.x + x).roundToInt()
        val py = (at.y + y).roundToInt()
        if (px !in 0 until pixels.width || py !in 0 until pixels.height) continue
        if (mask[x, y].alpha > .9f * ink.alpha) {
            val seen = pixels[px, py]
            off += abs(seen.red - ink.red) + abs(seen.green - ink.green) + abs(seen.blue - ink.blue)
            inside++
        }
        if (covered(x, y, 1) || !covered(x, y, 4)) continue
        val ground = pixels[px, py]
        val a = ink.compositeOver(ground).luminance() + .05f
        val b = ground.luminance() + .05f
        ratios += maxOf(a, b) / minOf(a, b)
    }
    if (ratios.isEmpty()) return null
    val whole = Rect(at.x, at.y, at.x + w, at.y + h)
    // Not hasVisualOverflow, which a line's rounding to whole pixels sets.
    val lines = 0 until layout.lineCount
    val cut = lines.any { layout.isLineEllipsized(it) || layout.getLineRight(it) > w + 1 } || layout.getLineBottom(lines.last) > h + 1 ||
        whole.left < 0 || whole.top < 0 || whole.right > pixels.width || whole.bottom > pixels.height
    return TextOnRender(text, ratios.sorted()[ratios.size / 50], cut, whole) to off / maxOf(inside, 1)
}
