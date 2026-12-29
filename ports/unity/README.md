# LiquidGlass for Unity

Liquid Glass for Unity: the liquidglass production material, the same shader the Compose library runs and
measures against iOS recordings, as a Unity shader. It works on a quad or a UI Image, with a
`GlassSurface` component that sets the material from the glass's size on screen. Built-in render
pipeline (through a GrabPass) and URP (through the opaque texture). iOS is not a target.

> **Preview.** Run in Unity 6000.7, 6000.3 LTS and 2022.3 LTS on one Windows PC. Built Windows apps draw it
> too, from 6000.7. No phone, Mac or console has been tried yet. The full list is [below](#what-is-verified); please report what you see
> ([issue](https://github.com/shayann07/liquidglass/issues/new/choose)).

![A Windows app built with Unity: a dark glass card and a tab bar over Jupiter](https://raw.githubusercontent.com/shayann07/liquidglass/main/review/atlas/unity-2026-12-28/player-urp.webp)

*A release build for Windows, Unity 6000.7 with URP 17.7 in Linear colour, on Direct3D 11 and an Intel UHD Graphics 630.
[How the pictures were made, and their limits](https://github.com/shayann07/liquidglass/blob/main/review/atlas/unity-2026-12-28/README.md).*

## Install

Package Manager → **+** → **Add package from git URL**:

```
https://github.com/shayann07/liquidglass.git?path=/ports/unity/com.shayxo.liquidglass
```

Unity 2022.3 or newer. It depends on `com.unity.ugui`.

## Use

**Built-in pipeline.** Create a material with the shader **LiquidGlass/Surface**. Put it on a quad in
front of the camera, or on a UI **Image** on a **Screen Space - Camera** or **World Space** canvas. Add
**LiquidGlass → Glass Surface** to the same GameObject.

**URP.** Use **LiquidGlass/Surface (URP)** instead, and turn on **Opaque Texture** in the URP asset.
URP's glass refracts opaque geometry; transparent objects and other glass are not in that texture.

```csharp
var glass = quad.AddComponent<LiquidGlass.GlassSurface>();
glass.radius = 28;        // dp
glass.dark = true;
glass.clarity = 0;        // 0 is regular, 1 is clear
glass.light = new Vector2(0, -1);   // iOS 27's measured overhead light
```

| `GlassSurface` | Default | |
| :-- | :-- | :-- |
| `radius` | 20 | corner radius in dp, clamped to half the shorter side |
| `dark` | false | the dark material |
| `clarity` | 0 | how clear the glass is: 0 regular, 1 clear, -1 tinted |
| `tintAmount` | 50 | the older name of `clarity`, 0 to 100 |
| `light` | (0, -1) | toward the light |
| `useTint`, `tint` | off | replace the tint; alpha is its opacity |
| `materialize`, `reducedTransparency`, `increasedContrast` | 1, 0, 0 | 0 to 1 |
| `density` | 0 | device pixels per dp; 0 uses `Screen.dpi / 160` |
| `targetCamera` | none | the camera that renders the glass; else the canvas's camera, else `Camera.main` |

The quad is the padded layer: the glass sits 2 device pixels inside its edge, room for the outer
contour. Labels on the glass are ordinary UI drawn after it.

A **Screen Space - Overlay** canvas draws after every camera, so it has nothing to refract; the
component turns itself off there with a warning.

## Regular, clear and everything between

`clarity` is one number for how clear the glass is: `0` is regular glass, the default, and `1` is clear glass, which leaves the page sharp behind it.
Any step between works, and below zero, down to `-1`, the glass gets more solid than regular, like the tinted end of the iOS slider.
Set it in the inspector, in a prefab that all your glass shares, or from code.

```csharp
foreach (var glass in root.GetComponentsInChildren<LiquidGlass.GlassSurface>()) glass.clarity = 0.5f;   // everything under root
```

`tintAmount` (0 to 100) is the older name of the number: `tintAmount = 50 * (1 - clarity)`. A `clarity` other than `0` wins; at `0` `tintAmount` is read,
so scenes saved with one keep their look. Leave it at 50 when you use `clarity`.

## How it works

- **The shader is generated.** `tool/generate_shader.mjs` translates `ports/skia/shaders/material.sksl`,
  the export of the Compose library's material shader, into `Runtime/Shaders/LiquidGlassMaterial.hlsl`.
  The translation is mechanical: types, three intrinsics, single-argument constructors as casts, HLSL
  keywords renamed. `--check` fails when the copy drifts.
- **The backdrop is the screen.** The Built-in shader grabs the screen (`GrabPass`); the URP shader
  reads `_CameraOpaqueTexture`. `LiquidGlassScreen.hlsl` maps the material's layer pixels onto that
  texture through screen-space derivatives, so a refracted read lands in the right place at any scale
  or rotation.
- **One part is approximated: the wide tone kernel.** A Gaussian of the same
  sigma from 24 taps, turned from pixel to pixel so that they leave a fine grain, not ghosts. It sets
  the material's tone, never its detail.
- **The material's numbers are shared.** `Runtime/GlassMaterial.cs` ports the in-app material and is
  checked against the fixture every port is checked against.

## What is verified

In the Unity editor, on Windows with an Intel UHD Graphics 630. "Seven cases" are a quad, a UI Image on a
Screen Space - Camera and on a World Space canvas, a quad rotated by 20 degrees, one scaled unevenly, one
with 4x MSAA, and one at 1600x720. In each, no pixel outside the glass changes and the backdrop is
neither flipped nor shifted.

| Unity | Tested | Not run |
| :-- | :-- | :-- |
| 6000.7.0f1 | Built-in, seven cases: Gamma on Direct3D 12; Linear on Direct3D 11, Direct3D 12, Vulkan and OpenGL Core. URP 17.7.0, seven cases: Gamma and Linear on Direct3D 12. The Game view in play mode at 1280x720 and 1600x1000: Built-in, Gamma, Direct3D 11. UI glass switched off and on, and a saved scene reopened: Built-in and URP. Install from the git URL. Windows release players (Mono, Linear), Built-in and URP, each on Direct3D 11 and Direct3D 12 | Players with IL2CPP, in Gamma or on Vulkan and OpenGL; URP in the editor on the other graphics APIs |
| 6000.3.31f1 (LTS) | Built-in and URP 17.3.0, seven cases each in Gamma and Linear, on Direct3D 11. UI glass switched off and on, and a saved scene reopened, in the same four projects | Player builds, the Game view, the other graphics APIs, install from the git URL |
| 2022.3.62f3 (LTS) | Built-in and URP 14.0.12, seven cases each in Gamma and Linear, on Direct3D 11. UI glass switched off and on, and a saved scene reopened, in the same four projects | Player builds, the Game view, the other graphics APIs, install from the git URL |

Not run on any version: Android, Metal, WebGL and consoles. The Built-in shader compiles for Android's OpenGL ES and Vulkan.

In CI, `ports/unity/Checks` on Windows checks without Unity that:

- `GlassMaterial.cs` equals the CanvasKit port's material for three surfaces, to 1e-6;
- the generated HLSL compiles with FXC as `ps_5_0` and renders on D3D11 WARP through `LiquidGlassScreen.hlsl`;
- the generated files and the `.meta` files are current (`--check`).

**Limits.**

- In a Linear project, single pixels of the glass that lie beside a hard edge in the page can differ from
  a Gamma project's by up to 72 of 255 levels. They are scattered dots, not an area.
- In URP without **Opaque Texture** the glass is a flat grey card. The editor and development builds log
  a warning once.

Help wanted: [import it into a Unity project and report](https://github.com/shayann07/liquidglass/issues?q=is%3Aopen+label%3Aneeds-device).

## Checks

```bash
node tool/generate_shader.mjs --check
node tool/write_meta.mjs --check
dotnet run --project Checks -- out     # Windows: material, FXC, WARP render; saves out/unity-warp.png
```

Apache-2.0. Not affiliated with Apple or Unity Technologies.
