# Pressed glass on top of its neighbours: 25 December 2026

**The fix has not been checked on a phone yet.** The before and after picture comes with that check.

## What was wrong

- A button pulled down over a chip composed after it was cut off flat at the chip's top: the theme's overlay draws glass in
  composition order, pressed or not.
- Light glass pulled over a dark card carried a ring of pink pixels. Its outer contour writes the page, less a share, read at the place
  the pixel is laid out, and the press and the pull then draw that pixel somewhere else.

## Before

- Device: Pixel 7, Android 17, the sample's Material showcase, light appearance, release build of 25 December before this change.
- Method: `screenrecord` while `input motionevent` pressed "Shuffle", then "+", held 0.4 s, and pulled each 640 px down in 24 steps.
- Limits: injected touches are not a finger, and one recording was made.
