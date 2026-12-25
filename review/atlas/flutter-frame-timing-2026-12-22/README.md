# Flutter frame timing on a budget Android tablet, 22 December 2026

Issue #66. With its two glass surfaces the Flutter example scrolled at **14-17 frames a second** on this
device; the same page without them ran at **58.5** (the display runs at 59 Hz).

![The example on the tablet with the glass on: a light card at the top, a dark bar refracting row 5 at the bottom](tablet-glass.png)

*Our capture: the glass-on build at rest, `adb exec-out screencap`, status and navigation bars cropped, scaled to 50%.*

## Setup

| | |
| :-- | :-- |
| Device | G-Tab C30 (Unisoc T606, Mali-G57, Android 14 / API 34), a budget tablet, 1920 x 1200 landscape, 59 Hz |
| Revision | `a62a5e0f` (the example's only changes are the `FRAME_LOG` and `GLASS` flags) |
| Flutter | 3.50.4 stable (`fd84ba6db8`), Dart 3.14.4 |
| Build | profile, arm64, `--android-skip-build-dependency-validation` (the example pins AGP 9.1.0, this Flutter asks for 9.1.1) |
| Backend | Impeller, **Vulkan** (from the app's logcat) |
| Glass path | the real shader: `LiquidGlass.isSupported` true, no load error, refraction visible in the capture |

The build machine used a 2.5 GB Gradle heap instead of the project's 8 GB. That affects the build only.

## Method

- `flutter build apk --profile --dart-define=FRAME_LOG=true`, with and without `--dart-define=GLASS=false`.
  With glass off, the card's text and the bar's icons stay where they were, without the `GlassSurface`.
- The example prints every `FrameTiming` from `SchedulerBinding.addTimingsCallback` to logcat.
- Each run: install, start, wait 8 s, then 16 swipes of 350 ms, alternating up and down
  (`adb shell input swipe 960 900 960 300 350` and back). Only frames logged from the first swipe on count.
- Frames per second and intervals leave out steps of 250 ms or more, which are pauses with nothing to draw.
- Three runs each, alternating on and off. Battery temperature stayed at 29.9-30.0 C.

## Results

Milliseconds, p50 / p90 / p99. Ranges are the lowest and highest of the three runs.

| | Glass on | Glass off |
| :-- | :-- | :-- |
| Frames per second while scrolling | 14.4 - 16.5 | 58.5 |
| Frames logged per run | 100 - 113 | 396 - 397 |
| Build (UI thread) p50 | 0.9 - 1.0 | 0.6 - 0.7 |
| Build p90 / p99 | 1.7-1.8 / 2.3-2.5 | 1.1-1.2 / 1.4-1.6 |
| Build over 16.7 ms | 0% | 0% |
| Raster p50 | 61.4 - 70.8 | 10.5 |
| Raster p90 / p99 | 64.8-74.3 / 81.0-100.7 | 11.5-11.6 / 12.9-13.4 |
| Raster over 16.7 ms (same over 16.95 ms) | 98.0 - 98.2% | 0.3 - 0.5% |
| Frame-to-frame interval p50 | 68.1 | 17.0 |
| Interval p90 / p99 | 68.2-85.2 / 83.2-102.1 | 17.1 / 17.1-17.2 |
| Vsync to raster finish, p50 | 116.5 - 135.1 | 12.4 - 12.5 |

Per run, from `python -I raw/summarise.py` over [`raw/`](raw/):

| Run | Frames | fps | Raster p50 / p90 / p99 | Raster over 16.7 ms |
| :-- | --: | --: | :-- | --: |
| on 1 | 113 | 16.5 | 61.4 / 64.8 / 82.5 | 98.2% |
| on 2 | 113 | 16.4 | 61.6 / 64.9 / 81.0 | 98.2% |
| on 3 | 100 | 14.4 | 70.8 / 74.3 / 100.7 | 98.0% |
| off 1 | 396 | 58.5 | 10.5 / 11.6 / 12.9 | 0.3% |
| off 2 | 397 | 58.5 | 10.5 / 11.5 / 12.9 | 0.3% |
| off 3 | 397 | 58.5 | 10.5 / 11.6 / 13.4 | 0.5% |

In the glass-on runs 286-306 frame numbers are missing from the sequence, against one with glass off.
We read these as vsyncs for which no frame was produced; the steady 68 ms step (four vsyncs) agrees.

## A phone: Pixel 7, 25 December 2026

With the two glass surfaces the same example scrolls at the display's full rate on a Pixel 7: **89.5-89.6 frames a second on a
90 Hz display**, against 89.1-89.8 without them.

![The example on the Pixel 7 with the glass on: a white card at the top, a dark bar refracting row 6 at the bottom](pixel7-glass.png)

*Our capture: the glass-on build after its last swipe, `adb shell screencap`, status bar cropped, half size.*

- Pixel 7, Android 17 / API 37, 1080 x 2400 portrait. Impeller on Vulkan, `supported=true`, no load error. The display reported
  90 Hz before and halfway through every run; battery 24.3 C, thermal status 0.
- **The same two APKs as on the tablet** (22 December, `a62a5e0f`), so the Flutter shader of that revision. The shader has been
  regenerated twice since (bedea9a5, cd613231); **the current one was not timed**.
- Same method: 8 s wait, 16 swipes of 350 ms (540,1700 to 540,900 and back), three runs each, alternating. Every run's log was checked
  for the build it came from (`GLASSINFO glass=true` or `false`).

| | Glass on | Glass off |
| :-- | :-- | :-- |
| Frames per second while scrolling | 89.5 - 89.6 | 89.1 - 89.8 |
| Frames logged per run | 628 - 633 | 625 - 630 |
| Build (UI thread) p50 / p99, ms | 0.8-0.9 / 2.3-2.6 | 0.7-0.9 / 2.3-2.7 |
| Raster p50, ms | 2.9 - 3.1 | 2.2 - 2.5 |
| Raster p90 / p99, ms | 4.2-4.6 / 7.5-9.5 | 3.2-3.4 / 4.6-5.7 |
| Raster over 11.1 ms (one 90 Hz frame), frames per run | 2 - 3 | 1 - 3 |
| Longest raster, ms | 28.3 - 42.5 | 27.8 - 37.3 |

Raw frames: `raw/pixel7-glass-*.frames.txt`. `summarise.py` reads them too; its last column is for the tablet's 59 Hz.

## Limits

These are the limits of the tablet runs, except where the phone is named.


- One tablet and one phone. Neither result should be carried over to another device.
- The phone was cool and charging, and each run lasts under half a minute: no sustained load.
- `raster` is the raster thread's time per frame, including any time it waits for the GPU. It is not a GPU
  timer, and nothing here says which part of the shader or of the backdrop filter costs the time.
- Only the example's scene: two surfaces (a full-width card and bar) over a scrolling list.
- Scroll input is injected with `adb`, not a finger. Three short runs; p99 of a glass-on run rests on about
  100 frames.
- The display shows 59 Hz, so the 17.0 ms intervals with glass off are on time although over 16.7 ms.
- Impeller's OpenGL ES backend and the frosted stand-in were not timed. React Native was not measured.
