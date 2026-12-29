# The tab bar's grey, 29 December 2026 (#203)

`GlassTabBarStyle.Calm()`'s bar is now the measured in-app material in both appearances. Over black and pale pages it looks as before. Over
colour it lets the page's colour through, as iOS 27's bar does.

![Left: before, right: after. Over coloured cards in dark and light, over a black page and over a white page](before-after.webp)

*Our renders: desktop (JVM, software), 3 pixels per dp, a page with coloured cards. "Before" is `Calm()` at `8027b8b0`. "After" was rendered from the
same values the new `Calm()` has, before it was changed.*

![The sample's phone screens on an Android tablet: dark, light, and a dark page with a card](android14.webp)

*Our captures: `adb exec-out screencap` on a G-Tab C30 (Android 14), release build of `e653b55c`, the lower part of the screen. The names in the list are
made up.*

## Against iOS 27

One still of the App Store on an iPhone 13 against the same render with its colours, mean difference a channel over the bar, in levels of 255
(red / green / blue). The still is private; only the numbers are here.

| Appearance | Before | After |
| :-- | --: | --: |
| Dark | 26 / 13 / 30 | 13 / 9 / 13 |
| Light | 10 / 4 / 20 | 7 / 7 / 8 |

The project owner chose the new grey from pictures beside the iPhone.

## Known difference

Over black type on a white page the dark bar reads 180, iOS 174 to 177 by the lines under it. The earlier fit read 167.

It is not the order of the steps. Stripes of black and white 2 pixels wide, which the blur flattens, read 134 through iOS's glass on a lossless
still. That is the tone of their mean: the blur comes first, then the tone curve, as here. The other order would give 108.
