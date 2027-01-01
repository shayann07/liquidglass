## 1 January: #269 merged, 2.0.0 released from `release/2.0.0`

- Full test run before the merge: 1350 tests, all green; one needs more than its default 5 minutes. Comparison of 120 pictures with the last pushed look: 118 identical, 2 by one level.
- The compatibility page still said that 2.0.0 removes no public API. It removes 25 names; corrected.

## 1 January: glass on slow Android phones (`p13/next`)

- The owner on a nubia Z2473: blurry, blocky, stutters. Cause of the stutter: render thread passes, not GPU fill (atrace: 110 passes, 323 fills a frame). Cause of the blur: one resolution for all glass, and a quarter after one heavy moment.
- Kept pictures and the one-draw lift ported from the web; the governor's coarse steps need a phone that stays slow; still glass keeps its scale. A fixed floor of 0.5625 was tried and dropped: a Xiaomi (GPU-bound) drew 18 frames a drag with it.
- Demo: Save in the planet's sheet was cut by the scroll it lies at the top of; pressed rows light up round.
- Then "stuttery and jerky" (search, menu, scrolling). Found by switching one suspect at a time off in one build, by turns. Search: the panel's glass at full scale in each frame while it opens. Menu: its glass worked out for every step of the fade. Chips: a glass row built again when it scrolls back.
- Tried and taken back, no gain on a phone: the page kept as pixels for all glass, the panel's height taken once after the keyboard, the scroll edge's strip mixed once a frame. Not the cause: the reading of the page for the text's colour, the search's scrim, its fade, the keyboard.
- A phone path that the JVM tests do not take crashed twice in a trial build. Such a path needs a switch that a test can force.
- The Material menu tests take about 30 minutes together. Give them that before calling them hung.
- Not measured again: realme RMX3939, Android 14 tablet.

## 31 December, evening: menus from their button, step dots, scroll edge, drawer (`p13/next`)

- `opensMenu`: the wait of 0.3 s (0.2 until 1 January, too quick by hand) is authored; no iPhone button of that kind was found to measure. A tooltip on the same button stays away while its menu is open.
- Step dots, measured in the dark recording of 31 December: 3 pt wide, 8.5 pt below the track, white at .12. Light authored.
- `glassScrollEdge`: Compose's `BlurEffect` takes Android's radius on every platform; the desktop and the web were given the sigma. Edge widths 4.51, 3.79, 2.92, 1.68, 0.63 px against
  4.4, 3.9, 3.0, 1.5, 0.4 measured (3.96, 3.15, 2.22, 1.15, 0.35 before). `platformBlurRadiusForSigma` still hands over the sigma there: the glass was fitted with it.
- Top bars were listed for the whole theme, so a drawer over a `Scaffold` was dissolved under its bar. They now belong to the theme they are in (`GlassTopBars`).
- The new tests for the drawer and the menu's light fail on the code before.

## 31 December: the last changes of 2.0.0 (`p13/final`)

- Joined: title under the top bar, the menu (colour, place, slide), the slider's bubble (first frame 80 to 48 ms in the test clock, not checked on a phone), words on see-through tiles, the `Calm()` bar at 62 dp. `docs/development-status.md` has what is measured, authored and not matched.
- Menu not matched: horizontal place, one movement from the button, the dark panel brightening under a finger. The ports have none of the five.
- Next: the full test run, then the phone check, films and the owner's look, then the pull request on his yes.

## 31 December: the second candidate (`p12/second`)

- `p10/final` plus: the held dark bar lights up as iOS 27.4's (owner approved), a glass `Scaffold` keeps the app's accessibility settings, a dragged switch's track changes under the finger.
- The ports' shader exports are regenerated. They draw no finger light, so their exported lift stays a tap's, 13 of 255, and their selector data is unchanged.
- Not checked on a phone. A full test run of this tip comes before the pull request.

## 31 December 2026 - the sheet on the web (Claude, p10/final)

- Judge and measure Safari on iOS 27 only over https or on a tab it has restored: a page navigated to over http has no fast code, and everything crawls (the loop on a test page: 440 ms, restored 24).
- What is read while drawing must be the question itself. `glassPiecesStand` read the NUMBER of things under way to ask whether there is any: each one more or less recorded the page and its glass again.
- A layout step under glass draws the glass again. The demo's fade was a relayout for every step; alpha in a layer's block is not.
- To find it: passes and pixels of every picture (Skia's render targets), not times alone. About .3 ms a pass and .5 ms a megapixel on an iPhone 13.
- Rejected: counting an open sheet as under way for as long as it is open. It would be the cheapest, and glass at rest would be a rounding away from itself.

## 30 December 2026 - motion of overlays, the old presets out, the ports' one number (Claude, p10/final)

- The 25 old names are deleted, not only internal: `Calm`'s numbers are written out once. 143 pictures of tab bars are equal before and after; the tests hold the numbers.
- `GlassLeaving.kt`: what leaves a `GlassOverlay` hands its last picture to the region, which draws it out above the overlay in the draw phase, so there is no frame without it. Rejected: keeping the content composed until it has faded. An app closes a dialog by setting to null what its text reads.
- `OverlayMotion.kt`: one clock in milliseconds and pure functions of it; no springs that have to agree. The menu is laid out at its full size from the first frame, only its panel grows.
- Ports: `tintAmount` and `clear: true` are gone. .NET keeps a constructor in version 1's order that stops the build, or `new(true, 30)` would have meant density 30.
- .NET's "faint repeats of the page" are the measured rim fold; iOS and Compose have them too.

## 30 December 2026 - two findings of the review (Claude, p9/findings)

- The tab bar's gesture restarted with every new style. Its key is now the style without its three materials; a test holds that `clarity` changes nothing else in one.
- A sheet's partial stop is scaled into the way there (`SheetState.shown`): at that stop the upper edge is in the middle of the window whatever the height, so the way does not depend on the content.
- Rejected: aiming the spring at the new stop in each frame. Every restart loses a frame, so it stands still for as long as the content grows.

## 30 December 2026 - 25 names of old glass are internal (Claude, p9/names)

- Internal, not deleted: `Calm` is built on `CalmRecordedSpace`, that on `V3`, that on `Measured`; public defaults still point at a few. The core's tests use them as before.
- Rejected: an accessor behind the diagnostics opt-in for the desktop replay's `v3`, `measured` and `calm-recorded` and for the device fixture's V3. The record and one review page name them; both now say which commit has them.
- The Android View's `app:layout_liquidGlass="toolbar"` went too; it was never released.

## 30 December 2026 - clarity, one bubble (Claude, p9/one)

- `clarity` in core, Material 3, Android Views and every port. `GlassStyle.regular(surface, dark, clarity)` is the one function behind all in-app glass.
- `GlassPoseSpec` has `liftOmega`, `liftZeta`, `dropOmega`, `dropZeta`, `liftLanding` for a control's bubble; 0 is the tab bar's own path, which all 132 pictures of tab bars confirm to the byte.
- Rejected: one rule "up until .88 of the way, flatter with speed". It met iOS's segment in the middle only and stood 23 px too high near the end. Braking fits all of it.
- Rejected: a tap that takes in all of its delay up to .15 s and nothing beyond: the phone was later than that in half of the taps, and nothing changed for them.
- A second pair of eyes read the branch (30 December): 8 findings, all true in the code. Six fixed. Run the new tests against the old product code: the first test for the sheet passed there and had to be made
  stricter. The web page's one, a timer that outlives a failed background link, was not run in any browser.
- A gesture loop that looks at `isConsumed` in the main pass only does not see a scroll around it: a child comes before its parent. Look again in the final pass.
- Rejected: averaging the slider's fall into the switch's. The slider's own fit would begin 50 ms before the finger leaves.
- Measuring trap: several copies of the web demo in other Safari tabs starve the one in front to a picture a second. Relaunch Safari before every measurement.

## 27 December 2026 - dependency updates (Claude, p8/deps)

- Dependabot's TypeScript 7.1.2, Playwright 1.66.1 and Kotlin 2.5.0. Kotlin's ABI check failed only because its dumps no longer
  list the compiler's `ComposableSingletons` classes; nothing else in the dumps moved.
- Nine glass colour filters were built when `LiquidGlass.kt` loaded. Compose 1.13 refuses that before a window or a scene has
  registered its graphics, so they are built on first use now.
- Compose Multiplatform 1.13.0 and Material 3 1.13.0: the sliders moved to Material's state overloads (the value overloads with
  a thumb and a track are gone), the Android modules compile against API 37.1, and tests that draw without a scene register the
  graphics themselves (`startTestGraphics`).

## 27 December 2026 - quick flicks (Claude, p8/flicks)

- Four throws were 9-16 px off, mostly because the replay's inferred finger ran the lens 12-218 px off before the lift. Fitted on frames before the lift only.
- First idea, rejected: let a lens released far from its place close later, for .11 s. Gated by distance it broke held throws from far (27.14 s, 4 to 24 px);
  gated by distance over speed it broke 33.20 s (5 to 26 px) when the lift moved half a frame. No threshold parted the two kinds.
- Second, kept: no gate; the lens keeps its held width until its leading edge meets the bar's end (`releaseCarriedWidth`).
- 7.69 s was first taken for a press on Keypad. Played as one, our lens is 237 px off before the lift; as a throw, 1 px.
- Mirrored in the canvas and .NET selectors; two far flicks in the port fixture fail without it. Filmed on a Pixel 7 before and after.

## 27 December 2026 - the web demo links its glass ahead (Claude, p8/web78, #78)

- The build is opened once and its five large programs per page are recorded into a file; a hidden context links them side by side while the loader shows, and the app waits for it, 45 s at most.
- Kept out: linking the first presses' programs behind the running app. Leaving the page then took 9 to 27 s.
- A browser that has shown the page in this build starts at once: the wait cost a repeat visit about 90 ms.
- A missing, late, garbled or outdated file, a lost context or a link that never ends all fall back to the old way; 22 loader states checked.
- The rule was changed once, after the trial, and is missed as it stands now; both are in the evidence page.

## 27 December 2026 - ink that follows the backdrop (Claude, p8/ink)

