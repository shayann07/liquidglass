# Light Calm against iOS: the held lens, the join and the bar at rest (26 December 2026)

Source revision: the `p5/light` commits that add this page, on `733d1000`, which is also "before". Backend: desktop JVM, Skia's software
renderer (`:desktop:phoneReplay` with `atlas.replay.raster`; on this scene it reproduces the published Direct3D figures), variant
`calm-light`, 60 frames a second, the sample phone scene at 3 px/dp. Not captured on a phone or on a GPU. The iOS 27 recordings are private:
only numbers measured from them appear here.

The first picture's lower row and the figures marked † are from the joined tip `11fb03d7`, which also has the dark lens's new motion (#247): both appearances
share it. The other "after" figures were read on `p5/light` before that join. The join moved the held lens in two ways: while it travels towards the
search button it is 340-345 px wide where it was up to 380, and its height has its own spring. The two resting frames of the second picture are the same to the pixel.
Its length has since been put right on `p7/landing`; figures marked ‡ are from there.

![Our renders before and after: the light lens held on the last tab, on the middle tab, and on the last tab after a longer hold](light-rows.png)

*Our renders only; top before, bottom after (`11fb03d7`). From the left: held on the last tab as the lens arrives (IMG_7049 37.6 s, frame 114), on the middle tab
(39.64 s, frame 236), and on the last tab 2.5 s into a hold (IMG_7048 44.50 s, frame 198). Linux CPU renders; labels in DejaVu Sans.*

## What changed

- **Join.** It no longer gives way to the held lens: it stays open under it and closes after the finger lifts, as on iOS.
- **Lens outline.** A thin dark line outside the glass (`outerContour` -0.27, floor 0.08, **fitted**), drawn where the bar's is. It was a line inside the
  glass at the ends only.
- **Past the bar's edge** the lens shows a faint grey with a rainbow in it, and a line of the page is smeared over about twelve rows. **Fitted** to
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

## The search button's line under a joined lens

A held lens that joins the button through a neck (`GlassTabBarAccessory.lensFusion` above 0, as the Material 3 `NavigationBar` sets it) drew its own dark line round
the button as well, whichever tab was held. `7e33ade4` keeps it to the lens and the neck. The phone scene leaves `lensFusion` at 0, as iOS does, so the fault was never in
the other pictures and figures of this page: 46 replayed frames are the same to the pixel before and after the fix.

| Button's line, darkest pixel by angle, IMG_7049 37.6 s | Crown | 45° up | Far side | 45° down | Foot |
| :-- | --: | --: | --: | --: | --: |
| iOS 27 | 251 | 214 | 178 | 212 | 242 |
| Joined lens, before the fix | 203 | 170 | 127 | 168 | 202 |
| Joined lens, after | 250 | 219 | 178 | 217 | 242 |
| Phone scene, `lensFusion` 0 | 250 | 219 | 178 | 217 | 242 |

![The search button beside a held lens, before and after the fix](button-line.png)

*Our renders only, twice the size; top `e600645f`, bottom `11fb03d7`. Left the middle tab held (frame 236), right the last tab (frame 114). The phone scene with `lensFusion` set to
12 dp, which iOS does not have, on a Linux CPU. Not scored against iOS: the neck itself.*

## Scores

Levels are display sRGB luma, 0 to 255; pixels are scene pixels; "ink" is darkness summed across the line, in levels px.

| Reading | iOS 27 | Before | After |
| :-- | --: | --: | --: |
| Join's height under the held lens, IMG_7048 43.70 / 44.37 / 44.53 s, px | 71 / 94 / 106 | 3 / 26 / 39 | 85 / 93 / 25 ‡ |
| Join's darkest pixel, left arm / throat / right arm (12 frames, IMG_7049) | 195 / 238 / 194 | 219 / 232 / 210 | 212 / 238 / 200 † |
| Join's ink, same | 155 / 63 / 163 | 142 / 100 / 140 | 150 / 74 / 146 † |
| Lens length on the middle tab, px | 353-354 | 347 | 351-354 |
| Lens length arriving on the last tab, IMG_7049 37.5 / 37.6 s, px | 361 / 349 | 381 / 348 | 359 / 344 ‡ (343 / 341 †) |
| Its width over that drag, rms | | | 5.4 ‡ (10.8 †) |
| Rainbow beside the search button, above / below (ring chroma, 37.6 s) | 5.3 / 5.0 | 1.2 / 0.8 | 3.9 / 3.4 † |
| Lens's crown, red minus blue | 0 to -3 | +11 to +13 | 0 † |
| Lens over the search button: outline off iOS's on three rows, px (gate 6) | | 5 / 4 / 5 | 7 / 2 / 3 ‡ (4 / 2 / 3 †) |
| Same, darkest pixel minus iOS's (gates 7 / 10 / 10) | | +17 / +10 / +22 | +14 / -16 / +7 ‡ |
| Page line inside the lens above the bar: rows / darkest / ink (six frames) | 12 / 227 / 161 | 2 / 235 / 49 | 12 / 232 / 141 † |
| Contour at 50-80 degrees off the pole, darkest pixel, most it is off iOS's | | 16 | 5 |
| Contour profile, rms over the back button's outline, light / dark | | 7.8 / 14.0 | 3.3 / 4.9 |
| Toolbar pill over 89 lab stills, left cap rms, light / dark (gate 6) | | 22.0 / 15.6 | 7.6 / 7.5 |

The toolbar pill's first figure was mostly the test scene: it had the pill 1 px low and 2 px too wide. With the scene's scoring window corrected,
the old renders score 9.4 / 11.3.

Two rows turned out to be no difference: the round button's rim poles (iOS 96-98 at rest, ours 98; the earlier reading took a moving frame) and the
lift just inside that rim (within one level on every row).

## Still different

- The join's left arm is 17 levels paler at its darkest pixel, at nearly the same total darkness: iOS's line is narrower there.
- The lens over the search button is 14 levels too light on the upper row, over its gate of 7. The middle row's -16 is within its gate, which asks only that the
  line is there: ours is one pixel wide and iOS's four, so its darkest pixel depends on where between two pixels it falls. Summed across the line iOS's is the
  darker, 163 levels px against 109. The upper row's outline reads 7 px off where it read 4 because two dips one level apart changed places; the profiles agree
  within 2 levels.
- As the lens arrives on the last tab it is 2 to 5 px shorter than iOS's.
- On the last tab the lens ends 5 px beyond iOS's in one hold and 9 px short in another; the finger's place is inferred in both.
- After the lift the opening over the search button closes about two frames early in the replay: 25 px at IMG_7048 44.53 s where iOS's is 106 and still 37 at 44.57 s. It
  is not a neck: on iOS it is the lens itself, still lying over the button. The lens does not leave too soon: timed from the bar's own shrink, its glass above the
  bar is gone within 4 to 9 ms of iOS's in both releases of the recording. The replay's inferred finger lifts about 14 ms early and holds the lens 17 px short.
  With the lift 14 ms later and the finger 23 px further the lens's end follows iOS's within 5 px over the next three frames; the opening is 61 px at 44.53 s and closes about a frame early; the opening under the hold is then 75 px, iOS's 91.
  A join stretched after the lift matched the heights and was taken back: it drew a neck iOS does not have.
- The light pill's grey comes back 27 ms after the bar's shrink is half done; iOS's 79 and 81 ms, in the same two releases.
- The toolbar pill's ends are 1.5 levels over the gate, which is fair: two iOS stills of one page are identical.
- Below full render scale the contour still has the older, wider profile.
