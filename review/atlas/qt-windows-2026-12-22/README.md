# Qt Quick on a GPU, Windows: first run (#75) — 22 December 2026

`ports/qt` had been rendered only in software (Mesa llvmpipe under Xvfb, in CI:
[October's evidence](../qt-2026-10-20/README.md)). This is its first run on a GPU.

![The PySide6 example on Windows: glass over the page, then scrolled, on OpenGL and on Vulkan](qt-windows.png)

*Our render: `ports/qt/examples/pyside/main.py --grab`, from the candidate with the shader fix described below. PySide6 and Qt 6.12.1,
Python 3.12, Windows 11 Home build 26300. Left and middle: OpenGL 4.6 on Intel UHD Graphics (driver 32.0.101.7095), at
rest and with the list scrolled. Right: the scrolled frame on Vulkan. The machine also has an NVIDIA GeForce RTX 3050
laptop GPU; which adapter Vulkan chose was not read. Window grabs saved by the example itself, scaled to 70 %.*

## Result by graphics backend

| Backend | Result |
| :-- | :-- |
| Direct3D 11 (Qt's default on Windows) | Runs. All nine checks of `--grab` pass: both shaders load, the card and the bar change the pixels under them without flattening them (mean difference 16.2 and 62.7 levels), the dark bar darkens the page, the light card stays light, the bar follows the scrolled page (26.8 levels). |
| Direct3D 12 | Runs, same nine checks. |
| OpenGL | Runs, same nine checks. |
| Vulkan | Runs, same nine checks. |

The scrolled frame agrees within 2 levels at every pixel across the four backends.

## What the run found

The first attempt crashed on both Direct3D backends before the first frame: a stack overflow (0xC00000FD) while the
fragment shader's HLSL was compiled, and `fxc` itself crashed when precompiling with `qsb -c`. The cause was in the
candidate's material shader, not in Qt: a block added for the light-appearance neck called the outline function
four more times, thirteen in all, and Direct3D's compiler inlines every call. CI's Unity check, which compiles the
same HLSL with `fxc`, failed the same way on the candidate and passes on `main`. The two places that need the
outline's one-pixel gradient now share one computation (nine calls, as before), after which Direct3D 11 and 12 run
the example and the Unity check passes.

## Limits

- One machine. The picture is a window grab at two scroll positions, not a recording; frame timing was not measured.
- The copies of the text visible under the glass are the port's thirteen-tap tone kernel and appear in the software
  render too; they are not a GPU fault.
- macOS (Metal) and Linux GPUs are still untested, and there is no C++ example yet.
