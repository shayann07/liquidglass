# Light Calm: the bar's outline and its join to the search button (25 December 2026)

Source revision: the `p3/light247` commits that add this page, on `p3/integ3-next` `1a093c36`. "Before" is that revision (its
frames equal `bc7a683b`'s). Backend: desktop JVM, Skia on Direct3D (`:desktop:phoneReplay`, variant `calm-light`, and
`calm-light+flat=` for the flat pages), 60 frames a second, the sample phone scene at 3 px/dp. Not captured on a phone. The
iOS 27 recordings are private: only numbers measured from them appear here.

![Our renders before and after: the join, the bar's end over three pages, the held lens](light-outline.png)

*Our renders only; top before, bottom after. From the left: the join to the search button while held, the bar's left end over an
avatar on the keypad page, over grey 128 and over (112, 175, 240), and the held lens on Contacts.*

![Our renders: the join forming, before and after](join-forming.png)

*Our renders only; top before, bottom after. The bar growing into the search button after a touch, 0 / 33 / 50 / 67 / 83 / 133 / 533 ms
from the first frame shown.*

## What changed

- **Outline.** The light contour measured on iOS 27's navigation buttons (`outerContour` -0.30, floor 0.13), just outside the
  glass, replaces a line 1.5 px inside it (`edgeShadow` 0.12, `capEdgeShadow` 2). Measured values, nothing refitted.
- **Join.** 6 dp wide while pressed, was 9.4. Fitted: two circles joined by the shader's own smooth minimum, on iOS's outline in five
  frames (IMG_7049 36.9 to 39.64 s), give 18.4 / 18.8 / 18.5 / 19.0 / 18.9 px with 0.5 px rms left. The same fit reads our 28.2 px as
  30.1 to 30.9, so 18 px is the nearest whole dp. The old width had been fitted against the line inside the glass.

## Scores

Levels are display sRGB luma, 0 to 255; pixels are scene pixels.

| Reading | iOS 27 | Before | After |
| :-- | :-- | :-- | :-- |
| Join's height, left arm / throat / right arm, mean of 12 held frames (IMG_7049 36.9-39.9 s) | 98.5 / 56.3 / 93.2 px | 88.4 / 59.7 / 84.3 | 98.3 / 58.2 / 93.1 |
| Join's line, darkest pixel, same places | 195 / 238 / 194 | 226 / 239 / 204 | 219 / 232 / 210 |
| Join's line, darkness summed over 7 rows | 155 / 63 / 163 | 88 / 47 / 145 | 143 / 100 / 140 |
| Bar's ends over white, two pixels outside the edge (IMG_7049 48.85 s) | 178-180, 215-219 | 255, 255 (173 inside) | 179, 217 |
| Bar's straight runs, above / below | 246 / 242 | 243 / 247, inside the edge | 245 / 243 |
| Levels taken off a coloured page at the bar's end, first / second pixel (IMG_7049 36.0 s, avatar) | 82 / 40 | 0 / 0 | 76 / 38 |
| The same over blue cards, red / green / blue, first pixel (IMG_7048 74 and 90 s) | 48 / 75 / 98 | 0 | 76 / 76 / 76 |
| Second pixel | 22 / 26 / 30 | 0 | 38 / 38 / 38 |
| Resting pill's side edge, 10-90 % width | 1.0 px | 1.6 px | not changed |
| Page separator refracted inside the held lens: row, level (item 97) | 455, 227 | 456, 235 | 456, 235 |
| Top band of the held lens, mean over iOS / rms (held and dragged, item 104) | - | +7.0 / 9.99 (drag) | +6.8 / 9.83 |
| Whole light hold replay, all bands | - | 5.30 levels rms | 5.14 |
| Colour in the held lens's rim beside the search button, mean chroma, upper right / lower right (item 51) | 5.3 / 5.0 | 1.2 / 0.9 | not changed |
| Held lens over the search button (IMG_7048 38.5-38.7 s, gate 107.5), outline position off iOS's on three rows | 0 | 7 / 0 / 2 px | 1 / 0 / 0 |
| The same, darkest pixel over iOS's (gate 7 / 10 / 10) | 0 | +10 / +13 / +19 | +13 / +11 / +24, still failing |
| Dark `Calm`: a hold (133 frames) and at rest (25) | - | - | pixel-identical |

Away from the lens the join forms and parts without a jump: after a touch its height goes 0, 27, 41, 46, 49, 51 px frame by frame (before: 0, 14, 37,
46, 50, 53), and after a release in mid-bar 53, 49, 33, 0. In iOS's take it goes 8, 25 px in the first two frames.

Which presets it reaches: the pressed join's width is keyed on a bar without a highlight. Of the library's presets that is
`Calm(dark = false)` and `CalmClear(dark = false)` only, and both draw this outline; a test pins the list.

## Limits

- The join's outline is outside its gate of 5 levels: the darkest pixel is 24 and 16 levels paler than iOS's along the arms and 6
  darker at the throat, where ours also sums to 100 against 63. On the ends' diagonals it is 7 to 19 paler. iOS's line is more
  concentrated there for nearly the same total darkness; that shape belongs to `outerContour` in every style.
- The top band stays open. iOS smears the refracted page separator over about 12 rows (227 at the darkest, 161 summed), ours
  draws it in 2 (235, 48 summed). It needs a wider source footprint at the lens's crown, which the dark lens shares.
- The held lens keeps its own outline. Where it hangs over the page, 10 to 40 degrees off its crown, iOS shows 218 to 240 and
  ours 241 to 253. `outerContour` draws nothing on the held lens.
- Our lens's crown line is faintly yellow (red minus blue +13) where iOS's is neutral, and iOS's rainbow beside the search
  button is broader. Both come from the shader's spectral rim.
- Released on the last tab (IMG_7048's hold), the join opens under the lens to 36, 37 and 27 px for three frames and then parts;
  before, a line was drawn across it and it read 3, 4 and 11. iOS shows it open under the lens through the whole hold.
