package com.wexpa.liquidglass

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals

/** Golden parameters from the actual Compose factory, consumed by the independent JS adapter. */
class GlassPortableMaterialSpecTest {
    init { startTestGraphics() }

    @Test fun portableInAppParametersFollowTheProductionFactory() {
        val cases = buildList {
            for (dark in listOf(false, true)) {
                for (amount in listOf(0f, 17f, 29f, 31f, 50f, 62f, 79f, 86f, 100f)) {
                    val s = GlassStyle.inApp(dark, amount)
                    add("""{"dark":$dark,"tintAmount":$amount,"values":{"uTint":[${s.tint.red},${s.tint.green},${s.tint.blue},${s.tint.alpha}],"uLift":${s.tintLift},"uBlur":${s.blurRadius.value},"uWideKernel":${s.wideKernel.value},"uFineShare":${s.fineShare},"uAberration":${s.dispersion},"uRefractDepth":${s.refractionDepth.value},"uBevel":${s.bevel.value},"uBevelPeak":${s.bevelPeak},"uSpecular":${s.specular},"uSpecularPow":${s.specularPower},"uCounterLight":${s.counterLight},"uEdgeLight":${s.edgeLight},"uLegibility":${s.legibility},"uSoftDetail":${s.softDetail},"uDetailLift":${s.detailLift},"uToneCurve":${s.toneCurve},"uDetailCross":${if (GlassMaterial.usesDetailCross(s.blurRadius)) 1f else 0f}${GlassMaterial.chromaOf(s.detailLift.coerceIn(-1f, 1f), s.chromaGain).let { c -> ""","uChromaGain":[${c[0]},${c[1]},${c[2]}],"uChromaSlope":[${c[3]},${c[4]},${c[5]}],"uChromaWeight":${c[6]}""" }}}}""")
                }
            }
        }.joinToString(",\n", "[\n", "\n]\n")
        val file = File("../ports/skia/fixtures/in-app-material.json")
        if (System.getProperty("liquidglass.exportShaders") == "true") file.writeText(cases)
        assertEquals(cases, file.readText().replace("\r\n", "\n"),
            "Regenerate in-app parameters with -Pliquidglass.exportShaders=true")
    }

    /** What [glassContrastSolid] makes of neutral and tinted glass, for the ports' own copies of the rule. */
    @Test fun portableContrastSolidsFollowTheProductionRule() {
        val tints = listOf(null, Color(.04f, .52f, 1f, .9f), Color(1f, .84f, .04f, .9f), Color(.2f, .4f, .9f, .2f), Color(.5f, .5f, .5f, .7f))
        val cases = buildList {
            for (dark in listOf(false, true)) for (tint in tints) for (amount in listOf(0f, .5f, 1f)) {
                val s = GlassStyle.inApp(dark, 50f).let { if (tint == null) it else it.copy(tint = tint) }
                add("""{"dark":$dark,"amount":$amount,"tint":[${s.tint.red},${s.tint.green},${s.tint.blue},${s.tint.alpha}],"lift":${s.tintLift},""" +
                    """"solid":[${glassContrastSolid(s, amount, dark).joinToString(",")}]}""")
            }
        }.joinToString(",\n", "[\n", "\n]\n")
        val file = File("../ports/skia/fixtures/contrast-solid.json")
        if (System.getProperty("liquidglass.exportShaders") == "true") file.writeText(cases)
        assertEquals(cases, file.readText().replace("\r\n", "\n"),
            "Regenerate contrast solids with -Pliquidglass.exportShaders=true")
    }
}
