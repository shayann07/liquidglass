# The tab bar's frame budget on a Pixel 7 (#100): 25 December 2026

Pixel 7, Android 17, one unit, release builds signed with the debug key, thermal status 0 at the end of every round.
"18 November" is the build the earlier #100 table was taken on; "now" is 1a093c36 (with the split bar body of #249) plus the
unplaced-glass fix. Before the search and first-tap fixes of the same day, which do not touch a resting or tapped bar's shader.

## Method

`TabBarFixtureActivity --ez phone true`: the three-tab dark bar over black, warm (the V3 bar, up to commit `fc4e5eae`; the fixture draws `Calm` since, so new figures do not compare with these). Per round 24 taps (`input tap`, 1 s apart),
8 drags across the whole bar (1 s) and 6 holds without movement (1 s); two rounds a build, builds alternated. `dumpsys gfxinfo
framestats` is reset before each gesture. 60 Hz is the system's `peak_refresh_rate` set to 60 for the run and put back after.

- **GPU** is a frame's own GPU time: `GpuCompleted` minus the later of its `IssueDrawCommandsStart` and the previous frame's
  `GpuCompleted`. The other times are what `gfxinfo` reports (intended vsync to completion), queueing included.
- **Clock** is the median GPU clock read every 40 ms through a gesture and the pause after it (highest: 848 MHz).
- **First** is the first frame a gesture draws; the rest are the frames after it.

## Results

Milliseconds, median / 90th percentile.

| Hz | Gesture | Build | First frame | First late | First GPU | Rest, GPU | Clock, MHz | Rest, UI thread | Rest, latency | Rest, late |
| --: | :-- | :-- | --: | --: | --: | --: | --: | --: | --: | --: |
| 90 | tap | 18 November | 24.5 / 34.1 | 48 of 48 | 13.5 | 9.9 / 11.4 | 400 | 4.5 / 6.2 | 15.3 / 19.3 | 0.0 % |
| 90 | tap | now | 28.5 / 38.4 | 48 of 48 | 15.7 | 10.1 / 11.2 | 471 | 4.2 / 5.7 | 15.1 / 22.5 | 0.0 % |
| 90 | drag | 18 November | 18.9 / 22.1 | 14 of 16 | 14.9 | 9.9 / 11.3 | 400 | 4.1 / 5.6 | 15.1 / 18.1 | 0.2 % |
| 90 | drag | now | 20.1 / 21.4 | 16 of 16 | 15.7 | 10.6 / 11.4 | 510 | 4.2 / 5.6 | 15.7 / 18.2 | 0.2 % |
| 90 | hold | 18 November | 19.9 / 21.6 | 12 of 12 | 13.6 | 9.9 / 11.3 | 400 | 3.1 / 4.4 | 14.0 / 18.2 | 1.2 % |
| 90 | hold | now | 22.9 / 24.3 | 12 of 12 | 16.8 | 10.5 / 11.4 | 471 | 3.1 / 4.2 | 14.4 / 21.3 | 1.2 % |
| 60 | tap | 18 November | 31.2 / 39.2 | 48 of 48 | 16.8 | 11.5 / 14.2 | 302 | 4.1 / 6.0 | 16.7 / 20.8 | 0.0 % |
| 60 | tap | now | 33.8 / 42.2 | 48 of 48 | 18.9 | 12.3 / 14.8 | 351 | 4.2 / 6.2 | 17.9 / 22.2 | 0.0 % |
| 60 | drag | 18 November | 20.8 / 23.2 | 16 of 16 | 16.2 | 13.7 / 14.7 | 302 | 4.6 / 6.2 | 19.2 / 21.7 | 0.1 % |
| 60 | drag | now | 23.6 / 24.9 | 16 of 16 | 18.5 | 14.4 / 15.7 | 351 | 4.8 / 6.5 | 20.3 / 22.9 | 0.0 % |
| 60 | hold | 18 November | 22.7 / 24.5 | 12 of 12 | 16.4 | 12.6 / 14.8 | 302 | 3.6 / 5.0 | 17.4 / 21.0 | 1.6 % |
| 60 | hold | now | 23.4 / 25.1 | 12 of 12 | 18.3 | 13.6 / 15.8 | 351 | 3.6 / 5.1 | 18.6 / 22.3 | 1.6 % |

