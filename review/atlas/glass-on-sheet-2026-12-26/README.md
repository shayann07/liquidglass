# A control on a glass sheet: 26 December 2026

![The segmented control on the planets app's sheet, before and after, in light and dark](sheet.webp)

*Pixel 7, Android 17, release builds, `screencap`, the sample's planets app with its fact sheet open. "Before" is the branch without the change.*

A segmented control inside a glass sheet bent the sharp page behind the sheet at its rim, because all glass sampled the
recording of the page. In light appearance that was a ragged dark streak. Glass that lies on the glass of an overlay (a sheet, a dialog, a
menu) now samples that glass over the page.

What changed besides the streak: the control takes its colour from the sheet. In light it is whiter than before, in dark a little lighter.

## Cost

GPU time per frame while the sheet is dragged (`FrameMetrics.GPU_DURATION`), glass resolution pinned at 0.5625, one build with a
switch that turns only this off, three runs each in turn, four drags a run. Measured:

| Appearance | Frames, on / off | Median on | Median off |
| :-- | --: | --: | --: |
| Light | 611 / 607 | 45.4 ms | 45.9 ms |
| Dark | 721 / 704 | 35.5 ms | 36.3 ms |

No cost that these runs can tell from noise. The build with the switch was for measuring only and is not in the repository.

## Test

`GlassInFrostedGlassTest` puts a bar, a button and a container on a frosted sheet over a striped page, in light and dark, and compares
the stripes left in their rims with the sheet's own.

## Limits

- Glass on glass on the page itself, a menu opened over a sheet, and the dimming under a sheet still sample the bare page.
- One phone, one app. No comparison with iOS was made for this.
