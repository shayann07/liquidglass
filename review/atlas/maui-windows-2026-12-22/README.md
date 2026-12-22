# .NET MAUI on Windows: first run (#62) — 22 December 2026

`LiquidGlass.Maui` targets Android and Windows. Android was run on a Pixel 7 in October
([evidence](../maui-2026-10-20/README.md)); the Windows target built and packed in CI but had never been seen on screen.
This is its first run. The demo project gains the Windows target with it (`Platforms/Windows`, three files).

![The MAUI demo on Windows at the top of the page and at two scroll positions](maui-windows.png)

*Our capture: `ports/dotnet/MauiDemo`, target `net10.0-windows10.0.19041.0`, Release, unpackaged and self-contained
(`WindowsPackageType` None, `win-x64`), built from the commit that adds this page with the commands CI runs
(`dotnet restore --locked-mode`, `dotnet build -c Release --no-restore`). .NET SDK 10.0.401, Microsoft.Maui.Controls 10.0.110,
SkiaSharp 4.153.1. Windows 11 Home build 26300, display at 125 %, Intel UHD Graphics with an NVIDIA GeForce RTX 3050
laptop GPU. The window is 720 x 1102 px; each panel is a `PrintWindow` capture of it, the page scrolled to 0 %, 18 % and
55 % through UI Automation's scroll pattern. Scaled to two thirds.*

## What it shows

- The light card and the dark bar show the rows under them, softened and bent at the rim: the backdrop that WinUI's
  `RenderTargetBitmap` supplies reaches the shaders.
- Both follow the page while it scrolls: the card is over the title at 0 %, over rows 1-2 at 18 % and rows 8-9 at 55 %,
  with no new capture of the page.
- Neither glass shows a copy of itself. The fault the first Android run found (the capture containing the card) does not
  appear on Windows.
- The dark bar reads as a pale grey over this light page, as it does on the Pixel 7 capture of October; that is the
  port's dark material over light content, not a Windows difference.

## Limits

- One machine, one GPU pair, one display scale. A still capture at three scroll positions, not a recording of a drag
  or a wheel scroll; frame timing was not measured.
- The demo project, not the packed NuGet package. A Debug build of the same sources gave the same picture.
- Window resizing, a second monitor at another scale and dark system theme were not tried.
