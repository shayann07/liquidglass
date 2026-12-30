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

## What it looks like

<table align="center">
  <tr>
    <td align="center" valign="top"><a href="review/atlas/readme-clips-2026-12-28/clip-swipe.mp4"><img src="review/atlas/readme-clips-2026-12-28/clip-swipe.webp" width="250" alt="Swiping between Saturn, Uranus and Neptune under a glass card and a glass tab bar"></a><br>The page moves, the glass bends it live</td>
    <td align="center" valign="top"><a href="review/atlas/readme-clips-2026-12-28/clip-sheet.mp4"><img src="review/atlas/readme-clips-2026-12-28/clip-sheet.webp" width="250" alt="A glass sheet opens over Jupiter, its slider zooms the planet, and a flick closes it"></a><br>A sheet, tabs, a slider and a button</td>
    <td align="center" valign="top"><a href="review/atlas/readme-clips-2026-12-28/clip-ink.mp4"><img src="review/atlas/readme-clips-2026-12-28/clip-ink.webp" width="250" alt="A page scrolled from its dark to its light half under the tab bar"></a><br>Icons and text stay readable over any page</td>
  </tr>
  <tr>
    <td align="center" valign="top"><a href="review/atlas/readme-clips-2026-12-28/clip-melt.mp4"><img src="review/atlas/readme-clips-2026-12-28/clip-melt.webp" width="250" alt="Two round glass buttons over Saturn melt into one and part again"></a><br>Pieces that come close melt together</td>
    <td align="center" valign="top"><a href="review/atlas/readme-clips-2026-12-28/clip-pull.mp4"><img src="review/atlas/readme-clips-2026-12-28/clip-pull.webp" width="250" alt="A glass card over Saturn stretches after a finger and springs back"></a><br>Pull a card and it gives</td>
    <td align="center" valign="top"><a href="review/atlas/readme-clips-2026-12-28/clip-theme.mp4"><img src="review/atlas/readme-clips-2026-12-28/clip-theme.webp" width="250" alt="A glass switch in a glass menu changes the app from dark to light and back"></a><br>Dark and light, in one frame</td>
  </tr>
  <tr>
    <td align="center" valign="top"><a href="review/atlas/readme-clips-2026-12-28/clip-lens.mp4"><img src="review/atlas/readme-clips-2026-12-28/clip-lens.webp" width="250" alt="The tab bar's selection lifts into a lens that follows a finger"></a><br>Hold a tab and drag the lens</td>
    <td align="center" valign="top"><a href="review/atlas/readme-clips-2026-12-28/clip-search.mp4"><img src="review/atlas/readme-clips-2026-12-28/clip-search.webp" width="250" alt="The search button beside the tab bar opens into a field and closes again"></a><br>Search grows out of the tab bar</td>
    <td align="center" valign="top"><a href="review/atlas/readme-clips-2026-12-28/clip-menu.mp4"><img src="review/atlas/readme-clips-2026-12-28/clip-menu.webp" width="250" alt="A glass menu opens from its button and closes"></a><br>A menu opens from its button</td>
  </tr>
</table>

The grey circle is the finger. All nine are the sample app, rendered by its own code ([how](review/atlas/readme-clips-2026-12-28/README.md)); click one for the full video.

<p align="center">
  <a href="review/atlas/readme-clips-2026-12-28/menu-before-now.mp4"><img src="review/atlas/readme-clips-2026-12-28/menu-before-now.webp" width="720" alt="A glass menu before and now: before, it is there in one frame; now it grows out of its button as a drop and shrinks away"></a>
  <br>A menu before and now: it grows out of its button and shrinks away, as iOS 27's does. First at normal speed, then six times slower.
</p>

## Install

```kotlin
plugins {
    id("dev.shayxo.liquidglass") version "2.0.0"
}
```

> 2.0.0 is not published yet. Until it is, the version to install is 1.0.0 on every registry.

The plugin adds the dependency for you; [without it](docs/getting-started.md) works too. For 2.0 an Android app needs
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

### Regular, clear and everything between

There are two kinds of glass, as on iOS. **Regular** softens the page and keeps text on it easy to read. **Clear** leaves the
page sharp behind it, for photos, video and maps. iOS 27 has a slider from one to the other in its settings, and so do you:

| Write | You get |
| :-- | :-- |
| `Glass.Regular` | regular glass, the default |
| `Glass.Regular.clarity(0.5f)` | any step between, here halfway |
| `Glass.Clear` | clear glass, the same as `clarity(1f)` |
| `.tint(color)` | that glass in a colour |
| `.interactive()` | that glass answers a finger |

<table align="center">
  <tr>
    <td align="center"><picture><source media="(prefers-color-scheme: light)" srcset="docs/assets/clarity-regular-light.webp"><img src="docs/assets/clarity-regular-dark.webp" width="250" alt="Glass buttons, chips, a card with a switch, a slider and segments, and a menu over Jupiter in regular glass: the planet is soft behind the card"></picture><br><code>Glass.Regular</code></td>
    <td align="center"><picture><source media="(prefers-color-scheme: light)" srcset="docs/assets/clarity-half-light.webp"><img src="docs/assets/clarity-half-dark.webp" width="250" alt="The same halfway: the bands of the planet begin to show in the card"></picture><br><code>clarity(0.5f)</code></td>
    <td align="center"><picture><source media="(prefers-color-scheme: light)" srcset="docs/assets/clarity-clear-light.webp"><img src="docs/assets/clarity-clear-dark.webp" width="250" alt="The same in clear glass: every line of the planet is sharp behind the card, and the menu stays soft"></picture><br><code>Glass.Clear</code></td>
  </tr>