- One decision per piece of glass, from the page read back very small and the glass's own tone computed over it. A bar decides over its glass and its pill together.
- With the setting off every Material component draws the same bytes as before the feature: 16 hashes, light and dark.
- Found by the tests: quiet greys were left at 2.5:1, because only accents were moved. Found on the phone: a page that came to rest gives one reading, and two were asked for.
- Mixing an accent with black or white in Oklab takes its colour with its lightness. Only the lightness moves now; the chroma gives way where sRGB ends.
- A slot wrapped in an extra box changes the spacing of a `Row` or `Column` that spaces its children. Where the parent lays the slot out, an empty sibling finds the glass.
- The contrast test drew every frame it waited for, over 20 minutes. It now draws only the picture it reads.
- Two catalogue pictures take 596 s with the setting and 327 without, on the CPU renderer; the showcase and a slider in a dialog take the same. First guess, wrong: the
  recolouring draws the screen again and again. Timed frame by frame it is two more frames as a screen opens, and each reading under an open menu, which likely draws the glass behind it again.

- Review of the whole pull request found that a ComposeView taken out of a window that stays kept its draw listener there, and with it the screen: the view
  used to find the window by is detached before the composition is disposed. The listener now goes in and out with the view. Seen on a Redmi Note 13 (Android 15): three of three removed screens held before, none after.
- Also from the review: a fade stopped half way stayed there; a flick to an end tab 24 dp inside the bar left the pill 65 px too wide (all three selectors).
- The page is no longer read in a preview. That is a precaution: no preview was seen to fail.

## 26 December 2026 - the equal-pixels test of a held bar (Claude, p6/heldtest)

- It never finished because every frame of its scene was drawn on the CPU (792 s for the light bar) for uniforms that exist once a frame is recorded.
  Shader compiles take under 0.1 s. Recorded frames carry the same uniforms as drawn ones (light bar, to 120 ms into a hold); only their order within a frame can differ.
- No smaller program differed from the full one. Broken on purpose, the neck, the detail, the colour split's shortcut and the program choice each turned it red.
- Since 58b17883 the shader's test `beyond` is `pastBand`; the test still asked for the old name.

## 26 December 2026 - the held lens against the iPhone (Claude, p5/dark)

- The travelling lens's flattening was fitted to one frame (docs/2 19.0 s) whose lens stands 6-12 px below the bar's middle, turning or not. Over 22 clean
  frames of the same scrub iOS's lens keeps its shape; the travel strain is off. That one mistake also made the throws too long.
- The rise after leaving the end (#238) is not stored in the wall: iOS's height dips and rises after any stroke, also mid-bar.
- The crescents ended in cuts because the lens's source depth ran on outside its outline; it now levels off 2 px inside. Levelled along the
  top and bottom only, a second dark patch opened for two frames as the lens reached the bar's end; it is levelled all the way round.
- The far cap's colours were first mixed into the crisp copy, which fades out inward: a third of iOS's strength. They go on the finished image.
- Shader edits can be tried without Gradle: patch the diff onto `ports/skia/shaders/material.sksl` in a scratch copy and draw `scene.mjs` with
  CanvasKit on the CPU (75 s a frame on a busy PC). It uses the ports' older selector, so it checks shading, not motion.
- The added page share made coloured pages half as bright again. The new curve fits four bar-to-lens pairs of D-parked-dark; between luma 52 and
  219 greys have no reading. A first curve used the page's own luma: the filters see the 50 dp blur, which takes in the black above the card.
- The first landing fit broke three older limits (flick squash, height peak, landing width). Refitted with them as conditions, the trailing
  edge passes its rest by 39-41 px, not 36-38.

## 26 December 2026 - Four rows the join had left in the held lens (Claude, p7/landing)

- Middle landing, drag length and lower left ink fixed; figures in the two evidence pages. The slower height fall was right for throws at an end: the middle landing lacked a squash.
- Failed twice on the light join before looking at the frames beside iOS's: slowing its press had no effect (its width is the default whatever the press), and stretching it
  met the heights with a neck iOS does not have. The opening is the lens itself; the inferred finger explains most of it.
- `GlassLightHeldLensTest` failed before this work too: it took the darkest row for the outline, which is fainter than the grey beside it. Limits unchanged.
- Not checked: a phone, a GPU, the C# build.

## 26 December 2026 - Pictures of the held lens and the light rows on the joined tip (Claude, p6/pictures)

- Our renders only, in `review/atlas/held-lens-2026-12-26` and `review/atlas/light-rows-2026-12-26`; the light figures are read again on the joined tip.
- Found: a landing on a middle tab leaves the bar by 9 px, striped by the resting pill's blur; `GlassHeldInkCornerTest` fails and reads beside the corner. Both in
  `dev/TODO.md`. No code and no test changed. Not checked: a phone.

## 26 December 2026 - light Calm against iOS (Claude, p5/light)

- The lens's outline was drawn inside the glass because the held lens is drawn by the endpoint compositor, which had no contour. It has one now.
- The rainbow and the grey past the bar are fitted to three frames over a white page; over a dark page they scale to nothing (authored).
- The toolbar cap's error was the test scene's geometry, found by shifting the old render until it matched. Item 59 was a moving frame.
- Tried and left: the join's left arm. Its line is wide and pale where iOS's is narrow and dark, at the same total darkness.
- `77f7b39d` and `0f1886af` do not compile on their own; `c585cbc7` repairs them.

## 26 December 2026 - sheets over scrims, and what the bar costs a weak GPU (Claude, p5/phone)

- Glass in an overlay samples a recording of what lies under it (`GlassStack`, `GlassPortalEntry.ground`), and overlays always lie over page glass (`stackedOrder`).
- `GlassStack` finds its first glass child by an alignment line. A lens must not provide that line: a switch's knob then missed the first frame of a press in a sheet
  or a menu, because reading a line places the child ahead of its parent.
- Weak GPU: leaving parts out showed that the lens was 16 of 213 ms; the resting bar and search button were the rest. Tried without gain on the tablet: a cheaper outline
  function, an analytic normal, the lens's clip and smaller backdrop.
- The lens's clip is out although the phones gained from it: a clipped effect is another GPU pipeline of the same program (Galaxy S24+: first start +0.55 s, first tap +0.2 s after an
  install). A clip kept 4 px inside the layer moved the compile into the first tap (1.02 s) instead of removing it.
- A runtime shader effect fills its whole clip, not its layer: the hidden draw that warms the full program painted a pane of glass until it was clipped. A draw off the screen is dropped,
  so it now waits for a panel in view (`GlassWarmUpTest`).
- The third program costs the Galaxy's first start nothing measurable (1.69-1.71 s with it, 1.68-1.70 without). The tablet's extra second was measured with the clip in.

## 26 December 2026 - the segmented row's freeze and an uncompiled shader (Claude, p4/webshader)

- The row drawn behind its own selector is recorded only where the selector shows it, so its width sweeps; at 512 px it filled a texture and Skia linked the
  material again. No size rule can hold there, so the filter asks for the whole layer. Two versions failed first: a far offset lost the
  draw where a layer has no bounds, and a stray copy of the layer made a second large program while loading.
- "Division by zero" is Skia's compiler, not ANGLE: an input with nothing recorded becomes a constant 0.

## 25 December 2026 - #247 remaining iPhone rows (Claude, p4/rows247b)

- Dark Calm rests on the measured map. Tried first: only a softer blur at the rim; it left the text upright.
- #95: the "13-44 px too far" was mostly the replay's inferred finger. Refitted so our lens runs along iOS's while held, three of nine
  throws were already right; the slow release (7.69 s) was not, and is fixed in the trailing edge's spring.
- #238: crown and width are closer. The swing is not done: a spring on the speed squeeze was built and removed (rms 3.28-3.35 px, 3.29 without; 3.11 before the crown). iOS's lens
  is 207-210 px at 1.8 slots/s after leaving the wall and 216 at the same speed towards it, so the wall probably stores it.
- #107: the rim's split was held back until the lens moved. A hold now opens at .6 of the moving split and settles at .4.
- Letting go (26 December): side-by-side strips showed what the edge score did not: iOS's thrown lens is squashed and one body, ours kept its
  outline round a dark patch. Squash spring at the wall and fade 12 -> 20/s; 12 had been read on the old, lagging finger.
- Numbers, method and limits: `review/atlas/iphone-parity-2026-12-25`.

## 25 December 2026 - glass blinked on every resolution step (Claude)

- Found on the Pixel 7 in the 2.0.0 candidate: all glass gone for a frame, then two frames with bars laid out from a height of 0. The theme
  remembered its region by its state, so any changed setting replaced both. The region now stays and adopts the new state.
- Why not animate over it or step less often: the settings also change for dark mode and accessibility, which an app cannot delay.
- `review/atlas/theme-step-keeps-glass-2026-12-25/`. A baseline profile was measured again (first frame of a tap 20.9 against 19.3 ms) and left out.
- Review of #256: the lens's rim light and hue were measured from the node's centre, which in the ports is the bar's; now from the lens's.

## 25-26 December 2026 - the demo apps open on planets (Claude, `p4/planets`)

- The album showcase is replaced by the planets app on Android, desktop and web. The two planets of a swipe are drawn whole behind the pager and
  travel by just enough that neither overlaps nor is cut (`planetTravel`); on a wide window the text stands left, the planet right.
- Glass lies in the order it was composed, and a pager composes its glass during layout: a sheet opened together with its page lay under
  that page's card. The app composes sheet and search a frame later (`PlanetsApp`, `under`).
- Contrast is measured on GPU captures with the real ink (`:desktop:planetsCapture`, set `contrast`): it asked for a veil behind the pale
  theme's tab bar, darker accents and more accent in the pale theme's filled buttons. A deeper scrim did not help the dark sheet: glass in the
  overlay does not see it, so the app darkens its page under the sheet's outline and under the search. Worst text now 4.57:1 of 1704.
- Phones found what captures did not: a sheet half raised in landscape, rows washed out above the bar, a tooltip on the status bar, a title
  half covered in search. The arrow keys did nothing before a click (focus asked for before the pager was composed); a test found that.
- Tab change on a Pixel 7: the planet is not the cost, the glass is. Figures in `review/atlas/planets-2026-12-26`.
- Behaviour tests use `LiquidGlassDiagnostics.standIn`: 19 tests in 24 s; with the real glass on the CPU some ran past six minutes.
- Library faults found, not fixed here: see TODO, "Found by the planets app".

## 25 December 2026 - the stand-in without shaders (Claude, p4/standin)

- `fallbackSurface` defaulted to near-black for every style, so light tints faded into it. Unspecified now means derived
  (`glassStandInSurface`); why not compare with the old default: an app may have set exactly that colour.
- Whether the surface is dark comes from the material's own grey tint, else from the theme; for a style that may invert (`Regular`) from the
  theme first, or the sample's white text on `GlassStyle.Regular` in a dark theme could not be read. Shell glass
  (Control Center tile, dock) names its dark surface.
