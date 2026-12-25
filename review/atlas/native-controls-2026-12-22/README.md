# Slider and Switch on iOS 27's own numbers (#205, #247)

| | before | after |
| :-- | :-- | :-- |
| slider, dark | ![](before-slider-dark.png) | ![](after-slider-dark.png) |
| slider, light | ![](before-slider-light.png) | ![](after-slider-light.png) |
| switch, light | ![](before-switches-light.png) | ![](after-switches-light.png) |
| switch, dark (not changed) | | ![](after-switches-dark.png) |

**Source.** "Before" is the Material 3 module of `main` at `e1222adc`. "After" is the same with this change's `Controls.kt` and
`GlassKnob.kt`, as merged by pull request 253; the glass library itself was still `main`'s in both. Our own renders; backend and
method below, limits at the end.

**Method.** `GlassNativeControlsTest` (`liquidglass-material3`, jvmTest): the desktop Compose test host, Skia software
backend, 3 px per dp as on the iPhone, a 778 px track on a (28, 28, 30) card or on white, manual test clock, at rest. The fill is
Material's baseline primary, the scheme these frames use.

**Against iOS 27** (build 24A5430a, two sliders in Settings: lossless 1170 x 2532 stills, dark, at rest; both read the same):

| | iOS | before | after | label |
| :-- | --: | --: | --: | :-- |
| thumb, px | 111 x 72 | 71 x 48 | 110 x 72 | measured |
| track thickness, px | 18 | 12 | 18 | measured |
| unfilled track on the card | 51, 51, 53 | 60, 59, 62 | 51, 51, 52 | measured; colour and alpha chosen (one ground) |
| shade on the fill 1 / 7 / 13 / 19 px beside the thumb, % | 5.0 / 3.3 / 1.9 / 0.8 | 8.5 / 1.5 / 0 / 0 | 4.8 / 3.1 / 1.6 / 0.7 | fitted |

**Light appearance** (Safari's web controls on iOS 27; colours only, their sizes are not native):

| | iOS (Safari) | before | after |
| :-- | --: | --: | --: |
| switch on | 51, 200, 89 | theme primary | 51, 200, 89 |
| switch off | 197, 197, 199 | 219, 218, 219 | 197, 197, 199 |
| slider, unfilled on white | 229, 229, 229 | 219, 218, 219 | 229 +- 2 |

**Limits.** Software renders, not device captures. No native slider is recorded held, dragged or in light, and no native light
switch: the thumb staying put while held is Safari's behaviour, and the light colours are Safari's. The fill stays the scheme's
primary; iOS fills with the app's tint, whose default blue reads (1, 145, 253) dark and (0, 136, 255) light. The Material 3
pictures in `docs/assets` predate this change.
