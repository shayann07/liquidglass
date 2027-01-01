import com.vanniktech.maven.publish.JavadocJar
import com.vanniktech.maven.publish.KotlinMultiplatform
import org.jetbrains.kotlin.gradle.ExperimentalWasmDsl
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.kotlinMultiplatform)
    alias(libs.plugins.androidMultiplatformLibrary)
    alias(libs.plugins.composeMultiplatform)
    alias(libs.plugins.composeCompiler)
    alias(libs.plugins.mavenPublish)
}

kotlin {
    // The 1.0 compatibility promise, checked: the public ABI is dumped to api/ and `checkKotlinAbi`
    // (part of `check`) fails when it changes without the dump being updated (`updateKotlinAbi`).
    @OptIn(org.jetbrains.kotlin.gradle.dsl.abi.ExperimentalAbiValidation::class)
    abiValidation {
        // Outside the promise (docs/compatibility.md): measurement-rig API.
        filters { exclude { annotatedWith.add("com.wexpa.liquidglass.LiquidGlassDiagnosticApi") } }
    }

    // Desktop apps may run on JDK 11, as Compose's own jars do; without this the classes need the JDK that built them.
    jvm {
        compilations.named("main") {
            compileTaskProvider.configure { compilerOptions { jvmTarget = JvmTarget.JVM_11; freeCompilerArgs.add("-Xjdk-release=11") } }
        }
    }

    // Compose for Web. It draws through the same Skia (Skiko) as desktop, so it shares desktop's
    // actuals in skikoMain and renders the same production shaders.
    @OptIn(ExperimentalWasmDsl::class)
    wasmJs { browser() }

    android {
        namespace = "com.wexpa.liquidglass"
        // Compose 1.13 needs API 37.1 to compile against.
        compileSdk { version = release(libs.versions.android.compileSdk.get().toInt()) { minorApiLevel = libs.versions.android.compileSdkMinor.get().toInt() } }
        minSdk = libs.versions.android.minSdk.get().toInt()

        // LiquidGlassView's XML attributes (src/androidMain/res/values/liquidglass_attrs.xml).
        androidResources {
            enable = true
        }

        compilerOptions {
            jvmTarget = JvmTarget.JVM_11
        }
    }

    sourceSets {
        // The Skia actuals, shared by desktop JVM and web Wasm.
        val skikoMain by creating { dependsOn(commonMain.get()) }
        jvmMain.get().dependsOn(skikoMain)
        wasmJsMain.get().dependsOn(skikoMain)

        commonMain.dependencies {
            implementation(libs.kotlinx.coroutines.core)
            implementation(libs.compose.runtime)
            implementation(libs.compose.foundation)
            implementation(libs.compose.ui)
        }
        jvmTest.dependencies {
            implementation(libs.kotlin.test)
            implementation(compose.desktop.currentOs)
            @OptIn(org.jetbrains.compose.ExperimentalComposeLibrary::class)
            implementation(compose.uiTest)
        }
    }
}

// Coordinates and POM come from the root gradle.properties (GROUP, VERSION_NAME, POM_*).
mavenPublishing {
    publishToMavenCentral()

    // Central requires signed artifacts; a local publish does not. Signing is switched on by the
    // presence of a key rather than unconditionally, so that anyone can `publishToMavenLocal` and
    // build an app against it without first generating a GPG key they will never use.
    val hasSigningKey = listOf("signingInMemoryKey", "signing.keyId")
        .any { providers.gradleProperty(it).isPresent }
    if (hasSigningKey) signAllPublications()

    configure(
        KotlinMultiplatform(
            // Central insists on a javadoc jar per artifact and accepts an empty one. The API is
            // documented in docs/api-reference.md, which is where a reader would look anyway.
            javadocJar = JavadocJar.Empty(),
            sourcesJar = true,
        ),
    )
}

