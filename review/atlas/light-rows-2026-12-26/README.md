# Light Calm against iOS: the held lens, the join and the bar at rest (26 December 2026)

Source revision: the `p5/light` commits that add this page, on `733d1000`, which is also "before". Backend: desktop JVM, Skia's software
renderer (`:desktop:phoneReplay` with `atlas.replay.raster`; on this scene it reproduces the published Direct3D figures), variant
`calm-light`, 60 frames a second, the sample phone scene at 3 px/dp. Not captured on a phone or on a GPU. The iOS 27 recordings are private:
only numbers measured from them appear here. The "after" frames and figures are from one step
before the last: the grey under the lens's crown now starts 4 px nearer the edge, which moved no pixel by more than 4 levels in five frames.

![Our renders before and after: the light lens held on the last tab, on the middle tab, and on the last tab after a longer hold](light-rows.png)

*Our renders only; top before, bottom after. From the left: held on the last tab, on the middle tab, and on the last tab 2.5 s into a hold.*

## What changed

- **Join.** It no longer gives way to the held lens: it stays open under it and closes after the finger lifts, as on iOS.
- **Lens outline.** A thin dark line outside the glass (`outerContour` -0.27, floor 0.08, **fitted**), drawn where the bar's is. It was a line inside the
  glass at the ends only.
- **Past the bar's edge** the lens shows a faint grey with a rainbow in it, and a line of the page is smeared over eight rows. **Fitted** to
  IMG_7049 37.6 and 39.64 s and IMG_7048 38.6-44.4 s, all over a white page. **Authored:** it scales what is seen, so a dark page takes less.
- **Contour profile**, every style with an outer contour except the Control Center tile: **measured** on two lossless stills of Safari's back button.
- **Lean** on the last tab, 3.6 dp (was 4.9; **fitted**).
- **Bar at rest** on the measured rest map, as dark Calm's.

## The resting pill's blur

![Our renders: the resting pill over page text, dark and light, before and after](resting-pill.png)

*Our renders only, twice the size; top before, bottom after. Left dark `Calm()`, right the App Store scene in light.*

iOS's pill blurs what it lies on, in both appearances. Ours now takes seven samples a pixel, a centre and one ring, where it took five close
together. Page text under it keeps 0.34 of the contrast it has in the dark bar beside it, was 0.81; iOS 0.21 (docs/2 0.4 s). Large text shows a faint
double image that iOS has not. Nineteen samples gave 0.26 without it and were left out for their cost. Frame time was not measured.

## Scores

Levels are display sRGB luma, 0 to 255; pixels are scene pixels; "ink" is darkness summed across the line, in levels px.

| Reading | iOS 27 | Before | After |
| :-- | --: | --: | --: |
| Join's height under the held lens, IMG_7048 43.70 / 44.37 / 44.53 s, px | 71 / 94 / 106 | 3 / 26 / 39 | 93 / 110 / 53 |
| Join's darkest pixel, left arm / throat / right arm (12 frames, IMG_7049) | 195 / 238 / 194 | 219 / 232 / 210 | 212 / 238 / 200 |
| Join's ink, same | 155 / 63 / 163 | 142 / 100 / 140 | 150 / 74 / 146 |
| Lens length on the middle tab, px | 353-354 | 347 | 351-354 |
| Rainbow beside the search button, above / below (ring chroma, 37.6 s) | 5.3 / 5.0 | 1.2 / 0.8 | 4.5 / 3.4 |
| Lens's crown, red minus blue | 0 to -3 | +11 to +13 | 0 |
| Lens over the search button: outline off iOS's on three rows, px (gate 6) | | 5 / 4 / 5 | 4 / 2 / 3 |
| Same, darkest pixel minus iOS's (gates 7 / 10 / 10) | | +17 / +10 / +22 | +11 / -8 / +11 |
| Page line inside the lens above the bar: rows / darkest / ink (six frames) | 12 / 227 / 161 | 2 / 235 / 49 | 8 / 232 / 119 |
| Contour at 50-80 degrees off the pole, darkest pixel, most it is off iOS's | | 16 | 5 |
| Contour profile, rms over the back button's outline, light / dark | | 7.8 / 14.0 | 3.3 / 4.9 |
| Toolbar pill over 89 lab stills, left cap rms, light / dark (gate 6) | | 22.0 / 15.6 | 7.6 / 7.5 |

The toolbar pill's first figure was mostly the test scene: it had the pill 1 px low and 2 px too wide. With the scene's scoring window corrected,
the old renders score 9.4 / 11.3.

Two rows turned out to be no difference: the round button's rim poles (iOS 96-98 at rest, ours 98; the earlier reading took a moving frame) and the
lift just inside that rim (within one level on every row).

## Still different

- The join's left arm is 17 levels paler at its darkest pixel, at nearly the same total darkness: iOS's line is narrower there.
- The lens over the search button is 11 levels too light on two of three rows. With the older lean it passed there and stood 6 to 8 px off instead.
- The page line inside the lens covers 8 rows where iOS's covers 12.
- On the last tab the lens ends 5 px beyond iOS's in one hold and 9 px short in another; the finger's place is inferred in both.
- After the lift iOS's lens stays formed about 50 ms longer.
- The toolbar pill's ends are 1.5 levels over the gate, which is fair: two iOS stills of one page are identical.
- Below full render scale the contour still has the older, wider profile.
