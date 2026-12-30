---
description: "Liquid Glass for .NET on SkiaSharp: the painter, the iOS tab bar selector, and adapters for MAUI, WPF, Avalonia and Windows Forms."
---

# Native .NET and Windows Forms

The experimental source adapter renders the production material on SkiaSharp without Compose,
JavaScript or a browser. It supplies a painter, a whole-surface interaction controller and a
Windows-specific control-backdrop helper. On NuGet from 0.2.1: `LiquidGlass`, `LiquidGlass.WinForms`,
`LiquidGlass.Wpf` and `LiquidGlass.Avalonia`; `LiquidGlass.Maui` from 1.0.0 ([below](#net-maui)).

<p align="center"><img src="assets/stacks/dotnet.webp" width="760" alt="Earth behind a glass card and a glass tab bar in a WPF window"></p>

*Our capture: a WPF window on Windows 11, taken with `PrintWindow`. [Source and settings](https://github.com/shayann07/liquidglass/blob/main/review/atlas/stack-renders-2026-12-27/README.md).*

## Projects and prerequisites

| Project | Target / role |
| --- | --- |
| `ports/dotnet/LiquidGlass.Skia` | .NET 8; production painter, shader passes and framework-independent controller |
| `ports/dotnet/LiquidGlass.WinForms` | .NET 10/Windows 10 build 19041+; owned-control capture |
| `ports/dotnet/WinFormsDemo` | .NET 10/Windows; a planet with a glass card, bar and clarity slider; `--lens` and `--controls` open the test pages |
| `ports/dotnet/AvaloniaDemo` | .NET 8 on Windows, macOS and Linux; the same planet in a window; `--planet DIR` saves pictures of it instead |
| `ports/dotnet/Checks` | .NET 8; renderer, fixture, lifecycle and interaction verification |
| `ports/dotnet/LiquidGlass.Maui` | .NET 10; Android and Windows (not iOS); `GlassSurface` over your own MAUI views |
| `ports/dotnet/MauiDemo` | .NET 10 Android; a planet with a glass card, bar and clarity slider; `--rows` opens the scrolling test page |

The packages ask for SkiaSharp 4.153.1 or newer, and the checks also run on 4.159. Linux rendering needs matching native assets,
fontconfig and fonts. Windows Forms is Windows-only; other SkiaSharp host frameworks need their own
native assets and lifecycle wiring. The painter embeds the exported production shaders at build time.

```sh
dotnet restore ports/dotnet/Checks/Checks.csproj --locked-mode
dotnet build ports/dotnet/Checks/Checks.csproj --no-restore
dotnet ports/dotnet/Checks/bin/Debug/net8.0/Checks.dll ports/dotnet/artifacts
dotnet restore ports/dotnet/WinFormsDemo/WinFormsDemo.csproj --locked-mode
dotnet run --project ports/dotnet/WinFormsDemo --no-restore
# Avalonia, on any desktop:
dotnet run --project ports/dotnet/AvaloniaDemo
# Editable native controls and their glass preview:
dotnet run --project ports/dotnet/WinFormsDemo --no-restore -- --controls
```

The maintainer's private SDK/cache wrapper is `tools/dotnet-port.ps1`; it does not install an SDK.

## .NET MAUI

`LiquidGlass.Maui` adds a `GlassSurface` view to .NET MAUI apps on Android and Windows. iOS and Mac
Catalyst are not targets: on iOS 26 the system draws Liquid Glass natively.

![The MAUI demo on a Pixel 7: a light glass card refracting the page title, a dark glass bar refracting a row](assets/maui-pixel7.png)

*Our capture from 20 October 2026, before the 2.0.0 glass: `ports/dotnet/MauiDemo` (Release) on a Pixel 7, Android 17, a frame of
`adb shell screenrecord` mid-scroll, scaled to 50%. The page is 24 rows of native MAUI views.
[Evidence](https://github.com/shayann07/liquidglass/blob/main/review/atlas/maui-2026-10-20/README.md).*

```csharp
builder.UseMauiApp<App>().UseLiquidGlass();             // MauiProgram.cs

var backdrop = new GlassBackdrop(rows, BackgroundColor); // the ScrollView's content
var bar = new GlassSurface { Backdrop = backdrop, Dark = true, Radius = 36, HeightRequest = 72, Content = tabs };
Content = new Grid { Children = { new ScrollView { Content = rows }, bar } };
```

`GlassBackdrop` draws the element's native view into a bitmap (Android `View.Draw`, WinUI
`RenderTargetBitmap`) once it is drawn and whenever its size changes; call `RefreshAsync()` after its
content changes. Glass follows it while it scrolls. It is a snapshot, so content animating on its own
shows its state at the last capture. `GlassSurface` takes `Radius`, `Dark`, `Clarity`, `Light`,
`Materialize`, `ReducedTransparency` and `IncreasedContrast`. Verified on a Pixel 7, and on Windows 11 since
22 December ([first run](https://github.com/shayann07/liquidglass/blob/main/review/atlas/maui-windows-2026-12-22/README.md):
the demo's card and bar refract the rows under them and follow the page; one machine, a still capture at three
scroll positions). The
[package README](https://github.com/shayann07/liquidglass/blob/main/ports/dotnet/README.md#net-maui-glass-over-your-own-maui-views)
has the details.

## Painter contract

Create one painter per rendering thread/context, set its backdrop, and draw glass after the ordinary
page. Device-pixel bounds use the backdrop's top-left coordinate system. Keep your labels and
accessible native controls separate from the material drawing.

```csharp
using LiquidGlass.Skia;
using SkiaSharp;

using var glass = new GlassPainter();
glass.SetSource(backdropImage); // borrows a live opaque sRGB SKImage
glass.DrawLens(canvas, SKRect.Create(360, 50, 180, 180), magnification: 1.4f);
glass.DrawSurface(canvas, SKRect.Create(30, 260, 300, 100), radius: 24,
    options: new(Dark: true, Density: 1) { Clarity = 0 });   // 0 is regular glass, 1 is clear
```

| API | Lifetime and behavior |
| --- | --- |
| `SetSource(SKImage)` | Borrows the image; keep it alive until replacement/disposal. Replacing invalidates the wide-tone cache. |
| `RecordBackdrop(width, height, drawPage, background)` | Owns a new host-drawing snapshot; a failed callback preserves the previous source. Exclude glass overlays. |
| `DrawLens(canvas, bounds, magnification)` | Continuous lens, magnification 1–2.5. At1 it preserves the source pixels. |
| `DrawSurface(canvas, bounds, radius/radii, options, feedback)` | Rounded material, optional per-corner radii and material-only feedback. |
| `GlassSurfaceOptions` | Dark/light, clarity -1 to 1 (or its older name, tint 0–100), positive density, materialize/reduced-transparency/contrast 0–1. |
| `GlassEffectPass` | Low-level material/content/endpoint shader compilation and strict named input binding. Caller owns returned shaders. |
| `Dispose()` | Releases owned GPU/native objects and owned snapshots; does not dispose borrowed images. |

Canvas state is restored. Recreate the painter and sources after GPU context loss. Current native
host evidence is CPU-based; it does not verify arbitrary GPU hosts or wide-gamut/HDR conversion.

The WPF, Windows Forms and Avalonia adapters let the processor draw the glass, not the graphics card. Glass at rest costs little: one picture of it is enough.
A tab bar's selection on its way does not: in the Avalonia demo a picture of it took about 0.8 seconds on a rented Linux machine with two processor cores.
Where that is too slow, set `CalmSelector.MotionEnabled` to `false`: the selection is then at its new place at once.

## Regular, clear and everything between

`Clarity` is one number for how clear the glass is: `0` is regular glass, the default, and `1` is clear glass, which leaves the page sharp behind it.
Any step between works, and below zero, down to `-1`, the glass gets more solid than regular, like the tinted end of the iOS slider.
Set it on one piece, or, in .NET MAUI, for the whole app with a style in `App.xaml`.

```csharp
glass.DrawSurface(canvas, bounds, radius: 24, options: new(Dark: true) { Clarity = 0.5f });   // any SkiaSharp host
var bar = new GlassSurface { Backdrop = backdrop, Clarity = 0.5, Content = tabs };            // .NET MAUI
```

```xml
<Style TargetType="glass:GlassSurface"><Setter Property="Clarity" Value="0.5" /></Style>
```

It replaces `TintAmount` and `clear: true`, which 2.0 no longer has: [old and new](migrating-to-2.md#other-stacks). The bar takes `Clarity` too (`DrawCalmBar`);
the selector is clear glass already and does not change.

## Calm interaction

![Native card press, pull, recovery and reduced motion](https://raw.githubusercontent.com/shayann07/liquidglass/b46207d665725a0aa841102bfbdcbe74aaf4ac3c/review/atlas/dotnet-calm-2026-10-13/native-phases.png)

Nine app-owned CPU-rendered phases. Text and hit targets stay anchored. These are deterministic
snapshots, not continuous timing or displayed-frame measurements.

`CalmInteraction` takes `CalmGeometry` in logical pixels, optional `CalmOptions`, and monotonic
timestamps in **seconds**. Pointer movement is cumulative displacement since down, never a delta.

```csharp
var motion = new CalmInteraction(new CalmGeometry(300, 100, 24,
    X: 40, Y: 70, ViewportWidth: 800, ViewportHeight: 600));
motion.Press(seconds, dx, dy);
// On pointer-up, cancellation or lost capture:
motion.Release(seconds);
// In the host's render loop:
GlassFeedback feedback = motion.Sample(seconds);
glass.DrawSurface(canvas, deviceBounds, 24 * density,
    new GlassSurfaceOptions(Dark: true, Density: density), feedback);
```

`GlassFeedback` contains matrix A/B/C/D, logical offset, press amount, held state and `Active`.
Schedule another animation frame only while active; new input must wake an idle hold. The host
owns pointer arbitration and calls release when scrolling or another gesture cancels it.
`Resize` cancels old coordinates. `SetReducedMotion` immediately clears deformation and ownership;
release the host capture too. Older queued sample timestamps do not rewind state; stale input throws.

Defaults are authored 3% maximum press scale and 2 logical pixels per edge. Adaptive large-surface
pull stays restrained; optional area-preserving whole-bar pull shares the portable model. This is
whole-surface feedback, **not the navigation-selector travel controller**.

## Existing native controls

![Actual native controls, edited state, refraction and resize](https://raw.githubusercontent.com/shayann07/liquidglass/b46207d665725a0aa841102bfbdcbe74aaf4ac3c/review/atlas/dotnet-controls-2026-10-13/comparison.png)

`ControlBackdrop.Capture(backdropControl, opaqueBackground)` returns a caller-owned opaque Skia
image from a visible, handle-created subtree on its UI thread. It includes borders, so its origin
is the root control's outer top-left. Pass that image to `SetSource`, then dispose the old image
only after successful replacement. Update after native content/layout changes; do not capture
again for every glass animation. Keep glass outside the captured subtree to avoid recursion.

Panel, Label, TextBox and CheckBox are verified. RichTextBox/ActiveX are explicitly rejected;
hidden children are omitted. Custom controls and overlapping container order require verification.
It calls `DrawToBitmap`, never a desktop screenshot API. See the
[complete lifetime example and restrictions](https://github.com/shayann07/liquidglass/blob/b46207d665725a0aa841102bfbdcbe74aaf4ac3c/ports/dotnet/README.md#use-existing-windows-forms-controls-as-the-backdrop).

## Reproduce native evidence

```sh
# Build first, then use fresh output directories:
dotnet build ports/dotnet/WinFormsDemo --no-restore
dotnet ports/dotnet/WinFormsDemo/bin/Debug/net10.0-windows10.0.19041.0/WinFormsDemo.dll --capture motion-proof
dotnet ports/dotnet/WinFormsDemo/bin/Debug/net10.0-windows10.0.19041.0/WinFormsDemo.dll --controls --capture controls-proof
node ports/dotnet/generate-motion-fixtures.mjs --check
```

Check the process exit code and verification JSON, inspect the images, and retain any failed run.
Native capture invokes only its own handlers. [Current checks, source hashes and open scope](development-status.md).
