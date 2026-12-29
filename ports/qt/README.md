# LiquidGlass for Qt Quick

Liquid Glass for Qt Quick (Qt 6): the liquidglass production material, the same shader the Compose
library runs and measures against iOS recordings, as a `ShaderEffect`. `GlassSurface` refracts the item
behind it, live, every frame: a ListView scrolling under it, an image, video. Use it from QML in a C++
app or from Python (PySide6). iOS is not a target.

![The PySide6 example on Windows: a glass card, and a glass bar over a list](https://raw.githubusercontent.com/shayann07/liquidglass/main/review/atlas/qt-2026-12-28/example.webp)

*Our render: `examples/pyside` on Windows 11, Direct3D 11, taken with `grabWindow`. Details and limits in the
[evidence](https://github.com/shayann07/liquidglass/blob/main/review/atlas/qt-2026-12-28/README.md); CI draws the same page in
[software](https://github.com/shayann07/liquidglass/blob/main/review/atlas/qt-2026-10-20/README.md).*

## Use

Put the `LiquidGlass` folder (this directory's `LiquidGlass/`) on the QML import path, then:

```qml
import QtQuick
import LiquidGlass

Window {
    ListView { id: list; anchors.fill: parent; model: 40; delegate: Row { /* ... */ } }

    GlassSurface {
        backdrop: list              // what it refracts; keep the glass outside it
        x: 20; y: parent.height - 100; width: parent.width - 40; height: 72
        radius: 36
        dark: true
        Text { anchors.centerIn: parent; text: "On glass"; color: "white" }
    }
}
```

```python
engine = QQmlApplicationEngine()
engine.addImportPath("path/to/ports/qt")      # the folder that holds LiquidGlass/
engine.load("main.qml")
```

In C++, `engine.addImportPath(...)` the same way. `examples/cpp` is a whole program: its CMake file puts the module and its shaders into the executable.
It was built and drawn on Linux with Qt 6.8.3 and 6.12.1 and a software OpenGL; CI does not build it.

| `GlassSurface` | Default | |
| :-- | :-- | :-- |
| `backdrop` | none | the item the glass refracts |
| `backdropColor` | white | what the glass sees where the backdrop is transparent (the window's colour, usually) |
| `radius` | 20 | corner radius, logical pixels |
| `dark` | false | the dark material |
| `clarity` | 0 | how clear the glass is: 0 regular, 1 clear, -1 tinted |
| `tintAmount` | 50 | the older name of `clarity`, 0 to 100 |
| `light` | `Qt.point(0, -1)` | toward the light; straight overhead, as every measured resting iOS 27 rim is lit |
| `tint` | null | `[r, g, b, a]` in sRGB 0..1 replacing the tint |
| `materialize`, `reducedTransparency`, `increasedContrast` | 1, 0, 0 | 0 to 1 |
| `followsMovement` | false | re-map onto the backdrop every frame, for glass that moves inside an animated parent |

Children of `GlassSurface` are drawn on top of the glass and stay ordinary Qt Quick items.

## Regular, clear and everything between

`clarity` is one number for how clear the glass is: `0` is regular glass, the default, and `1` is clear glass, which leaves the page sharp behind it.
Any step between works, and below zero, down to `-1`, the glass gets more solid than regular, like the tinted end of the iOS slider.
Bind every piece to one property of your window to set the whole app at once.

```qml
GlassSurface { backdrop: list; clarity: window.glassClarity }   // or a number: clarity: 0.5
```

`tintAmount` (0 to 100) is the older name of the number: `tintAmount = 50 * (1 - clarity)`. A `clarity` other than `0` wins; at `0` `tintAmount` is read,
so leave it out when you use `clarity`.

## The shaders must be compiled with qsb

Qt Quick loads shaders as `.qsb` files. The repository's CI compiles them on Linux:

```bash
cd LiquidGlass/shaders
for s in liquidglass.vert liquidglass.frag; do
  pyside6-qsb --glsl "300 es,330" --hlsl 50 --msl 12 -o "$s.qsb" "$s"
done
```

(`pyside6-qsb` is in the `PySide6-Addons` package; `qsb` from a C++ Qt install takes the same arguments.) The compiled `.qsb` files for the current
shaders are in CI's `qt-proof` artifact.
CI renders the example with PySide6 6.12.1 and with 6.8.3, the oldest release checked.

### Windows

Run on a GPU on Windows 11 with Qt 6.12: Direct3D 11 (Qt Quick's default there), Direct3D 12, OpenGL and Vulkan all
pass the example's checks ([evidence](https://github.com/shayann07/liquidglass/blob/main/review/atlas/qt-windows-2026-12-22/README.md)).
Direct3D's compiler inlines every function call, so the material shader keeps its calls to the outline function to
nine; a change that adds more must be tried on Direct3D (the Unity check in CI compiles the same HLSL with `fxc`).

### macOS

The example's checks pass on macOS 26.7 (Intel, Radeon Pro 5300M) with Metal, Qt Quick's default there, on 28 December 2026. With
OpenGL (`QSG_RHI_BACKEND=opengl`) macOS gives a 2.1 context unless the app asks for more, and the glass does not draw. Ask for 4.1
core before the application object is made, as `examples/pyside/main.py` does:

```python
surface = QSurfaceFormat.defaultFormat()
surface.setVersion(4, 1)
surface.setProfile(QSurfaceFormat.OpenGLContextProfile.CoreProfile)
QSurfaceFormat.setDefaultFormat(surface)
```

## How it works

- **The shader is generated.** `tool/generate_shader.mjs` translates `ports/skia/shaders/material.sksl`,
  the export of the Compose library's material shader, into the Vulkan-style GLSL 440 Qt compiles, and
  writes `GlassEffect.qml` with one QML property per uniform. The translation is mechanical. `--check`
  fails when either drifts.
- **The backdrop is live.** A `ShaderEffectSource` renders the part of `backdrop` under the glass
  (plus two pixels for the outer contour) every frame it changes, and `GlassEffect` runs the material
  over it.
- **One part is approximated: the wide tone kernel.** Thirteen Gaussian taps of the same sigma, read
  from the backdrop's mipmaps so that no tap shows by itself. It sets the material's tone, never its detail.
- **The material's numbers are shared.** `LiquidGlass/material.js` ports the in-app material; a Node
  test checks it against the fixture the Flutter and Unity ports are checked against.

## Checks

```bash
node tool/generate_shader.mjs --check
node --test test/material.test.mjs
python examples/pyside/main.py --grab out    # after compiling the shaders: render, check pixels, save PNGs
```

CI runs all three on Linux (`qt` job): `--grab` renders the example offscreen under Xvfb on Mesa's
software OpenGL. It fails unless both shaders compile, the glass changes the pixels under it without
flattening them, the dark bar darkens the page, the light card stays light, and the glass follows the
list when it scrolls.

Apache-2.0. Not affiliated with Apple or The Qt Company.
