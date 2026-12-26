# The tab bar's GPU cost on a weak tablet and a Pixel 7 (#250, #100): 26 December 2026

What a frame of the bar costs, where that goes, and what was taken out without changing the picture.

| Device | GPU | Display | State |
| :-- | :-- | :-- | :-- |
| Budget tablet (Unisoc T606), Android 14 | Mali-G57 | 60 Hz | thermal status 2, one unit |
| Pixel 7, Android 17 | Mali-G710 | 90 Hz | thermal status 0, one unit |

## Method

Release builds signed with the debug key. **Tablet:** the sample's planets app, light, the bar's lens dragged across the bar and back, three drags; the
figure is the median interval between drawn frames from `dumpsys gfxinfo framestats`. The resolution was fixed where a
table says so; elsewhere the theme's own rule chose it. **Pixel:** `TabBarFixtureActivity --ez phone true` with the script of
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
6. **The held lens is drawn only where it is.** Its node is as wide as the widest lens the bar can stretch it to; its three passes now run over the lens it has, and its
   backdrop is recorded only as far as that lens can see.

## Results

Pixel 7, median / 90th percentile in milliseconds, clean builds without measuring code, two rounds each in the order old, new, new, old. "Old" is the 2.0.0 candidate
04cfd7ad, "new" 5310a747:

| Gesture | Build | First frame | First late | First GPU | Rest, GPU | GPU clock, MHz | Rest, latency | Rest, late |
| :-- | :-- | --: | --: | --: | --: | --: | --: | --: |
| tap | old | 21.3 / 25.0 | 24 of 24 | 12.2 | 9.8 / 11.1 | 351 | 15.8 / 18.9 | 0.1 % |
| tap | new | 17.3 / 25.1 | 14 of 24 | 7.5 | 8.9 / 9.7 | 202 | 14.8 / 16.8 | 0.9 % |
| drag | old | 18.6 / 21.1 | 15 of 16 | 14.2 | 9.9 / 11.2 | 400 | 15.5 / 18.3 | 0.2 % |
| drag | new | 14.0 / 16.9 | 4 of 16 | 9.5 | 9.9 / 11.0 | 202 | 15.7 / 18.3 | 0.8 % |
| hold | old | 19.9 / 21.6 | 11 of 12 | 12.8 | 9.6 / 11.2 | 351 | 14.2 / 17.8 | 1.2 % |
| hold | new | 14.4 / 16.8 | 3 of 12 | 7.4 | 9.4 / 10.4 | 202 | 13.3 / 15.7 | 1.7 % |

- **The first frame of a gesture** is 4 to 6 ms shorter and mostly on time in a drag or a hold. More than half of the taps still miss it.
- **The GPU does about half the work.** The phone lowers its clock until the work fills the frame, so the time hardly moves; time multiplied by clock is down by 44 to 49 %
  (an estimate, as in November's comparison). That more than takes back the 20 to 36 % the material had gained since 18 November.
- One frame in a hundred more is late after the first one, at the lower clock.

What single parts bring on the Pixel (measuring build, three rounds each, two for the joined program; ranges of the rounds' medians):

| Left out | First frame's GPU: tap | drag | hold | Clock: tap | drag | hold |
| :-- | --: | --: | --: | --: | --: | --: |
| nothing | 7.4-7.6 | 7.8-8.9 | 7.5-8.1 | 202 | 202 | 202 |
| the smaller backdrop of 6 | 8.0-8.1 | 8.2-8.9 | 8.4-10.1 | 202 | 251 | 251 |
| all of 6 (two rounds) | 9.8-10.0 | 10.9-11.6 | 9.9-10.0 | 251 | 302 | 302 |
| the joined program | 7.7-7.8 | 7.6-8.7 | 7.7-8.1 | 202 | 202 | 202 |

So 6 brings 2 to 3 ms on the Pixel's first frame and nothing on the tablet (213 ms with and without). The joined program is the other way round.

Tablet, full resolution fixed, the joined program by itself with changes 2 to 6 on both sides: 207.9 / 194.7 / 207.9 ms without it, 168.8 / 156.4 / 163.9 with it, -21 % between the
medians. At a quarter of the resolution, fixed, every build measured between 40 and 46: no proven change.

Tablet, two whole builds with the theme's own rule on. "Old" is the 2.0.0 candidate 04cfd7ad, "new" 5310a747. One sitting, old first, each started twice; milliseconds between frames,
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

**The first start after an install got slower.** With the app's data cleared, the three slowest frames of the planets app's start on the tablet are 5.5 / 2.4 / 2.1 s, were 4.4 / 1.4 / 1.2 (two
starts each, within 0.05 s). The joined program is one more to compile there; whether it is the whole cause was not isolated.
The Phone sample alone starts the same way in 4.6-4.9 s, was 3.4-3.8 (three starts each). The first tap after that takes 0.90-0.92 s, was 0.97-1.02. Later
starts on the tablet and the same start on the Pixel 7 were not measured.

## The pictures

- Desktop CPU renders (`GlassVariantIdentityTest`): the joined and the resting program against the full one, and each skipped step against the shader without the skip:
  every byte equal. That includes the uniforms a bar beside its search button builds itself while it is pressed, held, dragged and released, light and dark.
- Tablet, a finger held still, full resolution: joined against full program, 504 of 2,232,000 pixels differ, by one level at most. With and without the clip of the lens:
  0 pixels, at full and at quarter resolution.
- Pixel 7, fixed full resolution, screenshots at rest and held, 2,473,200 pixels, status bar left out. No pixel differs by more than one level: joined against full program 1051 at rest and
  1425 held, with and without 6 146 and 316. Two shots of the same build differ on 0 and 18.

## Limits

- 5310a747 is a revision from before these changes were put into one commit per topic. The library's sources are the same but for a light theme's button tint (0.88 there, 0.9 now).
- One unit of each device, synthetic input. The tablet's runs were taken warm (thermal status 2), so its absolute times are high; compare only within a row.
- At full resolution the tablet is still far from smooth. The rule that lowers the resolution is what makes it usable.
- The desktop and web do not get the joined program, which would be one more program to link on a first visit. They get the skipped work once the ports are regenerated.
