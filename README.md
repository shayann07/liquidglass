# LiquidGlass

Apple's Liquid Glass for Android, desktop and the web, written in Compose Multiplatform.
There are ports for plain HTML, React Native, Flutter and .NET too.

[![Maven Central](https://img.shields.io/maven-central/v/dev.shayxo.liquidglass/liquidglass?label=Maven%20Central)](https://central.sonatype.com/artifact/dev.shayxo.liquidglass/liquidglass)
[![CI](https://github.com/shayann07/liquidglass/actions/workflows/ci.yml/badge.svg)](https://github.com/shayann07/liquidglass/actions/workflows/ci.yml)
[![License](https://img.shields.io/badge/license-Apache--2.0-blue)](LICENSE)

<p align="center">
  <img src="docs/assets/pixel-planets.webp" width="360" alt="The sample app on a Pixel 7: a finger drags the glass lens along the tab bar, swipes from Uranus to Neptune and opens a glass sheet">
</p>
<p align="center">The sample app on a Pixel 7. <b><a href="https://liquidglass.shayxo.dev/demo/">Try it in your browser</a></b></p>

The glass bends, blurs and tints whatever is behind it: a list, a photo, your own drawing. Press it
and it gives a little. Hold the tab bar's selection and it lifts into a lens you can drag. The look and
the motion are fitted to screen recordings of iOS 26 and 27, so it should feel familiar if you have used
a recent iPhone.

## Install

```kotlin
plugins {
    id("dev.shayxo.liquidglass") version "2.0.0"
}
```

> 2.0.0 is not published yet. Until it is, the version to install is 1.0.0 on every registry.

The plugin adds the dependency for you; [without it](docs/getting-started.md) works too. An Android app needs
[`compileSdk` 37.1](docs/getting-started.md#what-your-app-needs) and `minSdk` 24. The refraction needs Android 13; older versions draw a plain light or dark
surface instead.

## Use it

Wrap the app once, then make anything glass:

```kotlin
LiquidGlassTheme {
    Icon(
        Icons.Default.Edit, contentDescription = "Edit",
        Modifier.size(44.dp).glassEffect(Glass.Regular.interactive(), CircleShape),
    )
}
```

The names follow SwiftUI's: `glassEffect`, `Glass.Regular`, `Glass.Clear`, and
`GlassEffectContainer` for pieces that melt together when they come close.

The tab bar:

```kotlin
GlassTabBar(itemCount = 3, selectedIndex = selected, onSelected = { selected = it }) { index, isSelected ->
    Tab(index, tint = if (isSelected) Accent else Ink)
}
```

If your app uses Material 3, the plugin adds the glass versions of its components too. Change the imports and
your screens keep their code (`./gradlew liquidGlassAdopt` does it for you):

```kotlin
import com.wexpa.liquidglass.material3.Scaffold        // was androidx.compose.material3.Scaffold
import com.wexpa.liquidglass.material3.NavigationBar
import com.wexpa.liquidglass.material3.NavigationBarItem
```

<p align="center">
  <img src="docs/assets/planets-neptune-held.jpg" width="240" alt="Neptune, with the tab bar's selection held and lifted into a lens">
  <img src="docs/assets/planets-sheet-dark.jpg" width="240" alt="A glass sheet with a segmented control over Saturn">
  <img src="docs/assets/planets-moons-light.jpg" width="240" alt="A list of moons with glass filter chips, in the light theme">
</p>

[Getting started](docs/getting-started.md) goes through this step by step.
[Material 3](docs/material3.md) lists the components, and [Tab bar](docs/tab-bar.md) covers the bar
and its search button.

## How close is it?

iOS is on top, this library below, both following the same finger:

<p align="center">
  <img src="review/atlas/ios-side-by-side-2026-10-20/held-drag.gif" width="640" alt="iOS 27 above and LiquidGlass below: the tab bar's lens dragged from Keypad to Calls and back">
</p>

Close, but not identical. [What still differs](review/atlas/reference-replay-2026-10-13/README.md#remaining-differences)
is written down, and so is [how it was measured](docs/research/README.md). The clip is from version
1.0; the lens has been reworked since.

## Other stacks

They all draw with the same shader.

| | Install | |
| :-- | :-- | :-- |
| HTML, or any web framework | `npm install @shayxo.dev/liquidglass` | [Guide](docs/web-component.md) |
| React Native (Android, web) | `npm install @shayxo.dev/liquidglass-react-native` | [Guide](docs/react-native.md) |
| Flutter (Android) | `flutter pub add liquiglass` | [Guide](docs/flutter.md) |
| .NET: MAUI, WPF, Avalonia, WinForms | `dotnet add package LiquidGlass` | [Guide](docs/native-dotnet.md) |
| Qt Quick, preview | from [`ports/qt`](ports/qt/README.md) | [Guide](docs/qt.md) |
| Unity, preview | from [`ports/unity`](ports/unity/README.md) | [Guide](docs/unity.md) |

On the web, only Chromium can bend the live page; Firefox and Safari get frosted glass. The Unity
port has not been run inside the Unity editor yet.

## Good to know

- **No iOS target.** iOS 26 already draws this natively.
- **It costs GPU time.** A few pieces of glass on a screen are fine on a Pixel 7. A long list of glass
  cards is not always. The theme lowers its resolution on Android when frames run late.
  [Performance](docs/performance.md) has the numbers.
- **It follows the system settings** for reduced motion, reduced transparency and higher contrast, and works
  with a keyboard and in right-to-left layouts. [Accessibility](docs/accessibility.md)
- **Upgrading from 1.0** needs no code changes, but the glass looks different. [Migrating](docs/migrating-to-2.md)

If you only want blur, look at [Haze](https://github.com/chrisbanes/haze). If you would rather build your own
components from a glass effect, [Backdrop](https://github.com/Kyant0/AndroidLiquidGlass) is very good.

## Run the samples

```sh
./gradlew :sample:installDebug    # Android
./gradlew :desktop:run            # desktop
```

## Contributing

I test on a Windows laptop and Android phones. If you have a Mac, or a Linux desktop with a real GPU, the [`needs-device`](https://github.com/shayann07/liquidglass/issues?q=is%3Aopen+label%3Aneeds-device)
issues take about ten minutes each and help a lot. For code, start with [CONTRIBUTING](CONTRIBUTING.md).
Questions are welcome in [Discussions](https://github.com/shayann07/liquidglass/discussions).

## License

[Apache 2.0](LICENSE). Not affiliated with Apple; no Apple code or assets are used. See [NOTICE](NOTICE).
