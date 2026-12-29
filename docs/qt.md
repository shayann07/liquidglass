---
description: Liquid Glass for Qt Quick (Qt 6, QML, C++ and PySide6). GlassSurface refracts the item behind it live, with the shader generated from the iOS-measured production material.
---

# Qt Quick

`GlassSurface` brings the liquidglass material to Qt Quick (Qt 6) as a `ShaderEffect`. It refracts the
item behind it, live, every frame: a `ListView` scrolling under it, an image, video. Use it from QML in
a C++ app or from Python with PySide6. iOS is not a target.

<p align="center"><img src="assets/stacks/qt.webp" width="760" alt="Uranus behind a glass card and a glass bar in a Qt Quick window"></p>

*Our capture: a QML scene on Windows 11, Direct3D 11. [Source and settings](https://github.com/shayann07/liquidglass/blob/main/review/atlas/stack-renders-2026-12-27/README.md). The CI render of the PySide6 example and its limits:
[evidence](https://github.com/shayann07/liquidglass/blob/main/review/atlas/qt-2026-10-20/README.md), and [on a graphics card](https://github.com/shayann07/liquidglass/blob/main/review/atlas/qt-2026-12-28/README.md).*

The first GPU run, on Windows 11 on Direct3D 11 and 12, OpenGL and Vulkan, is
[recorded here](https://github.com/shayann07/liquidglass/blob/main/review/atlas/qt-windows-2026-12-22/README.md).

```qml
import LiquidGlass

GlassSurface {
    backdrop: list              // the item it refracts; keep the glass outside it
    radius: 36
    dark: true
    Text { anchors.centerIn: parent; text: "On glass"; color: "white" }
}
```

## Regular, clear and everything between

`clarity` is one number for how clear the glass is: `0` is regular glass, the default, and `1` is clear glass, which leaves the page sharp behind it.
Any step between works, and below zero, down to `-1`, the glass gets more solid than regular, like the tinted end of the iOS slider.
Bind every piece to one property of your window to set the whole app at once.

```qml
GlassSurface { backdrop: list; clarity: window.glassClarity }   // or a number: clarity: 0.5
```

`tintAmount` (0 to 100) is the older name of the number: `tintAmount = 50 * (1 - clarity)`. A `clarity` other than `0` wins; at `0` `tintAmount` is read,
so leave it out when you use `clarity`.

## Setting it up

Put `ports/qt` on the QML import path (`engine.addImportPath(...)`), and compile the two shaders with
`qsb` (or `pyside6-qsb`) first. The
[package README](https://github.com/shayann07/liquidglass/blob/main/ports/qt/README.md) has the
command, every property and how it works.

**How it is checked.** The shaders are generated from the production SkSL (`--check` in CI), the
material's numbers equal the CanvasKit port's, and CI compiles the shaders with `qsb` on Linux and renders
the example offscreen, checking that the glass changes the pixels under it the way glass does and follows
the list as it scrolls. CI runs Qt 6.12 and 6.8, the oldest it works on. It has
also run on graphics cards on Windows, Linux and an Intel Mac. Not checked: Qt 5, phones.
