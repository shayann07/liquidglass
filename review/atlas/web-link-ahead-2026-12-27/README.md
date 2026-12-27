# Web demo: linking the glass programs ahead (#78) - 27 December 2026

**The finished change ends the long freeze of a first visit in every measurement. It does not always open sooner, and it misses its own rule:** in the first measurement
one of ten first visits opened later than today's, in the second, on a calmer computer, four of ten. There Atlas Studio still opened 5.7 s sooner and `#material3` 0.6 s
later, by the medians. Figures below.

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

## The finished change against the rule

Build `4e66b7d0` against `d7c66464`, five cold pairs and ten warm pairs per route, in turns. Medians, seconds:

| | `#material3`, today | linked ahead | `#atlas`, today | linked ahead |
| :-- | --: | --: | --: | --: |
| First visit, `ready` | 19.9 | 15.3 | 36.5 | 22.1 |
| First visit, longest freeze | 13.6 | 0.67 | 35.4 | 1.38 |
| Repeat visit, `ready` | 1.38 | 1.39 | 2.17 | 2.00 |

1. `ready` not later, every cold pair: **missed.** `#material3` 0.1 to 15.7 s earlier in all five; `#atlas` 5.8 to 18.8 s earlier in four and **1.1 s later in the first**
   (17.0 to 18.2 s). The first `#atlas` visit of today's build was twice as fast as its next one.
2. Longest freeze at least 80 % shorter, every cold pair: met, 94.0 to 97.8 %.
3. Warm `ready` within today's spread: **missed by one visit of ten on each route:** `#material3` 2.00 s against 0.89-1.85, `#atlas` 2.62 s against 0.91-2.51. The medians are level.

The computer was not quiet: a game engine build ran through all of it, and during the cold pairs some short tests of this repository as well. Whether that explains the misses is not known.
The rule is not changed a second time.

Point 3 as written would fail about half the time for two identical builds: of ten visits each, the slowest of all twenty is as likely to be one as the other.
It stands as written all the same.

**A second measurement, declared on 27 December before it ran:** the same two builds, commands, number of visits and rule, once, on the same computer when the engine build has ended and nothing of this
repository runs beside it. It does not replace the first; both are published, whatever it shows.

## The second measurement

27 December, 06:32 to 06:42, nothing of this repository running beside it. The processor was still 25 to 73 % busy during the cold pairs (median 41), against 69 to 99 % in the first.
Medians, seconds:

| | `#material3`, today | linked ahead | `#atlas`, today | linked ahead |
| :-- | --: | --: | --: | --: |
| First visit, `ready` | 15.6 | 16.2 | 15.9 | 10.2 |
| First visit, longest freeze | 11.2 | 0.40 | 15.3 | 0.60 |
| Repeat visit, `ready` | 1.04 | 0.87 | 0.96 | 0.89 |

1. `ready` not later, every cold pair: **missed in four of ten.** `#material3` was 1.7, 2.1 and 1.5 s later in three pairs and 2.0 and 6.1 s earlier in two; `#atlas` was
   0.7 s later in one and 2.7 to 8.9 s earlier in four.
2. Longest freeze at least 80 % shorter, every cold pair: met, 94.4 to 97.2 %.
3. Warm `ready` within today's spread: **missed by one visit of ten on `#material3`,** by 5 ms (1.532 s against 0.844-1.527); met on `#atlas`.

So the gain that holds is the freeze: the page answers while it waits. How long the wait is changes little on `#material3`.
Both builds use Compose Multiplatform 1.12; a build on 1.13 was not timed.

![The loader over Jupiter: "Your graphics card is compiling the glass: 3 of 5 parts ready"](loader.webp)

*The loader during the wait, dark theme, 960 x 600, Chromium.*

**What can go wrong was tried:** no file, a missing, garbled, late or outdated one, texts that no longer match, a link that fails or never ends, a lost context, a browser without the
extension, another browser, and a second visit. In all of them the demo opens, the old way where linking ahead is no help (15 states, `tools/web_demo_states.mjs`, build `4e66b7d0`); the seven
older loader states pass too.

**Limits.** Chromium on a computer only. Firefox links on the main thread either way; Safari and phones keep the old path and were not measured. The first press on some controls still
freezes as before. Whoever leaves the page while the glass is compiling waits for the running links, as before (14.5 s and 14.9 s in one pair).

**The texts fit other graphics cards.** They are recorded by the site's build on software rendering. The five programs of each page have the same texts, to the letter, on an NVIDIA and an Intel
card through Direct3D 11, and through OpenGL and Vulkan on this laptop. Texts of later screens do differ between them, and are not in the file. macOS, Linux and AMD cards were not tried; where a
text does not match, the visitor waits for both: linked ahead at 16.4 s in that test, then compiled again as before.

**The picture is the same.** `#material3` is identical to the pixel in all five cold pairs. `#atlas` moves by itself: its pairs differ by at most 47 levels, two visits of
the same build by up to 55.

Raw output: `raw/cold-pairs.txt`, `raw/warm-visits.txt`, for the second measurement `raw/quiet-cold-pairs.txt`, `raw/quiet-warm-visits.txt`; for the trial `raw/step0-*.txt`. Method: Playwright's Chromium headless shell (build 1248), ANGLE on Direct3D 11, NVIDIA GeForce RTX 3050 laptop, Windows 11,
1280 x 800, a new browser for each cold visit, page served from localhost. The processor was 69 to 99 % busy with other work in the first measurement.
