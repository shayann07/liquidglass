package com.wexpa.liquidglass.sample

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.wexpa.liquidglass.*
import kotlin.math.min

/**
 * Geometry of a stock four-tab bar in dark appearance over a bare black page: the Clock app, measured at rest on the
 * recording clock-held-dark of 27 December 2026 (iPhone 13, iOS 27.4, 1170 px wide, 3 px/pt). The bar spans x 63-1106 and
 * the first tab's pill 75-373, tab centres are 224 / 463.5 / 705 / 945 px, the icons 69 px high, the accent 255/153/57.
 */
object ClockGeometry {
    val barLeft = 21.dp
    val barWidth = 348.dp
    val itemInset = 13.8.dp
    val pillWidth = 99.7.dp

    fun style(base: GlassTabBarStyle): GlassTabBarStyle =
        base.copy(height = PhoneGeometry.barHeight, contentPadding = itemInset, pillWidth = pillWidth)
}

private val ClockLabels = listOf("World Clock", "Alarms", "Stopwatch", "Timers")

/**
 * The four tab icons, drawn to the proportions of the recording's: globe, alarm clock, stopwatch, timer. Lengths in dp from the
 * middle. Hands and dial are cut out of the discs, not painted on them, so the glass under them shows.
 */
private fun DrawScope.clockIcon(index: Int, color: Color) = translate(center.x, center.y) {
    val u = 1.dp.toPx()
    fun at(x: Float, y: Float) = Offset(x * u, y * u)
    fun line(x0: Float, y0: Float, x1: Float, y1: Float, width: Float) =
        drawLine(color, at(x0, y0), at(x1, y1), width * u, StrokeCap.Round)
    fun disc(x: Float, y: Float, radius: Float) = Path().apply { addOval(Rect(at(x, y), radius * u)) }
    fun bar(left: Float, top: Float, right: Float, bottom: Float) = Path().apply {
        val radius = min(right - left, bottom - top) / 2f * u
        addRoundRect(RoundRect(Rect(at(left, top), at(right, bottom)), CornerRadius(radius, radius)))
    }
    fun Path.without(other: Path) = Path.combine(PathOperation.Difference, this, other)
    when (index) {
        0 -> {
            val stroke = Stroke(1.75f * u, cap = StrokeCap.Round)
            drawCircle(color, 10.6f * u, Offset.Zero, style = Stroke(1.95f * u))
            drawOval(color, at(-4.75f, -10.6f), Size(9.5f * u, 21.2f * u), style = stroke)
            line(0f, -10.6f, 0f, 10.6f, 1.75f)
            line(-10.6f, 0f, 10.6f, 0f, 1.75f)
            for (side in listOf(-1f, 1f)) drawPath(Path().apply {
                moveTo(-7.9f * u, side * 7.2f * u); quadraticTo(0f, side * 2.4f * u, 7.9f * u, side * 7.2f * u)
            }, color, style = stroke)
        }
        1 -> {
            for (side in listOf(-1f, 1f)) {
                drawPath(disc(side * 7f, -9.7f, 3f).without(disc(0f, 0f, 12.1f)), color)
                line(side * 7.2f, 8.1f, side * 8.9f, 10.1f, 1.7f)
            }
            drawPath(disc(0f, 0f, 10.9f).without(bar(-.8f, -7.2f, .8f, 1.4f)).without(bar(-6f, -.2f, .8f, 1.4f)), color)
        }
        2 -> {
            line(0f, -11f, 0f, -12.8f, 2.3f)
            line(8f, -7.5f, 9.5f, -8.9f, 2.1f)
            drawPath(disc(0f, 0f, 11.6f).without(bar(-.75f, -8f, .75f, .5f)).without(disc(0f, 0f, 1.85f)), color)
        }
        else -> {
            drawArc(color, -90f, 312f, false, at(-10.6f, -10.6f), Size(21.2f * u, 21.2f * u), style = Stroke(2.1f * u, cap = StrokeCap.Round))
            line(0f, -10.6f, 0f, -7.2f, 1.9f)
            drawPath(Path().apply {
                moveTo(-4.7f * u, -5.5f * u); lineTo(1.3f * u, -1.3f * u); lineTo(-1.4f * u, 1.2f * u); lineTo(-5.4f * u, -4.9f * u); close()
            }, color)
            drawCircle(color, .45f * u, at(-5.05f, -5.2f))
            drawCircle(color, 1.85f * u, Offset.Zero)
        }
    }
}

/** A four-tab Calm bar over a black page: no content under the bar, as in the recording. */
@Composable
fun ClockScene(
    selected: Int,
    onSelected: (Int) -> Unit,
    modifier: Modifier = Modifier,
    style: GlassTabBarStyle = ClockGeometry.style(GlassTabBarStyle.Calm()),
    accent: Color = Color(0xFFFF9939),
) {
    LiquidGlassTheme(dark = true, background = Color.Black) {
        Box(modifier.size(PhoneGeometry.width, PhoneGeometry.height).background(Color.Black)) {
            val barTop = PhoneGeometry.barCentreY - PhoneGeometry.barHeight / 2
            GlassTabBar(
                4, selected, onSelected,
                Modifier.offset(ClockGeometry.barLeft, barTop).width(ClockGeometry.barWidth).testTag("clock-bar"),
                style = style,
            ) { index, isSelected ->
                val color = if (isSelected) accent else Color.White
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Canvas(Modifier.size(25.dp).offset(y = 1.dp)) { clockIcon(index, color) }
                    Spacer(Modifier.height(3.dp))
                    BasicText(ClockLabels[index],
                        style = TextStyle(color = color, fontSize = 10.sp, fontWeight = FontWeight.SemiBold))
                }
            }
        }
    }
}