The build with all fixes of the day (0ad9a4f8), one shorter round at 90 Hz: first frame 28.6 / 20.8 / 21.6 ms for tap, drag and hold, GPU of
the rest 10.2 / 10.7 / 10.5 ms, 0.2 to 1.1 % late.

## Reading

- **A warm bar keeps its frame rate.** After the first frame 0 to 1.6 % of frames are late, on both builds and at both rates.
- **The first frame of nearly every gesture is still late**, as in November: 19 to 34 ms from its vsync to done. The GPU is at an idle
  clock then and needs 14 to 19 ms for it. It is not fixed.
- **The material costs more GPU work than in November.** The times hardly differ because the phone raises the clock to hold
  the rate: 400 MHz became 471 to 510 at 90 Hz, and 302 became 351 at 60 Hz. Time multiplied by clock is up by 20 to 36 %,
  least for a tap and most for a drag at 90 Hz. That product is an estimate, since the clock is a median over the gesture and its pause. It costs battery, and room
  on slower phones.
- **The split bar body does not show.** The objects it allocates per recomposition would cost UI-thread time; that is
  4.2 / 5.7 ms against 4.5 / 6.2 for a tap at 90 Hz, and medians within 0.2 ms of November's in every row but that one (0.3 ms lower).

## Limits

One phone, synthetic input, a black page under the bar, no page scrolling. Presented frames on the display were not measured.

## The first tap after install (item 81)

Three starts after `pm clear`: 531 / 545 / 528 ms for the slowest frame of the first tap. Cause and fix on
[their own page](../first-tap-layer-grid-2026-12-25/README.md); after the fix 70 / 81 / 138 ms, and 143 / 85 / 105 ms on 0ad9a4f8.

## The Phone scene on the phone (#247)

`adb exec-out screencap` and `screenrecord` of the sample's `PhoneActivity`, the bar's part of the screen, half size, with the
first-tap fix in. Our renders only; nothing here was scored against an iPhone frame.

![At rest and held on Contacts, dark and light](phone-rest-held.png)

*Pixel 7, `adb exec-out screencap`. Left at rest, right 1.4 s into a hold.*

![A tap from Calls to Keypad, dark and light](phone-tap.png)

*Pixel 7, frames of a `screenrecord`. A tap from Calls to Keypad, read left to right in each half: 0, 33, 67, 100, 135, 167, 200, 235, 270, 300, 345 and 445 ms after the
first changed frame of the recording.*

**Page text under the dark bar (#72, item 86).** Still legible: "Avery Westbrook" can be read under the resting dark bar, dimmed and
softened, and "Westbrook" through the held lens. In light the bar blurs the same row away. Whether iOS shows the same text as
clearly was not measured here: no iPhone recording at hand has this page.

## A tap to the last of five tabs (#70)

![A tap from Today to Search on a five-tab bar](five-tabs-tap-to-last.png)

*Pixel 7, frames of a `screenrecord`. The App Store scene's bar (`PhoneActivity --ez appstore true`), 60 ms to 700 ms after the tap's first changed frame, first cell before it.*

How far past the bar's own end the lens changes any pixel by more than 8 levels, on the bar's centre rows, in a screen recording:

| Tap | Past the bar's end |
| :-- | --: |
| first to last (four tabs away) | 2 px (0.8 dp) |
| last to first (four tabs away) | 2 px (0.8 dp) |
| fourth to last (one tab away) | 0 px |

The desktop mirror gives 0.6 px at most. The recording is compressed video, so a pixel of this may be the encoder's. One recording, each tap once.
