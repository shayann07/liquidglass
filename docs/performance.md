---
description: "What Liquid Glass costs on the GPU and how to spend less: resolution, lists, blur, weak Android phones."
---

# Performance

## Compose cache and field behaviour

Nested themes now retain and mirror only views with active consumers. Settings changes release
superseded views; shared settings stay live until the last consumer is forgotten or abandoned.

Custom-path fields are skipped on shader-incapable backends. Their cache key and construction use
the same whole-pixel size and exact recorded padding. Padding is already quantized to the render-scale
grid, so style changes within a grid bucket reuse the field. Fractional recorded padding remains
aligned with the shader; equal padded dimensions cannot hide different inner geometry.
A bounded workspace reuses the full-resolution distance-transform arrays. One workspace retains at
most 262,144 pixels of scratch storage: about 1.06 MiB for the packed narrow-band transform (plus
256 KiB of alpha scratch on Android), and about 5.3 MiB once a band wider than 680 px has used the
whole-layer fallback, whose float planes stay allocated alongside the packed ones. Larger or
concurrent builds use temporary buffers rather than blocking or growing that retained workspace.

Phone-width fields above this cap use temporary arrays, so opening a large custom-shaped screen
once does not permanently grow the retained workspace. They still reuse arrays between the two
transform passes within a build. The earlier 72.5% allocation reduction for large pooled fields
used a higher cap and is historical; it does not describe the current large-field path.
The updated paired desktop probe measures about 72.5% fewer Java allocations for a warmed
512 × 256 px field (1.87 MB versus 6.81 MB), and 30% fewer for the temporary-buffer large-field
path (10.99 MB versus 15.70 MB at 1080 × 300; 24.26 MB versus 34.65 MB at 1080 × 720).
Output pixels match the prior algorithm for these integer-geometry cases. CPU medians are slower
in this run; allocation reduction is not a CPU speedup. These results do not establish an
Android frame-rate improvement or make animated path geometry inexpensive.

