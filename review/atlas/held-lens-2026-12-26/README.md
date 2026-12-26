# The dark tab bar's held lens against the iPhone (#247): 26 December 2026

`GlassTabBarStyle.Calm()`, dark, against the iOS recordings docs/2, LOLL8185 and IMG_6756 and one take of 18 November whose finger is known.
All lengths are pixels at 3 px per dp; the bar is 834 x 186, its resting pill 285 wide. The recordings are private: only our renders and the
numbers are here. "Before" is `733d1000`. Not checked on a phone. The figures are Compose's; the ports carry the same shaders, and the Skia, npm, React Native and .NET selectors the motion.

The pictures are our renders only, never a recording. Unless a caption says otherwise: "after" is the joined tip `e600645f`; "before" is
`733d1000` with nothing added but the replay's raster option; both are `:desktop:phoneReplay` of the sample's phone scene on a Linux CPU (Skia's
software renderer), 60 frames a second, with the finger inferred from the recording. The labels are in DejaVu Sans, which is wider than iOS's
font, and the page's text and avatars are the sample's own, so only the glass compares with iOS.
The landing on a middle tab (section 2) and the lower left ink (section 4) were put right after that tip, on `p7/landing`; their pictures and figures are from there.

"Model" marks a figure from a script port of the selector's motion, played with the recording's inferred finger; "render" one read from desktop GPU
replays of the sample's phone scene. iOS's figures are measured; our constants are authored against them.

## 1. Dark crescents along the bar's edge

While the lens is held, the page's black shows between its rim and the bar's edge as two dark crescents. Ours ran on and ended in straight cuts;
iOS's close in a curl. Twelve rows under iOS's crown all show the page row 2 px inside the rim, so the lens's source depth levels off there.

| At half the bar's grey | iOS | Before | After |
| :-- | --: | --: | --: |
| Crescent width, LOLL8185 24.38 s (render) | 182 | cut straight | 168 |

An earlier reading, at another level, gave 205-210 for iOS and 233-245 for ours. In the software renders below, the widest row darker than
level 24 is 206 px on iOS, 225 before and 192 after.

![The held dark lens before and after, twice](crescents-and-ink.png)

*Top before, bottom after; left LOLL8185 24.38 s (frame 230), right 26.0 s (frame 327); twice the size. The crescents end in a curl
where they ended in a straight cut. Our curls end in a whitish glow; iOS's end in green and red streaks. The ink's green at the upper right is new
(section 4). The teal at the upper left is not: both states have it, and iOS's ink stays blue there.*

