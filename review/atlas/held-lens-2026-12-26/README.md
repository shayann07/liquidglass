# The dark tab bar's held lens against the iPhone (#247): 26 December 2026

`GlassTabBarStyle.Calm()`, dark, against the iOS recordings docs/2, LOLL8185 and IMG_6756 and one take of 18 November whose finger is known.
All lengths are pixels at 3 px per dp; the bar is 834 x 186, its resting pill 285 wide. The recordings are private: only our renders and the
numbers are here. "Before" is `733d1000`. Not checked on a phone. The figures are Compose's; the ports carry the same shaders, and the Skia, npm, React Native and .NET selectors the motion.

"Model" marks a figure from a script port of the selector's motion, played with the recording's inferred finger; "render" one read from desktop GPU
replays of the sample's phone scene. iOS's figures are measured; our constants are authored against them.

## 1. Dark crescents along the bar's edge

While the lens is held, the page's black shows between its rim and the bar's edge as two dark crescents. Ours ran on and ended in straight cuts;
iOS's close in a curl. Twelve rows under iOS's crown all show the page row 2 px inside the rim, so the lens's source depth levels off there.

| At half the bar's grey | iOS | Before | After |
| :-- | --: | --: | --: |
| Crescent width, LOLL8185 24.38 s (render) | 182 | cut straight | 168 |

An earlier reading, at another level, gave 205-210 for iOS and 233-245 for ours.

## 2. The lens in motion

| | iOS | Before | After | |
| :-- | --: | --: | --: | :-- |
| Size in a fast scrub, docs/2 19.4-21.9 s | 364 x 189 | 390-430 x 146-168 | | measured, model |
| Width and height over it, rms difference | | 58 / 44 | 10 / 7 | model, 22 frames |
| Let go moving onto the middle tab, 6.79 s: left / right edge, rms | | 18.7 / 14.2 | 9.0 / 3.8 | model |
| Thrown at an end: how far the trailing edge passes its rest | 31-38 | 42-43 | 39-41 | model, 16 throws |
| Height after a stroke, LOLL8185 21.4-22.1 s | 207, 225, 219 | flat | peak 221 | model |

- The older rule, a lens that flattens with speed, came from one frame whose lens stands 6-12 px below the bar's middle (below).
- Three quick throws (docs/2 8.62, 10.99 and 24.06 s) and 15.77 s stay 9-16 px rms off.
- Of the four releases named for the middle tab only docs/2 6.79 s is one: at JGEY2190 13.39 s the page changes under it, at 24.40 s the lens goes
  on to the left end, and at IMG_6756 50.36 s it is still held.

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

## 4. Not shown yet

- Far cap: red above and blue below stand 14-18 levels apart from the other channels, iOS 16-23. Read in a script render of the shader, not in the bar.
- Corner ink: iOS's blue is .57, .68 and .58 of the ink's own at 3, 5 and 8 px inside the rim at the upper right and lower left, .96 at 16 px.
  Ours is set to .55 from those figures. Until 863e240b no shipped style received it, so no earlier picture shows it; the test is not run yet.
- The bar's pull: at 360 px iOS's top edge moves 3 px, bottom 1, sides 6; ours 3.3, 1.2 and 9 (computed; 9.6, 3.6 and 26 before).
