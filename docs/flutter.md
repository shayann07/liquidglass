---
description: "liquiglass, Liquid Glass for Flutter: GlassSurface refracts the live backdrop on Impeller with the shader measured against iOS recordings."
---

# Flutter

[`liquiglass`](https://pub.dev/packages/liquiglass), liquidglass for Flutter, puts the Compose library's material over the **live** backdrop.
`GlassSurface` refracts whatever Flutter paints behind it, every frame: lists scrolling under it,
images, video. No snapshot is involved. It runs on Impeller, Flutter's renderer on Android. iOS is
not a target; on iOS 26 the system's own glass is the native choice.

<p align="center"><img src="assets/stacks/flutter.webp" width="300" alt="Neptune behind a glass card and a glass bar, drawn by the Flutter port"></p>

*Our capture: a Flutter app on a Pixel 7, Android 17, Impeller on Vulkan. The pill in the bar is a plain shape; the port has no tab selector.
[Source and settings](https://github.com/shayann07/liquidglass/blob/main/review/atlas/stack-renders-2026-12-27/README.md).*

```bash
flutter pub add liquiglass
```

**Versions.** Flutter 3.50, run on a Pixel 7 and a realme RMX3939. The oldest the package accepts is 3.35, where its tests pass; it was not run on a phone there.

!!! note "The name"
    pub.dev refuses `liquidglass` as too close to the existing `liquid_glass`, so the Flutter package
    is `liquiglass` ([pub.dev/packages/liquiglass](https://pub.dev/packages/liquiglass)). It follows
    the library's version (a `-SNAPSHOT` version on `main` is spelt `-dev`); to try `main`, depend on it by
    path: `liquiglass: {path: ../path/to/liquidglass/ports/flutter}`.

```dart
import 'package:liquiglass/liquiglass.dart';

Stack(children: [
  ListView(children: rows),
  Positioned(
    left: 24, right: 24, bottom: 24, height: 72,
    child: GlassSurface(radius: 36, dark: true, child: Row(children: icons)),
  ),
])
```

`GlassSurface` takes the material's options:

- `radius`;
- `dark`, `clarity` and `tint`;
- `light` (`Offset(0, -1)` is iOS 27's overhead light);
- `materialize`;
- `reducedTransparency` and `increasedContrast`.

Call `LiquidGlass.ensureInitialized()` in `main` so the shader is ready for the first frame. Where
Impeller is unavailable, glass draws a frosted stand-in. The
[package README](https://github.com/shayann07/liquidglass/blob/main/ports/flutter/README.md) has
every option.

## Regular, clear and everything between

`clarity` is one number for how clear the glass is: `0` is regular glass, the default, and `1` is clear glass, which leaves the page sharp behind it.
Any step between works, and below zero, down to `-1`, the glass gets more solid than regular, like the tinted end of the iOS slider.
Pass the same value to every piece, from your app's state, to set the whole app at once.

```dart
GlassSurface(clarity: 0.5, child: Row(children: icons))   // 0 is regular, 1 is clear
```

`tintAmount` (0 to 100) is the older name of the number: `tintAmount = 50 * (1 - clarity)`. It keeps working; a `clarity` that is given wins.

## How it works

The shader is generated, not rewritten. `tool/generate_shader.mjs` translates the material shader's
SkSL export (`ports/skia/shaders/material.sksl`) into the GLSL Flutter compiles. The translation
changes the types, the two texture reads and the entry point; `--check` fails when the copy drifts.
Each `GlassSurface` paints a backdrop filter whose filter is `ImageFilter.shader` running that
shader over the live backdrop.

One part is approximated. Compose and the CanvasKit port read the wide tone kernel from a
quarter-scale, Gaussian-blurred copy of the backdrop. A backdrop filter has a single input, so
Flutter uses 24 taps of a Gaussian with the same sigma instead, turned from pixel to pixel so that
they leave a fine grain, not ghosts. It sets the material's tone, never its detail.

## How it is checked

`flutter test` checks three things:

- the generated shader compiles with Flutter's shader compiler and loads;
- the Dart material's uniforms equal the CanvasKit port's for three surfaces, to 1e-6;
- the widget lays out and paints where shader filters are unavailable.

CI runs this on Linux. The example app runs on the Android 17 emulator on Impeller's OpenGL ES
backend, and on a Pixel 7 on Impeller's Vulkan backend, which most phones use. See the
[evidence](https://github.com/shayann07/liquidglass/blob/main/review/atlas/flutter-2026-10-19/README.md).

## Limits

- Rounded rectangles only. There is no lens or navigation bar yet, and no touch response.
- The wide tone kernel is approximated (above).
- Impeller only, checked on one phone (Pixel 7, Vulkan) and the emulator (OpenGL ES). On a budget
  tablet (Unisoc T606, Mali-G57) the example scrolled at 14-17 frames a second with its two glass
  surfaces and 58.5 without them; on a Pixel 7 it kept the display's 90 Hz with them
  ([measurement](https://github.com/shayann07/liquidglass/blob/main/review/atlas/flutter-frame-timing-2026-12-22/README.md)).