- `LiquidGlassDiagnostics.standIn` turns the shaders off in a test, which is the only way to run the tab bar's path without them on a desktop.
- Evidence: `review/atlas/android-stand-in-2026-12-25`.

## 25 December 2026 - Increase Contrast takes one side per element (Claude, p4/contrast)

- The shader picked black or white per pixel from the backdrop's luma, while the text on the glass was coloured for the theme. The host now
  decides (`GlassContrast.kt`) from the theme the glass is composed in, and passes the colour and cover in `uContrastSolid`.
- Why the theme and not the tint: one light style under a dark theme with white labels is common (our own samples do it).
- The container program had no contrast term at all and now has one. The port shaders and their setters are not regenerated here.
- Pixel 7, contrast levels 0.5 and 1.0: good, except the sample's light Phone scene, which declared the system's dark theme and so got a black search
  button under a dark glyph. The scene's theme now follows its palette.

## 26 December 2026 - right-to-left placement (Claude, p4/feel)

- A position measured from the left was given to a start-aligned node, so in right-to-left layouts it counted twice. In the overlay since
  18 October (1.0.0 has it); the same in `DropdownMenu`, `TooltipBox`, the fixed-slot tab bar selector and the sample's magnifier.
- Tests: `GlassRightToLeftPlacementTest`, `GlassRightToLeftOverlayTest`, and one in `AtlasDesktopTest`.
- Left: the sample's recreated iOS scenes and calibration fixtures place by start offsets, so they mirror whole in such a locale.
- Not done: a phone check, and `LiquidGlassView` right to left.

## 26 December 2026 - four faults from the Pixel 7 robustness walk (Claude, p4/robust)

- Remove animations was read on entry and on a configuration change only. `GlassWatchedSetting` keeps one platform subscription for all readers;
  Android uses a `ContentObserver`, the web `matchMedia` change events.
- `rememberGlassSearchState` is `rememberSaveable`; the state holds only open or closed.
- Dialog seam: geometry, not light. `cornerWeight` hands the measured map over in 0.2 R, set for the legacy map; at the rim the two sides are
  0.85 R apart, so the page sheared 5 px per px. `restRunIn` takes one radius and weighs all four corners. Measured map only.
- Text on glass: the inks were ours (scheme primary, onSurfaceVariant), the glass tone is measured. A first pass darkened every accent to
  4.5:1; on the Pixel the selected tab then looked like the others, so accents went back. Only panels' quiet text (4.5:1) and actions (3:1, hue kept) move.
- Seen on a Pixel 7 with one script on the old and the new build. Ports not regenerated yet.
- Landscape search was behind the keyboard: the sample's scene placed the bar 151 dp below the top of a 234 dp box, and the keyboard leaves 137 dp.
  It is now placed from the bottom. The library's bar needs only `imePadding()` from its host (`SearchAboveKeyboardTest`).

## 26 December 2026 - the search button beside the bar, late glass, glass on a sheet (Claude, p4/latelayer)

- Resting outline wide and broken after holds: the contour was 2.5 layer px at any scale, and the bar painted the button's fused outline
  on its own pixel grid. `outerContourBand` box-averages the line; `fusedOwnKeep` leaves each fused body its own part.
  New internal uniform `uLayer`: the ports' hosts must set it when their shaders are next generated (0 reads as before).
- A first version drew every rest at full scale and started each movement there: the sheet drag on the Pixel 7 went from 18 to 42 ms
  (median, light). Replaced: one refined frame after a 600 ms pause, and an `OnPreDrawListener` puts the learned scale back before the next
  frame is drawn.
- The governor read `FrameMetrics.DEADLINE`, which stretches with the backlog. It now reads `GPU_DURATION` against 16.7 ms, steps at three
  late frames of five, and lives in the process (`GlassQualityMemory`). Pinned scales on the Pixel 7, first tab change after a
  start: 81-99 ms median at 1, 22-32 at 0.5625, 26 at 0.42. So the cost is the pixels, not shader compilation.
- Its first run on the phone fell to 0.25: a Pixel 7's GPU raises its clocks only 250 to 300 ms after a rest, and frames read three to five
  times too long until then. The first 300 ms of a movement and the first 100 ms after a step no longer count; it then settles at 0.32 to 0.42.
- The held lens (drawn above the button) had no such mask at all in its endpoint program: same function there.
- `fusedOwnKeep` first took a level from a neck one layer pixel wide (scale 0.25, `theNeckPartsPromptlyAfterLift`: 12, before it 13); whole at
  half the bulge the mute takes, it reads 13 again.
- Two of the new tests were first run against the fix today and had to be corrected. The rim test wanted 85-115 % of the full-scale line at every scale, which
  even the full-scale picture misses once shrunk; it now compares with that shrunk picture, same tolerance. The sheet test counted the
  edge of the bar's selector as a stripe; it now measures right of it. Both are red on the unfixed shader.

## 26 December 2026 - glass on the frame its page appears (Claude, p4/lateglass)

- Ragged rim of a control on a sheet: all glass sampled the page's recording. Overlay glass now keeps its finished material as pixels while
  something lies on it, and those controls sample page plus material (`GlassMorphHandle.picture`, found by a modifier local as a lens is).
- Late glass: the overlay registered entries in effects and composed them on the next frame. `GlassOverlay` is now a `SubcomposeLayout`
  that composes its layers in its placement block, one slot each, recomposed only when the entry's version changes.
- Pixel 7, planets app, eight tab changes frame by frame: glass missing for one frame in 8 of 8 before, in none after.

## 26 December 2026 - pressed and pulled glass (Claude, p4/feel)

- A pressed button was drawn under its later neighbours: the overlay draws in composition order. `GlassRegion.liftedOrder()` now moves it,
  with what rests on it, above them until its release has settled.
- A pulled light button carried a ring of its laid-out page: the light outer contour writes the page it read there. Past 1 px of
  displacement `LiquidGlass.kt` now passes the contour as a dark share instead. No shader and no public API changed.
- A wide button's label keeps its proportions in a pull (`glassContentPull`): the smaller of the body's two scales, blended by
  `glassAreaPreservingRoundness`. Authored. The .NET port's free button is round in use and is unchanged.
- All three seen on a Pixel 7, before and after: `review/atlas/pressed-glass-on-top-2026-12-25/`.

## 25 December 2026 - 2.0.0 prepared, and CI in parallel parts (Claude)

- The build job reached 180 min with every library test passed, so the suite is split by a hash of the class name (`-Pliquidglass.shard`).
- `AtlasDesktopTest` ran out of 20 min on a slow runner. Suspected our own slowdown; timed the old and the new code on one PC, and it is not.
- The plugin's TestKit builds failed once with the reason hidden; the log now prints it, so a failed download is retried.
- #78: glass without a selector body has its own smaller program on Skiko and the web, `review/atlas/web-cold-load-2026-12-25`.
- #78, the switch's first press: the freeze was Skia linking the material again for the lens, for the card drawn behind it (soft border on a blur that ends at a small
  layer's edge) and for a 62 px layer that fills a 64 px texture. Lens program, one pixel of margin, off-grid layers. `review/atlas/web-switch-first-press-2026-12-25`.

## 25 December 2026 - glass left behind by its layout, and a glass list's GPU cost (Claude)

- The overlay drew glass whose element was composed but no longer placed. `GlassPlacement.kt` tracks it; entries, portals and container
  members start unplaced. Why not drop the entry instead: re-adding would change the drawing order, which is composition order.
- Search field hole: the leaving bar left its neck on the link. `GlassAccessoryLink.release`; `GlassSearch` unlinks with the tap.
- #66: the 22 December Flutter build timed on the Pixel 7: 89.5 fps with glass, 89.1-89.8 without.
- #100 measured again on the Pixel 7, with item 81 and the #247 captures: `review/atlas/pixel7-frame-budget-2026-12-25/`.
- Bar broken after search closed: `GlassPortal(belowLink)` keeps the bar under its button; the bar's portal reads `GlassTabBarValues` as state, because an update in the pass that first composes the portal was lost.
- #71 again: a mid-tap pipeline compile when a glass layer is a multiple of 64 px a side. `offGrid` adds a pixel, Android only
  (`review/atlas/first-tap-layer-grid-2026-12-25`).
- GPU time a frame on the Pixel 7 by build and stage: `review/atlas/card-list-gpu-2026-12-25`.

## 25 December 2026 - #247 light-appearance rows (Claude, p3/light247)

