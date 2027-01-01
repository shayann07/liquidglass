# Four controls on iOS beside LiquidGlass (31 December 2026)

![iOS 27 above, LiquidGlass below: a tab bar's lens is dragged across four tabs, then a switch, a slider and a segmented control are held and moved](compare.webp)

[The same film as an mp4](compare.mp4)

**What it shows.** iOS 27.4 above and this library below: the Clock app's tab bar, then a switch, a slider and a segmented control in
Settings, each held and moved. 20 s at 60 fps, dark appearance.

**iOS.** Screen recordings of an iPhone 13, iOS 27.4, turned from HDR into display sRGB. The finger is a scripted touch with a log.

**LiquidGlass.** The library at `ba0b014a`, the slider at `152ba1e7`, rendered on Linux (Skia, on the CPU) from the same touch paths.

**What was edited.** Both rows of a pair are shown at one scale, but the pairs are not: the switch and the slider are enlarged. Each row's
own ground is moved to one grey, `#1C1C1E`, by the same number of levels, so the tab bar, recorded on black, looks lighter in both rows than
on a phone. The Settings page's text, hairlines and card corner around the controls are removed. On iOS the switch's shadow ends at its card's
edge; it is faded out there. Our switch runs 12 frames earlier and our slider 2 than their touch logs say, because those logs began at the
iPhone's first visible change. A constant delay between finger and screen would therefore not show here.

**What still differs.**

- At the far right of the slider's drag ours stands one step further for about 0.7 s; before and after that both are on the same step. A dot under
  the held lens sits a little higher and flatter in ours.
- Our switch's track turns grey earlier in the drag.
- The rims and the bent colours in the held lenses are close, not equal ([#272](https://github.com/shayann07/liquidglass/issues/272)).
- Our words look heavier: they are set in Inter, iOS's in San Francisco.
- The rest is in the milestone [2.0.1](https://github.com/shayann07/liquidglass/milestone/3).

The earlier comparison, with a drag and three taps on the tab bar, is [here](../ios-side-by-side-2026-12-27/README.md).
