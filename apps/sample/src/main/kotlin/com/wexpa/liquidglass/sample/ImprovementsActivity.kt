package com.wexpa.liquidglass.sample

import com.wexpa.liquidglass.GlassProfile
import com.wexpa.liquidglass.LiquidGlassTheme
import com.wexpa.liquidglass.Glass
import com.wexpa.liquidglass.glassEffect
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.wexpa.liquidglass.GlassStyle

/**
 * The three improvements, each shown off and on against the same backdrop.
 *
 *     adb shell am start -n com.wexpa.liquidglass.sample/.ImprovementsActivity
 */
class ImprovementsActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { Improvements() }
    }
}

/** The clear glass of 0.1 to 1.0, a style of one's own: a wide bend that shows what these three do. */
private val OldClear = GlassStyle(
    profile = GlassProfile.Legacy, blurRadius = 4.dp, refractionBand = 28.dp, refractionDepth = 16.dp, dispersion = 0.030f, mirror = 0.22f, bevel = 4.dp,
    tint = Color.White.copy(alpha = 0.04f), adaptivity = 0f, legibility = 0f, specular = 0.70f, fresnel = 0.14f, innerShadow = 0.05f,
    invertsWithBackdrop = false, dimmingLayer = 0.35f,
)

@Composable
private fun Improvements() {
    LiquidGlassTheme(dark = true, background = Color(0xFF0B0E1A)) {
    Box(Modifier.fillMaxSize()) {
        HardEdgedBackdrop(Modifier.fillMaxSize())

        Column(
            modifier = Modifier.fillMaxSize().padding(horizontal = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Head("Three improvements")

            Label("Rim softening  ·  left OFF, right ON")
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Panel(
                    Modifier.weight(1f).height(120.dp).glassEffect(Glass(OldClear.copy(rimSoftness = 0.dp)), RoundedCornerShape(percent = 50)),
                )
                Panel(
                    Modifier.weight(1f).height(120.dp).glassEffect(Glass(OldClear.copy(rimSoftness = 7.dp)), RoundedCornerShape(percent = 50)),
                )
            }

            Label("Tint  ·  left BLEND, right MEDIUM")
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Panel(
                    Modifier.weight(1f).height(120.dp).glassEffect(Glass(Glass.Regular.style(dark = false)!!.copy(
                            tint = Color(0xFF2E7BFF).copy(alpha = 0.55f),
                            tintAbsorption = 0f,
                        )), RoundedCornerShape(26.dp)),
                )
                Panel(
                    Modifier.weight(1f).height(120.dp).glassEffect(Glass(Glass.Regular.style(dark = false)!!.copy(
                            tint = Color(0xFF2E7BFF).copy(alpha = 0.55f),
                            tintAbsorption = 1f,
                        )), RoundedCornerShape(26.dp)),
                )
            }

            Label("Dome field  ·  a wide pill whose band reaches its own centre")
            Panel(
                Modifier.fillMaxWidth().height(86.dp).glassEffect(Glass(// Band equal to the inradius: without the dome the middle stops bending.
                    OldClear.copy(refractionBand = 43.dp, refractionDepth = 20.dp)), RoundedCornerShape(percent = 50)),
            )

            Label("Stock Material 3 Text, converted with the same modifier")
            Text(
                "androidx.compose.material3.Text",
                color = Color.White,
                fontSize = 15.sp,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(66.dp)
                    .glassEffect(Glass.Regular, RoundedCornerShape(20.dp))
                    .padding(20.dp),
            )
        }
    }
    }
}

@Composable
private fun Panel(modifier: Modifier) = Box(modifier)

@Composable
private fun Head(text: String) = Text(
    text,
    color = Color.White,
    fontSize = 19.sp,
    fontWeight = FontWeight.SemiBold,
    modifier = Modifier.padding(top = 44.dp, bottom = 2.dp),
)

@Composable
private fun Label(text: String) = Text(
    text,
    color = Color.White,
    fontSize = 12.sp,
    fontWeight = FontWeight.Medium,
    modifier = Modifier.padding(top = 6.dp),
)

/**
 * Hard horizontal edges and fine text: the two things that show rim compression and whether a
 * tint has flattened the ground it sits over.
 */
@Composable
private fun HardEdgedBackdrop(modifier: Modifier = Modifier) {
    val bands = listOf(
        Color(0xFFF2F2F2), Color(0xFF101010), Color(0xFFE8B23A), Color(0xFF101010),
        Color(0xFF2FA36B), Color(0xFFF2F2F2), Color(0xFF2E5BBA), Color(0xFF101010),
        Color(0xFFD4483B), Color(0xFFF2F2F2), Color(0xFF6B3FA0), Color(0xFF101010),
        Color(0xFF2FA36B), Color(0xFFF2F2F2), Color(0xFFE8B23A), Color(0xFF101010),
    )
    Column(modifier) {
        bands.forEach { colour ->
            Box(
                modifier = Modifier.fillMaxWidth().weight(1f).background(colour),
            ) {
                Text(
                    "0123456789 fine text 0123456789 fine text",
                    color = if (colour.luminance() > 0.4f) Color(0xFF101010) else Color.White,
                    fontSize = 13.sp,
                    modifier = Modifier.padding(start = 6.dp, top = 4.dp),
                )
            }
        }
    }
}

private fun Color.luminance(): Float = 0.2126f * red + 0.7152f * green + 0.0722f * blue
