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
    Built Windows apps draw it too, from Unity 6000.7. No phone, Mac or console has been tried yet. [What is verified](https://github.com/shayann07/liquidglass/tree/main/ports/unity#what-is-verified).
    Reports welcome.

![A Windows app built with Unity: a dark glass card and a tab bar over Jupiter](https://raw.githubusercontent.com/shayann07/liquidglass/main/review/atlas/unity-2026-12-28/player-urp.webp)

*A release build for Windows: Unity 6000.7, URP, Direct3D 11. How the window was captured was not noted.
[Evidence and limits](https://github.com/shayann07/liquidglass/blob/main/review/atlas/unity-2026-12-28/README.md).*

Package Manager → **Add package from git URL**:

```
https://github.com/shayann07/liquidglass.git?path=/ports/unity/com.shayxo.liquidglass
```

Then make a material with **LiquidGlass/Surface** (Built-in) or **LiquidGlass/Surface (URP)**, put it on
a quad or a UI Image, and add **LiquidGlass → Glass Surface**. The
[package README](https://github.com/shayann07/liquidglass/tree/main/ports/unity) has every option and
how it works.

## Regular, clear and everything between

`clarity` is one number for how clear the glass is: `0` is regular glass, the default, and `1` is clear glass, which leaves the page sharp behind it.
Any step between works, and below zero, down to `-1`, the glass gets more solid than regular, like the tinted end of the iOS slider.
Set it in the inspector, in a prefab that all your glass shares, or from code.

```csharp
foreach (var glass in root.GetComponentsInChildren<LiquidGlass.GlassSurface>()) glass.clarity = 0.5f;   // everything under root
```

`tintAmount` (0 to 100) is the older name of the number: `tintAmount = 50 * (1 - clarity)`. A `clarity` other than `0` wins; at `0` `tintAmount` is read,
so scenes saved with one keep their look. Leave it at 50 when you use `clarity`.
