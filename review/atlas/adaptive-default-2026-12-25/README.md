# Adaptive resolution on by default (#250): Pixel 7, 25 December 2026

![The Material list at full resolution and at 0.5625, the lowest step the phone reached](full-and-0.5625.png)

Our frames only, status bar cropped, `adb exec-out screencap`: the sample's `MaterialConversionActivity` at rest, fixed at
`renderScale` 1 (left) and 0.5625 (right) with adaptation off, so both sit at the same scroll position. The rim and the text
behind the glass are slightly softer on the right; mean difference 1.6 of 255 over the crop, 99th percentile 21.

Pixel 7, Android 17, 90 Hz, battery 22-23 C, on USB power. Release builds of the sample. The list ran on `33601bd8`; the tab bar
on the same commit plus the #249 fix (`7d966842`, not on this branch), because without that fix a release build crashes on this
phone too, with the `VerifyError` of #249, as soon as a tab bar is shown.

## A list of glass cards: it steps, and frames improve

`MaterialConversionActivity`, 21 swipes in the middle of the screen over 20 s, half a second apart, three runs each,
`dumpsys gfxinfo` reset before and read after. gfxinfo's buckets are coarse up there: 150 ms means 150 or a little more.

| Run | Frames | Late | 50th | 90th | 99th |
| :-- | --: | --: | --: | --: | --: |
| OFF 1 / 2 / 3 | 697 / 644 / 747 | 80.3 / 80.4 / 79.1 % | 121 / 121 / 121 ms | 150 / 150 / 150 ms | 150 / 150 / 150 ms |
| ON 1 / 2 / 3 | 1210 / 1189 / 1259 | 14.1 / 15.6 / 15.6 % | 32 / 32 / 32 ms | 81 / 77 / 73 ms | 150 / 150 / 133 ms |
| Fixed at 0.5625, one run | 1413 | 2.8 % | 29 ms | 38 ms | 48 ms |

"Late" is gfxinfo's janky share, which equals its deadline misses here. The ON runs include the seconds before the steps; the
fixed run shows what the phone holds once it is there. Frame times are latency through the pipeline, so nearly every frame of every
run is over 11.1 ms, on time or not.

Steps, from the log of runs 2 and 3 (run 1's log was not captured): 0.75 at 2.9 s and 1.8 s after the first swipe, 0.5625 at 7.3 s
and 8.3 s, then none. All four landed 0.35-0.50 s after the finger lifted, none during a swipe. In run 3 the screen was then left
alone: 0.75 at 1.9 s and full resolution at 5.5 s after the last swipe.

## The tab bar: it never steps

`PhoneActivity` (`--ez adaptive true` / `false`), 36 taps never on the same tab twice, each after about a second at rest, 4 drags and
one 2.5 s hold, two runs each.

| Run | Frames | Late | 50th | 90th | 99th | Over 11.1 ms | Steps |
| :-- | --: | --: | --: | --: | --: | --: | --: |
| OFF 1 / 2 | 3926 / 3928 | 1.2 / 1.2 % | 17 / 17 ms | 25 / 26 ms | 40 / 42 ms | 99 / 99 % | - |
| ON 1 / 2 | 3823 / 3920 | 1.5 / 1.1 % | 17 / 17 ms | 26 / 26 ms | 53 / 44 ms | 99 / 99 % | none |

After the hold both settings end on the held tab, with the same picture of the bar.

## Limits

- **The device this was built for has not been measured with the change**: the Mali-G57 tablet of #250 (700-750 ms a frame) was not
  available. Nothing here says how far the steps carry a weak GPU, or what it looks like below 0.5625.
- One phone, one list, one bar. No step was pending during a press, so a finger held still while one is pending was not tested.
- The thresholds are authored; these runs did not change them.
