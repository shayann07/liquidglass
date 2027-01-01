# What each stack draws (27 December 2026)

The pictures beside the code on the [front page](https://liquidglass.shayxo.dev/). Each was drawn by that stack's own port and captured from
the running app. None is retouched; they are scaled down and compressed for the page.

| Stack | Picture | Captured from | Library |
| :-- | :-- | :-- | :-- |
| Jetpack Compose | [compose.webp](../../../docs/assets/stacks/compose.webp) | the sample app in the light theme, drawn on the desktop by `PlanetsCapture.kt`, drawn again on 1 January 2027 | 1f1885ad |
| Material 3 | [material3.webp](../../../docs/assets/stacks/material3.webp) | the sample app, Pixel 7, Android 17, `screencap`, status bar cropped, a sheet open, taken anew on 1 January 2027 | 1f1885ad |
| Android Views | [views.webp](../../../docs/assets/stacks/views.webp) | [an XML layout](views/activity_xml_interop.xml), Pixel 7, Android 17, release build, `screencap` | 3ad2f856 and the scene |
| .NET | [dotnet.webp](../../../docs/assets/stacks/dotnet.webp) | [a WPF window](dotnet/Program.cs), Windows 11, .NET SDK 10.0.405, SkiaSharp 4.153.1, `PrintWindow` | 3ad2f856 |
| Qt Quick | [qt.webp](../../../docs/assets/stacks/qt.webp) | [a QML scene](qt/scene.qml), Windows 11, Qt 6.12.1, Direct3D 11, `grabWindow`, drawn anew on 28 December with the planet from [its web picture](../../../docs/assets/planets/uranus-dark.webp) | 1f251a78 |
| Flutter | [flutter.webp](../../../docs/assets/stacks/flutter.webp) | [a Flutter app](flutter/main.dart), Pixel 7, Android 17, Flutter 3.50.4, Impeller on Vulkan, release build, `screencap` | 3ad2f856 |
| React Native | [react-native.webp](../../../docs/assets/stacks/react-native.webp) | [a React Native app](react-native), Pixel 7, Android 17, release build, `screencap` | 3ad2f856 |
| HTML, React | [web.webp](../../../docs/assets/stacks/web.webp), used in the guides; the front page runs the element itself | the front page's HTML card in Chromium's headless shell, 2 device pixels per CSS pixel | 23afb55d |

Unity's picture came a day later, from its editor: [28 December](../unity-2026-12-28/README.md).

## What is not glass in them

- Android Views, Flutter and Qt have no tab selector. The grey pill in the Views and Flutter pictures is a plain shape; in Qt the selected tab has only the
  accent colour.
- .NET: the pill is the port's selector at rest. The selected icon and label are WPF elements in the accent colour, not the
  selector's ink pass.
- Views: the card uses the tab bar's material. The regular one stays bright orange over this planet and its second line is hard to read.
- React Native: the bar and its selector come from the package's painter; the selector's resting place comes from `bakeNavigation` in `ports/skia`,
  because the package has no motion of its own.
- Flutter: `tintAmount: 62` (default 50) on both pieces, for the same reason as in Qt.
- Qt: the bar has `tintAmount: 80` (default 50), because its labels stand on the lit side.

## Seen while making them

- .NET: enlarged, the bar's glass shows faint repeats of the page under it. Traced on 30 December: the rim's fold, measured on iOS 27, mirrors the page in the
  outer 12 px or so of the bar, 1.5 levels strong. The Compose bar has it too.
- Flutter, and Qt until its new picture: enlarged, faint steps beside the planet's edge under the card. Possibly the ports' thirteen-tap kernel.

The planets are this project's own shader renders. The scenes' sources are beside this page.
