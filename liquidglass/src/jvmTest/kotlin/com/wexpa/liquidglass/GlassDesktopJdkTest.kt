package com.wexpa.liquidglass

import kotlin.test.Test
import kotlin.test.assertEquals

class GlassDesktopJdkTest {
    /** Java 11 is class file 55. A newer one stops a desktop app on JDK 11 or 17 as it starts. */
    @Test fun theDesktopClassesRunOnJdk11() {
        val name = "/com/wexpa/liquidglass/GlassRegionKt.class"
        val bytes = GlassDesktopJdkTest::class.java.getResourceAsStream(name)!!.use { it.readNBytes(8) }
        assertEquals(55, bytes[7].toInt())
    }
}
