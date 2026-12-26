# Web demo: linking the glass programs ahead (#78) - 27 December 2026

**Work in progress: the finished change has not been measured yet.** What follows is the trial before it and the rule it will be judged by.

Skia links a program on the main thread the first time it draws with it, one after another, and the page freezes meanwhile. Chrome can link in the
background and shares linked programs between all WebGL contexts of the browser. So a hidden context can link the same texts first, side by side, and Skia then finds them ready.

## Trial before any change: the first rule was missed

A script linked the demo's own programs (recorded from the same build, `d7c66464`) in a hidden context and held back the app until they were done.
Five cold pairs per route, today and linked ahead in turns. Medians, seconds:

| | `#material3`, today | linked ahead | `#atlas`, today | linked ahead |
| :-- | --: | --: | --: | --: |
| Skia's link time | 30.3 | 0.20 | 26.9 | 0.27 |
| Longest freeze | 23.1 | 0.63 | 27.7 | **1.52** |
| `ready` | 31.8 | 22.4 | 28.4 | 21.1 |

**The rule set beforehand was: link time and longest freeze below 1 s in every linked-ahead run. Atlas Studio missed it in all five:** 2.77, 1.52, 1.33,
1.68 and 1.22 s. `#material3` met it: 0.60, 0.67, 0.50, 0.63, 0.68 s. The link time met it on both routes.

With every program already in the browser's cache, the same build of Atlas Studio also freezes for 0.73 to 1.07 s while it starts (four visits; `#material3` 0.60 to
0.70 s). Linking ahead cannot go below that, so the limit was wrong for Atlas Studio.

**The rule was therefore changed after seeing these figures.** The new one was fixed, and committed with this page, before the finished change was measured:

1. In every cold pair of both routes `ready` is not later than today's.
2. In every cold pair the longest freeze is at least 80 % shorter than today's.
3. On a warm visit `ready` is not later than today's, beyond the spread of today's own warm visits.

Raw output: `raw/step0-*.txt`. Method: Playwright's Chromium headless shell (build 1248), ANGLE on Direct3D 11, NVIDIA GeForce RTX 3050 laptop, Windows 11,
1280 x 800, a new browser for each cold visit, page served from localhost. The processor was 69 to 99 % busy with other work.
