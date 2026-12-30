# The tab bar's GPU cost on a weak tablet, a Pixel 7 and a Galaxy S24+ (#250, #100): 26 December 2026

What a frame of the bar costs, where that goes, and what was taken out without changing the picture.

| Device | GPU | Display | State |
| :-- | :-- | :-- | :-- |
| Budget tablet (Unisoc T606), Android 14 | Mali-G57 | 60 Hz | thermal status 2, one unit |
| Pixel 7, Android 17 | Mali-G710 | 90 Hz | thermal status 0, one unit |
| Galaxy S24+ (Snapdragon 8 Gen 3), Android 16 | Adreno 750 | 1440x3120, 120 Hz | thermal status 0, one unit |

## Method

Release builds signed with the debug key. **Tablet:** the sample's planets app, light, the bar's lens dragged across the bar and back, three drags; the
figure is the median interval between drawn frames from `dumpsys gfxinfo framestats`. The resolution was fixed where a
table says so; elsewhere the theme's own rule chose it. **Pixel:** `TabBarFixtureActivity --ez phone true` (the V3 bar, up to commit `fc4e5eae`; it draws `Calm` since) with the script of
[25 December](../pixel7-frame-budget-2026-12-25/README.md): 12 taps, 8 drags and 6 holds a round, times in milliseconds, medians. The measuring builds read their switches from a file at
start; that code is not in the repository.

## Where the tablet's time goes

Full resolution, one part left out at a time:

| Left out | Interval, ms |
| :-- | --: |
| nothing | 213 |
| the held lens | 197 |
| the search button's glass | 159-172 |
| the card's glass | 205 |
| all resting glass | 28 |
| all glass | 17 |

The bar and the search button are redrawn on nearly every frame of a drag (37 and 32 of 35 frames; the card 2). The bar carries the lens's light. The button's
redraw is needed too: its neck to the bar moves by about 0.3 px a frame. Both drew with the full program, because glass that may join a neighbour could not use the resting one.

## What changed

1. **A program for joined glass (Android only).** The bar beside its search button, and that button, draw with the same shader text with the parts they never use (held lens, bodies,
   custom shapes, accessibility modes) compiled away.
2. **The light edge of joined glass is sampled only in its outer 3 px**, where it is drawn. It cost four outline evaluations for every pixel.
3. **Work multiplied by zero is skipped:** the bend past the rim's band, the lights where the bevel is not lit, two of three samples where colours do not split.
4. **The resting program knows its fold profile.**
5. **The contact shadow keeps its picture** while nothing in it changes.
6. **The full program is compiled at the start again.** A bar on the joined program leaves it to a hidden draw. That draw sat in the corner of the bar's margin, which lies off the
   screen at a phone's edge, where the GPU drops it; it is now four pixels in the middle of a panel, clipped to them, and waits until that middle is on the screen.

**Tried and taken out: drawing the held lens only where it is.** Its node is as wide as the widest lens the bar can stretch it to. Clipping its three passes to the lens it has, with a smaller
backdrop, took 1 to 2 ms off the Pixel's first frame and lowered its clock further. But the phone builds a second pipeline of the same program for a clipped effect: on the Galaxy the first start after an
install took 0.55 s longer and the first tap 0.2 s. Its box also did not hold a strongly squashed body.

## Results

**Pixel 7**, medians in milliseconds, two rounds each. "Old" is the 2.0.0 candidate 04cfd7ad, a clean build. "New" is a measuring build with the clip switched off, so the work now in the
code but for the hidden draw; the two were not measured in turn, but within an hour. "/" separates the two rounds of "new":

| Gesture | Build | First frame | First late | First GPU | Rest, GPU | GPU clock, MHz | Rest, latency | Rest, late |
| :-- | :-- | --: | --: | --: | --: | --: | --: | --: |
| tap | old | 21.3 | 24 of 24 | 12.2 | 9.8 | 351 | 15.8 | 0.1 % |
| tap | new | 18.6 / 18.0 | 17 of 24 | 9.8 / 10.0 | 9.4 / 9.5 | 251 | 15.6 / 15.3 | 0.9 / 0.6 % |
| drag | old | 18.6 | 15 of 16 | 14.2 | 9.9 | 400 | 15.5 | 0.2 % |
| drag | new | 16.0 / 15.5 | 6 of 16 | 11.6 / 10.9 | 9.8 / 9.7 | 302 | 15.4 / 15.8 | 0.6 / 0.7 % |
| hold | old | 19.9 | 11 of 12 | 12.8 | 9.6 | 351 | 14.2 | 1.2 % |
| hold | new | 15.8 / 15.3 | 3 of 12 | 9.9 / 10.0 | 9.5 / 8.8 | 302 | 14.3 / 13.3 | 2.0 / 1.7 % |

