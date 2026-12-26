# Web demo: a smaller program for glass without a body, and the loader's texts on screen (#78) - 25 December 2026

**A first visit is ready 39 % sooner on Atlas Studio (27.9 to 17.1 s) and 26 % sooner on `#material3` (22.1 to 16.3 s), medians of
five cold loads each; the new build was faster in all ten pairs. The pixels are the same.** The machine was busy, so the seconds are upper figures.

## What links on a first visit

Skia links 33 programs on Atlas Studio and 51 on `#material3`, one after another on the main thread. Three of them are the glass
material and take 85-95 % of the time. They are one source: Skia wraps it differently for each way its input is sampled. Reading the uniforms at every
draw showed that each does a different job in the opening frame:

| Program | Draws | Switched on at rest | Also switched on by a press |
| :-- | :-- | :-- | :-- |
| Plain input | loupe, chips, cards (Atlas) | held lens | - |
| Wide input (two wrappers on `#material3`) | bars, buttons, cards | fuse with the button beside it | - |
| Endpoint | the selector | body, endpoint, tint mask | held lens, its bottom band, fuse |

So **Android's resting program would not help here**: a resting bar already has its fuse on, and it shares its program with resting panels.
It would be a further program to link, and its warm-up would link the full one in the first frame too. No heavy program was linked twice with the same text.

## The change

On desktop and web (one shared code path), glass without a selector's body draws with a "bodiless" program: the full source with the six body uniforms
declared as the constant zero, so the compiler drops that code. The selector keeps the full program. The number of links is the same. Whether a surface
has a body does not depend on a press, a fuse, a held lens, a custom shape or an accessibility mode, so none of them can start a second link.

## Results (seconds; median, with the range)

| Route and build | loads | `ready` | link time | longest main-thread task |
| :-- | --: | --: | --: | --: |
| Atlas Studio, before | 5 | 27.9 (21.4-38.2) | 26.0 (19.9-36.3) | 26.7 (20.5-37.0) |
| Atlas Studio, after | 5 | 17.1 (15.9-25.9) | 15.5 (14.5-24.1) | 16.1 (15.1-24.8) |
| `#material3`, before | 5 | 22.1 (19.3-34.2) | 20.5 (17.9-32.6) | 13.8 (12.5-22.9) |
| `#material3`, after | 5 | 16.3 (15.3-19.6) | 14.6 (13.9-18.0) | 11.4 (10.8-14.3) |

Saving per pair: Atlas Studio 55, 7, 26, 47, 17 %; `#material3` 51, 27, 37, 26, 21 %.

**First presses.** Both builds link up to three more material programs after the page is ready, the new one the smaller versions of the same three:

| First press | before | after |
| :-- | --: | --: |
| Material 3 `Switch` (two programs) | 25.3, 14.0, 20.4, 14.0 s | 8.1, 9.2, 7.8, 13.3, 9.9 s |
| One later press on `#material3` (one program; the segmented row, the navigation bar or search) | 8.2, 8.6, 7.3, 7.5 s | 4.6, 7.1, 5.9 s, none in two runs |
| Any of six presses on Atlas Studio | no freeze (two runs) | no freeze (two runs) |

Each figure includes about 1.4 s of scripted press. **The freeze on the switch is older than this change and is still there.** No press
linked the full program: a selector composites to the endpoint from its first frame, and no other surface ever has a body or an endpoint.

## Pixels

- CPU backend: `GlassBodilessProgramTest` draws both programs through the production filters and requires equal bytes in 200 cases.
- GPU, opening screen: `#material3` has no differing pixel in four before/after pairs. Atlas Studio moves by itself; the one pair caught on the same frame has none either.
- GPU, 0.7 s after a press on `#material3`: 18-177 pixels differ between the builds, by one level. Two runs of the **old** build differ from each other
  by as much (10-194 pixels, one level). Two pictures of the Play button came out further off (1,000 pixels, up to 22 levels; 321, up to 2); two more
  runs of the same press gave 18 and 41 pixels at one level, so those are taken to be mid-settling, not the program.

![Atlas Studio after the change](after-atlas.jpg)

![Material 3 after the change](after-material3.jpg)

*Opening screens of the new build one second after `ready`, 1280 x 800, same browser and backend as below.*

## Method

- **Before:** `fb5b80a0`. **After:** the same with the bodiless program. Both `:web:wasmJsBrowserDistribution`, served from localhost with gzip.
- `tools/measure_web_demo.mjs`, one new browser and profile per load (cold HTTP and shader caches), before then after on each route, one pair of routes a round.
- Playwright's Chromium headless shell 156.0.8078.4, ANGLE (NVIDIA GeForce RTX 3050 6GB Laptop GPU, Direct3D 11), Windows 11, i5-13420H. Named with
  `MEASURE_EXECUTABLE`, and `MEASURE_ARGS="--use-gl=angle --use-angle=d3d11 --enable-gpu --ignore-gpu-blocklist --force_high_performance_gpu"`.
- Presses: a scripted 350 ms press and a 25 px drag, with every `linkProgram` timed. `raw/` holds the output of both.

## Limits

- **Not an idle machine**: other builds ran throughout, and single pairs differ from 7 to 55 %. Headless, one browser, one computer. The 22 December figures used
  installed Chrome 159 in a window and do not compare with these.
- Not measured: Firefox, Safari, a phone, OpenGL or Metal drivers, the deployed site.

## What is left

The selector's full program (5-6 s) is now the largest link. On the captured shaders alone, linking the three old programs through the browser's
parallel compile took 8.4-9.2 s against 13.8-15.0 one after another. Skia asks for each result at once, so using that needs the shader text before Skia
does, which is a design of its own. The same would be the way to remove the freeze on the switch.

## The loader's texts

| First text (1.1 s after navigation) | Slow download (from 6 s, app not started) |
| :-- | :-- |
| ![The loader's first text](loader-first.png) | ![The loader's slow-download text](loader-slow-download.png) |

*The loader of the web demo, built from `fb5b80a0` (`:web:wasmJsBrowserDistribution`). Playwright's Chromium headless shell
156.0.8078.4 on Windows 11, 960 x 600, `page.screenshot`. The page came from localhost with the script and both `.wasm`
files held back, so the page's own six-second timer changed the text; nothing on the page was edited. Both fit without clipping.*

Limits: one window size, one browser, no phone. The loader is HTML, so no WebGL backend is involved.

## 26 December: the 2.0.0 candidate against the live site

First visits to `#material3`, taken in turns, four each: the live site (`main` after #254) and the candidate (build of efa78489, planets app). RTX 3050
through Direct3D 11, headless Chromium, the processor above 90 % busy with other work, so the seconds are far above the ones in the table.

| | `ready`, median (range) | programs linked | link time, median |
| :-- | --: | --: | --: |
| Live site | 37.4 s (33.9-39.2) | 51 | 33.1 s |
| Candidate | 37.9 s (30.0-44.7) | 22 | 35.5 s |

No difference beyond the spread: each build was ready first in two of the four pairs. The candidate links fewer programs, but the three large ones that take the time are slightly larger
(56,706 characters against 53,687 for the slowest). All eight loads rendered. A first visit is still slow, so #78 stays open.
