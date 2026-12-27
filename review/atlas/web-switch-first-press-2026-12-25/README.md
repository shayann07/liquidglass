# Web demo: the first press of a switch no longer freezes the page (#78) - 25 December 2026

**The first press of the Material 3 `Switch` on `#material3` froze the page for 17.2 s; it now freezes it for 0.6 s (medians of six cold
loads each, interleaved).** The second press froze it for another 6.4 s; it now runs without a stop. Both are the browser linking the glass material
again on the main thread. The held picture differs from the old build on 2 pixels, by one level.

## What linked, and why

Skia links one GPU program for each distinct text it generates: the material's source, times how it wraps the sampling of each input. In the old build:

| When | Program | What it draws | Why it is new |
| :-- | :-- | :-- | :-- |
| First press | 44,705 characters, 8.5-9.8 s | the glass card under the switch, once more, into the lens's small backdrop | the card's blurred input ends at that small layer's edge, so Skia samples it with a soft border; same material, new text |
| First press | 44,840 characters, 6.1-7.7 s | the switch's clear lens | nothing at rest on this page uses that program |
| Second press | 44,960 characters, 4.4-6.8 s | the lens at 58 px wide | with its margins it fills a 64 px texture exactly, and Skia then drops the clamp on that axis |

The programs, sizes and times are **measured** from the page's WebGL calls. Skia's rule for the soft border is **inferred** from the captured matrices and
bounds, not read in its source.

## The change (desktop and web only)

1. A clear lens has a program of its own: the same source, with what such a lens never uses (selector body, endpoint, sampled shape, fusion, wide strip,
   scatter, dispersion) as constants. 28,960 characters, linked in 0.3-0.8 s. Nothing a press moves changes the choice.
2. A blurred panel asks Skia for one more pixel of its backdrop, so the card behind the lens uses the program it already has.
3. A glass layer that would fill its texture exactly is made one pixel larger, as on Android since #71.

Linking ahead while the page is idle was not done: it would block the page for the same time, only earlier.

## Results (milliseconds; `frozen` is the longest gap between two animation frames)

| `#material3` | before | after |
| :-- | :-- | :-- |
| First press, frozen | **17190** (17377, 17578, 17447, 17003, 14784, 15496) | **606** (774, 939, 655, 557, 485, 540) |
| First press, whole script (about 1.4 s of it scripted) | 18376 (18549, 18783, 18626, 18202, 15926, 16681) | 1804 (1988, 2109, 1857, 1750, 1657, 1718) |
| Second press, frozen | 6384 (6572, 6792, 6808, 5819, 4489, 6195) | 35 (35, 38, 34, 32, 25, 49) |
| Third press (held 2 s) and a tap, frozen | 19-40 | 29-39 |
| Programs linked before `ready` | 51 | 51 |

The 0.6 s left is the lens's own program. The figures are one after the other in the order of the loads.

**Atlas Studio** has a loupe that is a clear lens, so it links the small program while loading: 0.4-0.9 s more. `ready`, five interleaved loads each:
before 30.9 s (32.2, 29.4, 30.9, 29.8, 33.7), after 32.3 s (32.9, 32.3, 31.1, 31.0, 39.6). None of six presses there linked a large program in either build.

## Pixels

- GPU, all six pairs of loads: the page at rest and the page after the presses have no differing pixel. While the switch is held, 2 pixels differ, by one level.
  The old build against itself has none.
- CPU backend, `GlassLensProgramTest`: the lens program and the full program give equal bytes in 168 cases. The extra pixel of backdrop leaves
  a whole light panel with equal bytes; the dark one is in the test but has not been run yet. For the part of a panel that the lens's small layer holds there is **no CPU comparison**: that case, built by hand,
  drew nothing with the old code either. It rests on the GPU pictures above.

![The held switch before and after](held-before-after.png)

*Left the old build, right the new one, first load of the series: the switch held still for 2 s in its third press. Cropped from the page's own screenshots
and enlarged four times without smoothing. Desktop browser, not a phone.*

## Method

- Old build: production web build of `bb219a14`. New build: the commit that adds this file; only a comment was changed after the build.
- Chromium headless shell 156.0.8078.4, Direct3D 11 through ANGLE on an NVIDIA RTX 3050 6 GB laptop, Windows 11, window 1280 x 800. The machine was busy with other
  builds, so the seconds are upper figures. Each load has a new browser with empty caches; old and new take turns.
- `node tools/measure_web_switch_press.mjs <old> <new> 6 <out>`. It fails a press in which no lens was drawn.
  Output: [switch presses](raw/switch-presses.txt), [Atlas Studio and the other presses](raw/other-presses-and-atlas.txt).

## Limits and what is open

- **Open:** the first press of the segmented row on `#material3` still links one large program (45,471 characters), 7.0 and 8.8 s before, 6.4 and 7.2 s after,
  two loads each. It is a different program and was there before. Fixed on
  26 December: [segmented row](../web-segmented-first-press-2026-12-26/README.md).
- The page still takes about 30 s to be ready on this busy machine; this change does not aim at that.
- A glass container of several fused panels (`GlassContainer`) does not get the extra pixel; a lens on one was not looked at.
- Not measured: an idle machine, installed Chrome, Firefox, Safari, another GPU, a phone's browser, and the desktop app's own frame times.
