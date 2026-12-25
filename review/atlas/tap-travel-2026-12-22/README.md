# Calm taps: travel, landing recoil, height (25 December 2026)

Source revision: `7071a0fe` on `p3/taps247`, from `bc7a683b`. "Before" is `main` `e1222adc`'s selector, the
same as `bc7a683b`'s. Backend: desktop JVM, Skia on Direct3D (`:desktop:phoneReplay`, variants `calm` and `appstore`), 60 frames a
second, 3 px/dp. Not captured on a phone. The iOS 27 recordings are private: only numbers measured from them appear here.

![Our renders of one two-tab tap, before and after, from 33 to 467 ms](two-tab-tap.png)

*Our renders only, from the desktop replay (Skia on Direct3D), not a phone capture; brightened 1.6 times. "After" is 7071a0fe. A two-tab tap lifted after 17 ms; the figures are milliseconds after the bar first reacts.*

## Method

Both ends of the bubble were tracked by their edge lines in two recordings of a three-tab bar (834 x 186 px, pill 285 px) and one
of a five-tab bar (1044 x 186 px, pill 251 px), corrected for the bar's own swell, and put on one time axis: 0 is the
first frame the bar brightens. The selector was run with the same trip and press length and compared at the same times.
Pixels are scene pixels at 3 px/dp. End scores come from the Skia mirror of the law, which the port fixtures hold to the Kotlin one.

## Scores

| Reading | iOS 27 | Before | After |
| :-- | :-- | :-- | :-- |
| Two tabs, 17 ms press: ends rms in flight / settling / landing | - | 43.3 / 16.4 / 20.5 | 14.8 / 8.4 / 2.4 |
| Two tabs, 50 ms press | - | 18.0 / 8.9 / 19.6 | 14.2 / 5.5 / 3.0 |
| One tab, 17 ms press | - | 5.6 / 13.0 / 10.3 | 6.8 / 5.0 / 2.4 |
| One tab, 30 ms press (landing only) | - | - / 17.5 / 11.8 | - / 7.6 / 2.5 |
| Four tabs of five, ours read one frame earlier | - | 67 / 30 / 29 | 26 / 13 / 2 |
| Trailing end past its rest, two / one / four tabs | 32 / 16 / 27 px | 0 | 31 / 13 / 28 px |
| Bubble's height, 17 ms / 50 ms press | 157-164 / about 180 px | 188 / 188 px | 165 / 188 px |
| Four-tab bubble at its widest | 304 px | 437 px | 333-347 px |
| Clear phase ends, five-tab bar, ours - iOS on five taps | - | +137 +122 +15 +19 +107 ms | +58 +45 -13 -2 +28 ms |
| Fill inside the bubble at 33 / 50 / 67 ms, two tabs | 21 / 27 / 34 | 23 / 32 / 36 | 26 / 32 / 36 |
| Destination icon's top row at 133-183 ms | 467-468 | 484-486 | 483-485 |

## How far iOS's own one-tab taps differ

Six taps from the first tab to the second, 17 ms press, both ends at the 16 readings scored in flight (0-233 ms), px rms:

| | One tap against the median of the other five | Pairs of taps |
| :-- | :-- | :-- |
| iOS | 1.0, 2.0, 2.2, 3.0, 4.2 and 10.4 | median 4.2, largest 11.7 |

The tap at 10.4 is 386-388 px wide 200-217 ms in; the other five are 353-360. Four one-tab taps between other tabs, moved onto the
same trip, lie 6.0-8.7 px from the scored curve. Before the arc followed the press ours scored 12.3 with a bubble 321 px wide there, narrower
than all of them, so it was outside this spread; it now scores 6.8, 338 px wide. The edges are searched within 24 px of the expected curve, so a tap further out
would not be seen.

## Where each constant of the trip law comes from

"Seen by" is what happens to the end scores (rms, px) when the constant moves by 20 % either way.

| Constant | What it sets | Kind | Seen by |
| :-- | :-- | :-- | :-- |
| Clock 24 x 1.03 rad/s | the centre's travel | authored, fitted | every recording, +4 to +41 |
| Bubble height 1.013 bar heights | height in flight, and with it the ends | measured | every recording, +1 to +7 |
| Recoil start .81 of the trip, gain 1.9 | the trailing end's landing | authored, fitted | start: +1 to +11; gain: up to +4 |
| Recoil spring 7.4 rad/s, .9 | how it comes back | authored, fitted | up to 1 |
| Spine rise 40, fall 15 rad/s, damping .38 | the body's stretch | rise, damping inherited; fall authored, fitted | up to 2 |
| Elongation .15, cap 1.38, compact .33, one-tab .14 | stretch by trip length | inherited | up to 2 |
| One-tab arc 1 less .38 x the press ramp (was .62) | a one-tab bubble's width in mid-trip | .62 inherited; 1 authored, fitted to the 17 ms press; .38 returns a longer press to .62 | one tab in flight: 12.3 at .62, 6.8 now; the .38, no score |
| Long-trip gain .9 less .8 | a four-tab bubble's width | authored, fitted | four tabs, 1.6 and .4 |
| Body speed 10.2, hold ripening 62 ms and .16 | stretch by speed, a hold after a tap | inherited | under 1 |
| Press ramp 10-45 ms | height by press length | authored, fitted to presses of 17, 33 and 50 ms | the height row above |
| Formation speed 1.32 (was 1.22), formed optics let go at .04 / .02 (was 1e-4 / 1e-3) | the lens optics in flight | authored, to keep them as they were on the slower trip | not a travel constant |
| Turn back to the pill from .82 of the trip (was .92), two tabs up | end of the clear phase | authored, fitted to the timing whose fill matched iOS on three tabs | the clear-phase row above |
| Two-tab fall .18, late compact .20, long drive .3, area rates 58 / 34, wall reach .068 and knee .015, recoil finish .04 x 4, spine finish .02 x 3 | small shaping | authored or inherited | nothing: no score moves by .3 |

## Limits

- The picture's "after" column and the "after" fill, icon and clear-phase readings were rendered again with the final constants
  (`7071a0fe`); the "before" ones are from the first render.
- 400 ms after the bar reacts a one-tab leading end is still 6 px past its rest, where iOS's is 1; both are home by 500 ms.
- iOS stretches the icons and label into the bubble's rim along its top and bottom while it flies; ours do not. That fold
  belongs to the lens material, not to this law.
- iOS's bar glows brighter under a tap: level 54 against 41 at 67 ms on two tabs.
- A one-tab bubble is 340 px at its widest after a 17 ms press (337 after 25-90 ms) against iOS's 359; a two-tab one 357 against 374.
  All four are in the bar's own px, with the bar's swell taken out. The one-tab arc was scored on 0 to 1; only the 17 ms press was recorded in flight.
- The four-tab trip was read on one tap in each direction; 4 to 0 starts one frame late against every other trip, and without
  that frame scores 78 / 5 / 3.
- An older still puts a four-slot bubble at 330 px on a 230 px pill, the five-tab recording at 304 on 251. Ours lies between.
- Fill 33 ms into a two-tab trip is 3 levels further from iOS than before, and a one-tab outline is 2-4 levels further at five times (the outline was read before the last constants).
- A press of 90 ms stands the bubble 200 px tall for three frames (was 195), as it starts to ripen into a hold.
- Drags, throws and wall landings do not run on this law: over the 36 s drag script only the first 8-10 frames after a press on another tab differ.
- Dark appearance only.
