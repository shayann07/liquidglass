# Changelog

The Flutter package follows the liquidglass repository's version: every release of the library
publishes `liquiglass` at the same number. The full history is in the repository's
[CHANGELOG](https://github.com/shayann07/liquidglass/blob/main/CHANGELOG.md).

## 2.0.1-dev

- In development.

## 2.0.0

- `clarity` on `GlassSurface`: 0 is regular glass, the default, 1 is clear glass, and any step between works, down to -1, more solid than regular.
  The frosted stand-in follows it. It replaces `tintAmount` (0 to 100), which is gone: `clarity: 1 - tintAmount / 50`.
- Shapes behind the glass no longer show several times over: the wide tone is 24 taps turned per pixel, not 13 fixed ones.
- Shorter package description (pub.dev allows 180 characters; 1.0.0 lost 10 pub points for it).

## 1.0.0


- First pub.dev release. `GlassSurface` draws the liquidglass material over the live backdrop
  through `ImageFilter.shader` on Impeller, its shader generated from the Compose library's
  material. Checked on a Pixel 7 (Vulkan) and the Android 17 emulator (OpenGL ES).
- Published as `liquiglass`: pub.dev reserves `liquidglass` because `liquid_glass` exists. Import
  `package:liquiglass/liquiglass.dart`.
