package dev.shayxo.liquidglass.gradle

import org.gradle.testkit.runner.GradleRunner
import java.io.File
import kotlin.io.path.createTempDirectory
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFalse

/** The plugin applied to real JVM projects through TestKit: it adds the right artifacts. */
class LiquidGlassPluginTest {
    private fun project(material3: Boolean, extension: String = ""): String {
        val dir = createTempDirectory("lg-plugin").toFile()
        File(dir, "settings.gradle.kts").writeText("rootProject.name = \"probe\"\n")
        File(dir, "build.gradle.kts").writeText("""
            plugins {
                kotlin("jvm") version "2.2.0"
                id("dev.shayxo.liquidglass")
            }
            repositories { mavenCentral() }
            dependencies {
                ${if (material3) "implementation(\"org.jetbrains.compose.material3:material3:1.8.0\")" else ""}
            }
            $extension
            tasks.register("printLiquidGlass") {
                val deps = configurations.getByName("implementation").dependencies.map { "${'$'}{it.group}:${'$'}{it.name}:${'$'}{it.version}" }
                doLast { deps.forEach { println("DEP " + it) } }
            }
        """.trimIndent())
        return GradleRunner.create().withProjectDir(dir).withPluginClasspath()
            .withArguments("printLiquidGlass", "--stacktrace").build().output
    }

    @Test fun addsTheCoreArtifact() {
        val out = project(material3 = false)
        assertContains(out, "DEP dev.shayxo.liquidglass:liquidglass:")
        assertFalse(out.contains("liquidglass-material3"), out)
    }

    @Test fun addsMaterial3WhenTheProjectUsesIt() {
        assertContains(project(material3 = true), "DEP dev.shayxo.liquidglass:liquidglass-material3:")
    }

    @Test fun material3CanBeTurnedOff() {
        assertFalse(project(material3 = true, "liquidGlass { material3.set(false) }").contains("liquidglass-material3"))
    }

    @Test fun adoptPreviewsAndThenWritesWithTheConfigurationCache() {
        val dir = createTempDirectory("lg-adopt").toFile()
        File(dir, "settings.gradle.kts").writeText("rootProject.name = \"probe\"\n")
        File(dir, "build.gradle.kts").writeText("plugins { id(\"dev.shayxo.liquidglass\") }\n")
        val before = "package app\n\nimport androidx.compose.material3.Button\n"
        val file = File(dir, "src/main/kotlin/App.kt").apply { parentFile.mkdirs(); writeText(before) }
        fun adopt(vararg options: String) = GradleRunner.create().withProjectDir(dir).withPluginClasspath()
            .withArguments("liquidGlassAdopt", *options, "--configuration-cache", "--stacktrace").build().output
        assertContains(adopt("--preview"), "would change 1 import(s) in 1 file(s)")
        assertEquals(before, file.readText())
        assertContains(adopt(), "changed 1 import(s) in 1 file(s)")
        assertContains(file.readText(), "import com.wexpa.liquidglass.material3.Button")
    }

    /** Java 17 is class file 61. A newer one keeps the plugin out of builds that run on JDK 17. */
    @Test fun thePluginRunsOnJdk17() {
        val bytes = LiquidGlassPlugin::class.java.getResourceAsStream("LiquidGlassPlugin.class")!!.use { it.readNBytes(8) }
        assertEquals(61, bytes[7].toInt())
    }
}
