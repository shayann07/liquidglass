## 31 December, evening (`p13/next`)

- [ ] The drawer over a top bar on an Android phone: tested on the desktop only (the demo has no drawer).
- [ ] The wait of `opensMenu` on an iPhone: find a native pull-down button to measure.
- [ ] The glass's own blurs on the desktop and the web go through `platformBlurRadiusForSigma`, which hands over a sigma where Compose takes a radius. Correcting it needs the desktop fits done again.
- [ ] The rest of milestone 2.0.1: #271 to #273 and #275.

## 31 December: the last changes of 2.0.0 (`p13/final`)

- Joined: title under the top bar, the menu (colour, place, slide), the slider's bubble (first frame 80 to 48 ms in the test clock, not checked on a phone), words on see-through tiles, the `Calm()` bar at 62 dp. `docs/development-status.md` has what is measured, authored and not matched.
- Menu not matched: horizontal place, one movement from the button, the dark panel brightening under a finger. The ports have none of the five.
- Next: the full test run, then the phone check, films and the owner's look, then the pull request on his yes.

## 31 December: the second candidate (`p12/second`)

- `p10/final` plus: the held dark bar lights up as iOS 27.4's (owner approved), a glass `Scaffold` keeps the app's accessibility settings, a dragged switch's track changes under the finger.
- The ports' shader exports are regenerated. They draw no finger light, so their exported lift stays a tap's, 13 of 255, and their selector data is unchanged.
- Not checked on a phone. A full test run of this tip comes before the pull request.

## Release walk (27 December)

Before 2.0.0 (28 December):

