# The search button beside the tab bar, and the resolution rule: 26 December 2026

![The search button while the first tab and the tab beside it are held, before and after, light and dark](hold.webp)

*Pixel 7, Android 17, release builds, `screenrecord`, the sample's planets app, the same touches. "Before": a second rim, dark dashes at the top
and bottom, a cut or soft icon. "After": none of these in any frame of the four recordings.*

## Two causes

- The dark outline was 2.5 pixels of the glass's own layer. When adaptive resolution (#250) lowers that layer's scale, the line grows. On the
  desktop its sum went from 67 at full resolution to 77, 105, 141, 189 and 234 at 0.75, 0.5625, 0.42, 0.32 and 0.25. It
  is now 2.5 screen pixels at any scale.
- The line does look fainter at a lowered scale, because the bright rim beside it runs into it when the layer is stretched. The sums are now
  48, 37, 22, 9 and -18. The full-resolution picture shrunk to those scales and stretched back gives 42-45, 31-35, 17-22, 3-7 and -15 to -9.
- The bar, and the held lens above it, painted their copy of the button's outline over the button. Each glass now leaves the other's part to
  it, except where the two join.

## At rest

![The bar's end and the button in the last moving frame and at rest, light and dark](rest.webp)

*The same phone with the later rule below. The scale this process had learned was 0.32.*

While glass moves at a lowered scale its rim is soft. 600 ms after the last frame it is drawn once more at full resolution, and the next
movement starts at the lowered scale from its first frame. The step from one picture to the other can be seen when one looks for
it: the thin outline appears.

## The rule

The rule asked Android whether a frame missed its deadline. That deadline moves with the backlog: 83 ms while frames took about 80, so few
counted as late. It now compares GPU time with a 60 Hz frame (16.7 ms). It does not judge the first 300 ms of a movement: this phone's GPU
needs that long to raise its clocks, and frames took three to five times as long until then, at 0.25 as at 1. All thresholds are authored.

Measured with `FrameMetrics` (tabs) and `gfxinfo` (sheet), median of the total frame time. "Before" is a release build without the
change. The tab figures "before" are from a build that began every movement at full resolution, the figure the change had to beat.

| | Before | After |
| :-- | --: | --: |
| First tab change after a start | 82-98 ms | 26 ms light, 37 ms dark |
| Later tab changes | 27-38 ms | 17 ms |
| Tab change after a 5 s pause | 73-74 ms | 26-37 ms |
| Dragging the sheet, light | 18 ms, 2.3 % late | 19 ms, 1.9 % late |
| Dragging the sheet, dark | 53 ms, 11.4 % late | 21-26 ms, 1.6-1.9 % late |

The process ended at 0.32 to 0.42 of full resolution. At 0.5625 a warm frame of the first tab change still took 32 ms of GPU time.

## Tests

`GlassLoweredScaleTest` (outline at every scale, the button with and without a bar beside it, both holds) and `GlassQualityGovernorTest`.

## Limits

- One phone, one app, one or two runs a figure. The first tab change is one per start: its spread is not known.
- The frame log came from a measuring build that is not in the repository.
- Not measured: a tablet with a weak GPU, or a phone that reports no GPU time.