[Method, raw numbers and reproducible benchmark](https://github.com/shayann07/liquidglass/blob/main/review/atlas/compose-cache-field-2026-10-20/README.md).

**Size-only changes build off composition (#81, 24 October).** The first field, and any change of
shape, padding, band, density or direction, still builds synchronously so no frame draws the wrong
outline or none. A resize builds on `Dispatchers.Default` and keeps the previous field until the new
one is published; resizes during a build are conflated to the latest. The build itself is unchanged
and bit-identical (`FieldAllocationBenchmarkTest`, 1080 × 720 px: 44.7 ms before, 48.8 ms after in
one noisy run on a 4-core cloud container, both inside the run-to-run spread); what moves is where
it runs. On Wasm `Dispatchers.Default` is the main thread, so there it only leaves composition.
[Method and tests](https://github.com/shayann07/liquidglass/blob/main/review/atlas/pathfield-off-composition-2026-10-24/README.md).

**The transform skips what the field cannot show (#81, 7 November).** The field stores eight bits over one and a half
bands, so every pixel farther from the outline than that stores the same byte. The transform no longer visits blocks
of the padded layer that far (16 px blocks, a margin of 8 px) and steps over seed pixels, which nothing can improve.
Paired with the previous build on the desktop JVM, p50: 512 x 256 px 9.98 to 8.42 ms, 1080 x 300 26.4 to 21.0 ms,
1080 x 720 53.1 to 31.2 ms. The bytes are identical to the upstream algorithm on 59 shape, size, pad and band cases.
Desktop JVM wall time on a shared machine; Android was not timed and no frame-rate claim is made.
[Method, correctness argument and limits](https://github.com/shayann07/liquidglass/blob/main/review/atlas/pathfield-bounded-2026-11-07/README.md).

**One packed pass over a narrow band (#81, 9 November).** The transform now runs once for both sides of the outline,
with each pixel's nearest-boundary offset packed into one `Int`, and stops 3 px past the encoded half-span, inside the
outline's bounding box widened by that cap. Distances compare as integers, and exact ties reproduce the old float
comparison. Paired with the 7 November build on the desktop JVM, p50: 512 x 256 px 6.2 to 2.9 ms, 1080 x 300 13.4 to
5.7 ms, 1080 x 720 22.8 to 10.1 ms. Allocation per build falls 78-82% (1080 x 720: 24.3 to 5.4 MB). Fields stay
byte-identical. A band whose half-span exceeds 1020 px (band above 680) uses the whole-layer transform. Desktop JVM wall
time only; Android was not timed.
[Method, correctness argument and limits](https://github.com/shayann07/liquidglass/blob/main/review/atlas/pathfield-narrow-band-2026-11-09/README.md).

## Atlas wide and narrow windows — 18 October 2026

Static-scene redraw submission (120 samples after 10 warmups; not presented FPS), three scenes per
window: NVIDIA RTX 3050 p50 9.8-10.5 ms, p95 13-18 ms; Intel UHD p50 21-29 ms, p95 37-40 ms. The
420 x 880 dp window costs about what the 1400 x 900 one does, so this is per-frame overhead, not fill.
Both are slower than the 11 October record below (4.5 / 8.9 ms p50). On the same maximized scene a
14 October build (`02f74a4`) times as this one does (Intel 21.4 against 21.6 ms p50), so the change
predates the 18 October work or is the machine's; it is not resolved.
[Captures and table](https://github.com/shayann07/liquidglass/blob/main/review/atlas/desktop-2026-10-18/README.md).

## Current Atlas evidence —13 October 2026

Atlas requests a discrete GPU and reports the actual adapter. The tested Windows path selected
NVIDIA RTX3050. The clipped-input renderer correction adds about 3 ms median submission in a
controlled old/new/new/old comparison. Forced redraws still have large outliers: one 555 ms draw
included 491 ms waiting for Skiko's Direct3D draw lock. Forced redraw takes that lock itself;
this is not measured ordinary input latency.

Natural recording without JFR produced 8,903 callbacks, median 0.9028 ms / p95 1.6017 ms / maximum 15.016 ms;
536 input deliveries had maximum 32.1551 ms. These are callback/dispatch measurements, not GPU
or displayed-frame timing. A preceding 87 ms first-input profile was inconclusive. Idle or
unchanged-input gaps are not automatically dropped frames. Windows denied the PresentMon ETW
session; no display trace exists. Performance and one intermittent selection failure remain open.

[Exact runs and limitations](https://github.com/shayann07/liquidglass/blob/b46207d665725a0aa841102bfbdcbe74aaf4ac3c/review/atlas/frame-cost-2026-10-13/README.md),
[GPU comparison](https://github.com/shayann07/liquidglass/blob/b46207d665725a0aa841102bfbdcbe74aaf4ac3c/review/atlas/gpu-2026-10-11/README.md), [diagnostic commands](atlas-studio.md).

The Android results below are **historical measurements on named devices/scenes**, not measurements
of this desktop revision or a guarantee that glass is free. Preserve the experimental conditions.

## What it actually costs

Measured on a Pixel 7 at 120 Hz, with two glass elements over a live, continuously animating
app, sampling steady state across several windows:

| | janky frames | p90 | p95 |
| :--- | ---: | ---: | ---: |
| shader path enabled | 3.85% | 8ms | 10ms |
| `hasShaders` forced false | 4.96% | 9ms | 13ms |

The difference was within noise for that experiment; no added cost was resolved on an app whose own idle redraw already
dominated the frame. Adding the mirrored band, the Schlick term and exact-Snell refraction later
did not move it either.

That is one app on one device, so do not take the number — take the method. Which is:

> Before blaming the shader for jank, force `hasShaders = false`, rebuild, and measure again.
> One control run is worth any amount of reasoning about tap counts. It corrected a wrong
> conclusion here.

And: **discard the first `gfxinfo` window after launch.** Startup work lands in it. The first
sample here read 10.23% where three consecutive steady-state windows on the identical build read
3.2–3.9%.

## Where the cost actually is

Not usually the shader arithmetic. In order:

**1. The padded recording.** Every glass element records a padded slice of the backdrop *every
frame*. That is a layer allocation and a draw per element per frame, and it scales linearly with
the number of glass elements. This is the first thing to look at.

**2. `backdropBlur`.** A platform Gaussian over the padded layer, again per element per frame.
Regular and clear glass use none; a frosted panel, menu or sheet does.

**3. The in-shader scatter.** Nineteen taps, but only where `blurRadius` is non-zero and only
scaled by depth — at the rim it collapses to one tap.

**4. Everything else.** The Snell arithmetic, the dispersion, the mirror band, the lighting.
Immeasurable at these sizes.

## If it costs too much

**Use fewer glass elements.** Two or three pieces of chrome is the intended shape of this. It is
not a material to apply to every row in a list — and Apple says the same, for design reasons
that happen to coincide with the performance ones.

**Reach for `Chrome`.** Zero in-shader scatter, a shallow bend, a narrow band.

**Shrink the padding indirectly.** Padding is `refractionDepth × 1.4 + max(blurRadius,
backdropBlur)`, so dropping `refractionDepth` shrinks every recorded layer.

**Do not animate a path shape's size.** A size change rebuilds the distance field in the
background (the rim lags the edge until it is ready); a shape change rebuilds it during
composition. See [Shapes](shapes.md#what-it-costs-and-what-it-costs-you).

**Backdrop-driven inversion is not running.** It read the backdrop back into a bitmap ten times
a second; since 18 October it is internal and `LiquidGlassTheme` does not use it, so there is
nothing to turn off.

**Check your app's idle redraw first.** In that historical experiment no added material cost was resolved, and a background
animation was redrawing the whole screen at ~90fps while nothing was happening. Quantising that
animation to whole pixels — it moved 1.5px per second and was invalidating at display rate —
recovered more than the shader ever cost, and let the app reach idle at all.

## What `through` costs

A panel that looks through other glass (the internal `through` input, which `GlassTabBar` uses
so its lens sees the bar) needs that glass recorded into a second layer every frame and composited
into the panel's padded slice before its shader runs. On a Galaxy S24+ at 120 Hz, over 1,291
frames of dragging the tab bar's lens, that moved the drag session from p50 10 ms / p95 14 ms to
**p50 14 ms / p95 22 ms**, with janky frames unchanged at about 1%. It is the price of the lens
reading correctly against the reference; a host that needs it cheaper could record the
intervening glass at half resolution, which this library does not yet do.

## Frame-rate hygiene that has nothing to do with glass

Two lessons from tuning this app that generalise:

- **A "reduce motion" flag must stop the animation, not zero its output.** Substituting zero for
  the drift while leaving the transition running costs exactly as much as the animation did.
- **Quantise slow animations.** Something moving a pixel and a half per second does not need to
  invalidate at 120 Hz. Reading it through a `derivedStateOf` that rounds means the draw is
  invalidated only when a whole pixel actually changes.

## Rendering at reduced resolution

The shader runs once per pixel of a padded layer per panel per frame, so resolution is the one
knob that changes the cost by a large factor rather than a small one. `renderScale` on
`LiquidGlassTheme` records the layers smaller, tells the shader
smaller lengths, and scales the result back up. Geometry, position and colour are unaffected,
the contact shadow inside the backdrop included (fixed 17 October: before, it shrank toward the
panel's corner below full resolution; `GlassContactShadowScaleTest`).

![A clear panel's contact shadow at renderScale 1, and at 0.5 before and after the fix](https://raw.githubusercontent.com/shayann07/liquidglass/main/review/atlas/contact-shadow-render-scale.png)

*Desktop JVM test render (`GlassContactShadowScaleTest`): a clear 320 x 180 dp panel over a white
page, contrast stretched 5x so the 35-level shadow shows. Branch `claude/parity-2` after c8c894d.*

Measured on a Pixel 7, Android 17, at 90 Hz, scrolling the sample's Material screen: a list of glass
cards over a backdrop that does not scroll, which is the expensive arrangement
([25 December: method, builds and stages](https://github.com/shayann07/liquidglass/blob/main/review/atlas/card-list-gpu-2026-12-25/README.md)):

| GPU time a frame | Full resolution | `renderScale = 0.7` |
| :--- | ---: | ---: |
| 11 September build (64cf8ca9) | 16.6 ms | |
| 22 December build (e1222adc) | 25.6 ms | |
| 25 December builds | 25.6 ms | 13.9 ms |
| 25 December, with the resting program | 15.1 ms | 11.2 ms |

A frame at 90 Hz has 11.1 ms. The rise since September is the shader: branches a card never takes (held lenses, fused
neighbours, custom shapes) still cost it time. On Android, glass that cannot fuse with a neighbour and uses none of them now draws with a second program, generated from the same shader with
those branches' switches as constants. **Measured** against the build without it in the same session (25.2 and 25.0 ms): 15.1 and 15.0 ms at full
resolution, and 11.2 against 13.6 ms at 0.7, where the 11.1 ms refresh now holds the figure. At rest the card list and the tab bars are
pixel-identical to that build; the Material showcase differs on 714 pixels, each by one level. A press does not change program. A frame at full
resolution still misses 90 Hz.
Desktop and web split the material differently (#78, 25 December): glass without a selector's body (every panel, bar, button and loupe) draws with a program
that leaves the body's code out, and a tab bar's or segmented row's selector with the full one. The resting program is not used there: a resting bar
already carries a fuse and shares its program with resting panels, so it would be one more program to link. A clear lens (the knob of a held switch, a loupe) has a third, small one, linked in under a second, because it often first appears
under a finger ([evidence](https://github.com/shayann07/liquidglass/blob/main/review/atlas/web-switch-first-press-2026-12-25/README.md)). A bar drawn again behind its own selector is recorded whole, so that
its size, and with it the program, stays the same while the selector moves ([evidence](https://github.com/shayann07/liquidglass/blob/main/review/atlas/web-segmented-first-press-2026-12-26/README.md)). **Measured** on the web demo, cold first visits on an RTX 3050 laptop through Direct3D 11,
machine busy, five interleaved loads each: ready in 17.1 s instead of 27.9 (medians, Atlas Studio) and 16.3 instead of 22.1 (`#material3`)
([method and limits](https://github.com/shayann07/liquidglass/blob/main/review/atlas/web-cold-load-2026-12-25/README.md)).
The cost is a second program to compile, once per install (Android keeps compiled pipelines). **Measured** with app data cleared: the card
list's first frame takes 1018 and 1052 ms (1078 and 1072 before); opening a screen with a tab bar after it then holds one frame for 516 and
507 ms (243 and 239 before), because one of the full program's two pipelines is still built there.
([method and limits](https://github.com/shayann07/liquidglass/blob/main/review/atlas/card-list-gpu-2026-12-25/README.md#the-resting-program))

This table used to print frame times of 26 ms (full) and 16 ms (0.7) from 11 September, and the
[adaptive section](#letting-the-theme-lower-it-by-itself) prints 121 ms for the same screen. **They are not the same measurement.**
Both are `gfxinfo` medians, which count the time a frame spends waiting behind the ones before it once the GPU is late, and the
September gesture was not recorded: with December's script that September build reads 57-61 ms. Compare GPU time a frame instead.

So 0.7 gives nearly half the GPU time back. What it costs is the thing this material is best
at. Measured across a panel's rim on the same device, the steepest luminance step the rim
carries falls by about half: 61 to 26, 38 to 20, 77 to 53 on successive rows. The panel's own
outline is unaffected, because that is geometry rather than refracted detail, but the compressed
image of the surroundings that makes the edge read as glass gets softer.

On a Pixel 7 at 90 Hz (17 October; the Phone comparison scene, a bar, its selector and the search
button) the glass is not the bottleneck: per frame the UI thread takes 6.9 ms, the RenderThread 1.9 ms
and the GPU 8.5 ms at p50, all under the 11.1 ms budget, and `renderScale` 0.5 lowers GPU time only from
9 to 8 ms ([device record](https://github.com/shayann07/liquidglass/blob/main/review/atlas/android-device-2026-10-17/README.md)).
On 18 October the same gesture script on the build with the dark lens's wider raw blur (0.5 at 50 dp)
read frame time p50 17-18 ms, p90 26 ms, GPU p50 9 ms and p90 15 ms (13 before), 1.9-2.0% janky (two
runs after a warm-up run).
The scrolling Material screen above is the expensive arrangement; there, resolution matters.

So `renderScale` defaults to 1, and it should stay 1 unless a screen is actually missing frames ([the theme lowers it by itself there](#letting-the-theme-lower-it-by-itself)). If it is,
0.7 is the value to try first: it halves the pixel count, and on a busy screen the rim detail it
gives up is competing with everything else for attention anyway. Below about 0.5 the rim stops
reading as a lens at all.

## A tab bar beside a search button (26 December)

Most of a lens drag's cost on a weak GPU was not the lens but the resting glass around it: the bar carries the lens's light and the button its
neck, so both are drawn again on every frame, and both used the full program. On Android they now have a program of their own, with the parts they never use compiled
away. Pixel 7, 90 Hz, medians, two rounds after the change:

| | First frame, before | now | GPU clock, before | now |
| :-- | --: | --: | --: | --: |
| Tap | 21.3 ms | 18.0-18.6 | 351 MHz | 251 |
| Drag across the bar | 18.6 | 15.5-16.0 | 400 | 302 |
| Still hold | 19.9 | 15.3-15.8 | 351 | 302 |

On the tablet the joined program takes 21 % off a lens drag at full resolution (208 to 164 ms); at a quarter no change is proven. The GPU time of the later frames stays near 9 to 10 ms because the phone lowers its clock to fit; the clock is where the saving shows.
A Galaxy S24+ shows no gain in taps, drags or holds.
[Method, single steps and limits](https://github.com/shayann07/liquidglass/blob/main/review/atlas/tab-bar-gpu-2026-12-26/README.md).

## Two phones, six measured panels

The sample's Calibration screen with its six measured panels (a pill, four round buttons and
the toolbar capsule) re-rendering every frame at full resolution, the tint sweeping so that
every frame is new, from `dumpsys gfxinfo` over ten seconds:

| Device | median | 90th | 99th | GPU median |
| :--- | ---: | ---: | ---: | ---: |
| Pixel 7, 1080x2400, Android 15 | 19 ms | 31 ms | 44 ms | 10 ms |
| Galaxy S24+, 1440x3120, Android 16 | 17 ms | 28 ms | 38 ms | 7 ms |

Neither holds 60 Hz with six full-resolution panels on screen at once; both hold it with the
one or two a real screen carries. The wide strip costs nothing measurable on either.

Where the time goes, from `gfxinfo framestats` on the S24+ (six panels, medians): 6.2 ms on
the UI thread (measure, layout and recording six glass layers, about 1 ms per panel), 0.1 ms
sync, 2.4 ms issuing draw commands on the render thread, 7.3 ms on the GPU (about 1.2 ms per
panel), the rest waiting for vsync. Without the wide strip: 6.4 / 1.2 / 7.2 ms — the strip is
inside the noise. The real Vitals screen, scrolled by flings: 9.9 ms vsync to completion, 3.1
ms UI thread, 3.8 ms GPU.

The first candidate for that UI-thread time was the render effects: each panel bound some fifty
uniforms and built a new effect every frame. They are now cached and rebuilt only when their
inputs change (`GlassEffectCache`), which on a scrolling screen is never. It moved nothing
measurable: six panels 6.2 ms on the UI thread before and after (the sweep changes the tint
every frame, so that scene never hits the cache by design), Vitals scrolled 2.9 ms before and
2.9 after, 10.3 ms vsync to completion against 9.9 (`tools/framestats.py` over
`analysis/s24_framestats_*`). So the cost is in recording the layers or in layout, not in the
effect objects; the next step is a system trace, and the candidate after it is one recorded
backdrop shared by every panel on screen instead of one per panel.

## The wide kernel's strip

With the measured profile and `wideKernel` above 0, each panel records its padded backdrop a
second time at quarter scale under a Gaussian blur, into a strip beneath the sharp copy. That
is one extra record and one small blur per panel per frame; the shader then reads it with a
single bilinear tap. At a quarter of the padded area and a quarter of the sigma the blur is
cheap, but it scales with panel count like everything else here. Set `wideKernel = 0.dp` (and
`fineShare = 1f`) on a style to drop it, at the cost of the tone the phone shows.

The strip also brings the along-axis high-pass with it: five extra backdrop taps per pixel where
`wideKernel` is on. Five rather than seven because the pair at 2.25 sigma carries 5% of the
weight. Measured on an S24+ scrolling Vitals, 120 frames, with the directional kernel, the fused
outline and the retuned fringe all in: UI 1.8 ms, record 1.3, GPU 2.8, total 6.4, 2.2% janky
frames, against 10.3 total for the build before them. Not a like-for-like A/B — the two runs are
days apart on a device doing other things — but the material is not costing frames.

Measured on a Pixel 7 (1080x2400, `renderScale = 1`) with the sample's Calibration screen
sweeping Tint Amount so that all six measured panels re-render every frame: 19 ms median, 31 ms
at the 90th percentile, 44 ms at the 99th, GPU 10 ms median, and the same numbers with the strip
switched off. The strip is not where the time goes; six full-resolution panels are. Lower
`renderScale` before dropping the strip.

Where the rest goes: replacing the nineteen-tap scatter with five taps under 4 px, which is
where the measured fine kernel always is, took the median from 21 to 19 ms and the GPU median
from 12 to 10, so the per-pixel shader is about a tenth of the frame. The other nine tenths are
the per-panel layer records, the blur pass on each strip and the render-effect passes, which is
CPU and driver time rather than fill rate. That is the next thing to profile; the knob that
exists today is `renderScale`.

## Glass that stands still while a bubble travels (1 January)

On a nubia Z2473 the GPU was not what a dragged bubble waited for: it needed 13 ms a frame, and the render thread 26 to issue some 110 passes, most of them for the bar, its button and
the page, which had not changed. On Android 13 and later the page and the glass at rest on it are now recorded once and kept while a bubble travels or a sheet or menu opens, and the light a
held bubble takes from the page is one draw instead of about twenty. The web demo has done both since December.

Frames drawn in the same gestures (`gfxinfo framestats`, release build of the demo app, injected touches, two turns each; a run holds at most 120 frames):

| | Tab bar drag, before | now | Menu opened and closed twice, before | now | Scrolling, before | now |
| :-- | --: | --: | --: | --: | --: | --: |
| nubia Z2473 (Mali-G57, 90 Hz) | 60, 65 | 91, 103 | 53 | 96-102 | 65 | 48-54 |
| Xiaomi 23129RAA4G (60 Hz) | 38, 45 | 60, 61 | 31, 33 | 61, 56 | 41, 38 | 36, 36 |

"Before" is the same build with the kept pictures off on the Xiaomi, and the build of the evening before on the nubia, which drew at a quarter of the resolution there; "now" is at 0.5625 on the nubia. So
scrolling is not faster, and on the nubia it pays for the sharper glass. On a Pixel 7 the median frame of a drag went from 19 to 22 ms to 15, and of the menu from 17 to 11. The kept pictures were compared
with freshly drawn glass there, in both themes, at five places of the bubble, with the page scrolled under it, with a menu and a sheet open: no difference above the noise of two equal runs, except at the
outline of a held slider's thumb, whose pose differs from run to run. The JVM tests do not run this path: Android's evidence is from these phones only.

Three more waits on the same nubia, found by switching one suspect at a time off in one build (median time between frames, the demo app; for the search with the keyboard up):

| | Before | Now | What it was |
| :-- | --: | --: | :-- |
| A search panel opens | 44-48 ms | 21-26 ms | the panel's glass was made anew at full resolution in every frame while the page under it still changed. Late frames now lower it during its first second |
| A menu closes | 76 ms | 8-9 ms | the leaving menu's glass was worked out for every step of its fade. It is drawn once and faded, and a late first frame no longer skips the fade |
| A list scrolls under `glassScrollEdge` | 19-20 ms | 18 ms | the blurred strip was mixed again for each piece of glass that looks at the page: 45 render passes a frame, now 35 |

With the scroll edge taken away the same list runs at 12 to 15 ms, so on such a phone it is the first thing to leave out. A row of glass chips in a lazy list is built again each time it
scrolls back in, which took 60 to 110 ms there; the demo pins that item (`LocalPinnableContainer`).

## Text that follows the page

`LocalGlassAdaptiveForeground` ([what it does](accessibility.md#text-that-follows-the-page)) is on by default. The page is read back very
small, at most four times a second and once for all the glass on it. Nothing is read while the page rests on Android; the desktop and the web look once a second.
Turned off, and on screens without such text, it costs nothing.

Pixel 7, 27 December, release build of the demo app: a list with coloured bands scrolled under the tab bar, 24 swipes a run, ten runs without and ten with, in turn.
The figures are medians of the runs.

| | Off | On |
| :-- | --: | --: |
| Frame, 90th percentile | 32.7 ms | 30.2 ms |
| Frame, median | 14.1 ms | 14.3 ms |
| Main thread held by one reading, median and 90th percentile | | 0.60 and 1.04 ms |

Single runs' 90th percentiles lie between 27 and 36 ms either way, so the difference between the columns is chance, not a gain. 6 of 553 readings took more than 2 ms, the longest
3.6. The tab bar was the glass whose text changed.

The same on a screen that is too much for this phone either way: a list of glass cards, each with glass buttons and chips on it, whose texts all change.

| | Off | On |
| :-- | --: | --: |
| Frame, 90th percentile | 76.5 ms | 77.8 ms |
| Frame, median | 63.5 ms | 62.8 ms |
| Main thread held by one reading, median and 90th percentile | | 0.65 and 1.09 ms |

The 90th percentile is 1.3 ms longer, more than the 1 ms set as the limit before the run. Chance alone gives between -0.2 and +2.3 ms (95 %, resampled runs); an
earlier build of the same day gave -0.1. Fewer pieces of glass is what makes such a screen fast.

On the desktop only the CPU renderer was measured (27 December, a 260 x 563 px window). There a frame of a still screen takes the same time with the setting on and off, and
a screen draws two more frames as it opens. Reading a plain page takes 0 to 2 ms. Under an open menu, tooltip, dialog or sheet it takes 5.0 to 5.8 s, likely because the page
there has glass in it that is drawn again; a whole frame takes 9.4 s on that renderer. So such a reading costs a little over half a frame, up to four times a second
while something changes and once a second while nothing does. A GPU, a browser, and a reading under an open menu or dialog on a phone were not measured.

## Letting the theme lower it by itself

On Android 13 and later the theme lowers its own `renderScale` while the GPU falls behind. This is on by default
from 2.0.0; 1.0.0 does not have it. `renderScale` is the most it uses. To keep that value whatever the frame rate, turn it off above the outermost theme (a nested one follows its parent's, so a provider between the two changes nothing):

```kotlin
CompositionLocalProvider(LocalGlassAdaptiveQuality provides false) {
    LiquidGlassTheme { App() }
}
```

| | Rule (authored, not fitted to a device) |
| :-- | :-- |
| Resolution | `renderScale` × 0.75, 0.5625, 0.42, 0.32, 0.25, never below 0.25 of full resolution |
| A late frame | The GPU worked on it for longer than a 60 Hz frame lasts (16.7 ms), whatever the display's own rate. Where Android reports no GPU time: it held the screen up for more than 25 ms. The first 300 ms of a movement do not count, because a GPU raises its clocks only then, nor do the first 100 ms after a step |
| Which glass | What moves. A piece that stays as it was while another moves keeps the theme's own `renderScale`: it is made once and kept, so its resolution costs the next frames nothing. A small piece that moves, a pressed button for one, keeps it too (it is given at least 50 000 pixels), and a larger one is drawn sharp again 150 ms after it stopped. When what lies under the glass moves (a finger that scrolls the page, or three late frames in a row with no menu or sheet open) all of it takes the lowered one, until all rests or frames have been in time for 300 ms |
| Down | At once, when three of the last five frames were late: one step, or two if one would not be enough. One step when more than a quarter of the last twenty were late |
| Below 0.5625 | Only on a device that stays slow: three of the last five frames took more than eight 60 Hz frames, or more than half of the last twenty more than three, none of them with a menu or sheet open; and it stays there only if that cuts the load by a quarter within twenty frames. Below it the outline shows steps and the rim's line is gone, and on a nubia Z2473 (Mali-G57, 720 x 1600) it made nothing faster |
| Up | One step after five seconds of drawing without a late frame, if the GPU time leaves room for the larger picture. It lands at the next rest. Time at rest never counts. The wait doubles each time a step up has to be taken back, to 80 s at most |
| Memory | What was learned holds for the life of the process, through pauses and new screens |
| At rest | 600 ms after the last frame, also under a finger that rests, the glass is drawn once more at the theme's own `renderScale`. The first frame of whatever moves next is back at the learned scale. Where that one sharp frame takes over 250 ms it is not repeated |

Android's own frame deadline is not used, because it moves with the backlog: on a Pixel 7 that was drawing every frame in about 80 ms
the reported deadline was 83 ms, so nearly all of them counted as on time, and the rule before 26 December, which asked for the
deadline, needed seconds to react or did not react at all.

What the steps down to 0.5625 look like while the glass moves: the outline, its width, the position and colour stay, and the compressed image at the
rim gets softer. Below about 0.5 the rim stops reading as a lens.

The theme cannot tell what the GPU was busy with. An app whose own drawing is too heavy lowers its glass too; if you see that,
lighten the drawing or turn the adaptation off. The desktop and web do not adapt: they have no frame times to read, so
their rendering stays deterministic. [Pixel 7 check of the mechanism, 2 November](https://github.com/shayann07/liquidglass/blob/main/review/atlas/adaptive-quality-2026-11-02/README.md),
with an earlier rule.

It is on by default by the project owner's decision, after a budget tablet was measured at 700-750 ms a frame
([Weak GPUs](limitations.md#weak-gpus)). On that tablet (Mali-G57) a drag of the tab bar's lens takes 213 ms a frame at full resolution and about 43 at a quarter
(26 December, fixed scales, before that day's program for joined glass). With the rule choosing, a build of that day, not its last, took 37 to 41 ms in the later drags of a sitting and 72 in the first ([evidence](https://github.com/shayann07/liquidglass/blob/main/review/atlas/tab-bar-gpu-2026-12-26/README.md)).

On a Pixel 7 they were ([25 December, method and limits](https://github.com/shayann07/liquidglass/blob/main/review/atlas/adaptive-default-2026-12-25/README.md)):

| 20 s of scrolling a list of glass cards (`gfxinfo` latency, not cost) | Late frames | 50th percentile | 90th |
| :-- | --: | --: | --: |
| Adaptation off | 79-80 % | 121 ms | 150 ms |
| On (the default) | 14-16 % | 32 ms | 73-81 ms |

It went to 0.5625 in two steps within about eight seconds, always between swipes, and was back at full resolution 5.5 s after the
last one. On the tab bar (36 taps, 4 drags and a hold, twice) it never stepped: 1.1-1.5 % of frames were late, with it on or off.

These figures were taken with the rule of that day, which judged frames by how late they reached the screen and was slower to
step. The rule in the table above replaced it on 26 December; these two scripts have not been run again since.

![The Material list at full resolution and at 0.5625 of it](https://raw.githubusercontent.com/shayann07/liquidglass/main/review/atlas/adaptive-default-2026-12-25/full-and-0.5625.png)

*Device captures (`adb exec-out screencap`): Pixel 7, Android 17, release build, fixed `renderScale` 1 and 0.5625, at rest.*

## Render scale on a Pixel 7 (26 October)

A tab bar tap on a Pixel 7 at 90 Hz is GPU-bound at full resolution (GPU p50 12-14 ms against an 11.1 ms frame).
`LiquidGlassTheme(renderScale = 0.75f)` brings it to ~9 ms with no visible change at phone resolution; 0.5 to
~8 ms. [Measurements and screenshots](https://github.com/shayann07/liquidglass/blob/main/review/atlas/pixel7-render-scale-2026-10-26/README.md).
