# The half-second frame in the first tap, again (#71): 25 December 2026

Pixel 7, Android 17, 90 Hz, release builds signed with the debug key, the sample's `PhoneActivity`, dark, unless said otherwise.

## What came back

[In October](../first-tap-fix-2026-10-20/README.md) the first tap after installing had one 326 to 352 ms frame, fixed by holding the
selector's layer at one size. It is back, longer, and on every cold start: a pipeline compiled in the tap takes 476 to 493 ms.
Slowest frame of the first tap (Calls to Keypad), three starts after `pm clear` and two plain cold starts:

| Build | after `pm clear` | plain cold start |
| :-- | --: | --: |
| 18 November | 414 / 392 / 403 ms | 391 / 390 ms |
| 1a093c36 with the unplaced-glass fix | 531 / 545 / 528 ms | 523 / 520 ms |
| **with this fix** | **70 / 81 / 138 ms** | **90 / 101 ms** |

The second tap's slowest frame is 73 to 105 ms before the fix and 73 to 94 ms after.

## Cause

HWUI gives a layer a texture rounded up to 64 px a side (`LAYER_SIZE`, `SkiaGpuPipeline.cpp`). Whenever a glass layer's size was a
multiple of 64, the glass shader's pipeline was compiled again (`atrace` with `debug.hwui.skia_atrace_enabled`):

| Gesture | Compile | The glass layer in that frame |
| :-- | --: | :-- |
| tap, Calls to Keypad (four runs) | 484 / 493 / 491 / 476 ms | the bar's, 896 x 412 (14 x 64) |
| hold on Calls (one run) | 483, then 157 ms | the lens's, 768 x 513 (12 x 64) |
| tap, Calls to Contacts; tap in light | none over 40 ms | no side on the grid |

Our reading is that Skia draws an image that fills its texture with a different program from one that covers part of it. That is
**inferred** from the sizes and from the fix working, not read in Skia's source. A bar shrinks and grows by two pixels a frame
as it is pressed, so whether it lands on the grid depends on the bar's width and the phone's density.

## Fix

On Android the layers that carry a glass shader are recorded one pixel larger on any side that is a multiple of 64 (`offGrid` in
`LiquidGlass.kt`). The pixel is margin past the pad, to the right and below, so nothing moves. Other platforms are unchanged.

## Checks

- **It did not move to another size.** Six traced gestures with a fresh shader cache: two taps, two still holds and two drags across
  the bar, dark and light. The glass layers passed through 35 widths from 756 to 920 px and 44 heights from 335 to 515 px. No
  compile took more than 30.2 ms. 896 is now 897 and 768 is 769. Layers of 768 x 513 are
  still in four of the six traces: the lens's other layers (raw content, shadow) keep their size, and none of them set off a long compile.
- **At rest nothing changed**: 0 pixels differ from the build before, dark and light (status bar left out). In a hold, which a
  screenshot catches at a slightly different moment each time, 40,764 pixels by up to 26 levels differ between the builds in dark, and
  34,096 by up to 73 between two runs of the new one; in light 2,906 by up to 6, with no repeat run to set beside it.
- `GlassLayerGridTest` covers the size rule.

## Limits

One phone and one density. The first tap still has a 70 to 140 ms frame, from several compiles of 5 to 27 ms. Frames in which
the extra pixel is there were not compared pixel by pixel with the build before.
