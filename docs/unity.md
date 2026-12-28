---
description: Liquid Glass for Unity, Built-in render pipeline and URP. The iOS-measured production material as a Unity shader with a GlassSurface component for quads and UI.
---

# Unity

`com.shayxo.liquidglass` is the liquidglass material as a Unity shader, for the Built-in render pipeline
(through a GrabPass) and URP (through the opaque texture), with a `GlassSurface` component that sets the
material from the glass's size on screen. It works on quads and on UI Images on Screen Space - Camera or
World Space canvases. iOS is not a target.

**Unity versions.** Run in the editor on Unity 6000.7 (URP 17.7), and it works back to 6000.3 LTS (URP 17.3) and
2022.3 LTS (URP 14), in Gamma and Linear projects, on Windows with an Intel UHD 630.

!!! note "Preview"
    No player build, phone or console has been tried yet. [What is verified](https://github.com/shayann07/liquidglass/tree/main/ports/unity#what-is-verified).
    Reports welcome.

![The generated shader on Direct3D 11 WARP: a light card and a dark bar over colour bands and a checker row](https://raw.githubusercontent.com/shayann07/liquidglass/main/review/atlas/unity-2026-10-20/unity-warp.png)

*Our render on D3D11 WARP, not a Unity capture.
[Evidence and limits](https://github.com/shayann07/liquidglass/blob/main/review/atlas/unity-2026-10-20/README.md).*

Package Manager → **Add package from git URL**:

```
https://github.com/shayann07/liquidglass.git?path=/ports/unity/com.shayxo.liquidglass
```

Then make a material with **LiquidGlass/Surface** (Built-in) or **LiquidGlass/Surface (URP)**, put it on
a quad or a UI Image, and add **LiquidGlass → Glass Surface**. The
[package README](https://github.com/shayann07/liquidglass/tree/main/ports/unity) has every option and
how it works.
