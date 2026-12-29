# Qt Quick on macOS (Metal): 28 December 2026

The dark bar of `ports/qt/examples/pyside/main.py --grab` over the page's text, in three versions of the wide tone kernel.

![Three pairs of bars, one version above the other: repeated letters, a nearly black patch, an even grey](bars.png)

*Our renders, taken with `QQuickWindow.grabWindow`. From top to bottom: `79803a75`, `f843b365`, `8202095e`. Left: at the start. Right: after scrolling 150 px.*

| Version | What the bar shows | Mean grey | Spread | Whole window |
| :-- | :-- | --: | --: | :-- |
| `79803a75` | every letter behind it repeats | 172 | 21.0 | [picture](before-79803a75.png) |
| `f843b365` | no repeats, but a nearly black patch with stepped edges | 114 | 51.9 | [picture](fault-f843b365.png) |
| `8202095e` | even, no repeats | 176 | 16.6 | [picture](after-8202095.png) |

`f843b365` divided the blurred colour by its alpha, so a little black text on the example's transparent page counted as full black.
`8202095e` adds the backdrop colour for the transparent part, and its example checks the bar's spread.

macOS 26.7.3, Intel Core i7, AMD Radeon Pro 5300M, PySide6 6.12.1, 412 × 860 at device pixel ratio 2, `QQuickWindow.grabWindow`.
OpenGL 4.1 on the same Mac gives the same result: 176 and 16.7 for `8202095e`, all 10 checks pass on both.

Not checked: Apple silicon, a page with an opaque background, frame timing.
