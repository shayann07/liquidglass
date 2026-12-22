# Calm selector: taps, the bar's ends, the search button, light — 22 December 2026

Source revision: branch `p3/night` (the 1.1.0 candidate) at the commit that adds this page. Backend: desktop JVM,
Skia GPU render (`:desktop:phoneReplay`, variants `calm` and `calm-light`), 60 frames a second, the sample phone scene.
Nothing here was captured on a phone. The iOS 27 recordings these frames were compared with are private: only numbers
measured from them appear here, no iOS frames.

![Our renders: a two-tab tap, the held lens at both ends of the bar, light appearance](selector.png)

*Our renders only. Top two rows: a two-tab tap from Calls to Keypad, 67 to 333 ms after the bar first reacts (the
selector leaves as the dark pill, is a clear bubble of the bar's height by 133 ms, and is the pill again on landing).
Third row: the held lens pressed against the first end, in a fast drag, and over the search button. Bottom row: light
appearance at rest, landing from a drag, and held.*

## What was compared, and how it scored

Measured on the owner's tap-and-hold clip (IMG_7321), times from the first frame the bar reacts.

| Reading | iOS 27 | Ours | Before |
| :-- | :-- | :-- | :-- |
| Two-tab tap, lens centre in px at 33 / 67 / 100 / 133 / 167 / 200 / 267 ms | 305 / 432 / 540 / 661 / 686 / 715 / 738 | 302 / 431 / 559 / 641 / 689 / 716 / 736 | 439 / 579 / 663 / 704 / 725 / 734 / 741 |
| The same tap, half turned from pill to clear bubble | about 100 ms | about 95 ms | about 20 ms |
| Two-tab hold, lens centre at 50 / 100 ms | 632 / 480 | 610 / 453 | 534 / 369 |
| Bubble height over its bar's height in flight | 1.008-1.018 | 1.013 | 1.074 |
| Band inside the bubble's rim, red channel | 0-8 | 2-11 | 20-44 |
| Pressed bar's lean at the first / last tab's end (JGEY2190) | -5.6 / +9.2 px | -5.7 / +9.1 px | 0 / 0 |
| Tap to the end tab, 2 to 5 tabs: furthest past the bar's end | not measured | 0.6 px or less | up to 43 px on five tabs (reported for the checkpoint) |

"Before" is the 1.1.0 branch on 24 November for the first three rows and the lean, and the checkpoint commit of
25 November for the bubble's height and band.

The position readings of iOS's lens were taken by eye from frames at 0.6 scale and are good to about 15 px. The
bubble's height and band were read from the column through its centre at full resolution.

## Limits

- On the same clip the two-tab tap's bubble and the held lens sit 4.5-7.5 px low, most likely leaning toward the
  finger's height. Calm keeps vertical follow off, and the replay puts the finger on the bar's centre line, so ours is
  centred. Not changed.
- iOS smears the content at the bubble's ends more strongly than ours.
- In the fast drag our lens trails the scripted finger by up to 77 px (22-28 ms). That finger is derived from iOS's own
  lens, so any follower lag shows as a position error; the lens's visible width agrees (about 390 px).
- With the lens over the search button, our waist is about 17 px taller than iOS's.
- Scored on one clip per behaviour, on a desktop GPU. No device capture of this revision.