</table>

One line sets it for the whole app: every bar, button, card, menu and sheet follows, and a piece with a `clarity` of its own keeps it.
Menus and sheets stay soft at every step, as iOS's do, and let more of the page's light through.

```kotlin
LiquidGlassTheme(clarity = 0.5f) {   // 0f is regular, 1f is clear
    App()
}
```

It is a plain number, so you can put it on a slider of your own or animate it. Below zero, down to `-1f`, the glass gets more solid
than regular, like the tinted end of the iOS slider. You never choose a kind of glass for a component: a tab bar, a sheet or a
switch knows what it is drawn as.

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

The same screens on a desktop:

<p align="center">
  <img src="docs/assets/planets-wide.jpg" width="800" alt="The sample in a wide window: Jupiter fills the right half, with a glass card on the left and the tab bar below">
</p>

[Getting started](docs/getting-started.md) goes through this step by step.
[Material 3](docs/material3.md) lists the components, and [Tab bar](docs/tab-bar.md) covers the bar
and its search button.

## How close is it?

iOS 27 is on top, this library below, both following the same finger:

<p align="center">
  <img src="review/atlas/ios-side-by-side-2026-12-27/drag-and-taps-dark.webp" width="640" alt="iOS 27 above and LiquidGlass below: the tab bar's lens is dragged slowly across four tabs and let go, then three taps move the selection">
</p>

Close, but not identical. [How this clip was made, and what still differs in it](review/atlas/ios-side-by-side-2026-12-27/README.md)
is written down, and so is [how the look was measured](docs/research/README.md).

## On every stack

One shader draws all of these but the HTML one, which is CSS and SVG by default. Each picture is that stack's own output ([how each was made](review/atlas/stack-renders-2026-12-27/README.md)) and leads to its guide.

<table align="center">
  <tr>
    <td align="center"><a href="docs/getting-started.md"><img src="docs/assets/stacks/compose.webp" width="130" alt="Uranus in the Compose sample, with a glass card and tab bar"></a><br><a href="docs/getting-started.md">Compose</a></td>
    <td align="center"><a href="docs/material3.md"><img src="docs/assets/stacks/material3.webp" width="130" alt="A glass Material 3 sheet with a segmented control and a slider over Jupiter"></a><br><a href="docs/material3.md">Material 3</a></td>
    <td align="center"><a href="docs/api-reference.md#liquidglassview--viewglassbackground-android"><img src="docs/assets/stacks/views.webp" width="130" alt="Mars in an Android Views layout, with a glass card and tab bar"></a><br><a href="docs/api-reference.md#liquidglassview--viewglassbackground-android">Android Views</a></td>
    <td align="center"><a href="docs/flutter.md"><img src="docs/assets/stacks/flutter.webp" width="130" alt="Neptune in the Flutter port, with a glass card and tab bar"></a><br><a href="docs/flutter.md">Flutter</a></td>
    <td align="center"><a href="docs/react-native.md"><img src="docs/assets/stacks/react-native.webp" width="130" alt="Saturn in the React Native port, with a glass card and tab bar"></a><br><a href="docs/react-native.md">React Native</a></td>
  </tr>
</table>
<table align="center">
  <tr>
    <td align="center"><a href="docs/web-component.md"><img src="docs/assets/stacks/web.webp" width="190" alt="Mars in a web page, with two glass buttons made from the custom element"></a><br><a href="docs/web-component.md">HTML</a></td>
    <td align="center"><a href="docs/native-dotnet.md"><img src="docs/assets/stacks/dotnet.webp" width="190" alt="Earth in a .NET window, with a glass card and tab bar"></a><br><a href="docs/native-dotnet.md">.NET</a></td>
    <td align="center"><a href="docs/qt.md"><img src="docs/assets/stacks/qt.webp" width="190" alt="Uranus in a Qt Quick window, with a glass card and tab bar"></a><br><a href="docs/qt.md">Qt Quick, preview</a></td>
    <td align="center"><a href="docs/unity.md"><img src="docs/assets/stacks/unity.webp" width="190" alt="Jupiter in Unity, with a glass card and tab bar"></a><br><a href="docs/unity.md">Unity, preview</a></td>
  </tr>
</table>

| | Install | |
| :-- | :-- | :-- |
| HTML, or any web framework | `npm install @shayxo.dev/liquidglass` | [Guide](docs/web-component.md) |
| React Native (Android, web) | `npm install @shayxo.dev/liquidglass-react-native` | [Guide](docs/react-native.md) |
| Flutter (Android) | `flutter pub add liquiglass` | [Guide](docs/flutter.md) |
| .NET: MAUI, WPF, Avalonia, WinForms | `dotnet add package LiquidGlass` | [Guide](docs/native-dotnet.md) |
| Qt Quick, preview | from [`ports/qt`](ports/qt/README.md) | [Guide](docs/qt.md) |
| Unity, preview | from [`ports/unity`](ports/unity/README.md) | [Guide](docs/unity.md) |

On the web, only Chromium can bend the live page; Firefox and Safari get frosted glass. The Unity
port runs in the editor from Unity 2022.3 to 6000.7 and in Windows apps built with it; no phone, Mac or console has been tried yet.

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