- Cause of the paler, higher arms at the join (#239): our outline was drawn 1.5 px inside the glass, iOS's lies outside it. With iOS's
  measured contour the arms fell into place and showed the join itself was too wide, because its 9.4 dp had been fitted to the
  misplaced line; a two-circle fit of iOS's outline gives 18.4-19.0 px, so 6 dp.
- Tried and dropped: `outerContour` on the held lens (it draws nothing there, and removing the inner line leaves the lens bare).
- Desktop replay only; evidence `review/atlas/light-outline-2026-12-25`.

## 24 December 2026 - #249 release builds crashed where a tab bar was shown (Claude)

- `GlassTabBar`'s body (one lambda, 9478 code units, 276 registers) split into small functions over five holder classes; code moved, not
  rewritten; `ItemCell` and everything below `ItemRow` untouched. Each function unpacks its holder into locals, so the lambdas Compose
  remembers keep the captures they had, and the parts are non-restartable, so recomposition scopes are the same.
- D8 fault: one register used as a float and a boolean. Reproduced on Android 9, 14 and 17, not only 14.
- Evidence `review/atlas/tab-bar-verify-error-2026-12-24`; guard `GlassTabBarMethodSizeTest`.

## 25 December 2026 - #247 tap rows (Claude, p3/taps247)

- Calm's trip law: one clock, trailing-end landing recoil, press-length height, four-tab width, earlier turn back to the pill.
  Scores and provenance in `review/atlas/tap-travel-2026-12-22`. Skia and .NET selectors mirrored, fixtures regenerated.
- Tap, pose, Calm, landing, throw and replay test classes: 110 of 110 pass on `7071a0fe`; docs/1 and the five-tab script rendered and looked at.
- One-tab taps in flight 12.3 -> 6.8 px rms: the mid-trip stretch grows as the press gets shorter. iOS's own spread is 1-4 px, one tap of
  six 10. Tried first: the larger stretch for every press, dropped because at 40 ms a one-tab bubble got wider than a two-tab one.
- Tried and dropped: the slower two-slot spine fall .30 (left a ring at .2 px past 1.1 s and no recording saw it; .18 kept).
- Found while testing: a trip taken over mid-recoil stepped the body by 5-7 px (the area was not carried over); fixed.
- docs/1's first tap looks several frames late in the replay script (by eye, not measured): do not gate on that tap alone.

## 22 December 2026 - #140 Liquid Glass for screens built from Views (Claude)

- `LiquidGlassView` (final, a `FrameLayout`) + `View.glassBackground(glass, cornerRadiusDp)` in `androidMain` only; XML attributes in
  `src/androidMain/res/values/liquidglass_attrs.xml` (`androidResources` enabled for the Android target). No `commonMain` change, no
  public renderer or backdrop type: the view hosts its children through `AndroidView` inside its own `LiquidGlassTheme`.
- Found on the first device run and fixed: children were not reachable by `findViewById` before the first frame (they are now ordinary
  children until the composition takes them, undrawn there, with the host kept last).
- Why a container and not a view that samples the window behind it: a hardware capture of an arbitrary root cannot leave the glass view
  out (the ancestors' cached display lists hold it), and a software capture cannot draw hardware bitmaps.
- Device: G-Tab C30, Android 14, eight tests in `apps/sample/src/androidTest` pass; evidence `review/atlas/android-xml-views-2026-12-22`.
- Not done: an emulator job in CI, Android 12 and older, right-to-left, a Fragment host.

## #192 dark held lens over light pages (22 December, `p3/lens192`)

Dark-type pass refitted on real type (`186 + 0.33`, was `114 + 0.65`): stroke cores 189-190 against iOS 185-190 (was 121-123).
Three focused JVM classes pass (21 tests); flat-page scorer all PASS. Evidence `review/atlas/lens-dark-type-2026-12-22/`.

## 22 December 2026 - #66 Flutter frame timing (Claude, p3/flutter66)

- G-Tab C30 (Unisoc T606, Mali-G57, Android 14), Impeller Vulkan, profile: glass on 14.4-16.5 fps, raster p50
  61-71 ms; glass off 58.5 fps, raster p50 10.5 ms. Evidence `review/atlas/flutter-frame-timing-2026-12-22/`.
- Open: no phone with the glass timed; cause of the cost not profiled; the example needs
  `--android-skip-build-dependency-validation` on Flutter 3.50 (AGP 9.1.0 < 9.1.1); React Native not measured.

## 22 December 2026 - Calm selector pass on the 1.1.0 candidate (Claude; checkpoint of 25 November by Gemini Carbon)

- Audited and kept the 25 November checkpoint (tap travel law, hold takeover, #235, #237, #238, #239, light): re-rendered on the owner's
  tap-and-hold clip, two-tab tap lens centre 302 / 431 / 559 / 641 / 689 / 716 / 736 px against iOS 305 / 432 / 540 / 661 / 686 / 715 / 738.
- Changed: tap bubble height 1.074 -> 1.013 of the bar (measured 1.008-1.018), late rise, no held-lens rim copies and a quarter of the colour
  split on a bubble not yet proud; `tapEndWallBulge` back to the fitted .20; sample keypad glyph no longer cut at its sides.
- Checked on the JS mirror: taps to the end tab stay inside the bar on 2-5 tabs (0.6 px over at most).
- CI on the first push failed three ways with one cause: the checkpoint's material shader called the shape field 13 times a pixel (9 in
  1.0.0). Direct3D's compiler overflowed its stack (Unity check, Qt Quick on Direct3D) and the CPU rasteriser passed three harness limits.
  Back to nine calls with the same pixels. What remains is about 1.23x 1.0.0's cost on the rasteriser (`MaterialShowcaseRenderTest.light`
  alone on a quiet machine: 297 s on main, 367 s here), so three harness limits were raised (showcase 6 -> 12 min a case and its job
  40 -> 60 min, press flash 3 -> 6 min, fluid evidence 4 -> 8 min). No assertion changed. GPU cost not measured.
- Failed or left: the vertical lean (not implemented, owner decision); the fast-drag position error is the replay's (finger derived from iOS's
  lens), not changed. Desktop GPU replay only; no device capture.

## 19 November 2026 - #196 interactive glass presses like the search button (Claude, p3/114)

