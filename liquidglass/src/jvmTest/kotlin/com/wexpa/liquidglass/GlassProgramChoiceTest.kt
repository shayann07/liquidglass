package com.wexpa.liquidglass

import androidx.compose.ui.graphics.Color
import org.jetbrains.skia.RuntimeEffect
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** [glassProgramFor] and the generated resting program (#100): what takes it, and that everything else falls back. */
class GlassProgramChoiceTest {
    init { startTestGraphics() }

    private fun resting() = GlassUniforms(
        width = 128f, height = 64f, pad = 16f, scale = 0.4f, flip = 0f,
        radii = FloatArray(4) { 20f }, refractBand = 12f, refractDepth = 6f, aberration = 0.07f,
        profile = 1f, formation = 0f, wideKernel = 20f, wideStrip = 96f, wideScale = .25f, fineShare = 0.5f,
        ior = 1.5f, bevelPower = 2f, cornerPower = 2f, shapeKind = 0f,
        fieldRange = 1f, fieldScale = 1f, field = null,
        mirror = 0f, fresnel = 0f, highlightChroma = 0f, legibility = 0f, bevel = 2f,
        backdrop = floatArrayOf(0f, 0f, 160f, 96f), background = Color.Black,
        touchX = 0f, touchY = 0f, touchAmount = 0f, materialize = 1f, frost = 0f, contrast = 0f,
        lightX = 0f, lightY = -1f, specular = 0.5f, specularPower = 4f, tint = Color.Transparent,
        innerShadow = 0f, adaptivity = 0f, blurRadius = 0f, backdropBlur = 0f,
        counterLight = 0f, edgeLight = 0f, bevelPeak = 0f, edgeShadow = 0f, rimSoft = 0f, tintAbsorb = 0f,
    )

    /** One state per constant of the resting program that makes it non-zero, by uniform name. */
    private val excluded: Map<String, List<(GlassUniforms) -> GlassUniforms>> = mapOf(
        "uProfile" to listOf({ it.copy(profile = 0f) }, { it.copy(profile = 2f) }, { it.copy(profile = 3f) }),
        "uBodyKind" to listOf({ it.copy(bodyKind = 1f) }, { it.copy(bodyKind = 2f) }),
        "uBody" to listOf({ it.copy(body = floatArrayOf(-20f, 20f, 30f, 30f)) }),
        "uBodyY" to listOf({ it.copy(bodyY = 1f) }),
        "uHeldLens" to listOf({ it.copy(heldLens = 0.01f) }, { it.copy(heldLens = 1f) }),
        "uTintMaskX" to listOf({ it.copy(tintMaskX = floatArrayOf(1f, 0f, 16f, 1f)) }),
        "uTintMaskY" to listOf({ it.copy(tintMaskY = floatArrayOf(0f, 1f, 16f, 0f)) }),
        "uEndpointAlpha" to listOf({ it.copy(endpointAlpha = 1f) }),
        "uDebugCoverage" to listOf({ it.copy(debugCoverage = 1f) }),
        "uBandBottom" to listOf({ it.copy(bandBottom = 0.3f) }),
        "uShapeKind" to listOf({ it.copy(shapeKind = 1f) }),
        "uFuse" to listOf({ it.copy(fuse = floatArrayOf(200f, 32f, 32f, 32f)) }),
        "uFuseShape" to listOf({ it.copy(fuseRadius = 32f) }, { it.copy(fuseWidth = 12f) }, { it.copy(fuseWidth = -12f) }),
        "uFrost" to listOf({ it.copy(frost = 0.5f) }),
        "uContrast" to listOf({ it.copy(contrast = 1f) }),
    )

    @Test
    fun restingWideGlassThatCannotFuseTakesTheRestingProgram() {
        assertEquals(GlassProgram.Resting, glassProgramFor(resting(), canFuse = false))
    }

    @Test
    fun aPressNeverChangesTheProgram() {
        val pressed = resting().copy(
            touchX = 40f, touchY = 30f, touchAmount = 1f, pressGrade = 0.05f, pressWhite = 0.3f,
            formation = 1f, tintLift = 0.1f, materialize = 0.5f, flip = 1f,
        )
        assertEquals(GlassProgram.Resting, glassProgramFor(pressed, canFuse = false))
    }

    @Test
    fun everyExcludedStateFallsBackToTheFullProgram() {
        assertEquals(GLASS_RESTING_CONSTANTS.map { it.name }.toSet(), excluded.keys, "every constant needs its excluded state here")
        for ((name, states) in excluded) for (state in states) {
            assertEquals(GlassProgram.Full, glassProgramFor(state(resting()), canFuse = false), "$name set must fall back")
        }
        assertEquals(GlassProgram.Full, glassProgramFor(resting(), canFuse = true), "glass that may fuse")
        assertEquals(GlassProgram.Full, glassProgramFor(resting().copy(wideStrip = 0f), canFuse = false), "no wide strip")
        assertEquals(GlassProgram.Full, glassProgramFor(resting().copy(wideScale = 0f), canFuse = false), "no wide scale")
        assertEquals(GlassProgram.Full, glassProgramFor(resting().copy(frost = -0f), canFuse = false), "negative zero is not the constant")
        assertEquals(GlassProgram.Full, glassProgramFor(resting().copy(frost = Float.NaN), canFuse = false), "NaN")
    }

    /** A bar beside its search button, apart, joined and pressed, takes one program; a state outside it the full one. */
    @Test
    fun glassBesideANeighbourTakesTheJoinedProgram() {
        val beside = resting().copy(fuse = floatArrayOf(110f, 0f, 32f, 32f), fuseRadius = 32f, fuseWidth = 12f, fuseAnchored = 1f)
        for ((name, state) in listOf("apart" to beside, "from the button's side" to beside.copy(fuseWidth = -12f, fuseAnchored = 0f),
            "no neck at all" to resting(), "pressed" to beside.copy(touchAmount = 1f, pressGrade = 0.05f, tintLift = 0.1f, formation = 1f, flip = 1f))) {
            assertEquals(GlassProgram.Joined, glassProgramFor(state, canFuse = true, joins = true), name)
        }
        for ((name, states) in excluded) if (name != "uFuse" && name != "uFuseShape") for (state in states) {
            assertEquals(GlassProgram.Full, glassProgramFor(state(beside), canFuse = true, joins = true), "$name set must fall back")
        }
        assertEquals(GlassProgram.Full, glassProgramFor(beside.copy(wideStrip = 0f), canFuse = true, joins = true), "no wide strip")
    }

    @Test
    fun theRestingProgramIsTheFullSourceWithOnlyThoseDeclarationsChanged() {
        val uniform = Regex("""uniform\s+\w+\s+(\w+)\s*;""")
        val fullLines = GLASS_SHADER_SOURCE.lines()
        val restingLines = GLASS_RESTING_SHADER_SOURCE.lines()
        assertEquals(fullLines.size, restingLines.size)
        val changed = fullLines.indices.filter { fullLines[it] != restingLines[it] }
        assertEquals(
            GLASS_RESTING_CONSTANT_NAMES,
            changed.map { checkNotNull(uniform.find(fullLines[it])) { fullLines[it] }.groupValues[1] }.toSet(),
            "only the constants' declarations may differ, so the resting program has no call site the full one lacks",
        )
        for (i in changed) assertTrue(restingLines[i].trimStart().startsWith("const "), restingLines[i])
        val declared = uniform.findAll(GLASS_RESTING_SHADER_SOURCE).map { it.groupValues[1] }.toSet()
        assertFalse(declared.any { it in GLASS_RESTING_CONSTANT_NAMES })
        assertEquals(uniform.findAll(GLASS_SHADER_SOURCE).map { it.groupValues[1] }.toSet() - GLASS_RESTING_CONSTANT_NAMES, declared)
        RuntimeEffect.makeForShader(GLASS_RESTING_SHADER_SOURCE).close()
    }
}
