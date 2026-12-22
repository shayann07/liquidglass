# Qt Quick on a GPU, Windows: first run (#75) — 22 December 2026

`ports/qt` had been rendered only in software (Mesa llvmpipe under Xvfb, in CI:
[October's evidence](../qt-2026-10-20/README.md)). This is its first run on a GPU.

![The PySide6 example on Windows: glass over the page, then scrolled, on OpenGL and on Vulkan](qt-windows.png)

*Our render: `ports/qt/examples/pyside/main.py --grab`, from the commit that adds this page. PySide6 and Qt 6.12.1,
Python 3.12, Windows 11 Home build 26300. Left and middle: OpenGL 4.6 on Intel UHD Graphics (driver 32.0.101.7095), at
rest and with the list scrolled. Right: the scrolled frame on Vulkan. The machine also has an NVIDIA GeForce RTX 3050
laptop GPU; which adapter Vulkan chose was not read. Window grabs saved by the example itself, scaled to 70 %.*

## Result by graphics backend

| Backend | Result |
| :-- | :-- |
| OpenGL | Runs. All nine checks of `--grab` pass: both shaders load, the card and the bar change the pixels under them without flattening them (mean difference 16.2 and 62.7 levels), the dark bar darkens the page, the light card stays light, the bar follows the scrolled page (26.8 levels). |
| Vulkan | Runs, same nine checks, within 2 levels of the OpenGL frame at every pixel. |
| Direct3D 11 (Qt's default on Windows) | Crashes before the first frame: the process exits with a stack overflow (0xC00000FD) while the fragment shader's HLSL is compiled. |
| Direct3D 12 | Crashes the same way. |

Precompiling the HLSL with `qsb -c` does not help: `fxc` itself (Windows SDK 10.0.26100, `ps_5_0`) crashes on the
fragment shader as `qsb` translates it. `qsb -O` was not tried to effect: it needs `spirv-opt`, which is not on this
machine.

## What changed

- The PySide example asks for OpenGL on Windows unless `QSG_RHI_BACKEND` is set, so `python main.py` now opens and
  passes its checks there with no settings. Before, it crashed.
- `ports/qt/README.md` says so and gives the one line a C++ app needs.

## Limits

- One machine. The picture is a window grab at two scroll positions, not a recording; frame timing was not measured.
- The copies of the text visible under the glass are the port's thirteen-tap tone kernel and appear in the software
  render too; they are not a GPU fault.
- Direct3D stays broken. A fix needs either a smaller translated shader or a different HLSL route; macOS (Metal) and
  Linux GPUs are still untested, and there is no C++ example yet.
