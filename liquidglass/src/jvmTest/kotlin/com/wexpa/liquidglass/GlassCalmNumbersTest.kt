package com.wexpa.liquidglass

import kotlin.test.Test

/** [GlassTabBarStyle.Calm] with every number written out is the style its chain of presets built. */
class GlassCalmNumbersTest {
    @Test fun theWrittenOutCalmIsWhatTheChainBuilds() {
        for (dark in listOf(true, false)) for (clarity in listOf(-1f, 0f, 0.5f, 1f))
            assertSameStyle(GlassTabBarStyle.Calm(dark, clarity), GlassTabBarStyle.CalmWritten(dark, clarity), "dark=$dark, clarity $clarity")
    }
}
