package com.wexpa.liquidglass

import kotlin.test.Test

/** The library's files read each other's top-level values, so each of them has to load as the first one an app touches. */
class GlassClassLoadTest {
    init { startTestGraphics() }

    /** Loads the library's own classes anew; Compose and Skia, with its native code, stay the ones already loaded. */
    private class Fresh(private val from: ClassLoader) : ClassLoader(from) {
        override fun loadClass(name: String, resolve: Boolean): Class<*> = synchronized(getClassLoadingLock(name)) {
            if (!name.startsWith("com.wexpa.liquidglass.")) return super.loadClass(name, resolve)
            findLoadedClass(name) ?: run {
                val bytes = from.getResourceAsStream(name.replace('.', '/') + ".class")?.use { it.readBytes() }
                    ?: throw ClassNotFoundException(name)
                defineClass(name, bytes, 0, bytes.size)
            }
        }
    }

    @Test fun eachFileLoadsFirst() {
        val files = listOf(
            "GlassShaderSourceKt", "LiquidGlassKt", "LiquidGlass_skikoKt", "GlassTabBarKt", "GlassAdaptiveQualityKt",
            "GlassContentShaderSourceKt", "GlassEndpointShaderSourceKt", "GlassSourceMapSourceKt", "GlassStyle", "GlassTabBarStyle",
        )
        for (file in files) try {
            Class.forName("com.wexpa.liquidglass.$file", true, Fresh(checkNotNull(javaClass.classLoader)))
        } catch (e: LinkageError) {
            throw AssertionError("$file does not load as the library's first class", e)
        }
    }
}
