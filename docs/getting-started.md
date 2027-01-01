---
description: Install LiquidGlass in a Compose Multiplatform or Android app with one Gradle plugin line, then add iOS 26-style glass with one modifier or by changing Material 3 imports.
---

# Getting started

## What your app needs

| | Needed for 2.0 | If you have less |
| :-- | :-- | :-- |
| Android `compileSdk` | 37.1 | The build stops at `checkDebugAarMetadata`. See below. |
| Android Gradle Plugin | 9.3.1, the first that [supports 37.1](https://developer.android.com/build/releases/about-agp) | Update it, and Gradle with it. |
| Android `minSdk` | 24 | Not supported. |
| Android version on the phone | 13 for the full glass | A plain light or dark surface is drawn instead. |
| Kotlin | 2.5 recommended | Android and desktop apps also build with 2.4.21. A web app needs 2.5 ([tested](compatibility.md#platforms)). |
| Compose | nothing to set | Gradle raises it to 1.13 for you. |
| Desktop, where your app runs | JDK 11 | Not supported. |
| JDK that runs Gradle | 17, for our Gradle plugin | [The BOM and the plain artifacts](#install) do not ask for it, but Gradle 9 and the Android Gradle Plugin 9 need 17 themselves. |

**Setting `compileSdk` 37.1.** Compose 1.13 asks for it, so every Android app that uses Compose 1.13 needs it, with or without LiquidGlass. In an app:

```kotlin
// app/build.gradle.kts
android {
    compileSdk = 37
    compileSdkMinor = 1
}
```

In a multiplatform module with the `com.android.kotlin.multiplatform.library` plugin:

```kotlin
kotlin {
    android {
        compileSdk { version = release(37) { minorApiLevel = 1 } }
    }
}
```

Install **Android SDK Platform 37.1** once, in Android Studio's SDK Manager. `compileSdk` only decides what the app is compiled against.
Which phones can install it (`minSdk`) and how Android treats it (`targetSdk`) stay as they are.

An app that cannot move yet can stay on LiquidGlass 1.0.0, which uses Compose 1.12 and needs `compileSdk` 37.
The React Native, Flutter, .NET and web packages do not use Compose, and none of this applies to them; their versions are in
[Support and compatibility](compatibility.md#platforms).

## Install

Three ways, from least to most control. The plugin, the BOM and `liquidglass-material3` are new in
0.2.0.

**The Gradle plugin**, one line. It adds `liquidglass` to `commonMain` (or `implementation`), and
`liquidglass-material3` too when the module already uses Material 3:

```kotlin
// build.gradle.kts
plugins {
    id("dev.shayxo.liquidglass") version "2.0.0"
}
```

The plugin is on Maven Central: `pluginManagement { repositories { mavenCentral() } }` in
`settings.gradle.kts` finds it, and new Android Studio and Kotlin Multiplatform projects already list it.

`./gradlew liquidGlassAdopt` then switches an existing app's Material 3 imports to the glass versions,
once (`--preview` lists the changes and writes nothing). `liquidGlass { material3.set(false) }` keeps Material out.

**The BOM**, the convention Compose and Firebase use:

```kotlin
implementation(platform("dev.shayxo.liquidglass:liquidglass-bom:2.0.0"))
implementation("dev.shayxo.liquidglass:liquidglass")
implementation("dev.shayxo.liquidglass:liquidglass-material3")   // Material 3 apps
```

**Plain artifacts**:

```kotlin
// your module's build.gradle.kts — commonMain for a multiplatform module
implementation("dev.shayxo.liquidglass:liquidglass:2.0.0")
```

It is a Kotlin Multiplatform module with Android, desktop JVM and web (`wasmJs`) variants; Gradle picks the one
each target needs. It depends on Compose Multiplatform's foundation and ui, and on nothing else
— it does **not** need material3, and it does not care whether your app uses it.

**A web app** needs [a few lines in its page](limitations.md#compose-web-apps-in-safari-272-on-a-mac) to start in Safari 27.2 on a Mac.
That is a fault of the browser which any Compose web app meets, with or without glass.

**Not using Compose?** On an ordinary web page, or with React, Vue, Svelte or Angular, use the
[`<liquid-glass>` web component](web-component.md) instead (`npm install @shayxo.dev/liquidglass`). It refracts live HTML in Chromium, frosts elsewhere, and can draw the production shaders over a
source you give it.

**To try `main` before the next release**, build it yourself:

```bash
git clone https://github.com/shayann07/liquidglass && cd liquidglass
./gradlew publishToMavenLocal
```

and let your project see the local repository, restricted to this one group so nothing else in
`~/.m2` can shadow a real dependency:

```kotlin
// settings.gradle.kts
dependencyResolutionManagement {
    repositories {
        mavenCentral()
        mavenLocal { content { includeGroup("dev.shayxo.liquidglass") } }
    }
}
```

## Which API you get

0.2.0 replaced 0.1.0's state-and-modifier API (`rememberLiquidGlassState`,
`Modifier.liquidGlassSource`, `Modifier.liquidGlass`) with the API below. The
[API reference](api-reference.md#removed-18-october) maps each removed name to its replacement.

## Set up once, at the root

```kotlin
setContent {
    LiquidGlassTheme(background = MyTheme.ground) {
        App()
    }
}
```

`LiquidGlassTheme` is to Liquid Glass what `MaterialTheme` is to Material: wrap the app in it
once. It records what the app draws below it once per frame, and every glass element below it
refracts what is behind that element. Nothing has to be marked as a backdrop.

## Make something glass

```kotlin
Box {
    MyScrollingContent()

    Row(
        Modifier
            .align(Alignment.BottomCenter)
            .glassEffect(Glass.Regular, CircleShape)
    ) { /* toolbar items */ }
}
```

`Modifier.glassEffect(glass, shape)` draws the element as glass: the screen behind it, refracted
through `shape`, with the element's own content on top. It works at any depth in the tree, in a
scrolled list or under a `graphicsLayer`. The element keeps its own layout, hit targets, clicks
and semantics; `glassEffect` does not make anything clickable. Without a `LiquidGlassTheme` above
it, it draws a frosted, rim-lit stand-in and logs one warning rather than failing.

For a control that acts on a tap, make the glass respond to touch:

```kotlin
Icon(Icons.Default.Edit, "Edit",
    Modifier.size(44.dp).clickable(onClick = edit).glassEffect(Glass.Regular.interactive(), CircleShape))
```

Two limits of the current renderer: glass is drawn above content that is not glass, and an
ancestor's alpha does not fade it. See [Limitations](limitations.md#glass-draws-above-content-that-is-not-glass).

## Why `background` matters

The recording is transparent wherever your app painted nothing — the window background, for
instance, is not part of it — and the shader needs to know what shows through there. Get it wrong
and panels grow a halo of the wrong colour.

Pass the colour that is actually behind your content. For a dark app that is your near-black
ground; for a light one, your near-white. The default is black when `dark` is true and white
otherwise.

## Regular, clear and between

There is one glass, and one number for how clear it is:

| Write | You get |
| :--- | :--- |
| `Glass.Regular` | Regular glass, the default. It softens the page and keeps text on it easy to read. |
| `Glass.Regular.clarity(0.5f)` | Any step between, here halfway. |
| `Glass.Clear` | Clear glass, the same as `clarity(1f)`. The page stays sharp behind it: for photos, video and maps. |

<p align="center">
  <img src="assets/clarity-regular-dark.webp" width="220" alt="Buttons, chips, a card and a menu over Jupiter in regular glass: the planet is soft behind the card">
  <img src="assets/clarity-half-dark.webp" width="220" alt="The same halfway: the bands of the planet begin to show in the card">
  <img src="assets/clarity-clear-dark.webp" width="220" alt="The same in clear glass: every line of the planet is sharp behind the card, and the menu stays soft">
</p>

Below 0, down to `-1f`, the glass gets more solid than regular. The scale is the one iOS 27 has in its settings.

Set it for the whole app on the theme. Bars, buttons, cards, menus and sheets follow; glass with a `clarity` of its own keeps it:

```kotlin
LiquidGlassTheme(clarity = 0.5f) {
    App()
    // Regular whatever the theme says:
    Box(Modifier.glassEffect(Glass.Regular.clarity(0f)))
}
```

- Menus and sheets stay soft at every step, as iOS's do, and let more of the page's light through.
- You can put the number on a slider or animate it. Only the glass is drawn again.
- A nested theme that sets no `clarity` has its parent's.
- With Reduce Transparency on, no glass is clearer than regular; at full, [surfaces are solid](accessibility.md#reduce-transparency-no-android-setting-exists).
- Text on clear glass lies on a page that is hardly softened. The Material components keep theirs readable; for your own, use
  [`GlassForeground`](api-reference.md#glassforeground).

Refine any of them with `.tint(color)` for a tint that carries meaning, and `.interactive()` for touch response.
`LiquidGlassTheme(glass = …)` sets what `glassEffect()` draws when it is given no `Glass`.

Two more are not steps on that scale: `Glass.Lens(magnification)` is a magnifier, and `Glass.Identity` is no glass at all, to switch it off without
changing the layout. For every optical parameter there is `Glass(GlassStyle(...))`; it is drawn as you give it and has no clarity
([`GlassStyle`](api-reference.md#glassstyle)).

## Merging and morphing

`GlassEffectContainer` makes the glass inside it one body: pieces within `spacing` of each other
join through a liquid neck. `Modifier.glassEffectID` with `rememberGlassNamespace()` lets a piece
that appears where another left grow out of it. Both are optional; see the
[API reference](api-reference.md#glasseffectcontainer).

## Navigation

```kotlin
GlassTabBar(itemCount = 3, selectedIndex = selected, onSelected = { selected = it }) { index, isSelected ->
    Tab(index, tint = if (isSelected) Accent else Ink)
}
```

It needs the `LiquidGlassTheme` above it and takes no state. See the [tab bar guide](tab-bar.md).

## Below Android 13

`RuntimeShader` — and therefore the whole optical path — is API 33+. Below that the material
is a plain surface in the glass's own shape, with its tint and an edge. By default the surface is light or
dark as the material and the theme are, so your theme's text colours read on it. To use a colour of your own,
set `fallbackSurface`; it is painted as given, under the tint:

```kotlin
val style = Glass.Regular.style(dark = isSystemInDarkTheme())!!
Modifier.glassEffect(Glass(style.copy(fallbackSurface = MyTheme.navSurface)), CircleShape)
```

Check `LiquidGlassSupport.hasShaders` if you want to change the design rather than the colour.