- **The first frame of a gesture** is 3 to 4 ms shorter and mostly on time in a drag or a hold. Most taps still miss it.
- **The GPU does about a fifth to a third less work.** The phone lowers its clock until the work fills the frame, so the time hardly moves; time multiplied by clock is down by 18 to 31 %
  (an estimate, as in November's comparison). That takes back most of the 20 to 36 % the material had gained since 18 November.
- The joined program by itself brought nothing certain here. It matters on the tablet:

Tablet, full resolution fixed, the joined program by itself with changes 2 to 5 (and the clip since taken out) on both sides: 207.9 / 194.7 / 207.9 ms without it, 168.8 / 156.4 / 163.9 with it, -21 % between the
medians. At a quarter of the resolution, fixed, every build measured between 40 and 46: no proven change.

Tablet, two whole builds with the theme's own rule on. "Old" is the 2.0.0 candidate 04cfd7ad, "new" 5310a747, which still had the clip (it changed nothing here: 213 ms at full resolution with and without). One sitting, old first, each started twice; milliseconds between frames,
medians of a gesture. **This is not a measure of the shader:** which resolution the rule had reached was not recorded, and a drag at a fixed quarter took about 43 before the joined program too, so
at least part of the difference is the rule settling lower with the new build.

| Planets app, light | Old | New |
| :-- | --: | --: |
| The lens dragged, first drag after a start | 140 / 138 | 73 / 72 |
| The lens dragged, later (6 drags) | 83-86 | 37-41 |
| The sheet opening | 72 / 72 | 53 / 54 |
| The sheet dragged (6 drags) | 73-74 | 53 |

The sheet did not get slower, although its glass now also shows the scrim, the card and the bar under it (below, right).

![The sheet on the tablet, old and new](tablet-sheet.png)

*Budget tablet, `adb exec-out screencap`, our app only. Left 04cfd7ad, right 5310a747: the scrim and the page's card and bar show through.*

**The first start after an install** was slower there with 5310a747. With the app's data cleared, the three slowest frames of the planets app's start were 5.5 / 2.4 / 2.1 s, were 4.4 / 1.4 / 1.2 (two
starts each, within 0.05 s); the Phone sample's start 4.6-4.9 s, was 3.4-3.8 (three each). On the Galaxy the clip was the whole cause of the same thing; the tablet was not measured again without it.

**Galaxy S24+**, 120 Hz, the same gestures, release builds, three rounds each in the order new, old, old, new, new, old; medians of all rounds. "Old" is 04cfd7ad, "new" b099c4eb (the changes above, without the clip):

| Gesture | Build | First frame | First late | First GPU | Rest, GPU | GPU clock, MHz | Rest, latency | Rest, late |
| :-- | :-- | --: | --: | --: | --: | --: | --: | --: |
| tap | old | 33.6 | 36 of 36 | 26.4 | 8.0 | 578 | 13.8 | 5.5 % |
| tap | new | 36.2 | 36 of 36 | 27.6 | 8.0 | 578 | 13.9 | 5.7 % |
| drag | old | 14.9 | 0 of 24 | 8.7 | 8.3 | 629 | 14.3 | 0.6 % |
| drag | new | 14.6 | 0 of 24 | 9.4 | 8.3 | 629 | 14.5 | 0.7 % |
| hold | old | 33.8 | 18 of 18 | 28.1 | 8.3 | 720 | 13.6 | 8.4 % |
| hold | new | 32.4 | 18 of 18 | 27.8 | 8.3 | 770 | 13.6 | 8.5 % |

**There is no gain on this phone, in taps, drags or holds.** The GPU's part of a tap's first frame,
from the swap to its end (the table's figure starts earlier), is about 1 ms longer than before: 25.0 against 23.8 to 24.0 in each of these three rounds, 25.3 and 25.5 against 24.4 in two later ones. The whole frame was 2.6 ms longer
in the first three and 0.6 ms shorter in the later two (24 taps a build), so that is within the noise; it misses its deadline with both builds. **The cause is not found.** A measuring build with the same skipped work took 23.1 to 23.8,
with the joined program and without it, so neither explains it.
With the clip (5310a747, three rounds) the clock was 366 MHz in taps and 500 in drags and holds, and the first frames of taps and holds took 20 ms on the GPU.

The first start after an install, data cleared before each of three starts, slowest frame in milliseconds. The Phone sample, then a tap on its last tab:

| Build | Start | First tap |
| :-- | --: | --: |
| old | 1660 / 1722 / 1709 | 217 / 198 / 218 |
| new | 1682 / 1736 / 1752 | 191 / 201 / 204 |
| new with the clip | 2238 / 2266 / 2259 | 443 / 442 / 403 |

### What the quality rule sees on the Galaxy

The theme lowers the glass's resolution when frames need more GPU time than a 60 Hz frame lasts, 16.7 ms, whatever the display's rate; the first 300 ms of a movement do not count. Planets app, light, 120 Hz (8.3 ms a frame),
release build b099c4eb with the rule on, and a measuring build with the resolution fixed at full. From the submission of a frame to the end of its GPU work, milliseconds, from `framestats` (two runs each, later than 300 ms into the gesture):

| Gesture | Rule on, GPU median | Over 16.7 ms | A frame every | Full resolution, GPU median | Over 16.7 ms | A frame every |
| :-- | --: | --: | --: | --: | --: | --: |
| first tap after the start | 15.2 / 15.0 | 7 of 36 / 8 of 36 | 10.6 / 10.6 | 135 / 135 | 7 of 8 / 7 of 8 | 78 / 77 |
| finger held still, first time | 12.0 / 6.4 | 9 of 79 / 7 of 87 | 8.9 / 8.3 | 98 / 95 | 17 of 17 / 17 of 17 | 61 / 61 |
| drag across the bar | 12.9 / 6.3 | 1 of 93 / 0 of 90 | 10.0 / 8.2 | 99 / 95 | 23 of 24 / 22 of 23 | 66 / 68 |
| drag back | 5.9 / 6.0 | 0 of 86 / 0 of 86 | 8.2 / 8.2 | 96 / 95 | 23 of 24 / 23 of 24 | 69 / 68 |
| finger held still, later | 6.0 / 5.7 | 8 of 99 / 6 of 90 | 8.4 / 8.3 | 89 / 89 | 22 of 22 / 22 of 22 | 52 / 52 |

At full resolution this page needs 52 to 78 ms a frame, three to five times the rule's budget, so lowering it is right here too: the screen has 1440x3120 pixels and the bar, its button, the card and the heart are glass. (The GPU times there include
waiting behind the frame before, so the interval is the better figure.) Once settled, a frame takes about 6 of the 16.7 ms the rule allows, which happens to fit 120 Hz; one rung up would need about 11 (1.8 times the pixels, an estimate) and would miss
120 Hz, though not the rule's 60. At rest the glass is drawn at full resolution. The rung it chose was not logged.

## The pictures

- Desktop CPU renders (`GlassVariantIdentityTest`): the joined and the resting program against the full one, and each skipped step against the shader without the skip:
  every byte equal. So are they for a real bar beside its search button, light and dark, while it is pressed, held with the join open, dragged and released, and over text at rest; there
  the bodiless program of desktop and web is compared too, compiled with one input as the others are. The held lens and the resting pill take the full program, so for them only the skipped steps are compared.
- Tablet, a finger held still, full resolution: joined against full program, 504 of 2,232,000 pixels differ, by one level at most.
- Pixel 7, fixed full resolution, screenshots at rest and held, 2,473,200 pixels, status bar left out: joined against full program, 1051 at rest and 1425 held, by one level.
  Two shots of the same build differ on 0 and 18.
- Galaxy S24+, the same, 4,276,800 pixels: joined against full program, 0 at rest in light and dark; held 1070 in light, by at most two levels, and 640 in dark, by one. Two shots of the same build
  held differ on 326 and 880, by at most two.
- Galaxy S24+, the hidden draw in every frame against never drawn: 0 pixels in the Phone sample, light and dark, and in the planets app, light. `GlassWarmUpTest` holds the same on the desktop, and
  that a panel off the screen or scrolled out of its container does not spend it. A panel that a list cuts through its middle does, for nothing: its program is then compiled at first use.

## Limits

- 5310a747 is a revision from before these changes were put into one commit per topic: it has the clip that was taken out, the old place of the hidden draw, and a light theme's button tint of 0.88
  (0.9 now).
- The Pixel's "new" rows come from the measuring build named there, not from the code as it is now; only the Galaxy ran that (b099c4eb).
- One unit of each device, synthetic input. The tablet's runs were taken warm (thermal status 2), so its absolute times are high; compare only within a row.
- At full resolution the tablet is still far from smooth. The rule that lowers the resolution is what makes it usable.
- The desktop and web do not get the joined program, which would be one more program to link on a first visit. They get the skipped work once the ports are regenerated.
