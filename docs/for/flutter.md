---
description: Liquid Glass for Flutter. GlassSurface refracts whatever Flutter paints behind it, live, every frame, on Impeller, with a shader measured against iOS 26 recordings.
---

# Liquid Glass for Flutter

`liquiglass` puts iOS 26's Liquid Glass in a Flutter app. `GlassSurface` refracts whatever Flutter
paints behind it, live, every frame: lists scrolling under it, images, video. Its shader is generated
from the Compose library's, whose material is measured against iOS recordings. It runs on Impeller,
Flutter's renderer on Android.

<p align="center"><img src="../assets/stacks/flutter.webp" width="300" alt="Neptune behind a glass card and a glass bar, drawn by the Flutter port"></p>

*Our capture: a Flutter app on a Pixel 7, Impeller on Vulkan. The pill in the bar is a plain shape; the port has no tab selector.
[Source and settings](https://github.com/shayann07/liquidglass/blob/main/review/atlas/stack-renders-2026-12-27/README.md).*

```bash
flutter pub add liquiglass
```

```dart
import 'package:liquiglass/liquiglass.dart';

Stack(children: [
  ListView(children: rows),
  Positioned(left: 24, right: 24, bottom: 24, height: 72,
    child: GlassSurface(radius: 36, dark: true, child: Row(children: icons))),
])
```

pub.dev reserves `liquidglass` because `liquid_glass` exists, so the package is `liquiglass`. Install it
with `flutter pub add liquiglass`. iOS is not a target: on iOS 26 the system's
own glass is the native choice.

Next: [the Flutter guide](../flutter.md) · [Limitations](../limitations.md)
