---
description: Liquid Glass for Jetpack Compose and Compose Multiplatform, with ports to React Native, Flutter, .NET, Qt, Unity and the web. Start here.
template: home.html
hide:
  - navigation
  - toc
description: LiquidGlass documentation. Apple's Liquid Glass look for Android, desktop and the web in Compose Multiplatform, with ports for HTML, React Native, Flutter and .NET.
---

# LiquidGlass

Apple's Liquid Glass for Android, desktop and the web, written in Compose Multiplatform, with ports for plain
HTML, React Native, Flutter and .NET. [Try the live demo](demo.md).

<p align="center" class="lg-github"><img src="assets/pixel-planets.webp" width="320" alt="The sample app on a Pixel 7: the glass lens is dragged along the tab bar, a switch in a glass menu turns the app from dark to light, a swipe goes from Uranus to Neptune, and a glass sheet opens"></p>

## Start here

| You use | Read |
| :-- | :-- |
| Jetpack Compose or Compose Multiplatform | [Getting started](getting-started.md), then [Android and Compose](for/android.md) |
| Material 3 | [Material 3, in glass](material3.md) |
| Plain HTML, React, Vue or Svelte | [Liquid Glass for the web](for/web.md) |
| React Native | [Liquid Glass for React Native](for/react-native.md) |
| Flutter | [Liquid Glass for Flutter](for/flutter.md) |
| MAUI, WPF, Avalonia or WinForms | [Liquid Glass for .NET](for/dotnet.md) |
| Qt Quick or Unity (previews) | [Qt](qt.md), [Unity](unity.md) |

Not sure it fits your app? [Limitations](limitations.md) lists what it cannot do, and [Performance](performance.md)
says what it costs.

## Guides

| | |
| :-- | :-- |
| [Tab bar](tab-bar.md) | The bar, its lens and its search button. |
| [Shapes](shapes.md) | Rounded corners, capsules and your own paths. |
| [Interaction](interaction.md) | Presses, pulls, and glass that melts together. |
| [Custom controls](generic-interaction.md) | Giving your own control the same press. |
| [Scroll edge and collapsing bar](guides/collapsing-bar.md) | Lists that run under a bar. |
| [Adaptation](adaptation.md) | Light and dark, legibility and shadows. |
| [Accessibility](accessibility.md) | Reduced motion, reduced transparency and higher contrast. |
| [Migrating to 2.0](migrating-to-2.md) | What looks different after the update. |
| [API reference](api-reference.md) | Every public symbol, with signatures. |

## How it works

A thin rim bends the sharp picture behind the glass inwards; the flat middle blurs and tints it. The order matters:
blur the picture first and there is nothing left at the edge to bend. [How it works](how-it-works.md) explains the
model, and [the research](research/README.md) shows where each number comes from.

Development: [status, with pictures](development-status.md) · [roadmap](roadmap.md) · [other UI stacks](porting.md) ·
[publishing](publishing.md)
