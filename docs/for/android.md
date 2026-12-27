---
description: Liquid Glass for Android, Jetpack Compose and Compose Multiplatform. iOS 26's refracting glass, its tab bar lens and glass Material 3 components, measured against iOS recordings.
---

# Liquid Glass for Android and Jetpack Compose

iOS 26's Liquid Glass in Jetpack Compose: real refraction of whatever is behind a surface, the tab bar
whose selection becomes a lens you can drag and throw, and a glass version of every Material 3
component. The same code runs on desktop and on the web through Compose Multiplatform. The material
and the motion are fitted to iOS screen recordings and scored against them.

![The planets app in glass, dark theme: Jupiter under a card, a round heart button and the tab bar with its search button](../assets/material3-planets-dark.webp)

*Our render: the demo app, desktop Skia, the same shader as Android's AGSL path.*

```kotlin
// build.gradle.kts
plugins { id("dev.shayxo.liquidglass") version "2.0.0" }
```

```kotlin
LiquidGlassTheme { App() }                       // once, as MaterialTheme is

Icon(Icons.Default.Edit, null,
    Modifier.size(44.dp).glassEffect(Glass.Regular.interactive(), CircleShape))
```

Or keep your Material 3 code and change the imports, `androidx.compose.material3.*` to
`com.wexpa.liquidglass.material3.*`; `./gradlew liquidGlassAdopt` does it for you.

- **To build:** `compileSdk` 37.1 and `minSdk` 24 ([how to set it](../getting-started.md#what-your-app-needs)).
- **Android 13 and newer:** the full shader (AGSL), checked on a Pixel 7.
- **Below Android 13:** a plain light or dark surface with the tint and an edge, no refraction.
- **Desktop and web:** the same shader on Skia. [Try it in your browser](../demo.md).

## Screens built from Views (XML)

A screen that is not Compose can still have glass. Wrap what the glass should refract in a
`LiquidGlassView` and mark the children that are glass:

```xml
<com.wexpa.liquidglass.LiquidGlassView
    android:layout_width="match_parent" android:layout_height="match_parent">

    <androidx.recyclerview.widget.RecyclerView
        android:layout_width="match_parent" android:layout_height="match_parent" />

    <LinearLayout
        android:layout_width="wrap_content" android:layout_height="64dp"
        android:layout_gravity="bottom|center_horizontal" android:layout_marginBottom="32dp"
        app:layout_liquidGlass="regular" />
</com.wexpa.liquidglass.LiquidGlassView>
```

From code it is `view.glassBackground(Glass.Clear, cornerRadiusDp = 24f)`. The children stay ordinary
Views with their own clicks and ids. The attributes and the limits are in the
[API reference](../api-reference.md#liquidglassview-viewglassbackground-android); the sample's
`XmlInteropActivity` is a working screen.

Next: [Getting started](../getting-started.md) · [Material 3, in glass](../material3.md) ·
[The tab bar](../tab-bar.md) · [Limitations](../limitations.md)
