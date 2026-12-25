# Web demo: pressing the segmented row no longer freezes the page (#78) - 26 December 2026

**In each of six cold loads of the old build one of the first three presses of the segmented row on `#material3` froze the page, for 3.4 to 5.5 s (median 4.1). In
six loads of the new build none did: the longest stop in any press was 0.09 s (median of the worst presses 0.05).** Old and new took turns. The page is not ready later.

## What linked, and why

A segmented row (and a tab bar) is drawn a second time into the small backdrop of its own selector, so that the selector's glass can bend it. Skia records only
the part of that second row the selector shows, and the part changes width with every pixel the selector moves: 358 to 520 px in one press. On the frame where it
was exactly 512 px wide it filled a 512 px texture. Skia then leaves out the clamp on that axis, which is a new program text, and links the whole material
again: 45,471 characters instead of the 45,411 already loaded. Which press meets that width is chance, so the freeze came with the first, second or third press.

The widths, sizes and times are **measured** from the page's WebGL calls. The texture rule is the one found for the switch
([25 December](../web-switch-first-press-2026-12-25/README.md)). There the layer's own size could be moved off the texture's; here the size sweeps, so no size rule holds.

## The change (desktop and web only)

The material's filter asks Skia for the panel's whole layer, however the panel is clipped. The size then stays the same through a press. The request is an extra filter
input that the shader never samples. It has to return no picture: a first version returned one for panels low on the page, Skia declared a texture for it, and the
page linked the large program twice while loading, 9 s more in one load. A panel whose layer is over 4,096 px (**authored**) is recorded as before.

## Results (milliseconds; `frozen` is the longest gap between two animation frames)

| `#material3`, six loads each | before | after |
| :-- | :-- | :-- |
| Worst of four presses, frozen | **4099** (3571, 3424, 3623, 5466, 4575, 5030) | **51** (48, 38, 63, 53, 48, 87) |
| First press alone, frozen | 1758 (3571, 3424, 35, 5466, 38, 91) | 48 (48, 38, 40, 53, 48, 87) |
| Programs over 8,000 characters linked after `ready` | 1 in each load | 0 |
| `sweep`, frozen | 38 (28, 24, 33, 106, 43, 55) | 42 (35, 27, 44, 114, 39, 70) |
| `ready` | 20356 (18953, 15636, 17233, 29015, 24990, 21759) | 17806 (17338, 17927, 17026, 27682, 25904, 17685) |
| Programs linked before `ready` | 51 | 51 |

Medians, with the loads in order. The two ranges of the first row do not touch: 3,424 to 5,466 against 38 to 87. The first press alone is chance in the old build:
three of its six loads froze in the third press instead. `ready` moves with what else the machine does, 15.6 to 29.0 s in the old build, so its difference says only that
the new build is not slower. An earlier series, stopped after four old and three new loads, shows the same: 5418, 5697, 4023, 3746 against 87, 64, 52.

`sweep` is a slow drag over the whole row and back, one pixel a frame, so the selector passes every place it can have. It ran after the four presses.

### After the merge with `p4/rows247`

That branch adds to the material's text (the tab bar's measured edge, high contrast solids), so the merged demo (`9c252fe6`) was timed against the same old build:

| Frozen, ms | old build | merged |
| :-- | :-- | :-- |
| Segmented row, worst of four presses, three loads each | 3372 (4509, 3372, 3115) | 59 (59, 59, 47) |
| Switch, first press, six loads each | 425 (343, 376, 622, 546, 401, 449) | 507 (454, 327, 702, 560, 449, 579) |

The old build already has the switch's fix. The switch's difference is inside the spread. **Undecided:** `ready` over these nine loads each is 18.4 s for the old build (14.5 to 30.5)
and 22.0 s for the merged one (15.8 to 27.8). Both link 51 programs and the large texts grew by 0.6 %; the ranges overlap and the machine was not quiet.

## Pixels

- Web page, all six pairs of loads: at rest no pixel differs. While the row is held up to 550 pixels differ, by at most 2 levels, and after the presses up to 80, by at most
  2. That is what the old build does against itself (546 and 79, 2 levels): the selector is not at the same instant in two loads.
- Planets app (tab bar, wide search field), desktop Skia on Direct3D, 100 frames, with the request against without it: at most 227 pixels of a frame differ, each by one
  level; the search field's blinking caret is left out. The app against itself has no other difference.
- Split programs against the full one, CPU backend, on the merge: equal bytes in 320 bodiless, 264 lens and 24 resting cases, now with contrast solids, the soft rim of the measured
  rest map and lensed caps. Each of these paths is checked to change the picture.
- `GlassWholeLayerTest`: the whole layer is recorded under each of 316 clips, the request leaves no pixel of its own on the page, and without it the layer is cut.

![The held segmented row before and after](held-before-after.png)

*Above the old build, below the new one, first load of the series: the row held still for 2 s in its third press. Cropped from the page's own screenshots and
enlarged twice without smoothing. Desktop browser, not a phone.*

## Method

- Old build: production web build of `c38a0eb5`. New build: `21b7bfc4`. Between them are only this change and the
  [compile error's](../glass-empty-input-2026-12-26/README.md).
- Chromium headless shell 156.0.8078.4, Direct3D 11 through ANGLE on an NVIDIA RTX 3050 6 GB laptop, Windows 11, window 1280 x 800. Each load has a new browser with
  empty caches; old and new take turns. One or two builds of other work ran beside it, so the seconds are upper figures.
- `node tools/measure_web_switch_press.mjs <old> <new> 6 <out> segmented`. Output: [this series](raw/segmented-presses.txt),
  [an earlier one, stopped after seven loads](raw/segmented-presses-stopped.txt).

## Limits and what is open

- Frosted bars sample a blurred picture instead of the layer. Its size still follows the clip, and this change does not reach it. No late program was seen from one on this page.
- Glass without the packed tone strip (clear and legacy glass) does not ask for its whole layer.
- Recording the whole row instead of a part costs some GPU time in each frame of a press. It was not measured by itself.
- Chromium on one Windows laptop. Not measured: Firefox, Safari, a phone.
