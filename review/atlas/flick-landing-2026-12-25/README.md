# The held Calm lens: width between tabs, flick landings, rim light (25 December 2026, #247)

Desktop GPU replays of the finger scripts of three iPhone recordings (iOS 27), 60 frames a second. Not seen on a phone. The
iPhone's own frames show private contacts and stay out of the repository; their numbers are below.

![A lens flicked onto the first tab, 11, 45, 78 and 145 ms after it is let go: before above, now below](flick-before-after.png)

*Ours only, dark `Calm()`, frames of a deterministic replay of one finger script in the desktop renderer (Skia, GPU): above the branch before
the change (4f225888), below with it (bb219a14). The replay's finger is inferred from the iPhone recording, and no phone was used.*

| | iOS (measured) | Before | Now |
| :-- | --: | --: | --: |
| Part of the lens standing over the bar, 10th to 90th percentile, first recording (639 frames) | 199-211 px | 202-282 | 202-214 |
| Frames more than 30 px wider than iOS's | | 167 | 23 |
| Rim, bottom left, three columns (of 255) | 103 / 100 / 93 | 68 / 84 / 84 | 79 / 92 / 88 |
| Rim, top right (of 255) | 85-95 | 85 | 96 |
| Icon after a flick | reaches the top rim, lets go by about 140 ms | stays whole | reaches the top rim, lets go by about 145 ms |

- **Width.** A finger that slowed between two tabs widened the lens over both (`maxAccommodationSlots`, .15 of a tab, authored from
  two older five-tab clips). It is 0 in today's `Calm`; the retained comparison presets keep it.
- **Flicks.** iOS draws the ink out to the rims when a travelling lens is let go, and in none of three still releases.
- **Rim light.** iOS's is in the same place in five holds at two tabs, so it is a fixed light and not the phone's tilt. The strength
  (.45) is authored.

Known differences: after a flick the label's lowest row is 11-18 px above iOS's, because iOS's lens hangs lower as it lands and ours is
kept centred; a thin blue line shows inside the icon's stretch for about two frames; the lowest-left rim column is 24 levels under iOS's.
A five-tab bar was not replayed.
