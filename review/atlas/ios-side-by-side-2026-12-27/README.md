# iOS beside LiquidGlass, the same recorded finger (27 December 2026)

![iOS 27 above, LiquidGlass below: a held lens is dragged slowly from Timers across Stopwatch and Alarms to World Clock and let go, then three taps move the selection](drag-and-taps-dark.webp)

[The same clip as an mp4](drag-and-taps-dark.mp4)

**What it shows.** The Clock app's tab bar on iOS 27.4 (top) and the library's `GlassTabBar` (bottom) under the same finger: a hold on
Timers, a drag at about 240 px/s across all four tabs, the let-go on World Clock, then taps on Stopwatch, World Clock and Timers. 10.2 s
at 60 fps, both bars at one screen pixel per pixel (3 px per point), nothing scaled.

**iOS.** Screen recordings of an iPhone 13, iOS 27.4, dark appearance, taken for this comparison: `clock-held-dark` 7.35-12.95 s and
`clock-short-dark` 19.40-24.00 s of the touch log, joined by one cut while both bars are at rest. The finger is a scripted touch whose
position and time are logged, so nothing about it is inferred. HDR10, decoded to display sRGB. Only the bar's rows are shown; the page
behind it is empty and black there in every one of the 612 frames.

**LiquidGlass.** The library at `c477c26c` (its glass is that of `d2ec25e2`; only the scene and the capture tool differ, and they follow in a later update) with the Clock scene's icons drawn, rendered on the desktop GPU (Skia) at a fixed 60 fps from the
touch log. The icons and labels are our own drawings in the system font of the PC, so the letters differ from iOS's.

**Limits.** The recording has its own clock. It was laid over the touch log by the moment the lens crosses the same place in fast
strokes (.87 s and .85 s), so a constant delay between finger and screen, the same for both bars, would not show here; the two are in step
to about 15 ms. This revision does not yet have two later corrections: on iOS the lens squashes when a fast stroke stops, which this clip
leaves out, and its press on the selected tab starts about 80 ms sooner than ours does here. Tapped lenses hang 3 to 18 px lower on iOS;
ours stay level with the bar by decision. The WebP is lossy, the mp4 closer to the frames.
