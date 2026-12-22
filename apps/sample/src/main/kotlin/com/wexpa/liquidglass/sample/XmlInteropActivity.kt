package com.wexpa.liquidglass.sample

import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import androidx.activity.ComponentActivity
import com.wexpa.liquidglass.Glass
import com.wexpa.liquidglass.glassBackground

/**
 * Liquid Glass on a screen built from Views: `res/layout/activity_xml_interop.xml` wraps a scrolling
 * list in a `LiquidGlassView` and marks a bar and a button as glass in XML; the card is marked here,
 * from code. Open it with `adb shell am start -n com.wexpa.liquidglass.sample/.XmlInteropActivity`.
 */
class XmlInteropActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_xml_interop)

        // Rows with hard edges between strong colours, so the refraction and the blur are plain to see.
        val rows = findViewById<LinearLayout>(R.id.xml_rows)
        val rowHeight = (ROW_HEIGHT_DP * resources.displayMetrics.density).toInt()
        val inset = (20 * resources.displayMetrics.density).toInt()
        repeat(ROW_COUNT) { index ->
            val row = TextView(this).apply {
                text = getString(R.string.xml_interop_row, index + 1)
                textSize = 12f
                setTextColor(0xFFFFFFFF.toInt())
                gravity = android.view.Gravity.CENTER_VERTICAL
                setPadding(inset, 0, inset, 0)
                setBackgroundColor(ROW_COLOURS[index % ROW_COLOURS.size])
            }
            rows.addView(row, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, rowHeight))
        }

        findViewById<View>(R.id.xml_card).glassBackground(Glass.Clear, cornerRadiusDp = 24f)

        var taps = 0
        findViewById<TextView>(R.id.xml_button).setOnClickListener { button ->
            taps++
            (button as TextView).text = taps.toString()
        }
    }

    companion object {
        const val ROW_COUNT = 120
        const val ROW_HEIGHT_DP = 24
        val ROW_COLOURS = intArrayOf(
            0xFFE53935.toInt(), 0xFF1E88E5.toInt(), 0xFFFDD835.toInt(), 0xFF43A047.toInt(),
            0xFF8E24AA.toInt(), 0xFFFB8C00.toInt(), 0xFF00ACC1.toInt(), 0xFFF5F5F5.toInt(),
        )
    }
}