- [x] (done, 30 December: 18 ms on average on the iPhone; the owner judged it by feel on the 29th) The tab bar's drag on an iPhone 13 at 60 pictures a second in the web demo (about 25 on 28 December, 55 on the 29th: 18 ms on average, one in six over 20 ms).
- [x] The same cuts on Android, measured on a budget phone: the realme RMX3939 drags at 60 pictures a second (29 December).
- [x] (let go by the owner, 30 December: the phone is gone; a slower one, the realme RMX3939, runs at 60) The Redmi Note 13 with those cuts (about 8 a second before them; it is no longer here).
- [x] (31 December: 3 to 6 pictures over 34 ms per switch, was 8 to 13, most of them 14 to 28 ms; the owner tried it and approved) A tap on the sheet's segments at 60 pictures a second on an iPhone 13 (20 to 25 on 30 December: the sheet, the fade and the lens move at once).
- [ ] (31 December: the segments and the sheet by injected touches on a Pixel 7, 11 ms a picture; not by hand, nor the switch) The switch, slider and segments by finger on an Android phone with the new bubble.
- [x] (done, 30 December: the owner tapped it on his iPhone: "Looks right") The earlier start of a tapped control on an iPhone, judged in motion by the owner.
- [ ] The remaining differences from iOS (#247; its rows are in the sections below).
- [x] Frosted panels blur what is behind them as far on the desktop and the web as on Android (#262).
- [x] The web demo's first visit shows the app before the glass is compiled (#78; 2 s instead of 20, Chrome on a computer, 29 December).
- [x] README: nine short clips of what the glass does.
- [x] A web demo tab in the background draws nothing and gives back its graphics memory (checked in Edge, 29 December: no frame in 12 s). Four of them made a sheet on the front one take 3 s instead of 0.7 on the iPhone; not measured there again.
- [x] A sheet's opening on the iPhone was three pictures; it is about 20 now (29 December, about 25 a second). A half-resolution sheet was tried and gained nothing.
- [x] On an iPhone the open search has its caret and the keyboard after one tap (29 December).
- [x] The ports copied the whole page for each drawing of the lens (`composeThrough` in the Skia port and its copies, `GlassPainter.cs`); they now copy what the lens reaches (React Native, npm, Skia, .NET).

Open, by group. Owner, 28 December: all of it belongs to 2.0.0; a line leaves this list only when it is done or shown to be out of date. Slow budget phones: #250 is closed, what is left is #278, for 2.0.1. Devices nobody here has: #63, #64, #67, #74, #75 (#65 was tried on a Galaxy A51 and stays open). The rows
of October and November further down are the record of their day: check one against the code before working on it.

- [x] (1 January) Release day: delete `extra.published` in `mkdocs.yml` and the line "2.0.0 is not published yet" in `README.md`; set
  `packageVersion` in `apps/desktop/build.gradle.kts` to the release's version.
- [x] (let go by the owner, 30 December: no Apple screen to compare with) Dark held lens over a plain salmon page (224/172/140, Pixel 7): 246/222/177, a yellow where the page is pink. Red stops near 246 while
  green and blue rise by 1.26-1.29. iOS has no reading for such a page.
- [x] (explained, 30 December: the measured rim fold, which mirrors the page in the outer 12 px or so of the bar; Compose and iOS have it too) .NET: faint repeats of the page in the enlarged bar (`review/atlas/stack-renders-2026-12-27`).
- [x] Qt and Flutter: faint steps beside a sharp bright edge under a card; perhaps the thirteen-tap kernel. Same evidence.
- [x] Before 2.0.0, owner's decision of 27 December: quick flicks closer to iOS and a faster first visit of the web demo. What is left of the web demo's
  first load is #78 and the row "#78, 27 Dec" below.
- [x] Ink on glass that follows the backdrop (`p8/ink`), on by default by the owner's decision; accents keep their hue and colour.
- [ ] (30 December, half done: still two or three frames late, because a page must be drawn once before it can be read; what was wrong fades instead of snapping) Readable text: a new screen shows the theme's ink until its second or third frame (0.17 s on the busy test screen, during the opening), then snaps.
- [x] (30 December: done, only what is under the content's part of the glass counts) Readable text: the glass's tone beside a much darker area is predicted too dark, so white text can stay where black reads better. Test screen on a
  Pixel 7, first pink card under the black app bar: white 3.5:1, black would be 5.2:1. The same card further down is right. Likely cause,
  not tested: `levelsUnder` takes the page through the wide blur only and leaves out the shader's detail term (`fineShare`, `detailLift`), which is sharper.
  The same shows on stripes: a floating button of the dark catalogue is predicted at .164 to .233 and drawn at .119 to .255, a tie between black and white
  that was taken for black 15 % better.
- [x] (30 December: judged under the content now; hard stripes let go by the owner, "Compose" and "Tonal" read no better) Readable text: the side is judged over the whole piece of glass, not under the label. On the dark catalogue's stripes two floating buttons' icons read
  2.8:1 with it (4.8 and 4.6 without), "Compose" 3.4 and "Tonal" 3.8 (4.2 without); three icons gain, to 4.4-5.0. Keeping the theme's side on a near tie
  was tried and helped none of the four. The better way, not built: weigh the middle, where the content is.
- [x] Aimed at 4.6 since 29 December. Readable text: a light dialog's body text over a black page reads 4.45:1 at its worst pixel (4.5 aimed at, from the predicted tone); the fixed colour read 4.5.
- [x] Readable text on a segmented control in a light theme (4.05-4.13:1): the prediction left out the light bar's top shade, which reaches the
  labels of a bar 40 dp high (`GlassTopShade.at`).
- [x] Readable text on a one-line tooltip at the edge of the page (4.07:1 over pink in a dark theme): the glass shows the app's background there,
  and the prediction left it out (`GlassPageEdge`).
- [x] The frost of a panel (`backdropSigma`) reached four times as far on the desktop and the web as on Android: chained ahead of the material, it
  blurred the quarter-size wide copy too. It is baked into the recording of the page on every platform, for merged glass as well (#262).
- [x] (kept as it is, 29 December: two roots on one page share its main thread and GPU, so the saving helps both; a kept picture is 100 ms old at most)
  `GlassTravel` counts the travelling lenses of the whole process. With two separate `LiquidGlassTheme` roots on one web page a lens in one has the
  other draw from kept pictures too (at most 100 ms old, a level or so off). Belongs to the `GlassRegion` (review of #264).
- [ ] Readable text on a crowded screen (Pixel 7, 40-odd pieces of glass): p90 frame +1.31 ms, limit +1.0; main thread per frame p90 +0.48 ms. Not explained. First
  suspects: accents are worked out anew in every frame of a fade (`onGlass`), and all pieces change at once.
- [ ] (30 December: a menu's copy is one picture instead of four, and at rest its glass is not worked out again; not timed on a graphics card) Readable text on the desktop and the web: a reading under an open menu or dialog takes over half a frame's work (likely the glass behind it, drawn again at full size), four times a second
  while something changes and once a second at rest. Read the page without its glass there, or remember the last copy while nothing under the menu changed. Not measured on a GPU.
- [x] (let go by the owner, 30 December: the workaround is explained in `codeql.yml`; nothing here can remove it) CodeQL reads Kotlin below 2.4.30 only, so its job compiles the source with 2.4.21 (`codeql.yml`). Take that step out when it supports 2.5.
- [x] Android 14+: a copy of the page made while nothing is drawn (120 ms after the last draw) might take a layer change with it that the window has not drawn yet. Not reproduced on a Redmi Note 13 (Android 15): 61 one-step `graphicsLayer` changes, 8 of them 3 to 11 ms before such a copy, were all drawn (`ReadableTextOnDeviceTest`).
- [x] (30 December: a row that comes later starts right, in frame 1 or 2) New text shows the app's own colour for its first frames before readable text knows it, for example list items that scroll in over a page of the other tone.
- [x] Readable text reaches Material's date pickers (29 December). `Text(color = ...)`, `Icon(tint = ...)` and the time picker keep their colours by design (docs/accessibility.md).
- [x] (done, 30 December: Firefox 157, wide and phone wide, both themes, top to bottom: no error, nothing cut off; the loose lens does not bend there, a documented limit) Site front page: Firefox. (Safari on an iPhone 13 looked at on 29 December, top to bottom: right after two fixes, the planet over the words and the code card over the app's tab bar.)

## Increase Contrast (26 December, `p4/contrast`)

- [x] Ports: regenerate the shaders and set `uContrastSolid` in every hand-written setter; until a port sets it, its increased contrast draws no solid.
- [x] Search row with a light bar style under a dark theme: search button, close button and tab circle take the bar's side, and so do their glyphs (29 December).

## #247 remaining iPhone rows (25 December, `p4/rows247b`)

- [x] Dark bar's bottom edge, throws at the end wall (#95), held lens's crown and width (#238), fringe of a new hold (#107): numbers in
      `review/atlas/iphone-parity-2026-12-25`.
- [x] #238, the 5-8 px rise: not the wall. The height is its own spring; it also dips and rises far from the ends (`p5/dark`).
- [x] Green ink at the held dark lens's two corners: .62 and .68 over 3-8 px (iOS .57-.68). `GlassHeldInkCornerTest` read beside the corner, and the lower left was short.
- [x] Landing on a middle tab: the lens is inside the bar from 6.87 s of docs/2, no stripes. The height fall was not the cause to change: the landing had no squash.
- [x] (let go by the owner, 30 December: one pixel) Let go at 8 slots/s over a middle tab the lens still stands about 1 px over each edge until 375 ms after the lift (model).
- [x] (let go by the owner, 30 December: its reference was iOS 26 and is deleted) The dark lens's ink at the upper left goes teal along the rim where iOS's stays blue (blue over green 1.03 at 3-8 px, iOS 1.5-1.7; LOLL8185 26.0 s). Older than this work.
- [x] Crescents, far-cap colours, the bar's upward pull, letting go in motion on a middle tab, throws at an end
      (31-38 px on iOS, ours 39-41), the lens's shape while dragged: `review/atlas/held-lens-2026-12-26`.
- [x] Letting go: quick flicks at docs/2 8.62, 10.99, 15.77 and 24.06 s, 1-7 px rms off on the same rows (iOS's own far flicks: 7 apart). The replay's finger was wrong, and a
      lens let go far from an end closed too early (`releaseCarriedWidth`); its height does not matter. `review/atlas/held-lens-2026-12-26`, "Quick flicks".
- [x] `releaseCarriedWidth` is in the canvas and .NET selectors, held by two far flicks in the port fixture; seen on a Pixel 7.
- [x] `tools/reference-replay/v2-script.txt` has the fingers fitted to the rim of iOS's lens (29 December).
- [x] (let go by the owner, 30 December: no recording shows the finger) Far flicks in the first 0.15 s after the lift: iOS's trailing edge is 12-37 px from ours. Needs a recording that shows the finger, for the moment of the lift.
- [x] (out of date, 29 December) iOS's lens is flatter and wider where it stands below the bar's middle (docs/2 18.89-19.10 s, 6-12 px low). Why it stands low is not
      in the recording; a clip with a known finger height would tell. Ours stays centred by decision.
- [x] Ports: regenerate the shader copies and mirror the motion (slow release, throw squash and fade, crown, hold fringe) in the web, React Native and .NET selectors.
- [x] #92 item 59, the search button's poles "13 levels brighter": a scoring fault, no difference. It read iOS at IMG_6756 34.3 s, a frame in
      which the button still moves by a fraction of a pixel (61 84 68). At rest (34.2, 34.5, 35.0 and 48.0 s) iOS reads 96-98, ours 98.
- [x] Item 116, the faint lift inside that rim: no difference left. Rows 3 to 11 inside the top read 42 41 39 38 37 36 on iOS and 41 40 39 38 37 36
      in ours, the sides 32 on both (IMG_6756 34.5 s against a rest replay, 26 December).
- [x] (let go by the owner, 30 December: twelve more samples a pixel on every phone) iOS's resting pill blurs the page under it more than ours: page text under it keeps 0.21 of the contrast it has in the dark bar on iOS, ours 0.34
      (was 0.81; 26 December). Seven samples leave a faint double image of large text; nineteen gave 0.26 without it, too dear on a weak tablet.
- [x] iOS's light bars mirror text at the bottom edge too (IMG_7048 75 s): light Calm's bar lies on the measured rest map (26 December).

## Found by the planets app (26 December, `p4/planets`; library, not fixed there)

- [x] Glass in the overlay (sheet, search panel) showed the page without the scrim laid over it (`GlassOverWhatIsUnderItTest`).
- [x] `GlassMaterialDefaults.prominent` in the light appearance: white text 3.2:1 over a pale page (`GlassInkContrastTest`). The strength is
      authored: no iPhone recording at hand shows a light tinted button.
- [x] A sheet composed in the same frame as a pager's page lay under that page's cards.
- [x] After a theme change the glass keeps the old appearance for one frame; glass new to a screen appears one frame late.
- [x] At a font scale of 2 the tab bar cut "Planets"; the segmented control is 40 dp high, below 48 (`GlassTabRoomTest`).
- [x] Glass inside a sheet: the segmented control's rim bends the sharp page, not the sheet's frosted picture, so a hard blue or brown streak runs
      along it over Neptune and Jupiter in the light appearance.
- [x] (31 December: 11 ms median, 13 to 14 at the 90th percentile, release build of the planets demo, by injected taps; that screen is lighter than the catalogue this was measured on) Pixel 7, tab change over a page: 61 ms median, 89 at the 90th percentile, 34 of 134 frames missed at the first change after a start;
      18 / 35 ms and about 2 % at later ones; 9 / 11 ms with the stand-in instead of glass. The page behind is not the cost (18 / 32 without it).
      Likely full render scale before the adaptive quality lowers it; not proven.

## Four faults from the Pixel 7 walk (26 December, `p4/robust`)

- [x] Remove animations live; search survives a rotation; dialog corner seam; quiet text and actions on Material 3 panels;
      landscape search above the keyboard in the sample.
- [x] All four seen on the Pixel 7.
- [x] Regenerate the ports' shaders with the next batch.
- [x] Accents over dark or strong art (a selected tab 1.9:1) and any text on dark glass over white: `p8/ink`, ink that follows the backdrop.

## #247 light-appearance rows (25 December, `p3/light247`)

- [x] #239 join's height, width 9.4 -> 6 dp. #104 bar ends, items 52 and 53. #103 item 97: within its gate, no change.
- [x] The join stays open under the held lens; rainbow and grey past the bar, neutral crown (#104, item 51); lens outline outside the glass;
      `outerContour`'s diagonals: at 50-80 degrees the darkest pixel is within 1-5 levels of iOS's (was up to 16). `review/atlas/light-rows-2026-12-26`, `p5/light`.
- [x] (let go by the owner, 30 December: three levels past a limit of our own; alike by eye) #239 join's outline: darkest pixel off by 17 (left arm, was 24), 0 (throat, was 6) and 6 (right arm, was 16), gate 5. The left arm's total
      darkness agrees (150 against 155 levels px), so iOS's line is narrower there; the bar's own cap at that angle agrees, so it is not the contour.
- [x] #104 top band: the page line inside the held light lens covers 12 rows on 11fb03d7 (was 2, iOS 12), 141 levels px in all (was 49, iOS 161), darkest 232
      (was 235, iOS 227), median of six frames.
- [x] (let go by the owner, 30 December: one row four pixels past a limit of our own; alike by eye) #107 row 107.5: outline 7 / 2 / 3 px (gate 6; the 7 is two dips one level apart changing places, was 4), depth +14.2 / -16.1 / +7.1 (gates 7 / 10 / 10, one-sided:
      only the upper row fails). With the older lean of 4.9 dp the depth passed (-15.5 / -12.1 / +9.5) and the place did not (8 / 6 / 7 px): no lean passes both.
- [x] The light lens arriving on the last tab: 359 px, iOS 361 (IMG_7049 37.5 s; was 343).
- [x] (let go by the owner, 30 December: the finger's place in that recording is a guess) Light: when the finger lifts the opening over the search button closes early (25 px at 44.53 s of IMG_7048, iOS 106). The replay's lift is 14 ms early and its lens 17 px
      short; about a frame is left with both corrected. The lens's own fall agrees with iOS's within 9 ms. Do not widen the join for it: iOS has no neck there.
- [x] (let go by the owner, 30 December: two frames on a pale grey) Light: the pill's grey comes back about 50 ms before iOS's (27 ms after the bar's half shrink; iOS 79 and 81, IMG_7048 40.6 and 44.5 s).
- [x] (let go by the owner, 30 December: the finger's place in both recordings is a guess) On the last tab the light lens ends 5 px beyond iOS's in IMG_7049 37.6 s and 9 px short in IMG_7048 43.7 s: the finger's place is inferred in both, so one
      lean cannot meet both.
- [x] (let go by the owner, 30 December: 1.5 levels past a limit of our own; alike by eye) Toolbar pill over the lab stills: ends 7.5-7.6 levels rms in both appearances, dark top run 7.7 (gate 6; two iOS stills of one page differ by
      0.00, so the gate is fair). The 15.6 / 22.0 of the left cap was the test scene: it had the pill 1 px low and 2 px too wide.
- [x] Fixed 29 December. Below full render scale the outer contour still had the older straight fall, averaged over the pixel.

## #247 tap rows (25 December, `p3/taps247`)

- [x] (done, 30 December: the ink reaches the rim (`GlassTapInkReachTest`). The label stretches about 40 % of iOS's, because the bubble stays centred: the owner's decision) #94 item 23: iOS's icons and label stretch into the bubble's rim along its whole top and bottom run; ours stay clean
      (ink top row 484 against 468 px). The bubble's height was suspected and is not the cause. Suspected now, untested: once the tap is
      clear its fold is confined to the caps, `foldAtCorners = 1f` in `glassSelectorMaterial` (GlassTabBar.kt).
- [x] The pressed bar's glow under a tap: done on 25 December (`GlassBarTapGlow`); 54 against 41 was read before it.
- [x] (let go by the owner, 30 December: the two references contradict each other) A four-tab bubble is 333-347 px wide against iOS's 304 (App Store, 251 px pill), and an older still gives 330 on a 230 px pill. No single
      law fits both: the still needs at least 318 at mid-trip (`GlassTapPhaseReferenceTest`) and the law gives 321; any long-trip gain that
      narrows the App Store trip (tried .7, .5, .4, .2) takes it to 286-305, and moves the trip's own edges by under 3 px rms. Left as it is.
- [x] A quick one-tab bubble was 320 px wide: its mid-trip stretch now follows the press (340 px; iOS 359). On one scale iOS's two-tab bubble
      is wider still (374), so the authored rule in `GlassCalmSelectorTest` that a longer trip is wider agrees with iOS and stays.
- [x] Taps looked at on a Pixel 7, one, two and four tabs, dark and light; not compared with iOS frame by frame there.
- `tapDistanceLaw` constants no recording can pin (20 % either way moves no score by .3 px): the two-slot fall .18, late
  compact .20, area rates 58 / 34, wall reach and knee, long travel drive .3, the recoil's finish.

## #247 components rows (24 December, `p3/comp247`)

- [x] Core, `GlassScrollEdgeProfile.kt` KDoc: says what iOS 27 does at the bottom edge.
- [x] (30 December: done, within 5 levels of the iPhone's bar in dark) Core, `GlassScrollEdgeStyle.Hard` (0.90 / 0.18 toward the ground, authored) has a reference: the top bar of the same Settings take,
      dark. The bar is 302 px (101 dp) tall and flat over its whole height: black 0 -> 10, card 28.7 -> 21, green (47, 210, 88) ->
      about (22, 64, 34), white 255 -> about 65, the content blurred, and one brighter pixel row (44) at its lower edge.
- [ ] (30 December: read from pictures in both themes; the held timing stays the switch's own fit) Recordings: a native slider held and dragged, a native light switch and slider, held timing on a device.
- [x] (rows are 128 dp since 29 December; not read again on a phone) Scroll edge at offset 200: the fixture needs a flat block at least 45 dp tall under the edge there, so the blur
      (sigma 3.3 dp over a 35 dp band) cannot carry the stripes below into the tint reading.
- [ ] `GlassStyle.controlCenterTile` content: text, inset and secondary glyph levels are documented, nothing draws them.
- Kept: the light title pill's 6.9 against a gate of 6 (#97) is a conflict between two recordings; the lab model stays.

## The tab bar on a Pixel 7 (#100, 25 December, `p3/perf100`)

- [x] Measured again, 90 and 60 Hz, against 18 November: `review/atlas/pixel7-frame-budget-2026-12-25/`.
- [ ] (31 December: the first tap after a start has one to two pictures over 34 ms on a Pixel 7, 40 to 73 ms; later taps none or one) The first frame of a tap is still late more often than not (18.0-18.6 ms, 17 of 24); drags and holds mostly start on time since 26 December
      (`review/atlas/tab-bar-gpu-2026-12-26`).
- [x] The material's GPU work was up by an estimated 20 to 36 % since 18 November; 26 December took 18 to 31 % off.
- [x] (let go by the owner, 30 December: nothing on the phone shows it) #72 item 86: page text under the dark bar is still legible; not compared with an iPhone.

## Search mode on a phone (#112, 25 December, `p3/perf100`)

- [x] The hole in the open field and the second circle on opening.
- [x] Found by Claude, on main too: after closing, the resting bar loses its glass (keyboard up) or its selection and the search icon
  (keyboard away). Repro: `PhoneActivity --ez search true`, tap search, back, tap the X.
- [x] `GlassEffectContainer` keeping an old captured value, suspected from the code: not reproduced. `GlassPortalValuesTest` changes a value in
  each of the first five frames, for a container and a bar; every value arrives.

## Adaptive resolution (#250, review of #253)

- [x] (out of date, 29 December) A press that lands in the one frame between a resolution step and its recomposition loses its glass response (the click itself
      arrives). The cause named here, a step replacing the region and its entries, is gone since 25 December: they stay and only the settings
      change (`GlassThemeStepKeepsGlassTest`). Open: a press timed into that very frame has not been tried again.
- [x] A press that lands in the one frame between a resolution step and its recomposition lost its glass response: a step no longer
      recomposes or replaces anything, it only draws (26 December).
- [x] Wide, soft, broken outline on the resting search button after several holds (`GlassLoweredScaleTest`).
- [x] Look at both on the Pixel 7: eight holds in a row, then the resting button; and a hold frame by frame (26 December).
- [x] A control on a glass sheet bent the sharp page at its rim (`GlassInFrostedGlassTest`).
- [x] A menu opened over a sheet, the scrim under a sheet, a sheet over glass on the page, and a control on a card of the page (26 December).
- [x] (let go by the owner, 30 December: a documented limit; sheets, menus and dialogs over glass are right) Two separate pieces of glass on the page that overlap: the upper one still samples the bare page.
- [x] The rim highlight and the edge light are a fixed number of layer pixels wide at a lowered scale: measured on 29 December, a dark button's rim
      keeps 90 % of its light at a half and 81 % at a quarter (`GlassRimScaleTest`), so it stays. Not measured: the held lens's outline.

## The first tap after a cold start (#71, 25 December, `p3/perf100`)

- [x] The mid-tap compile (476-493 ms) is gone on the Pixel 7 over 35 widths and 44 heights; `GlassLayerGridTest`.
- [ ] (31 December: 40 to 73 ms on a Pixel 7; other phones not measured) The first tap still has a 70-140 ms frame; other phones and densities not measured.

## Glass that is not placed (25 December, `p3/perf100`)

- [x] Found by Claude: a card list opened with Card 5 over Card 4. The overlay now follows placement; `GlassUnplacedTest`; seen on a Pixel 7.
- [x] An `INVISIBLE` glass child of a `LiquidGlassView` still showed its glass and content: fixed with a holder per child, device test green (Pixel 7).

## A glass list's GPU cost on the Pixel 7 (25 December, `p3/perf100`, part of #100)

- Stage 1, merged: resting program on Android, card list 25.2 -> 15.1 ms (0.7: 13.6 -> 11.2). Warm-up (14afa7a9) builds one of the full program's two pipelines; the other still lands on the first tab bar screen after a card-only screen (516 ms frame, was 243; once per install; what distinguishes it is unknown, a clipped draw is not it). Open: sheets, dialogs and search not tried on the phone; desktop/web still one program; folding the press uniforms or the profile needs the full program warmed first (a first switch cost 603 + 443 ms of pipeline compiles in the experiment).

- [x] Measured by build and by stage (`review/atlas/card-list-gpu-2026-12-25`): 16.6 ms a frame in September, 25.6 now; half of it is shader
      branches a card never takes.
- [x] A smaller program for resting glass (constants for unused uniforms, or a split shader): owned by the shader split. Measure the second
      program's compile time and the 1-level step when a press swaps programs.

## #249 release builds crash with a tab bar (24 December)

- [x] Split the bar's body; guard test; pixel-identical replay.
- [x] The split release build runs on Android 9 and 17 (`main` crashes there).
- [x] Launch it on the Android 14 tablet (it was away).
- [x] Is the published 1.0.0 affected? No (29 December): the tablet's `dex2oat` passes it and refuses the known bad build.
- [ ] `liquidGlassCore`'s draw function has 394 registers. A strict class check (`dex2oat --compiler-filter=verify --abort-on-hard-verifier-error`, Android 14 tablet) accepts the whole sample app of 29 December; the fault moves with any code change, so run it again on the release build.
- [x] Report the D8 fault upstream: not needed, D8 9.4.36 and 9.5.31 no longer make it (R8 commit `c2ca194d`, b/582226640, fits). AGP 9.5.3 still carries 9.5.29, so the split stays ([versions](../review/atlas/tab-bar-verify-error-2026-12-24/README.md#which-d8-versions-29-december)).

## #140 Views interop (22 December)

- [x] `LiquidGlassView` + `View.glassBackground`, sample `XmlInteropActivity`, eight device tests, docs, evidence.
- [x] (done, 30 December: Huawei JKM-LX1, Android 9: ten tests pass, a right-to-left one among them) Run the `LiquidGlassView` device tests on Android 12 or older (the stand-in) and in a right-to-left layout.
- [x] (let go by the owner, 30 December: the device tests were run by hand on Android 9 instead) An emulator job in CI for `:sample:connectedDebugAndroidTest`.

## #192 dark held lens over light pages (22 December, `p3/lens192`)

- [x] Dark-type pass refitted on real type: `186 + 0.33` (was `114 + 0.65`); changelog, status, tab-bar guide.
- [x] (let go by the owner, 30 December: no iOS reading for coloured type) Device capture; mid-grey and coloured type against iOS (not recorded); a clear bar over a light page (not recorded); ports do not carry the pass.

## Found by the owner on an iPhone 13 (29 December, `p9/feel`)

- [x] First press of the bubble, first drag to the corner tab, first sheet: a hitch, never again after. The demo links their programs while it loads (`index.html`, `tools/record_web_programs.mjs`). Longest frame, cold: 1340 -> 106 to 124 ms, -> 52 ms, 460 -> 92 ms.
- [x] Glass pulled up let go: Compose web leaves vertical moves to the browser. `touch-action` in the demo, a note in `docs/limitations.md`. Seen on the iPhone.
- [x] The search field did not press or pull. `SearchBar` is interactive. Seen on the iPhone.
- [x] A held button in the sheet was cut at the sheet's edge: room for the press in the sample (`PressRoom`). Seen on the iPhone.
- [x] The sheet jumped when Facts and Moons changed places: `heightWithoutJumps`. Not yet seen on the iPhone.
- [x] (30 and 31 December: measured in both themes on iOS 27.4, tested, on the iPhone, approved by the owner) The Facts/Moons switch behaves unlike iOS's: `GlassTabBarStyle.Segmented`, measured on iOS 27.3's Settings in dark. Written; pictures, tests and the iPhone are open. Light is Apple's published colour, not measured.
- [x] (31 December: about 17 ms median, 47 to 62 at the 90th percentile; the owner approved the opening on 30 December) The sheet opens slowly on the iPhone: 90 to 115 ms a frame with nothing left to link.

## #250 weak GPUs (24 December, `p3/adapt250`)

- [x] Adaptive resolution on by default, any frame rate, floor 0.25, rule tests, docs.
- [x] Device run on the G-Tab C30 (29 December, three scrolls down and up, median frame): `MaterialConversionActivity` at fixed `renderScale` 1 / 0.5 / 0.25: 350 / 150 / 113 ms, adaptive 133 (it settles on 0.25); `GalleryActivity` adaptive off 850, on 350.
- [x] Pixel 7 (25 December): the tab bar never steps; a list of glass cards steps to 0.5625 and late frames fall from 80 % to 15 % (`review/atlas/adaptive-default-2026-12-25`).
- [x] A step no longer lands under a press held motionless: it waits for the lift (`GlassHeldPresses`, 25 December). Unit tests of the count only; not seen on a device.
- [x] Where the frame time goes on the tablet (26 December): the resting bar and search button, redrawn with every frame of a lens drag. Joined program: -21 % at full resolution, no proven change at a quarter.
- [x] Desktop crash in Skia while the page behind glass is read (found by Claude, 29 December, drawing the README clips): `GlassPageProbe.skiko.kt` keeps the canvas; `GlassPageCopyGarbageTest` dies with the old call. The cause is upstream (`GraphicsLayer.toImageBitmap` with Skiko's `RenderNode.drawInto`), reported as [SKIKO-1251](https://youtrack.jetbrains.com/issue/SKIKO-1251).
- [x] The selected tab's label at 3.5:1 over mid tones on the new dark bar (found by Claude, 29 December, `GlassForegroundContrastTest`): two ink decisions, `GlassInkRaise` for the held lens.
- [x] The first start after an install (found by Claude, 29 December): everything waited for one frame in which the graphics chip linked five glass programs, 8.9 s on a realme RMX3939. The page now comes first (`GlassFirstStart`): 0.9 to 1.0 s on the realme (was 4.6) and 0.9 to 1.0 s on the tablet, the glass 4.4 to 4.7 s later. Not measured with it: the Pixel 7 and the Galaxy S24+.
- [x] **Best next step for speed on Adreno: draw the held lens only where it is, without a second pipeline.** Its node is as wide as the widest lens; clipping its three passes to the body, with a smaller
      backdrop, works but was taken out before 2.0.0. The code is commit 709a4f02 on the local branch `p5/phone-steps` (not pushed; it is lost with that branch).
      Gain: Galaxy S24+ median clock 366 MHz in taps and 500 in drags and holds, 578 / 629 / 720 without; late frames after the first 1.7 % instead of 5.4 % in taps, 3.6 instead of 7.6 in holds. Pixel 7
      1 to 2 ms off the first frame, clock 202 instead of 251 to 302.
      Price: a clipped effect is another GPU pipeline of the same program. Galaxy, once per install: slowest frame of the start 2.24-2.36 s instead of 1.69-1.75, of the first tap 0.40-0.44 instead of 0.19-0.20.
      Failed: (1) warming the full program in the start as well: the second pipeline still lands in the first tap; (2) a clip that always stays 4 px inside the layer, warmed in the same shape: start 1.52-1.55, but
      1.02 s in the first tap. Error to correct first: `GlassPoseRender.reach` does not hold a body taller than wide (a negative spine), so it can cut the lens (`theReachHoldsEveryCoveredPixel`).
      Not tried: leaving early in the shader outside the body.
- [x] (let go by the owner, 30 December: 1 ms on one fast phone, no cause found in five rounds) Galaxy S24+: a tap's first frame needs about 1 ms more GPU time than with 04cfd7ad (25.0-25.5 against 23.8-24.4, five rounds). Cause not found; not the joined program and not the skipped work.
- [x] (out of date, 29 December) The rule that lowers the resolution: the candidate 04cfd7ad stayed at 83-86 ms a frame in lens drags on the tablet, though a fixed quarter takes 43. Log the step it settles on.
- [x] #250, 1.0.0 against the build of cd6e729a (29 December, six half-second scrolls, app compiled, defaults of each; pictures drawn / median frame time): tablet, Material list 25 / 750 ms -> 100 / 109 ms, Gallery 26 / 750 -> 62 / 250; realme RMX3939, 52 / 150 -> 149 / 16 and 45 / 200 -> 147 / 40.
- [x] (let go by the owner, 30 December: a documented limit: 750 to 109 ms a frame since 1.0.0; a cheaper tier is a project of its own) #250: those figures are in `docs/limitations.md`. The tablet's Gallery is still not smooth at the lowest automatic step; a cheaper tier of the material is not built.
- [x] (let go by the owner, 30 December: it would change the picture to save work nobody sees) The search button is drawn again on nearly every frame of a drag because its neck moves by about 0.3 px a frame. Rounding the neck would save that; it changes the picture.

## Calm selector pass (22 December)

- [x] Tap: pill until mid-trip, clear bubble of the bar's height, late rise; hold takeover; end wall on 2-5 tabs; #235 waist; #237 lean; #239 light neck.
- [x] Ports: selector mirrors, regenerated shaders and fixtures; changelog, status, tab-bar guide, evidence page.
- [x] (out of date, 29 December) Vertical lean of the bubble and held lens toward the finger (owner decision; needs a clip with a known finger height).
- [x] Provenance pass over the authored `tapDistanceLaw` constants; stronger content smear at the bubble's ends; device capture.

## #196 Fluid default (19 November, `p3/114`)

- [x] `GlassInteraction.Fluid`, size policy, scroll cancel, Reduce Motion, ports and fixtures, docs.
- [ ] (31 December: a list under the bar scrolls at 11 ms a picture on a Pixel 7, by injected touches; no hand has tried it) Pixel feel check (buttons in a scrolling list, a FAB, a chip row); optional recording of non-search glass pulled (owner list #126).

## #112 search mode (18 November, `p3/112`)

- [x] State, geometry, expansion transition, tests, docs.
- [x] 22 December (`p3/search112`): press through the tap, centred and announced circle, focus on close, docked layout, measured sizes and spring (F-searchmode), sample wiring with IME padding and back.
- [ ] Device check (IME ride-up, dismiss-by-drag, back) on a phone; per-state row margins (decided: fit the row); close-button press, press light, accent glyph on release; spring overshoot; Material 3 `NavigationBar`; ports; replay and `search112.py` scoring.

## Scoring tools #101 (18 November, `p2/selector`)

- [x] Item 88 `--rim-exclude` split; [x] `--geometry` for IMG_7048 and the phone; [x] `replay_script.sh` dry run; [x] formation-continuity scorer.
- [x] (let go by the owner, 30 December: the recordings those tools scored are deleted) Render `ref/light/IMG_7048-hold.txt` (`calm-light`) and score it; [ ] run `replay_script.sh` on the Pixel (+-25 ms, +-6 px).

## Controls bundle (18 November, `feat/205-204-207-controls`)

- [x] #205 geometry and timing; press and release springs refitted to the visible lens (p3/205); [ ] track colours (owner decision: measured green 47,210,88 and grey 90,90,94 are not default), native thumb, light switch. Drag stretch: I-menus-dark holds (30.4-31.3 s, 32.6-33.5 s) are slow drags; width and height stay constant (178 x 115 px) while the lens moves 20 px, so no stretch at that speed; a fast drag is not recorded.
- [x] #204 `menu(dark)`; (let go by the owner, 30 December: nobody has seen a fault in them) held-out context menu (10-18 levels), rim and shadow, device capture.
- [x] #102 item 91: `GlassToolbarGroup` (authored geometry); [ ] measured group geometry, alert dialog look (authored, no recording).
- [x] #102 dark `menu(dark)` on the measured pop-up menu, `sheet(dark)` on the share sheet, device frames; [ ] sheet scrim (iOS none), colour, rim and shadow, light pop-up menu (not recorded).
- [x] #207 `Modifier.glassScrollEdge`; (let go by the owner, 30 December: nobody has seen a fault in it) sample scene, collapse timing, Pixel frame times, Android blur.

## #206 second pass and #113 (18 November, `p3/206`)

- [x] Element classes (toggle, wide, media, slider track) against the take; slider recipe; rim and contour by sector; flashlight press numbers (#113 item 128).
- [ ] Owner: named large-press interaction for quick-action buttons; a named vertical light for the tile; a deeper outer contour band (shader); the layer under the tiles
  against `systemBackdrop()`.
- [x] (out of date, 29 December) Glass text and quick-action circles (COSG3073 60-150 s): file the new issue (#113 step 4; not filed from here, no GitHub writes).
- [ ] Not measured: light appearance, a tile's press and hold, Tint Amount, active-tile rim.

## #206 Control Center tile (18 November, `feat/206-control-center`)

- [x] `GlassStyle.chromaGain` (unset = byte-identical), host routing in panel and container, morph, hidden overloads, ABI dump.
- [x] `controlCenterTile(active)`; `GlassControlCenterTileTest` (greys, 8 hues, active, container, morph, unset routing).
- [x] Docs, CHANGELOG, evidence `review/atlas/control-center-tile-2026-11-18`.
- [x] Full `:liquidglass:jvmTest --rerun` on the merged head: 531 tests, 0 failures.
- [x] Pixel 7 device check: tile interior within 1 level of the desktop render in 9 of 9 bands (`ColourTransferActivity --ez cc true`).
- [ ] Owner review of the authored rim and the active tile's chroma 0.5.
- [ ] Not measured: light appearance, press and hold, Tint Amount, active-tile rim, slider fill and thumb (#205), glyph vibrancy.

## #203 PR A (18 November, `feat/203a-tone-table`)

- [x] Whether the dark tone curve belongs before the blur: no (29 December). Over black and white stripes 2 px wide, which the blur
      flattens, iOS 27's lossless stills read 134; the curve after the blur gives 134, before it 108. Over the text page of the
      recording the present order predicts a median of 176 and a tenth percentile of 140, the other 166 and 118; iOS reads 174 and 134.
      The 169 noted before was read partly across the selected tab. The bar alone reads 174 to 177, ours 180 on the test's page.

- [x] Flat-backdrop knob, `+barlab`, tone table for Calm, CalmClear, Measured, V3, CalmRecordedSpace at 8 levels, card colours.
- [x] Step 0 (a)(b)(d): no inner band on the bar (the earlier reading averaged in pill columns), so `+barshade` is dropped. Open: the avatar re-read (touched bar, backdrop under it not yet measured) and the pill's edge falloff over black (iOS starts 1.5-2 dp further out; separate from #203).
- [x] Owner question 1 (Calm onto the lab material): yes, in both appearances (29 December, pictures beside iOS 27's App Store).

## #191 lens preset, #193 frame at any time (18 November, `feat/191-193-skia`, PR #221)

- [x] Skia and .NET: `lighting` option for free-standing lenses (on by default); bake, stateless draw and `NavigationBaker`; tests, README, CHANGELOG, evidence render.
- [x] After #217 merges: merge main into the branch, re-vendor ports/npm and ports/react-native, re-run the Skia suite.
- [x] (let go by the owner, 30 December: extras of ports, none asked for) Follow-ups named in the PR: Kotlin export of `clearLens` as a parity fixture, React Native `GlassLens` `lighting` prop, the lens's inside shadow share.

## #201 colour transfer (17 November, `feat/201-colour`)

- [x] Fit (per-channel gains, sRGB), shader, 27 cube assertions, private gates (cube, colour-pair stripes, grey lab).
- [x] Ports: every port sets the three uniforms on every call, zeros included; generated shaders carry the correction.
- [x] Merge main after #210; container shader carries the block; saturated container guard; zero-diff docs/1 replay (0 frames).
- [x] Merge main after #212; final suite (520, 0 failures), material3, ABI, scores and replay against f212 (0 of 1934).
- [ ] Owner review: derivation from `detailLift` (a dark-to-light morph dips toward the grey tone at its midpoint: 20 of 24
  channels below both ends, numbers in GlassLabModelTest.appearanceMorphMidpointColour).
- [x] Pixel 7 capture of `ColourTransferActivity` (18 Nov): 0 levels in all 18 cells against the desktop render; #213 merged.

## #200 measured three-term material (16 November, `feat/200-material-model`)

- [x] Re-score the private lab gate on the final commit: 1.43 / 1.42 on 9730618e.
- [x] docs/1 replay against a fresh main render: differences inside glass only, at most 7 levels; track unchanged.
- [x] Full suite after the `toolbarEarlier` change: 512 tests, 0 failures at 344fcf52 (6 forks).
- [x] (out of date, 29 December) Open items named in the entry: 6 px stripes (6.9 / 4.5), Tint 0/100 (#208), colour (#201), rim band (#202), tab bar (#203).
- [x] (let go by the owner, 30 December: the element engine keeps its own approximation, as its guide says; Flutter is compiled in CI) Not ported: npm HTML/CSS engine, `ports/web`. Not compiled: Flutter Dart.
- [x] Merged as #210 (8b303111). Late changes: merged glass (`GlassEffectContainer`) now draws the three-term material too; the detail kernel and the legibility term fade as the larger of the fine share and `|detailLift|` goes from 0.10 to 0.02 instead of switching off at one tint (worst adjacent whole-tint step 1.80 levels rms; main had 18.4 at Tint 92 to 93); remaining container parity is #211; #190 and #200 closed by #210.
- [x] #211: merged glass still lacks the legibility term, rim fringe, `uTintAbsorb`, rotated `softDetail` scatter and `Glass.light`.

## 2 November 2026 — Pixel 7 night (Claude)

The owner lent the Pixel 7 (Android 17, API 37, 90 Hz) for this one night; no Android device for the following week.
Everything below that says "device" was measured on it, release builds, `adb` from this machine; scripts under
`.local/hitch/` (private). Reference screen recordings for the week, dark and light (tap, hold, held drag, throw,
search press), are in `.local/hitch/lib/int1-*.mp4` (main + #168, #171, #172).

Merged tonight: #173 (#111 landing lift), #171 (#128 light held outline), #172 (#104 light lens shadow), #168 (#107 lens leans into the search button), #175 (#118 adaptive quality, closed), #176 (#70 two-tab taps; #70 stays open).

| Issue | Done tonight |
| :-- | :-- |
| #100 | Device timing posted. One deadline miss per tap, always its first frame: the GPU is at its idle clock (251-302 MHz; 23 and 19 ms of GPU), and later frames take 6-10 ms at 700-885 MHz. Render scale 0.75 lowers GPU p90 from 15-18 to 10-12 ms but not the first-frame miss. Item 81 (first tap after install): worst frame 45-61 ms (audit 70-119); AOT compiling does not change it (~21 ms of first-use recomposition, not JIT). Item 82 was the legacy jank counter (deadline misses 1.5-2 %). ADPF GPU `WorkDuration` hint on touch-down: no effect. Item 86: device text under the bar edge/contrast 6.9 % against the replay's 5.1 %, not yet conclusive. |
| #118 | #175: `LocalGlassAdaptiveQuality` (opt-in, Android). Verified on the device: no step on real taps; forced misses step 1 → 0.5 and back; a step waits for 300 ms of stillness because a rebuild under a finger cancelled the hold (found on the device, fixed, re-verified). Full suite 487/0. |
| #168, #171, #172 | Device evidence added to each PR (`device-pixel7.png` in its review folder: release builds, `adb exec-out screencap` taken 1.4-2.0 s into an `input swipe` hold, cropped to the bar): #171 top rim 229 (main 244, iOS 226); #172 no line inside the lower rim (row 2290: 254, main 238) and a gradual shadow below; #168 the lens reaches the search button in both appearances. |
| #173 | Device: a thrown lens stays milky 2-3 recorded frames (~60-90 ms) longer as it lands. |
| #70 | #176: Calm's tap clock runs 1.2× for two-tab trips (internal; Skia and .NET mirrored). docs/1 two-tab arrival +6 ms against iOS (was +39); JGEY2190 +65 (was +98, its remainder is not the clock). Device: blue-ink arrival 134 → 111 ms over 10 taps. The pill's level over 100-300 ms is unchanged (4.5 levels rms), so #70 stays open for the 150-167 ms bump. |
| #70 | 16 November: Calm taps landing on the first or last tab meet an end wall (reach 0.03 bar heights, authored; Skia and .NET mirrored). Lens end at 163 ms matches iOS (x 900 reads 0, main 20); 2 to 0 at 167 ms 55.4 (iOS 55.3, main 66.1); arrival unchanged. 0 to 2 at 183-217 ms reads 4 levels further from iOS (38 against 42), which is #94 item 23. Evidence: `review/atlas/tap-end-wall-2026-11-16`. #70 stays open. |
| #70 | 17 November (`fix/70-plateau`): a Calm tap that formed the selector past half keeps the formed lens's map in its fold until it settles (internal `tapKeepsFormedLens`, on in Calm; Skia and .NET mirrored). Cause of the early plateau end: the fold switched to the measured map the frame the formation fell below 0.5. 0 to 2 plateau end docs/1 212 ms (iOS 214, was 178), JGEY2190 215 (iOS 210, was 178); one-tab taps unchanged. Left: iOS fades its teardrops over ~3 frames, ours within one; five-tab longer trips unchanged. Evidence `review/atlas/tap-plateau-2026-11-17`. |
| #216 | 17 November (`fix/cap-cut`): a capsule on the measured resting map holds that map along its straight runs too (corners short of the half-height keep the corner-only lens; authored ramp over the last tenth of the radius) (was corner arcs only, blended over 0.2 R, which hooked text lines at each cap start: 3.46 rows/px). Measured on the Safari lab pill's horizontal stripes: run outer band 4.5-12.0 levels rms (main 12.0-25.6), edges within 2 px of iOS (main 5). Legacy map and tab bars unchanged; docs/1 replay identical. Left: cards keep the corner-only lens; no non-capsule panel measured at rest over lines. Evidence `review/atlas/cap-junction-2026-11-17`. |
| #94 | Item 24 (label cut in a tap transit) resolved and ticked: the label stays whole; iOS's 1.6-1.9× larger label is item 23's stretch. |
| #149 | Measured: docs/2's short holds (0.7-0.8 s) release with a swell and settle ~250 ms; IMG_6756's long holds (1.3-1.5 s) shrink with no swell and settle at 100-150 ms. A recording with both is on #126. |
| #109 | Item 115 measured: the search button's rim is one lobe (exponent ~4.4) where iOS's is a sharp lobe on a broad tail; no single constant fits. |
| #109 | 18 November (`fix/202-rim`): item 115 fixed on the desktop: the dark Calm bar's rim lobe is 0.47 f^41 + 0.53 f^1.8 round its caps and button; button 8.7 -> 2.5 levels rms (peak 98, iOS 96); bar runs 5.3 (gate 5.4). Pixel 7: bar 100 80 56 42 40, button top 98 (iOS 96). |
| #122 | Closed: items done, not reproduced or outside the app (swipe-to-home). |
| #101 | 7 Nov (tools, PR): 87 light holds and drags scored (`tools/measure_light_hold.py`: hold/drag top band +6.5/+5.0, shadow -6.2/-6.3 against IMG_7049); 88 content split under the lens (`--content-split`: ours 3.7-3.8 px vs iOS 0.6 px); 98 replays record their script and the fringe scorer checks it (`render.sh`, `replay_meta.py`). 16 Nov: 88 restricted to edges away from the rim (`--content-core 40`): ours 5.3-5.6 px vs iOS 1.1-1.2 (16-19 edges): a split persists away from the rim. Left: score 87 on IMG_7048 (needs an input script inferred from the recording; none exists). |
| #128 | Closed: item 3 (pill gradient) re-measured on main with Keypad selected, within 1-2 levels of iOS after #166; item 2 not reproduced; items 1 and 4 fixed (#162, #171). |
| #108 | Traced: the navy line is the held lens's colour split (every split 0: 0 navy px). Halving the held split gives 784-816 px against iOS 589-678, but #94 needs more fringe, not less: the fix is spreading the split over the spectral rim's hues. Posted; no constant changed. |
| #121 | Device: icons still split blue/white at the lens outline in a held drag. A wider side band (×1.8, ×2.6) bends more but does not close the gap; iOS's travelling lens is about twice the area. Posted; next is the travelling lens's size and magnification. |

Mistakes, recorded: a `&` launch of a render (third time); a sheet written over two raw captures (recaptured); the
first #171 × #172 merge resolution had the sides reversed and dropped #172's values (caught before pushing, fixed in
ce5fb7c).

Final device smoke test on main 4f3321c (tonight's merges before #175 and #176; both were checked on the device as PRs): light held top rim 229, clear lower rim, taps
one first-frame deadline miss each, GPU p50 ~11 ms: no regression.

Next session: #108 (spread the held split over the spectral rim's hues, score with #94's fringe energy), #121 (the
travelling lens's size and magnification against LOLL8185), #70's 150-167 ms bump, #81's bounded-resolution field
(bit-exact gate), #109 item 115 (a second, broad rim term), #149 once the hold-length recording exists.

## 1 November 2026 — PR pass and milestone 1.1.0 work (Claude)

Every PR open on 29 October was reviewed, measured against the recordings, repaired where needed, and merged
or closed. Claude merges; no tag or release. Merged to main, in order:

| PR | Issues | What changed (measured in the desktop GPU replay unless noted) |
| :-- | :-- | :-- |
| #142 | #115 | Glass follows the platform's Reduce Motion, Increase Contrast and Reduce Transparency by default |
| #130 | #124, #108 | No comb streaks in tap transits (0 green-dominant frames; iOS 2-7 of 8-9, main 6-8) |
| #143 | #117 | Keyboard focus ring on tabs, drawn over the selector, keyboard input mode only |
| #144 | #99, #110 | Sample: Calls badge, glyph levels, search glyph, layout within 1 px / 1 level of IMG_6756 |
| #131 | #120, #123 | Tap lens formation (.74, was .25); tap speed unchanged (main was closest: 39 ms rms) |
| #134 | #93, #107 | Held lens 1.183 of the bar (219 px vs iOS 217); no lens neck on a dark page |
| #133 | #106 | Still press forms on the hold; still release collapses at 60-77 ms (iOS 43-93); no bar dip |
| #146 | #106 | Bar press swell waits 75 ms of frame time: starts ~137 ms (iOS ~120); taps do not swell |
| #147 | #105 | Ink under a held lens brightens (+22 levels), lets go over .35 s |
| #148 | #116 | Selection haptic on a tap and per tab a held lens enters |
| #136 | — | Audit section W: independent verification of the agents' hand-off |
| #132 | #119 | A fast scrub no longer flattens the held lens to half the bar (min height 139 px, was 102) |
| #151 | #94, #111 | A thrown lens no longer cuts the label it lands on: docs/2 724 label px (iOS 854, main 457) |
| #152 | #149 | A still hold no longer falls asleep before its lens forms (a bug since #133, found replaying docs/2 5.4 s) |
| #158 | #129 | Sample: Calls and Contacts glyph figures are cut-outs, not painted fills |
| #156, #160 | #94 | The bottom-band narrowing applies only where the style widened the band (Calm); Flutter fixture regenerated |
| #154 | #145 | Large Content Viewer for held tabs at text scale 1.5 and above |
| #157 | #143 | Focus ring hidden after a pointer press until the next key, including after focus leaves and returns |
| #162 | #128 | Light Calm bar shadow is a faint band below it, not a halo: gap 255 (iOS 255, was 251). Calm light recalibrated |
| #163 | — | README: accessible by default |
| #159 | #109 | The resting dark Calm bar's rim dims through its caps (IMG_6756 3.1 levels rms, was 8.4); #109 reopened for the button rim |
| #164 | #161 | Right-to-left tab bars: shared-width slots mirror; press, drag, fling and the selector land on the drawn tab |
| #135 | #125 | Search button: a one-frame press flash and an upright pull without shear (internal options; no API change) |
| #153 | #117 | The Calm tab bar lifts the tab under a hovering mouse or trackpad (6%, authored); tab bar only |

#127 (Android XML interop) was closed for its public API size; #140 describes the acceptable scope. #137 was
answered and closed (no .NET Framework target; a caller-owned SKCanvas works). Split out: #145 (Large Content
Viewer) and #149 (release rebound). CI: the build job has 90 min, and every runComposeUiTest has a 4 min timeout.

In flight at this writing (2 November, after midnight):
- Merged since the last record: #166 (light Calm bar top shade, internal), #169 (README: right-to-left and hover), #170 (these
  records).
- Open PRs, all with review threads answered: #167 (#121, a travelling held lens sweeps icons round its caps; the held band
  follows the lens's own travel, not the tap's speed), #168 (#107, the held lens beside a yielding accessory leans and
  grows into it: left edge 602 against iOS 605), #171 (#128 item 4, the light held outline: top rim 227 against iOS 226),
  #172 (#104, the light held lens clear to its lower rim with its shadow outside, lower and lighter: 3.43 levels rms below
  it, was 7.18), #173 (#111 item 124, a thrown lens stays milky as it lands: 5.2 levels rms, was 9.1).
- #171 and #172 change the same `calmLight` lens line: the second to merge keeps both (`heldEdgeTone` 217; `innerShadow` 0
  and the new shadow).
- Decided, not yet done: #107's draw-over-button part (the lens must refract the accessory's glass first), #118 (opt-in
  adaptive quality; waits on #100's Pixel 7 timings).
- No public API has changed since v1.0.0; review requests for public style flags were declined on that basis (preset
  recalibrations of `Calm()` itself).

Measured and recorded on the issues tonight: #104 (the lower-rim lines: the inner line and the inside shadow, not the outline or the edge step), #111 item 124 (the landing lift ~80 ms short), #121 (the vertical cut is weak side-cap refraction, not a clip), #72 and #96 item 40 (the selector over content passes too little page: n = 1 and 3, needs more holds), #70 (two-tab taps ~40 ms late), #149 (per-frame release heights; a lower release conflicts with the
IMG_6756 still-release fit, branch dropped), #110 closed (item 117 not reproduced), #122 item 3 not reproduced,
#108 item 110 (navy rows 5-7 against iOS 1-3), #111 item 125 (label low row 607-615 against iOS 618-627), #70 on
current main (the plateau now holds through 183 ms; a +10 bump at 150-167 ms and a fall about 30 ms late remain).

Open, measured, not yet fixed:
- #92 rim outline and specular items; #108; #111; #121 side caps and mirror swirl; #94 tap transit items; #70.
- #81: bounded-resolution EDT. #118: adaptive quality is a public API decision. #100: needs the Pixel 7.

Resume notes with commands: `.local/sxs/CLAUDE-SESSION-NOTES.md` (private).

# LiquidGlass / Atlas delivery checklist

Updated 2026-10-14. Start with [NEXT-SESSION.md](NEXT-SESSION.md). Checked entries describe
bounded completed work, **not completion of full iOS parity**. All open rows remain in scope.

## AFTER 1.0 (20 Oct 2026) — start here

v1.0.0 is released (tag on 4a71394; npm, Maven Central, NuGet incl. `LiquidGlass.Maui`, GitHub
Release). Main is 1.1.0-SNAPSHOT. Everything below the "PRODUCT PLAN" heading is history; the open
work is this list. Each row names its issue; close the row and the issue in the same change, with
evidence under `review/` for anything visible. Rules: AGENTS.md (new measured optics on by default, never re-fit a
measured constant silently, docs/CHANGELOG/dev notes in the same change, ask the owner before
scope/API/positioning decisions, one Gradle build per worktree).

### Owner only (an agent cannot do these; remind the owner, do not attempt)

- [x] pub.dev: 1.0.0 uploaded 20 Oct (docs updated); the owner enabled automated publishing (GitHub Actions, push events, `v{{version}}`) the same day. Not readable from outside: the first proof is the next tag's `pub-dev` job. 1.0.0 scored 150/160 (description over 180 characters; shortened on main for 1.1). Was:
  docs/publishing.md "pub.dev, once". Until then the `pub-dev` job warns and stands down. After it,
  remove "first upload pending" from docs/compatibility.md, ports/flutter/README.md, README.md and
  docs/for/flutter.md.
- [x] Pages HTTPS, fixed 20 Oct (certificate approved, HTTPS enforced). Was: certificate state `bad_authz` for `liquidglass.shayxo.dev` (DNS is correct).
  Settings → Pages: clear the custom domain, Save, re-enter it, Save; tick Enforce HTTPS once the
  certificate is issued. Check: `gh api repos/shayann07/liquidglass/pages --jq .https_certificate.state`
  should say `approved`.
- [x] Social preview: uploaded 20 Oct (docs/assets/social-card.png).
- [x] CodeRabbit: trial ends 2 Nov 2026; the repo is public, so reviews stay free. Confirm no paid
  plan starts (coderabbit.ai → Subscription).
- [x] (20 Oct: owner looked; ~90% satisfied, refraction too weak, see agent work. CodeRabbit: no card on file, so the trial just ends on 2 Nov; do not click "Continue to payment".) Look at the navigation selector side-by-side page (.local/review-selector/index.html, local
  only) and the launch drafts (drafts/launch-drafts.md, local only), then post if happy.

- [x] (let go by the owner, 30 December: the owner posts after 2.0.0; see his list) Launch posts, parked by the owner 20 Oct. Drafts: drafts/launch-drafts.md (local only). Done: awesome-list PRs
  jetpack-compose/jetpack-compose-awesome#104 and web-padawan/awesome-web-components#155 (kmp-awesome needs iOS and
  ~50 stars; awesome-flutter and awesome-react-native need real adoption, so retry later). Not done: Show HN (HN refused
  sign-up on the owner's network), Reddit (blocked in the agent browser), X, Kotlin Slack, dev.to. Only on the owner's word.

### Owner decisions, 24 Oct (act on these first; see NEXT-SESSION "PAUSED 24 October")

- [x] **#73 (26 Oct):** fringes by default: split proportional to shift, spectral rim, transit stretch; 0.9-1.4x iOS on four recordings, LOLL8185 0.2-0.6x (follow-up in #94). review/atlas/fringe-refraction-2026-10-26.
- [x] **#77 (26 Oct):** band 1.1 plus a seamless held map; rim pull +10.8 vs +10.9 px; owner's device check found the seam (not the band) caused the break-up. Same record.
- [x] (out of date, 29 December) **Audit #92-#104** (review/atlas/ios-audit-2026-10-26): 102 items; work them by severity.
  - [x] (out of date, 29 December) Second video pass, verified (26 Oct night): items 145-148. New issues: #123 (tap travel ~300 ms vs iOS ~70-130 ms), #124 (comb streaks during tap transits; corrects section Q), #125 (search button: press flash, upright pull, see-through overlap). Landing collapse 50-80 ms early on #95; harness parking on #122.
  - [x] **#123 / #120 (27 Oct):** tap travel speed ~70–130 ms (was ~300 ms) and transit lens formation brought to iOS 27 parity on branch `fix/123-tap-travel-and-lens` (review/atlas/tap-transit-2026-10-27).
  - [x] **Video-model pass 5, verified (27 Oct morning):** Argon sessions 17-30 verified (audit sections U and V). Confirmed and filed: fast scrub optical bridge to search button (#119, #107), settled selection pill bottom rim chromatic fringes (#111), search button two-stage press onset, trailing-edge pinning, and unlit release flash (#125).
  - [x] (out of date, 29 December) Video-model pass, verified (26 Oct night): items 139-144. Fixed: #119 (fast scrub flattens the lens; review/atlas/scrub-flattening-2026-10-27/README.md). New issues: #120 (tap transit should form a full lens on iOS 27), #121 (side caps cut content; items 15 and 16 re-homed from the closed #77). Replay-side gaps to fix in the harness: the search episodes are missing from script3, the finger parks on exact tab centres in gen3 scripts, and the sample switches its page on touch-down.
  - [x] (out of date, 29 December) Third pass (26 Oct evening, beyond the pixels): items 130-138, issues #114-#118 (press lighting, system accessibility settings, haptics, hover/focus on desktop and web, automatic quality fallback).
  - [x] (out of date, 29 December) Second pass (26 Oct afternoon): items 103-129, issues #105-#113 (ink lift, press/release timing, lens over the search button, rim colour, rim highlights, glyphs, transit/landing, search mode, Control Center references).
  - [x] #93 item 9, the held lens's outline: squircle blend .7 toward n 3 (lens-squircle-2026-10-26). Pixel 7 check done (7 Nov, review/atlas/pixel7-checks-2026-11-07).

### Agent work, in this order (GitHub milestone "1.1.0 — iOS 27 parity"; label `needs-dataset` = blocked on the owner's private recordings, assigned to the owner)

No 1.0.1: the owner decided on 20 Oct to ship these together as 1.1.0 rather than release the Flutter
description fix alone.

- [x] **#119 Fast scrub flattening and strain overshoot (27 Oct).** Prevented held lens from collapsing to half height during sustained fast scrubbing. Direction reversal decay (0.40x on <0.28s intervals), scrub target suppression, and steady-state strain guard (max 0.80 * maxStrain). 20.0s shape 386.1 × 160.2 px (was 588.6 × 102.2 px, min height 139.0 px vs 102.2 px). Skia port and .NET synchronized; fixture regenerated. review/atlas/scrub-flattening-2026-10-27/README.md.
- [x] (done, 30 December: timed on the Pixel 7 on 7 November) **9 Nov, #81 narrow band (review/atlas/pathfield-narrow-band-2026-11-09):** one packed narrow-band transform replaces #180's; desktop 2.1-2.35x faster, byte-identical. Open: Pixel 7 timing and an Android byte check.
- [x] (done, 30 December: #100 item 86 is a row above; #182 changed no picture) **7 Nov Pixel session (review/atlas/pixel7-checks-2026-11-07):** #81 device timing done (-12% / -17% / -36%), #93 squircle checked on device, tap timing unchanged, display presents at 90 Hz while Flutter scrolled (Flutter's own cadence unmeasured), RN blocked; #78 phone Chrome done (cold <=19.05 s, warm 4.5 s, no failure); open on the device: #182 exact-path hold/drag, #100 item 86.
- [x] (out of date, 29 December) **7 Nov pass (see NEXT-SESSION):** #81 bounded transform merged (#180), Pixel 7 field-build timing done; #78 first load = shader compile, loader notice merged (#181), collapse the three ~40k glass program variants next; #101 tools merged (#182); #104 bottom contour not missing on main (posted); #70 end overshoot 8 px at 197-230 ms (posted, no fix); #114 item 130 gradient and pull dimming measured (posted, needs new material uniform).
- [x] **#80 / #82 and the first part of #81 (itsaqeeldev, 20 Oct), for 1.1.0.** Active-consumer
  view lifetime, matching cache/build geometry (whole-pixel size, exact recording-grid padding),
  shader-capability gating, bounded EDT
  scratch reuse and corrected documentation are implemented with regression tests. The retained
  workspace is capped at 256k pixels (~4.25 MiB); larger builds use temporary arrays.
  CodeRabbit fractional-padding correction passes 21 focused checks and the full suite
  (428 total, 401 passed, 27 opt-in skips, zero failures/errors); Android/Wasm/ABI/docs checks pass.
  Verification and historical results: `review/atlas/compose-cache-field-2026-10-20/README.md`.
- [x] (out of date, 29 December) **#81 follow-up:** Pixel 7 field-build timing done (7 Nov); the first synchronous field of a small panel is slower once per process. 7 Nov: bounded transform landed in PR (skips far blocks and seeds; paired
  p50 vs main 512x256 9.98 -> 8.42, 1080x300 26.4 -> 21.0, 1080x720 53.1 -> 31.2 ms; 59 cases byte-identical to upstream;
  review/atlas/pathfield-bounded-2026-11-07). Android/Wasm not timed. Earlier note: The first
  build and outline/origin changes are still a synchronous full-resolution EDT; odd-pad and
  field-consumer tests stay gates.
  24 Oct: EDT ~15% faster with bit-identical output (no per-neighbour closure/bounds check, packed
  mask read); `FieldAllocationBenchmarkTest` pixels identical.
  24 Oct (PR, cloud session): size-only changes build on `Dispatchers.Default`, previous field kept
  until published, conflated, dropped on leave; first field / empty-to-real / shape, pad, band,
  density, direction changes stay synchronous. `GlassPathFieldOffCompositionTest` (7) holds the build
  dispatcher and checks every composed frame. (Superseded 7 Nov: the bounded build landed in #180; only device timing remains.)
  review/atlas/pathfield-off-composition-2026-10-24.
- [x] **#89 Material 3 slider RTL (24 Oct).** Tracks draw from the start edge, mirrored right to left;
  two RTL tests red before, green after; material3 22/22; review/atlas/material3-slider-rtl-2026-10-24.
- [x] (done 29 December: `review/atlas/web-app-first-2026-12-29`; Safari, Firefox and phones start as before) **#78, 27 Dec (p8/web78):** glass linked ahead in Chromium on a computer (`review/atlas/web-link-ahead-2026-12-27`). Left: the first presses still freeze as before; Safari, Firefox and phones unmeasured.
- [x] (superseded by the entry of 29 December) **#78 Web demo first load: loader and on-page failures landed (itsaqeeldev, PR #85, 20 Oct); load time still open.** Measured in headless Chrome
  (tools/measure_web_demo.mjs, cold caches): 4.46 MB gzip (skiko.wasm 3.28 MB), then ~2 s per opening frame
  compiling shaders on a first visit; black page 7.6 s unthrottled, 30 s on slow 4G. Loader from first paint
  (0.05-0.2 s), hidden after settled frames; Compose mounts in #app (it replaced the body's children);
  no-Wasm-GC, failed-download/uncaught-error and lost-WebGL-context states on the page; docs iframes lazy.
  Time to a usable app unchanged (download + shaders). review/atlas/web-demo-load-2026-10-20.
  24 Oct (PR, cloud session): `.wasm` preloaded from the head where Wasm GC validates (names written by
  apps/web/build.gradle.kts); Skia ready 4.60 → 4.26 s fast 4G, 23.6 → 23.3 s slow 4G, same unthrottled
  (software-GL Chromium, 5 cold runs); states unchanged (tools/web_demo_states.mjs). Remaining: shader
  warm-up / scene deferral need a GPU machine to measure; brotli/CDN is the owner's decision (3.53 vs
  4.53 MB). review/atlas/web-demo-load-2026-10-24.
  Still open: cut the transfer (4.46 MB; brotli or a smaller skiko build), first-visit shader compile
  (~2 s per opening frame), the never-renders root cause (not reproduced), and Firefox/Safari/phone checks.
  7 Nov (GPU machine, Chrome): first visit ready 11-17 s with the download done by 0.6 s; 49 programs, three ~40k-char
  glass programs = 85% of 10-13 s linking; repeat visit 1.2 s (shader cache). Loader notice after 6 s landed.
  NEXT (real fix, needs design + a pixel-identity gate against the desktop renders): make the three ~40k variants one
  program (Skia child binding: colour-space xform / matrix / decal-clamp differences) or shrink the shader. Unmeasured:
  Firefox, Safari, phones. review/atlas/web-demo-shader-compile-2026-11-07.
  22 Dec (cold, headed, RTX 3050 / D3D11, machine at 100 % CPU): candidate ready 36-66 s, deployed build 31-45 s;
  three ~52k programs (deployed ~42k), link 1.1-1.9x slower in every paired load; 21/21 rendered. Loader text made
  honest. **Before tagging 1.1.0, owner: accept the slower first visit, or shorten the programs first.** Still open:
  an idle-machine timing, the lag report, Firefox/Safari. review/atlas/web-cold-load-2026-12-22.
  15 Nov (perf/78-one-glass-program, local, PR 1): path-field and placeholder images PREMUL; heavy programs 5->3, total 49->46
  (/#material3), 6->4 and 36->33 (Atlas Studio); docs/1 replay 0 of 1934 frames differ; GlassPathFieldAlphaTypeTest. Load time NOT
  re-measured (needs a quiet machine, interleaved x3). Remaining: the wide-input material variant (PR 2 experiment).
  review/atlas/web-demo-one-program-2026-11-15.
  25 Dec (p4/web78c): the switch's first press froze 17.2 s, now 0.6 (cold, median of 6). review/atlas/web-switch-first-press-2026-12-25.
  26 Dec (p4/webshader): the segmented row froze 3.4-5.5 s in one of its first presses, now 0.09 at most (six cold loads each).
  review/atlas/web-segmented-first-press-2026-12-26. Remaining: frosted bars (their blurred copy still follows the clip) and glass without the tone strip.
- [x] **#79 Material 3 polish (itsaqeeldev, 20 Oct).** Slider/RangeSlider tracks now run under the
  thumb's whole travel (they stopped half a thumb short: Material insets the track box by half a
  thumb and the glass track inset again); `GlassSliderTrackTest` failed before, passes after. Showcase:
  mini player inset 20 x 14 dp with a gap before the switch and a pause glyph; hero capped at 280 dp
  on wide windows. Desktop renders before/after, Pixel 7 capture, material3 suite 20/20:
  review/atlas/material3-polish-2026-10-20, with browser before/after (Chrome).
- [x] **#77 Refraction reads weaker than iOS (owner review, 20 Oct).** The owner watched the selector
  side-by-side page (.local/review-selector, iOS beside p20) and is about 90% satisfied, but says
  our refraction feels much weaker than in the recordings. Next: measure displacement (how far the
  backdrop under the pill/lens is bent at the rim and across the body) in the recordings vs our
  replay, with a scorer beside levels.py; report the gap per recording; then ask the owner. Any
  change is opt-in or scored against all five recordings, never a silent re-fit.
  **Measured 24 Oct** (review/atlas/refraction-gap-2026-10-24, scorer tools/reference-replay/refraction.py):
  at the held lens's rim iOS pulls the bar's edge +10.9 px toward the lens centre, ours -2.2 px (gap ~13 px
  on docs/2, IMG_6756, LOLL8185; +9.7 on JGEY2190; docs/1 has no held lens); body magnification matches
  within 0.04; transit pill 1.10-1.14 vs 1.16-1.21. Cause: Calm lens `bodyBandScale` 0.3 (authored).
  Replay-only candidates on IMG_6756: 0.6 -> +3.8, 1.0 -> +9.8. Next: owner decides on an opt-in band
  ~1.0-1.1, then score all five plus levels.py and judge the bar's end cap ("two glasses" risk).
- [x] **#71 first-tap hitch (itsaqeeldev, 20 Oct).** Traced: the selector's pad followed its deforming
  body, its layers were reallocated mid-tap (756x505 -> 748x497 -> 740x489) and the first new size compiled
  a 265-286 ms Vulkan pipeline for the glass shader. GlassPadFloor holds the largest pad: first-tap slowest
  frame 326-352 -> 67-91 ms (measure.sh CLEAR=1), cold start medians 135.5 / 136 ms (alternated).
  Baseline profile removed (no measurable gain with or without the fix). review/atlas/first-tap-fix-2026-10-20.
- [x] **#70 two-tab taps arrive ~40 ms late.** 17 Nov: arrival fixed by #176, the end wall by #198, and the plateau's one-frame
  end (the fold switching map at formation 0.5) by `fix/70-plateau` (0 to 2 ends ~212 ms, iOS 214). Still open: iOS's three-frame
  fade of the teardrops, and the five-tab recording's longer trips. Re-measured 1 Nov on main (docs/1): the plateau now holds through
  183 ms as iOS's does (the ~50 ms early end of 20 Oct is gone). What remains is a +10 bump at 150-167 ms that comes
  only from two-tab taps, whose selector arrives ~40 ms after iOS's (220 against 170 ms); one-tab taps line up.
  A distance-dependent tap duration needs fitting against all recordings (#94 transit). Scored with `.local/sxs` (main checkout):
  rrw.sh renders a replay (WT=worktree), taparrive.py / tapprofile.py score it, run from the repo
  root. A fall-omega change was tried and rejected 20 Oct (review/atlas/reference-replay-2026-10-13
  README). Any change opt-in or scored against all five recordings, reported in that README.
- [x] **#72 held lens over page content reads 5 levels below iOS (docs/2).** On black pages it is
  -0.1 / +1, so it is content-dependent. Score with levels.py; same rules.
- [x] **#73 score the rim's chromatic fringes and timing** instead of judging by eye: add a scorer
  next to levels.py, then decide with the owner whether any change is needed. **Scored 24 Oct**
  (`tools/measure_rim_fringe.py` = `.local/sxs/fringe.py`; review/atlas/rim-fringe-score-2026-10-24):
  iOS's fringes are 30 to more than 100x ours (peak E per touch ours/iOS 0.00-0.03 on all five); iOS's grow 5-30x with
  speed, peak at a held gesture's lift and fade +110-120 ms after it; ours are flat and too faint to time
  except on docs/2 (same shape). Split is authored 0.05 of the band (GlassTabBar.kt:2235, :2089).
  Next: owner decides; an opt-in candidate (style field for the constant, travel gain, split in px) is
  described in the record, nothing applied.

### Help wanted (needs hardware this machine does not have; keep the issues current)

- [x] (done, 30 December: #62 to #67, #74 and #75 are tracked on GitHub; 65, 74 and 75 are closed) #62 LiquidGlass.Maui on Windows · #63 desktop and Avalonia on macOS · #64 the web component
  in Safari · #65 more Android devices · #66 Flutter with the current shader (React Native timed on a Pixel 7, 25 Dec) (25 Dec: the 22 Dec Flutter build keeps 90 Hz on a Pixel 7) ·
  #67 Linux desktop on real GPUs · #74 the Unity package in Unity · #75 the Qt port on a GPU.
  When a contributor reports, add their evidence under review/, update docs/compatibility.md
  (Qt/Unity leave "preview" only after #74/#75) and close the issue.

## PRODUCT PLAN (18 Oct 2026, owner-approved) — read this first

Goal: a universal, star-worthy library. One-line Compose integration on Android, desktop and web,
market-standard docs with real visuals. Positioning: the most faithful Liquid Glass, measured against
iOS recordings; never claim "first" (Kyant0 Backdrop has ~4.2k stars). Never ship iOS. No Maven, npm
or NuGet publish until the owner says. Use AskUserQuestion before design decisions, comparing the options first.

Layers, all maintained, all fully customisable, iOS-measured defaults:
1. Gradle plugin `dev.shayxo.liquidglass`: one-line entry. It adds the dependencies and adopts
   Material 3 apps with the `liquidGlassAdopt` import codemod (decided 18 Oct over a compiler plugin,
   which would break on every Kotlin release and hide the running code from the IDE). A BOM and plain
   artifacts are also published.
2. Glass versions of EVERY Material 3 component: same names, one import swap. Default iOS 26 look in
   the app's colours; `layout = GlassLayout.Material` for Material proportions.
3. SwiftUI vocabulary: `Modifier.glassEffect(Glass.regular.tint().interactive(), shape)`,
   `GlassEffectContainer`, `glassEffectID`, glass button styles.
4. `LiquidGlassTheme` defaults.
REMOVE every old public API (GlassScene, LiquidGlassScene, LiquidGlassState / liquidGlassSource /
liquidGlass); the engine becomes internal.

Phases, one PR each, suite and ports green each time, the owner reviews between phases:
1. Web target (wasmJs + skikoMain + `:web` Atlas): PR #28 (branch claude/web-target), suite 401/0.
2. Engine API, branch claude/glass-api: LiquidGlassTheme (root records; nested = defaults and
   accessibility, via GlassRegion.stateFor views sharing the recording), Modifier.glassEffect (draws
   nothing in place; the root overlay draws the glass via the production engine, plus the content as a
   foreground layer; a non-consuming pointer observer feeds a GlassPressSource), Glass variants,
   GlassEffectContainer (a GlassPortal composes LiquidGlassContainer in the overlay), glassEffectID
   (MorphTracker via the ModifierLocal GlassIdNode), GlassTabBar without state (portal). Old public
   APIs removed/internal; sample/desktop/web migrated. GlassEffectTest 7/7. Backdrop decision: Hybrid
   (overlay everywhere now; Skia backdrop saveLayer for desktop/web is a follow-up, spikes in
   review/atlas/backdrop-spikes-2026-10-18, worktree .local/wt-spike). Known: the merged neck shows a
   faint crease; the calibration "fused_closed" fixture no longer fuses. 19 Oct: the fixture fuses
   again through GlassEffectContainer. A density-2 probe of two 140 dp capsules (merge 30 dp) shows no
   crease along the neck centre; only a small kink where the fillet meets the waist (left as is).
- 18 Oct evening: full-suite hangs. Three full runs on claude/glass-api and one on the pre-Phase-2 baseline
  (6121bb7, which passed at 18:43) hung inside tab bar tests (GlassTabBarGestureTest, GlassTabBarTouchFrameTest).
  The AWT thread spun in Skiko RenderNode_nDrawInto or in composition apply for minutes. Run alone or in
  small groups, those classes pass (gesture class 2m20s). Since the baseline hangs too, it is
  environmental, not Phase 2: three stale Gradle/Kotlin daemons and two Wasm previews were running. Clean
  rerun after stopping them. Defensive fix kept anyway: the overlay never draws a departed element's
  released foreground layer (GlassOverlayEntry.disposed / isReleased).
  Result: clean rerun 20:16, BUILD SUCCESSFUL in 21m58s, 410 tests, 0 failures, 27 skipped (incl.
  GlassThemeComponentsTest 2/2). Auto-adopt decision (owner delegated): the liquidGlassAdopt codemod, no compiler plugin.
- 18 Oct 21:30 Phase 3/4 status (branch claude/material3, worktree .local/wt-m3): PR #29 (Phase 2) merged
  e4cf496. Material 3 tests 4/4 pass (phone window via runDesktopComposeUiTest; default_timeout 5m
  because 1.12.1 ignores testTimeout). Gradle plugin 7/7 (TestKit). Android + wasm compile. Fixed: linked
  accessory icon hidden under the bar portal (overlay draws linked entries after portals); iOS slider
  track. Showcase renders inspected and copied to review/atlas/material3-2026-10-18 and docs/assets.
  CI: new jobs material3 and gradle-plugin. Next: core suite on this branch, then commit + PR; catalogue
  renders (GlassMaterialCatalogueTest, not yet compiled); NavigationRail render still missing.
- 18 Oct 22:10 regression: Phone replay (sxs/hold-script.txt, calm, desktop Skia) rendered with this branch
  (91cc21c) against the pre-Phase-2 baseline 6121bb7 (.local/regress/old vs new): 121 frames compared, max
  level difference 0 - pixel-identical. Phases 2-5 left the tab bar's motion and material unchanged.
   Follow-up (hybrid, desktop/web): glassEffect on skikoMain draws in place with
   `Canvas.saveLayer(SaveLayerRec(paddedRect, null, backdrop = graph))`, where graph =
   makeRuntimeShader(builder, ["content","wideContent"], [ground+shadow merged over the backdrop (null
   input), glassWideInputFilter-style blurred quarter-scale backdrop]). This is the same shader and uniforms
   as the overlay path. Verify against overlay renders (same optics where both apply), then switch
   skiko to it and keep the overlay on Android.
3. Material 3 glass components (all).
4. Gradle plugin (with the liquidGlassAdopt codemod) + BOM.
5. Docs/README rewrite, live web demo on the docs site, visuals for every component.
6. npm web component, NuGet; then release on the owner's word.
   - 18 Oct, branch claude/web-component (uncommitted, for the lead's review): `ports/npm` `<liquid-glass>`,
     package `liquidglass`, `"private": true`. HTML engine (backdrop-filter; SVG lensing in Chromium, frost
     elsewhere) and canvas engine (production shaders via the vendored ports/skia painter). Node 27/27,
     Playwright Chromium 7/7 (+ capture test), ports/skia 45/45 with the new opt-in `tint`; CI job
     `web-component`; docs/web-component.md; evidence review/web-component-2026-10-18. Open: Safari and
     device checks, Firefox/WebKit headless builds render no backdrop blur, CanvasKit painter light (0,-1)
     vs GlassLight.Default. NuGet not started.

## Parity plan (15 Oct 2026, owner-approved; parity work accepted 18 Oct)

Two mistakes found by the owner, both affecting every pass 1-14 level measurement:

1. **Only docs/1.MP4 and docs/2.MP4 were used.** `research/datasets/` holds ~1000 s more iOS 26
   footage at the same resolution. Phone bar: `ios27-phone/bubble/IMG_6756.MP4` (101 s, Keypad bar,
   taps/holds/drags/throws, keypad keys), `bubble/JGEY2190.MP4` (102 s, Calls/Keypad bar plus
   WhatsApp, Messages and App Store bars), `LOLL8185.MP4` (3 min, Phone keypad and App Store bars).
   Material over calibration targets: `COSG3073`, `LQCO6923`, `PUSM9766`; stills and
   `iphone's-ref-bubble/`; `mac-rig/captures/`. All private: nothing from them goes to GitHub.
2. **Wrong decode.** Every recording is HDR10 (HEVC Main 10, PQ/smpte2084, BT.2020, TV range). A
   plain decode shows the PQ signal as sRGB (white ~130, everything washed out). The comparison
   scene's `PhonePalette.Recorded` was dimmed to match that, and the Calm dark material's levels
   were calibrated in it. Correct decode (research/README.md II.4): `.local/sxs/hdr.py`
   (`frame(path, t)`, `frames(path, t0, dur)`), the zscale chain to display sRGB. Geometry and
   timing measurements are unaffected; every brightness level is not.
   Correctly decoded docs/2: white labels 255 (was 131-141), resting pill 15 (was 29), bar rest 22
   (29), bar held 42 (49), held lens interior 66 (64).

The plan, in order:

1. **Fix the measuring instrument.** One decode path for every reference frame (`hdr.py`), checked
   against the grey ramp in the calibration recordings (target: within 1 level). Rebuild the row
   dumps and caches the scorers read (`v2-row568.gray`, `v2-row495.gray`, `ios2-ink.npy`;
   `wallscore.py`, `wallscorel.py`, `neck.py`, `baredge.py`, `inklag.py`, `revevents.py`, `v2script.py`
   bar release) from correctly decoded frames; re-check their thresholds in display space.
2. **Make our side comparable.** Replay the scene in real display colours (`calm-natural` variant)
   and set its page colours from the correctly decoded iOS page (text, avatars, dividers), not by
   eye, so the page under the glass matches before judging the glass.
3. **Catalogue every Phone-bar episode in the dataset**: IMG_6756, JGEY2190 and LOLL8185 as well as
   docs/1 and 2: every tap, hold, drag, throw and landing with its time, plus an inferred finger
   script for each, built by the same generator.
4. **Re-fit the Calm brightness levels** against all those episodes in display space: resting pill
   and bar (rest and held); lens interior, outline, inner glow and the veil; page text through the
   lens and the tap-transit pill. Each level fitted across all episodes with its spread reported.
   The current values stay available as a named preset for comparison; every change states what
   it was scored against.
5. **Check geometry and timing generalise.** Re-run the size/squeeze, landing, neck and timing
   scorers on the new recordings and report per recording (were passes 9-14 over-fitted to video 2?).
6. **Republish:** review images and owner videos in correct colours; docs and the record; full test
   suite and both ports; then update PR #14 (`claude/parity-2`).

After that: the light-mode App Store and WhatsApp bars from JGEY2190 and LOLL8185.

Progress:
- Step 1 DONE: `.local/sxs/hdr.py` (grey ramp within 1 level). Rebuilt `v2-row568.sdr.gray`,
  `v2-row495.sdr.gray`, `ios2-ink.sdr.npy` (1993 frames, same timestamps); scorers switched (old
  copies `*.py.pq`), pill/bar threshold 36->21. Conclusions hold: walls R 5.95 / L 4.40 px rms
  (old 6.04 / 5.41), reversal crossings +2 / +6 ms, ink timing +4 ms, neck median 0 ms (20/22).
- Step 2: decoded docs/2 page colours measured at 0.2 s: names 255, secondary text 145, dividers
  42, call-button backgrounds 15, red names (247,78,83), accent blue ~(25,144,248), avatar a
  vertical gradient (81,76,97) top to (52,44,74) bottom. Step 2 DONE: `PhonePalette.Natural` set to these
  (plus keys 32, call green (23,127,47), missed red, accent (54,156,254)); replays default to it,
  `calm-recorded` reproduces the old palette.
- Episodes to catalogue (owner notes): IMG_6756 around 3.0 s, the search button pressed AND pulled
  upward (press-and-pull of the accessory, stretched toward the finger), not just pressed. Score the
  search button's pull against it (never scored in passes 1-14).
- Step 3 (in progress): `.local/sxs/track2.py <video> <name>` writes `.local/sxs/ref/<name>/` (track.csv with a
  Phone-bar signature, pts.txt, row568/495 .sdr.gray); `gen.py <ref-dir> [--rev ...]` = v2script for any
  recording (reproduces v2-script: same 46 presses/lifts); `taps.py <ref-dir> t0 t1` = v1 tap inference
  (reproduces v1-script: 37 taps within 17 ms). Catalogued: docs1 (37 taps), docs2, IMG_6756 (0-34 s
  search-button press/pull in all directions, not tab episodes; 34.8-53 s holds and throws; 60-100 s
  keypad keys), JGEY2190 (0-3.1 s throw; 4.6-47 s 47 TAPS, owner-confirmed; later segments other apps),
  LOLL8185 (19.8-44 s throws and holds).
- External code review (owner-supplied, 15 Oct), each claim checked against the code:
  1 lift sample dropped before pointerUp: REAL; Compose, CanvasKit and .NET now feed the lift to the
    controller first. ("1-sample integration lag" is the intended sample-and-hold; not changed.)
  2 dragPressShare squared in reach + release step: REAL (LiquidGlass.kt reach); fixed. No Calm effect
    (Calm reach is 0 since pass 13).
  3 poseCorner straddles the cap start: REAL (quoted code was not the real code); now ramps in along the
    run like cornerWeight/bodyCorner. Changes cap fold/mirror strength on pose lenses: judge vs iOS.
  4 fold colour split unmasked on straight runs; held fringe order under rim mirror: REAL; masked by
    the fold weight, and the order follows the mirror where it takes over.
  5 thrown lens loses heldTravel (cap mirror) at lift: REAL; kept while a lens thrown from a hold flies
    (Kotlin and both ports). transit==formation step: crossing measured at ~0.01, not visible; not changed.
  6 frame-loop freeze after release: NOT reproduced (0 of 162 post-lift frame pairs repeat); the pass 12
    wake fix covers the mechanism.
  7 ports clobber the slop-crossing move with beginDrag(x0): REAL (CanvasKit and .NET); fixed as Compose
    does (re-apply the move). This was the "port ignores the first move" seen in pass 12.
  8 per-frame wide blur: REAL in CanvasKit only (backdrop.mjs builds a tone buffer for any sigma);
    now skipped below 1 px. .NET already passes the real kernel.
  9 Android shared RuntimeShader race: NOT a bug (each RenderEffect snapshots uniforms at creation; the
    emulator showed many distinct panels). Harness: AtlasMotionCapture's left-side edge pulls started
    on their expected tab (could not fail); now start at the opposite end.
- Second external review (owner-supplied, 15 Oct, "parity blueprint"), checked against the code:
  most of its diagnoses quote code this tree does not have (a `sampleAlongBar` with 5 jittered taps,
  `pose.vx = 0f` under a Held wall clamp, `wallGive` gated on Released, `heldMagnification` 0 on Calm and
  centred on uSize/2). In fact: Calm's lens has heldMagnification .12, centred on uPoseC (pose) or the
  body; the fine blur under 4 px is a 5-tap rotated square, the wide blur is already an ImageFilter on
  JVM; the held wall is handled by the two-edge release (pass 10+). Its items 1.2(1-2), 4.3 were the
  first review's (done). Kept as measurements to make in steps 4-5 before any optic change:
  a) ink scale inside a MOVING lens, iOS vs ours (residual "magnified less", pass 11 record);
  b) text detail under the bar (high-frequency energy, display colours) for "slightly more smeared";
  c) the bar outline next to a held lens: does iOS's bow out (lensFuse is off on V3)?;
  d) the colour split where the held map and rim mirror blend (displacement-driven split can vanish
     there): judge on frames. Android packed endpoint inputs (false) stays a known platform gap.
- Step 3 correction (15 Oct): gen.py's catalogues were wrong for the new recordings. It reads presses from
  the selected ink alone, so holds on the middle tab were invisible and long held drags read as separate
  throws with lifts between. The bar shows the touch directly: while touched iOS's whole bar lifts ~10
  levels (rows 460-472) within two frames of the press. `.local/sxs/form.py` (per-tab level, search
  level, bar ends) -> `touches.py` (touch intervals) -> `gen3.py` (scripts: `ref/<name>/script3.txt`,
  `catalogue3.txt`). Lifts from the bar end away from the lens returning (gen.py's bar_release, both
  ends), calibrated +27 ms to v2-script. Checks: docs2 downs 21/23 and lifts 16/23 within 20 ms of the
  checked v2-script (median 0; two flicks 103 ms early); docs1 taps 32/37 within 20 ms of v1-script.
  Found: IMG_6756 41.25-53.0 one touch (drags 2-1-0-1-0-1-2 with holds); 34.7-40.9 three holds at Keypad
  (lens pulled ~25 px); LOLL8185 21.1-33.2 one touch (drags across all tabs); its 36-44 s is the App
  Store's dark five-tab bar (excluded; useful for the App Store work); JGEY2190 15.3-24.4 a held scrub
  (lens formed and still at 16.4 s, bar stretched, neck out) and 11.0-13.0 a hold, inside the owner's
  "taps" window, whose short touches stay taps (`--taps 4.5 15.2 25.5 48`; a tap and a flick cannot be
  told apart by timing). Scene glyphs re-measured: labels Medium + 0.7 sp spacing (iOS 11% wider, same
  height), keypad grid 72x69 px like iOS; magnification inside the held lens already matches (iOS x1.17,
  ours x1.18), so the "ink magnified less" residual was glyph size. Search-button episodes (IMG_6756
  0-34 s) are not scripted yet.
- Search button (IMG_6756 0-34 s, `.local/sxs/ref/IMG_6756/search-catalogue.txt`): 7 presses, 4 pulled up
  (top up to 110-174 px), 3 held. Pressed: grows ~1.25x (right edge +24..26 px), lightens 33 -> ~95, fuses
  to the bar with a neck. Pulled: a tall ellipse following the finger, detached from the bar, glyph
  stretched with it, dimming with distance. Released: lands squashed wide (overshoot 23-32 px below rest)
  and rebounds. Our accessory is passive (GlassTabBarAccessory has no press or pull): model it with the
  pose controller on a circular body, opt-in, then score extent/level per frame against search.npy.
- Pass 15 scored (re-fit + review fixes + scene glyphs; docs1/docs2 from v1/v2-script, the others from
  script3): rest bar +0 on all five (44 moments; was +13); rest pill +4 on black pages, 0 on Calls pages
  (was +12..+16); held bar -3 (16); held lens +6/+7 on black pages (IMG_6756, LOLL8185), -9 on docs2,
  whose lens shows a milky veil of the page above the bar; tap pill -11 on docs1 and JGEY2190 (was +1).
  The tap pill's plateau is short of iOS's (iOS 51-53, ours 38-43), its start and tail now right
  (`tapprofile.py`). Cause: iOS lights the whole bar on every touch, a tap included (+13 at the tab a tap
  never visits, from before the ink leaves, back by ~350 ms; `tapprofile.py --bar`); ours only while held
  (+3). Pass 16: `GlassTabBarStyle.touchLift` (opt-in, Calm on), heldLift 13/255, lens grey 0x2B, pill
  black .58 (`.local/sxs/fit16.py`). Rendering p16.
- Step 5 (tracking, `trackscore.py`, holds and drags; taps excluded because iOS recolours the destination
  early and the ink centroid jumps): docs2 31.5 px rms (throws included, the validated baseline), IMG_6756
  11.0, LOLL8185 9.2, best shift -8 ms on both: the pose dynamics generalise to the new recordings.
  JGEY2190 needs p16 (its scrub script was cut 0.1 s in by the wall-lift rule; fixed: final approach only;
  its start selection came from a non-Phone frame; fixed).
- Pass 16 scored (docs1, docs2, LOLL8185 full; touchLift on, heldLift 13/255, lens 0x2B .55, pill .58):
  rest bar +0 (20), rest pill +3 black pages / -1 Calls page, held bar +0.5 (8), held lens +0 on black
  pages (LOLL8185 5 moments; IMG_6756 slice 48/48), tap pill plateau 47-51 against iOS 48-53 (was
  38-43) and the bar's tap profile matches from +50 ms (`tapprofile.py`). Residuals: (1) iOS's bar lights
  33 ms before the ink leaves, our inferred tap presses 16 ms before (finger timing, unresolved; moving
  it would undo the ink alignment v1-script was fitted to); (2) docs2's held lens: iOS 63 / 88 (top band /
  lower interior) against ours 49 / 61. iOS's held lens brightens the page under it (the avatar reads
  91-111 through it, brighter than the avatar); ours adds a constant. Lens fits by replay (`lensfit.sh`,
  the `calm+lens=a,grey,raw` replay variant): no tint/raw-share pair meets both pages (raw share
  saturates at ~75 on docs2; a brighter tint lifts black pages equally). Kept the black-page fit (13 of
  16 held moments); the page gain is a structural residual for a later pass.
- 18 Oct, claude/fix-rest (owner: "port everything and fix the rest", no Pixel: desktop app; NO Maven publish
  until the owner says so): light bar ends GlassStyle.capEdgeShadow 2 (177-186 vs iOS 178-182; left end rms
  12.1, was 45.4; 5-10 overshoot); CalmWallLanding zeta .33 TRIED AND REJECTED (19 landings' edges slightly
  better, L 4.16/8.11 R 5.51/13.01 vs 4.33/10.22 5.78/14.90, but the suite's pinned width series worse:
  rms 3.78/6.80 vs 2.81/5.17; kept .3); search pullLiftShare .65 (scripts re-inferred FOLLOW .2 CAP .99
  LEAD .05: level rms 6.4, rise within 1-2 px); App Store glyphs 1.12x + SemiBold labels; Atlas
  -Patlas.windowSize; wide/narrow captures on both GPUs (review/atlas/desktop-2026-10-18). Desktop perf is
  slower than 11 Oct (NVIDIA ~10 / Intel 21-29 ms p50), but 02f74a4 (14 Oct) times the same (Intel 21.4 vs 21.6)
  -> not today's work; cause open (older commit or machine). Glow halving rejected: conflicts with video2's
  measured band (kept 1.5; docs2 moving lens vs video2 still lens).
- 18 Oct, claude/landing-timing: WhatsApp re-scored on today's build: path rms 62.7 (79.9), best shift -17 ms
  (-42) = one 60 fps frame; UP_CAL sweep .010/.027/.048 (genwa.py env UP_CAL) cannot move it below a frame.
  Landing timing CLOSED at the recording's resolution. Renders .local/sxs/ref/whatsapp/u*.
- 18 Oct, claude/acceptance: OWNER ACCEPTED all six device-check points by finger on the Pixel 7 (18 Oct).
  Device perf on build 38cfe01 (rawBlur 50 dp): frame p50 17-18, p90 26, GPU p50 9 / p90 15 ms (13 before),
  jank 1.9-2.0% (.local/device/2026-10-18/perf.txt). Landing timing: owner declined a show-taps clip; stays
  the documented one-frame limit of inferred input.
- 18 Oct, claude/lens-band: dark Calm lens rawShare .5 / rawBlur 50 dp (hazescore 2.8, top band 60/64; grid
  rw* in .local/sxs/ref/slice); Pullable pullReleaseDampingX .3 (sideways min half-width 83 vs 78; sX*);
  search script re-inferred for follow .2 (searchscript.py FOLLOW env; old script search-script-f35.txt).
- 18 Oct, claude/bar-ends: owner point 5 DONE: GlassStyle.capFold (uFoldCorners > 1 encodes it; shader
  capLens = held map at corner arcs, outward sampling allowed; recordPad adds band*.3); Calm bar capFold 1
  (dark + light). PR #21 (b8f57d5) merged the other five points; sample installed on the Pixel 7.
- 18 Oct (owner device check, 6 points), branch claude/residuals-2: (2) icons: Calm itemsFollowBarPress=false
  (follow bar only by held formation; iOS taps hold within 0.1 px, holds move 14 px; .local/sxs/icontrack.py);
  (6) taps: tapTransitFold=0 (held optics on tap travel; fold smeared ink); (1) two glasses: lens bodyBandScale .3
  (bar outline no longer a second capsule; hazescore within 2); (4) Pullable follow .2/.124 (owner: too
  sensitive); (3) GlassTabBarAccessory.lensFusion (sample 12 dp) + shader fuse on selector bodies; (5) bar ends
  refraction OPEN (edgeFold garbles straight runs; foldAtCorners needs formation; GlassRestMap.Measured barely
  bends). Also: per-app light pills (Calm -10, CalmClear -19, App Store scene 0), light lens shadow geometry
  (contactShadowBlur/Offset/Inside), CalmClear dark blur 7 dp + legibility 2 (68/79 vs 69/80). Raw-page clamp
  tried and reverted (no effect on dark top band; haze above bar is heldGlow). Replay knobs: +tap, +lshadow,
  +barfold, +barrest, +lring, +lband, +lfuse. Suite 401/0/27; ports 40/14/15.
- 18 Oct, claude/residuals: selector contact shadow cast by the lens body (was the whole bar's node rect);
  light Calm lens contactShadow .5 (below-lens rms 2.6 vs IMG_7048); search width ratio 1.0 confirmed
  (0.8/0.6 worse); "sideways squash" is a release overshoot (iOS 6 px past rest vs 2); App Store light pill
  is 255 over white (217-228 was cards). Open: dark lens top band, App Store text p75, light lens band
  width, sideways release overshoot, landing input residuals, owner acceptance, real-finger device check.
- 18 Oct (overnight, cont.): search button pullLiftShare .6 everywhere (level rms 7.1, was 8.0; widthRatio
  1.3 and limit .6 rejected); light lens innerShadow .08 (band 245 vs 244, ~4 px vs ~12); device: 8-direction
  search pulls + off-axis drags clean; perf by stage on Pixel 7: UI 6.9 / RT 1.9 / GPU 8.5 ms p50, keeps
  90 Hz, renderScale barely matters (GPU 9->8 ms). PR #19 (claude/light-and-gaps) carries all of it.
  Remaining: lens top band (dark), App Store p75 text 98 vs 80, light lens band width + shadow, App Store
  light pill darker, search sideways squash 86 vs 78, landing/neck input-size residuals, owner acceptance,
  real-finger device check.
- 17 Oct night (owner: merge everything, light mode, overnight): merged #18/#16/#15 (admin). Branch
  claude/light-and-gaps: light Calm MEASURED (IMG_7048 light recording, research/datasets/ios27-phone/light/):
  bar white .41 + 10/255 (0.59B+115), edgeShadow .12 no highlight, contactShadow .2, pill -13/255, lens
  outline 243, tap optics (light taps refract too); CalmClear legibility 2.5 (App Store text p50/p75 67/98
  vs 69/80); ports: accessoryFuse/AccessoryFuse (bar-button neck, fixture accessory-fuse.json); lens
  refraction depth does not move the top band; the "8 px offset" was wrong (outlines within 2 px);
  IMG_7049 settles tab-bar blur = one soft copy (dark+light). Device check DONE on Pixel 7 (unit A)
  (review/atlas/android-device-2026-10-17, local recordings .local/device/2026-10-17). Search-button
  refit (sA/sB/sC: widthRatio 1.3, liftShare .6, limit .6) was started then STOPPED by owner; not scored.
- 17 Oct: contact shadow under renderScale FIXED (LiquidGlass.kt): the in-backdrop copy was drawn inside
  glassLayer's scale(rs) although recorded already scaled, and sized to `size` inside record {} (= padded
  layer, not panel). GlassContactShadowScaleTest: rs .5 quadrants 1.4/0/0/0 -> 35 x4 (rs 1: 35 x4).
- 17 Oct (owner: "do all of these"): (1) CalmClear DONE: GlassTabBarStyle.CalmClear() bar black .10 (Phone .41),
  same lift; WhatsApp card bar/pill 53/31 vs iOS 54/30 (Calm 46/24), bare page 41/19 vs chats page 43/19,
  App Store gaps 66/64/63/58 vs 67/65/64/59; ports `clear` (clearBarTint in fixture). Replay variants
  whatsapp-clear / appstore-clear / whatsapp+plain. (2) WhatsApp motion DONE (scored, no motion change):
  .local/sxs/trackwa.py (white-fill tracker, per-column activation; also runs on a replay dir),
  genwa.py (touch = level jump + ends grow; lift inferred from iOS's landing, 100 ms Lsq2 tail; taps),
  cmpwa.py (same tracker both sides): landings 14/14, settle median -21 ms, path p50 3 px / p90 140.
  Renders .local/sxs/ref/whatsapp/m5. (3) Lens bands: GlassStyle.rawBlur (new, opt-in 0); Calm dark lens
  rawShare .22 rawBlur 20dp (tag rbE): hazescore rms 5.6 (was 9.7); top band 53 vs 64 remains (local to
  iOS's lens; iOS lens ~8 px higher). Ports blur the share (rawBlur in material fixture).
  (4) Needs owner: iOS tab bar over text screenshot; physical device (adb lists none); admin merge PR #14.
- Lens haze (17 Oct, DONE): Calm dark lens rawShare 0 (was .30). hazescore (shipped, tag hzShip):
  top 64/52, bottom 75/63, text p90 102/91 (was 155), p50 82/75, black 47/48, rms 9.7 (was 24.9).
  Residual: rim bands 11-12 low over content only. Suite 395/0 fail/27 skip; ports regenerated.
- WhatsApp bar (JGEY2190 50-74 s, 17 Oct, measured only): five tabs NOT evenly spaced (icon centres x
  187/370/584/799/~977: gaps 183/214/215/178, slots follow label widths, "Communities" widest); selected
  ink stays WHITE over the dark pill (the blue-ink tracker cannot follow it); the "You" tab is the owner's
  profile photo (local only). A replay needs label-width slots in GlassTabBar (equal slots today) and a
  pill/lens tracker. DONE 17 Oct (slots): NOT label-width. Rule = equal slots of 71.5pt (inner spacing
  214.6 px = widest item 63.3pt + 8pt) centred in the 348pt bar (x 63..1107), end tabs clamped so the
  78pt pill sits 4pt inside the end; all 5 centres within 2 px (label-width rule: 13 px off). App Store
  fits the same rule with 64pt slots. `GlassTabBarStyle.slotWidth` (opt-in), `WhatsAppScene`, replay
  variant `whatsapp`, GlassTabBarGeometryTest; tap lands 129 (iOS 130), drag 915 (913). Bar over the
  grey card 54 iOS / 46 ours, pill 30 / 25 (clearer glass, as App Store; not fitted). Ports: calmSelectorBar
  ({slotWidth}) / CalmSelectorBar.Create(slotWidth:) + tests. Evidence review/.../whatsapp-slots.png. Local: .local/sxs/ref/whatsapp, waslots.py.
- Ports free button (17 Oct): `GlassFreePullPortFixtureTest` exports free-button.json (4 scenarios through
  Compose's own laws/specs; animateFloatAsState retarget rule). CanvasKit/portable `createFreeButton`
  (ports/web interaction.mjs + core springAt/fastOutSlowIn; bundle regenerated; types), .NET `FreeButton`
  + FreeButtonChecks. Parity worst 0.0093 px / 1.8e-3 (Compose: spring time = whole ms truncated, tween
  = ns; spring snaps at its 0.01 visibility threshold). web 14/14, skia 35/35, .NET 14/14.
- App Store bar is clearer glass (17 Oct): plain card 28 -> 57 (slope ~0.9) vs Phone bar same session
  slope 0.58 (JGEY2190 8.25 s avatar 77 -> 87, black 42). Clear bar fits the card, not the text (page
  under the bar unknown for 2 of 3 lines). Lens haze: wide tone in lens does not raise p10 (50-51 vs 62);
  it is the held map's top band. Scene headline matched (27 sp Bold, 15/15/9 chars).
- Calibration target (17 Oct): the C1a stills (Photos toolbar over the known target, screenshots =
  display colours) were never affected by the decode error. New opt-in
  `GlassCalibrationRenderTest.renderTheCalmBarOverTheDarkTarget` + `GlassRender(softDetail)`. Calm bar
  (pass 18) over the target: mean/std 102.2/20.8 vs iOS Tint 50 102.6/20.6; CalmRecordedSpace 112.6.
  Linear law confirmed, no compression -> App Store gap is our page, not the material. Detail: the
  high-pass matches the toolbar's stripes (3.0 rms), softDetail 7.9; smooth along-bar Gaussian 7.0-8.2
  (fixes text, not stripes). Toolbar vs tab-bar role unresolved; softDetail kept for Calm. NEXT: make the
  App Store scene's page match (headline size/weight/position under the bar), then re-score.
- App Store bar (17 Oct, in progress): sample AppStoreScene + replay variant `appstore` (also `+bar=a,lift,
  fineShare,blurDp` for fitting); `.local/sxs/trackas.py` (as-track.csv), `genas.py` (as-script.txt; touch =
  bar lit vs local baseline AND left end out >= 6 px: the 38.0 s card scroll is not a touch), `scoreas.py`.
  LOLL8185 36.5-44: path 10.1 px rms, -8 ms. Bar over the card: iOS p10/50/75 58/68/79, ours 49/54/72;
  clear bar (+bar=0,32) 60/69/101; docs2 p75 rises 48 -> 59-66 with it. iOS: ~page+32 dark, compressive
  bright. NEXT: regress iOS 37.9 (black) vs 38.5 (card) per pixel for the bar's response curve, then a
  compressive opt-in (e.g. a highlight knee) on the bar; then JGEY2190 76-102 taps (bright cards).
- Next target found (15 Oct): the "light App Store / WhatsApp" bars in these recordings are DARK five-tab
  bars: JGEY2190 50-74 s WhatsApp (Updates/Calls/Communities/Chats/You), 78-101 s App Store (Today/
  Games/Apps/Arcade/Search), LOLL8185 36-44 s App Store. LOLL8185's other segments: home screen over the
  calibration target (dock, widgets, Control Centre). Personal content in all: local only.
  App Store dark bar (LOLL8185 37.5 s, display colours): x 63-1106 (348 pt), rows 453-638 (62 pt), five
  tabs at x 200/393/585/777/969 (192 px), resting pill ~x 78-328 (~83 pt). Needs its own replay scene.
- Pass 18 (done, 15 Oct): clear pill and lens, softDetail on bar and lens. All five at p18: rest bar/pill 0,
  held bar 0, held lens +0.1 (docs2 haze -13), tap pill -8 at +170 ms (plateau ok); suite 391/0 failed;
  ports 35/35, 13/13; videos .local/comparisons/2026-10-15-pass18/. Earlier notes: iOS's held lens follows held = 41-46 + 1.33-1.48 x
  (the same pixel at rest) on docs2 (`.local/sxs/lensgain.py`); its resting pill passes the page (p75 51
  vs our 29). Both are clear glass plus an offset: pill = bar - 22/255 (the originally measured inset
  law, "0.857 of the bar minus 17/255"), lens = bar + 0.30 raw page - 3/255. Slices (`pillfit.sh`): pill
  black 10/10, content 12/29/47 vs 15/25/51; lens black 48/49 vs 48/49, content 52/75/135 vs 62/80/135
  (p10 gap = iOS's milky haze). Applied to dark Calm; p18 renders running. Next found: text under the
  bar is grainy in ours (per-pixel rotated scatter taps + jittered axis mean), smooth in iOS: test an
  unjittered/smooth fine term once the renders free the shaders.
- Pass 17 (15 Oct): the search button. `GlassPullShape.Free` (body + glyph follow the finger, landing
  floor squash), `GlassMotion.FreeRelease` (.45 / 264, near-edge fit), `GlassInteraction.pullLiftShare`
  (.7), `GlassAccessoryLink` (bar outline follows the button, read at draw time; composition read
  trailed a frame). Script: `.local/sxs/searchscript.py` (finger inverted through the modifier's
  resistance) -> `ref/IMG_6756/search-script.txt`; score `searchscore.py IMG_6756 s4`: centre 1.9/3.0,
  height 4.3, half-width 2.8 px, level 8.0 (passive 14.3/41.1/6.4/4.4/19.1). Tests GlassFreePullTest.
  Ports: not ported (their interaction is the Calm preset). Owner video
  `.local/comparisons/2026-10-15-pass16/IMG_6756-search.mp4`. NEXT: held-lens page gain; light App
  Store / WhatsApp bars (LOLL8185 36-44 s has the App Store's dark bar too).
- Pass 16 closed (15 Oct): all five replayed. Levels (ours - iOS): rest bar +0 (44), rest pill +3,
  held bar +0 (16), held lens -0.9 (black pages 0; docs2 -16, the page veil), tap pill at +170 ms -8
  (plateau matches; ours falls ~50 ms sooner). Tracking (holds/drags): IMG_6756 11.0, LOLL8185 9.2,
  JGEY2190 26.9 px rms, best shift -8 ms on all three. Suite 388/361/27 skipped/0 failed; desktopTest,
  assembleDebug, CanvasKit 35/35 (touchLift ported: `calmBarMaterial({touch})`, navigation
  `state().touch`), .NET 13/13 (`CalmNavigation.Touch`, `DrawCalmBar(..., touch)`). Owner videos:
  `.local/comparisons/2026-10-15-pass16/`. NEXT: the search-button model (opt-in, see the measured
  search catalogue above), then the held lens's page gain, then the light App Store / WhatsApp bars.
- Step 4 (first fit): `.local/sxs/levels.py` (bar/pill at rest, held bar/lens, tap pill; iOS vs ours per
  catalogue moment). Pass-14 Calm in display colours, five recordings: rest bar iOS 33 / ours 46,
  rest pill 15 / 27, held bar 43.5 / 53, held lens 48 / 60, tap pill 54 / 52. Re-fit: bar lift 45->32/255,
  pill black .42->.55, held lift 8->10/255; old values kept as `GlassTabBarStyle.CalmRecordedSpace()`
  (replay variant `calm-recorded`). Re-rendering all five as `ref/<name>/p15` to re-score.

## Now — continuous comparison against the recordings (13 October)

- [x] Deterministic 60 fps GPU replay of both recordings' gestures (`:desktop:phoneReplay`,
  `tools/reference-replay/`); three-row reference/before/after comparisons kept local.
- [x] Pass 1: tap transit optics, thrown-lens formation, wall landing shape, grasp lag, rim
  specular, dark material levels. `review/atlas/reference-replay-2026-10-13/`.
- [x] Held bar/search-button fusion (liquid neck): `GlassTabBarAccessory`; silhouette within 1 px at
  1.80 s. Neck timing follows our later press; finger-side bar growth not modelled.
- [x] Fast held reversals: lens follows the sweeps (grasp, hold formation, rebuilt input; pass 3).
  End-of-lens icon warping is still weaker than iOS.
- [x] Lens rim, band glow and interior clarity measured and matched (pass 4).
- [x] Moving-lens end optics: reflective rim at the caps and selected ink under the lens (pass 5).
  iOS's swirl is still larger and faintly rainbow-fringed.
- [x] Wall landings press into the end and narrow from behind (pass 6); comparison scene's resting
  pill corrected to the measured 95 pt. Landings with an inferred stop-before-lift do not narrow.
- [x] Inferred input corrected: hold onset aligned by construction (finger-down is invisible);
  wall throws lift moving. 2.3/12.4/25.6 s now narrow like iOS; 9.9 s narrows less (our held
  lens is slowed by the end-tab clamp before lift; iOS's hits the wall at speed). Open.
- [x] Larger cap swirl with faint fringes (rim mirror 1.0) (pass 7).
- [x] Finger-side bar growth: `pressReach` (far side anchored); edges within 2–5 px (pass 7).
- [x] Atlas Studio redesign: moving full-window scene, one switcher, fused magnifier button.
- [x] Bar release after lift matched (0.12 s, ~10% overshoot); neck parts 60–70 ms after iOS
  (inferred lift) instead of 70–180 ms (pass 8).
- [x] Atlas UI tests made cheap enough for CI's 40 min limit (~2.6 min locally).
- [x] Android verified on an API 37 emulator (AGSL path, software GPU): tap, hold, throw and Atlas
  Studio render correctly (`review/atlas/android-emulator-2026-10-14`). Physical device still open.
- [x] Calm navigation selector ported to CanvasKit and .NET, checked against Kotlin-exported
  trajectories (5 scenarios, worst 0.035 px).
- [x] PR6 merged into main (02f74a4) with the owner's explicit go-ahead.
- [x] Pass 9: every wall landing scored; trailing edge travels on underdamped, formed lens presses
  past the end (rms 4.9 px over nine landings, was 15.4; 9.9 s passes rest by 33 px vs iOS 41).
- [x] Pass 9: rim-mirror clamp bug fixed; cap content drawn out radially (`rimMirrorGain` 0.4).
- [x] Pass 9: neck yields to an arriving lens; stationary-hold lift from the iOS bar's release;
  neck parts a median 33 ms late (was 67). Two releases still 150–200 ms late.
- [x] Pass 9: ports use the Compose Calm bar/selector material (96 Kotlin samples, ≤2e-7) and look
  through the bar. Selected ink in the ports remains host-owned.
- [x] Pass 11: bar relaxes while its lens is dragged (dragPressShare .7; edge rms 4.9 px); neck median
  0 ms (34.8 s +100); fringes .05; ported selected ink; owner review videos built locally.
- [x] Pass 10: left-wall landings scored (rows 495–498); stretch-stiffened trailing edge (rms 4.1 px
  left, 5.5 right); reversal end lifts moving; release spring one frame in; neck median 17 ms;
  still release keeps its glass .18 s (stationary hold darkens on time again).
- [x] Pass 12: held selected ink on iOS's position (pivot and reach fixed; 203 vs 204 px); grey
  held outline (`heldEdgeTone`, glow off); moving lens widens and flattens (`heldTravelStrain`,
  427 x 144 vs iOS 458 x 145); tap fold along the runs (.75); frame-loop wake lag fixed (throws on
  time); neutral scene page. Landings 5.7 / 5.1 px rms. Evidence: `review/atlas/reference-replay-2026-10-13`.
- [x] Pass 13: held lens on the pressed tab, bar reach removed (cap band as iOS); glow as a floor
  (band 26..10 vs 36..9); rawShare .05 (text p95 82 vs 84); strain .6 (444 x 145 vs ~444 x 141).
- [x] Pass 14: grey veil on the held lens (avatar 82.5 vs 80, text 80/105 vs 84/109); refracted
  tint mask (band 15.4 vs 15.3); reversal input refit on icon crossings (right +2 ms, left +3 ms).
- [x] Tap transit pill strip reads 58 against iOS's 67 at 1.0 s (pre-existing, seen in pass 14). **Closed 20 Oct:** Superseded 20 Oct: the tap pill at its destination scores +0.8 (docs/1) and -2 (JGEY2190) against iOS (replay p20); the remaining plateau shape is #70.
- [x] Owner visual acceptance of the navigation selector. **Closed 20 Oct:** Owner accepted 20 Oct (in advance of the review page, which was built: .local/review-selector, local only).

## P0 — current visible failures

- [x] Preserve the owner's rejected dark-disc screenshots and withdraw their visual sign-off.
- [x] Keep resting tint on the actual navigation substrate; preserve the resting inset and
  reveal the background through protruding caps. Published checkpoint5a81393.
- [x] Isolate the vertical moving-selector seam: no-wide and no-through remove it;
  no-mask and no-packed do not. Restore all temporary isolation variants.
- [x] Validate clipped-filter test coordinates. Canvas translation fixes the flawed image-placement
  test; a deferred-layer regression now reproduces the old defect and passes the candidate.
- [x] Verify the explicit JVM wide-input graph, retaining kernel/through-bar/substrate.
 13focused checks,43native phases/static and the complete369-case library inventory pass
 (342pass,27optional skips), with3Atlas passes and Android assembly. Original interruption
 and exact recovered/fresh coverage are preserved. Hosted confirmation remains pending.
- [x] Inspect native early taps in both directions, gradients and clipped/nested/container
 paths, plus resting/recovered insets and caps. The hard seam is removed; full optics remain open.
- [x] Fix the separate long-tap appearance decay; current candidate becomes dark too early. **Closed 20 Oct:** Carried by #70 (plateau ends ~50 ms early; the fall rate was tried and rejected).
  Area+axial candidate corrects the25calibrated interior patches;371-case library inventory,
  3Atlas/Android and43native phases are verified. Complete optical/ink timing remains inM1.
  The original V3gesturetimeout and unchanged-source retry remain a reliability issue.

## M1 — complete motion, contour and optics across supplied gestures

- [x] Preserve source hashes/native PTS, gesture catalogue, decoded frames and failed baselines.
- [x] Coupled area/spine tap model, short-trip timing calibration and bilateral leading-edge
  landing recovery implemented with labelled authored parameters and regression evidence.
- [x] Video1 short taps: close remaining width/contour error in the repeated episode; compare **Closed 20 Oct:** Scored 20 Oct (p20): docs/1 rest bar/pill 0/0, tap pill +0.8; profile residual #70.
  continuous appearance and neighboring content, not only centre timing or a best-fit frame.
- [x] Video1 long taps: verify full shape and pigment/ink sequence, including the early repeated **Closed 20 Oct:** Scored 20 Oct (p20) with the short taps (docs/1, JGEY2190); residual #70.
  frame and late recovery; retain uncertainty about original input duration.
- [x] Video2 stationary hold: verify growth, rim, refracted ink and bar response together. **Closed 20 Oct:** Scored 20 Oct (p20): held bar +1.3, held lens -5 on docs/2 (#72), -0.1 / +1 on IMG_6756 / LOLL8185.
- [x] Video2 early throws before formation: both directions, material continuity and recovery. **Closed 20 Oct:** Scored with docs/2 tracking (p20 31.6 px rms, best shift 0 ms; unchanged since pass 18).
- [x] Video2 fully formed throws: both directions, intermediate contours and optical transitions. **Closed 20 Oct:** Scored with docs/2 tracking (p20); fringe timing is #73.
- [x] Video2 held reversals between extremes: continuous response and surrounding bar/ink behavior. **Closed 20 Oct:** Reversal input refit pass 14 (+2/+3 ms); tracking unchanged at p20.
- [x] Video2 soft intermediate-tab landing: continuous contour/material recovery and selection. **Closed 20 Oct:** Scored in the docs/2 tracking (p20); no regression.
- [x] Video2 hard endpoint collisions: both walls, close remaining cap-curvature/recovery error. **Closed 20 Oct:** Wall landings scored pass 13 (6.0 / 5.4 px rms right / left); trailing damping .33 tried and rejected 18 Oct.
- [x] Verify interrupted motion, re-grabs, cancellation, resize, reduced motion and frame-rate **Closed 20 Oct:** Covered by the suite (GlassPoseRegrabTest, GlassTabBar*GestureTest, GlassTabBarTouchFrameTest, GlassExtremeInteractionTest), run in full 20 Oct.
  consistency after final model changes. Reuse already valid checks where inputs are unchanged.

## M2 / M3 — restrained interaction and measured extremes

- [x] Separate press expansion, travel deformation and whole-bar perpendicular strain.
- [x] Size-dependent subtle response for large cards; preserve small-control behavior.
- [x] Layout/hit targets anchored; navigation foreground drawing follows measured shared strain.
- [x] Native replay includes all eight app-window edges/corners, reversals and intermediate landing.
- [x] Verify each direction against actual source extreme envelopes, with gradual onset; existing **Closed 20 Oct:** Search-button pulls scored in 8 directions (pass 17-18); bar extremes in GlassExtremeInteractionTest.
  snapshots and selected width/height bounds alone do not prove full iOS equivalence.
- [x] Preserve accessibility, gesture ownership, reduced transparency/motion and generic defaults. **Closed 20 Oct:** Covered by the suite (semantics, reduced motion/transparency, gesture ownership tests) and docs/accessibility.md.

## O1 — optical integrity

- [x] Separate continuous magnifier profile from selector-specific held optics.
- [x] Standalone magnifier continuity and endpoint composition regressions implemented.
- [x] Fix the JVM selector seam and audit native frames at original resolution; panel/container
  deferred-layer regressions and all 43 native phases pass. Android equivalence remains below.
- [x] Close remaining rim/chromatic/side-boundary and material timing mismatches using source **Closed 20 Oct:** Rim scored (passes 9-14); the chromatic fringe timing is judged by eye: #73.
  evidence; avoid opaque overhanging discs or a painted outline used to hide a sampling defect.
- [x] Verify Android's endpoint composition equivalent when feasible; desktop's improved packed **Closed 20 Oct:** Pixel 7 device check accepted by the owner 18 Oct (review/atlas/android-device-2026-10-17).
  path is not evidence for Android's single-input fallback. Physical-device testing remains pending.

## A1 — Atlas Studio and performance

- [x] Native studio redesign, Sky/Type/Lines scenes, continuous draggable lens and responsive controls.
- [x] App-owned AWT replay, stable-layout checks, source screenshots and actual GPU metadata.
- [x] Prefer NVIDIA discrete GPU; paired static redraw submission improved on the owner's machine.
- [x] (done, 30 December: the first tap and the frames of a drag are measured on five phones since; `docs/performance.md`) Fix first-use/live interaction hitches and measure presented-frame/input behavior separately **First tap fixed (#71, review/atlas/first-tap-fix-2026-10-20); presented-frame timing still open.** The first-use measurement is done (Pixel 7, 20 Oct, review/atlas/first-use-2026-10-20): one 317-370 ms frame on the first tap after install. Presented-frame and input timing remain open.
  from forced redraw submission and screenshot readback. No false FPS claims from phase snapshots.
  The wide-input fix adds about 3 ms median submission time in the controlled NVIDIA comparison;
  cropping its transformed input preserved pixels but did not improve speed and was rejected.
- [x] Review final studio at wide/narrow sizes, scene switches, zoom and visibility/accessibility **Closed 20 Oct:** Captured 18 Oct (review/atlas/desktop-2026-10-18); owner accepted 20 Oct.
  controls. Obtain an acceptable visual result; current owner acceptance remains unresolved.
  18 Oct: wide 1400x900 and narrow 420x880 captured and inspected on NVIDIA and Intel, all three scenes
  intact, compact layout as designed (review/atlas/desktop-2026-10-18). Owner acceptance still open.

## P1 — practical integration across stacks

- [x] Compose scene/control APIs and integration documentation.
- [x] Framework-independent web continuous-lens preview and hosted browser checks.
- [x] Production CanvasKit painter/scene API, types, source ownership, cleanup, context recovery,
  source replacement and reusable calm input controller.
- [x] Native SkiaSharp painter and runnable WinForms host; Windows/Linux CI, native screenshots,
  fixture parity, source ownership and Linux visible-label guard.
- [x] Implement and verify remaining native integration paths; document exact prerequisites and **Closed 20 Oct:** Done 20 Oct: MAUI, Qt Quick, Unity added; device checks open as needs-device issues #62-#67, #74, #75.
  gaps. Compose + web + .NET is not equivalent to arbitrary-stack support.
- [x] Native .NET navigation motion/controller integration: `CalmSelectorController`,
  `CalmNavigation`, `DrawCalmBar` / `DrawSelector` with the Compose material (14 October).
- [x] Practical host-owned backdrop/widget capture beyond WinForms standard controls; **Closed 20 Oct:** Done: WinForms, WPF, Avalonia, MAUI (View.Draw), React Native (makeImageFromView), Flutter and Qt (live backdrop).
  custom/other-framework capture is still missing. 19 Oct: WPF added (`LiquidGlass.Wpf`,
  `VisualBackdrop.Capture`, `GlassBitmap`; WpfDemo `--capture` checked in CI, PR #37). Avalonia 12 added too
  (`LiquidGlass.Avalonia`, headless demo in CI on Linux and Windows); React Native added (`ports/react-native`,
  React Native Skia, headless-checked; Pixel 7 checked 20 Oct); Flutter added (`ports/flutter`, live backdrop on
  Impeller, emulator-checked; Pixel 7 Vulkan checked 20 Oct; publishable on pub.dev as `liquiglass` 20 Oct,
  first upload is the owner's); MAUI added 20 Oct (`LiquidGlass.Maui`, Pixel 7 checked, Windows
  built not run); Qt Quick (`ports/qt`, CI offscreen render) and Unity (`ports/unity`, FXC + WARP
  in CI, never run in Unity) added 20 Oct.
- [x] Release pipeline for every registry (19 Oct): one tag publishes Maven Central (with the Gradle
  plugin), npm and NuGet; dry run on PRs; `set_version.py`. Waits on the npm/NuGet tokens and the owner.
- [x] Keep production shader contracts/packaging/licenses synchronized and validate each supported **Closed 20 Oct:** Every port's generator has a --check in CI; packages checked by check-packages.mjs and the dry-run publish.
  path with executable examples; documentation alone does not prove support.

## D1 / C1 — delivery, evidence, automation and protection

- [x] README/API/research/usage guides and per-checkpoint visual/verification packets exist.
- [x] Apache-2.0/NOTICE, free Dependabot/CodeQL/dependency checks and ten strict required checks.
- [x] Preserve Fable/Antigravity work and retire duplicate checkouts/caches; do not repeat cleanup.
- [x] Diagnose 44f01de hosted failure as combined Atlas timeout; split locally with all original
  coverage/resolution and unchanged per-case deadline, three cases passing.
- [x] After the actual fixes, run required affected/full validation once, inspect native images, **Closed 20 Oct:** Full suite run 20 Oct before 1.0 (dev/NEXT-SESSION.md has the count); every CI job green on main.
  update source hashes, limitations, public evidence and verification ledger.
- [x] Audit this 12 October checkpoint: 132 intended files, curated native/cropped proof only;
  raw recordings and private configuration stay local. Repeat the audit for later changes.
- [x] PR6 title/body rewritten; hosted results inspected; all ten required checks green on 32bf46c.
- [x] PR6 merged (02f74a4) on the owner's explicit instruction; no package, tag or release.

## Next action only

Superseded 20 Oct 2026: see "AFTER 1.0" at the top.

Current long-tap source is locally verified:344library passes/27optional skips,3Atlas passes,
Androidassembly and43inspected native phases. Originaltimeout/retry provenance is preserved.
All local queues are terminal; alltenaf333fa hosted checks pass. Sample-only A1 diagnostics
retain one unexplained bottom-right selection failure and two observed33-phase passing repeats.
The87ms first-input JFR is inconclusive; Windows denied the PresentMon ETW session, so display
timing remains open. See NEXT-SESSION.md and the frame-cost packet. Native.NET whole-surface
controller/host integration are hosted verified. New WinForms control capture is locally verified;
publish/check its ownCI next. Return to originalVideo1 repeated-short contour/width mismatch,
thenVideo2optical/contour parity. Native navigation and other host paths remain open.
Do not repeat unchanged library checks or these completed diagnostic probes.