// The calibration render (GlassCalibrationRenderTest) is opt-in: pass
// -Pliquidglass.calibration=<dir with calibration-target-*.png> and it writes composites there.
tasks.withType<Test>().configureEach {
    // Shader-bundle tests read these files outside the Kotlin source tree. Declare them so a
    // changed portable shader/fixture cannot reuse a stale successful Gradle test result.
    inputs.dir(rootProject.layout.projectDirectory.dir("ports/skia/shaders"))
        .withPathSensitivity(PathSensitivity.RELATIVE)
    inputs.dir(rootProject.layout.projectDirectory.dir("ports/skia/fixtures"))
        .withPathSensitivity(PathSensitivity.RELATIVE)
    outputs.dir(layout.buildDirectory.dir("reports/atlas"))
    systemProperty("liquidglass.exportShaders", providers.gradleProperty("liquidglass.exportShaders").getOrElse("false"))
    // Local runs: -Pliquidglass.forks=<n> spreads the test classes over n JVMs (every render is CPU raster, one class
    // at a time by default; CI keeps the default).
    providers.gradleProperty("liquidglass.forks").orNull?.toIntOrNull()?.let {
        maxParallelForks = it.coerceIn(1, Runtime.getRuntime().availableProcessors())
        maxHeapSize = "2g"
    }
    // CI: -Pliquidglass.shard=<part>/<of> runs one part of the test classes, picked by a hash of their names, so every
    // class, also a new one, is in exactly one part.
    providers.gradleProperty("liquidglass.shard").orNull?.let { shard ->
        val (part, of) = shard.split('/').map { it.toInt() }
        require(part in 1..of) { "liquidglass.shard is <part>/<of>, was $shard" }
        exclude { file ->
            !file.isDirectory && file.name.endsWith(".class") &&
                (file.name.removeSuffix(".class").substringBefore('$').hashCode() and Int.MAX_VALUE) % of != part - 1
        }
    }
    // #200 evidence render (GlassMaterialEvidenceRender), opt-in: -Pliquidglass.evidence=<dir>.
    (project.findProperty("liquidglass.evidence") as String?)?.let { systemProperty("liquidglass.evidence", it) }
    (project.findProperty("liquidglass.calibration") as String?)?.let { systemProperty("liquidglass.calibration", it) }
    (project.findProperty("liquidglass.wideClamp") as String?)?.let { systemProperty("liquidglass.wideClamp", it) }
    (project.findProperty("liquidglass.restMap") as String?)?.let { systemProperty("liquidglass.restMap", it) }
    // The #200 lab scene (GlassLabSceneRender), opt-in: -Pliquidglass.lab=<dir> [-Pliquidglass.labTag=<tag>].
    (project.findProperty("liquidglass.lab") as String?)?.let { systemProperty("liquidglass.lab", it) }
    (project.findProperty("liquidglass.labTag") as String?)?.let { systemProperty("liquidglass.labTag", it) }
    // Every glass program on this machine's GPU (GlassEmptyInputTest), opt-in: -Pliquidglass.gpu=true.
    (project.findProperty("liquidglass.gpu") as String?)?.let { systemProperty("liquidglass.gpu", it) }
    // The showcase render (com.wexpa.liquidglass.showcase) is opt-in the same way:
    // -Pliquidglass.showcase=<dir> renders every scene there as stills and frame sequences.
    (project.findProperty("liquidglass.showcase") as String?)?.let {
        systemProperty("liquidglass.showcase", it)
        // Each scene renders on the CPU; spread the classes over the cores.
        maxParallelForks = Runtime.getRuntime().availableProcessors().coerceAtLeast(1)
        maxHeapSize = "2g"
    }
}

// The library has no Wasm UI tests (the renderer suite runs on the JVM, the same Skia), so the Compose
// check that a Wasm UI-test bundle can load Skiko does not apply; a library declares no executable.
tasks.matching { it.name == "checkComposeUiTestConfigurationForWasmJs" }.configureEach { enabled = false }
