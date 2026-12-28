# A pulled search button on a Pixel 7, before and after (28 December 2026)

![Eight moments of the same pull. Above, before: the button stretches into a narrow oval and floats up from its place. Below, after: it stays nearly round, leans toward the finger and returns](pull-old-new.jpg)

**What it shows.** Frames of two `screenrecord` captures on a Pixel 7: the search button beside the sample's phone tab bar, pulled 700 px (267 dp) up and 100 px left within 0.7 s and let go. The
pictures are 5, 12, 19, 22, 24, 27, 31 and 38 thirtieths of a second after the first change; the finger lifts between the fourth and the fifth.

**Before:** `00f556ad` (main). **After:** `730e275b`. The pull is fitted on seven held pulls recorded on iOS 27.3; the old values came from iOS 26.

**Method.** Release builds of `:sample` on a Pixel 7 (Android 17, 1080 x 2400, 90 Hz), `PhoneActivity`, one pull each by `adb shell input swipe`,
filmed with `screenrecord` at 40 Mbit/s, cropped and scaled to 40 %. The names in the list are made up.

**Speed on the same phone.** Six drags of the bubble and six taps a round, four rounds before and three after (the Wi-Fi link dropped in the last): GPU
time per frame, median, 22.3 ms before and 22.0 ms after in the drags, 12.9 and 12.5 ms in the taps; both show 90 frames a second. No difference
is claimed. A G-Tab C30 is as fast before as after too.

**Limits.** A scripted finger, one pull each. This is not a comparison with iOS.
