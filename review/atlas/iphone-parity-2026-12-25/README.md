# The dark tab bar's remaining iPhone rows (#247): 25 December 2026

Desktop GPU replays of the sample's phone scene at 3x, `GlassTabBarStyle.Calm()`, dark, against the iOS recordings docs/2, LOLL8185 and
IMG_6756 at the same timestamps. The recordings are private: only our renders and the numbers are here. Not checked on a phone.
Section 3's "after" is the final code (7ef5fba5). Sections 1, 2 and 4 were rendered earlier on this branch, before the swing described in section 3 was
removed and the no-shader work (#65) was merged; neither is meant to change them, and they were not rendered again.
"Before" is `bb219a14`. The figures are Compose's; the ports got the shaders and the selector rules on 26 December.

## 1. Text at the bottom edge

![Before above, after below](dark-bar-bottom-edge.png)

*Our renders, docs/2 at 0.5 s: before above, after below. The names are placeholders.*

iOS shows the page from further inside the bar in its last ten pixels, upside down and soft. Ours ran the text straight through. The dark
bar now rests on `GlassRestMap.Measured`, and its soft copy stays soft up to the outline. Contrast of the text (standard deviation of
luma, x 260-590):

| Row | 633 | 634 | 635 | 636 | 637 | 638 |
| :-- | --: | --: | --: | --: | --: | --: |
| iOS | 2.2 | 7.7 | 7.4 | 6.8 | 5.6 | 4.5 |
| Before | 7.7 | 7.7 | 8.0 | 8.1 | 8.1 | 8.1 |
| After | 7.4 | 9.3 | 10.2 | 9.4 | 8.5 | 1.3 |

The contrast is no closer; what changed is that the text is mirrored, as on iOS. Text detail in the bar, ours over iOS: 1.21 before,
0.93 after; below it 1.06 and 0.98. Resting bar and pill levels are unchanged (+1 and -3); the held lens went from -2.1 to -3.1.

## 2. Throws at the end wall (#95)

Most of the reported 13-44 px was the replay's inferred finger: it let go with our lens 100-145 px behind iOS's in the fast throws. With the
finger refitted so that our held lens runs along iOS's (within about 25 px), how far the trailing edge passes its rest, in px, and the rms
difference over the landing:

| Throw, lift speed (slots/s) | iOS | Before | After | rms before | rms after |
| :-- | --: | --: | --: | --: | --: |
| 2.22 s, 6.8 | 41 | 47 | 42 | 4.6 | 2.1 |
| 7.75 s, 4.2 | 8 | 56 | 12 | 31.5 | 6.2 |
| 9.89 s, 15.8 | 37 | 52 | 34 | 14.0 | 3.4 |
| 12.44 s, 9.1 | 34 | 48 | 32 | 7.0 | 2.9 |
| 14.89 s, 11.9 | 38 | 62 | 39 | 17.9 | 1.0 |
| 16.82 s, 16.0 | 26 | 28 | 37 | 5.0 | 12.8 |
| 25.62 s, 7.3 | 38 | 43 | 34 | 3.8 | 2.6 |
| 28.66 s | 2 | 10 | 15 | 4.2 | 6.7 |
| 33.30 s, 17.2 | 39 | 35 | 35 | 3.6 | 4.6 |
| **Mean** | | | | **10.2** | **4.7** |

Both columns use fitted fingers, "before" an earlier fit than "after", so a few px of a single row's difference can be the finger's. Two throws got
worse, 16.82 and 28.66 s, by 8 and 3 px rms. A tenth throw, 23.29 s, is left out: there the fitted finger still has our lens 110 px ahead of iOS's
before the throw begins. Peaks are read from the pose trace over the samples the recording gives, up to the next touch.

## 3. The held lens's crown and width (#238)

![Before left, after right](held-lens-crown.png)

*Our renders, a lens held still between two tabs (LOLL8185 24.4 s): before left, after right.*

| Lens held still, LOLL8185 24.4 s | iOS | Before | After |
| :-- | --: | --: | --: |
| Flat run of the crown (within a pixel of its top) | 137 | 163 | 148 |
| Full width | 349 | 339 | 347 |
| Width of the part standing over the bar | 206 | 204 | 202-203 |
| Height | 219 | 219 | 219 |

The full width is closer; the part over the bar is a pixel or two narrower than before, further from iOS's, because the bowed crown falls away
earlier.

The swing is not done and nothing of it ships. iOS's lens rises 5-8 px past its height for about 0.15 s at 21.8, 23.7 and 27.9 s of
LOLL8185 and 42.3 s of IMG_6756. A lightly damped spring on the lens's speed was tried at two strengths and removed: it made
no real difference to the height and missed two of the four moments.

| Height against iOS, px rms | Before | Now, no spring | Spring .12 | Spring .45 |
| :-- | --: | --: | --: | --: |
| LOLL8185, five windows | 3.11 | 3.29 | 3.28 | 3.35 |
| IMG_6756 42.0-42.7 s | 6.12 | not rendered | not rendered | 5.97 |
| IMG_6756 46.0-46.8 s | 11.09 | not rendered | not rendered | 10.57 |

So the new crown and width cost 0.2 px on LOLL8185 (at 22.5-23.3 s the lens now stands 2-3 px too tall while it moves).

At 21.8 and 42.3 s the spring left ours at 219-221 px where iOS's reaches 225-228. There iOS's lens has just left the bar's end: it is 207-210 px tall at 1.8 slots a second,
against 216 at the same speed on its way to the other end. That points to a squeeze the wall leaves in the lens, which was not tried.

## 4. The fringe of a new hold (#107)

![Before left, after right](hold-fringe.png)

*Our renders of a hold on Keypad: before left, after right; 0.1 s after the lens forms above, settled below. Only the fringe differs; both
have the new outline.*

Warm pixels (red 30 over blue) in x 640-1100, y 420-690 of IMG_6756:

| Time | 34.83 s | 34.90 s | 34.98 s | 35.05 s | 35.17 s | 35.3 s | 36.0 s |
| :-- | --: | --: | --: | --: | --: | --: | --: |
| iOS | 231 | 532 | 600 | 496 | 340 | 328 | 380 |
| Before | 4 | 8 | 9 | 9 | 9 | 9 | 9 |
| After | 286 | 603 | 711 | 611 | 435 | 435 | 435 |

The amount matches, the place only partly: iOS also colours the lens's far cap over the search button, ours only the top and bottom rims.

## 5. Letting go: one squashed body, dark in time (#95)

![Before left, after right](throw-landing.png)

*Our renders of the throw let go at 16.737 s of docs/2: before left, after right, from 0.013 s to 0.31 s after the lift.*

When iOS's lens is thrown at the bar's end it is one body: it is squashed flat, darkens within a quarter of a second, springs taller than
the resting pill and settles. Ours kept the lens's outline at about 186 px while a smaller dark patch appeared inside it.

| Median of nine throws at the right end | iOS | Before | After |
| :-- | --: | --: | --: |
| Dark fill 0.2 s after the lift, levels under the bar | 18 | 14 | 18 |
| Fill reaches 20 of its 22 levels at | 0.25 s | 0.35 s | 0.27 s |
| Fill against iOS over 0.1-0.6 s, levels rms | 0 | 2.8 | 2.0 |
| Dark pill's height at 0.10-0.14 s | 143 | 147 | 140 |
| Dark pill's height at 0.28-0.36 s | 177 | 166 | 170 |
| Dark pill's height at 0.56-0.62 s | 160 | 163 | 158 |

How far iOS's lens is squashed depends on how long it was held. Five of six throws let go within 0.36 s of the touch leave the pill 97-128 px
at its lowest; the others, held 0.47 s or more, leave it 141-165 px at 0.13 s. Ours is squashed by 7 for the first and 2.5 for the second.
Height against iOS, px rms (and mean, ours less iOS's):

| Throws | Time | Right end, before | Right end, after | Left end, before | Left end, after |
| :-- | :-- | --: | --: | --: | --: |
| Quick | 0.1-0.2 s | 24.5 (+22.9) | 9.3 (+3.1) | 46.1 (+36.8) | 25.4 (+5.9) |
| Quick | 0.1-0.6 s | 13.1 (+3.6) | 9.6 (-0.6) | 27.4 (+14.8) | 17.5 (+1.8) |
| Held | 0.1-0.2 s | 6.7 (-0.8) | 14.7 (-0.5) | 13.5 (+5.6) | 14.4 (-0.8) |
| Held | 0.1-0.6 s | 9.9 (-4.6) | 12.5 (-5.5) | 8.7 (+1.6) | 10.3 (-3.4) |

Quick throws are closer. Held throws are not closer in height: "before" the reading is of the lens's full-height outline, and what they gain is
one body that is dark in time. There are three quick and six held throws at the right end, three and seven at the left. At the left end the
height is read from the pill's top edge beside the icon, and heights above 171 px cannot be read there.

The trailing edge is as in section 2 (4.7 px rms at the right end). At the left end ours passes its rest by 41-42 px where iOS's passes it by
30-32. The former fade rate, 12/s, was read on one throw with a replay finger that ran behind iOS's lens. "Before" is 7ef5fba5. A lens let go
still was not changed: its fill runs 30-40 ms behind iOS's, and it does not dip 4-6 px as iOS's does. A lens let go while moving onto the
middle tab has no end to meet and still narrows too slowly: 0.18 s after the lift at 6.791 s its left edge is 30 px further out than iOS's.
Not checked on a phone.
