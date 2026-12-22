# Android 9 without shaders: the tab bar's selector (#65) — 22 December 2026

The Android sample on a phone that cannot run the shader path: a Huawei JKM-LX1 (Kirin 710, Mali-G51, OpenGL ES 3.2),
Android 9 (API 28), 1080 x 2340. Below Android 13 the library draws a stand-in for the glass: tint, lit rim and inner
line, no refraction ([limitations](https://github.com/shayann07/liquidglass/blob/main/docs/limitations.md)). This is
the first run of the 1.1.0 candidate on such a device, and it found a fault.

![The tab bar on Android 9 before and after the fix, with Sky and with Lines selected](selector-fallback.png)

*Our captures: `adb exec-out screencap` of `:sample` (Atlas, `LoupeActivity`), debug builds of the commit before this
page and of the commit that adds it; the bottom 500 px of the screen, scaled to half. Top row: Sky selected, before
and after. Bottom row: Lines selected, before and after.*

## The fault

The selector was drawn as a pale capsule several times its size, centred on the selected tab and running off the
bottom of the screen. A tab bar's selector is a body inside a larger element (the room it may travel and grow in). With
shaders the body is drawn inside that room; the stand-in painted the whole room. The call is from 1 October, so 1.0.0
has it too: every `GlassTabBar` on Android 12 and older showed this.

## The fix

The stand-in of a glass that carries a body is painted over the body's own bounds (`drawGlassFallback` with the body
or pose). `GlassFallbackBodyTest` holds it: the body is painted, the element beyond it is not. Glass without a body
is unchanged.

![The whole Atlas screen on Android 9 after the fix](atlas-android9.png)

*The screen after the fix, status bar cropped, scaled to 40 %. Every glass here is the stand-in: flat panels with a rim, no
refraction, the loupe a plain disc.*

## Limits

- One device. Android 10 to 12 take the same path but were not run; Android 12's backdrop blur was not seen.
- Stills after taps. Travel between tabs, holds and drags on this path were not recorded, and frame timing was not
  measured.
- The stand-in was not compared with iOS; it is not meant to match.
