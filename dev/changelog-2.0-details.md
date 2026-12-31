# Changes in 2.0.0, in detail

The working notes behind the 2.0.0 entry of the [changelog](../CHANGELOG.md): what changed, by date, with the measurements and
every default that looks different from 1.0.0. Written as the work went, so later entries can replace earlier ones.

What you get since 1.0.0. Coming from 1.0.0: [Migrating to 2.0](../docs/migrating-to-2.md).

- Regular glass follows newly measured iOS 27 material: grey, colour, rim, outline and an overhead default light.
- The Calm tab bar's taps, held lens, search-button join and light appearance are closer to the iOS recordings.
- New: search mode, menu and sheet materials, `glassScrollEdge`, `GlassToolbarGroup` and a Control Center tile.
- New: `LiquidGlassView`, for Android screens built from Views.
- Interactive glass presses and pulls like iOS 27's search button. `GlassInteraction.Calm` keeps the older response.
- Accessibility: platform motion, transparency and contrast settings, keyboard focus, large text and haptics.
- Android: glass lowers its own resolution on a device that misses frames.
- Fixed: the selector on Android 12 and older, the first-tap stall, and glass left on screen when unplaced.
- The default look changed in many places. The table lists every entry that says so.
- 25 names of old glass are no longer public ([what to write instead](../docs/migrating-to-2.md#names-that-are-gone)); nothing else public was removed since 1.0.0.

Added on the evening of 31 December, after the pull request was opened:

- **Added:** `Modifier.opensMenu(enabled, onOpen)` in the Material 3 module. Held 0.3 s (authored), the button's menu opens under the finger; see `docs/api-reference.md`.
- **Added:** dots under a stepped `Slider` and `RangeSlider` (measured in the dark, authored in the light); an `inactiveTickColor` of the app's own colours them.
- **Changed (1 January):** Android keeps the page and resting glass while a lens or panel travels (`glassKeepsPieces`), lifts in one draw (`GlassLift.android.kt`), lowers only what moves (`GlassAdaptiveScale.pageMoves`), and goes below 0.5625 only under 30 frames a second.
- **Fixed before release:** a bar's button and title over an open drawer (`GlassRegion.themedOrder`), the scroll edge's blur on the desktop and the web, glass over a whole `Scaffold` under its top bar, the menu's light while it scrolls, and the title's gap.

### The last changes (31 December)

- Default look changed: `DropdownMenu` covers its anchor (top at the anchor's top plus `offset.y`, default 4 dp); it opened below it.
- Default look changed: both menu styles have `chromaGain` 0.9 (dark) and 0.82 (light), measured on iOS 27.4; they had none.
- Changed: a finger slides over `DropdownMenu` items; no press ripple on them.
- Default changed: the slider's bubble wait is 0.001 s (30 ms before; 0 would read as unset). First seen at 48 ms in the test clock (80). Scroll veto, stopless tracks: 3 dp, 64 ms (authored).
- Default changed: `Calm()` bar height 62 dp (64), pill 54, held lens 72.
- Fixed: page glass under a top app bar in a `Scaffold` keeps .25 (dark) or .17 (light) of its strength and is blurred (sigma 4.7 and 4 dp), measured on iOS 27.4; before Android 12 it fades out over 16 dp (authored).
- Fixed: ink on glass with no blur and no pill takes the colour of the typical place where neither reaches 4.5:1 on both ends.
- Test expectations: `GlassKnobTest.aSlidersBubbleComesAtOnce` <= 100 ms -> <= 70 ms; `GlassCalmNumbersTest` Calm height 64 -> 62 dp; `GlassMaterialComponentsTest` menu top 344 -> 304, no room below: bottom <= 661 -> 688; `GlassMenuFramesTest` dark menu over magenta: under half the page's -> 226 +-6 (old premise kept on a colourless menu).

### A pull leans, as on iOS 27 (28 December)

Glass that answers touch (`Glass.interactive()`: buttons, chips, the search button, small cards) floated away under a long
pull. That was iOS 26's Phone search button. iOS 27.3's stays at its place, leans toward the finger and stretches.

- Measured on an iPhone, finger known, seven held pulls. A 62 pt button pulled 50 / 100 / 153 / 300 pt moves 1 / 3 / 5 / 12 pt;
  at 300 pt it is 87 pt long and 69 pt wide, from 78 pressed. Ours: 1.1 / 3.0 / 5.1 / 11.4 pt, 86 by 70.
- The same finger through a desktop replay: the button's upper and lower edges are on average 1.5 px off iOS's over the whole 300 pt pull,
  0.6 px while the finger moves. A constant delay is fitted and not judged.
- `GlassInteraction.Pullable` and `Fluid`: `pullFollow` 0.2 -> 0.047 with a soft start (half the rate at 60 dp),
  `pullElongation` 0.124 -> 0.0348. The press and the release are unchanged. The web, CanvasKit and .NET copies are the same.
- Cards, measured on an iOS 27.3 menu (250 x 228 pt, five directions): pulled 265 pt up it is 6.4 pt taller, 239 pt to the right 5.7 pt
  wider. Ours: 6.5 and 5.7, with a soft start of 110 dp; the opposite edge stays. Glass of 160 dp and more was held to 2 dp before.
- The `Calm()` tab bar's held lens keeps swinging for about 0.2 s after a throw, on top of the landing; a new touch takes it over as it
  stands. Against iOS (video2's two wall throws, inferred fingers) the lens's width is 2.1 and 2.6 px rms off, 4.5 at most; while the
  swing was handed to the landing it was 5.1 and 3.2, 13.6 at most. The trailing edge of four flicks (docs/2) is 5.1 to 7.3 px off.
- Fixed, Compose: glass follows a finger that keeps moving. In a desktop replay with a touch in every frame, a pulled button or card
  stood still until the finger stopped, and then jumped.
- Fixed, desktop with OpenGL (Linux; Windows only when OpenGL or ANGLE is chosen, not with its default Direct3D; not macOS): Skiko 0.150 times
  a frame that it draws at once (`renderImmediately`) by the time since the app started and the others by `System.nanoTime` ([SKIKO-1250](https://youtrack.jetbrains.com/issue/SKIKO-1250)). Seen in the motion
  capture on Linux, which forces frames (a resize does that only with Direct3D, whose frames all have one clock): a spring of Compose's is infinite at a time before its start, and the app stopped with "Cannot round
  NaN value". The library's springs, its own frame loops and its waits now stay in their place for that frame. An animation that begins on such
  a frame ends at once if it is one of Compose's. A shift that is not finite still stops the app where the lens is placed, on purpose: it is a
  fault, not a place. The ports take one clock from the host and refuse or ignore a time that goes back; nothing to change there.
- Authored: the blend between 80 and 160 dp, and leaving out the 6.7 pt an iOS menu travels when it is pulled away from the button it
  came out of. Not measured: pulls longer than 300 pt.

### The tab bar's grey (29 December, #203)

- `GlassTabBarStyle.Calm()`'s bar is the measured in-app material (`GlassStyle.toolbar`) in both appearances. The earlier fit was scored over black and pale
  pages, where both read the same. One still of the App Store on an iPhone 13 against a desktop render over the same colours, mean difference a channel over the
  bar (red / green / blue): dark 13 / 9 / 13, was 26 / 13 / 30; light 7 / 7 / 8, was 10 / 4 / 20. The project owner chose it from pictures beside iOS 27
  ([evidence](https://github.com/shayann07/liquidglass/blob/main/review/atlas/tab-bar-grey-2026-12-29/README.md)).
  - Default look changed: `Calm()` tab bars over colour, which now lets more of the page's colour through. No way to turn it off.

### Segmented buttons and tab rows as on iOS 27 (29 December)

Found by the project owner on an iPhone: a held segment did not behave like iOS's.

- Measured on the iPhone's own Settings in a dark theme, one control, finger known: a flat track, (61, 61, 65) over a card of (44, 44, 45), and a solid thumb,
  (113, 113, 120), with 2 pt round it, 45 pt high in all; drawn here as (118, 118, 128) at .24 and (235, 235, 245) at .30, which give those colours (worked out). Held, the thumb becomes a clear lens 25 pt wider and 17 pt higher that follows the finger; 72 pt past the end it
  goes 9 pt further. A finger on another segment dims that label to about half, and the thumb comes when the finger lifts. Every label is white.
- Not measured: the light colours (Apple's published ones), where the give past the end stops (12 dp, authored), the springs of the thumb's way.
- On a glass panel (a card, dialog or sheet) the track is that flat fill, on a page it stays a glass capsule.
  - Default look changed: `SegmentedButton` in a single-choice row, `Tab` and `LeadingIconTab` in rows that do not scroll: the thumb and its lens, and the selected
    label in `onSurface` like the others (was `primary`). `activeContentColor` or `selectedContentColor` sets another.

### Frost reaches equally far on every platform (28 December, #262)

- `backdropSigma` is baked into the picture of the page that the glass samples. On the desktop and the web, and in merged glass (`LiquidGlassContainer`) on
  every platform, it was chained ahead of the material instead. There it blurred the quarter-size wide copy with the same radius too, which reached four
  times as far.
- Test: a frosted container blurs the page as far as a lone piece does.
  - Default look changed: sheets, dialogs, search and every style with a frost and a wide kernel (the menu has none and is unchanged), on the desktop and the web; merged frosted glass everywhere.

### Flutter: the wide tone without repeated shapes (28 December)

- The tone under Flutter's glass is 24 taps turned per pixel instead of 13 fixed ones, so what lies behind no longer shows several times over.
  - Default look changed: fine grain in place of faint copies, on a phone at full resolution
    ([captures](../review/atlas/flutter-2026-12-28/README.md)). No way to keep the old look.

### A tapped tab, against iOS 27 (28 December)

- The tapped icon grows to 81 px from 69 and back, as iOS's does (80). It stood at 71: its growth went through a spring that was given a
  new target in every frame, and so never got under way. Every `Calm()` bar, all icons.
- The icon melts into the bubble's top edge in its own colour and is clear of it after about 290 ms (iOS 27.4: some 260). Before, five red and
  green lines stayed some 100 ms longer.
  - Default look changed: taps in `Calm()` and `CalmClear()` bars.

### A press on the selected tab (27 December, #247)

- The lens begins 45 ms after the touch instead of 110, and the bar swells sooner. A short tap raises a lens too, at .8 of a hold's strength,
  which stays until 225 ms after the touch. A press cancelled before the lens begins raises none; cancelled after that, the lens falls back from
  where it is.
  - Default look changed: presses and taps on the selected tab of `Calm()` and `CalmClear()` bars. Scored against five iOS 27.4 takes: the bar is
    half swollen 78 to 107 ms after the touch there (ours was at 162 to 170), the lens half as bright at 78 to 103 (ours at 125); a 61 ms tap has
    a lens of .75 to .8 of a hold's brightness from about 0.1 to 0.27 s. The phone's clock lies on the touch log to about 15 ms. No way to keep
    the old look.

### Less work under a travelling bubble, on the web (28 December)

- Glass at rest and the page are kept as pictures while a tab bar's bubble travels, renewed at least every 100 ms. On an iPhone 13 in Safari
  a dragged bubble takes about 20 ms a picture instead of 34 (means of single readings 17.5 to 23.6). At rest nothing changes. The desktop
  and Android draw as before.
- The bubble itself is drawn at half its resolution while it travels, and sharp again when it stands.
  - Default look changed: a travelling bubble on the web is softer. Scored against the same drag at full resolution (test
    `onlyATravellingLensIsSofter`): the same pixels before the touch and after it stops; in motion the mean brightness differs by 0.7 of 255,
    single pixels on hard edges by up to 118. No way to keep the old look.

### The selected tab's label, and a desktop crash (29 December)

- Fixed: over mid tones in a dark theme the selected tab, segment and tab-row label read 3.5:1. The bar and its selection now decide for themselves
  between black and white (`GlassInkRaise` leads the lens under a finger over to the bar's).
  - Default look changed: the selected label over mid tones on the dark `Calm()` bar: black before, white now. The others over some of them (a mid blue): white before, black now.
    Greys and accents may move by a shade in both themes, because each is judged on what it lies on. The selection keeps the bar's side unless the other one is 1.15 times better.
- Fixed: a crash in Skia on the desktop while the page behind glass is read (`GlassPageProbe.skiko.kt`).

### Readable text under an open sheet, on the desktop and the web (28 December)

- Fixed: when a sheet, dialog, menu or search opened over glass, the probe behind readable text drew glass shaders on the CPU. That stopped the
  web demo for minutes and Safari on an iPhone for good. The colour of the glass below is now worked out, once for each piece
  ([evidence](../review/atlas/iphone-freeze-2026-12-28/README.md)).
- Glass on a part of the page that turned `LocalGlassAdaptiveForeground` off is taken into account as well when something over it asks.
  - Default look changed: text and icons on a sheet, dialog, menu or the open search, on the desktop and the web only. Scored against the colour that
    drawing the glass gives: black and white text is the same, 9 of 144 colours compared differ, by at most 1.17 to 1. Android is unchanged.

### Atlas Studio shows the planets (25 December)

- The sample screen on the desktop, Android and the web is new: a planet that fills the window under a glass magnifier, with a
  Type and a Lines scene, dark and light themes, and layouts for small windows, phones and large text ([guide](../docs/atlas-studio.md)).
  The tab bar keeps its style, size and place. The library itself is unchanged.

### Light `Calm()` tab bar, closer to iOS (26 December)

Scored on desktop software replays against two iOS 27 recordings; not looked at on a phone ([evidence](https://github.com/shayann07/liquidglass/blob/main/review/atlas/light-rows-2026-12-26/README.md)).

- The held lens has a thin dark line outside the glass, all the way round except at its top and bottom, instead of a line inside its ends.
- Past the bar's edge the held lens shows a faint grey with a rainbow in it and smears the page's lines, as iOS's does. Its rim is neutral;
  it was faintly yellow.
- The join to the search button stays open under a held lens and closes after the finger lifts. It used to open for three frames only then.
- On the last tab the lens stands 1.3 dp nearer to the bar.
- At rest the bar mirrors the page's text along its lower edge.
- The resting pill, light and dark, blurs the bar under it, as iOS's does: seven samples a pixel instead of five.
- Every glass with a light or dark outer contour: the line is a little thinner and darker, with the same total darkness. The Control Center
  tile's is unchanged.
  - Default look changed: light `Calm()` and `CalmClear(dark = false)`, the resting pill of dark `Calm()` too, and slightly the outer contour of every style that has one. No way to
    keep the old look.

### The demo apps open on planets (25 December)

- The Material 3 showcase is a new app: one planet per page under glass, with moons, saved planets, search and settings. It replaces the
  album screen on Android, the desktop and the web, is built only from `liquidglass-material3` and follows the system's theme.
- It is the first screen of the Android sample and of the web demo. Atlas Studio is at `#atlas` there; `#material3` still opens this app.

### Glass on Android 12 and older (25 December, #65)

Without shaders the library draws a plain surface in the glass's place. Found on a Huawei with Android 9
([before and after](https://github.com/shayann07/liquidglass/blob/main/review/atlas/android-stand-in-2026-12-25/README.md)):

- Fixed: light glass faded to dark grey, because every style stood on a near-black surface. It is now one light or dark surface, as the
  material and the theme are, and text made for that appearance reads at 4.5:1 or better anywhere on it.
- Fixed: a selected tab's or segment's label was washed out by the selector painted over it. The selector now lies under the labels.
- Fixed: a held `Switch` knob turned black; it stays white. `Glass.Lens` is a clear film instead of a dark disc.
- Fixed: every shape is drawn as itself. A path was drawn as its box, and unequal corners as four of the first one.
- Fixed: the pieces of a `GlassEffectContainer` were not drawn at all, `GlassStyle.coverSheet()` hid the sheet, and a tinted button faded
  toward black at its bottom.
- Reduce Transparency, Increase Contrast and a tab bar's `materialize` now act on this surface too.
- `GlassStyle.fallbackSurface` is `Color.Unspecified` by default and then derived; it was `Color(0xF2141416)`. A colour an app sets is
  painted as before. Nothing changes where shaders run, except glass without a `LiquidGlassTheme`, which draws the same surface.
  - Default look changed: glass on Android 12 and older, and glass without a theme.

### Increase Contrast keeps text readable (25 December)

- Fixed: with Increase Contrast on, glass turned black or white pixel by pixel from the page behind it, so black text could end up on black
  glass and white on white, in blotches over a mixed page. Android 14's contrast setting switches this on by itself, at any level above
  standard. 1.0.0 has the same fault when `increaseContrast` is passed. Glass now takes one tone for the whole element: light under
  `LiquidGlassTheme(dark = false)`, dark under `dark = true`, with a contrasting border
  ([evidence](https://github.com/shayann07/liquidglass/blob/main/review/atlas/increase-contrast-2026-12-25/README.md), [Accessibility](../docs/accessibility.md)).
  - Default look changed: glass under Increase Contrast only, as above; without the setting no pixel changes. No way to keep the old look.
- Tinted glass keeps its tint, opaque, and lenses (a switch's knob, a magnifier, the tab bar's selector) stay lenses with a border.
- `GlassEffectContainer` now follows Increase Contrast; it ignored it.
- `GlassGallery` is drawn under a dark theme, to match its white labels.
- Sample: the Phone scene's theme follows its palette, not the system, so its light search button stays light on a dark phone.

### Four faults seen on a Pixel 7 (26 December)

- Fixed: Android's Remove animations, switched while the app was open, was ignored until a restart. Glass now follows it at once, and the
  web's reduced motion, reduced transparency and contrast settings too. The desktop still reads none.
- Fixed: a rotation closed the tab bar's open search. `rememberGlassSearchState` now survives it; the text is your field's to keep.
- Fixed: a dialog, sheet, menu or card showed a line inside the glass where its straight edge met its round corner
  ([evidence](https://github.com/shayann07/liquidglass/blob/main/review/atlas/dialog-corner-seam-2026-12-26/README.md)). The corner's lens now fades out over one corner radius instead of a fifth of one. The length is authored.
  - Default look changed: glass on the measured map whose corners are not a full half circle, within one radius of each corner. Capsules,
    circles, the tab bars and the corner itself are unchanged.
- Fixed: a dialog's quiet text and its buttons were hard to read on light glass over dark or strongly coloured content (2.4:1 for the buttons over
  a pink cover). The quiet text now reads 4.5:1 on panels over dark content, light and dark; the buttons, and a snackbar's action, reach 3:1 over
  that cover and keep the accent's hue ([details](../docs/accessibility.md#coloured-text-on-glass)).
  - Default look changed: `onSurfaceVariant` text on Material 3 glass panels is darker in a light scheme and paler in a dark one; Material's purple on
    a light panel's action goes from #6750A4 to #56428A. Tabs, segments, chips and glass buttons are unchanged. Pass `contentColor` for the old one.
- Sample app only: the Phone scene's search field was behind the keyboard in landscape. The bar was placed from the top of a scene taller than the room left. Its typed text
  now survives a rotation too.
- No public API change. The JavaScript, .NET, Flutter, Unity and Qt ports have the corner too.

### Sheets see their scrim, and page glass stays under them (26 December)

- Fixed: glass in a `GlassOverlay` (`ModalBottomSheet`, dialogs, menus, search) showed the bare page. It now shows what it lies on: the
  scrim, glass on the page, and a sheet under a menu. Text on a dark sheet over a bright page gains contrast by it.
  - Default look changed: dialogs, sheets and menus with a scrim or over glass take their colour from that. Pass `scrimColor` for another
    scrim. Glass on the page is unchanged.
- Fixed: a card composed in the same frame as a sheet, or later (a pager's or a lazy list's), was drawn over the sheet. A `GlassOverlay` now
  always lies over the glass of the page.
- No public API change ([evidence](https://github.com/shayann07/liquidglass/blob/main/review/atlas/overlay-sees-under-2026-12-26/README.md)).

### Faster glass on Android, most of all on weak GPUs (26 December, #250, #100)

- Faster: on a Pixel 7 a tab bar gesture's first frame is 3 to 4 ms shorter and the GPU does an estimated 18 to 31 % less work. On a budget tablet
  (Mali-G57) a drag of the bar's lens takes 21 % less time a frame at full resolution. A Galaxy S24+ shows no gain in taps, drags or holds. **Measured** ([evidence](https://github.com/shayann07/liquidglass/blob/main/review/atlas/tab-bar-gpu-2026-12-26/README.md)).
- A bar beside a search button, and that button, draw with a program of their own on Android, generated from the same shader without the parts
  they never use. Desktop and web keep theirs, so no page links one more. All glass skips work whose result was multiplied by zero.
- Pixels unchanged: equal bytes on the desktop CPU backend, two levels at most in single pixels on three devices. No public API change.
- Fixed: the hidden draw that compiles the full program at the start could paint a second pane of glass for one frame, and did nothing for a bar at the screen's
  edge. It is now four transparent pixels, drawn once the panel is in view. On the Galaxy the first start after an install takes 1.68 to 1.75 s, was 1.66 to 1.72, and the first tap's slowest frame
  0.19 to 0.20 s, was 0.20 to 0.22.
- Still open: most of the taps on a Pixel 7 miss their first frame, and the tablet is not smooth.

### Light accent buttons, small targets and large tab labels (26 December)

- Fixed: white text on a light theme's filled glass button read 3.2:1 over a pale page. The accent is stronger there.
  - Default look changed: `GlassMaterialDefaults.prominent` and glass tinted with a component's container colour carry 0.9 of the colour in a
    light scheme (0.62 before). Dark schemes are unchanged. Use `GlassMaterialDefaults.regular.tint(color.copy(alpha = .62f))` for the old one.
- Fixed: a segmented control is 40 dp high and took no touch outside itself. A finger up to 4 dp over or under it now reaches it, on a
  glass sheet too. What is drawn is unchanged.
- Fixed: at a font scale of 2 a tab's label was cut ("Plane"). A Material tab's or segment's label now grows only as far as its tab has room, never
  below its normal size. Above a scale of 1.5, holding a tab still shows it enlarged.

### A control on a glass sheet lies on the sheet (26 December)

- Fixed: a segmented control, a button or a `GlassEffectContainer` inside a glass sheet or dialog bent the sharp page behind the sheet at its
  rim, a ragged dark streak in light appearance. It now bends the sheet's own frosted picture.
  - Default look changed: glass inside the glass of a `GlassOverlay` (`ModalBottomSheet`, dialogs, menus) takes its colour from that glass
    over the page, not from the bare page. Glass on the page is unchanged. No public API change
    ([evidence](https://github.com/shayann07/liquidglass/blob/main/review/atlas/glass-on-sheet-2026-12-26/README.md)).

### Glass arrives with its page (26 December)

- Fixed: glass new to a screen, such as a card after a tab change, was missing from its first frame. It is now drawn on it, and so are a
  new tab bar and a new `GlassEffectContainer`.
- Fixed: after a theme change, glass in a lazy list or a `BoxWithConstraints` kept its old look for one frame over the new page.
- No public API change ([evidence](https://github.com/shayann07/liquidglass/blob/main/review/atlas/same-frame-glass-2026-12-26/README.md)).

### Pressed glass stays on top (25 December)

- Fixed: a button pulled over a neighbour composed after it went under that neighbour and was cut off flat. Pressed glass is now drawn
  over the glass that follows it until its release has settled. What lies on it at rest stays on it, and dialogs, sheets and menus
  opened later stay above it ([evidence](https://github.com/shayann07/liquidglass/blob/main/review/atlas/pressed-glass-on-top-2026-12-25/README.md)).
- Fixed: light glass drawn away from its place, by a press or a pull, carried a ring of the page it was laid out on, such as pink pixels round
  a button pulled over a dark card. Its contour now darkens what is under it.
  - Default look changed: the outer contour of light glass while it is pressed, pulled or springing back, over coloured pages. At rest
    and on white it is unchanged, and so is dark glass. No public API change.
- Both seen fixed on a Pixel 7, light and dark.
- Fixed: the letters of a wide button or chip were drawn 1.5 to 1.6 times taller at their normal width in a long pull. The body still
  stretches; its content now moves with it and keeps its proportions. Round buttons are unchanged, and the response blends from round to
  2:1. **Authored**: iOS was only recorded pulling a round button. Seen on a Pixel 7,
  light and dark: "Shuffle" pulled 640 px is 110 x 26 px, was 110 x 45, and 111 x 28 at rest.
  - Default look changed: the content of wide interactive glass while it is pressed or pulled. No public API change.
- Known: inside a dialog, a sheet or a `GlassEffectContainer`, a pulled button is still drawn in layout order.

### The search button beside the tab bar, at rest and during a hold (26 December)

- Fixed: after several holds in a row the resting glass kept a lowered resolution (#250), which drew its dark outline up to 3.5 times
  as heavy (desktop, 0.25 of full resolution), with a broken second line round the search button. The outline now keeps its width in screen
  pixels at every resolution, and 600 ms after the last frame the resting glass is drawn once more at the theme's own `renderScale`.
- Fixed: a held tab bar lens painted over the search button beside it, up to an invisible edge: a second dark rim, dark dashes at its top
  and bottom, and a cut in the icon. Each glass now leaves the other's part to it, except where the two join.
- Changed: the adaptive resolution (#250) answers a GPU that falls behind about a third of a second into a movement, where it
  needed seconds and a rest. On a Pixel 7 the first tab change after a start went from 82-98 ms a frame to 26-37 (median). It judges the GPU time of each frame against a 60 Hz frame instead of Android's deadline, which moves with the
  backlog, keeps what it learned for the life of the process, and climbs only after 5 s of drawing without a late frame, never on
  time at rest ([rule](../docs/performance.md#letting-the-theme-lower-it-by-itself)). Glass that keeps up is drawn as before.
- A step of the adaptive resolution no longer composes anything again; it only draws. No public API change
  ([evidence](https://github.com/shayann07/liquidglass/blob/main/review/atlas/lowered-scale-rim-2026-12-26/README.md)).

### Right-to-left layouts put glass in its place (26 December)

- Fixed, since 1.0.0: in a right-to-left layout every `glassEffect` element on the page that did not fill its width was drawn to the right
  of its place, mostly off the screen, while touches still landed on its place. Bars with shared-width tabs, containers, dialogs and
  sheets were right already.
- Fixed, since 1.0.0: the same mistake in the Material 3 `DropdownMenu` and `TooltipBox`, and in the selector of a bar with fixed slots
  (`GlassTabBarStyle.slotWidth`). A menu now starts at its anchor's right edge there, as Material's does, and its `offset` runs from it.
  - Default look changed: glass elements, menus, tooltips and fixed-slot bars in right-to-left layouts only. No public API change.
- Rendered on the desktop test host ([evidence](https://github.com/shayann07/liquidglass/blob/main/review/atlas/right-to-left-2026-12-26/README.md)); not yet seen on a phone.

### The held tab bar lens: its shape, its edges and letting go (26 December, #247)

The shaders are in every port, the motion in the Skia, npm, React Native and .NET selectors ([figures and limits](https://github.com/shayann07/liquidglass/blob/main/review/atlas/held-lens-2026-12-26/README.md)).

- The held `Calm()` lens keeps its shape while the finger drags it. It used to flatten to about three quarters of the bar at speed; iOS's
  stays 344-368 px wide and at least the bar's height. After a stroke its height dips and rises once, as iOS's does.
- Let go in motion on a middle tab it lands as on an end tab, and thrown at an end it passes its place by 39-41 px (was 42-43, iOS 31-38;
  read again on 27 December at the lens's middle rows: iOS 44-47, and 35-41 after a flick from far, ours 39).
- Let go far from an end tab, the held `Calm()` lens is carried there at its held width and closes once it arrives, as iOS's does. It closed from the lift on.
  Four quick flicks are now 1-7 px rms from iOS's trailing edge (were 9-16, mostly the replay's finger); iOS's own differ by 7. The canvas and .NET ports have it too.
- A finger that leaves the bar draws it up about a third as soon as before: 3 px at a 360 px pull, as on an iPhone (was 10). The bubble stays centred.
- Let go over a middle tab the lens is inside the bar within 0.1 s, as iOS's is. It stood up to 9 px outside for about 0.3 s, with stripes there.
- In a drag of two to three tabs a second the lens keeps iOS's length, 359 px against 361, light and dark (was 343).
- The dark lens: the dark crescents along the bar's edge curl up at their ends instead of stopping in straight cuts, red and blue reach its
  far end, and its ink turns green along the rim at the upper right and the lower left.
- The dark lens over a coloured or mid-bright page brightens it by 16 to 29 % (iOS 12 to 23 % over a blue card) and keeps its red. It was
  half as bright again on every channel, and earlier solid white. Dark pages and white pages are as before.
  - Default look changed: `GlassTabBarStyle.Calm()` while held, dragged and let go; both appearances except the last two items.

### The tab bar's tap, again against iOS (25 December, #247)

- A tapped `Calm()` bubble draws the icon it reaches out to its rim, with blue and green fringes, as iOS's does; an earlier change had
  dropped it. Over 21 taps of one recording the icon's top is 3 px from iOS's (was 16-17) and lets go within one frame of it. The label's
  own stretch into the bottom rim stays weaker, because iOS's bubble hangs lower there and ours is kept centred. The web, React
  Native and .NET selectors carry it too.
- The dark bar glows round a tapping finger: 52-54 of 255 near it against 42-44 at the far end (iOS 54 and 42-43). Compose only.
- The held dark lens's rim turns from yellow at the outline to red three pixels in, as iOS's does; it was one yellow.
- The held `Calm()` lens keeps one width between two tabs ([evidence](https://github.com/shayann07/liquidglass/blob/main/review/atlas/flick-landing-2026-12-25/README.md)). It used to widen over both when the finger slowed there: the part standing over
  the bar went to 280-288 px where iOS's stays at 199-207 (two recordings). The web, React Native and .NET selectors follow.
- A lens flicked onto a tab lands with its icon and label drawn out to its rims, as iOS's does; one let go while still does not. The web,
  React Native and .NET selectors and baked navigation tracks carry it.
- The held dark lens's rim is brighter at the lower left and the upper right, as iOS's is in five holds; it was even all round.
- Page text no longer runs straight through the dark `Calm()` bar's bottom edge: in the last ten pixels and round the ends the bar shows
  the text from further inside, upside down and soft, as iOS's does ([evidence](https://github.com/shayann07/liquidglass/blob/main/review/atlas/iphone-parity-2026-12-25/README.md)). `CalmClear()`'s dark bar does the same; light
  bars and the older presets are unchanged. The ports' shaders have it too.
- A `Calm()` lens let go slowly near the bar's end settles with hardly a bounce, as iOS's does (its trailing edge ran 55 px past, iOS 10);
  a hard throw lands about 40 px past it from any distance, and at iOS's pace. The Skia, npm, React Native and .NET selectors have it too.
- A `Calm()` lens thrown at the bar's end is squashed there and springs back, and turns into the dark pill in about 0.27 s, as iOS's does (0.25;
  it took 0.35). Before, the lens's outline stayed at full height round a smaller dark patch. The Skia, npm, React Native and .NET selectors have it too.
- A held `Calm()` lens has a slightly bowed top and bottom, where they were straight for longer than iOS's, and is 8 px wider: 347, iOS's 349.
  The Skia, npm, React Native and .NET selectors have it too.
- A held dark lens shows warm and cool fringes along its rim as the hold starts, and keeps fainter ones while it is still. They showed only
  while it moved. The Skia, npm, React Native and .NET selectors have it too.
- Baked navigation tracks (version 3, never in a release) have one more column, the rim's fringe. Tracks of versions 1 and 2 still load; bake a
  version 3 track made from an unreleased build again.

### Changing a theme setting keeps the glass on screen (25 December, #250)

- Fixed: when `LiquidGlassTheme` changed its render scale, dark mode, transparency or contrast, every glass element left the screen for one
  frame, and bars were then laid out from a height of 0 for about two more. Adaptive resolution, new since 1.0.0 and on by default, did
  this by itself: on a Pixel 7, three times in ten seconds of tab taps. Now none in three runs
  ([evidence](https://github.com/shayann07/liquidglass/blob/main/review/atlas/theme-step-keeps-glass-2026-12-25/README.md)).

### Default look changes since 1.0.0

One row per "Default look changed" line below, newest first, as listed there. Ten further entries say "none".
"Before" is what the entry compares with, which can be a state between 1.0.0 and 2.0.0. A dash: the entry names none.

| What changed | Before | Now | Keep the old look |
| :-- | :-- | :-- | :-- |
| Segmented buttons and tab rows | the tab bar's tinted lens; selected label in the accent colour | iOS's solid thumb, a clear lens while held; one label colour | `activeContentColor` or `selectedContentColor` for the label |
| `Calm()` tab bars over colour | a grey nearer the page's lightness than its colour | more of the page's colour comes through | none |
| Text and accents on a sheet, dialog, menu or open search, desktop and web | from a drawn copy of the glass below | worked out: black and white text same, some accents up to 1.17 to 1 apart | pass your own colours with `LocalGlassAdaptiveForeground provides false` |
| Held Calm lens: dragged, let go, bar pulled; dark crescents and rim colours (#247) | flattens at speed; straight cuts | keeps its shape; curled ends | — |
| Glass under Increase Contrast | black or white per pixel, from the page | one tone, the theme's side; tints kept | — |
| Dark Calm bar's last ten pixels and round ends (#247) | page text straight through | text from further inside, upside down, soft | — |
| Calm slow release, held lens's outline; dark hold's rim colours (#95, #238, #107) | big bounce; flat crown; grey rim | as measured | — |
| Glass elements, menus, tooltips and fixed-slot selectors in right-to-left layouts | drawn away from their place | in their place | — |
| Content of a wide button while pressed or pulled | stretched with the body | keeps its proportions | — |
| Quiet text and actions on Material 3 glass panels | the scheme's colours, 2.4:1 over pink art | 4.5:1 and 3:1, same hue | pass `contentColor` |
| Glass with corners short of a half circle, beside each corner | lens ends in 0.2 radius, a visible line | fades over one radius | — |
| Light glass's outer contour while pressed or pulled | the page at its resting place, less a share | what is under it, darkened by that share | — |
| Light Calm bar outline and join to the search button (#239) | line inside the edge, join 9.4 dp | iOS 27 contour outside the edge, join 6 dp | — |
| A press on the selected Calm tab (#247) | lens after 110 ms; none on a short tap | after 45 ms; a short tap raises one too | — |
| A travelling bubble on the web (#78) | full resolution | half, sharp again when it stands | — |
| Every Calm tab-bar tap (#247) | — | moves, stretches and lands as measured | — |
| Calm bars' round ends; dark Calm glow and held lens (#247) | — | ease as iOS's; new glow and rim | — |
| `Slider`, `RangeSlider` size | thumb 24 x 16 dp, track 4 dp | thumb 37 x 24 dp, track 6 dp | — |
| `Switch`, light scheme | on: primary; off: on-surface 0.16 | on (51, 200, 89), off (197, 197, 199) | pass `colors` |
| Dark type under a held dark Calm lens on light pages (#192) | reads darker | reads light grey, as iOS | — |
| A bar given a `searchState` | — | search mode as measured on 60 Hz takes | — |
| Resolution on a device that misses frames (#250) | full `renderScale` | steps down; softer rim | `LocalGlassAdaptiveQuality provides false` |
| All glass on Android 12 and older, or without a theme (#65) | fades to near-black | a light or dark surface | set `GlassStyle.fallbackSurface` to `Color(0xF2141416)` |
| `GlassTabBar` selector, Android 12 and older (#65) | capsule several times its size | the right size | — |
| Calm taps, held lens at the ends, pressed lean, light neck | — | as measured on the recordings | — |
| Held, dragged or thrown Calm lens; tapped selector's rim | — | ink drawn to the rim; earlier growth | — |
| Rim highlight of every glass | leans to the upper left | top and bottom | `GlassLight(-0.35f, -0.94f)` |
| Dark band outside the 2026 contour | 1.5 px; light rim 0.31 / 0.25 | 2.5 px, deeper; plus-darker light rim | — |
| Release of a held lens (#103) | held 35 ms, dropped in one frame | falls over about 0.15 s | — |
| Dark Calm held lens outline (#92) | 65/255 tone | 92/255, one pixel wider | — |
| Held lens top edge and navy band (#108) | edge sagged up to 6 px | level, iOS's band width | — |
| Rim rows and interiors of lab-material styles (#97) | — | detail kept through the rim band | — |
| Long Calm taps; 90 Hz screens (#70) | — | plateau ends sooner; same path as 60 Hz | — |
| Ports: release of a held lens | held, then dropped | as Compose's | — |
| Ports: Calm taps | — | swell more, recover pigment fuller | — |
| Pressed and held interactive glass (#114) | not graded | lit toward the light, +-0.038 | — |
| Interactive glass press and pull (#196) | Calm response | like the search button; 160 dp+ stretches like iOS 27's menu | `GlassInteraction.Calm` |
| Interactive glass with Reduce Motion | full response | no scale, no pull, half glow | — |
| `systemBackdrop()` (Control Center layer, #206) | 142 over black, 82 over white | 10 over black, 102 over white | — |
| Regular glass away from Tint 50 (#208) | dark Tint 0 over grey 128: 93; light 198 | 134; 182 | — |
| Outermost pixel of every glass shape (#202) | partly covered | fully covered | — |
| Rim of Material 3 and `Ios27` bars, 0-3 px in (#202) | full-bevel ramp | steeper, up to 18 levels darker | — |
| Resting merged glass, 4-12 px in (#202) | up to 10 levels darker than lone glass | the same as lone glass | — |
| Dark Calm bar caps and round glass in its style (#109) | button rim 8.7 levels rms from iOS | 2.5 levels rms; caps 5-10 brighter than iOS | — |
| Outer rim band on the measured map (#202) | constant 0.876 W | 1.41 to 0.91 W | — |
| Lighting of wide pills, aspect over 1.5 (#214) | lit from the dome field | lit from the true shape | — |
| Merged glass rim and legibility (#211) | parts missing | as lone glass, slightly changed | — |
| Dark `DropdownMenu` and `ModalBottomSheet` (#102, #204) | black reads 32, 9.9 dp; sheet was the card panel | 59, 8.17 dp; measured sheet | sheet: `glass = GlassMaterialDefaults.panel` |
| `Switch`, `Slider`, `RangeSlider` (#205; slider size changed again above) | switch 62 dp; slider track 6 dp | switch 63 dp; track 4 dp, thumb 24 x 16 dp | `colors` for colour |
| `DropdownMenu` material (#204; dark superseded by #102) | card-like panel | blurrier, more opaque | `DropdownMenu(glass = GlassMaterialDefaults.panel)` |
| Skia scene's held navigation lens (#193) | painter's default blend | the pose's superellipse blend | — |
| Free-standing lens in Skia, .NET, React Native (#191) | bare magnifier | rim, tint and shadow | pass lighting false |
| Dark `CalmClear()` over bright content (#203) | 30-45 levels too bright | the measured material | — |
| `Calm()` bars under a sideways or diagonal pull | right drag 167 px tall, diagonal 169 | 169, 172; no sideways stretch | — |
| Capsules on the measured map, at rest (#216) | lines hooked at the round end | content folds along straight edges | — |
| Regular glass over coloured content (#201) | dark over pure red: 185, 32, 32 | 255, 17, 15 | — |
| Dark Calm taps of two tabs or more (#70) | ink teardrops to about 178 ms | to about 212 ms | — |
| Regular glass material (#200) | detail filtered along the axis; grey 128 dark: 109 | three-term material; 134 | — |
| Calm taps on the first or last tab | about 10 px past the bar's end | stop at it | — |
| Calm taps across two tabs | 39 ms late | within 6 ms of iOS | — |
| Held lens beside a `yieldsToLens` accessory (#107) | left edge 585 px | 602 (iOS 605) | — |
| Light Calm held lens, rows below it (#104) | 7.18 levels rms | 3.43 | — |
| Light Calm held lens outline (#128) | 245 | 227 | — |
| Calm thrown lens on landing (#111) | 9.1 levels rms | 5.2; milky about 80 ms longer | — |
| Calm held lens caps while moving (#121) | 546 label px | 825 | — |
| Light `Calm()` bar, top 45 px (#128) | 245 | 240-241 | — |
| Light Calm shadow (#128) | halo; gap reads 251 | faint band; 255 | — |
| Calm thrown lens label (#94, #111) | 457 label px | 724 | — |
| Dark Calm bar rim at the caps (#109) | 8.4 levels rms | 3.1 | — |
| Platform accessibility settings (#115) | not followed | followed by default | pass explicit values |
| Calm tap selector formation (#120) | about .25 | about .74 | — |
| Calm bar press swell (#106) | a tap swells the bar | starts after 75 ms | — |
| Calm ink through a held lens (#105) | — | about 22 levels brighter | — |
| Haptics on Calm taps and tab changes (#116) | none | selection tick | provide your own `LocalHapticFeedback` |
| Calm still press and release (#106) | release 330 ms | about 75 ms; lens at 110 ms | — |
| Comb streaks in Calm tap transits (#124, #108) | green and black streaks | gone | — |
| Tab bar at font scale 1.5 and above (#145) | — | holding a tab magnifies it | — |
| Keyboard-focused tab (#117) | — | 2 dp blue focus ring | — |
| Calm tab under a mouse pointer (#117) | — | lifts 6% | — |
| Calm held lens size (#93) | height ratio 1.20 | 1.183 | — |
| Calm held lens in fast scrubbing (#119) | 102 px tall | at least about 139 px | — |
| Free buttons and search accessory (#125) | body tilted 20 degrees on a diagonal pull | press flash, upright oval | — |
| Calm held lens outline shape (#93; superseded: a capsule again) | capsule | squarer (superellipse blend) | — |
| `inApp` and `toolbar` caps and round buttons (#97) | legacy map | measured map | — |
| Dark Calm bar rim line (#96; superseded in part) | 70/66/55/44 | 98/88/65/45 | — |
| `DropdownMenu` corners (#102) | 24 dp | 34 dp | — |
| Calm held lens outline and glow (#92) | grey ring, glow 15 px deep | bright top and bottom, short glow | — |
| Calm held lens rim band (#73, #77) | 0.3 | 1.1, with colour fringes | — |
| `Slider`, `RangeSlider` in right-to-left layouts (#89) | fill from the left edge | fill from the thumb's side | — |
| `Slider`, `RangeSlider` track ends (#79) | short of the thumb's travel | under the whole travel | — |

### Changes

- Fixed on Android: a child of `LiquidGlassView` set to `INVISIBLE` stayed on the screen with its glass (#140, 25 December). Compose drops the redraw a view asks of its parent when it hides; each child now sits in a holder of its own that passes it on, so `child.parent` is that holder. Checked by a device test on a Pixel 7 (Android 17).
- Fixed: a held Material 3 `Switch` inside glass (a glass card, dialog, sheet or menu) showed the sharp page behind it through its knob, like a hole (25 December; seen fixed on a Pixel 7; [evidence](https://github.com/shayann07/liquidglass/blob/main/review/atlas/nested-glass-2026-12-25/README.md)). A `Glass.Lens` inside a `glassEffect` element now looks through that element: its glass and the content on it. Lenses that lie on no glass, and switches at rest, are pixel-identical. It follows that glass when it is switched on or off under the lens. Other glass in glass still samples the page. No public API change.
- Fixed on the web: the first press of a Material 3 `Switch` in the demo froze the page for 17.2 s and the second for another 6.4; now 0.6 s and nothing (#78, 25 December; **measured**, medians of six interleaved cold loads each, RTX 3050 laptop through Direct3D 11, machine busy; [evidence](https://github.com/shayann07/liquidglass/blob/main/review/atlas/web-switch-first-press-2026-12-25/README.md)). The browser was linking the glass material again: for the switch's lens, and for the card behind it. On desktop and web a clear lens now draws with a small program of its own, and the card reuses the one it has.
  - The held switch differs on 2 pixels by one level; at rest and after the presses no pixel differs. Desktop and web glass layers that would fill their texture exactly are one pixel larger, as on Android. Android draws as before. No public API change.
  - Atlas Studio links the small program while loading, 0.4-0.9 s more.
- Fixed on the web: one of the first presses of a segmented row froze the demo for 3.4-5.5 s in each of six cold loads (median 4.1); in six loads of the new build the longest stop was 0.09 s (#78, 26 December; **measured**, interleaved, RTX 3050 laptop through Direct3D 11, one or two other builds running; [evidence](https://github.com/shayann07/liquidglass/blob/main/review/atlas/web-segmented-first-press-2026-12-26/README.md)). The row is drawn again behind its selector, the drawn part changed width as the selector moved, and at 512 px the browser linked the glass material again. Desktop and web now record the whole row, up to 4,096 px. The page is not ready later.
- Fixed on desktop: a glass shader that failed to compile with "division by zero" in the console, for glass whose layer holds nothing where it is drawn (26 December; [evidence](https://github.com/shayann07/liquidglass/blob/main/review/atlas/glass-empty-input-2026-12-26/README.md)). In the planets app 126 errors in 1,200 frames, now none; no visible glass was missing there. The same small shader fails on Direct3D and OpenGL. No colour changes.
- Faster first visit on the web: the demo is ready in 17.1 s, was 27.9 (Atlas Studio), and 16.3 s, was 22.1 (`#material3`) (#78, 25 December; **measured**, medians of five interleaved cold loads each, RTX 3050 laptop through Direct3D 11, machine busy; [evidence](https://github.com/shayann07/liquidglass/blob/main/review/atlas/web-cold-load-2026-12-25/README.md)). Nearly all of that wait is the browser linking three large glass programs. On desktop and web, glass without a selector's body now draws with a program generated from the same shader without the body's code, which links in about half the time; the selector keeps the full one.
  - Pixels unchanged: equal bytes on the desktop CPU backend in 200 cases (at rest, pressed, forming, fused, linked, held, both accessibility modes, a sampled shape), and no differing pixel on the opening `#material3` screen on the GPU. Android's programs are untouched. No public API change.
  - Still open: on `#material3` an early press can link one more program (5-7 s, was 7-9). The first press of the `Switch` linked two (8-13 s, was 14-25) until the fix above.
- Fixed: the Material 3 `Switch` had no knob for one frame as it was pressed, on any surface (25 December; desktop test, five settings). The white knob now stays until the glass one is drawn. No public API change.
- React Native: glass that moves over an unchanged page blurs that page once, not on every frame (#66, 25 December; [evidence](https://github.com/shayann07/liquidglass/blob/main/review/atlas/react-native-frame-timing-2026-12-25/README.md)). **Measured** on a Pixel 7 with live glass over a page image three screens tall: about 20 positions a second before, 83-86 after, 83-84 without glass; a native list with glass over a snapshot keeps the 90 Hz. `recordGlass` no longer sets a source the painter already has. No API change.
- Fixed: the open search field had a hole in its glass, and a second circle showed beside the bar as it opened (#112, 25 December; [evidence](https://github.com/shayann07/liquidglass/blob/main/review/atlas/search-mode-2026-12-25/README.md)). A bar that leaves, or lets go of the button beside it, now takes back the neck it had published; an app that removes a bar and keeps its button had the same fault. Seen fixed on a Pixel 7, dark and light. No public API change.
- Fixed: once search was closed, the resting bar on a phone lacked its glass, or its selection and the search icon (#112, 25 December; [evidence](https://github.com/shayann07/liquidglass/blob/main/review/atlas/search-mode-2026-12-25/README.md)). The bar is now always drawn just below its own button, and its drawn copy follows every change of its parameters. On a Pixel 7 the bar after closing is the bar before opening, pixel for pixel, dark and light. No public API change.
- Faster on Android: a list of glass cards on a Pixel 7 takes 15.1 ms of GPU time a frame, was 25.2 (#100, 25 December; **measured**, 90 Hz, full resolution, two runs each; 11.2 against 13.6 ms at `renderScale` 0.7; [evidence](https://github.com/shayann07/liquidglass/blob/main/review/atlas/card-list-gpu-2026-12-25/README.md#the-resting-program)). Wide-kernel glass with no fuse and no accessory link (cards, panels, buttons, toolbars) draws with a second program generated from the same shader, with the switches for held lenses, bodies, fused neighbours, custom shapes, Reduce Transparency and Increase Contrast as constants; every other glass, and any of these states, keeps the full program. A press does not change program. Desktop and web are unchanged and keep one program.
  - No public API change. On the desktop CPU backend the two programs draw equal bytes: 78 cases, the 13 distinct materials among Regular, in-app and toolbar glass (light and dark at Tint 0, 50, 90 and 100; the toolbar's equal in-app glass) and menu and sheet (light and dark, default tint), each at rest, pressed and with formation, press white, materialize and flip moved, at scale 1 and 0.5. On the Pixel the card list and tab bars at rest are pixel-identical to the build before; the Material showcase differs on 714 pixels by one level. A full-resolution frame still misses 90 Hz (11.1 ms).
  - Known cost, once per install: with app data cleared, the first screen with a tab bar opened after a screen of resting glass only holds one frame for 516 and 507 ms, was 243 and 239 (**measured**, two runs each). The first resting panel warms the full program, which builds one of its two GPU pipelines; the other is still built when the bar first appears.
- Fixed on Android: the first tap on a tab bar after a cold start held one frame for about half a second (#71, 25 December; [evidence](https://github.com/shayann07/liquidglass/blob/main/review/atlas/first-tap-layer-grid-2026-12-25/README.md)). A pipeline was compiled in the middle of the tap whenever a glass layer's size was a multiple of 64 px; those layers are now one pixel larger. Slowest frame of the first tap on a Pixel 7, five cold starts: 520-545 ms before, 70-138 ms after. Pixel-identical at rest. No public API change.
- Fixed: glass stayed on the screen after its layout stopped placing it (25 December; [evidence](https://github.com/shayann07/liquidglass/blob/main/review/atlas/unplaced-glass-2026-12-25/README.md)). A list of glass cards opened with one card over the end of another until it was scrolled, because the window insets arrived after its first layout. The same went for a `GlassEffectContainer`, a piece inside one, and a container composed ahead of being shown, which was drawn at the top left. Six desktop tests; seen fixed on a Pixel 7. No public API change.
- Light `Calm()`'s bar has iOS's outline, and its join to the search button iOS's width (#239, #104, #103, #247; 25 December; scored on the desktop GPU replay, looked at on a Pixel 7; [evidence](https://github.com/shayann07/liquidglass/blob/main/review/atlas/light-outline-2026-12-25/README.md)):
  - The outline is iOS 27's light contour, just outside the glass: `outerContour` 0 -> -0.30, `outerContourFloor` 0 -> 0.13 (**measured** on iOS's navigation buttons), `edgeShadow` 0.12 -> 0, `capEdgeShadow` 2 -> 0. It replaces a line 1.5 px inside the edge that showed as a double line over coloured pages. First and second pixel outside the bar's end over white: iOS 178-180 / 215-219, ours 179 / 217 (was 255 / 255, with 173 inside). Over a coloured avatar: iOS takes 82 and 40 levels off the page, ours 76 and 38.
  - The join while the bar is pressed is 6 dp wide, was 9.4 (**fitted** on five frames of IMG_7049: 18.4-19.0 px). Its height at the left arm / throat / right arm: iOS 98.5 / 56.3 / 93.2 px, ours 98.3 / 58.2 / 93.1 (was 88.4 / 59.7 / 84.3). Its outline no longer breaks at the narrowest point. Released on the last tab it shows under the lens for three frames before it parts; before, a line was drawn across it.
  - Default look changed: the light bars of `Calm(dark = false)` and `CalmClear(dark = false)`, and what uses them (Material 3 `NavigationBar` and segmented buttons, search mode, `Glass.TabBar`) in light appearance. An app's own bar style with `specular` 0 gets the narrower join too. Dark looks are pixel-identical. No public API change.
- Calm taps move, stretch and land as iOS's do (#247, rows of #70, #94, #236; 25 December; scored on the desktop GPU replay, looked at on a Pixel 7; [evidence](https://github.com/shayann07/liquidglass/blob/main/review/atlas/tap-travel-2026-12-22/README.md)):
  - One clock for every trip. **Measured** (both ends of the bubble tracked on two recordings of a three-tab bar and one of a five-tab bar): iOS's trips of one, two and four tabs follow one near-critical curve, so the travel law's separate boosts for two-tab and longer trips are gone. Error of the two ends in flight / settling / landing, px rms: two tabs, quick press 43 / 16 / 21 -> 15 / 8 / 2; two tabs, 50 ms press 18 / 9 / 20 -> 14 / 6 / 3; one tab 6 / 13 / 10 -> 7 / 5 / 2 (iOS's own one-tab taps differ by 1-4 px in flight, one of six by 10); four tabs 67 / 30 / 29 -> 26 / 13 / 2 (four tabs with ours read one frame earlier; without that shift 78 / 5 / 3).
  - The trailing end recoils on landing: it runs on past its rest while the leading end stays, and comes back within 0.8 s. **Measured** depth 32 px (two tabs), 16 (one), 27 (four); ours 31, 13, 28 (was none). **Authored**, fitted to those curves: gain 1.9, from .81 of the trip, spring 7.4 rad/s at .9; the body's spine falls at 15 rad/s (was 12). **Authored**, not seen by any recording: the last 4 % of the recoil and 2 % of the spine's ring end at 4 and 3 times their rate, so the bar goes idle within a second.
  - A quick tap stays at the pill's height. **Measured** (three-tab bar, 186 px): a finger lifted within two frames leaves the bubble 157-164 px tall, the resting pill's 162; a press of 50 ms or more raises it to about 180-190. Ours was 188 for every press, with black bands at its top and bottom that iOS does not show; it is now 165 at 17 ms and 188 at 50 ms. **Authored**, fitted to presses of 17, 33 and 50 ms: the rise ramps over 10-45 ms. A selection made without a finger still rises fully.
  - A one-tab bubble stays as long after a quick tap as after a longer press: 337-340 px at every press length, on a 285 px pill (iOS 359 at 17 ms, **measured**). **Authored**, fitted: its mid-trip stretch gains up to .38 as the press gets shorter. It stays narrower than a two-tab one (352-357 px; iOS 374).
  - A four-tab bubble is 333-347 px at its widest (was 437; iOS 304), on a 251 px pill.
  - The bubble turns back into the dark pill sooner on trips of two tabs and more (from .82 of the trip, was .92). Five-tab bar, end of the clear phase against iOS's on five taps: +58 / +45 / -13 / -2 / +28 ms (was +137 / +122 / +15 / +19 / +107).
  - **Authored**, to keep the lens optics as they were on the slower trip, not from a recording: the speed that forms the lens counts 1.32 times (was 1.22; peak formation .705, .673 without it; one tab .40, was .36), and the formed lens's optics let go at transit .04 and formation .02 (was 1e-4 and 1e-3). A trip taken over in the middle of a landing eases on without a step.
  - Two test expectations moved, both readings of iOS: a two-tab bubble's place 133 ms into its trip .846 -> .788 of the way (an eye reading on one recording, replaced by an edge-tracked one on another), and the narrowest landing .948 -> .872 of the pill (iOS lands at 224 px on 251, less .02).
  - Not matched: iOS stretches the icons and label into the bubble's top and bottom rim in flight; ours stay clean there.
  - Default look changed: every `Calm` tab-bar tap. No public API change; every constant is internal. The Skia and .NET selectors carry the same law.
- The Calm bar's held lens and rim, scored against the owner's recordings (#247, rows of #230, #235, #238; 24 December; desktop GPU replay, not on a device; [evidence](https://github.com/shayann07/liquidglass/blob/main/review/atlas/held-lens-rim-2026-12-22/README.md)):
  - Fixed: while a held lens sat at the last tab the bar's far end was drawn speckled, its rim switched on and off pixel by pixel. The width of the join to the search button runs out to nothing there, and the mask that mutes the rim inside the join was a ramp over that width, so it amplified rounding noise. The ramp now starts 0.01 px up (0.015 k .. 0.10 k -> 0.015 k + 0.01 .. 0.10 k + 0.02).
  - The lit resting bar and its search button glow further in from the rim. **Measured** (IMG_6756 34.2 s, levels over the glass's 32 from 5 px in): iOS 10 9 7 6 5 4 4 3 2 2 2 1, ours 9 8 7 6 5 4 3 3 2 2 2 1 (was 8 6 5 4 3 2 2 1 1 1 1 0). Glow reach 1 -> 1.5 bevels, a fit.
  - The dark held lens's rim is a sharp glint on its flat top and bottom and a faint neutral line round its ends. **Measured** over black (IMG_6756 35.5 s, peak 0 / 10 / 20 / 30 / 40 / 50 degrees off the crown): iOS 85 / 49 / 38 / 31 / 22 / 17, ours 82 / 52 / 41 / 34 / 28 / 20 (was 93 / 87 / 81 / 71 / 58 / 49, yellowish). Line by facing f: f^2 -> 0.47 f^120 + 0.53 f^2.2 over the page, tone 1 -> 0.92 of the style's, both ramps 0.3 px narrower. **Authored**: the glint at 0.3 of itself against an end wall. The 57 noted in #238 is the crown of a lens squeezed against the wall; a free one reads about 85.
  - The coloured fans where the bar's edge enters the held lens are iOS's: red at the lens's upper left and lower right, blue at the other two corners, green outermost at all four, none along the straight runs. **Measured** (LOLL8185 21.82 s, the four corners): the fan shows the bar wherever `20 - 0.69 d` px exceeds the edge's depth (was `18 - 0.8 d`, red at every corner and along the runs), green wherever `18.5 - 0.95 d` does (was `8 - 0.5 d`), in two copies 0.3 and 0.2 strong, 2.4 px apart (was one at 0.6). The old figures came from the same frame, read as if red were alike all round. The main image of the edge no longer splits into green and red lines at the ends: red's split there x 0.1, blue's x 0.4 or 0.2 (**authored**). The lens's edge over the search button lost its red line; iOS's is blue, ours now nearly neutral.
  - The bar's straight edges ease into its round ends. **Measured** (IMG_6756 5.0 and 34.2 s, top edge at x = 120 / 130 / 140 / 150 / 160 / 170 / 180 px, the same at all four corners): iOS 459.7 / 456.8 / 455.1 / 453.8 / 453.2 / 452.7 / 452.4, ours 459.8 / 457.1 / 455.2 / 454.0 / 453.3 / 452.4 / 452.2 (was 459.3 / 455.6 / 453.4 / 452.3 / 452.2 / 452.2 / 452.2). iOS's light bar has the same curve (IMG_7049 26 and 31 s). The bright poles of the ends came down with it: 81 against iOS's 82-84 (was 91). Fit `capEase`; **authored**: that it scales with the radius.
  - Default look changed: the Calm bars' round ends, and the dark Calm bar's glow and held lens. No public API change; every constant is internal.
- Docs: two iOS 27 readings that close open questions, no code change (#207, #113, 22 December). **Measured**: iOS draws no scroll edge effect at the bottom under a floating search field (Settings: text stays 255 and as sharp as mid-page to the last row), so `GlassScrollEdges.Top`, the default, is the match and the bottom edge stays an authored extra ([guide](https://github.com/shayann07/liquidglass/blob/main/docs/guides/collapsing-bar.md)). Text on Control Center tiles is plain opaque white, not glass; insets are white at 0.10 and secondary glyphs brighten with the tile ([values](https://github.com/shayann07/liquidglass/blob/main/docs/api-reference.md)).
- Material 3 `Slider` and `RangeSlider` take the native slider's size (#205, #247, 22 December). **Measured** on two native iOS 27 sliders in Settings (stills, dark, at rest, identical): thumb 111 x 72 px, track 18 px, thumb flush with the track's ends, unfilled track (51, 51, 53) on a (28, 28, 30) card. The earlier numbers came from Safari's web slider. **Fitted**: the thumb's shadow (black 0.12, 8 dp, 1.3 dp down) and the unfilled track as white or black at 0.10 (Safari's light one reads 229). The held look is still Safari's: no recording shows a native slider held ([evidence](https://github.com/shayann07/liquidglass/blob/main/review/atlas/native-controls-2026-12-22/README.md)).
  - Default look changed: `Slider` and `RangeSlider`: thumb 24 x 16 -> 37 x 24 dp, track 4 -> 6 dp, unfilled track on-surface at 0.16 -> white (dark) or black (light) at 0.10, a wider and fainter thumb shadow. The fill stays the scheme's primary, as iOS fills in the app's tint (its default blue reads (1, 145, 253) dark, (0, 136, 255) light). No public API changes.
- Material 3 `Switch` uses iOS's track colours in a light scheme too (#205, #247, 22 December). **Measured** on Safari's switch on iOS 27, opaque over black and white: on (51, 200, 89), off (197, 197, 199). No native light switch is recorded; the pair is the light counterpart of the measured native dark one (system green, and the same 0.3 label grey over its ground), so it is taken as iOS's.
  - Default look changed: `Switch` in a light scheme: on track primary -> (51, 200, 89), off track on-surface at 0.16 -> (197, 197, 199). Pass `colors` to keep the theme's.
- Fixed before release: release builds crashed where a tab bar was shown (`VerifyError` in `GlassTabBarKt`, #249; seen on Android 9, 14 and 17). The bar's body was one very large method, and Android's dexer (D8, AGP 9.5.1) used one register in it both as a number and as a yes/no value, which Android refuses to load; the body is now split into small functions ([evidence](https://github.com/shayann07/liquidglass/blob/main/review/atlas/tab-bar-verify-error-2026-12-24/README.md)).
  - No change in look, motion or public API: a replay of taps, a hold, a drag past the bar's end, a flick and a tap retargeted in flight is pixel-identical before and after.
- Added: Liquid Glass for screens built from Views (#140, 22 December). `LiquidGlassView` is a `FrameLayout` whose children can be glass, marked in XML (`app:layout_liquidGlass="regular"`, with `layout_liquidGlassCornerRadius` and `layout_liquidGlassInteractive`) or from code with `View.glassBackground(glass, cornerRadiusDp)`. The glass refracts what the view draws below it: its other children and its background. Children keep their ids, clicks and layout parameters (gravity, margins, sizes). Android only; the Compose API and `commonMain` are unchanged. Run on a G-Tab C30 (Android 14) and a Pixel 7 (Android 17): eight device tests pass, for layout, clicks, add and remove, glass on and off, blur, scrolling, detach and reattach, and alpha ([evidence and limits](https://github.com/shayann07/liquidglass/blob/main/review/atlas/android-xml-views-2026-12-22/README.md)). Not run below Android 13, in a right-to-left layout or in CI. The Android artifact now carries resources (the XML attributes).
- Dark type under a held dark tab-bar lens on a light page reads as light as iOS's (#192). It was too dark, not too light: **Measured** (iOS recording `T192-dark`, iPhone 13 mini, iOS 27.3, black text on a white page; luma of the text strokes' darkest 2 %) iOS 185-190, this renderer 121-123 before and 189-190 after; 10th percentile of the same patches iOS 196-206, ours 136-145 before and 196-200 after. The internal dark-type pass goes from `114 + 0.65 x source` to `186 + 0.33 x source`; the offset is fitted to those readings, the slope is only bounded (authored).
  - Default look changed: `Calm()` and `CalmClear()` dark held lenses over light pages show dark type as light grey. Flat pages of 0, 231 and 255 read as before. Mid-tone pages also change and are not measured: the pass now begins to act on black ink at a brighter page average (by arithmetic, about 155 where it was about 120). No public API change.
  - Limits: the recorded iOS bar is the regular dark bar, not a clear one; black ink on white only (mid greys and colours not measured); desktop renderer only (no Android device, web or port). The ports do not carry this pass. The narrower patch the old fit used reads 213-214 on iOS and 196 here (was 134.5). Evidence: [before and after](https://github.com/shayann07/liquidglass/blob/main/review/atlas/lens-dark-type-2026-12-22/README.md).
- Measured (#66, 22 December): the Flutter example on a budget Mali-G57 tablet scrolled at 14-17 frames a second with its two glass surfaces and 58.5 without them ([evidence](https://github.com/shayann07/liquidglass/blob/main/review/atlas/flutter-frame-timing-2026-12-22/README.md)).
- Measured (#66, 25 December): the same Flutter example keeps the 90 Hz of a Pixel 7 with its two glass surfaces (89.5 frames a second; [evidence](https://github.com/shayann07/liquidglass/blob/main/review/atlas/flutter-frame-timing-2026-12-22/README.md)). Shader of 22 December; the current one is not timed.
- Search mode, second pass (#112, 22 December; desktop tests and renders, not yet on a device):
  - The press on the search button stays through the tap that opens search. The glass turned non-interactive the moment search was asked to open, so the release snapped: the drawn height went from 1.36 to 1.08 of the button's in one 16 ms frame. It now stays interactive until the field has arrived.
  - The collapsing bar carries the selected tab in the middle of its circle. The other tabs faded but kept their slots, so a first or last tab sat about 15 dp off centre.
  - The collapsed circle is announced as the selected tab, under its own name and role, and activating it goes back; the other tabs leave the accessibility tree while it lasts. Taps on it used to reach the tab under the finger.
  - Closing search takes focus off the field at once, so the keyboard does not linger over the returning bar.
  - With the keyboard away (dismissed by dragging, and always on desktop and web) the open row is the selected tab's circle, the field and the close button; tapping the circle closes search. With the keyboard up it is the field and the close button, as before. No public API.
  - Motion and sizes are now **measured** on two 60 Hz iPhone takes (F-searchmode-dark and -light, the score). Opening and closing are one spring (damping 0.82, stiffness 530; 90 % at 133 ms, settled about 270 ms), was 300 ms entering and 200 ms leaving, authored. Field 47.7 -> 48 dp, close button 47.1 -> 48 dp, gap 9.2 -> 8 dp with the keyboard up and 12 dp without, the circle 48 dp in the label ink, and the layout follows the keyboard's travel. The close button comes out of the field's end from progress 0.85 (was growing from 0.25; judged by eye). Not matched: iOS's per-state row margins (the row keeps its host's width), the close button's press, the press light and the accent glyph on release.
  - Sample: `PhoneActivity --ez search true` wires search mode into the phone scene with a text field, the row kept above the keyboard (`imePadding`) and system back closing search. Without the extra the scene is as before.
  - Default look changed: any bar given a `searchState`, as above.
- Web demo: the loader no longer promises "a few seconds on a laptop"; it says a minute or more (#78, 22 December; both texts [seen on screen](https://github.com/shayann07/liquidglass/blob/main/review/atlas/web-cold-load-2026-12-25/README.md#the-loaders-texts) on 25 December). Cold first visits on an RTX 3050 laptop through Direct3D, on a machine busy with other builds, took 36-66 s on this candidate and 31-45 s on the deployed build, nearly all of it linking three glass shader programs; the candidate's are about 10,000 characters longer. All 21 loads rendered. The load time itself is unchanged ([measurements](https://github.com/shayann07/liquidglass/blob/main/review/atlas/web-cold-load-2026-12-22/README.md)).
- The glass lowers its own resolution on a device that cannot keep up (#250, 24 December). On Android 13 and later `LiquidGlassTheme` steps its `renderScale` down while more than a quarter of the frames are late (×0.75, 0.5625, 0.42, 0.32, 0.25) and back up afterwards (the rule was replaced on 26 December, see above). `LocalGlassAdaptiveQuality` (#118, below; not in 1.0.0) did this only when asked, stopped at half, and never acted below about 20 frames a second, where it is needed most; it now judges any frame rate, waits out a slow gesture, and doubles its wait when a step up fails. The thresholds are authored. Switched on by the owner's decision; its effect on a weak GPU has not been measured on a device yet. On a Pixel 7, scrolling a list of glass cards went from 79-80 % late frames to 14-16 % (median 121 to 32 ms) with two steps, to 0.5625, and the tab bar never stepped ([evidence](https://github.com/shayann07/liquidglass/blob/main/review/atlas/adaptive-default-2026-12-25/README.md)). What motivated it is measured: 700-750 ms a frame on a G-Tab C30 (Mali-G57), where the old rule, which needed 20 frames in a second, could not act. [Rule and opt-out](../docs/performance.md#letting-the-theme-lower-it-by-itself).
  - Default look changed: on a device that misses frames the glass now renders at a lower resolution by itself, so its rim is softer there. To keep the old behaviour provide `LocalGlassAdaptiveQuality provides false` above the theme. The desktop and web are unchanged. No public signature changes.
- Fixed: on Android 12 and older the tab bar's selector was drawn as a capsule several times its size (22 December, found on a Huawei JKM-LX1 with Android 9, #65). Without shaders the library paints a stand-in, and for a selector, which is a body inside a larger element, it painted the whole element: a pale capsule centred on the selected tab and running off the screen. The call dates from 1 October, so 1.0.0 has the fault. The stand-in now covers the body's own bounds (`GlassFallbackBodyTest`); glass without a body is unchanged ([before and after on the device](https://github.com/shayann07/liquidglass/blob/main/review/atlas/android9-fallback-2026-12-22/README.md)).
  - Default look changed: `GlassTabBar` on Android 12 and older shows a selector of the right size.
- Qt Quick runs on a GPU on Windows (#75, 22 December). First GPU run of `ports/qt` (Qt 6.12.1, Windows 11): Direct3D 11 and 12, OpenGL and Vulkan pass the example's nine checks and agree within 2 levels ([evidence](https://github.com/shayann07/liquidglass/blob/main/review/atlas/qt-windows-2026-12-22/README.md)).
- Fixed before release: the candidate's material shader no longer overflows Direct3D's compiler. A block added for the light neck called the outline function four more times (thirteen in all); `fxc` inlines every call and ran out of stack, which crashed Qt Quick on Direct3D and failed the Unity check. The two places that read the outline's one-pixel gradient share one computation, nine calls as on `main`. Same pixels.
- .NET MAUI runs on Windows (#62, 22 December). `ports/dotnet/MauiDemo` gains the `net10.0-windows10.0.19041.0` target (unpackaged, self-contained, `win-x64`) and was run for the first time: the light card and the dark bar refract the rows under them, follow the page as it scrolls, and neither shows a copy of itself. Windows 11, one machine, a still capture at three scroll positions ([evidence](https://github.com/shayann07/liquidglass/blob/main/review/atlas/maui-windows-2026-12-22/README.md)). No library change.
- The Calm tab bar's selector: taps, the held lens at the bar's ends, the join to the search button, light appearance (24 November to 22 December, against the owner's recordings; desktop GPU replay, not yet on a device):
  - A tap's selector leaves as the dark pill and turns into a clear bubble part-way along its trip. **Measured** (IMG_7321, the owner's tap-and-hold clip; lens centre in px 33 / 67 / 100 / 133 / 167 / 200 / 267 ms after the bar first reacts, two-tab tap): iOS 305 / 432 / 540 / 661 / 686 / 715 / 738, ours 302 / 431 / 559 / 641 / 689 / 716 / 736 (was 439 / 579 / 663 / 704 / 725 / 734 / 741, clear from the second frame). The turn to clear is half done about 95 ms in (iOS about 100; was about 20). **Authored**: the travel law keyed on the trip's length (`tapDistanceLaw`) and its ramps.
  - The bubble in flight is its bar's height and stands up late. **Measured** (IMG_7321, the column through the bubble's centre, bar 452-640 px): a two-tab tap's bubble is 175.5 px tall 62 % along, 190.5 px at 85 % and 188.5 px at 96 %; a one-tab tap's is still its pill at 81 % and 192 px at 95 %, so 1.008-1.018 of the bar (`GlassTapBubbleHeightShare` 1.013). The band inside its rim is black with single edge lines (red 0-8 over 15 rows); the red and green rim copies and the full colour split stay with a lens a hold has grown. **Authored**: the rise and fall ramps through those readings, and the size ramp (1.24-1.32 of the pill) between the bubble and the held lens.
  - A hold that follows a tap takes the selector over without a jump, and a one-tab hold is grown by 133 ms. **Measured** (IMG_7321, two-tab hold, lens centre 50 / 100 ms in): iOS 632 / 480, ours 610 / 453 (was 534 / 369).
  - The held lens is a capsule again and presses against the bar's end. **Measured** (eleven frames of LOLL8185 and IMG_6756): a capsule fits iOS's outline within 0.7-1.4 px rms; `heldSquircle` .7 -> 0. Dragged past an end tab the lens goes on with the finger until its end is .20 bar heights past the bar's (`heldEndWallReach`), then narrows and rises to keep its area: JGEY2190 11.50 / 11.55 / 11.60 s, iOS 227 / 240 / 246 px tall, ours 221 / 235 / 243 (was 205-209). Against the wall the lens flattens to a cushion and stays a little taller on the way back (#238; **authored** constants scored on JGEY2190 11.62 s by the checkpoint's author).
  - The lens keeps its height through an ordinary drag. The shape term is gated by speed, 2 slots/s and power 4, refitted on a drag replay whose finger is derived from iOS's own lens (the first fit blamed the speed curve for a lurching replay).
  - A formed lens shows red and green copies of the bar's edge just inside its rim. **Measured** (LOLL8185 21.82 s, eleven rays through the corner band): red wherever `18 - 0.8 d` px exceeds the edge's depth, green wherever `8 - 0.5 d` does, at 0.6. (Re-read and replaced on 24 December, above.)
  - The bar stays fully grown through a drag and joins its search button (`dragPressShare` 1 on both appearances; iOS keeps the bar grown 19-26 px a side for the whole touch, LOLL8185 and IMG_7049). **Measured** dark glass height at x 900-920 px: iOS 108 / 94 / 77 / 56 / 42 / 41, ours 112 / 100 / 86 / 68 / 54 / 52 (was 92 / 74 / 52 / 26 / 0 / 26).
  - With the held lens on the last tab, the bar and the search button read as one body with a waist under the lens (#235): the neck stays fused, the button's own rim is muted inside the lens, and the bar's cap is no longer cut into two nubs. Compared at JGEY2190 12.45 s: waist, notches and the lens's arc over the button agree; our waist is about 17 px taller.
  - A pressed bar leans toward the finger (#237): its content shifts by 0.018 of the finger's offset from the bar's middle, 0.030 toward a linked search button. **Measured** (JGEY2190 11.62 / 12.45 s): iOS -5.6 px at the first tab's end and +9.2 px at the last; ours -5.7 / +9.1.
  - Light appearance: the neck between the bar and the search button opens as iOS's does (#239), and the held light lens has its upper meniscus band and edge tone. Compared on IMG_7049 36.0-39.9 s frame by frame.
  - Control Center tile: its rim band shows the tile's interior compressed, centre at the rim. **Measured** (six toggles of PUSM9766, inradius 100.4 px): a pixel 16 / 14 / 12 / 10 px inside the rim shows the interior 75 / 71 / 66 / 60 px from the centre.
  - Sample phone scene: the keypad icon's outer dots are round (its offscreen layer was 1.5 px narrower than the glyph on each side).
  - Default look changed: Calm taps (when the selector turns clear, the bubble's size and rim), the held lens at the bar's ends and over the search button, the pressed bar's lean, the light neck. No public API changes; every new constant is internal.
  - Not done: on IMG_7321 the two-tab tap's bubble and the held lens sit 4.5-7.5 px low, probably leaning to the finger's height (Calm keeps vertical follow off by an earlier decision); iOS smears the content at the bubble's ends more than ours; in a very fast drag our lens trails a finger derived from iOS's lens by up to 77 px (22-28 ms); the Control Center tile's glow at the poles is 8-10 levels short on some tiles. Many of the checkpoint's constants are authored and carry no measurement of their own.
- The Calm held lens looks and moves more like iOS 27's (20 November, look-and-feel pass against the owner's recordings; desktop GPU replay, not yet on a device):
  - Ink under a held, dragged or thrown lens is drawn out to the rim. **Measured** (LOLL8185, nine frames with the lens resting or moving slowly between two tabs; lens 352 x 223 px): everything nearer the rim than about 34 px shows the ink about 28 px in (displayed 4 / 12 / 20 / 25 / 30 / 36 px shows source 27.7 / 27.9 / 28.3 / 29.0 / 31.3 / 35.5 px), with the lens standing still; green is taken 4 px deeper than blue at the rim. **Authored**: the curve through those points (`heldInkLens`, content shader), red's share, and the soft blue-leaning sampling of the drawn-out ink. Before, the ink went through the material's held map (the exterior pulled in) plus a rim mirror scaled by the lens's speed, so a slow drag cut icons off with a hard edge.
  - Tabs under the lens grow about their own centres (Calm pose selector), not about the lens's centre. **Measured**: with the lens between Contacts and Keypad, Keypad's dots sit within 1.4 px of where they are with the lens on Keypad; ours moved them 22 px as the lens crossed.
  - The held lens's bottom band is as deep as its top one again (#94's narrowing no longer applies to a lens a hold, drag or throw formed, because its ink has its own map). **Measured** (IMG_6756 35.5 s): the bar's lower edge is shown at rows 630-631 inside the lens; ours 629-631 (was 642-643).
  - The held lens's rainbow rim is drawn only where the rim stands clear of the bar. A tap in transit no longer carries a yellow-green ring and the light lens no longer has a yellow outline along its sides (both came with the #108 hue ramp).
  - A hold's lens grows as soon as it forms. **Measured** (IMG_6756, three still holds): iOS's lens stands 3 / 5 / 6 / 8 / 9 / 10 / 11 px proud of its bar 167 / 183 / 200 / 217 / 233 / 250 / 300 ms after the touch; ours now 0 / 3 / 7 / 8 / 10 / 11 / 12 (was 0 until 300 ms, full at 433). **Authored**: `heldFormRiseOmega` 26 -> 40 and the new internal `heldGrowthOmega` 120 in `GlassPoseSpec.Calm`.
  - The page-driven lift of the dark Calm lens (#72) applies to a lens a hold formed, not to a tap in transit: over a page with content a tap's lens read 8-22 levels brighter than iOS, now within 4.
  - Default look changed: the dark and light `Calm()` tab bars while a tab is held, dragged or thrown (ink at the lens rim, the lens's bottom band, when it grows), and the rim of a tapped selector. No public API changes.
  - Not done: the ports' Calm selectors and tab bars do not carry the hold growth or the per-tab zoom yet; only the Skia, npm and React Native shader copies are regenerated.
- Default light is straight overhead (owner-approved 19 November): `GlassLight()` and `GlassLight.Default` are now (0, -1), in Compose and in every port (Skia, npm, React Native, Flutter, Qt, Unity, .NET). Every measured resting iOS 27 rim is lit equally at its top and bottom and not at its sides (Safari lab stills, recorded tab bars, Control Center); the earlier (-0.35, -0.94) was authored, not measured. The internal Control Center step that forced an overhead light is removed, so the tile and the preset `copy()` use the default like everything else. Pressed glass stays directional (see the press grade entry below).
  - Default look changed: the rim highlight of every glass now sits at the top and bottom instead of leaning to the upper left; the left side loses its extra highlight and the right side gains none. To keep the old look pass `GlassLight(-0.35f, -0.94f)` (Compose) or the matching `light` option in a port. Fixtures that pass a light explicitly are unchanged.
- The outer contour is a 2.5 px band and stays closed at the lit poles (#202 follow-up). `outerContour`, the darkening just outside the outline (not the rim band of the resting map above), now weighs the first three pixel centres outside the outline 1 : 0.5 : 0 as `clamp((2.5 - d) / 2, 0, 1)`, as iOS 27 measured; the old band was 1.5 px. The dark appearance keeps 0.61 black alpha and no pole share. A negative `outerContour` is now a plus-darker blend of its magnitude, and the light `Ios27Rim` of Material 3 uses -0.30 with a pole share of 0.13 (was 0.31 / 0.25). Over a white backdrop iOS reads 99.5 on the dark side where the old band left 151.3; over grey 128 76 -> 49.9 (iOS 51); light 202.3 -> 178.5 (iOS 178) (**measured** targets, scored on a Python mirror of the shader: worst row 1.1 levels). The band is closed within 20 degrees of the lit poles (`smoothstep(0.12, 0.28, side)`, open by 35 degrees; the gate is **authored**, scored against the Control Center toggle's measured pole sector): pole contour 102 / 56 / 10 at layers 102 / 56 / 10 (measured 102 / 56 / 10), diagonals 65 / 35 / 6 (measured 68 / 36 / 6), sides 21 / 11 / 2 (measured 24 / 7 / 0), rendered on the toggle. Before, the sides read 55 / 36 / 6 (6 to 31 levels too shallow). Compose and the generated port shaders carry it.
  - Default look changed: the dark band outside the outline of styles that draw the 2026 contour (Material 3's iOS 27 rim, `GlassTabBarStyle.Ios27`, the Control Center tile) is deeper and wider, and the light rim of Material 3 is plus-darker with the new constants. Styles without `outerContour` are unchanged.
- The held lens releases without a one-frame cliff (#103). A held lens that is let go used to keep its look for 35 ms and then fall in one frame across the formation 0.5 crossing, where the held profile and the fringe carrier switch on and off; the replay showed a jump in colour and in intensity there. Three release curves now fall at the rates measured on iOS's holds (`IMG_6756`, holds 1 to 3): rim 64 per second, outline pressure 46 per second, lens fill, lean and reach 23 per second (fitted; iOS reads 64, 46 and 21 to 30), the 35 ms freeze is gone (`releaseStillHoldSeconds` 0.035 -> 0, `releaseStillFadeOmega` 100 -> 36) and the lens keeps its identity through the release. Crossing against its neighbours on the 60 fps replay, p50 / p90: colour change 5.95x / 15.23x of the neighbours before, 0.54x / 0.12x now (iOS 1.01x / 0.51x); intensity change 2.34x / 1.87x before, 0.99x / 0.91x now (iOS 0.94x / 1.15x); the rim colour-split score is 0.71 of iOS's before and 0.69 now (the 0.03 allowed), docs/1 unchanged. Internal only; the Skia and .NET selectors mirror it. Limits: the unmasked rim still drops in the one frame the chroma carrier crosses its threshold (the masked score and the fringe score are inside their gates); the light preset, the docs/2 and IMG_7048 holds and a device capture were not scored. The tests that pinned the old 35 ms hold now pin the fitted fall (formation 0.72 to 0.84 at 25 ms, 0.26 to 0.38 at 65 ms, under 0.12 at 110 ms).
  - Default look changed: a held lens that is released falls smoothly over about 0.15 s instead of holding for 35 ms and dropping in one frame (scored on the dark Calm bar).
- The dark held lens keeps iOS's edge tone and a wider outline that keeps the lens's colour (#92). The dark `Calm()` lens's held edge tone is 92/255 (was 65/255) and its held outline is one pixel wider (`smoothstep(4.0, 2.0)` instead of `smoothstep(3.0, 1.5)`, for tones below 0.5), and the extra pixel lifts toward the outline tone and keeps the colour under it instead of painting grey over the lens's colour split. Measured on `IMG_6756` at 43.79 s and 35.5 s (script3 replay): at 43.79 s top peaks 98 to 103 (iOS 98), bottom 93 to 95 (iOS about 98), the rows after the peak 46 to 61 (iOS about 50); at 35.5 s top 92 to 95 (iOS 92), bottom 86 to 90 (iOS 87), and the rim colour-split score 0.87 per touch (the outline without the colour fix read 0.71 of iOS's, below the 0.85 floor). Light tones keep their fitted width.
  - Default look changed: the dark `Calm()` held lens outline is brighter and one pixel wider; light unchanged.
- The held lens's top edge no longer sags and its navy band has iOS's width (#108). Over the straight top run the held lens's refracted edge now stays level and curves up into the rim at both ends (`IMG_6756` 35.5, 44.0, 46.5 and 47.5 s: the edge, read relative to the lens top so that the finger's vertical pull drops out, is within 1 px of iOS's row profile at all 13 columns across the crown, where it sagged up to 6 px; measured), and the blue channel is damped over that run only. The navy band in the top rows reads 473 / 422 / 466 pixels at the three holds (iOS 622 / 678 / 589, gate 0.6 to 1.35 times) with a longest run of 4 rows (iOS 2 to 3; was 1413 / 954 / 1325 and 8 rows), and the rim colour-split score is 1.03 of iOS's (0.71 before). The change is in the held-lens shader map only and gated to held pose lenses; every other shape is bit-identical. Limits: the held lens ignores the finger's vertical travel (`pullFollow` 0), so against raw `IMG_6756` rows at 44.0 to 47.5 s ours sits 10 to 15 px low (not part of this change), and at 46.5 s the horizontal strain flattens ours to 10 px of overhang against iOS 14; the light held lens, other recordings and a device were not scored.
  - Default look changed: the held lens's top edge over its straight run and the navy band below it (Calm bars, held).
- Lab-material rim and interiors (#97). Styles on the lab material (`inApp`, `toolbar`, `Regular`, the clear Calm bar) keep the detail kernel's 1 px reach through the rim band (the four-tap detail was off across the first 10.8 px because its reach tapered with depth) and read their wide tone B at the refracted point along the top and the sides, and at the glass's own pixel along the bottom rim where the outline faces down (weight `1 - smoothstep(0, 0.5, n.y)`). The bottom share was **fitted** to iOS's bottom bands on the calibration stills (`C1a_r50`, dark and light, rows 0 to 12 on the toolbar's clean columns: rms of the mean level d3..12 / d0..5 dark 1.57 / 3.58 at share 0, 9.97 / 15.24 at 1); on the same stills the top rim rows of the dark toolbar (10 of 10 rows d3..12 within 8 levels) and item 56 match. The calibration harness now builds the real styles (capsule, round buttons and panel with `detailLift`, `toneCurve`, `outerContour` and `bevelPeak`). Open: the light `title_pill_white_half` interior reads 6.9 levels from the recording against a gate of 6 (the lab constant and that recording disagree, not a shader fault).
  - Default look changed: the rim rows and interiors of the lab-material styles.
- The rim lobe skips its four `pow` calls where the lobe share is 0 (#100): bit-identical output (same operands in the same order), fewer instructions for every glass that does not use the lobe. No look change.
- Calm taps over several tabs keep a faster clock, measured in dp, and 90 Hz presentation matches 60 Hz (#70, internal). The coupled tap's clock re-keys on travel distance in the recorded phone bar's dp (`tapClockSlotDp`, 262/3 dp, so a narrower five-tab bar runs a two-slot trip on its own distance), and trips of more than two slots settle to a rate of 1.1 instead of 1.0 (`tapFarTripRate`, **authored**, scored on the five-tab App Store take N's plateau end only): ours minus iOS, taps 0 to 4, 4 to 0, 0 to 2, 2 to 4 and 4 to 0: +53 / +23 / -56 / -27 / +9 ms before, +29 / -2 / -3 / +24 / -16 ms now (each within 33 ms, the scorer's choice; the issue gave no gate). Trips of two slots or fewer are unchanged by construction, and the phone bar replay trace is byte-identical. The pose integrator also carries a 90 Hz frame's partial 1/960 s substep to the next frame (frames of 4 to 15 ms after another such frame, not a whole number of substeps): the 3-slot tap's deviation from the 120 Hz trace falls from 0.81 px to 0.0001 px, and 30, 60 and 120 Hz output is unchanged (60 Hz byte-identical on take N and docs/1). The pose then lags the presented time by up to 0.7 ms at a steady 90 or 144 Hz during a coupled tap; the Skia and .NET selectors mirror the clock but not the carry (their fixtures are 60 Hz). Not device-verified.
  - Default look changed: the plateau of long Calm taps ends sooner (above), and a 90 Hz screen follows the same tap trajectory as a 60 Hz one.
- Ports: the selector mirrors the held-lens release and the tap clock; baked tracks are version 2 and version 1 still loads (#103, #70, #92). The Skia, npm, React Native and .NET selectors carry the #103 release curves, the `tapClockSlotDp` and `tapFarTripRate` clock and the dark held edge tone 92/255, with the generated shaders, fixtures and vendored copies regenerated (Flutter, Qt and Unity shaders too) and the klib API dump updated for #112. Baked navigation tracks (`bakeNavigation`, `NavigationBaker.Bake`) now store the hold terms and are written as version 2; `navigationTrack` and `NavigationTrack.FromData` still read version 1 tracks and play them as they did (hold terms from the formation, as before). The Kotlin material fixture has no hold samples, so the hold mirror is checked by the ports' own tests (release bounds as in Kotlin, material identity, outline tone 92/255). The ports' regeneration script passes in compare mode (Skia, npm, React Native and web tests, the generator checks and the .NET checks). Not run: Playwright browser tests, Flutter analyze/test, Qt render, Unity D3D11, MAUI/WinForms/WPF/Avalonia builds.
  - Default look changed: the ports' Calm selector releases a held lens like Compose's.
- Ports: the Calm selector's tap area (`tapAreaGain` .60, `tapAppearanceArea` .53), the pigment recovery tail below 0.45 and the bar's tap-commit rim pulse (#94, #111). Skia, npm, React Native and .NET: the navigation reports `rimPulse` (`CalmNavigation.RimPulse` in .NET), and `calmBarMaterial({rimPulse})` / `DrawCalmBar(..., rimPulse)` scale the bar's specular by +15% (cubic) at the peak and 0.75x below rest; additive, default 0. Baked navigation tracks are written as version 3; versions 1 and 2 still load. The #72/#192 broad-content and light-page lift of the dark held lens is not mirrored (in the ports' lens chain its Darken pass over-darkens thin type; see `docs/development-status.md`); the #192 pill tint arrives through the regenerated selector material.
- Ports: Calm selector dynamics follow Compose again. A hold forms at 40/s (was 26) and its body grows with the formation (`heldGrowthOmega` 120); the tap end wall is reach .068, knee .015 with a `tapEndWallBulge` of .20 that swells the wall-compressed body (#70). A slow drag no longer flattens the held lens: its strain and squeeze are gated by speed (`heldShapeReferenceSpeed` 2, `heldShapeSpeedPower` 4). Skia, npm, React Native and .NET; the vendored copies and fixtures follow the next regeneration.
  - Default look changed: the ports' Calm taps swell more and recover their pigment fuller, as Compose's.
- Quick-action press and Control Center tile (#113 item 128, #206). New, additive: `GlassInteraction.QuickAction` (the press of iOS's round
  quick-action buttons) and `Glass.ControlCenterTile` (`GlassStyle.controlCenterTile()` with that press, interactive as it stands).
  Pressed, the body grows to 1.60 times its size with a spring that overshoots to 1.69 (damping 0.53, stiffness 300) and its glass mixes
  toward white by 0.51 of the way (a straight 125 ms rise, dropping at the lift); released it returns through 1.0 to 0.90 (damping
  0.49, stiffness 490). **Measured** on the lock-screen flashlight button, `IMG_6667.MP4` (58 pt; one tap, one 1.9 s hold; display
  colours): held 1.605, peak 1.694 at 0.19 s, release minimum 0.90 at 0.16 s, body 18 to 137 over black (share of the way to white
  0.502) and 133 to 197 over a 125 stripe band (0.525), 0.51 for both within 2 levels; the release spring fits the hold and the tap
  alike (rms 0.003 of the radius), the way down at rms 0.015. **Authored**: other sizes, the light appearance, a moved or cancelled
  press, and that the Control Center circles (not recorded pressed) take the lock-screen press. New shader uniform `uPressWhite`,
  exactly 0 for every other glass (the term sits behind `if (uPressWhite > 0.0)` and the host passes the literal 0 unless the
  interaction is a quick action); merged-glass containers have no touch term and do not draw it. Scored by `GlassQuickActionPressTest`.
  - Default look changed: none. Nothing uses the preset unless asked: `Glass.interactive()` is still `Fluid`.
- Pressed glass is lit directionally, and the search button's glow settles once dragged (#114, item 130). A pressed, still
  body is brighter toward the light and darker away from it (a plane of 0.085 levels per px along (-0.49, -0.87) on iOS's held
  search button, IMG_6756, three still readings: `GlassPressGrade` 0.038 of full scale at the half short side, **measured** on
  the search button, **authored** for every other size and preset, scaled by `illumination`); it steps away with the glow once
  the finger has moved 4 dp or lifted. A press the overlay drives (every `glassEffect`) now settles to `pullLiftShare` once
  dragged and releases on the measured 350 ms glow curve, as the own-pointer path always did; before, the search button in the
  replay stayed at its held level (83-96 where iOS reads 69-70). New shader uniform `uPressGrade` (0 changes nothing; the
  tab bar's own press sources are not graded; merged-glass containers have no touch term and are not graded). The lighting
  model is provisional until a still press over two different pages is scored. Under the overhead default light the plane would have no sideways part, so the grade direction is the light turned by a fixed 18.7 degrees toward the left (`sin 0.32`; for the overhead light (-0.32, -0.947); a custom light still steers it, and a zero grade or zero light still adds nothing): the held search button's top-left minus top-right reads +3 over black where iOS reads +2.5 to +3 (it read 0 before the tilt; the tilt is **fitted** to that one difference and **authored** for every other light, size and shape; the amplitude is unchanged). The held rows stay within the band, 102 / 101 / 99 against iOS 97 / 100 / 99 (top left / top / top right) and move at most 2 levels elsewhere. Light appearance, the Android device and the full suite were not checked.
  - Default look changed: interactive glass that is pressed and held still is graded toward the light, +-0.038 at full
    illumination, gone once dragged; the search button drops to its dragged level instead of staying lit.
- Interactive glass presses and pulls like the search button (#196). `GlassInteraction.Fluid` (new, additive) is the
  scored Phone search-button preset (`Pullable`, `GlassPullShape.Free`, glow share 0.65), and it is now the default of
  `Glass.interactive()`. Controls of 80 dp or less on their long side answer in full (8 dp a side, follow and stretch,
  ring on release; the search button is bit-identical to before: `searchscore.py` equals the baseline render to the
  printed digit). From 160 dp a surface presses 2 dp a side, stretches toward the finger as an iOS 27.3 menu does (28 December: 6.5 dp
  at 265 dp up against iOS's 6.4 pt) and keeps the opposite edge in place; between 80 and 160 dp the two blend. A scroll that takes the gesture returns the press and
  pull critically damped, with no ring and no landing squash. Interactive glass now follows the system's Reduce Motion
  (`GlassInteraction.ReducedMotion`, whatever response was passed). The ports' free button takes `width`, `height` and
  `radius` and has `cancel()`. Provenance: press growth and its spring are measured (IMG_6756 S01, keypad K01); the
  pull, landing and ring on small controls are measured on the search button and inherited by other small controls;
  the surfaces' stretch is measured on one iOS 27.3 menu; the size blend, their 2 dp press and the scroll cancel are authored.
  - Default look changed: interactive glass (`interactive()`, glass buttons, FABs, chips, icon buttons) now presses and
    pulls like the search button; surfaces from 160 dp stretch and keep their far edge; pass `GlassInteraction.Calm` for the previous
    response. The Material 3 navigation bar's accessory takes the glow share 0.65 the sample's scored search button
    has (it settles to 65 % once dragged).
  - Default look changed: interactive glass follows the system's Reduce Motion (no scale, no pull, half-strength glow).
- The Control Center layer is re-fitted (#206): `GlassStyle.systemBackdrop()` is a plain affine map of the blurred page, 10.23 + 0.3608 x level (of 255): tint black 0.639, lift 10.23/255, `liftAdaptivity` 0, sigma unchanged (7.7 dp at Tint 50, 23.1 px at 3x). Measured on the lab take CC-over-lab-dark.MP4 (HDR decode via hdr.py, rms 0.33) and confirmed per pixel on the mac-rig C1b PNGs and PUSM9766; identical at Tint 0-100 and both appearances. The earlier law (tint black 0.68 over a lift of 142/255 that fell by 0.864 per level of the backdrop, so black 142 and white 82) came from regressing whole-image means of a non-flat target.
  - Default look changed: `systemBackdrop()` (Control Center layer) — black 10 over black, 102 over white (was 142 / 82).
- Search mode (#112): `GlassTabBar(..., searchState, searchField, ...)` with `GlassSearchState` / `rememberGlassSearchState()` adds the search button that expands into a search field with a close button, as iOS 27's Phone app does. End state measured on the iOS 27 sample reference (one recording, 29 fps, 720 px wide): field 47.7 dp tall, close button 47.1 dp, 9.2 dp apart, the bar gone. The motion and sizes were revised from 60 Hz takes in the second pass above. Additive API: a bar given no `searchState` is unchanged. Compose only; the ports and the Material 3 wrapper do not have it yet.
  - Default look changed: none for existing apps. A bar given a `searchState` expands on tap with no flag. With the keyboard up the open state is the field and the close button; the second pass above adds the circle for the state without it.
- Scoring tools (#101): `--content-split --rim-exclude` separates page-edge colour split inside the rim band from the interior,
  `measure_light_hold.py --geometry` scores a cropped recording and a phone capture, `tools/pixel/replay_script.sh` replays a finger path
  on the Pixel, and `tools/measure_formation_continuity.py` measures the selector's fringe across the formation 0.5 crossing.
  - Default look changed: none (tools and documentation only).

- Regular glass at Tint 0 and Tint 100 is measured (#208). `GlassStyle.inApp`, `toolbar` and `Regular` at the ends now use the fit on iOS 27's Photos chrome over the calibration target: detail share 0.663 / 0, one-sided term 0.336 / 0, dark bow 101.6 / 49.8 (of 255), opacity dark 0.401 / 0.703 and light 0.382 / 0.682, wide kernel 15.5 dp at every tint, legibility 0. Between Tint 0, 50 and 100 the values are linear (authored). Fit 1.3 to 2.2 levels rms against 5.6 to 24.8 for the authored ends (Python scores on the pooled pill and toolbar, not shader renders). The colour transfer at Tint 0 is the Tint 50 transfer (authored extrapolation; colour at Tint 0 is not measured). [Evidence](../review/atlas/tint-ends-2026-11-18/README.md).
  - Default look changed: Regular glass away from Tint 50 (dark at Tint 0 over grey 128: 93 -> 134; light 198 -> 182). Tint 50 is unchanged (every port's Tint 50 parameters are identical). The toolbar shares the pill's end values. All ports' in-app factories follow.
- The collapsing-bar recipe is measured (#207): `docs/guides/collapsing-bar.md` now drives the collapse by finger travel only,
  collapsing after 36 dp down and expanding after 72 dp up (fitted to the decoded Safari take), over 325 ms with iOS's
  default curve `cubic-bezier(0.25, 0.1, 0.25, 1)` (fitted; was an authored 200 ms `FastOutSlowInEasing` with 8 px).
  - Default look changed: none (a documentation recipe, not library code).
- The outline is a one-pixel box ramp (#202): iOS 27 covers its outermost pixel fully and its anti-aliasing spans
  1.00 px (Safari lab circles and capsules, 0.017 coverage rms). Ours was a 1.5 px smoothstep that let 2/27 of the
  backdrop into the outermost pixel, so the rim's first row was dim in light and swung with the backdrop in dark.
  All four shaders now use `clamp(0.5 - d, 0, 1)`.
  - Default look changed: the outermost pixel of every glass shape is fully covered, and the pixel outside it no
    longer picks up glass (at most 2/27 of a level step either way). The recorded dark `Calm()` bar's specular goes
    from 0.25 to 0.226, because its rim fit had absorbed the old ramp (IMG_6756 rows 0..4: 98 88 65 45 40 before,
    100 84 63 45 40 now, iOS 99 79 62 45 41).
- The iOS 27 rim has its measured falloff (#202): iOS 27 lights the rim of every resting control with one curve, steeper
  than our full-bevel ramp. On the styles that draw the 2026 outer contour (Material 3's iOS 27 rim and
  `GlassTabBarStyle.Ios27`), the rim band now ends at 0.835 of the bevel and starts just outside the outline. Material 3
  toolbar, Tint 50, overhead light, rim excess at 0, 1, 2 and 3 px inside the outline (desktop render against the Safari
  lab stills):
  dark over grey 128 +73 +65 +45 +24 before, +67 +47 +28 +14 now, iOS +66 +46 +31 +12; dark over grey 0 and 255 the
  same now (iOS +67 / +64 at the first pixel); light over grey 0 +67 +47 +27 +14 (iOS +65 +46 +30 +12) and over grey 128
  +58 +47 +28 +14 (iOS +58 +45 +30 +12).

  4 to 12 px inside are unchanged and within 1 level. The recorded Calm bar, the held lens and the legacy profile keep
  their rim.
  - Default look changed: the rim of Material 3 components and `GlassTabBarStyle.Ios27` bars, 0 to 3 px inside the
    outline (toward iOS: up to 18 levels darker 1 to 3 px in, dark over grey 128; in light the outermost pixel now reads +67 / +58 over grey 0 / 128, iOS +65 / +58, main not rendered in light).
- Merged glass has the resting rim glow (#202): a piece inside `GlassEffectContainer` lacked the faint glow a lone piece
  draws 4 to 12 px inside its rim, so it read up to 10 levels darker there. Merged and lone glass now render the same
  rim on flat grey, level for level (Material 3 toolbar, all five measured greys). Held merged pieces are unchanged.
  - Default look changed: resting merged glass, 4 to 12 px inside the outline (up to 10 levels brighter).
- The resting dark bar's rim catches light like iOS's round its caps and on its round button (#109): a sharp glint at
  the poles on a broad tail, 0.47 f^41 + 0.53 f^1.8 of the facing f (two-lobe fit to IMG_6756 34.2 s). A round piece
  drawn with the bar's style draws 0.97 of that rim (authored). Search button rim against IMG_6756, 18 angles: 8.7 ->
  2.5 levels rms, peak 104 -> 98 (iOS 96). Bar top rim along x: 4.9 -> 5.3 levels rms (runs 98 -> 100, iOS 100;
  the caps read 5 to 10 levels brighter than iOS).
  - Default look changed: the dark `Calm()` bar's caps and any round glass drawn with its style: search button rim
    8.7 -> 2.5 levels rms against IMG_6756 and peak 104 -> 98 (iOS 96); bar top rim 4.9 -> 5.3 rms (runs 98 -> 100, iOS
    100), with the caps 5 to 10 levels brighter than iOS. Every other style is unchanged (it needs `capFold` and a lit rim).
- Regular glass's rim band is measured (#202): the outer band of a capsule or round button on the measured map shows content from deeper inside, 1.41 to 0.91 W at 0.5 to 5.5 px below the outline (61.0 to 39.4 px at the 72 px reference radius; the map is normalised by the bevel width, 0.6 R, so the band scales with the radius, about 0.083 R: a 144 px radius moves a 12 px band, authored extrapolation), measured on the Safari lab pill; the map held a constant 0.876 W there. The map's knots from 6 px inward are unchanged. Part of #202: the gate against the lab stills, the rim light and the cap and junction scores are open. [Evidence](../review/atlas/rim-band-2026-11-18/README.md).
  - Default look changed: the outer band of every capsule and round button on the measured map (6 px at the 72 px reference radius, scaling with the radius). In the ports the generated shaders carry the new knots, but only surfaces that set `uRestMap` to 1 use that map: the exported Calm selector material (Skia, npm, React Native and .NET) and Qt when given those values. The ports' own in-app material factories leave `uRestMap` at 0 (Flutter fills unset uniforms with 0) and keep the earlier map, so their look does not change.
- Wide pills light from their true shape (#214): refraction still reads the dome field, but facing, highlights, edge shading and Fresnel take the true-distance normal and slope.
  - Default look changed: wide pills only (aspect over 1.5); lighting over flat grey differed by up to 83 levels before. [Evidence](../review/atlas/dome-lighting-2026-11-18/README.md). The generated port shaders (Skia, npm and React Native canvas engines, .NET, Flutter, Qt, Unity) follow; the npm HTML/CSS engine keeps its own approximation.
- Merged glass carries the standalone material's parts (#211): `GlassEffectContainer` now has the legibility term, the rim band's colour fringe, the absorbing tint and the soft-detail rotation, and uses its Glass's light direction (it was ignored). A container's tint strength now clamps at 0.95, as a lone piece's does. Deliberate differences (legacy mirror echo, per-size tint scale, tint mask, flip, frost, touch magnifier and the held paths) are listed in the container shader's KDoc. Compose only; the ports have no container shader.
  - Default look changed: slightly, at the rim of merged glass (0.05 levels rms on the default tint) and for styles with legibility (up to 26 levels at text edges under the earlier Tint 0 fit). A merged split-page rim ring still differs from a lone piece by 6.7 / 4.9 levels rms; the change moves it by 0.05, so it predates it. [Evidence](../review/atlas/container-parts-2026-11-18/README.md).
- Toolbar grouping (#102 item 91): new `GlassToolbarGroup`, one glass capsule (`Glass.Toolbar` by default) behind a row of actions, a round glass button placed next to it matches how iOS groups a toolbar (the button is the caller's). The Material 3 `BottomAppBar` and the top bars' action capsules are now built on it. The geometry (44 dp minimum height, 4 dp item padding) is authored: no iOS recording measures a toolbar group's geometry as a rule. The alert dialog is unchanged and stays authored.
  - Default look changed: none; the app bars keep their earlier heights and paddings (layout-identical by construction; not pixel-compared).
- Menus and sheets on measured iOS 27 material (#102, #204). `GlassStyle.menu(dark = true)` is now iOS 27's pop-up menu,
  measured on the Quick Look title-pill menu: black at 0.7047 over a 53.14/255 lift, bow 95.22/255, 8.17 dp blur, no detail
  term (2.80 levels rms over its 16 measured greys plus the repeated plateau at 255, 3.11 over 8 stripe cases). The light menu stays the Safari `<select>` fit (no light
  pop-up menu was recorded). New: `GlassStyle.sheet(dark)` and `GlassMaterialDefaults.sheet`, measured on iOS 27's share
  sheet: dark black at 0.7164, lift 54.10/255, bow 96.21/255, 7.17 dp; light white at 0.5664, lift 0.64/255, bow 32.72/255,
  8.67 dp; no detail term (dark 3.00 / 2.79, light 2.25 / 1.82 levels rms over greys / stripes). Rim, shadow, corner and
  colour are not measured; the rim fields are `inApp`'s. Device frames: [review/atlas/menu-sheet-2026-11-18](../review/atlas/menu-sheet-2026-11-18/README.md).
  - Default look changed: the dark `DropdownMenu` (and any dark `GlassStyle.menu(dark = true)`) is lighter in the shadows
    (black reads 59, was 32) and slightly less blurred (8.17 dp, was 9.9). The light menu is unchanged from the #204 fit below.
    `ModalBottomSheet` draws the measured sheet (was the card panel): frosted, with no fine detail of what is beneath; it scores
    3.00 / 2.79 (dark) and 2.25 / 1.82 (light) levels rms over greys / stripes. The `DropdownMenu` corner is 34 dp (was 24; see the Material 3 entry below). Opt out: `ModalBottomSheet(glass = GlassMaterialDefaults.panel)`.
  - Known difference, open: iOS does not dim the page behind the share sheet; `ModalBottomSheet` keeps its scrim.

- Switch, Slider and RangeSlider (liquidglass-material3) use measured geometry and timing (#205). Switch: 63 x 28 dp track, 37 x 24 dp knob, 2 dp inset, 22 dp travel; held, the knob is a clear glass lens 57.7 x 38.4 dp (1.56 x 1.6 of rest; width measured on the settled hold, cap-arc fits 173.35 px at 3 px per dp) sized in layout around the knob's centre; press peaks about 100 ms in, release settles in 133 ms, travel is a critically damped spring (90 percent in 6-7 frames, no overshoot), the track colour fades over 420 ms. Slider and RangeSlider: 4 dp track, 24 x 16 dp opaque white thumb with a soft shadow, no lens, no press scale. No public API change; sizes live in an internal KnobSpec.
  - Default look changed: the switch lens now takes about 100 ms to clear the track and 133 ms to fall back to it (it fell back in 58 ms), so a tap shows the lens for about 300 ms; the press peaks at 1.63x of rest on the width (measured 1.62-1.64), which is 1.05x of the held size (the fitted spring peaks at 1.126 of the way to it). Fitted again to the recordings (the lens is visible only above the track), see `review/atlas/switch-slider-2026-11-18`. Switch track 62 -> 63 dp, knob travel 20 -> 22 dp, held knob was 1.4x scale with Lens(1.25) now a 1.56 x 1.6 clear lens (held switch lens 64.75 -> 57.7 dp wide, measured); Slider/RangeSlider track 6 -> 4 dp, thumb 38 x 24 dp glass lens on drag -> 24 x 16 dp opaque white with no change on drag. In a dark Material scheme the Switch track is the measured iOS colours by default: on (47, 210, 88), off (90, 90, 94), measured on the native Bluetooth switch in the dark appearance (`I-menus-dark`, display sRGB). No light-appearance switch and no native slider fill are recorded, so a light scheme and the Slider and RangeSlider keep the theme colours; Safari's web slider (blue 0, 136, 255 on 229, 229, 229) is not iOS UIKit and is not applied. The `colors` parameters still override.
  Pixel 7 (release build of 1233f7bd, Material showcase, one screenshot read by eye to about 2 px): slider thumb about
  62 x 42 px (24 x 16 dp = 63 x 42), track about 10 px (4 dp), switch track about 165 x 75 px (63 x 28 dp);
  [device check](../review/atlas/switch-slider-2026-11-18/README.md#device-check-pixel-7-18-november).

- GlassStyle.menu(dark): the menu panel measured on iOS 27's Safari <select> popup (#204; superseded for dark by #102 above, which is the shipping dark menu; the light menu is this fit): a pure blur (9.9 dp dark, 11.8 dp light) and a compressed tone, no detail term. menu() without an argument is unchanged. GlassMaterialDefaults.menu is new; Material 3 DropdownMenu draws it by default.
  - Default look changed: DropdownMenu is blurrier, more opaque and tone-compressed (was the card-like panel: in-app material over a 7.7 dp frost; now 9.9 dp dark, 11.8 dp light). The dark numbers here are superseded by the #102 entry above. Opt out: DropdownMenu(glass = GlassMaterialDefaults.panel).
  - Known difference (dark superseded by #102 above; kept as history): the Photos context menu (dark) reads 10 to 18 levels lighter than this fit predicts (32 on the worst of seven patches); the held-out gate (5 levels rms, none over 10) is not met and the fit was not changed.

- Modifier.glassScrollEdge (#207): iOS 27's scroll edge effect on a scrolling container, measured on Safari's top edge: progressive blur over the first 35 dp (both appearances) and, in a dark appearance, a blend toward grey 124 at 0.41 (flat to 10 dp, gone by 34 dp). Overloads for ScrollState and LazyListState, and (liquidglass-material3) TopAppBarScrollBehavior. The intensity is read in the draw phase, so scrolling does not recompose. The 24 dp fade-in and the bottom edge (a mirror of the top) are authored. New guide: the scroll edge effect and the collapsing bar (the Safari bar's collapse is a documented recipe: 200 ms measured to +-3 frames, trigger and easing authored). The GlassScrollEdge composable is unchanged.
  - Default look changed: none (new API; the composable keeps its authored constants).

- New: `GlassStyle.controlCenterTile(active = false)` and `GlassStyle.chromaGain` (#206). The factory is the glass of an iOS 27
  Control Center tile over the Control Center layer, measured on `CC-over-lab-dark.MP4` (shell glass: no `dark`, no tint amount):
  inactive is black at 0.097 with a 51.1/255 lift, no blur and 1.58 times the layer's chroma, so the interior is `51.1 + 0.903 G`
  over grey (within 1 level of the measured map at six greys, rms 0.41) and the eight hues within 0.7 levels of Y and 4 per
  channel; active is a white body at 250 keeping 0.50 of the chroma (fitted from the active readings). The rim and contour are
  authored, and light appearance, press, hold and Tint Amount are not measured. `chromaGain` is an output-referred chroma ratio:
  unset (`Float.NaN`, the default) keeps the colour transfer `detailLift` selects, byte-identical to before; set to g the finished
  glass keeps g times the backdrop's chroma about its luma (flat, clamped to 0..4). Panel and merged glass both read it; a morph
  snaps it at the midpoint when only one end sets it. Binary-compatible: the constructor and `copy` before the field stay as hidden
  deprecated overloads, and the ABI dump only gains the field, `component62`, the new `copy` and the factory. Not a default-look
  change: no existing style sets the field. Ports need no change (they set `uChromaGain`, `uChromaSlope`, `uChromaWeight` already
  and have no style layer).
  - Default look changed: none (no existing style sets `chromaGain`).
- Control Center tile: rim and contour fitted, element classes and slider measured (#206, #113). No public API added by this entry. `GlassStyle.controlCenterTile` now draws
  the rim measured on the iOS 27 toggle by sector (lit at the top and bottom, not at the sides; pole peaks within the enforced 5.5 levels, 5.3 at layer 10, diagonals within the enforced 7.5, 7.2 read; re-scored on the three frames it was fitted on, which are the only frames there are, so there is no held-out check) and
  its dark contour outside the sides through `outerContour` (the 2.5 px band and its pole gate, above: sides 2 / 11 / 21 against the measured 0 / 7 / 24 at layers 10 / 56 / 102, poles 10 / 56 / 102 as measured). The toggle, wide tile, media tile and slider track each read within 2 levels of
  the take at three greys (enforced: 2 per case, rms 1.5, and 3 on the slider fill, where ours reads 248 against 250; measured rms 0.87; the issue's gate is 5), and the slider is documented as a track tile plus a `controlCenterTile(active = true)`
  fill (250 / 251 / 252 measured). The tile takes the default overhead light like every other glass (straight above, as iOS lights Control Center; a host that passes its own light keeps it). Known gap: the sides' rim reads 8.5 to 9.5 levels too bright. The lock-screen flashlight press (#113 item 128) was measured at 1.69 peak /
  1.60 held, 58 pt growing to 93 pt, +119 over black, against `Calm`'s 1.07; the owner approved it as `GlassInteraction.QuickAction` and `Glass.ControlCenterTile`, which are the entry above, and `Calm` is unchanged
  ([numbers](../review/atlas/flashlight-press-2026-11-18/README.md)); `measured-model.md`'s older +39 press figure is marked superseded.
  - Default look changed: none for any shipped style (`controlCenterTile` is new in this unreleased cycle; it is lit by the library's overhead default light, see the default light entry above, and its contour is the band above).

- Skia and .NET ports: render a frame at any time (#193). `bakeNavigation(bar, events, {step, duration})` runs a scripted gesture
  through the scene's own navigation motion (now one shared driver, `createNavigationDriver`, used by `addNavigation` and the bake) at a
  fixed step, and `track.sample(t)` gives the bar's state at any time, in any order, any worker (`toJSON()` / `navigationTrack(json)`
  for plain data); `drawNavigation(kit, painter, canvas, view, sample, options)` draws that state, and is what `scene.draw` calls for a
  navigation layer (`layer.feedback` is new, beside `layer.selector`). .NET: `NavigationBaker.Bake(bar, events, duration)` and
  `NavigationTrack.Sample(t)` for the same, stepping `CalmNavigation` and `CalmInteraction` (the painter's draw methods are already
  stateless). Exact at a step, linear between (the pose's inverse recomputed; decisions keep the earlier step); not a second drawing method
  on the scene. The scene's navigation drawing now passes the selector pose's superellipse blend (`pose.e`) on to the painter, which it used to drop.
  Default look changed: the Skia scene's held navigation lens (and the baked and stateless drawing) takes the pose's superellipse blend as
  Compose's does, where it used to fall back to the painter's default blend; a resting or tapped selector is unchanged (blend 0 at formation 0).
  The outline shift was not scored in levels (not scored).
- Skia and .NET ports: a free-standing lens has the Compose clear-lens preset by default (#191). `painter.drawLens(canvas, bounds)`,
  `scene.addLens(bounds)` and `GlassPainter.DrawLens(...)` draw `GlassStyle.clearLens`'s
  rim highlight (specular 0.28, fresnel 0.02, counter light 0.35, bevel 1.2 dp), a thin white tint (1.5 %) and a contact shadow
  (0.14 x 0.15) around the magnified content, so the lens reads as glass over flat or low-detail content. `shadow`, `density`
  and `light` are optional. Authored in Compose, not an iOS measurement; over a flat grey 128 page the rim reads +64 / +22
  levels (top / bottom), over black +42 / +15, over pure white nothing (as in Compose). The values were read from
  `GlassStyle.clearLens`, not exported from Kotlin, so there is no Kotlin parity fixture for them yet.
  `{lighting: false}` / `new GlassLensOptions(Lighting: false)` is the bare magnification map, byte-identical to the earlier lens. React Native
  `GlassLens` gets the preset too (at its pixel ratio).
  Default look changed: free-standing lenses in the Skia, .NET and React Native ports now draw the clear-lens rim, tint and shadow by default
  (rim +64 / +22 levels top / bottom over flat grey 128, +42 / +15 over black, nothing over white; the earlier lens drew none of it;
  interior within 4 levels of the page); pass lighting false for the bare lens. [Evidence](../review/atlas/skia-lens-and-bake-2026-11-18/README.md).

- Desktop and web: tapping a second tab no longer leaves the keyboard focus ring around it (#218). Focus moving from one
  tab to another passes through a moment with no tab focused; the bar read that as focus leaving and coming back without
  a pointer, so the ring showed after every tap but the first (every desktop touch replay showed it at rest). A blur inside
  the pointer's own gesture, from its press to two frames after its release, is no longer taken as focus leaving the bar.
  Keyboard focus, and focus that really returns without a pointer, still show the ring (`GlassTabBarFocusTest`). Android
  touch never showed it.
- `GlassTabBarStyle.CalmClear(dark = true)`: the bar is the measured in-app material (#203), keeping Calm's bar-only fields. Over flat pages 0, 10, 23 and 28 it reads 32, 42, 54 and 59 against the iOS bars' 32, 43, 54 and 58 (WhatsApp and App Store recordings), and over the App Store's blue and orange cards 122/170/220 and 211/164/85 against 116/167/219 and 209/162/79 (desktop; the Pixel 7 is within 1 level; [evidence](../review/atlas/tab-bar-material-2026-11-18/README.md)). `Calm()` keeps its tone, labelled inherited in its KDoc.
  - Default look changed: dark `CalmClear()` is darker over bright content (the earlier fit read 30-45 levels too bright over the cards). Light `CalmClear()` and `Calm()` are unchanged.
- Held tab bars no longer stretch sideways (`GlassPullShape.AreaPreserving` on a long bar). A long horizontal bar takes only the vertical part of a pull, for its resistance as well as its shape, so a diagonal lifts it as far as the same pull straight up ([Pixel 7 frames](../review/atlas/tab-bar-stretch-2026-11-18/README.md)): it still rises toward an upward drag (the measured T04 law, unchanged), but a drag along it leaves its edges where they are, as iOS 27's held Phone bar does (18 November takes: left edge 42-43 px through a right drag). Round surfaces keep the full directional response; an `AreaPreserving` surface between 1:1 and 2:1 takes the sideways part in proportion to its roundness (so its diagonal shear is reduced twice by roundness).
  - Default look changed: `Calm()` and `CalmClear()` bars while a held lens is dragged sideways or diagonally. Pixel 7 bar height,
    315 px right drag: 167 -> 169; diagonal (223, -223): 169 -> 172 (frames taken before the review fix, which also lifts a diagonal
    as far as the same pull straight up; not re-captured); hold and straight-up drags unchanged (171, 177); iOS's left edge stays at 42-43 px.

- Text lines no longer hook where a resting capsule's round end begins. Glass on the measured resting map
  (`GlassRestMap.Measured`) lensed only its corner arcs and showed a straight run nearly as it is, blending the two over
  0.2 of the corner radius; near the rim the maps show rows about 0.7 of the band apart, so lines under the junction drew
  a short tick at each cap start. Over the Safari lab pill's stripes (16 November stills) iOS displaces the run's outer
  band as it does the round end's, and nothing changes where the end begins, so on a capsule (corners at its
  half-height) the measured map now holds along the straight runs too; the last tenth of the radius ramps between the
  two (authored). Shapes with smaller corners keep the corner-only lens, as the dock's and a resting sheet's straight
  edges were measured in place. In the run's outer band the stripe edges move from 5 px off iOS to within 2, and luma rms against
  the stills falls from 12.0-25.6 to 4.5-12.0 levels (junction 16.9-23.8 to 13.0-16.5; round end unchanged).
  `GlassCapJunctionTest`, `GlassContainerMaterialTest`. The legacy map, which every tab bar uses, is unchanged (docs/1
  replay identical to main).
  Mirrored in every port.
  Default look changed: capsules on the measured map (`Glass.Regular`, `inApp`, `toolbar`, container members and custom
  styles with `restMap = Measured`) fold content along their straight edges at rest, as their round ends already did,
  instead of hooking where the round end begins (stripe edges in the run's outer band 5 px off iOS -> within 2; luma rms against the
  stills 12.0-25.6 -> 4.5-12.0 levels, junction 16.9-23.8 -> 13.0-16.5); cards and other shapes are unchanged (#216). [Evidence](../review/atlas/cap-junction-2026-11-17/README.md).
- Regular glass now keeps and boosts colour the way iOS does (#201). Over flat colour the glass applies its grey tone to the
  colour's Rec. 709 luma and keeps the chroma about it at a measured gain, `tone(y) + (g0 + g1 y) (x - y)` per channel
  (dark g0 1.317 / 1.256 / 1.314, g1 -0.427 / -0.351 / -0.429; light g0 0.988 / 0.952 / 0.979, g1 -0.076 / 0.028 / -0.045),
  where it used to run each channel through the grey curve, which missed the measured 125-point RGB cube by 36 (dark) and
  29 (light) levels rms. The cube was captured in Display P3 and is converted once to sRGB, the library's working space, and
  clipped to the sRGB gamut. Rendered through the toolbar at Tint 50: the cube within 1.05 / 0.85 levels rms (at most 7.1 /
  4.8; gate 3 / 10), the eight colour-pair stripe stills within 1.66 / 1.53 (gate 5), the 89 grey lab stills unchanged at 1.43
  / 1.42. The issue proposed one chroma gain; the gains are per channel because one shared gain reached 9.5 levels in the model
  and 10.1 rendered on dark magenta, failing the cube's max-10 gate (1.11 / 0.94 rms in the model). The detail mix stays per
  channel (on luma it misses the stripe stills by 7-31 levels). Greys are unchanged by construction. The transfer is derived
  from `GlassStyle.detailLift` (sign for the appearance, `abs(detailLift) / 0.22` clamped to 0-1 for the weight), so there is no
  new style field; the authored Tint blend fades it toward the per-channel tone at Tint 100 (as first written it also faded at Tint 0; #208 supersedes that: Tint 0 uses the Tint 50 transfer), and the tab bar's earlier fit
  is unchanged (#203). Merged glass (`GlassEffectContainer`) carries the same block, bow included; a container member reads
  within 2 levels per channel of a lone piece over six saturated pages in both appearances. Ports: Skia, npm canvas engine,
  React Native, Qt, Unity, .NET and Flutter set the three uniforms on every call, zeros included. docs/1 replay against main
  after #212 on the same GPU: 0 of 1934 frames differ (every glass there has weight 0).
  Default look changed: Regular glass over coloured content everywhere it is used (`Glass.Regular`, `GlassStyle.Regular`,
  `inApp`, `toolbar`, the Material 3 control, toolbar and panel glass) at every Tint except 100 (at Tint 0 it is the Tint 50 transfer, #208, which supersedes this entry's earlier
  exclusion of Tint 0), and custom styles with a non-zero `detailLift`; colours read more saturated, most on dark glass (over pure red, dark glass reads 255, 17, 15 where it
  read 185, 32, 32). A morph between dark and light Regular glass (`GlassMorph`, `lerpGlassStyle`) passes `detailLift` 0 at its
  midpoint, where the transfer is off: over saturated colour the midpoint reads less saturated than both ends (20 of 24
  channels over eight saturated pages; over pure red dark 255, 17, 15, midpoint 222, 82, 82, light 255, 108, 107), and never
  more saturated than both. [Evidence](../review/atlas/colour-transfer-2026-11-17/README.md).
- Calm taps of two tabs or more keep the formed lens's look until they settle (#70). Such a tap forms the selector past
  half (about 0.76); in the frame its formation fell back below half, the transit fold switched from the formed lens's
  map to the measured one, and the destination's ink, stretched into teardrops along the top rim, vanished in one frame.
  The tap now keeps the formed lens's map (its strength still follows the transit appearance), so the teardrops fade with
  the transit. On docs/1's ten 0 to 2 taps the travelling pill's level reads 110.6 / 105.7 / 49.3 at 183 / 200 / 217 ms
  (iOS 105.7 / 85.7 / 63.5; before 38.0 / 37.0 / 36.0), and its plateau ends at about 212 ms (iOS about 214, before
  about 178). One-tab taps and light `Calm` are unchanged; the all-tap profile over 100-300 ms moves from 3.3 to 2.9
  levels rms. A trip retargeted while the selector is still formed past half qualifies on its own formation, not the
  one it inherits. Mirrored in the Skia and .NET Calm selectors (`tapFormed`, `formedTap`; additive).
  Default look changed: dark Calm taps of two tabs or more keep the ink's teardrops along the lens's top rim for about
  two more frames (to about 212 ms instead of 178 on docs/1). [Evidence](../review/atlas/tap-plateau-2026-11-17/README.md).
- Regular glass now follows the measured three-term material, `lin = B + k (D - B) + c |D - B|`, and the along-axis detail filter is gone (#200, fixes #190).
  That filter averaged the backdrop along the element's long axis and drew the stepped ghost copies of sharp text; the lab
  stills show iOS keeping the same detail along and across a bar, so detail now arrives as one soft copy over a 15.5 dp
  (46.5 px at 3x) wide kernel, with k 0.277 dark / 0.273 light and c -0.22 dark / +0.22 light, and the dark tone is a
  fitted curve (31.72 + 254.40x - 101.01x^2, rms 0.22 levels) where light stays linear (132.5 + 0.502 in). On 89 private lab
  stills at Tint 50 the toolbar pill scores 1.43 dark / 1.42 light levels rms against the stills (gate 3.0; main 24.2 / 15.2;
  the model itself 1.31 / 1.30); the named residual is 6 px stripes at 6.9 dark / 4.5 light, and 2 px bars at 3.7 / 4.5. Only
  Tint 50 was measured in this entry: tints between 0 and 100 are an authored blend toward the earlier fit (the ends are measured in #208 above). Colour stays on
  the earlier model until #201, the rim band is #202 and the tab bar keeps its earlier fit until #203. New public
  `GlassStyle.detailLift` (c, default 0) and `GlassStyle.toneCurve` (the dark tone's bow, default 0); the 1.0 constructor and
  `copy` stay binary-compatible as hidden overloads. Pixel 7 (Android 17, 90 Hz), main against this branch (8155507a, six
  rounds each): 90 fps held, ghost-scroll frames in 12 s 1112 against 1100 (light) and 1098 against 1099 (dark),
  calibration-screen p90 31.8 against 30.0 ms; on the final commit (three alternating rounds, 344fcf52 first and
  main second) calibration-screen p90 reads 33.33 and 33.75 ms and GPU p50 14.59 and 15.50, and the Calm tab bar without an
  accessory p50 15.19 and 15.28 ms and p90 18.74 and 19.03, every difference inside the round spread; the captures show stepped copies under a card on main and one soft
  copy here. docs/1 replay against main on the same GPU: 1934 frames differ, every difference is inside glass and at most
  7 levels, and the tab bar's track is unchanged (45.4 px rms on both). The search button changes because of the wide-kernel
  recording pad (0.75 to 1.5 sigma), not because of a material split: with the pad factor reset to 0.75 the render is
  byte-identical to main, and the search button and the bar measure the same material on both builds.
  Ports updated and checked: Skia, npm canvas engine, React Native, Qt, Unity, .NET; the Flutter Dart port is not compiled
  (no toolchain here); the npm HTML/CSS engine and `ports/web` are not ported.
  Default look changed: Regular glass everywhere it is used (`Glass.Regular`, `GlassStyle.Regular`, `inApp`, `toolbar`, the
  Material 3 control, toolbar and panel glass) at every Tint; `GlassEffectContainer` (merged glass) now draws the same
  three-term material (dark Regular over grey 128 reads 134 alone and inside a container, 109 before); every wide-kernel
  style loses the along-axis term, including the Measured and V3 tab bars (the Calm bar had already cancelled it), which keep
  their earlier style values until #203; the wide-kernel recording pad grows from 0.75 to 1.5 sigma; custom styles with `0 < blurRadius <= 1/3 dp` now get the four-tap
  detail kernel; Tint 0 and 100 took a 1/3 dp detail reach in this entry's first fit (superseded: #208 uses the 15.5 dp wide kernel at every tint, see the #208 entry above). Near the top of the Tint range the detail
  copy and the legibility term it feeds now fade out as the larger of the detail share and `|detailLift|` falls from 0.10 to
  0.02 (authored) instead of switching off at one tint; this applies to every wide-kernel style whose fine share or
  `|detailLift|` lies between 0.02 and 0.10, custom styles included. Main switched at Tint 92 to 93 with an 18-level step; now no adjacent pair of whole tints steps
  more than 1.80 levels rms (dark) or 1.65 (light), and Tints 98 to 100 rendered as before in this entry (superseded at Tint 100 and Tint 0 by #208, see the entry above: dark Tint 0 over grey 128 93 -> 134).
  [Evidence](../review/atlas/material-model-2026-11-16/README.md).
- Scoring tools: `tools/measure_rim_fringe.py --content-split --content-core PX` also scores the page's colour split only at
  edges well inside the lens outline, so the lens's own rim is not counted (#101 item 88). On IMG_6756 the page seen through our
  held lens reads 5.3-5.6 px R-B shift at those edges against iOS 1.1-1.2 (iOS rests on 16-19 edges per frame, so its level is
  loose), so a split persists away from the rim; it does not show the rim added nothing to the 3.7 px under the whole lens, which
  uses different edges. Tooling only, desktop replay.
  Default look changed: none. [Evidence](../review/atlas/scoring-tools-2026-11-07/README.md).
- Calm taps that land on the first or last tab now meet an end wall: the lens's leading end is pushed back once it passes 0.03 bar heights
  past its resting end (a soft limit, not a clamp: a two-slot tap on a three-tab bar stops about 0.055 bar heights past it, asserted with a 0.5 px tolerance), so it stops where iOS's does instead of running 8-10 px past it. The pigment timing is unchanged
  (the tap's appearance reads the spine without the wall), the result does not depend on frame rate, and the wall fades out
  by three slots; mirrored in the Skia and .NET Calm selectors. On docs/1, ten 0 to 2 taps read 0 at the bar's end where
  main read 20 (iOS 0), and 2 to 0 at 167 ms falls from 66.1 to 55.4 (iOS 55.3); arrival is unchanged. On 0 to 2 at 183-217 ms
  the level reads 4 levels further from iOS than before (38 against 42; both far from iOS 105.7), which belongs to #94 (superseded: the #70 plateau entry above moves that region to 110.6 / 105.7 / 49.3).
  Default look changed: Calm taps that land on the first or last tab stop at the bar's end instead of pressing about 10 px
  past it for three or four frames. [Evidence](../review/atlas/tap-end-wall-2026-11-16/README.md).
- Web/desktop: the path-field image and the placeholder field are declared premultiplied (every alpha is 255, so the
  bytes are the same), so Skia links the glass programs once instead of twice: heavy programs (over 15k characters, all links counted) 5 to 3 and 49 to 46 in all on
  `/#material3`, 6 to 4 and 36 to 33 on Atlas Studio. Desktop render of docs/1 is pixel-identical (0 of 1934 frames differ).
  Load time was not re-measured, so no saving is claimed; the wide-input material variant is still a second program (#78).
  Default look changed: none.
  [Evidence](../review/atlas/web-demo-one-program-2026-11-15/README.md).
- Custom-path panels: the distance field builds about 2.1-2.35x faster again on the desktop JVM, paired with the
  previous build (1080 x 720 px: 22.8 to 10.1 ms p50) and allocates 78-82% less, with byte-identical fields. One packed
  transform now covers both sides of the outline and stops just past the encoded band; above a 1020 px half-span it
  falls back to the whole-layer transform. If a desktop or web mask cannot be read back, there is now no field rather
  than a blank one. The algorithm came from a supervised agent trial and was reviewed and ported. Desktop JVM only;
  Android byte-identity is argued from source and compiles, device check pending (#81).
  [Evidence](../review/atlas/pathfield-narrow-band-2026-11-09/README.md).
- Web demo: a first visit's wait is shader compilation, not the download (Chrome, integrated GPU: ready after 11-17 s,
  ~10-13 s of it three glass programs linking; a repeat visit is ready in 1.2 s). The loader says so in its first text, and after 6 s
  names the wait: "Still downloading the demo" until the app has started, then "Still compiling the glass shaders ...", and `tools/measure_web_demo_shaders.mjs`
  times each program link. Fewer or cheaper programs is the real fix and is not in this change (#78).
  [Evidence](../review/atlas/web-demo-shader-compile-2026-11-07/README.md).
- Custom-path panels (a star, a blob, a `GenericShape`): the distance field builds 16-41% faster on the desktop JVM
  (1080 x 720 px: 53.1 to 31.2 ms p50, paired with the previous build), by not visiting the layer's far interior,
  where the field saturates anyway, and not revisiting seed pixels. The fields are byte-identical (59 cases against
  the upstream algorithm). Desktop JVM timing only; no Android or frame-rate claim (#81).
  [Evidence](../review/atlas/pathfield-bounded-2026-11-07/README.md).
- Tab bar (Calm): a tap across two tabs reaches its tab sooner: within 6 ms of iOS on docs/1 (was 39 ms late); JGEY2190
  is still 65 ms late (was 98). One-tab taps are unchanged. The pill's level through the tap is not closer to iOS's
  overall (#70 stays open). [Evidence](../review/atlas/two-tab-tap-2026-11-02/README.md).
  - Default look changed: Calm taps across two tabs reach the tab within 6 ms of iOS on docs/1 (was 39 ms late); timing only.
- New, off by default (on by default since 24 December, with a lower floor: see #250 above): `LocalGlassAdaptiveQuality`. Provide `true` above `LiquidGlassTheme` and, on Android, the theme renders its
  glass at a lower resolution while frames are being missed (×0.75 a step, floor 0.5 of its `renderScale`), and returns
  after 3 s without a missed frame. A step waits for the glass to be still, so it never cancels a gesture. Off by default;
  the desktop and web do not adapt yet (#118). [Evidence](../review/atlas/adaptive-quality-2026-11-02/README.md).
- Tab bar (Calm): beside an accessory that yields to the lens (`GlassTabBarAccessory.yieldsToLens`), the held lens on the
  next tab leans toward it and grows into it, as iOS 27's does, instead of stopping short with a neck and a gap (IMG_6756
  35.5 s: left edge 602 against iOS 605, main 585). The sample drops its lens-to-button neck. No public API change (#107).
  [Evidence](../review/atlas/lens-over-search-2026-11-01/README.md).
  - Default look changed: only beside a `GlassTabBarAccessory.yieldsToLens` accessory: the held lens's left edge reads 602 against iOS 605 (was 585).
- Tab bar (light Calm): the held lens is clear to its lower rim and its shadow sits lower, lighter and longer, as iOS's
  (rows 640-684 below the lens: 3.43 levels rms against IMG_7049, was 7.18) (#104). [Evidence](../review/atlas/light-lens-shadow-2026-11-01/README.md).
  - Default look changed: light Calm held lens, rows 640-684 below it: 3.43 levels rms against IMG_7049 (was 7.18).
- Tab bar (light Calm): the held lens's outline is a grey line as on iOS (top rim 227 against iOS 226), not a faint
  near-white one (245) (#128). [Evidence](../review/atlas/light-held-outline-2026-11-01/README.md).
  - Default look changed: light Calm held lens outline top rim 227 (iOS 226), was 245.
- Tab bar (Calm): a thrown lens stays milky as it lands, as iOS's does, instead of clearing about 80 ms early (docs/2
  8.62-8.84 s: 5.2 levels rms, was 9.1) (#111). [Evidence](../review/atlas/landing-lift-2026-11-01/README.md).
  - Default look changed: Calm thrown lens on landing, docs/2 8.62-8.84 s: 5.2 levels rms against iOS (was 9.1); it stays milky about 80 ms longer.
- Tab bar (Calm): a held lens that travels sweeps the icons it passes round its caps, as iOS's does, instead of carrying
  them nearly unbent to a hard edge (LOLL8185 21.4 s). Its caps mirror over the full band (1.0) while it moves; taps keep
  0.3. The landing label also holds better (docs/2: 825 label px, main 546, iOS 854) (#121).
  [Evidence](../review/atlas/held-cap-mirror-2026-11-01/README.md).
  - Default look changed: Calm held lens caps mirror over the full band (1.0, taps keep 0.3) while it moves; landing label on docs/2 825 px (was 546, iOS 854).
- Tab bar (light Calm): the bar's top ~45 px read a few levels darker than its body, as iOS's do (IMG_7049: 240-241
  against 245), instead of evenly bright (0.85 levels rms down the bar, was 3.15). Light `Calm()`'s own bar only; no public
  API changes, and the search button and other styles stay even (#128).
  [Evidence](../review/atlas/light-top-shade-2026-11-01/README.md).
  - Default look changed: light `Calm()` bar's top ~45 px read 240-241 (iOS) instead of 245; 0.85 levels rms down the bar (was 3.15).
- Tab bar (light Calm): the bar's shadow is a faint band straight below it, as iOS 27's is, not a soft halo. The gap to
  the search button stays white (255, as iOS; was 251) (#128). [Evidence](../review/atlas/light-bar-shadow-2026-11-01/README.md).
  - Default look changed: light Calm shadow is a faint band below the bar, not a halo; the gap to the search button reads 255 (was 251).
- Tab bar (Calm): a thrown lens no longer cuts the label it lands on. Where Calm widened the held lens's mirror band
  (`GlassCalmLensBand`), the band narrows where its rim faces down, restoring the label (docs/2: 724 blue label px against
  457, iOS 854). Fringes move nearer iOS's on docs/2 and IMG_6756; LOLL8185's long-drag fringes, already below iOS's,
  weaken further (0.66 to 0.50 of iOS). Other styles keep their band (#94, #111).
  - Default look changed: Calm thrown lens keeps its label: 724 blue label px on docs/2 (was 457, iOS 854); LOLL8185 long-drag fringes 0.66 -> 0.50 of iOS's.
- Sample: the Calls and Contacts glyphs' figures are holes, as iOS's `.fill` symbols are, so the pill or the lens
  shows through them (IMG_7049 held on Contacts: (208, 234, 255) against iOS (249, 254, 255), was a painted
  (0, 79, 166)) (#129). [Evidence](../review/atlas/glyph-cutouts-2026-11-01/README.md).
- Tab bar (Calm): a perfectly still hold, such as a held mouse button or a replayed press, forms its lens again. Since
  the hold threshold (#133), the frame loop could fall asleep in the step the press became a hold, before the lens
  started to form, leaving the bar swollen and the lens unformed until the finger moved. Fixed in Compose and in
  the Skia and .NET selectors. Found replaying docs/2 5.39-5.80 s.
- Tab bar: in right-to-left layouts the selector rests on the tab you tap, not the mirrored one. Shared-width bars are
  drawn mirrored internally, so press, drag and fling land on the drawn tab, and screen readers keep the logical order (#161).
- Tab bar (dark Calm): the resting bar's rim dims toward and through its rounded ends, as iOS 27's does, instead of
  running at full brightness into the caps (IMG_6756: 3.1 levels rms against iOS, was 8.4) (#109; refined by the two #109 and #202 entries at the top).
  [Evidence](../review/atlas/cap-rim-fade-2026-11-01/README.md).
  - Default look changed: dark Calm bar rim at the caps: 3.1 levels rms against iOS (was 8.4, IMG_6756).
- Accessibility: `LiquidGlassTheme`'s `reduceTransparency` and `increaseContrast`, and `GlassTabBar`'s `motionEnabled`,
  now default to the platform's settings: Android's Remove animations and (API 34+) contrast level, and the web's
  `prefers-reduced-motion`, `prefers-reduced-transparency` and `prefers-contrast`. Explicit values still win (#115).
  [Accessibility](../docs/accessibility.md).
  - Default look changed: apps on a platform with Remove animations, a raised contrast level (API 34+) or the web's `prefers-*` settings now render with reduced transparency, higher contrast or no motion without passing anything; no pixel levels scored (not scored). Pass explicit values to keep the earlier behaviour.
- Tab bar (Calm): a tap's moving selector rises into a glass lens (formation about .74, was .25) and returns to
  the pill on arrival (#120). Tap travel speed is unchanged: re-measured against four iOS taps, main's timing is
  already the closest (39 ms rms) (#123).
  [Evidence](../review/atlas/tap-transit-2026-10-27/README.md).
  - Default look changed: Calm tap selector formation about .74 (was .25); tap travel timing unchanged (39 ms rms).
- Tab bar (Calm): the bar's own press swell waits 75 ms of frame time, so a tap no longer swells the bar and a
  hold's swell starts and rises within a frame of iOS's (IMG_6756) (#106).
  [Evidence](../review/atlas/bar-press-onset-2026-11-01/README.md).
  - Default look changed: Calm bar press swell starts after 75 ms of frame time, so a tap no longer swells the bar.
- Tab bar (Calm): ink seen through a held lens brightens by about 22 levels, as iOS 27's does, and lets go over
  0.35 s after the lift (#105). [Evidence](../review/atlas/held-ink-lift-2026-11-01/README.md).
  - Default look changed: Calm ink through a held lens is about 22 levels brighter, released over 0.35 s.
- Tab bar (Calm): a selection haptic ticks on a tap and for each tab a held lens is dragged into, through
  Compose's `LocalHapticFeedback` (provide your own to silence it) (#116). See [Haptics](../docs/tab-bar.md#haptics).
  - Default look changed: Calm taps and held-lens tab changes tick a selection haptic by default (no pixel change; not scored).
- Tab bar (Calm): a still press forms its lens only once it becomes a hold (110 ms), then rises over about 190 ms.
  A still release keeps the lens 35 ms and loses it by about 75 ms, not 330 ms. That also removes the bar's
  6 px dip under the lens. Measured against IMG_6756's three holds (#106).
  [Evidence](../review/atlas/press-release-timing-2026-11-01/README.md).
  - Default look changed: Calm still press forms its lens at 110 ms and rises over about 190 ms; a still release keeps the lens 35 ms and loses it by about 75 ms (was 330 ms); the bar's 6 px dip under the lens is gone.
- Tab bar (Calm) and shaders: eliminated green and black comb streaks during tap transits and fixed channel crush at the lens rim. In `GlassContentShaderSource.kt`, chromatic split `delta` scales with `abs(shift)` rather than applying full static band displacement along straight runs, and `glassSelectorMaterial` scales transit ink dispersion by `GlassSelectorInkSplitShare`. Outward chromatic displacement is bounded symmetrically by recorded margin (`-maxOutward`), preventing transit channels from sampling outside the bar while preserving legitimate outward held refraction and exact grayscale neutrality across all channels when dispersion is zero. Port shaders and selector fixtures updated across all platforms (#124, #108).
  [Evidence](../review/atlas/comb-streaks-2026-10-27/README.md).
  - Default look changed: green and black comb streaks during Calm tap transits are gone, and rim channel crush is clamped in every shader that uses the content shader; not scored in levels (not scored).
- Tab bar: at large text sizes (font scale 1.5 and above), holding a tab shows it magnified in a centred platter,
  as iOS's Large Content Viewer does; a tap does not (#145). See [Accessibility](../docs/accessibility.md#large-text-the-large-content-viewer).
  - Default look changed: at font scale 1.5 and above, holding a tab shows it magnified in a centred platter (a tap does not); not scored (not scored).
- Tab bar: a keyboard-focused tab draws a focus ring (2 dp, system blue, with a dark hairline); pointer input never
  shows it (#117). See [Keyboard focus](../docs/tab-bar.md#keyboard-focus).
  - Default look changed: a keyboard-focused tab draws a 2 dp system-blue ring with a dark hairline; pointer input never shows it.
- Tab bar (Calm): with a mouse or trackpad, the tab under the pointer lifts (its content grows 6%, authored) and settles
  when the pointer leaves; touch never hovers (#117). See [Pointer hover](../docs/tab-bar.md#pointer-hover).
  - Default look changed: Calm tab under a mouse or trackpad pointer lifts 6% (authored); touch never hovers.
- Tab bar: the focus ring no longer appears after a touch or a synthetic press on desktop, where the input mode
  stays Keyboard: a pointer press hides it until the next key (#117 follow-up; every desktop touch replay showed it).
- Sample (Phone scene): Calls carries iOS's red count badge, a 23 pt disc measured on IMG_6756 (#99); the replay
  draws it with `+badge` only. The tab content sits 1 dp lower, dark unselected ink is (249,249,249), the search glyph
  is 6 % smaller and lighter, and the light palette takes iOS 27's grey ink and (0,132,250) accent (#110).
  [Evidence](../review/atlas/sample-parity-2026-11-01/README.md).
- Tab bar (Calm): held bar growth and lens geometry calibrated against iOS 27 measurements (#93). The held lens
  height ratio is 1.183 (was 1.20), lowering the crown by 2 px to row 436 (height 220 px) and reducing bottom
  overhang h from 13.7 px to 12.3 px (matching iOS IMG_6756). Held lens width on Keypad expands towards ~350 px
  (was ~335 px). In dark appearance, the lens cleanly overlaps the search button without necking or bridging,
  and the soft grey disc on Pixel 7 light is eliminated.
  [Evidence](../review/atlas/held-bar-geometry-2026-10-28/README.md).
  - Default look changed: Calm held lens height ratio 1.183 (was 1.20), crown 2 px lower at row 436, bottom overhang 12.3 px (was 13.7); held lens width on Keypad ~350 px (was ~335).
- Tab bar (Calm): during fast back-and-forth scrubbing (video 2 18.7–22.0 s), the held lens no longer
  overshoots its steady-state strain or crushes to half height (103 px against a 590 px flattened width).
  Rapid direction reversals decay accumulated strainDrive and suppress the scrub target, maintaining a
  minimum lens height of ~139 px (160 px at 20.0 s vs 102 px previously) and relaxing towards the
  unstrained ~370 × 186 px full-height travelling capsule (#119).
  [Evidence](../review/atlas/scrub-flattening-2026-10-27/README.md).
  - Default look changed: Calm held lens during fast scrubbing keeps a minimum height of ~139 px (160 px at 20.0 s against 102 px before).
- Free buttons / search accessory: press flash, upright pull, and see-through overlap (#125).
  Touch-down on the search button dims the glyph to ~0.50 alpha for 1 frame (16–33 ms) and recovers
  over 50 ms (internal free-button feedback). Diagonal pulls preserve an upright
  oval without tilting the body 20° or shearing the glyph (internal free-button deformation;
  shear term strictly zero). When pushed against the tab bar, the bar end shows through the button's
  translucent glass with a moving contact shadow, eliminating the dark ghost at rest.
  [Evidence](../review/atlas/search-button-2026-10-28/README.md).
  - Default look changed: free buttons and the search accessory: glyph dims to ~0.50 alpha for one frame (16-33 ms) on touch-down and recovers over 50 ms; a diagonal pull stays an upright oval (was a body tilted 20 degrees); the bar end shows through the button on overlap.
- Tab bar (Calm): the held lens's outline is a squircle, not a capsule: it blends .7 of the way toward a
  superellipse with n = 3, the shape iOS's held lens fits, so its top runs flatter and its shoulders squarer. The
  resting selector stays a capsule. The ports draw the same outline (#93).
  [Evidence](../review/atlas/lens-squircle-2026-10-26/README.md).
  - Default look changed: Calm held lens outline blends .7 toward a superellipse with n = 3 (was a capsule); the resting selector stays a capsule.
- In-app glass (`GlassStyle.inApp`, `toolbar`) uses the measured resting-corner map by default: its caps and round
  buttons fold in what lies beyond them as iOS's do (#97). The tab bar keeps the legacy map.
  [Evidence](../review/atlas/inapp-rest-map-2026-10-26/README.md).
  - Default look changed: `inApp` and `toolbar` caps and round buttons use the measured resting map (fitted on 190 landmark pairs of iOS 27's Photos toolbar) instead of the legacy map; not scored in levels (not scored). Superseded in the outer band by the #202 rim-band entry at the top.
- Tab bar (Calm, dark): the resting bar's rim line is as bright as iOS's, 98/88/65/45 inward against 99/79/63/45
  (was 70/66/55/44, a halving fitted in the superseded colour space) (#96).
  - Default look changed: the dark Calm bar's rim line 98/88/65/45 inward (was 70/66/55/44; iOS 99/79/63/45).
    Superseded in part: the recorded dark `Calm()` bar now reads 100/84/63/45/40 (iOS 99/79/62/45/41) after the one-pixel outline ramp
    (#202, top of this list), and its caps dim and glint as in the #109 entries.
- Material 3: `DropdownMenu`'s corners are 34 dp, as iOS 27's menu (~100 px at 3x); they were 24 (#102).
  - Default look changed: `DropdownMenu` corners 34 dp (was 24).
- Sample: the Phone scene's selected ink is iOS 27's blue, (8, 151, 255) in display colours (was (54, 156, 254)) (#99).
- Sample: the held lens joins the search button through a 24 dp neck (was 12), the shallow notch iOS shows
  (#93). [Evidence](../review/atlas/search-neck-2026-10-26/README.md).
- Tab bar (Calm): the held lens's outline is a bright line at the top and bottom and a dark step at the
  sides, and its inner glow falls off within a few pixels, as iOS's does; it drew a grey ring all round and a
  glow 15 px deep (#92). [Evidence](../review/atlas/rim-outline-2026-10-26/README.md).
  - Default look changed: Calm held lens outline is a bright line at the top and bottom with a dark step at the sides, and its inner glow falls off within a few pixels (was a grey ring all round and a glow 15 px deep).
- Tab bar (Calm): the held lens refracts and fringes like iOS's. Its rim band is back to the body's own
  (1.1, was 0.3; the held lens only: resting capsules and round buttons are the #202 rim-band entry at the top) and its map has no seam at half the band, so the bar's edge bends into the rim as a
  crescent instead of a straight second outline, and content near the rim no longer breaks apart. The
  colour split follows the shift, a thin spectral rim runs along the outline, and both grow with motion.
  A tapped selector stretches its ink into the rim in transit again (a narrow stretch, not the full-band
  mirror). Fringe energy per touch is 0.9-1.4x iOS's on four of five recordings (was 0.01-0.03x)
  (#73, #77, #92, #94). [Evidence](../review/atlas/fringe-refraction-2026-10-26/README.md).
  - Default look changed: Calm held lens: rim band 1.1 (was 0.3); fringe energy per touch 0.9-1.4x iOS's on four of five recordings (was 0.01-0.03x).
- An [iOS parity audit](../review/atlas/ios-audit-2026-10-26/README.md) lists 102 remaining differences by
  state, filed as #92-#104.
- Custom-path fields: a change of size alone is now built off composition, on
  `Dispatchers.Default`, and the panel keeps its previous field until the new one is ready; resizes
  during a build are conflated to the latest and a pending build is dropped when the panel leaves. The
  first field, a field replacing an empty one, and any change of shape, padding, band, density or
  direction still build during composition, so no frame draws the wrong outline or none. Fields stay
  bit-identical; the build's own cost is unchanged. On Wasm the background dispatcher is the main
  thread (#81). [Evidence](../review/atlas/pathfield-off-composition-2026-10-24/README.md).
- Web demo: both WebAssembly downloads (Skia's runtime and the app) start with the page instead of
  after `atlas.js` has loaded and run, only in browsers with WebAssembly GC. Skia is ready 0.34-0.35 s
  sooner on emulated 4G and the same unthrottled (Chromium, software GL, medians of 5 cold runs);
  the transfer and the failure states are unchanged. `tools/measure_web_demo.mjs` records page-clock
  marks; `tools/web_demo_states.mjs` forces the loader states (#78).
  [Evidence](../review/atlas/web-demo-load-2026-10-24/README.md).
- Material 3: `Slider` and `RangeSlider` fills follow the thumbs right to left; the track was drawn
  unmirrored, so in RTL layouts the fill grew from the left edge, away from the thumb (#89).
  [Evidence](../review/atlas/material3-slider-rtl-2026-10-24/README.md).
  - Default look changed: `Slider` and `RangeSlider` in right-to-left layouts only: the fill grows from the thumb's side (was from the left edge); not scored in levels (not scored).
- Custom-path fields build about 15% faster (paired desktop JVM benchmark, phone-width and larger
  panels), with bit-identical output: the distance transform no longer calls a closure with a bounds
  check per neighbour, and the mask is read from packed pixels instead of a `Color` per pixel (#81).
- Compose: release nested-theme recording views when their last consumer changes settings,
  leaves composition or is abandoned; shared active consumers keep receiving backdrop updates (#80).
- Skip custom-path field generation without shaders and reuse bounded distance-transform scratch
  buffers. Full-resolution geometry and odd-pad alignment are preserved; computation is still
  synchronous. Correct the half-resolution documentation and add an opt-in allocation probe (#81).
- Key and build remembered path fields from the same whole-pixel size and exact recording-grid
  padding so equal padded dimensions cannot reuse stale geometry. Preserve fractional padding at
  reduced render scales to match the shader's origin; style changes within a grid bucket reuse
  the field (#82). Cap retained transform buffers at 256k pixels (~4.25 MiB); oversized builds
  use temporary buffers (#81).
- Verification and measurement limits:
  [Compose cache/field evidence](../review/atlas/compose-cache-field-2026-10-20/README.md).
- Material 3: the `Slider` and `RangeSlider` tracks run under the thumb's whole travel, as iOS's do.
  They stopped half a thumb short of each end, so the thumb hung past the track. The showcase's mini
  player keeps its controls clear of the card's edge and shows a pause glyph while playing, and its
  hero cover is capped at 280 dp on wide windows, where it filled the screen with sky (#79).
  [Evidence](../review/atlas/material3-polish-2026-10-20/README.md).
  - Default look changed: `Slider` and `RangeSlider` tracks run under the thumb's whole travel (they stopped half a thumb short of each end); superseded in size by #205 above (4 dp track); not scored (not scored).
- Android: the first tab bar tap after install no longer stalls for one 326-352 ms frame on a Pixel 7
  (67-91 ms now). The selector's record pad followed its deforming body, so its layers were reallocated
  mid-gesture and the first frame at a new size compiled a new GPU pipeline for the glass shader; the pad
  is now held at its largest (the body's pad only: a fuse's neck margin is never held, so a
  long press that joins the trailing button does not keep a fused-size layer). Cold start is unchanged. The library baseline profile is removed: it showed
  no measurable gain before or after this fix (#71).
  [Evidence](../review/atlas/first-tap-fix-2026-10-20/README.md).
- Web demo: a loader shows from the first paint instead of a black page while the 4.5 MB download and
  the first visit's shader compilation run; a browser without WebAssembly GC, a failed download or a lost
  graphics context is reported on the page. The docs load each embedded demo lazily, as it approaches the
  viewport (#78).
  [Measurements](../review/atlas/web-demo-load-2026-10-20/README.md).
