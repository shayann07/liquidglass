---
description: What LiquidGlass promises from 1.0 on - semantic versioning across every registry, the stable API on each stack, supported platforms and minimum versions, and how deprecation and visual changes are handled.
---

# Support and compatibility (since 1.0)

LiquidGlass 1.0 is the first release with a compatibility promise. This page says what is promised,
for which stacks, and what is deliberately outside it.

## Versioning

One version number covers every artifact, on every registry: Maven Central, npm, NuGet and pub.dev.
From 1.0.0 it follows [Semantic Versioning](https://semver.org):

- **Patch** (x.y.Z): fixes. No API change, and no change to how a default looks beyond fixing a defect.
- **Minor** (x.Y.0): additions, and refinements of the default material or motion (see
  [Visual changes](#visual-changes)). Existing code keeps compiling and linking.
- **Major** (X.0.0): removals and incompatible changes, each deprecated in at least one earlier minor
  release first, with the replacement named in the deprecation message.

2.0.0 is an exception to the last rule: it removes 25 names of old glass presets, and `tintAmount` and `clear` from the other stacks,
without deprecating them in a 1.x release first. What to write instead, and what else differs from 1.0.0, is in [Migrating to 2.0](migrating-to-2.md).

## What is stable

| Stack | Artifacts | Stable surface |
| :-- | :-- | :-- |
| Compose Multiplatform | `dev.shayxo.liquidglass:liquidglass`, `:liquidglass-material3`, `:liquidglass-bom`; Gradle plugin `dev.shayxo.liquidglass` | Every public declaration, checked: the ABI is committed under each module's `api/` and CI fails on an unrecorded change (`checkKotlinAbi`). The plugin's `liquidGlassAdopt` task and its extension. |
| Web | npm `@shayxo.dev/liquidglass` | The `<liquid-glass>` element: its attributes, properties and events, and the module's typed exports (`index.d.mts`). |
| React Native | npm `@shayxo.dev/liquidglass-react-native` | `GlassSurface`, `GlassLens` and their props; `createGlassPainter`, `recordGlass` (`index.d.ts`). |
| Flutter | pub.dev `liquiglass` | `GlassSurface`, `GlassMaterial`, `LiquidGlass.ensureInitialized`. |
| .NET | NuGet `LiquidGlass`, `.WinForms`, `.Wpf`, `.Avalonia`, `.Maui` | Every public type and member. |

**Previews, outside the promise until they are verified on their platform:** the Qt Quick port
(`ports/qt`, rendered in software in CI and, since 22 December, on one Windows machine on Direct3D 11 and 12,
OpenGL and Vulkan) and the Unity package (`ports/unity`, run in the editor and as a Windows app since 28 December).
They are distributed from source, not from a registry, and may change in any release.

**Never stable:** anything marked `@LiquidGlassDiagnosticApi` (it opts in at error level and exists for
measurement rigs and tests), anything `internal`, and the shader sources' uniform layout (each port
regenerates it).

## Visual changes

The material and the motion are measured against iOS recordings, and getting closer to iOS is the
project's purpose, so the default look may be refined in minor releases. Every such change:

- is scored against the recordings, and the release notes list it under "Default look changed" with what
  moved and by how much;
- is on by default, with no switch: no setting and no preset restores the old pixels;
- never re-fits a measured constant without saying what it was scored against.

To keep a look exactly as it is, pin the liquidglass version.

## Platforms

Each row starts with the newest version the library was really run on. The older ones keep working: a release raises a
minimum only when it has to, and says so in the changelog.

| Platform | Tested on | Works back to | Rendering |
| :-- | :-- | :-- | :-- |
| Android | Android 17 (Pixel 7), 16 (realme), 14 (tablet) | API 24, Android 7 | API 33+ (Android 13): the full shader (AGSL). API 24-32: a plain light or dark surface with the tint and an edge, no refraction. Screens built from Views: `LiquidGlassView`. |
| Desktop JVM | JDK 21 on Windows 11, Linux and macOS 26.7 (Intel) | JDK 11 | Skia (Skiko). On Apple silicon it has not been run yet. |
| Web (Compose) | Chrome 159; Safari on iOS 27 | browsers with WebAssembly GC | Skia (Skiko), the same code as desktop. |
| Web component | Chromium 156, Firefox 157, Safari on iOS 27.4 | evergreen browsers | Live refraction in Chromium; frosted glass in Firefox and Safari; the canvas engine everywhere CanvasKit runs. |
| React Native | React Native 0.89 (built and bundled), 0.87 (run); React 19.3; React Native Skia 2.14 | React Native 0.78, React 19, React Native Skia 2 | Android and React Native Web. |
| Flutter | Flutter 3.50, Dart 3.14 | Flutter 3.35, Dart 3.9 | Live glass on Impeller (Android); a frosted stand-in elsewhere. Heavy on a budget GPU: [14-17 fps in the example on a Mali-G57 tablet, a full 90 on a Pixel 7](https://github.com/shayann07/liquidglass/blob/main/review/atlas/flutter-frame-timing-2026-12-22/README.md). |
| .NET | .NET 11, SkiaSharp 4.159, Avalonia 12.2 | .NET 8 (`LiquidGlass`, Avalonia); .NET 10 (WinForms, WPF, MAUI) | SkiaSharp 4. MAUI on Android and Windows. WinForms, WPF and MAUI have run on .NET 10; on .NET 11 they are only built. |
| Qt (preview) | Qt 6.12 | Qt 6.8 | `ShaderEffect` through Qt's RHI. |
| Unity (preview) | Unity 6000.7 with URP 17.7, on Windows | Unity 2022.3 LTS with URP 14 | Built-in pipeline and URP. |
| iOS | not a target | | iOS 26 draws Liquid Glass natively. |

2.0 is built and tested with Compose Multiplatform 1.13 and Kotlin 2.5. An Android app needs `compileSdk` 37.1, which
Compose 1.13 asks for, and an Android Gradle Plugin from 9.3.1 on ([how to set it](getting-started.md#what-your-app-needs)). Use Kotlin 2.5 in your app too if you can. By
[Kotlin's own rules](https://kotlinlang.org/docs/kotlin-evolution-principles.html) Kotlin 2.4 can usually read the Android and desktop
libraries, and a web app should not be on an older Kotlin than the library. New, small apps tried on 27 December 2026 with Kotlin 2.4.21: an Android app
(debug and minified release) and a desktop app build, a web app does not.

## Known differences from iOS

The library is close to iOS, not identical. The measured differences are listed with their numbers in
[the replay record](https://github.com/shayann07/liquidglass/blob/main/review/atlas/reference-replay-2026-10-13/README.md#remaining-differences),
and what the library does not do is in [Limitations](limitations.md). They are open work, not part of
the promise.