![The lens's far end on the last tab, before and after](far-cap.png)

*Top before, bottom after, IMG_6756 35.50 s (frame 633); right the same crop with its levels times three. The furthest 1 % of pixels in the far
end: red above stands 22 levels from the other channels (before 1, iOS 19), blue below 24 (before 9, iOS 23). Still different: the lens is
about 5 px wider than iOS's on each side, and the bar's end line crosses the neck to the search button in a sharper cut.*

## 2. The lens in motion

| | iOS | Before | After | |
| :-- | --: | --: | --: | :-- |
| Size in a fast scrub, docs/2 19.4-21.9 s | 364 x 189 | 390-430 x 146-168 | | measured, model |
| Width and height over it, rms difference | | 58 / 44 | 10.4 / 7.3 | model, 22 frames |
| Let go moving onto the middle tab, 6.79 s: left / right edge, rms | | 18.7 / 14.2 | 7.1 / 4.0 | model |
| Same, height, rms | | | 4.4 (was 18.5 on `e600645f`) | model |
| Thrown at an end: how far the trailing edge passes its rest | 31-38 | 42-43 | 39-41 | model, 16 throws |
| Height after a stroke, LOLL8185 21.4-22.1 s | 207, 225, 219 | flat | peak 221 | model |

- The older rule, a lens that flattens with speed, came from one frame whose lens stands 6-12 px below the bar's middle (below).
- Three quick throws (docs/2 8.62, 10.99 and 24.06 s) and 15.77 s were 9-16 px rms off here; see "Quick flicks" below.
- Of the four releases named for the middle tab only docs/2 6.79 s is one: at JGEY2190 13.39 s the page changes under it, at 24.40 s the lens goes
  on to the left end, and at IMG_6756 50.36 s it is still held.

![The dragged lens at five moments of one scrub, before and after](scrub.png)

*Left before, right after: docs/2 19.50, 19.90, 20.40, 21.00 and 21.50 s (frames 1665, 1689, 1719, 1755 and 1785). The lens's body is 410-422 px wide before
and 352-359 after (the replay's trace); iOS's mean is 356, fitted. iOS's lens is not at the same place in every one of these frames, because the finger is inferred. At 19.90
and 21.00 s it shows short crescents that ours lacks.*

**The lens lands inside the bar on a middle tab.** On `e600645f` it stood 9 px outside each edge at docs/2 6.95 s and 3 px at 7.05 s, striped; iOS's is
flush at 6.82 s and inside it after. Three causes:

- The slower height fall (`pressureFallOmega` 14 to 9.7) was fitted to throws at an end, where the squash against the wall takes the height off. A middle
  landing had no squash. It now has its own, given once as the leading edge comes near its place. **Fitted** to 6.79 s; the same for every speed is **authored**.
- A lens arriving at .5-.65 slots/s missed both rules, for a still lift and for a moving one, on every tab, and stood over the bar for 0.35 s.
- The stripes were the resting pill's blur, whose samples fell over the bar's edge. The blur now fades as the body nears that edge; at rest it is whole.

| Let go onto the middle tab | iOS | `e600645f` | Now | |
| :-- | --: | --: | --: | :-- |
| Outside each edge at docs/2 6.85 / 6.95 / 7.05 s, px | 0 / 0 / 0 | 4 / 9 / 3 | 0 / 0 / 0 | render |
| Dragged at 1 slot/s: frames over the bar after the lift | | 16 | 3 | render |
| At .55-4 slots/s: over the bar for, ms after the lift | | 283-350 | 17-92 | model |

At 8 slots/s it still passes the bar's edge by about 1 px on each side until 375 ms after the lift.

![The lens's top edge while it lands on the middle tab, before and after](landing.png)

*Top `e600645f`, bottom `p7/landing`: 6.85, 6.95 and 7.05 s (frames 1458, 1464 and 1470), the bar's top edge over the middle tab, twice the size, levels times
two. The cyan mark at 6.85 s is the selected icon's ink at the rim; iOS shows a fainter one there for a frame.*

### Quick flicks (27 December)

Most of that error was the replay's finger, not the model. The finger is not visible and was inferred; before the lift it ran our lens 12-218 px away from
iOS's. For all 17 throws it is now fitted to the lens's centre on frames **before** the lift only, and the lens is scored after it. The finger's height does
not matter: 446 to 800 px give the same figures.

What was left was common to the flicks let go far from an end tab. iOS's lens is carried there whole, 365-407 px wide for about 0.1 s after the lift; ours
closed from the lift on, 280-350 px wide. Now the released lens keeps the held width until its leading edge meets the bar's end, then closes as before.

- The width, .35 bar heights over the resting pill, is **authored** inside a **measurement**: iOS's held lens is 336-364 px wide as nine throws are let go (mean
  353) and its pill 285, .27-.42 bar heights more. Tried on 8.62 and 10.99 s, .36 did better than .20 and .50. "Until the leading edge is there" is **authored**.
- 15.77, 24.06, 14.86, 16.74 and 7.69 s and the ten held throws took no part in that choice.

Trailing edge against iOS's from 0.1 s after the page change until iOS's rests (0.52-0.80 s), px rms (script port of the motion, lens's middle rows). The lift is
not in the recording: the page change is the latest it can be, and four flicks start to be squashed 9-58 ms before it. Both datings are given.

| docs/2, s | Old finger | New finger, lift at the page change: closing at once > carried | New finger, lift at the first squash: closing at once > carried |
| :-- | --: | --: | --: |
| 8.62 | 25.3 | 13.0 > 13.0 | 22.3 > 9.0 |
| 10.99 | 27.2 | 27.7 > 11.2 | no squash before the page change |
| 15.77 | 30.9 | 10.8 > 9.7 | 15.3 > 8.8 |
| 24.06 | 29.0 | 5.6 > 4.9 | no squash before the page change |
| 14.86 | 10.8 | 10.7 > 9.7 | 38.5 > 15.9 |
| 16.74 | 16.6 | 19.0 > 19.0 | 19.0 > 7.3 |
| Eleven other throws, mean (worst) | 7.8 (29.4) | 5.7 (9.6) > 5.4 (9.6) | |

The same flicks at rows 484-512, where the older figures (9-16 px) were read, new finger and carried: 8.62 s 3.4 to 5.0, 10.99 s 6.8, 15.77 s 4.2 to 4.8 and 24.06 s 1.4.

- **iOS's own spread**, same rows, window and alignment (medians of the pairs, largest in brackets): its five far flicks differ from each other by 10.5 px rms
  (22.3), at rows 484-512 by 7.2 (18.5); its other throws by 4.2 (14.3) and 2.6 (6.1). At rows 484-512 all four flicks are inside it. At the middle rows 15.77 and
  24.06 s are, 10.99 s is 0.7 px over, and 8.62 s is in or out with the lift's moment.
- Rows 484-512 are the shoulder of a squashed lens. At the middle rows iOS passes its rest by 44-47 px after most throws and by 35-41 after far flicks, not 31-38;
  ours passes it by 39.
- 7.69 s, let go over the middle tab, reads 7 px on the old finger, was 3. That finger lifts 50 ms after iOS has changed the page. Fitted like the others it goes
  from 12.7 to 6.5.
- **Worse:** just after the lift the lens of the two held throws from far away (27.14 and 31.64 s) is 24 and 22 px off in width, was 14 and 12; its trailing
  edge is not. At rows 484-512 two flicks lose 1-2 px: 15.77 s (3.7 to 4.2, or 3.0 to 4.8) and 16.74 s (6.3 to 8.6). The new finger alone makes 17.82 s worse, 5.2 to 9.6.
- **Left:** in the first 0.15 s the trailing edge is 12-37 px off on these six, and the lens after a lift from far is up to 65 px narrower than iOS's (14.86 s).
  A recording that shows the finger would settle the lift.
- Not checked: bars with other than three tabs.
- `tools/reference-replay/v2-script.txt` still has the old fingers.

`GlassPhoneLandingSequenceTest.calmCarriesAFarFlickToTheEndBeforeItCloses` holds 8.62, 10.99, 16.74 and 27.14 s in the Kotlin
controller: 5.5, 12.3, 7.4 and 4.0 px to 0.62 s, against 25.0, 30.6, 19.2 and 4.5 with the change off.

![The planets app's bar during a quick flick to the last tab, before and after, eight moments](quick-flick-pixel.png)

*Pixel 7, planets app, dark, screen recording: the lens on the first tab is held for 0.25 s, flicked half the way in 75 ms and let go moving. Left the build before this change, right
`375fb766`; the time is from the first visible change. Before, the lens closed in flight and landed narrow; now it keeps its width and closes at the bar's end. The flick to the first tab looks the same way
round. The touches are scripted, so this shows our motion only, not a comparison with iOS.*

The canvas and .NET ports carry the change as well. Two flicks let go half-way were added to the port fixture; without the change in the port both fail, with it they pass.

### Why the 19.0 s frame is no longer the reference

`GlassHeldTravelReferenceTest` held the dragged lens to one frame of docs/2: 458 x 145 px at 19.0 s, 0.755 of the bar. It is now held to 22
frames of the same scrub, docs/2 19.44-21.92 s: every third frame was fitted with our outline, and those are the 22 of 50 with a fit contrast
of 9 or more. The bar's middle is at row 545.5. Speed is that of the inferred finger.

| Time, s | Speed, px/ms | Lens middle, row | Width | Height |
| --: | --: | --: | --: | --: |
| 19.437 | -1.6 | 546 | 352 | 205 |
| 19.487 | +4.0 | 545 | 364 | 193 |
| 19.537 | +3.7 | 545 | 363 | 194 |
| 19.653 | -4.6 | 545 | 367 | 188 |
| 19.703 | -3.9 | 545 | 357 | 197 |
| 19.887 | +3.8 | 545 | 351 | 204 |
| 19.987 | -4.1 | 545 | 368 | 188 |
| 20.270 | -5.1 | 545 | 365 | 189 |
| 20.370 | +0.2 | 546 | 352 | 201 |
| 20.437 | +5.4 | 545 | 364 | 190 |
| 20.487 | +2.1 | 545 | 350 | 204 |
| 20.537 | -2.7 | 545 | 359 | 195 |
| 20.587 | -5.0 | 545 | 365 | 190 |
| 20.655 | +0.0 | 546 | 349 | 204 |
| 20.805 | -3.2 | 545 | 350 | 204 |
| 21.088 | -4.1 | 545 | 346 | 210 |
| 21.238 | +4.4 | 545 | 352 | 204 |
| 21.422 | -0.9 | 545 | 350 | 204 |
| 21.572 | -1.4 | 544 | 350 | 203 |
| 21.638 | -5.2 | 545 | 357 | 197 |
| 21.688 | -1.2 | 545 | 348 | 206 |
| 21.922 | -4.4 | 545 | 363 | 191 |
| **Mean, standard deviation** | | 545.1, 0.4 | **356.5, 7.2** | **198.2, 7.0** |
| Range | | 544-546 | 346-368 | 188-210 |

The limits come from that spread, mean and three standard deviations: at least 177 px high, at most 378 px wide, at 19.0 s, 20.0 s and
over the whole scrub once the lens has formed. The rms limits are 10.8 px (width) and 9 (height); a lens of iOS's mean size throughout
would score 7.2 and 7.0.

The lens at 19.0 s, read from its crown and foot lines:

| Time, s | Speed, px/ms | Crown, foot, row | Middle below the bar's | Height |
| --: | --: | --: | --: | --: |
| 18.80-18.84 | 2.4-2.7 | 458-460, 628-633 | -2.5 to 1 | 170-174 |
| 18.887 | 1.9 | 481, 632 | 11 | 151 |
| 18.903 | 0.9 | 483, 629 | 10.5 | 146 |
| 18.920 | 0.3 | 483, 626 | 9 | 143 |
| 18.937 | -0.2 | 489, 623 | 10.5 | 134 |
| 18.953 | -1.0 | 488, 619 | 8 | 131 |
| 18.970 | -2.5 | 487, 622 | 9 | 135 |
| 19.003 | -4.2 | 486, 628 | 11.5 | 142 |
| 19.020 | -4.0 | 481, 633 | 11.5 | 152 |
| 19.04-19.10 | -2.9 to 0.3 | 468-473, 633-634 | 5.5-8 | 161-166 |

- The bar does not move meanwhile: rows 448-643 from 18.80 to 19.25 s.
- Speed is not what flattens it. At 18.90-18.95 s the finger turns, at 1 px/ms or less, and the lens is 131-146 px tall; at the six turns of
  the first table with 1.6 px/ms or less it is level and 201-206.
- So the frame is a lens off the bar's middle, a state ours does not have: it stays centred by decision. **The old and the new expectation
  exclude each other**, because the replayed finger has one height and passes the same places at the same speeds.
- What lowers iOS's lens is not shown by the recording. A finger below the bar is a guess.

## 3. A coloured page

Desktop render of the real bar held over flat pages (`GlassCalmBarRenderTest`, quarter-scale page), medians of the bar and the lens:

| Page | Bar | Lens | Luma |
| :-- | :-- | :-- | --: |
| Blue card 60/181/246 | 81/152/191 | 85/191/244 | x1.22 |
| 40/110/190 | 69/110/158 | 73/129/194 | x1.16 |
| Grey 120 | 116 | 135 | x1.16 |
| Skin 190/160/135 | 158/140/125 | 209/179/154 | x1.29 |

iOS over its blue card: luma x1.12-1.23, red unchanged, green x1.12-1.26. It has no reading over grey or skin.

Until `733d1000` the lens turned solid white over a coloured page: 254 on every channel over the blue card, the skin and the grey. That commit
brought the page's colour back but left the lens half as bright again as the bar (blue card 117/241/254, grey 187).

![The held lens over four flat pages in three states](bubble.png)

*From the top: `a4b5be21` (before `733d1000`), `733d1000`, and the joined tip `e600645f`. From the left: the blue card, 40/110/190, skin and grey, each below
a black strip. `GlassCalmBarRenderTest` as it stands on the tip, run over each state's library: the real bar, held on its first tab for half a second.
Page at a quarter scale, Linux CPU. Flat pages only, no text; the table's medians for the tip are read from this run. The test fails on
the two older states and passes on the tip.*

## 4. The ink in the corners

iOS's blue is .57, .68 and .58 of the ink's own at 3, 5 and 8 px inside the rim at the upper right and lower left, .96 at 16 px (LOLL8185
25.4-27.0 s). Ours is set to .55 from those figures. Until `863e240b` no shipped style received it.

| Blue against green, px inside the rim | 3 | 5 | 8 | 12 | 16 |
| :-- | --: | --: | --: | --: | --: |
| Upper right | .60 | .59 | .70 | .96 | 1.00 |
| Lower left, on `e600645f` | .68 | .77 | .87 | .99 | 1.00 |
| Lower left, now | .56 | .60 | .87 | 1.00 | 1.00 |
| Upper left, lower right | 1.00 | 1.00 | 1.00 | 1.00 | 1.00 |

![White ink under the held dark lens, before and after](corner-ink.png)

*Left the state of `863e240b` with its ink share sent as before that commit, so that it never reaches the shader; right `p7/landing`. The picture `GlassHeldInkCornerTest` writes: the real bar with white ink
over all of it, so every corner has some; twice the size, Linux CPU. The table is read along rays from the lens's own outline.*

`GlassHeldInkCornerTest` failed on `e600645f` for two reasons. It read beside the corner: it took the lens to be centred on x 525 and 350 px wide, where the test
window cuts the scene to 1024 px, so the centre is 512 and the lens 330 px. And the lower left did differ: the green's depth was a share of the lens's band, which
is narrower where the rim faces down. It is now a share of the whole band at both corners. Read in the right place, over 3-8 px: upper right .62, lower left .68
(limits .50 to .75, unchanged).

## 5. The bar's upward pull

| Finger 360 px up, px | iOS | Before | After |
| :-- | --: | --: | --: |
| Bar's top edge | 3 | 9.6 | 3.0 |
| Bottom edge | 1 | 3.9 | 1.1 |
| Left end | | 12.8 | 4.2 |
| Width | 6 | 26 (computed) | 8.4 |

![The bar's top edge and left end, held and pulled, before and after](pull.png)

*Top before, bottom after. From the left: the top edge held (frame 2330) and with the finger 360 px up (frame 2520), then the left end, held and pulled;
six times the size, levels times 1.6. The pull of the 18 November take, whose finger is known. Our width is twice the left end's. The held lens keeps
its size and its rows meanwhile, where iOS's creeps up 2-3 px; its middle moves 3 px to the left with the bar's end.*