- `GlassInteraction.Fluid` (additive) is the default of `Glass.interactive()`; `glassSizeMix` and `glassFreeSizeBlend` make it fall with size
  (authored); a scroll that takes the gesture cancels the press without a ring (own pointer and the overlay's source, read in the Final pass);
  interactive `glassEffect` follows Reduce Motion. Search button: render `c196` equals baseline `m114` to the printed digit
  (`searchscore.py IMG_6756`). Ports: Skia/web/npm free button takes width/height/radius and has `cancel()`, .NET `FreeButton` likewise,
  `fixtures/free-button-sizes.json` (circle, pill, card, each with a cancel) matches Kotlin to 0.006 px / 2e-3. Not device-checked.

## 18 November 2026 - #102 item 91 toolbar grouping (Claude, Sonnet)

- `p3/91`: new `GlassToolbarGroup` (one `Glass.Toolbar` capsule behind a row of actions); Material 3 `BottomAppBar` and the top bars'
  action capsules now use it, with their earlier heights and paddings, so the layout is identical by construction (not pixel-compared). Geometry is authored (44 dp, 4 dp). The alert
  dialog stays authored (no recording; a system alert may be an opaque card). Tests: `GlassToolbarGroupTest`.

## 18 November 2026 - #112 search mode (Claude, Sonnet builder, branch `p3/112`, not pushed)

- `GlassSearch.kt`: `GlassSearchState`, `rememberGlassSearchState`, `GlassTabBar(..., searchState, searchField)` overload, `glassSearchRects` geometry. End state measured on frame 40.5 s of the iOS 27 sample reference (field 47.7 dp, close 47.1 dp, gap 9.2 dp; no collapsed circle in the end state); transition authored. Tests: `GlassTabBarSearchModeTest`. Open: sample wiring, IME inset, Android back, Material 3 wrapper, ports, a 60 fps scoring.

## 18 November 2026 - phase 2 on `p2/selector`: scoring tools (#101) (Claude)

- Tools only: `--rim-exclude` three-row page-edge split, `measure_light_hold.py --geometry`, `tools/pixel/replay_script.sh`,
  `tools/measure_formation_continuity.py`, nine-test `tools/test_measure_rim_fringe.py`. Gate: IMG_7049 `m101` still +6.5 / -6.2, rms 7.80.
  Not run: IMG_7048 render and score, the phone replay. Record: `review/atlas/scoring-tools-2026-11-07/README.md` addendum.

## 18 November 2026 - controls bundle #205 #204 #207 (Claude, Sonnet writer)

- `feat/205-204-207-controls`: #205 switch and slider geometry and timing (partial: colours, native thumb), #204 `GlassStyle.menu(dark)` with DropdownMenu on it (held-out Photos context menu still 10-18 levels off, pinned), #207 `Modifier.glassScrollEdge` (partial: sample scene, collapse timing, device frame times).
- Pixel 7: switch and slider geometry confirmed by eye on the Material showcase (about 2 px).

## 18 November 2026 - #206 second pass and #113 item 128 (Claude, `p3/206`)

- Classes: toggle / wide / media / slider track within 2 levels of the take at G 10 / 56 / 102 (rms 0.87); flat interior (spread 0.0). Slider = track tile plus opaque
  active-tile fill (250 / 251 / 252 measured, ours 248 / 250 / 252). Rim by sector (poles equal, sides none, contour at the sides only): the default light tilts 20 degrees,
  so the tile wants `GlassLight(0f, -1f)`; fitted `bevel` 1.25 dp, `bevelPeak` 0.3, `specular` 0.3, `specularPower` 4, `edgeLight` 1.5, `counterLight` 1, `outerContour` 1
  (rms 23.8 to 11.2). Known gap: the contour is 6 to 31 levels too shallow (shader band 1.5 px, 0.67 deep against 2 px and 1.0).
- #113 item 128: `IMG_6667.MP4` (same file as `MUQJ3680.MP4`): the flashlight grows 1.69 peak, 1.60 held (58 to 93 pt), 0.15-0.20 s in, undershoots to 0.90 on release;
  lit 18 to 137 over black (+119). The older +39 is likely a pre-HDR reading. Ours (`Calm` 1.07, `Pullable` 1.28) was not changed.

## 18 November 2026 - #206 Control Center tile (Claude)

- `feat/206-control-center`: `GlassStyle.chromaGain` (NaN default = `chromaOf(detailLift)`, so existing styles are untouched) and
  `controlCenterTile(active)`. Constants from `.local/sxs/plans/206-measured.md`; the output-referred gain 1.58 from
  `206-chroma-check.md` (the plan's pre-tint 1.75 overshoots by 11 %). Active tile: the shader caps tint strength at 0.95, so a
  white tint at 1.0 reads 238 to 243 over G 10 to 102; `tintLift` 5/255 (authored) returns it to 250 within 2.5 levels. Its colour
  leak (white body keeps 0.50 of the layer's chroma, e.g. blue 202 over yellow) is in the sweep's active column and gives
  `chromaGain` 0.5 (0.504, sd 0.03, n = 8, unclipped channels).
- `GlassControlCenterTileTest`: greys 6 points max 1 level (rms 0.41; gate 2 / 1.5), eight hues Y error <= 0.65 (gate 3), channel error
  <= 4 (gate 10), chroma ratio 1.559 to 1.588 (gate 1.58 +/- 0.10; yellow skipped, blue clips); active 248 / 250 / 252 over G
  10 / 56 / 102 and within 3 levels per unclipped channel over six colours; container within 2 levels of a lone piece (yellow's
  clipped blue 5 vs 0). Opt-in evidence sheet: `CC206_EVIDENCE_DIR=<dir>` in the same test class.
- Not done: radial flatness, rim peak and contour gates of the measurement plan (the rim is authored), geometry gate (guidance only).

## 18 November 2026 - #203 PR A, tab bar tone on the real draw path (Claude)

- `feat/203a-tone-table`: replay knob `+flat=<levels>[+flatstep=<ms>]` (flat page under the real `GlassTabBar`; `PhoneScene.flatPage`),
  `+barlab` (public `GlassStyle.toolbar(dark)` with Calm's bar-only fields) and `measured` / `v3` variants. No library change.
- Table in `review/atlas/tab-bar-tone-2026-11-18/` (`tools/tab_bar_tone.py`, baseline pin `tone.json`): `Calm` and `CalmClear` reproduce the
  plan's "today" columns exactly; `Calm+barlab` is within 1 level of the lab curve at all 8 levels and within the card tolerances
  (blue 122,170,220 vs iOS 116,167,219; orange 211,164,85 vs 209,162,79). No inner band: the earlier "bar darkens 4-6 levels inside its rim" reading averaged in columns that sat inside the selected pill; on bar-only columns iOS and ours both read 32 flat over black (Step 0), so `+barshade` is dropped. docs/1 `calm` replay with this branch: 0 of 1934 frames differ from main.

## 18 November 2026 - #191 lens preset and #193 frame at any time, Skia and .NET ports (Claude)

- `feat/191-193-skia` (PR #221): #191, `drawLens` / `addLens` take `{lighting: true}` for the Compose clear-lens preset (rim, 1.5 % tint,
  contact shadow), on by default (owner retired opt-in, 16 Nov), `lighting: false` is the byte-identical bare lens. Rim over grey 128 +64 / +22, black +42 / +15, white 0. Values read from
  `GlassStyle.clearLens`, no Kotlin fixture (Kotlin untouched). .NET `DrawLens(..., GlassLensOptions)`.
- #193: `bakeNavigation` / `navigationTrack` / `drawNavigation`, one shared navigation driver for the scene and the bake; bake equals the
  live scene, stateless frames byte-identical in any order. .NET `NavigationBaker` / `NavigationTrack`. Skia 59 tests, npm 28, React Native 3,
  .NET 18 checks pass. Evidence `review/atlas/skia-lens-and-bake-2026-11-18`. Waits for #217 (shaders) before merging main and re-vendoring.

## 17 November 2026 - #201 colour transfer (Claude)

- `feat/201-colour`: over colour the tone applies to the Rec. 709 luma and the chroma keeps a measured per-channel gain
  (fitted on the private 125-point cube, converted from Display P3 to sRGB and clipped). Model: cube 0.99 / 0.83 rms (max 7.1 / 5.3),
  held-out colours 1.5 / 1.0. Render (toolbar, Tint 50): cube 1.05 / 0.85 (max 7.1 / 4.8), colour-pair stripes at most 1.7 / 1.5,
  grey lab 1.43 / 1.42 unchanged. One shared gain reached 9.5 (10.1 rendered) on dark magenta, so the gains are per channel.
- `GlassLabModelTest`: 27 cube points within 2 levels of the model (all within 1) and the lab-weight derivation. Every port sets
  `uChromaGain`, `uChromaSlope`, `uChromaWeight` on every call (Skia, npm canvas, React Native, Qt, Unity, .NET, Flutter).
- Merged main after #210 (merge 2f4518e9: main plus the two #201 commits; generated shaders and vendored copies regenerated).
  The container shader carries the panel's block, bow on the luma included. `GlassContainerMaterialTest` over six saturated
  pages: container within 2 levels of a lone piece (fails by 12-102 levels without the block, up to 21 without its bow).
- Final head: cube 1.05 / 0.85 rms (max 7.1 / 4.8), colour-pair stripes 1.66 / 1.53, grey lab 1.43 / 1.42; docs/1 replay
  0 of 1934 frames differ from main after #210. Dark-to-light morph midpoint: 20 of 24 channels below both ends (a dip toward
  the grey tone, stated in the CHANGELOG), no overshoot. Sample fixture `ColourTransferActivity`; desktop renders in
  `review/atlas/colour-transfer-2026-11-17`. Pixel 7 (Android 17, 18 November, portrait): the pill interiors over the nine flat bands match the desktop render with a max channel difference of 0 levels in all 18 cells (main's render: up to 70 dark / 102 light); rim and edges not compared.
- Final, after merging main with #212 (4efbc163, selector fixture and vendored copies regenerated): library suite 520 tests,
  0 failures (27 skipped, opt-in renders); material3 suite and `checkKotlinAbi` pass; docs/1 replay 0 of 1934 frames differ
  from main after #212; cube 1.05 / 0.85 (max 7.1 / 4.8), stripes 1.66 / 1.53, grey lab 1.43 / 1.42, unchanged. Ports: Skia 48,
  npm 28, Qt 6, .NET 16 checks pass; generator and vendor checks pass. Review: the desktop renders are opt-in
  (`-Patlas.colourTransfer=true`); the evidence README reproduces the before render in a fresh worktree.

## 16 November 2026 - #200 measured three-term material (Claude)

- `feat/200-material-model`: the along-axis filter (FINDINGS 22) is replaced by `lin = B + k (D - B) + c |D - B|`, wide kernel 15.5 dp,
  dark tone bow via `GlassStyle.toneCurve`, `detailLift`, four-tap 1/3 dp detail kernel picked by the host when `0 < blurRadius <= 1/3 dp`,
  wide-kernel pad 1.5 sigma, authored Tint blend (#208). Private lab gate 1.43 / 1.42 levels rms on 89 stills (main 24.2 / 15.2; gate 3.0),
  re-scored on the final commit 9730618e with the same result. `GlassLabModelTest` 222 checks. Named residual: 6 px stripes 6.9 / 4.5.
- Suite at 8155507a: 506 library tests, one failure (`GlassPhoneMaterialReferenceTest`, dark V3 bar), fixed by keeping the tab bar on the
  earlier toolbar fit (`GlassStyle.toolbarEarlier`, until #203); material3 suite clean.
- Ports: skia, npm canvas engine, React Native, Qt, Unity, .NET checked; Flutter Dart not compiled; npm HTML/CSS engine and `ports/web` not ported.
- Pixel 7 (main 0e2f7a63 against 8155507a, six rounds): ghost scroll light 1112 vs 1100 frames in 12 s, dark 1098 vs 1099; calibration animate p90
  31.8 vs 30.0 ms. Evidence: `review/atlas/material-model-2026-11-16`.
- Merged as #210 (8b303111). Late changes: merged glass (`GlassEffectContainer`) now draws the three-term material too; the detail kernel and the legibility term fade as the larger of the fine share and `|detailLift|` goes from 0.10 to 0.02 instead of switching off at one tint (worst adjacent whole-tint step 1.80 levels rms; main had 18.4 at Tint 92 to 93); remaining container parity is #211; #190 and #200 closed by #210.
- Pixel 7 on the final commit 344fcf52 (three alternating rounds against main): calibration p90 33.33 vs 33.75 ms, GPU p50 14.59
  vs 15.50; tab bar without accessory p50 15.19 vs 15.28, p90 18.74 vs 19.03; every difference inside the round spread.

## 9 November 2026 — narrow-band field build (Claude, from the Argon trial)

- #81 follow-up: `perf/81-narrow-band-edt` replaces #180's bounded transform with a packed one-pass narrow-band transform
  (from a supervised Gemini 4 Argon trial on a sealed clone at 13ec13b, reviewed and ported by Claude). Desktop JVM, paired
  against #180: 2.1-2.35x faster, 78-82% less allocation, byte-identical (identity suite, #180's 59 cases, new 1020 px
  limit test); full suite 496/0. Port fixes: a failed Skia mask read returns no field (the trial substituted a blank mask),
  `encodedReach` is the single range source again. Open: Android has no byte-identity test and no device timing; re-time
  on the Pixel when it is back. Evidence: `review/atlas/pathfield-narrow-band-2026-11-09`.
- Argon trial verdict (8-9 Nov): video judgement no (Antigravity feeds it 1 fps thumbnails; it misattributed a known
  freeze); gated engineering yes, with review (the #104 trap handled correctly, the speedup reproduced, one silent
  fallback missed).

## 16 November 2026 - #101 item 88 follow-up (Claude)

- `feat/101-scoring-tools`: `measure_rim_fringe.py --content-core PX` scores page-edge colour split only at edges at least PX px
  inside the lens capsule. IMG_6756 vs `n6`: ours 5.60 / 5.27 px (still / moving, 50 / 40 edges), iOS 1.09 / 1.24 (16 / 19 edges, IQR
  0.46-4.9): a split persists away from the rim (not a subtraction from the whole-lens figure). Review fixes 17 Nov: capsule keeps
  unclipped bounds near the image edge, core edge count over frames with an estimate. New `tools/test_measure_rim_fringe.py` (5 tests, synthetic frames). Item 87 on
  IMG_7048 not done: no input script exists for it. Tooling only; evidence in `review/atlas/scoring-tools-2026-11-07`.

## 15 November 2026 - #78 PR 1: fewer glass programs (Claude)

- `perf/78-one-glass-program`: the path-field image and the placeholder field are declared premultiplied (alpha is always 255),
  so Skia links the glass programs once: heavy 5->3, total 49->46 on `/#material3`; 6->4 and 36->33 on Atlas Studio. docs/1
  replay 0 of 1934 frames differ; new `GlassPathFieldAlphaTypeTest`. Load time not re-measured (no quiet machine). Open: wide-input
  variant (PR 2). Evidence: `review/atlas/web-demo-one-program-2026-11-15`.

## 7 November 2026 — Pixel 7 session (Claude, Sonnet)

The owner connected a Pixel 7 for part of the day (unit B; the 2 November unit was unit A). Release builds of
old main `13ec13b` and current main `06a33aa`, throwaway #81 harness (not committed), captures local under `.local/pixel/`. Evidence and
raw outputs: `review/atlas/pixel7-checks-2026-11-07`.

| Issue | Result |
| :-- | :-- |
| #81 | Field build on the phone, old to current main, p50 / p90: 512x256 9.63 to 8.46 / 9.78 to 8.58 ms, 1080x300 23.95 to 19.85 / 24.40 to 20.15, 1080x720 56.12 to 35.74 / 59.65 to 37.48; field hashes identical. First build at 512x256 slower once per process (40-51 vs 31-36 ms). |
| #93 | Held lens width against depth on the phone matches the desktop blend .7 at depths 4-8 within 3 px; not the capsule. |
| #104 | Light held top rim 232 (2 Nov 229); clear to the lower rim (row 2290: 255); the shadow under the rim is darkest at the rim on phone and desktop alike (241) where iOS is 249-251 and darkens 12-20 px down: a shape gap, listed on the issue. |
| #100 / #86 | One first-frame deadline miss per tap, as on 2 Nov (12 of 12 taps; first frame total p50 / p90 37.2 / 49.2 ms against about 33 / 46); cold first tap median 62.3 against 53.0 ms; n = 3 to 12, different unit. |
| #66 | React Native: library only, blocked. Flutter example: the display kept presenting at 90 Hz while it scrolled (521 presents, gaps 11.1 / 11.2 / 11.3 ms; Flutter's own frame cadence is unmeasured). Compose tap scene: app frames p50 / p90 / p99 16 / 24.6 / 30-35 ms, 93-96% on time. Not like-for-like scenes. |
| #181 / #78 | Phone Chrome (156), incognito, the demo target read over DevTools: first visit ready at or before 19.05 s with the 6 s notice shown; a second, warm visit: loader 0.44 s, app started 2.85 s, ready 4.5 s, no notice; neither failed. The glass was not seen (incognito is black in captures). |

## 7 November 2026 — milestone 1.1.0 pass (Claude, Sonnet)

Order given by the owner: #81, #78, #101, #104, #70, #114 item 130; one worktree and PR each, no device this week. Two PRs
merged with evidence (#180, #182), one with a finding and a UI notice (#181), three issues got measurements and no code.

| Issue | Done |
| :-- | :-- |
| #81 (PR #180, merged `ee67e6a`) | The custom-path field's distance transform skips seed pixels and 16 px blocks farther than 1.5 band + 8 px from the outline. Byte-identical (59 cases against the upstream algorithm). Paired desktop JVM p50 against previous main: 512x256 9.98 to 8.42 ms, 1080x300 26.4 to 21.0, 1080x720 53.1 to 31.2. Full suite 491 tests, 0 failures; ABI unchanged. Device timing still open. review/atlas/pathfield-bounded-2026-11-07 |
| #78 (PR #181, merged `84a6704`) | The first visit is shader compilation, not the download: ready 11-17 s with the download done by 0.6 s; 49 programs, three ~40k-character glass programs = 85% of 10-13 s of linking; repeat visit 1.2 s. Loader notice after 6 s, `tools/measure_web_demo_shaders.mjs`. Real fix open (below). review/atlas/web-demo-shader-compile-2026-11-07 |
| #101 (PR #182, merged `dd9b886`) | Item 87 `tools/measure_light_hold.py` (current main, ours minus iOS, IMG_7049 hold128: held / dragged top band +6.5 / +5.0, shadow -6.2 / -6.3; the replay aligns at 35.7 s, not 36.0); item 88 `--content-split` (under the lens ours 3.7 px, iOS 0.6; not yet separated from the lens's rim); item 98 `render.sh` + `replay_meta.py`: replays record their script, the fringe scorer refuses a mismatch. review/atlas/scoring-tools-2026-11-07 |
| #104 | The light bar's bottom contour line is not missing on current main (row 637: 239 at x 300, 247 at x 690; iOS 247 at row 640). Remaining: 4-5 levels too dark at the top, ~2 px higher in the replay scene's bar geometry, one row against iOS's two. Posted; no change. |
| #70 | Ten 0 to 2 taps of docs/1: the lens ends agree at 163 ms; from 197 ms ours runs on ~8 px past iOS (edge x 899-900 against 889-892) to 230 ms. Cause: the tap spine's underdamped spring plus the elongation target. Not fixed: a wall on the leading end changes the pose dynamics and has to be mirrored in the Skia and .NET selectors. Posted; no prototype was built. Superseded 16 November: the wall was built (see the row below #176). |
| #114 item 130 | Pressed search button, IMG_6756 2.0-2.4 s: iOS grades TL 96 to BR 80, ours flat 96-98; pulled up (3.0 / 4.0 s) iOS is 19-21 levels darker than ours. Needs new press lighting in the material (opt-in, ports). Posted; no change. |

Review follow-up (CodeRabbit on the review-only PR #186, which diffs #180, #181 and #182): all 8 inline findings and 6 nitpicks were still valid and are fixed in one PR: replay_meta (with-block, a corrupt file now refuses instead of passing), render.sh (clears stale metadata, makes the directory, escapes JSON), measure_light_hold (no end line), measure_rim_fringe (counts only frames with an estimate, clips the lens, reports edge counts: the 0.00 away from the lens rests on 377-400 edges), the shader probe (failed loader, finally-close), the loader notice (the first text carries the long-wait hint; the 6 s notice says downloading until the app has started), the benchmark's bytes_p50 index (the allocation medians do not change; the README's +0.07% was right only for the largest panel: +0.21 / +0.08 / +0.08%), and one shared `encodedReach` in GlassPathField (fields byte-identical, 491 tests, 0 failures).

Gotchas met today: `/c/Program Files/Microsoft/jdk-21.0.12.101-hotspot` no longer exists (only 21.0.13.21), so the shared
`gw.sh` and `rrw.sh` fail with an invalid JAVA_HOME until their path is updated; PowerShell (`workspace.ps1`) eats `-I`, `-i` and `--info`,
use `--init-script` and read test output from `build/test-results` XML; a removed worktree can leave a plain directory behind that
resolves `git` to the primary checkout, as `repair-104` did; CodeRabbit does not review this repository (under 10 stars), its comment is
only a notice; the `web` CI job can run out its 10 minutes in `npx playwright install --with-deps` (rerun it).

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
| #109 | 18 November (`fix/202-rim`): item 115 fixed on the desktop (two-lobe rim, 8.7 -> 2.5 levels rms; desktop GPU replay of ref/rest-keypad against IMG_6756 34.2 s). |
| #202 | 18 November (`fix/202-rim`): one-pixel box outline (iOS AA measured 1.00 px, Safari lab; Antigravity m202c port reproduced our five d0 values to the level); iOS 27 rim falloff re-centred 0.835 / -0.201 of the bevel and gated to styles with the outer contour (on the dark Calm bar it dimmed runs 98 -> 88); merged glass gains the resting glow (merged = lone on all five greys). Material 3 toolbar d 0..3: dark +67 +47 +28 +14 (iOS +66 +46 +31 +12), light grey 0 +67 (iOS +65), grey 128 +58 (iOS +58). |
| #122 | Closed: items done, not reproduced or outside the app (swipe-to-home). |
| #101 | Item 87 half done (light holds and rest are now scored; drags are not). |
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

# LiquidGlass / Atlas progress and recovery

Updated 2026-10-12. **Goal active: full 1:1 iOS parity is not established.**
Read this first after an interruption. Detailed history lives in the
[review](../review/ATLAS-STABILIZATION.md) and [verification ledger](../review/atlas/verification.json).

## Current state

**27 October tap travel speed and lens formation (#123, #120):** tap travel speed and transit lens formation brought to iOS 27 parity on branch `fix/123-tap-travel-and-lens`. Single-slot tap arrival time dropped from ~300 ms to 70–100 ms (settled ~110–125 ms; `centreOmega = 44f`, `tapSpineOmega = 36f`, `tapShortTripRate = 1f`). During transit, the moving selector forms a full glass lens (`formRiseOmega = 75f`, `formFromMovement = 1f`, peak formation >= 0.85, held profile >= 0.95, moving fringes 0.14) that subsides to a resting pill upon settling. Base preset `CalmIndependent` preserved for historical comparison gates. All JVM tests pass (including timing, optics, continuous replay, volume, and phase reference gates). Ports synchronized across Skia (46/46 passed), npm (27/27 passed), React Native, and .NET.
[Evidence](../review/atlas/tap-transit-2026-10-27/README.md).

**27 October video-model pass 5 verified (Argon sessions 17-30):** all 30 sessions in the Argon suite are now fully verified and recorded in audit sections U and V. Confirmed and filed: fast scrub optical bridge across the inter-control gap to the search button (#119, #107; Y=44-68 green streak, iOS pure black), settled dark-mode selection pill bottom rim chromatic fringes (#111), search button two-stage press onset (16.7 ms glyph dimming 255 -> 133-142 preceding 133-150 ms radial expansion), trailing-edge pinning (pinned at x=491 on left pull, y=357 on up pull) and single-frame unlit release flash (#125). Issue checklists updated via `gh issue`.

**26 October squircle lens (#93):** the held lens's outline blends .7 toward a superellipse n = 3 in the pose
shader and the CPU query (`uPoseE`; agreement test at 0, .5, 1); width profile against IMG_6756 35.5 s 27.5 →
7.1 px rms. Ports regenerated and set `uPoseE`. Pixel 7 not connected, device check pending.
[Evidence](../review/atlas/lens-squircle-2026-10-26/README.md).

**26 October refraction and fringes (#73 #77 #92 #94):** audit of 102 differences filed as #92-#104; then
the held lens: band 1.1, seamless held map (`heldSourceSmooth`), split proportional to the shift, spectral rim,
selector split 0.08/0.14 (ink 0.3), transit stretch (mirror 0.3, gain 0.15, corners 0.2, fold back on). Rim pull
+10.8 vs iOS +10.9 px (was -2.2); fringe energy 0.9-1.4x iOS on four recordings, LOLL8185 0.2-0.6x. Pixel 7
checked by screenshot. [Evidence](../review/atlas/fringe-refraction-2026-10-26/README.md).

**24 October #78 web demo preload (cloud session, merged 26 Oct):** `.wasm` downloads start with the
page where Wasm GC exists; Skia ready 0.34-0.35 s sooner on emulated 4G, same unthrottled; transfer and
failure states unchanged. Shader compile not measurable here (software GL); brotli is the owner's call.
[Record](../review/atlas/web-demo-load-2026-10-24/README.md).

**24 October #81 off-composition field (cloud session, merged 26 Oct):** size-only rebuilds of
custom-path fields run on `Dispatchers.Default` with the previous field kept until published; the
first field and outline/origin changes stay synchronous. 7 new tests; `FieldAllocationBenchmarkTest`
pixels identical; full suite 437/410 passed/27 skips/0 failures. No device run, no ABI run locally
(no Android SDK). [Record](../review/atlas/pathfield-off-composition-2026-10-24/README.md).

**24 October #73 rim fringe score (measurement only):** new scorer
`tools/measure_rim_fringe.py` (private twin `.local/sxs/fringe.py`) counts off-ink chromatic pixels in the bar per
frame, iOS (HDR10 decoded) against the replay of the same inferred input, with page/badge hues excluded, a
4:2:0 codec control and a threshold sweep. All five recordings: iOS fringed in 22-90 % of frames, ours in 0-3 %;
peak E per touch ours/iOS 0.00-0.03; iOS grows 5-30x with speed, peaks at lift, fades +110-120 ms. docs/1, docs/2
re-rendered at `dc79d5b` (pixel-identical to p20); the other three use p20 (the JVM ran out of commit memory while
other builds ran). No optic changed. Record: `review/atlas/rim-fringe-score-2026-10-24/README.md`.

**24 October takeover of open PRs and issues:** #83, #84, #85, #86 merged (the maintainer rebased
#84-#86, corrected #84's test counts, made #85 "Part of #78" and kept that row open, and fixed #86's
pad floor so a fuse's neck margin is never held: `GlassPadContractTest.aFuseMarginIsNeverHeld`).
Dependabot #87/#88 merged after checking the Gradle checksum and action SHAs. #89 (slider RTL) fixed:
two RTL tests red before, green after, material3 22/22,
[evidence](../review/atlas/material3-slider-rtl-2026-10-24/README.md). #81: EDT without per-neighbour
closures; `FieldAllocationBenchmarkTest` pixels identical to the baseline, p50 ratio to the unchanged
baseline 0.84-0.85 after vs 0.93-1.05 before (512x256, 1080x300, 1080x720; desktop JVM, n=25 each).

**20 October web demo first load (#78, PR #85):** a loader replaces the black first load (shown in
0.05-0.2 s instead of 7.6 s unthrottled / 30 s on slow 4G, headless Chrome, cold caches); Compose mounts
in `#app`; no-Wasm-GC, failed-download/startup-error and lost-context states show on the page. Download
(4.46 MB gzip, 3.28 MB of it skiko.wasm) and first-visit shader compilation are unchanged, so the time to a
usable app is unchanged. Chromium only. [Evidence](../review/atlas/web-demo-load-2026-10-20/README.md).

**20 October first tap after install (#71):** traced on a Pixel 7: the selector's pad followed its
deforming body, so its layers were reallocated mid-tap and the first new size compiled a 265-286 ms GPU
pipeline for the glass shader. `GlassPadFloor` holds the largest pad; the first tap's slowest frame is
67-91 ms (was 326-352), cold start unchanged. The library baseline profile is removed (no measurable gain).
[Evidence](../review/atlas/first-tap-fix-2026-10-20/README.md).

**20 October Material 3 polish (#79, PR #84):** slider and range-slider tracks span the thumb's whole
travel; they stopped half a thumb short of each end (19 dp, derived from the authored 38 dp thumb;
`GlassSliderTrackTest` measured 19 px at density 1 before the fix, red before and green after). The
showcase's mini player and wide-window hero are fixed (authored layout values). Regression pass: material3
suite 20 of 20, ABI unchanged. Every component on the page, overlays included, inspected on desktop, a
Pixel 7 and in the browser. [Evidence](../review/atlas/material3-polish-2026-10-20/README.md).

**20 October CodeRabbit follow-up to `1654e90`:** removed the second rounding of `recordPad`;
the field now preserves the shader's fractional origin. Red regression: expected layer width 145,
actual 146 at scale 0.75. Green focused run: 21 tests/probes, zero failures/errors/skips in 41s.
Scales 1/0.75/0.6/0.5/0.25 match uncached reference fields exactly; within-grid style changes reuse
the field. Added inspected Skia field-texel evidence and documented the affected function contracts.
Full suite: 428 tests, 401 passed, 27 opt-in skips, zero failures/errors (28m45s). Android sample,
Wasm, ABI, strict MkDocs and all 139 repository links pass. No assertions or timeouts changed.

**20 October PR #83 review follow-up (`1654e90`, pad rounding superseded above):** capped retained storage at 256k pixels (~4.25 MiB);
key and build now use the same whole-pixel rounded size/pad. Added root-region replacement,
sub-pixel reuse/boundary and oversized/busy-pool regressions, explicit capability propagation
and direct coroutines dependency. All 22 focused tests/probes pass in 1m28s. Full renderer run:
427 tests, 400 passed, 27 opt-in skips, zero failures/errors (one worker, 27m04s). Android sample,
Wasm compilation, Kotlin ABI and strict docs/link checks pass.
Updated Java allocation reductions: 72.5% for a small pooled field, 30% for large temporary builds.
CPU medians are slower in this run. Docs now describe the implemented state and track #81's
bounded-resolution/off-composition follow-up separately.

**20 October initial external-report fixes (`c1d2b5a`, superseded pool cap):** adds reference-counted remembered view
leases (including abandonment), actual field-geometry keys, capability gating and bounded EDT
scratch reuse. Two original reproductions failed before the fix; focused regressions pass.
Paired large-field probe: about 72.5% less Java allocation after pool warmup, pixels unchanged in
the measured cases, no Android FPS claim. Android sample, Wasm and ABI checks pass. Full-suite
verification recorded 393 passes, 27 opt-in skips and three coroutine timeouts under four renderer
workers. All three pass on an unchanged-source single-worker rerun, along with the packaged
benchmark and inspected cache-field plot. The initial full invocation remains recorded as failed.
Evidence: `review/atlas/compose-cache-field-2026-10-20/README.md`.

**13 October documentation/pause checkpoint:** README and the documentation now provide a
current visual/evidence index, native.NET guide, updated platform/performance/limit statements,
Atlas diagnostic commands and changelog. Future changes must update documentation and inspected
visuals in the same checkpoint. Strict site/link checks and desktop/narrow rendered previews pass;
all ten b46207d runtime checks are green, including native Windows control capture. The owner
requested a pause once these docs are published. NEXT-SESSION records the exact resume point.

**13October native control backdrop:** the new WinForms adapter and executable example capture
real Panel/Label/TextBox/CheckBox content for the production painter. Native glyph updates,
identity/refraction, resize, thread ownership and failed-capture retention pass. Known unsupported
RichTextBox/ActiveX fail explicitly; custom control/Z-order limits remain. See the
[native-control packet](../review/atlas/dotnet-controls-2026-10-13/README.md). Alltenaf333fa checks
pass; currentadapterhosted verification followspublication. This closes a concrete host path,
not arbitrary-stack support. Return next to the original Video1 shape/optical mismatch.

**13October native.NET interaction:** reusable timestamped CalmInteraction plus optional
material-only painter feedback and real WinForms card input now pass144portable trajectory
states,107520outline points,12native check groups and9native phases. Labels/hit targets stay
anchored; release/recovery/reduced-motion pixel checks pass. See the
[native interaction packet](../review/atlas/dotnet-calm-2026-10-13/README.md). FullP1 remains open:
navigation-selector travel, arbitrary-widget capture and additional native hosts are missing.
Allten04d9016 hosted checks pass; this implementation's ownCI follows publication.

**Later13October resumed investigation:** allten required cea1913 checks pass; hosted XML has
344library passes27optional skips and3Atlas passes. The87ms first-input profile is inconclusive.
Another natural33-phase replay passes with zero external input/focus changes. Presentation trace
is unavailable because Windows denied ETW permission; no permission changes made. Renderer is
unchanged. See the [diagnostic evidence](../review/atlas/frame-cost-2026-10-13/README.md). Full A1
and selection reliability remain open; next independent implementation work is native.NET input.

**13October usage-limit handoff:** sample-only performance instrumentation is uncommitted;
production library remains cea1913. All local queues terminal. First natural replay failed
bottom-right selection; repeat passed33phases with536replay inputs and no external input/focus
loss. Failure cause remains unresolved. Repeat has87ms maximum input dispatch, requiring follow-up;
picture recording/submission are not presentation timing. Full handoff and backup paths are in
NEXT-SESSION.md. Exact-head hosted build38320819316 was still in progress at save time.

**13October long-tap checkpoint:** area+axial appearance and critical pigment recovery pass
all371library cases (344pass/27optional skips),3Atlas cases andAndroidassembly. All43NVIDIA
native phases inspected; rest/recovery match the preceding wide-input renderer exactly.
The original remaining-suite run had one V3gesture1minute timeout; same-source isolated retry
passed27.451s at the unchanged deadline. The failure/retry and exact case inventory are retained.
All local queues terminal. See the [long-tap proof](../review/atlas/long-tap-appearance-2026-10-12/README.md)
and NEXT-SESSION.md. Finite colour agreement is calibrated on allthree episodes, not independent
full-parity evidence. First-use redraw771ms, static wide-input cost and remaining TODOs stay open.
The preceding ebc12d3 revision passed allten hosted contexts; newer revisions need their own CI.

**12October verified recovery:**342library cases pass,27optional skips,3Atlas cases pass and
Android assembly succeeds; all43native phases/static inspected. The original run was interrupted;
330completed records were recovered,4focused cases reused and8required cases finished separately.
Exact369-case inventory and source hashes match. All queues terminal. Fullparity and the long-tap
opacity error remain open; controlled NVIDIA comparison found about3ms additional median submission cost.

**Latest handoff:** [NEXT-SESSION.md](NEXT-SESSION.md) contains the exact dirty-source state,
saved failures and resume commands; [TODO.md](TODO.md) preserves the complete delivery checklist.
The new JVM wide-input correction passes13 focused cases and removes the seam in all inspected
NVIDIA replays. The complete local test inventory and3Atlas cases now pass; all queues are
terminal. See the12October verified recovery above for exact totals and interruption provenance.
The long-tap optical mismatch remains open.

**Latest verified local short-tap checkpoint:** two consecutive adjacent-tap episodes expose a timing
error hidden by the previous single-frame shape gate. An authored0.75 adjacent-trip rate reduces
globally aligned centre RMS12.82/15.67px to2.55/2.54px, while long trips retain their previous
rate. Coupled shape rates/drives share the clock, and slower-tap settling now requires actual
contour velocity to be quiet. **333 library cases passed,27 optional skips,zero failures; both Atlas tests passed and Android
assembled.** The interrupted run supplied322 recovered passes; the exact unfinished cases passed
in a3m15s follow-up. The33-phase native replay and a separate10-phase adjacent-tap replay passed
and were inspected, along with the static studio. All local queues are terminal. This verifies a
checkpoint, not full iOS parity or owner acceptance. Read the
[short-tap evidence and failure history](../review/atlas/short-tap-timing-2026-10-10/README.md).
Previously completed full/native results below belong to the preceding runtime.

**Optical defect now measured:** the same tap's selector interior reaches50–52 RGB levels on
a51-level bar, while current shader probes give20–36 at the sampled formation strengths. The
visible Contacts icon is79–80px versus a69px rest; the central shader test disk remains69–71px
at those strengths and reaches78px at full strength. The [tap optical audit](../review/atlas/tap-optics-audit-2026-10-11/README.md)
records raw pixels, current shader output and limits. This establishes another remaining mismatch,
not an accepted appearance. The separate appearance candidate below addresses part of this mismatch; unknown hidden backdrop prevents
changing the earlier bar-lift calibration from these values alone.

**New local optical candidate:** a separate tap pigment/ink response improves the short sequence
while retaining held-band strength and whole-bar behavior.36focused checks plus actual79×79px
ink rendering pass; full local verification has338library passes/27optional skips and Android
assembly. Three split Atlas checks pass. The [candidate packet](../review/atlas/tap-optics-candidate-2026-10-11/README.md)
also preserves the independent long-tap failure: late opacity still differs by up to23.55 RGB
levels under nominal input. Native review also found an inherited vertical selector seam.
The new wide-input correction removes it in native replays; its complete local regression inventory now passes.
These changes form a development checkpoint; the long-tap counterexample prevents full optical acceptance.

**Earlier endpoint/material checkpoint, 10 October:** endpoint recovery follows the leading edge
while the body changes width, and the resting inset tint is limited to the actual bar shape.
The owner rejected the preceding dark-disc images; that visual sign-off remains withdrawn.
The corrected native images preserve the resting inset exactly and remove the dark exterior
caps on both backgrounds. A thin glass rim remains during recovery.

- [Material correction and rejected/current native images](../review/atlas/inset-material-2026-10-10/README.md).
- [Leading-edge motion calibration and remaining curvature error](../review/atlas/phone-edge-2026-10-09/README.md).
- [Consecutive source measurements in both directions](../review/atlas/phone-landing-sequence-2026-10-09/README.md).
- **329 library cases passed, 27 optional skips, zero remaining failures; both Atlas tests passed;
  Android assembled.** The full run initially failed one stale uniform inventory and an Android
  binding overload. Their targeted repair passed in 2m30s; unchanged renderer cases were reused.
- Native 21-phase replay passed selection/layout checks in 2m13s; all images inspected.
  Six focused material/coordinate checks and 20 portable Skia tests plus strict types passed.
  Native phase captures do not prove continuous timing or presented FPS. First-held redraw
  1647.7ms remains a diagnostic outlier, not an accepted performance result.
- No local verification process remains running. Sessions27266/50471 are terminal. Do not repeat
  these completed suites. Exact reports and source hashes are in the material packet/ledger.
- Endpoint/material correction **5a81393** passed its full hosted verification. Native integration
  **9545506** and font/notice correction **49c217f** are pushed. All ten required checks pass on
  **49c217f**, including all three CodeQL languages. CI build38s /
  Gradle17s, unchanged library and Atlas tests FROM-CACHE; source reports retained separately.
- [Expanded native replay](../review/atlas/all-gestures-2026-10-10/README.md):33 phases cover all eight
  app-window boundaries, held reversals and middle landing/recovery; selection/layout checks and
  both Atlas tests pass. All images inspected. Concurrent capture/tests prohibit performance claims.
- [Native .NET integration](../review/atlas/dotnet-2026-10-10/README.md):painter, owned/borrowed backdrop
  paths and runnable Windows Forms host. Ten native check groups pass; four JVM profiles match
  exactly. Host builds and app-owned drag/resize captures pass. Both Windows/Linux CI pass on49c217f;
  both artifacts inspected. Linux's initially blank labels are fixed by a font provider and
  guarded by a visible-text check. CanvasKit NOTICE drift is repaired and its check passes.
- Canonical checkout: `D:/Work/AndroidStudioProjects/SideProjects/kmp/liquidglass`.
- Branch: `codex/atlas-stabilization`; [draft PR #6](https://github.com/shayann07/liquidglass/pull/6).
- Previous baseline **e597b59** has all ten required checks passing. Hosted verification for the
  new pushed short-tap checkpoint **44f01de** failed CI38125880804 only on the combined Atlas test's
  six-minute timeout; its333library cases pass. Docs38125880909 and CodeQL38125880910 pass. The
  local test split retains all coverage and passed; hosted confirmation awaits the next revision.
- Commit/push/final merge authorized; no releases, tags or blanket PR6 review bypass.

The improved width/edge trajectory does not establish complete optical parity. Right/left width
RMS is2.31/2.39px and centre RMS1.08/1.28px; the visible right arc RMS is2.40px. Partial-cap radius
still recovers too early, with maximum errors12.59/11.58px. Original input timing, other gesture
classes, presented-frame performance and additional native integration paths remain open.
Historical checkpoint totals and rejected experiments are retained in the verification ledger,
review packets and live research log rather than repeated here.

## New primary motion recordings

The owner supplied `docs/1.MP4` (tap-only) and `docs/2.MP4` (hold, early/held throws, extremes and
soft/hard landings). Both hashes and metadata are verified. Raw files stay local and are excluded
from Git/MkDocs. **Read the [live research log](../research/analysis/MOTION-2026-10-08.md) next.**
Every decoding step, uncertainty, measured episode and model change is to be recorded there as it
happens. These labelled recordings supersede speculative gesture classification in older captures.

## Latest findings

**New recordings:** [failing baseline packet](../review/atlas/new-motion-2026-10-08/README.md) saved.
Native RGB probes give long-tap396x159 and short-tap329x204 inside186px outer-bar geometry.
The unchanged controller misses paired shape even across authored40..240ms touch alternatives.
Tap-only is the owner's class, not a known finger duration. Full contour/timing fit remains open;
The new local candidate springs projected area and derives radius from its actual spine, allowing
shorter trips to become rounder while longer trips flatten. Its three Phone pairs now pass the
declared spatial gates, alongside older five-slot midpoint/recoil gates. These are authored
spatial calibrations, not measured Apple rates. Read the live log's final entries for all failures
and the current validation state. Exact3180cec all seven hosted checks passed; library/Atlas
FROM-CACHE of verified0e5c1d6, build53s. That is the research baseline, not the new implementation.

**Diagnostics:** forced redraw re-entered the Compose playback coroutine, causing duplicate input
and a failed selection assertion. Static and motion diagnostics now use the plain Swing dispatcher
with capture/pointer guards. The earlier122.8ms timing is provisional, not a proven renderer defect.
Corrected snapshot/control/static runs all passed. Readback perturbs timing; neither submission
durations nor phase screenshots establish presented FPS or native input latency.
[Correction, rejected trace and inspected images](../review/ATLAS-STABILIZATION.md#native-diagnostic-correction-isolate-redraw-from-playback).

**Held motion:** current model reaches original326×174 and314×142 paired shapes. Tap allocation is
independent; all481 resting-tap samples retain the prior curve. Ordinary hold and selector off-axis
ownership are unchanged. Additional IMG6727/6729 shape pairs pass the existing6px gate without
retuning; IMG6728 width is unresolved because an icon contaminates the edge. These are spatial
checks, not recovery of one original trajectory or full contour.
[Additional original audit](../review/ATLAS-STABILIZATION.md#additional-held-shapes-audit-the-frozen-model).

**Release provenance:** fresh exact-PTS LOLL8185 crops still contain a refracting Calls lens
where the inherited E7 record labels trailing rest. Its314/367ms release attribution is withdrawn;
the historical spring's source comment is corrected, without changing its value.
[Original evidence and rejected assumption](../review/ATLAS-STABILIZATION.md#release-attribution-the-assumed-rest-still-contains-a-lens).

## Requirements still open

| ID | Requested outcome | Verified work / remaining gap |
| --- | --- | --- |
| M1 | Distance-dependent tap, hold and throw | Adjacent-tap timing improves across two episodes; endpoint width/edge recovery and inset tint corrected. Repeated short-tap width still misses by up to20.64px under nominal input. Full contour/optical timing across all gestures remains open. |
| M2 | Whole-bar squeeze, subtle corner extremes | Shared bounded transform and all eight native window-boundary snapshots; fixed layout/hit targets. Exact iOS envelope/optical behavior across directions remains incomplete. |
| M3 | Calm generic controls | Existing card limits, accessibility and gesture ownership verified. Preserve them through further changes. |
| O1 | Continuous glass without a split rim | New JVM wide-input candidate removes native selector seam and passes a fail-first deferred-layer regression. Local verification complete; full Apple optics and Android endpoint precision remain unproven. |
| A1 | Atlas UI and credible performance | Redesigned studio, native phase captures and stable input checks. Controlled wide-input comparison adds about3ms median submission; presented-frame performance, owner acceptance and physical-device verification remain. |
| P1 | Easy integration across UI stacks | Compose/CanvasKit scenes plus native .NET painter and runnable WinForms host. More native hosts, .NET motion and arbitrary-widget capture remain incomplete. |
| D1 | Open-source documentation | README, usage, research and evidence maintained; keep statements tied to the actual verified commit. |
| C1 | Free CI, licensing and protection | Apache-2.0/NOTICE, CodeQL, Dependabot and ten protected checks configured, including both .NET platforms and C#. Final review/merge remains after implementation acceptance. |

## Resume in this order

1. Read `NEXT-SESSION.md`, `TODO.md`, `WORKSPACE.md`, this file, `git status` and `.local/active-goal-checkpoint.txt`.
2. Inspect **existing live handles first**. Full library baseline and native diagnostic sessions
   58306/55336/50321 are finished. Observation timeout does not mean a job stopped; never duplicate it.
3. Exact0e5c1d6 hosted build37822979856 is finished and all required checks passed; reports inspected.
   Reuse its evidence. Inspect the latest checkpoint for the next pushed revision and live run.
4. Next M1 action: follow the final next-action section of the live log. Both new videos are
   indexed; first tap counterexamples and unchanged production baselines are saved. Do not resume the old T04 timing fit ahead of these labelled inputs.
   For older material, select a clean continuous original contour sequence with native timestamps,
   verify its edge track and compare production output. JGEY2190n176–182 is **not an isolated tap**;
   inherited rim/glyph tracks are neither reliable release contours nor finger trajectories.
   LOLL8185CFR1944–1988 is now also rejected as calibrated isolated release: its assumed rest
   retains a visible lens. Find a true resting endpoint before fitting a release time.
   Additional stills do not justify fitting timing. Reuse the current traces; do not rerun full
   tests for unchanged geometry or documentation. If a proposed motion change is unsupported,
   record the rejected hypothesis and proceed to another concrete M1/O1/P1 gap.
5. At each completed change save the exact revision, test result, evidence, failed attempts and
   next action in the review/ledger and local checkpoint. Keep this overview short; history stays there.

Work alone using the private wrapper, terminal commands and app-owned captures: **no subagents,
computer-use tools or Vitals work**. No physical device is available; later use requires the shared
lease. Do not publish private transcripts, credentials, raw desktop grabs or unrelated windows.
Passing regression tests does not complete the whole goal.
