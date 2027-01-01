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

// Liquid Glass versions of the Material 3 components: the same names and parameters, so an app swaps
// `import androidx.compose.material3.*` for `import com.wexpa.liquidglass.material3.*`.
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

    @OptIn(ExperimentalWasmDsl::class)
    wasmJs { browser() }

    android {
        namespace = "com.wexpa.liquidglass.material3"
        // Compose 1.13 needs API 37.1 to compile against.
        compileSdk { version = release(libs.versions.android.compileSdk.get().toInt()) { minorApiLevel = libs.versions.android.compileSdkMinor.get().toInt() } }
        minSdk = libs.versions.android.minSdk.get().toInt()
        compilerOptions { jvmTarget = JvmTarget.JVM_11 }
    }

    sourceSets {
        commonMain.dependencies {
            api(project(":liquidglass"))
            api(libs.compose.material3.library)
            implementation(libs.compose.runtime)
            implementation(libs.compose.foundation)
            implementation(libs.compose.ui)
            implementation(libs.navigationevent.compose)
        }
        // The tests use Material 3's own experimental components (TopAppBar), as apps do.
        jvmTest.get().languageSettings.optIn("androidx.compose.material3.ExperimentalMaterial3Api")
        jvmTest.dependencies {
            implementation(libs.kotlin.test)
            implementation(compose.desktop.currentOs)
            @OptIn(org.jetbrains.compose.ExperimentalComposeLibrary::class)
            implementation(compose.uiTest)
            // Icons for the showcase renders only (the last published material-icons-core).
            implementation(libs.compose.material.icons.core)
            implementation(libs.navigationevent.compose)
        }
    }
}

mavenPublishing {
    publishToMavenCentral()
    val hasSigningKey = listOf("signingInMemoryKey", "signing.keyId").any { providers.gradleProperty(it).isPresent }
    if (hasSigningKey) signAllPublications()
    configure(KotlinMultiplatform(javadocJar = JavadocJar.Empty(), sourcesJar = true))
}

tasks.matching { it.name == "checkComposeUiTestConfigurationForWasmJs" }.configureEach { enabled = false }

// The smaller of this and a test's own testTimeout applies (Compose 1.12 and 1.13). Every test here sets its own; the two
// largest catalogue pictures ask for 30 minutes.
tasks.withType<Test>().configureEach { systemProperty("kotlinx.coroutines.test.default_timeout", "30m") }
