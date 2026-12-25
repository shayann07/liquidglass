# A list of glass cards on a Pixel 7: where the GPU time goes, 25 December 2026

The sample's `MaterialConversionActivity` (12 glass cards of 140 dp over a backdrop that stands still) costs 25.6 ms of GPU
time a frame at full resolution. The build `docs/performance.md` quoted 26 ms for (64cf8ca9, 11 September) costs 16.6 ms. The
two printed medians, 26 ms and 121 ms, are not the same measurement.

## Method

Pixel 7, Android 17, 1080 x 2400 at 420 dpi, 90 Hz, on USB power, battery 23 C, thermal status 0 throughout. Release builds
(AGP's `assembleRelease`, no R8), adaptive resolution off. 21 swipes of 800 px in 300 ms in the middle of the screen, two up and
two down in turn, half a second apart, after four swipes that are not counted.

- **GPU ms a frame**: from `dumpsys gfxinfo framestats`, the median over the last 120 frames of `GpuCompleted` minus the later
  of the frame's own `IssueDrawCommandsStart` and the previous frame's `GpuCompleted`. While the GPU is behind, this is what
  one frame costs. The GPU clock, sampled four times a second, had its median at its 848 MHz ceiling in every run quoted
  unless a row says otherwise.
- **gfxinfo p50**: latency from the intended vsync to the end of the frame. Once a frame costs more than 11.1 ms the pipeline
  fills and this number counts four or five frames waiting for each other. It is not a cost.
- A frame under about 11 ms waits for the display, so costs below that cannot be read this way.

Repeats of one build agree within about 1 ms.

## By build

| Build | GPU ms a frame | gfxinfo p50 | Shader source |
| :-- | --: | --: | --: |
| 64cf8ca9, 11 September | 16.4, 16.8 | 57-61 ms | 29 KB |
| 18 November | 20.2, 19.5, 20.4 | 85-89 ms | about 57 KB |
| 9effb52b, 19 November, before #248 | 21.4, 21.2 | 97 ms | 59 KB |
| `main` e1222adc, 22 December (#248 and #251) | 25.8, 25.6, 25.5 | 121 ms | 84 KB |
| c59b334f, 25 December | 25.6, 24.8, 25.3, 25.3 | 117-121 ms | about 84 KB |

#248 and #251 together added about 4.3 ms; they were not separated. The September figures of 26, 73 and 85 ms were written
without their gesture script or build type, so they cannot be reproduced; that build reads 57-61 ms with this script.

## By stage, on c59b334f

One run each unless two figures are given. The savings overlap and do not add up.

| Change | GPU ms a frame |
| :-- | --: |
| None | 25.6 |
| `renderScale` 0.7 | 13.9 |
| No contact shadow | 21.0 |
| No wide-tone strip | 24.0 |
| The strip without its blur | 24.6 |
| Recorded margin 2 px instead of the style's | 24.8, 25.5 |
| 24 cards of 70 dp, 11 dp apart, margin 2 px (the same glass area) | 35.2 |
| No glass shader: the layers and blurs alone | holds 90 Hz with the GPU at 251 MHz |
| No glass at all (a translucent fill) | holds 90 Hz with the GPU at 202 MHz |
| Constant: `uFuse*` | 20.7 |
| Constant: the same with `uShapeKind`, `uField*`, `uBody*` | 17.3 |
| Constant: `uHeld*`, `uBody*`, `uPose*`, `uProfile`, `uTintMask*`, `uRimMirror*`, `uFormation` | 16.0 |
| Constant: `uProfile` and every uniform that is 0 on these cards | 13.1, 13.0 |
| Constant: every uniform but the eight below | 11.2, 11.1 (at the display's limit) |

The cost at 0.7 puts about nine tenths of the frame in work done per pixel. The shader's branches for lenses, poses, fused
neighbours and custom shapes are never taken on a card, and they still cost about half the frame.

## The recipe

SkSL lets a `uniform float uX;` be replaced by `const float uX = 0.0;`, after which the compiler drops what depends on it. The
measuring build did this on the source string in `createGlassRenderEffect`, before `RuntimeShader(source)`:

1. Collect every uniform's value instead of setting it.
2. For each uniform to fold, replace its declaration (`uniform <type> <name>;`) with `const <type> <name> = <value>;`, and do
   not set it afterwards: `RuntimeShader` throws for a name it does not know.
3. Keep one program per set of folded values.

Never folded: `uSize`, `uPad`, `uRadii`, `uBackdrop`, `uWideStrip`, `uTouch`, `uScale`, `uBase`.

At rest the "every zero" program differs from the full one by at most 1 level of 255, on 3.6 % of the pixels; the "all but
eight" program by at most 2, on 6.1 %. Two captures of the full program are identical, so this is rounding in the compiled
program, not noise.

## Limits

- One phone, one list, 90 Hz. No perfetto trace and no GPU counters; the stages are differences between builds.
- `GlassStyle.Chrome`, the tab bar and any moving picture were not compared with constants.
- The time to compile a second program was not measured.
- 24 half-height cards also have twice the rim, so 35.2 ms is not a pure cost per card.
- The measuring switches are not in the library.

## The resting program

Branch `p3/split100` (9e0813af, warm-up 14afa7a9, over `p3/perf100`): on Android, wide-kernel glass with no fuse and no accessory link draws with a
second program, the same shader source with fourteen switch uniforms declared as the constant zero. Compared on the same Pixel 7
in one session with the `p3/perf100` build (0ad9a4f8 plus a sample extra). 90 Hz, adaptive resolution off, GPU busy time per frame
over the last 120 frames. Thermal status was not read after these runs.

| Card list, GPU time a frame | Before | Resting program |
| :--- | ---: | ---: |
| Full resolution, two runs each | 25.2 / 25.0 ms | 15.1 / 15.0 ms |
| `renderScale = 0.7`, one run each | 13.6 ms | 11.2 ms |

At 0.7 the new figure is held by the 11.1 ms refresh (GPU clock 762 MHz, not 848), so the cost itself is probably lower; 2 % of
its frames are janky against 18 to 20 %. At full resolution a frame still takes 15 ms, about 31 to 33 % janky.

Rest screenshots, before against after, below the status bar: card list at full resolution and at 0.7, 0 pixels differ; tab bar
dark and light, 0 pixels; Material showcase, light, 714 pixels differ, all by one level.

First press after clearing app data, one trace each, render-thread times (not touch-to-display latency): Material showcase, tap at
the Play button, slowest frame 32.2 ms, 6 pipeline compiles, longest 16.1 ms; Phone tab bar, first tap, slowest 48.5 ms, 14
compiles, longest 22.6 ms. The cards of the list do not react to a tap.

A finger held still for 1.5 s on the Material showcase, before against after: Play 396, Shuffle 724, round + 721 pixels differ, all by
one level (before against a second run of before: 0). The open overflow menu: 661 pixels, all by one level. The first-press traces of
the build before, for comparison: showcase button 65.3 ms, 5 compiles, longest 13.6 ms; tab bar 37.5 ms, 12 compiles, longest 22.1 ms.
With one trace each, the differences in the slowest frame are not a result. (The showcase button tapped was Shuffle in both builds.)

### What the second program costs at first use

App data cleared, card list for 4 s, then the Phone screen with its tab bar, same process. Slowest render-thread frames and longest
pipeline compiles, ms, two runs where two figures are given:

| Build | Card list cold start: frame / compiles | Then the tab bar: frames / compiles |
| :--- | :--- | :--- |
| Before | 1077.5, 1071.6 / 526.5, 437.0 | 242.6, 46.8 / 188.4, 26.0 |
| Resting program, no warm-up (9e0813af), one run | 498.3 / 223.4, 163.1 | 1040.9, 236.6 / 508.8, 473.4, 175.0 |
| Resting program, full program warmed by the first resting panel (14afa7a9) | 1018.1, 1051.5 / 520.3, 213.3, 158.9 | 516.3, 232.9 / 474.8, 171.0, 25.8 |

The full program gets two long pipelines. A 2 x 2 pixel layer drawn with it from the first resting panel builds the first; the second is
still built when the bar first appears. Drawing that layer a second time cut by a clip did not build it (511.9 and 518.0 ms, compiles
466.9 and 470.6). What distinguishes the second pipeline is not known. Not measured: a later start, with what Android keeps in its
shader cache.

Limits: one device, one session, no thermal reading. Not tried on the phone: dialogs, sheets, search. The desktop identity test (`GlassVariantIdentityTest`) covers the CPU backend only.
