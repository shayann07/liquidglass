# The dark tab bar's remaining iPhone rows (#247): 25 December 2026

Desktop GPU replays of the sample's phone scene at 3x, `GlassTabBarStyle.Calm()`, dark, against the iOS recordings docs/2, LOLL8185 and
IMG_6756 at the same timestamps. The recordings are private: only our renders and the numbers are here. Not checked on a phone.
"Before" is `bb219a14`. Compose only: the ports' shader copies and selectors do not have these changes.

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

Most of the reported 13-44 px was the replay's inferred finger, which let go 90-150 px behind iOS's lens in fast throws. With the finger
refitted so that our lens runs along iOS's while held, the trailing edge passes its rest by (px):

| Throw | iOS | Before, old finger | Before, refitted | After, refitted | After, rms |
| :-- | --: | --: | --: | --: | --: |
| 2.22 s | 41 | 75 | 47 | 38 | 4.3 |
| 7.75 s, slow | 10 | 55 | 61 | 0 | 13.0 |
| 14.89 s | 38 | - | 77 | 66 | 35.4 |
| 16.82 s | 29 | 48 | 36 | 37 | 5.3 |
| 33.30 s | 40 | 59 | 40 | 38 | 5.8 |

The slow release was the model's own fault and no longer bounces. Mean rms over all nine throws: 11.0 before with the old finger, 9.6 now. The
14.89 s throw is still open: its edge peaks at the same place as iOS's (638 against 641 px) but 0.1 s late. The two "after" columns use a later
finger fit than "before, refitted", so a small part of that difference is the finger's.

## 3. The held lens's height and crown (#238)

The rise is not the wall's: iOS's lens overshoots its height whenever it slows (225 px against a rest of 220 at 21.8, 23.7 and 27.9 s of
LOLL8185, 228 at 42.35 s of IMG_6756). It is modelled as a spring on the lens's speed, 11.4 rad/s, damping .29. The flat run of the crown is
137 px on iOS, 163 before and 143 after, at 24.4 s of LOLL8185. The spring's final strength is authored and has not been scored on a replay yet.

## 4. The fringe of a new hold (#107)

![Before left, after right](hold-fringe.png)

*Our renders of a hold on Keypad: before left, after right; 0.1 s after the lens forms above, settled below.*

Warm pixels (red 30 over blue) in x 640-1100, y 420-690 of IMG_6756:

| Time | 34.83 s | 34.90 s | 34.98 s | 35.05 s | 35.17 s | 35.3 s | 36.0 s |
| :-- | --: | --: | --: | --: | --: | --: | --: |
| iOS | 231 | 532 | 600 | 496 | 340 | 328 | 380 |
| Before | 3 | 7 | 6 | 6 | 6 | 6 | 6 |
| After | 157 | 606 | 691 | 600 | 421 | 421 | 421 |

The amount matches, the place only partly: iOS also colours the lens's far cap over the search button, ours only the top and bottom rims.
