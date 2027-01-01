# LiquidGlass

Apple's Liquid Glass for Android, desktop and the web, written in Compose Multiplatform.

[![Maven Central](https://img.shields.io/maven-central/v/dev.shayxo.liquidglass/liquidglass?label=Maven%20Central)](https://central.sonatype.com/artifact/dev.shayxo.liquidglass/liquidglass)
[![CI](https://github.com/shayann07/liquidglass/actions/workflows/ci.yml/badge.svg)](https://github.com/shayann07/liquidglass/actions/workflows/ci.yml)
[![License](https://img.shields.io/badge/license-Apache--2.0-blue)](LICENSE)

<p align="center"><img src="docs/assets/pixel-planets.webp" width="340" alt="The sample app on a Pixel 7: the glass lens is dragged along the tab bar, a switch in a glass menu turns the app from dark to light, a swipe goes from Uranus to Neptune, and a glass sheet opens"></p>

<p align="center"><b><a href="https://liquidglass.shayxo.dev/demo/">Try it in your browser</a></b></p>

## Install

```kotlin
plugins {
    id("dev.shayxo.liquidglass") version "2.0.0"
}
```

> 2.0.0 is not published yet. Until it is, the version to install is 1.0.0 on every registry.

[Without the plugin](docs/getting-started.md) works too. An Android app needs [`compileSdk` 37.1](docs/getting-started.md#what-your-app-needs) and `minSdk` 24.
The refraction needs Android 13; older versions draw a plain light or dark surface instead.

## Make something glass

Wrap the app once, then put `glassEffect` on anything:

```kotlin
LiquidGlassTheme {
    Icon(
        Icons.Default.Edit, contentDescription = "Edit",
        Modifier.size(44.dp).glassEffect(Glass.Regular.interactive(), CircleShape),
    )
}
```

The names follow SwiftUI's. [Getting started](docs/getting-started.md) goes on from here.

## Next to an iPhone

iOS 27 above, this library below, both following the same finger.

<p align="center"><a href="review/atlas/ios-side-by-side-2026-12-31/compare.mp4"><img src="review/atlas/ios-side-by-side-2026-12-31/compare.webp" width="820" alt="iOS 27 above and LiquidGlass below: a tab bar's lens is dragged across four tabs, then a switch, a slider and a segmented control are held and moved"></a></p>

Close, but not identical. [What still differs](review/atlas/ios-side-by-side-2026-12-31/README.md), and [how the look was measured](docs/research/README.md).

## Your Material 3 app, in glass

Change the imports, keep your code. `./gradlew liquidGlassAdopt` does it for you.

<p align="center"><picture><source media="(prefers-color-scheme: dark)" srcset="docs/assets/material3-beside-dark.webp"><img src="docs/assets/material3-beside-light.webp" width="720" alt="The same screen twice: with Material 3's own components on the left, with the glass ones on the right"></picture></p>

```kotlin
import com.wexpa.liquidglass.material3.Scaffold        // was androidx.compose.material3.Scaffold
import com.wexpa.liquidglass.material3.TopAppBar
import com.wexpa.liquidglass.material3.Card
```

The components, on three screens of one app:

<p align="center"><picture><source media="(prefers-color-scheme: dark)" srcset="docs/assets/material3-all-dark.webp"><img src="docs/assets/material3-all-light.webp" width="820" alt="Three phone screens in glass: a trip with a top bar, segments, a switch, sliders, chips and buttons; a list with search, an open menu and a snackbar; and a bottom sheet with tabs and a calendar"></picture></p>

[All components](docs/material3.md), and [the tab bar](docs/tab-bar.md) with its search button.

## Soft to clear, one number

```kotlin
LiquidGlassTheme(clarity = 0.5f) { App() }   // 0f is regular, 1f is clear
```

<p align="center"><img src="docs/assets/clarity.webp" width="820" alt="The same card and tab bar over a planet, from regular glass on the left to clear glass on the right"></p>

[`clarity` for a single piece of glass, tints and touch](docs/getting-started.md)

## On every stack

<p align="center"><a href="review/atlas/stack-renders-2026-12-27/README.md"><img src="docs/assets/stacks.webp" width="820" alt="The same glass drawn by Compose, Android Views, Flutter, React Native, HTML, .NET, Qt Quick and Unity"></a></p>

| | Install | |
| :-- | :-- | :-- |
| HTML, or any web framework | `npm install @shayxo.dev/liquidglass` | [Guide](docs/web-component.md) |
| React Native (Android, web) | `npm install @shayxo.dev/liquidglass-react-native` | [Guide](docs/react-native.md) |
| Flutter (Android) | `flutter pub add liquiglass` | [Guide](docs/flutter.md) |
| .NET: MAUI, WPF, Avalonia, WinForms | `dotnet add package LiquidGlass` | [Guide](docs/native-dotnet.md) |
| Qt Quick, preview | from [`ports/qt`](ports/qt/README.md) | [Guide](docs/qt.md) |
| Unity, preview | from [`ports/unity`](ports/unity/README.md) | [Guide](docs/unity.md) |

<details>
<summary><b>What to expect on the web, on Qt and in Unity</b></summary>

On the web, only Chromium can bend the live page; Firefox and Safari get frosted glass. The Unity
port runs in the editor from Unity 2022.3 to 6000.7 and in Windows apps built with it; no phone, Mac or console has been tried yet.

Qt Quick and Unity are previews. One shader draws all of them but the HTML one, which is CSS and SVG by default.

</details>

[More clips](review/atlas/readme-clips-2026-12-28/README.md): search, melting buttons, menus, a card that gives.

## Good to know

- **No iOS target.** iOS 26 already draws this natively.
- **It costs GPU time.** A few pieces of glass on a screen are fine on a Pixel 7. A long list of glass
  cards is not always. The theme lowers its resolution on Android when frames run late.
  [Performance](docs/performance.md) has the numbers.
- **It follows the system settings** for reduced motion, reduced transparency and higher contrast, and works
  with a keyboard and in right-to-left layouts. [Accessibility](docs/accessibility.md)
- **Upgrading from 1.0:** most code stays as it is, but old glass presets are gone and the glass looks different. [Migrating](docs/migrating-to-2.md)

If you only want blur, look at [Haze](https://github.com/chrisbanes/haze). If you would rather build your own
components from a glass effect, [Backdrop](https://github.com/Kyant0/AndroidLiquidGlass) is very good.

## Run the samples

```sh
./gradlew :sample:installDebug    # Android
./gradlew :desktop:run            # desktop
```

## Contributing

I test on a Windows laptop, Android phones and rented Linux machines. If you have a Mac with Apple silicon, or a Linux PC with its own monitor, the [`needs-device`](https://github.com/shayann07/liquidglass/issues?q=is%3Aopen+label%3Aneeds-device)
issues take about ten minutes each and help a lot. For code, start with [CONTRIBUTING](CONTRIBUTING.md).
Questions are welcome in [Discussions](https://github.com/shayann07/liquidglass/discussions).

2.0.0 has work by [@itsaqeeldev](https://github.com/itsaqeeldev), [@lukesmith-eng](https://github.com/lukesmith-eng),
[@SumaibH](https://github.com/SumaibH) and [@anuragj757](https://github.com/anuragj757). [What each of them did](CHANGELOG.md#thanks). Thank you.

## License

[Apache 2.0](LICENSE). Not affiliated with Apple; no Apple code or assets are used. See [NOTICE](NOTICE).
