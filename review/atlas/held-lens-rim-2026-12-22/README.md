# Calm held lens and rim: the line, the colour fans, the bar's ends (24 December 2026)

Source revision: the `p3/rim247` commits that add this page, on `main` `e1222adc`. "Before" is `f17340a5`, whose dark
material is the same as `main`'s. Backend: desktop JVM, Skia on Direct3D (`:desktop:phoneReplay`, variant `calm`), 60
frames a second, the sample phone scene at 3 px/dp. Not captured on a phone. The iOS 27 recordings are private: only
numbers measured from them appear here.

![Our renders before and after: the held lens on the middle tab and against the last one, and the bar's far end](lens-rim.png)

*Our renders only, brightened 2.2 times so the dark band inside the lens can be read. Rows: before, after, and the bar's
far end while the lens sits at the last tab (4x): speckled before, clean after.*

## Scores

Levels are display sRGB luma, 0 to 255; pixels are scene pixels.

| Reading | iOS 27 | Before | After |
| :-- | :-- | :-- | :-- |
| Held lens over black, line's peak 0 / 10 / 20 / 30 / 40 / 50 degrees off the crown (IMG_6756 35.5 s) | 85 / 49 / 38 / 31 / 22 / 17 | 93 / 87 / 81 / 71 / 58 / 49 | 82 / 52 / 41 / 34 / 28 / 20 |
| Colour at the corners, mean red minus blue: upper left / upper right / lower left / lower right (LOLL8185 21.82 s) | +16 / -23 / -22 / +16 | +19 / +13 / +19 / +17 | +17 / -16 / -14 / +17 |
| Bar's top edge at x = 130 / 140 / 150 / 160 px (IMG_6756 34.2 s) | 456.8 / 455.1 / 453.8 / 453.2 | 455.6 / 453.4 / 452.3 / 452.2 | 457.1 / 455.2 / 454.0 / 453.3 |
| Bar's end, rim at its top / bottom pole | 84 / 82 | 91 / 91 | 81 / 81 |
| Glow 5 / 8 / 11 / 14 px inside the bar's top edge | 42 / 38 / 36 / 34 | 40 / 36 / 34 / 33 | 41 / 38 / 35 / 34 |
| Search button's rim, 18 angles, rms from iOS | - | 2.5 | 2.5 |
| Narrowest waist under the lens at the last tab (JGEY2190 12.45 s / IMG_6756 35.5 s) | 74 / 74 px | 68 / 64 px | not changed |

## Limits

- iOS's fans are finely striated; ours have two steps. iOS's crown changes hue along its length; ours is one warm tone.
- Where the lens crosses the search button iOS shows a blue tint; ours is nearly neutral (it was red).
- The waist is 6 to 10 px narrower than iOS's and its sides are flatter. Not changed: the lens's source map sets it, and
  the same map matches iOS elsewhere.
- One frame per reading, two recordings for the line. The dark appearance only, except the bar's end curve.
