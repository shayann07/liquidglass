# Glass under a lens, worked out once a frame (29 December 2026)

![A bar with its bubble held in the middle of a drag, four times](drag.webp)

Rows one and two: a realme RMX3939 before and after. Rows three and four: an Android 14 tablet before and after. Screenshots of the sample's first
screen in the middle of the same scripted drag, cropped to the bar; one build, which switched between the two. The bubble stands a few pixels apart
because the pictures were not taken at the same moment, and the glass may be at another resolution step, which follows the load.

The build is the trial `15c75d5a`, with a switch for each thing that is kept: "before" has them off. The shipped `93c7ddf9` has no switches and keeps the
glass and the shadow. `adb exec-out screencap`, each device's own GPU.

| Median of two 1.3 s drags, by turns | Before | After |
| :-- | --: | --: |
| Tablet, between two pictures | 34.2 ms | 22.1 ms |
| Tablet, start of the frame to the screen | 134 ms | 72 ms |
| realme, between two pictures | 21.3 ms | 17.3 ms |
| realme, start of the frame to the screen | 70 ms | 49 ms |

Of the parts, the bar's glass brings nearly all of it on the tablet; the shadow brings the last 3 ms on the realme. Keeping the page's blur as well
brought nothing and was left out. The build without switches reads 16.6 ms and 25 ms on the realme (three drags). Figures are from
`dumpsys gfxinfo framestats`, the app compiled ahead of time, adaptive quality on.

Not measured: a Pixel or a Samsung phone, and memory (one more layer the size of the bar while a
lens is on it, and one for each shadow).
