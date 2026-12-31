---
description: "What has changed in liquidglass, how it was checked against iOS 27, with pictures, and what is still open."
---

# Development status and visual guide

Updated **1 January 2027**. The latest release is 1.0.0, the first with a [compatibility promise](compatibility.md); the next one is 2.0.0, which is being prepared and is not yet tagged or published ([migrating](migrating-to-2.md)). The entries below dated after 20 October are not in any published version.
Full iOS parity is not established: the measured differences are open as issues (#70-#73). The owner
accepted the navigation selector on 20 October. Historical
research remains available; this page identifies which later changes supersede its implementation.

## Sharp glass under a finger on slow Android phones (1 January)

- **Changed:** while a bubble travels, or a sheet or menu opens, Android draws the page and the glass at rest once and keeps them, and a held bubble's light is one draw ([figures and method](performance.md#glass-that-stands-still-while-a-bubble-travels-1-january)).
- **Changed:** only glass that moves takes the lowered resolution, a small piece such as a pressed button keeps its own (it is given at least 50 000 pixels), and a larger one is sharp again
  150 ms after it stopped, also while the finger stays down. One scale for the whole theme made every piece on the screen soft at the first touch, and kept a menu soft for as long as a finger rested on it.
- **Changed:** the resolution goes below 0.5625 only on a phone that stays under 20 frames a second. Every threshold is **authored**. A phone between 20 and 60 now keeps sharper glass at fewer frames;
  the realme RMX3939 and the Android 14 tablet, whose earlier figures are in this page and in the limitations, were **not measured again**.
- **Demo:** round and word buttons are 44 dp high with 17 sp words, icon lines 2.1 dp, and the tab bar's icons 22 to 26 dp with the moon and star filled: **measured** in iOS 27.4's Clock, Settings and
  Safari on an iPhone 13, in the dark. The chips have no counterpart there and take the word button's size (**authored**). Menu rows, alerts and sheet headers still differ ([#276](https://github.com/shayann07/liquidglass/issues/276)).
- Judged by the project owner on a nubia Z2473 and a Pixel 7. He found the search and scrolling jerky first and good after the next change.
- **Changed:** a panel that opens is lowered by late frames during its first second, a closing menu is drawn once and faded, and a scroll edge's strip is mixed once a frame on Android
  ([figures](performance.md#glass-that-stands-still-while-a-bubble-travels-1-january)). **Not matched:** scrolling a list under glass still drops frames on the nubia (median 18 ms, now and then 60).

## Hold-and-slide menus, step dots, the scroll edge and a drawer (31 December, evening)

- **New:** `Modifier.opensMenu` on a menu's button: a finger held on it for 0.3 s opens the menu, slides on to an item and picks it by lifting. The wait is
  **authored**; it could not be measured on an iPhone. Tested on the desktop and with injected touches
  on a Pixel 7 (each case five times): holding, sliding on to an item, lifting beside the menu, taps, and swipes that begin on the button. With a wait
  of 0.2 s, as it was then, the menu was first seen 222 to 233 ms after the first frame that shows the press. Opening it costs the same frames as a tap: median 15.7 ms against 16.1 at 90 Hz, p90 34 against 29.
  Rows of the app's own in a menu, such as the demo's switches, are not items: they take no light and are not picked by sliding.
- **New:** a `Slider` or `RangeSlider` with `steps` has a dot under its track at each step. **Measured** on iOS 27.4 in the dark: 3 pt wide, 8.5 pt below the
  track's middle, white at .12. The light theme's black at .12 is **authored**.
- **Fixed:** on the desktop and the web `glassScrollEdge` blurred less than its numbers say. Its edges are now 4.51, 3.79, 2.92, 1.68 and 0.63 px wide at five
  heights where iOS 27 **measured** 4.4, 3.9, 3.0, 1.5 and 0.4 (3.96, 3.15, 2.22, 1.15 and 0.35 before). The glass itself uses the same conversion there; it was
  fitted with it and is unchanged.
- **Fixed:** glass laid over a whole `Scaffold`, an open drawer for one, was blurred and faint where it covered the top bar, and the bar's button and title lay over it.
  Tested on the desktop only. The button of a bar beside an open drawer is dimmed less by its scrim than the page (.87 against .66): open.
- **Fixed:** the light on a menu's row stayed behind when the menu scrolled. A small bar's title stands 12 dp from the round button before it (2 dp before).

## Title, menu, slider, tile text and tab bar height (31 December)

The last changes chosen for 2.0.0. The slider's and the title's nearby tests passed on the desktop renderer; the menu, tile text and bar height have
tests whose result is not reported here until the full run. A picture exists for the title only. **Not checked** on a phone, and no
iPhone was recorded again.

### Top bar titles over glass cards

- **Fixed:** in our `Scaffold`, glass cards scrolled under one of our top app bars (iOS layout) are blurred and faint under it, so the title stays readable, small,
  medium and large. It covers cards, glass containers and segmented controls. At rest nothing changes, and content that is not glass is drawn as
  Material draws it. The app's own floating glass placed under the top bar inside a `Scaffold` does so too.
- **Measured** on iOS 27.4 (iPhone 13, stills of a Settings list under its bar): content keeps about .25 of its strength in the dark and .17 in the light,
  from the bar's lower edge at once, and is blurred by 1.3 to 1.7 pt there, about 4.7 (dark) and 4 pt (light) at the title and up to 6.7 and 4.7 above it.
  Ours has the measured strengths and the title's blur over the whole bar. iOS's thin line at the bar's edge and the ground behind its bar are left out.
- **Authored:** the 64 dp of room for the shadow, and on Android before 12, which cannot blur, a fade over 16 dp instead.
- **Not covered:** custom top bars and bars outside our `Scaffold`. **Not checked:** collapsing and collapsed Medium and Large bars with a
  `scrollBehavior`, large font scale, a small `expandedHeight`, a list that also has `glassScrollEdge`. Its cost was not timed.

![Glass cards under a top bar, light and dark](https://raw.githubusercontent.com/shayann07/liquidglass/main/review/atlas/last-changes-2026-12-31/title.png)

### The menu

- **Changed (behaviour):** `DropdownMenu` covers its button instead of opening below it ([migrating](migrating-to-2.md#a-menu-under-a-text-field)).
  **Measured** on iOS 27.4: the menu's top is the button's top, within 3 px. Ours is there too: the default `offset` is 0 (4 dp before).
- **Changed:** the menu keeps the page's colour. **Measured** on iOS 27.4 over a coloured picture, one clip in each appearance: it keeps 0.895 (dark) and
  0.818 (light) of the blurred page's colour; a second light still read 0.866. Ours uses 0.9 and 0.82. Dark has no second ground.
  **Authored:** how it changes over the Tint Amount.
- **Changed:** a finger can go down on an open item and slide; the row under it is lit and lifting picks it. The press ripple is left out. A menu that
  scrolls keeps the drag for scrolling.
- **Not matched:** the menu's horizontal place stays Material's start edge (iOS centred it on the button in the one case recorded); the whole dark panel does not brighten under a finger as the iPhone's does. The
  sheet's colour was not measured and its material is unchanged.

### The slider's bubble

- **Changed:** a held slider's bubble no longer waits: it was 30 ms after the press. Measured in the desktop test clock, **not on a phone**: first seen
  at 48 ms (was 80). The iPhone's pictures, read again under the same rule, first change at 40 to 49 ms, and show clear glass at 56 to 77 ms. The
  iPhone's figure includes its own input-to-screen time, ours does not.
- **Authored:** a finger that goes more than 3 dp up or down, further than along, in its first 64 ms is taken for a scroll and lifts nothing, unless no scroll has taken it 100 ms later. Only sliders
  without stops; the switch and the segmented control still wait 175 ms.
- **The cost:** a finger that rests on a slider and then scrolls sees a lens come and go.

### Words on see-through tiles

- **Fixed:** on glass that blurs nothing, such as a Control Center tile, where neither black nor white reads on both the darkest and the brightest
  part, the words take the one that reads on most of the glass, so they no longer stay black on a mostly dark tile. The rule is ours; no iOS rule for it
  was measured. A tile half dark and half bright has one colour only, and part of it can read badly. A dark tile keeps white
  words, in the light theme too, unless black is clearly better. Regular and clear glass are not changed by it.

### Tab bar height

- **Changed:** the `Calm()` tab bar, dark and light, is 62 dp tall (64 before), so its resting pill is 54 dp and its held lens 72 dp high.
  **Measured** on iOS 27.4: the Clock app's bar is 62 pt and its held lens 72.7 pt. A style built with the constructor keeps 64.

The ports have none of these changes.

## Cards under a Scaffold's bars (31 December)

- **Fixed:** in our `Scaffold`, the glass cards of a scrolled list were drawn over the top bar, the navigation bar and the floating button. The bars are now
  drawn over the content's glass, and a small or centred top bar title stays over it. It was so in 1.0.0 too.
- **Not covered:** a bar's own content that is not glass, and bars outside our `Scaffold`. Medium and large titles are covered since the fade above.
- **Verified** by tests on the desktop renderer. **Not verified:** on a phone. What it costs was not measured.
## A dragged switch, and settings around a `Scaffold` (31 December)

- **Fixed:** a dragged switch's track takes the other side's colour as the knob reaches it, in 0.23 s; `onCheckedChange` is still called once, on release.
  **Measured** on iOS 27.4 recordings, dark and light: not at the middle, and before the finger lifts. **Authored:** the curve, and the colour coming back when
  the knob reaches the first end again (no recording has that). Checked in desktop renders, not on a phone.
- **Fixed:** a glass `Scaffold` dropped an app's Reduce Transparency, Increase Contrast, default glass, container spacing and render scale set on a theme
  around it. A nested theme now keeps what it is not given. Checked by desktop render tests, not on a phone.

## The held lens on a switch, a slider and a segmented control (31 December)

- **Changed:** what a finger holds on these controls no longer wears the tab bar's rim. It bends the track about 3 pt at its rim on a band about 20 pt wide,
  carries a soft shade inside its top, a thin neutral line of light along the top and bottom, a dark line at its ends and its own shadow. The tab bar's
  lens is unchanged: of 143 pictures of it, only the segmented control's differ.
- **Measured** on stills of held controls in iOS 27.4's Settings, both appearances: the bend, the light it adds to what is under it, the shade and the shadow.
  **Fitted** to those readings: the curves. **Authored:** where the inward bend starts to fade toward the middle.
- **Compared** in desktop renders against the same stills, not on a phone.
- **Left:** the shadow under a switch's lens is within 2 levels of iOS's, but the dark line at its ends lies about 0.7 pt inside iOS's; a slider's line is
  about 1 pt thinner than iOS's under the lens's round ends; iOS's segment lens has a faint colour fringe, ours none. A word under the rim of a segment's
  lens on its way to a tap smears, as it did before.
- [Our pictures before and after](https://github.com/shayann07/liquidglass/blob/main/review/atlas/controls-2026-12-31/README.md), with the dialog, the tooltip and solid glass.

## Reduce Transparency, the tooltip and the hold, measured (31 December)

- **Changed:** Reduce Transparency at its full setting makes bars, buttons, panels, menus, dialogs and sheets solid, and their text is judged against that
  colour. A tint the app gave stays. A lens, a tab bar's selector and a control's thumb keep their glass. Below the full setting nothing changes.
- **Measured** on an iPhone 13 with iOS 27.4: those surfaces are solid, 20 of 255 in dark and 255 in light, the same over black, white and stripes; a held
  switch, segment and tab bar lens stay clear.
- **Changed:** a Material 3 tooltip is there at once and leaves with a 340 ms fade. iPhones have no tooltips: **measured** on the date picker's bubble, the
  nearest relative.
- **Changed:** a Material 3 dialog comes down from 1.2 of its size as it fades in, leaves by fading alone, and dims a dark page by .48 (light stays .2). It
  takes 0.35 s each way; it was 0.26 s in from 92 % and 0.15 s out. **Measured** on the iOS 27.4 system glass alert.
- **Changed:** a held slider's bubble does not wait after its press, a switch's and a segment's waits 175 ms (the lens is first seen about 200 ms after
  the touch). It was 80 ms for all. **Measured** on pages that scroll: a switch about 195 ms, a slider 40 to 49 (read again; see the slider above). A segment takes the switch's figure. **Inferred**, not measured: on iOS a switch that does not scroll comes up
  sooner; here it waits the same.
- **Not done:** the held lens's rim under Reduce Transparency (iOS drops its fold) and the faint light line iOS keeps along a solid's lower edge. The ports
  keep their earlier Reduce Transparency.
- **Not verified:** on a phone.

## A menu's corner and a dark switch's off track (31 December)

- **Changed:** Material 3's `DropdownMenu` has 32 dp corners (34 before), **measured** twice on the pull-down menu of iOS 27.4 (31.1 to 31.6 pt, and 32 pt).
- **Changed:** in a dark theme the track of a switch that is off is see-through, (235, 235, 245) at 0.30 (opaque (90, 90, 94) before). **Measured** on iOS 27.4: it reads
  (101, 101, 105) on a card of 44 and (90, 90, 94) on a page of 28. The light theme is unchanged.

- **Changed:** the dark `Calm()` tab bar, while it is held, is 10 levels of 255 lighter all over (13 before) and has a light round the finger, 14 levels at its
  middle, falling off as exp(-(r / 90 dp)^2). It comes and goes with the hold. A tap does not show it and lifts the bar by 13 as before, and the light theme is unchanged. **Measured** in the Clock app
  of iOS 27.4 over black: 32 at rest, 42 far from the finger while held, 56 at the finger.

## A sheet's changes in the browser (31 December)

- **Changed**, web only: a sheet keeps its glass while only its content changes; the page under it is put aside as a picture when the sheet is touched, not at the
  first step of what the touch sets off; and one more thing under way no longer has the page drawn again.
- **Measured** on an iPhone 13 (iOS 27.4, Safari, the web demo, touches injected over the cable): switching the sheet between Facts and Moons had 8 to 13 pictures
  slower than 34 ms in one run of four switches, now 3 to 6 in two runs of four. Tab taps stay at 17 ms a picture.
- **Measured** on a Pixel 7 (the Android demo, not changed by this): 11 ms a picture for tab taps, drags, the sheet, the same switch and a list under the bar.
- **Left:** the picture in which the page is put aside takes 50 to 140 ms, at the touch, before anything moves.
- **Known:** on iOS 27 a page opened over plain `http` runs without fast code ([limitations](limitations.md#compose-web-apps-on-an-iphone-over-plain-http)).

## Menus, dialogs and tooltips in motion (30 December)

- **Changed:** Material 3's menus, dialogs and tooltips open and close in motion (the dialog's and the tooltip's have since been replaced, above). Before, they were there in one frame and gone in one.
- **Measured** on an iPhone 13 with iOS 27.4, dark and light alike, one picture for each press: a menu hangs out of its button as a drop, grows on one spring (19.3 rad/s, damping
  0.70) 2.5 % past its size and back, and rises to its place in about a third of a second. It closes about its own middle, without a swing, in about a tenth.
- **Authored:** the fade of a menu's words (and, then, the dialog's motion).
- What closes is a picture: it takes no touches, and content that reads what the app has just set to null is not composed again.
- **Changed:** `GlassScrollEdgeStyle.Hard` is iOS 27's bar over a scrolled page, within 5 levels of it in dark (3 in the mean). Its blur, and all of it in light, are authored.
- **Tested** on a Huawei with Android 9: the Views tests, one of them in a right-to-left layout.

## One number for how clear the glass is (30 December)

- **Added:** `Glass.clarity` and `LiquidGlassTheme(clarity = …)`: 0 regular, 1 clear, -1 more solid ([how to use it](getting-started.md#regular-clear-and-between)).
- **Removed:** 25 names of old glass ([list and replacements](migrating-to-2.md#names-that-are-gone)). The library itself no longer has them either. No picture of a tab bar or control changes.
- **Changed:** `Glass.Clear` is regular glass at the clear end of iOS 27's own setting; it was a preset of its own.
- **Measured** on an iPhone 13: buttons, bars and menus at iOS's Tint Amount 0, 50 and 100. A menu stays a pure blur at every step.
- **Authored:** the straight line between the measured steps, a sheet away from regular (the menu's changes on its own numbers), how a card's frost goes, and that
  Reduce Transparency allows no glass clearer than regular.
- **Looked at** on pictures of every component at three steps, dark and light ([evidence](https://github.com/shayann07/liquidglass/blob/main/review/atlas/clarity-2026-12-30/README.md)).
- **Not verified:** on a phone.

## One bubble, at iOS's pace (30 December)

- **Changed:** the switch, the slider and the segmented control lift the tab bar's own bubble. A small one passes its size and comes back, a large one does not; a tap keeps it up until it is nearly
  there. The springs are read from iOS 27 ([the record](research/the-record.md), X.5).
- **Changed:** in a control the bubble shows nothing of the page behind the panel it lies on. On a sheet it had a bright patch inside.
- **Changed:** the words of a segmented control share a colour, unless that would cost one of them its contrast.
- **Looked at** on an iPhone 13 in the web demo: held segment and slider beside iOS's own, a tap between segments, presses of 2 seconds. A tap that also resizes the sheet runs at 40 to 50 ms a picture there.
- **Changed:** a tapped control's bubble takes in the time since the finger lifted, a tenth of a second at most. In the browser of an iPhone 13, 277 ms after
  the touch, it is 54 to 99 % across in 10 of 10 taps; without this it was under 10 % in 9 of 10 (both builds in turns, taps 4.5 s apart; iOS: about 80 %). In 6 of the 10 the first picture is already
  half way. How that looks in motion has not been judged.
- **Fixed** after an independent reading of the code: a list scrolled with a finger on a switch could flip it; a slider that got shorter while it was held lost its bubble; a half raised sheet whose content
  grew while it opened rose 157 px past its stop and dropped back in one frame; a segment, or a switch that had been carried, lifted its bubble for changes made by the app. Each has a test that fails without the fix.
- **Fixed:** a drag on a tab bar was dropped if the theme's `clarity` changed meanwhile, as when it is animated.
- **Looked at** on one Galaxy S24+ (Android 16) with injected touches, not by hand: slider, segments, a switch carried across, `clarity` from end to end. A tap between segments: 42 to 46 frames a trip, most 8.3 ms apart, one gap of 42 to 58 ms.

## Segmented controls and search fields (30 December)

- **Changed:** Material 3's segmented buttons and tab rows follow iOS 27.3's segmented control (Settings > VPN, dark, iPhone 13): 45 pt high, a plain thumb
  2 pt inside its track that becomes a clear lens of 137 x 58 pt while it is held, labels of one colour, and a press on another segment that dims its
  label to half and selects it when the finger lifts. The track and the resting thumb are plain colours; no glass is drawn for them.
- **Authored:** the split of those colours into a tint and its opacity, the light theme's colours (iOS's light control was not recorded), and how fast a label dims.
- **Changed:** a finger that has rested on glass keeps it when something within the glass, such as a text field's long press, takes the finger. A
  scroll or a drag round the glass still ends the press. The tab bar's open search field and its two buttons are interactive too.
- **Verified** by tests on the desktop renderer: carrying the thumb, a press elsewhere, and a pull on a field held for longer than its long press.
- **Not verified:** a long hold on the search field and the new thumb by finger on an iPhone or an Android phone, and the control right to left.

## The tab bar's glass (29 December, #203)

- **Changed:** `Calm()`'s bar is the measured in-app material (`GlassStyle.toolbar`) in both appearances. The earlier toolbar fit was scored over black
  and pale pages, where both read the same. The project owner chose it from pictures beside iOS 27.
- **Measured** on one still of the App Store on an iPhone 13 against a desktop render of a page with the same colours, mean difference a channel over the
  bar (red / green / blue): dark 13 / 9 / 13, was 26 / 13 / 30; light 7 / 7 / 8, was 10 / 4 / 20. Over a black page nothing changes.
- **Known difference:** over black type on a white page the dark bar reads 180 where iOS reads 174 to 177, depending on the lines under it (the earlier fit read 167).
- **Ports:** CanvasKit, npm, React Native and .NET draw the tab bar from the same exported numbers and follow.
- [Pictures before and after, and the measurements](https://github.com/shayann07/liquidglass/blob/main/review/atlas/tab-bar-grey-2026-12-29/README.md).

## The live demo in Safari on a Mac (28 December)

- **Fixed:** the demo did not start in Safari 27.2 on a Mac. The browser garbles decimal numbers in the small pass-through functions between the app and
  Skia ([WebKit bug 329421](https://bugs.webkit.org/show_bug.cgi?id=329421), fixed for Safari 27.3). The page now gives the app functions of another form,
  in every browser.
- **Verified:** Safari 27.2 with macOS 26.7.3, by turns: 7 starts out of 7 with such functions and 0 of 3 without on an Intel Mac, 3 of 3 and 0 of 3 on a
  virtual Mac with Apple silicon (GitHub's). A script dragged the tab bar in each start. Chromium: 971 of 971 functions linked.
- **Not verified:** the guide's script since it copes with other WebAssembly modules (that part has run in Chromium only), a long session, a Mac with
  Apple silicon that is not virtual, an iPhone with 27.2, Firefox.
  [What your own page needs](limitations.md#compose-web-apps-in-safari-272-on-a-mac).

## Sheets on the web, and the iPhone (28 December)

- **Fixed:** opening a sheet, menu, dialog or the search on the desktop and the web no longer draws glass on the CPU to choose a text colour. In the
  web demo that stopped the app on an iPhone.
- **Changed:** on the desktop and the web a panel's shader runs for the panel's own layer, not for the whole window.
- **Verified:** on an iPhone 13 in Safari, dark theme, with a production build ([steps, colours and limits](https://github.com/shayann07/liquidglass/blob/main/review/atlas/iphone-freeze-2026-12-28/README.md)).
- **Nearly 60:** dragging the tab bar's selection on that iPhone takes 18 ms a picture on average, some 55 a second (34 ms before the work of
  28 December). One picture in six takes longer than 20 ms. A frosted card on the page was drawn anew in every one of them; since 29 December it keeps
  its picture for a tenth of a second like all other glass there.
  A budget Android phone (Redmi Note 13) drew about 8 a second before it and has not been measured since.
- 29 December: what lies on a sliding sheet goes with it as a picture, renewed every tenth of a second. On that iPhone the sheet then takes 35 to 42 ms a
  picture on average over four openings and closings each (median 29 to 35, slowest tenth 65 to 75), where the build before it took 62 (median 57), with 85
  to 147 render passes instead of 280. At rest every pixel is the same. The first pictures of an opening still take 55 to 70 ms, and the one in which it lands 100.
- **Faster, not smooth yet:** a sheet with glass controls on it takes about 72 ms a picture while it slides on that iPhone, 262 ms before. The page under
  a panel, and the panel as its controls see it, are worked out once a frame and no longer once for every piece of glass that looks through them.
  Open and still it takes 18 to 27 ms. The glass was seen to follow the page while the page changed under an open sheet, in a desktop browser.

## Glass under a lens is worked out once a frame on Android (29 December, #250)

- **Cause:** Android keeps what a layer's effect came to for one clip area only. A bar under a held lens is drawn on the screen and again for every
  blur of the lens, so its shader ran each time. A piece's shadow had the same fault.
- **Fixed:** glass a lens borrows, and every shadow, is drawn from a layer kept as pixels. Glass no lens looks at has no extra layer.
- **Measured** by turns in one build, medians of a 1.3 s drag of the showcase's bar: a tablet (Android 14, 1200 x 1920) 34 to 22 ms between two
  pictures and 135 to 72 ms from a frame's start to the screen; a realme RMX3939 21.3 to 17.3 ms and 70 to 49 ms. The final build reads 16.6 ms and 25 ms
  on the realme, three drags. The tablet slows itself down when it is hot, and then takes 25 to 33 ms.
- **Looks the same** at rest and in the middle of the drag ([pictures](https://github.com/shayann07/liquidglass/blob/main/review/atlas/android-once-2026-12-29/README.md)).

## Search on an iPhone (29 December)

- **Fixed:** Safari gives a field its cursor and the keyboard only from inside the tap, and Compose focuses its field a few frames later. An unseen
  field takes the focus within the tap and hands it on. In the library for the tab bar's own search, and in the demo's.
- **Verified** on an iPhone 13 (iOS 27.4): one tap, then two letters typed find the planet; the build without it shows neither cursor nor keyboard
  ([picture](https://github.com/shayann07/liquidglass/blob/main/review/atlas/iphone-search-2026-12-29/README.md)).

## Small faults (29 December)

- **A crash on the desktop.** Compose's `GraphicsLayer.toImageBitmap()` draws through a canvas that nothing holds, so a garbage collection during
  that draw frees it and the process stops in Skia. The library now holds the canvas itself. A test that collects garbage without pause during the
  copy dies in Skia with the old code and passes with the new. Version 1.0.0 makes the same call where its glass turns light or
  dark with the page; it was not tried there. An app that calls `toImageBitmap()` itself on the desktop runs the same risk
  ([SKIKO-1251](https://youtrack.jetbrains.com/issue/SKIKO-1251)). The test survived over 500 collections.
- **A selected tab's label** has its own decision between black and white. The tab bar's new glass is lighter over mid tones, where black reads on
  the bar and white on the darker selection; one decision for both left the selected label at 3.5:1 in a dark theme. Held under a finger, where the
  lens is as light as the bar, it follows the bar; a tap does not change it. [Before and after](https://github.com/shayann07/liquidglass/blob/main/review/atlas/selected-label-2026-12-29/README.md),
  on the desktop; not looked at on a phone.
- Date pickers: the colours Material sets itself (days, years, labels, the typed date) are made readable on glass, except on the filled circles it
  draws. The time picker's are not.
- Text on glass aims at 4.6:1, because the glass's tone is a prediction: a light dialog over a black page read 4.45:1 at its worst pixel.
- The outline at a lowered render scale is the full-scale profile averaged over the larger pixel; it was an older, straight one. Shaders of all ports.

## A dragged bubble on budget phones (28 December)

- **Faster:** the held lens covers a twelfth of its padded frame, and its three shaders worked over all of it. Its layers are now as large as the lens
  needs, and what lies outside the lens is skipped at once.
- **Measured:** on a realme RMX3939 a drag of the showcase's bar takes 20.0 ms a frame instead of 44.4 (medians of three drags each in an open app
  compiled ahead of time, in one build that switches between the two). With `LocalGlassAdaptiveQuality` off it is 100 instead of 133. An app that was
  just installed over `adb` is not compiled yet and slower.
- **Verified:** every frame of four filmed drags is the same with and without it, joined to a search button and alone.
- **No gain** on an iPhone 13 in Safari, where the drag stays at 17 to 21 ms a frame.

## Frosted panels (28 December, #262)

- **Fixed:** a panel's frost blurs the page as far on the desktop and the web as on Android; it reached four times as far there. Merged glass
  had the same fault on every platform.
- **Changes the default look** of sheets, dialogs and the search on the desktop and the web: more of the page shows through them. A menu is unchanged.
- **Seen:** [before and after](https://github.com/shayann07/liquidglass/blob/main/review/atlas/frost-2026-12-28/README.md), dark and light, on Linux with OpenGL.

## First and last frames of Material 3 panels (28 December)

- **Fixed:** a `DropdownMenu` and a tooltip stood in the window's corner for their first frame, a bottom sheet jumped its last pixels (6 px on a
  sheet of 780 dp), and a switch pressed inside a menu showed the page through a hole for one frame. Seen on the desktop, frame by frame, in the
  README's clips. The menu's, the sheet's and the switch's fixes each have a test that fails without them; the switch's was written on a Mac.
- **Changed:** a menu that would lie nearer than 12 dp to the window's edge is moved in. It could touch the edge; the iOS 27 menus in the recordings
  stand 12 pt from it or further in.
- **Fixed:** when the theme changed under an open menu, the menu kept the old theme's glass for one frame, a flat grey. Compose skipped it, because
  the overlay's version number was a parameter its body did not use. Traced and confirmed on a Mac, in the clip's frames.

## Kotlin 2.5 and Compose 1.13 (27 December)

- **Changed:** the library is built with Kotlin 2.5.0. The ABI dumps lost only the compiler's `ComposableSingletons` classes.
- **Changed:** Compose Multiplatform and Material 3 are 1.13.0, so an Android app needs `compileSdk` 37.1. `Slider` and
  `RangeSlider` moved to the calls Material 3 1.13 kept.
- **Fixed for Compose 1.13:** nine colour filters were made when the library's file loaded, which Compose 1.13 refuses before
  a window has opened. They are made on first use now.
- **Not verified:** an app on Kotlin 2.4.

## Readable text on glass (27 December)

Text and icons on glass turn lighter or darker with the page behind it: `LocalGlassAdaptiveForeground`, on by default, for the Material components, and
`GlassForeground` for an app's own content. The glass itself does not change. [How to use it, and its limits](accessibility.md#text-that-follows-the-page).

- **Verified:** desktop tests on the CPU compare each component's colours with the glass drawn under them, over five flat pages in both schemes. Tabs, buttons, chips, bars, cards,
  snackbars, tooltips, dialogs, sheets and menus pass: text reads at least 4.39:1 when a screen appears and 4.28:1 after a scroll, icons at least 2.97:1.
- **On a Pixel 7:** scrolling a list under the tab bar takes no longer with it than without. On a screen crowded with glass its slowest tenth of frames took 1.3 ms
  longer, over the limit of 1 ms set for it ([figures](performance.md#text-that-follows-the-page)).
- **Not verified:** dialogs, sheets and menus on an Android phone, Android 13, and what it costs on the desktop and the web. A browser was checked on 28 December, above.
- On a Redmi Note 13 (Android 15) text follows the page also after its view left the window and came back, a removed screen is let go, and a change just
  before a reading is drawn (three device tests, run by hand).
- **Pictures:** [off beside on](https://github.com/shayann07/liquidglass/blob/main/review/atlas/ink-on-glass-2026-12-27/README.md).

## A new front page for this site (27 December)

The front page shows the glass instead of describing it: a lens to drag over Jupiter, a tab bar that rides between five planets as the page
scrolls, the film from a Pixel 7, and the install line and code for ten stacks, each beside what that stack really draws; HTML and React run in
the page. The planets turn, drawn by WebGL 2 in a worker, and follow the scroll. Its glass is the published web component. Every page has a new
header, search field and footer.

- **Verified:** Chrome at 320, 390, 768, 1024 and 1440 px, night and day, and with reduced motion asked for; search, keyboard focus and the strict
  build. Scrolling the whole page in 8 s on an Intel UHD laptop: half of the frames within 7 ms, 95 % within 14, the longest 68-104 ms (two runs).
- **Loads:** about 2.5 MB at first, 6.7 MB after scrolling to the end, a 2.3 MB film included (uncompressed local server).
- **Pictures:** [how each was made, and what in them is not glass](https://github.com/shayann07/liquidglass/blob/main/review/atlas/stack-renders-2026-12-27/README.md).
- **Not verified:** Firefox, Safari, and a phone's own browser.
- **Also fixed:** ten pages printed their front matter as text.

## The demo apps show planets (26 December)

The Material 3 showcase is now one app on Android, the desktop and the web: a planet per page, its moons, saved planets, search and
settings, all from `liquidglass-material3`.

- **Verified:** desktop GPU captures in both themes at phone, landscape, tablet and wide sizes and font scales 1.3 and 2.0; the release build on a
  Pixel 7 (Android 17) and a Huawei JKM-LX1 (Android 9), every screen in both themes.
- **Not verified:** a browser, a tablet, TalkBack.
- **Known:** on the Pixel the first tab change after a start misses about a quarter
  of its frames; later ones miss about 2 %.

[Pictures, contrast and limits](https://github.com/shayann07/liquidglass/blob/main/review/atlas/planets-2026-12-26/README.md).

## Glass on Android 12 and older (25 December, #65)

A device without shaders draws a plain surface where the glass would be. A walk through the sample on a Huawei JKM-LX1 (Android 9) found
it unreadable in places: light glass faded to dark grey, the selected label lay under its selector, a held switch knob was black, a star
was a rectangle, and merged pieces were missing. The surface is now light or dark as the theme is and has the glass's own shape.

- **Verified:** desktop tests of the same drawing, with text at 4.5:1 or better on every material and on the Material components in both
  schemes; the release sample on the Huawei in light and dark ([before and after](https://github.com/shayann07/liquidglass/blob/main/review/atlas/android-stand-in-2026-12-25/README.md)).
- **Not verified:** Android 10 to 12, which take the same path. Its colours are authored; iOS has no such surface.

## Increase Contrast (25 December)

Glass under Increase Contrast now turns solid on the side its content is coloured for, in one tone, instead of black or white per pixel from
the page. Black or white content on plain glass keeps at least 4.5:1 at its worst pixel over light, dark, striped and photographic pages, in
both themes, in desktop renders. Merged glass follows the setting too; lenses stay lenses.
[Evidence](https://github.com/shayann07/liquidglass/blob/main/review/atlas/increase-contrast-2026-12-25/README.md), [Accessibility](accessibility.md).

- The search button, the close button and the tab circle beside a bar take the bar's side, and so do their icons (29 December, desktop renders).
- Seen on a Pixel 7 at contrast levels 0.5 and 1.0, light and dark: one tone per element, tints kept, the held lens clear.
- The ports turn into the same solid.

## Right-to-left layouts (26 December)

Glass elements on the page, Material 3 menus and tooltips, and the selector of a bar with fixed slots are drawn in their place in a
right-to-left layout. Before, each was drawn away from it; 1.0.0 has the fault. Tests: `GlassRightToLeftPlacementTest` and
`GlassRightToLeftOverlayTest`, rendered on the desktop test host.
[Evidence](https://github.com/shayann07/liquidglass/blob/main/review/atlas/right-to-left-2026-12-26/README.md).

- **Not verified:** a phone, and `LiquidGlassView`, in a right-to-left layout.

## Four faults seen on a Pixel 7 (26 December)

- Android's Remove animations and the web's three accessibility settings are followed while the app is open.
- Open search survives a rotation.
- Dialogs, sheets, menus and cards no longer show a line where a straight edge meets a corner. [Evidence](https://github.com/shayann07/liquidglass/blob/main/review/atlas/dialog-corner-seam-2026-12-26/README.md).
- Quiet text on Material 3 glass panels reads 4.5:1 over dark content, and a dialog's buttons 3:1 over strong art. The accent stays vivid on tabs and buttons
  ([figures](accessibility.md#coloured-text-on-glass)).
- In the sample's Phone scene the open search field sits above the keyboard in landscape too; it was behind it.
- Seen on a Pixel 7, the old and the new build with one script; a light dialog's Cancel over the pink cover went from 2.6:1 to 3.3:1.
- The ports have the new corner blend. **Open:** accents stay below 4.5:1 over strong or dark art (a selected tab 1.9:1 over a dark
  cover), and in a dark scheme so does all text over bright art (a dialog's body about 2:1 over the brightest part).

## Pressed and pulled glass (25 December)

A button pulled over a neighbour is drawn over it, was cut off at its edge; and light glass no longer carries a ring of the page from
where it was laid out. Both seen fixed on a Pixel 7, light and dark.
[Evidence](https://github.com/shayann07/liquidglass/blob/main/review/atlas/pressed-glass-on-top-2026-12-25/README.md).

- The content of a wide button or chip keeps its proportions while the body stretches; it was drawn 1.5 to 1.6 times taller at its normal
  width. This is authored, not measured: iOS was only recorded pulling a round button. Seen on a Pixel 7.
- **Open:** inside a dialog, a sheet or a `GlassEffectContainer` a pulled button is still drawn in layout order.

## The search button beside the tab bar (26 December)

- After a few holds the resting search button's outline was wide and soft with a broken line outside it. The cause was adaptive
  resolution: at a lowered scale the outline was drawn 2.5 layer pixels wide instead of 2.5 screen pixels, and the bar's own copy of the
  button's outline no longer fell on the button's. The outline now keeps its width at every scale (it looks fainter there, as any picture shrunk
  and stretched does), and each glass leaves the other's outline to it. 600 ms after the last frame the resting glass is drawn once at the theme's own scale.
- The rule that lowers the resolution (#250) now reacts to three late frames once a movement is 300 ms old, judged by GPU time against a
  60 Hz frame. It used Android's own deadline, which on a Pixel 7 stretched to 83 ms while every frame took about 80, so it saw few late frames.
  It keeps what it learned until the process ends. Thresholds are authored.
- The held lens painted over the search button up to the end of its own layer: a second dark rim, dashes and a cut icon. It now leaves the
  button to itself, except where the two join.
- Pixel 7, planets app: no second rim, dashes or cut icon in any frame of four hold recordings. First tab change after a start 26 ms a frame in
  light and 37 in dark (median; it was 82-98), later ones 17; dragging a sheet 19 ms in light, 21-26 in dark.
- **Open:** the resting picture is crisper than the last moving one, and the change can be seen up close.
  [Evidence](https://github.com/shayann07/liquidglass/blob/main/review/atlas/lowered-scale-rim-2026-12-26/README.md).

## Sheets, scrims and glass order (26 December)

- Glass in a `GlassOverlay` shows everything under it: the scrim, glass on the page, an overlay opened before. Page glass stays under every overlay, whenever it is composed.
  White text on the planets app's dark sheet: 6.1:1, was 3.4.
- A light theme's filled glass buttons carry 0.9 of their colour (authored), segmented controls take touches on 48 dp, and tab labels fit at a font scale of 2.
- **Open:** two separate pieces of glass on the page that overlap still both show the bare page. What the extra recording costs on desktop and web is not measured.
  [Evidence](https://github.com/shayann07/liquidglass/blob/main/review/atlas/overlay-sees-under-2026-12-26/README.md).

## Changing a theme setting (25 December, #250)

A step of the adaptive resolution used to take all glass off the screen for a frame and move the page under the bars for about two more.
The glass now stays and only its settings change. On a Pixel 7: 0 such frames in three runs of ten seconds, was 3 in each run. The same
path serves dark mode, also seen on the phone (there the glass kept its old appearance for one frame; see the next section), and Reduce
Transparency, covered by a desktop test only.
[Evidence](https://github.com/shayann07/liquidglass/blob/main/review/atlas/theme-step-keeps-glass-2026-12-25/README.md).

## Glass on the frame its page appears (26 December)

Glass is drawn in a layer above the page. That layer was composed before the page was laid out, so glass composed during layout (a lazy
list, a `BoxWithConstraints`), and any glass new to the screen, reached it one frame late. It is now composed while it is placed, after the
page. Desktop tests render frame by frame: new glass, a new bar, a new container and a theme change are complete on their first frame.
On a Pixel 7, eight tab changes read frame by frame: glass was missing for one frame in all eight before, and in none after. A theme change
was not checked on the phone.
[Evidence](https://github.com/shayann07/liquidglass/blob/main/review/atlas/same-frame-glass-2026-12-26/README.md).

## React Native on a phone (25 December, #66)

- A native list with two glass surfaces over a snapshot scrolls at 88.5-89.9 frames a second on a 90 Hz Pixel 7, as without glass.
- Glass over a page drawn in Skia ran at about 20 positions a second: the page was blurred again for each. It is now blurred once
  and runs at 83-86, as without glass. One phone. [Method and limits](https://github.com/shayann07/liquidglass/blob/main/review/atlas/react-native-frame-timing-2026-12-25/README.md).

## Resting glass on Android (25 December, #100)

Ordinary glass at rest is drawn on Android by a second shader program, generated from the same source with the uniforms that are
zero at rest declared as constants. On a Pixel 7 a list of glass cards takes 15 ms of GPU time a frame, was 25. At rest the list and
the tab bar are identical to the full program there; pressed buttons, menus and the Material showcase differ by one level on a few
hundred pixels. Desktop and web keep the one program.

- **Open:** 15 ms is still over the 11.1 ms a 90 Hz screen allows; adaptive resolution covers the rest.
- **Open:** with the app's data cleared, the first tab bar screen opened after a screen that had only cards held one frame for about
  510 ms, was 240.

[Numbers, choice of program and limits](performance.md).

## The held tab bar lens against iOS (26 December, #247)

The lens no longer flattens when it is dragged, lands on a middle tab as on an end one, passes its place by 39 px after a throw (iOS 44-47, 35-41 after a far flick),
and in the dark its crescents, far end and ink take iOS's shape and colours. The bar answers an upward pull as late as iOS's.
[Figures and limits](https://github.com/shayann07/liquidglass/blob/main/review/atlas/held-lens-2026-12-26/README.md).

- **Verified:** desktop GPU and software replays of three iOS recordings and one take with a known finger, and a script model of the motion over sixteen throws and a scrub.
- **Not verified:** a phone. The ports have the shaders, and the Skia, npm, React Native and .NET selectors the motion.
- Since then (`p7/landing`, software replays): the lens lands inside the bar on a middle tab, without stripes (it stood 9 px outside for 0.3 s), and its ink is as
  green at the lower left as at the upper right (.68 and .62 of its blue left over 3-8 px).
- **Open:** let go at 8 tabs a second over a middle tab it still passes the bar's edge by about 1 px for 0.4 s.
- **Not decided by the recordings:** how the lens answers a finger below the bar, and how wide a four-tab tap's bubble is (one iOS
  recording gives 304 px, an older still 330).

## A tap on the tab bar against iOS (25 December, #247)

Desktop replays of one iPhone recording (21 taps) and one hold; not yet seen on a phone. The icon's stretch into the bubble's rim is back
(3 px from iOS, was 16-17), the dark bar glows round the tapping finger, and the held lens's rim turns red inward. Known
differences: the label's stretch at the bottom rim is about 40 % of iOS's on the tap where iOS's bubble hangs below the bar, and the
glow and the bar's lift fade 20-50 ms before iOS's, which may be the replay's guess of when the finger lifted.

The dark bar's bottom edge (same day, [evidence](https://github.com/shayann07/liquidglass/blob/main/review/atlas/iphone-parity-2026-12-25/README.md)): page text is bent away in
its last ten pixels, as on iOS, instead of running straight through. iOS's resting pill also blurs the page under it more than ours.
With it: slow releases hardly bounce, the held lens has a bowed crown and iOS's width, and a dark hold starts with coloured fringes.
The ports have these since 26 December.

The held lens (same day, [evidence](https://github.com/shayann07/liquidglass/blob/main/review/atlas/flick-landing-2026-12-25/README.md)):
it keeps one width between two tabs, lands from a flick with its icon and label drawn out to its rims, and its rim is lit at the lower
left and the upper right. The label's lowest row after a flick stays 11-18 px above iOS's, whose lens hangs lower.

## The tab bar on a Pixel 7 (25 December, #100)

- Warm, 0 to 1.6 % of frames are late at 90 and 60 Hz, as on 18 November; the material needs an estimated 20 to 36 % more GPU work, which
  the phone covers with a higher clock. The first frame of nearly every gesture is still late (19 to 34 ms).
- 26 December: that work is down by 18 to 31 % (estimated the same way) and the first frame takes 15 to 19 ms, was 19 to 21. Drags and holds mostly start on time;
  17 of 24 taps still do not. On a budget tablet a lens drag at full resolution takes 21 % less a frame. A Galaxy S24+ shows no gain in taps, drags or holds; its first start and first tap after an install
  are unchanged ([evidence](https://github.com/shayann07/liquidglass/blob/main/review/atlas/tab-bar-gpu-2026-12-26/README.md)).
- That first frame depends on how the app is compiled. The median first frame of a tap took 24.0 ms side-loaded, 20.9 ms compiled with the
  profiles that other libraries ship, and 19.3 ms compiled with a full profile (24 taps each; 16.6 ms would be on time). A profile of our own
  would save at most 1.6 ms, so none is shipped. It is one late frame at the start of a gesture, not a pause.
- [Method, tables and limits](https://github.com/shayann07/liquidglass/blob/main/review/atlas/pixel7-frame-budget-2026-12-25/README.md).

## A held switch inside glass (25 December)

- A Material 3 `Switch` held in a glass card, dialog, sheet or menu shows its track and the panel's glass through its knob. It
  showed the sharp page behind the panel.
- On the page only `Glass.Lens` looks through the glass it lies on; other glass in glass there still samples the page. In a sheet or a
  dialog every control does since 26 December ([evidence](https://github.com/shayann07/liquidglass/blob/main/review/atlas/glass-on-sheet-2026-12-26/README.md)).
- Seen on a Pixel 7 in the Material showcase, light. The cost while held is not measured.
- A lens also finds its glass when that glass is switched on after the lens is there (desktop test).
- The switch no longer loses its knob for one frame as it is pressed (desktop test, five settings).

![A held switch in a card, a sheet and a menu, before and after](https://raw.githubusercontent.com/shayann07/liquidglass/main/review/atlas/nested-glass-2026-12-25/held-switch-before-after.png)

*Desktop renderer (Skia software, 2 px per dp), our own synthetic scene, dark: not a device capture. Left 1814a761, right with the fix, bbb79f6f.*

[Cause, checks and limits](https://github.com/shayann07/liquidglass/blob/main/review/atlas/nested-glass-2026-12-25/README.md).

## Search mode on a phone (25 December, #112)

- The open field no longer has a hole, and no second circle shows as it opens. Seen on a Pixel 7, dark and light.
- After search is closed the bar on the phone is drawn exactly as before it opened, with the keyboard up or away, dark and light.

![The open field before and after, dark and light](https://raw.githubusercontent.com/shayann07/liquidglass/main/review/atlas/search-mode-2026-12-25/field-before-after.png)

*Pixel 7, Android 17, release builds, `adb exec-out screencap`, keyboard cropped out, half size. Left c59b334f, right with the fix, b584f4f8. One phone.*

[Cause, checks and limits](https://github.com/shayann07/liquidglass/blob/main/review/atlas/search-mode-2026-12-25/README.md).

## The first tap after a cold start, again (25 December, #71)

The half-second frame that October's change removed had come back on every cold start. Android gives a layer a texture rounded up to
64 px, and a glass layer whose size was an exact multiple set off another pipeline compile, in the middle of the tap. Such layers
are now one pixel larger. Pixel 7, five cold starts: 520-545 ms before, 70-138 ms after. One phone and one density only.
[Cause, traces and limits](https://github.com/shayann07/liquidglass/blob/main/review/atlas/first-tap-layer-grid-2026-12-25/README.md).

## Glass that is not placed (25 December)

A list of glass cards opened with its last card drawn over the one above. Glass is drawn by the theme's overlay, which followed
composition but not placement. It now follows both, for `glassEffect`, containers, their pieces and the tab bar. Verified by
`GlassUnplacedTest` on the desktop and by a capture on a Pixel 7 (Android 17); not on other phones or the web.
[Cause, checks and limits](https://github.com/shayann07/liquidglass/blob/main/review/atlas/unplaced-glass-2026-12-25/README.md).

![The end of the card list as it first opens, before and after](https://raw.githubusercontent.com/shayann07/liquidglass/main/review/atlas/unplaced-glass-2026-12-25/first-open.png)

*Pixel 7, Android 17, release builds, `adb exec-out screencap`, the bottom 900 px of the screen, half size. Left c59b334f, right with the fix, b6a1652c. One phone.*

## Light appearance: the bar's outline and its join (25 December, #239, #104, #103)

- The light Calm bar's outline is iOS's: outside the glass, within 2 levels of iOS at the ends and along the runs, over white; over grey and blue pages it takes off the same amount, as on iOS.
- The join to the search button is within 2 px of iOS's height, averaged over 12 held frames (was up to 10 px off). It forms after a touch and parts after a release in mid-bar without a jump.
- Since 26 December (software replays, not on a phone; [evidence](https://github.com/shayann07/liquidglass/blob/main/review/atlas/light-rows-2026-12-26/README.md)): the join stays open under a held lens, the held lens has a thin dark line
  outside the glass, and past the bar's edge it shows iOS's faint grey, rainbow and smeared page lines. The bar at rest mirrors page text along its lower edge.
- The resting pill blurs page text to 0.34 of its contrast (was 0.81, iOS 0.21), with a faint double image; its frame time on a phone is not measured.
- **Open:** the join's left arm is 17 levels paler than iOS's at its darkest pixel (right arm 6, throat 0); the lens over the search button is 14 levels
  too light on the upper of three rows; when the finger lifts the opening over the button closes early in the replay, about a frame of it unexplained by the
  inferred finger; on the last tab the lens ends between 5 px beyond and 9 px short of iOS's, by the hold; the pill's grey comes back about 50 ms before iOS's.
- Arriving on the last tab the lens is 359 px long, iOS's 361 (it was 343).
- Scored on the desktop GPU replay; looked at on a Pixel 7 over white and grey pages ([evidence](https://github.com/shayann07/liquidglass/blob/main/review/atlas/light-outline-2026-12-25/README.md)).

## Calm taps (25 December, #247)

- A tap's bubble follows iOS's trip at both ends: within 7 px rms in flight for one tab, 15 for two and 26 for four, and 3 px on landing (was up to 67 and 29).
- Its trailing end recoils past its rest on landing, 13-31 px by trip length, as iOS's does.
- A quick tap keeps the pill's height; a press of about 50 ms or more raises the bubble to the bar's height.
- Trips of two tabs and more turn back into the dark pill sooner: within 58 ms of iOS on a five-tab bar (was 137).
- **Not matched:** iOS's icons and label stretch into the bubble's rim in flight, ours do not; a four-tab bubble is 333-347 px wide against 304.
- Scored on the desktop GPU replay against the owner's recordings. On a Pixel 7, trips of one, two and four tabs were looked at frame by
  frame, dark and light: no step back, at most 1 px past the target. Not compared with iOS there ([evidence](https://github.com/shayann07/liquidglass/blob/main/review/atlas/tap-travel-2026-12-22/README.md)).

## Calm held lens and rim (24 December, #247)

- The bar's far end no longer speckles while a held lens sits at the last tab (a mask that amplified rounding noise).
- The resting dark bar's glow reaches 1.5 bevels inward (was 1); within a level of iOS from 5 px in.
- The dark held lens's rim is a glint on its flat top and bottom and a faint neutral line round the ends: within 6 levels of iOS off the crown (was up to 43 over).
- The colour fans at the lens's corners are red at two and blue at two, green outermost, as on iOS; none along the runs. Not matched: iOS's finest striation, and its blue tint over the search button's edge.
- The Calm bars' straight edges ease into their round ends, within 0.3 px of iOS (was 1.7 px off), and the ends' bright poles fell to iOS's level.
- Desktop GPU replay against the owner's recordings; no device capture ([evidence](https://github.com/shayann07/liquidglass/blob/main/review/atlas/held-lens-rim-2026-12-22/README.md)).

## The tab bar in release builds (24 December, #249)

- Release builds of the 1.1.0 candidate crashed as soon as a `GlassTabBar` was composed: `VerifyError`, seen on a
  Huawei JKM-LX1 (Android 9), a G-Tab C30 (Android 14) and a Pixel 7 (Android 17). Debug builds ran.
- Cause: the bar's body was a single method of 9478 code units and 276 registers, and D8 (AGP 9.5.1, no R8) gave a
  number and a boolean the same register in it. The body is now split into small functions, the largest 1711 units
  and 47 registers; `GlassTabBarMethodSizeTest` keeps it so.
- **Verified:** on the Pixel 7 (Android 17, the shader path) and the Huawei (Android 9, the stand-in) the release build crashes
  on three screens before the split and runs on all three after it, taps and drags included; a desktop replay's 2212 frames in four styles are identical to `main`.
- The split release build also ran on the G-Tab C30 (Android 14), where the crash was first seen, with taps and drags of the bar
  ([evidence](https://github.com/shayann07/liquidglass/blob/main/review/atlas/tab-bar-gpu-2026-12-26/README.md)).
- **The published 1.0.0 is not affected** (29 December): its release sample built with AGP 9.5.1 passes the tablet's own class check (`dex2oat`, Android
  14), where a build known to crash is refused in the tab bar's method.
- **Other D8 versions** (29 December): the crashing build's classes get the fault from every version tried up to 9.4.34 and 9.5.29, and from none from
  9.4.36 and 9.5.31 on. AGP 9.5.3 carries 9.5.29. This library and the published 1.0.0 are free of it in fourteen versions from 8.7.18 to 9.7.0-alpha04
  ([method and limits](https://github.com/shayann07/liquidglass/blob/main/review/atlas/tab-bar-verify-error-2026-12-24/README.md#which-d8-versions-29-december)).
- **Not verified:** R8 builds.
- [Evidence](https://github.com/shayann07/liquidglass/blob/main/review/atlas/tab-bar-verify-error-2026-12-24/README.md).

## Screens built from Views (22 December, #140)

- `LiquidGlassView` (a `FrameLayout`) and `View.glassBackground` give glass to a screen that is not
  Compose: the view hosts its children inside its own `LiquidGlassTheme`, so the library's renderer is
  the same one and `commonMain` is untouched.
- **Verified:** eight device tests on a G-Tab C30 (Android 14, Mali-G57) and a Pixel 7 (Android 17), the shader path
  ([evidence](https://github.com/shayann07/liquidglass/blob/main/review/atlas/android-xml-views-2026-12-22/README.md)).
- 25 December: a child set to `INVISIBLE` now takes its glass with it (nine device tests, Pixel 7). Each child sits in a holder of its own,
  so `child.parent` is that holder, not the `LiquidGlassView`.
- **Not verified:** Android 12 and older (the stand-in), right-to-left, a Fragment host, process death.
  The device tests run by hand; CI has no emulator job.
- **Known limits:** the glass sees only what is inside the view; children are hosted, so `getChildAt`
  does not report them; glass draws above the children that are not glass.

## Main after 1.0 (24 October)

- 28 December: on the desktop with OpenGL (Linux, or chosen on Windows) a frame that an app forces (`renderImmediately`) is timed by another clock than the others. Glass that moved in that frame could stop the app; it now stays in its place. Found with the motion capture on Linux with a graphics card, and reported to Skiko as [SKIKO-1250](https://youtrack.jetbrains.com/issue/SKIKO-1250).
- 28 December: pulls (#196, #247): glass leans and stretches toward the finger as on iOS 27.3 (search button on average 1.5 px off over a whole 300 pt pull with the same finger, a constant delay left out; one menu for cards), also while the finger moves; a tapped tab's icon grows as iOS's (81 px against 80, was 71). Replays on the desktop, not a device capture.
- 22 December: Scroll edge, bottom (#207, #247): measured on a native Settings take, iOS 27 draws none under a floating search field (84 frames, text 255 and steps of 199-221 levels a pixel in every band to the last row; the same estimator reads 33-46 and 1-5 under the top bar). Dark, one app; the App Store in light shows sharp black text in its last 14 dp. No code change: `Bottom` stays authored. Not matched: that take's top bar is iOS's hard style (black 0 -> 10, card 28.7 -> 21, white -> about 65, flat over the bar's 101 dp, a one-pixel line at its end); `GlassScrollEdgeStyle.Hard` is still authored. Control Center tile content (#113) measured and documented; nothing is built for it.
- 22 December: Slider and RangeSlider on the native slider's numbers (#205, #247): thumb 37 x 24 dp, track 6 dp, unfilled 0.10, measured on two Settings stills (dark, at rest); shadow fitted. Desktop software renders only. Not measured: the native slider held, dragged or in light; held timing needs a device and a recording.
- 22 December: Switch, light scheme (#205, #247): Safari's measured track colours by default (on (51, 200, 89), off (197, 197, 199)) instead of the theme's. Web control, not a native capture.
- 22 December: dark held lens over a light page (#192). Black type under it now reads 189-190 against iOS's 185-190 (`T192-dark`; was 121-123), patch 10th percentile 196-200 against 196-206. Desktop render; black ink on white and the regular dark bar only, no device capture.
- 24 December: Adaptive resolution is on by default on Android 13+ (#250): the theme steps `renderScale` down to 0.25 while frames are late, on fast and slow devices alike (down to about one frame every five seconds), and back up afterwards; `LocalGlassAdaptiveQuality provides false` turns it off. Thresholds authored; unit tests of the rule on the JVM. Switched on by the owner's decision; its effect on a weak GPU has not been measured on a device yet. Pixel 7: a list of glass cards 79-80 % to 14-16 % late frames in two steps (0.5625), none on the tab bar ([evidence](https://github.com/shayann07/liquidglass/blob/main/review/atlas/adaptive-default-2026-12-25/README.md)).
- 22 December: Calm selector pass (#235-#239, #70). A tap's selector stays the pill until mid-trip and is a clear bubble of its bar's height in flight (two-tab tap, lens centre within 20 px of iOS at seven instants; bubble height 1.013 of the bar against iOS's 1.008-1.018); a hold takes a travelling tap over without a jump; the held lens is a capsule and presses against the bar's end; the bar and its search button read as one body under the lens; the pressed bar leans toward the finger (-5.7 / +9.1 px against iOS -5.6 / +9.2); the light neck opens as iOS's. Desktop GPU replay against the owner's recordings, one clip per behaviour; no device capture. Open: iOS's bubble and held lens sit 4.5-7.5 px low on one clip (not followed), and its content smear at the bubble's ends is stronger. [Evidence](https://github.com/shayann07/liquidglass/blob/main/review/atlas/selector-2026-12-22/README.md).
- 19 November (evening): Held lens and selector (#103, #92, #108). Releasing a held lens no longer jumps in one frame: three release curves fitted to iOS's `IMG_6756` holds (rim 64 per second, outline 46, fill and lean 23), the 35 ms freeze removed; on the 60 fps replay the crossing frame's colour change reads 0.54x / 0.12x of its neighbours at p50 / p90 (iOS 1.01x / 0.51x; 5.95x / 15.23x before) and its intensity change 0.99x / 0.91x (iOS 0.94x / 1.15x; 2.34x / 1.87x before), rim colour split 0.69 of iOS's (0.71 before). The unmasked rim still drops in one frame at the chroma threshold. The dark held lens has edge tone 92/255 (was 65) and a one-pixel-wider outline that keeps the lens's colour: peaks 98 to 103 against iOS 98 at 43.79 s, 92 to 95 against 92 at 35.5 s, colour split 0.87 per touch. The held lens's top edge is level and within 1 px of iOS across the crown (it sagged up to 6 px), and the navy band is 473 / 422 / 466 px against iOS 622 / 678 / 589 with colour split 1.03 of iOS's. Desktop replays of `IMG_6756` only: light, other recordings and a device not scored; the held lens does not follow the finger's vertical pull (raw rows 10 to 15 px low), which is open.
- 19 November (evening): Outer contour (#202 follow-up): `outerContour` is a 2.5 px band, 1 : 0.5 : 0 over the first three pixel centres outside the outline, closed within 20 degrees of the lit poles; the light rim constants move to -0.30 (plus-darker) / 0.13. Targets are measured (worst row 1.1 levels on a Python mirror of the shader); the Control Center toggle renders its sides at 2 / 11 / 21 at layers 102 / 56 / 10 (measured 24 / 7 / 0; the 1.5 px band gave 55 / 36 / 6) and its poles at 102 / 56 / 10 (measured the same). The pole gate is authored. Lab-material rim (#97): the detail kernel keeps its 1 px reach at the rim and the wide tone is read at the refracted point except along the bottom rim (share fitted on the calibration stills); the light `title_pill_white_half` interior is 6.9 levels from its recording against a gate of 6, open. Rim lobe gate (#100): bit-identical, fewer instructions. Desktop renders; no Android device capture for these.
- 19 November (evening): Press grade (#114): the grade direction is the light turned 18.7 degrees toward the left, so the held search button reads top-left minus top-right +3 over black (iOS +2.5 to +3; it read 0 under the overhead light); the tilt is fitted to that one difference. Taps (#70): the clock is keyed on dp of travel in the recorded bar (`tapClockSlotDp`) with a far-trip rate of 1.1 (authored); take N's plateau ends within 33 ms on all five taps (ours minus iOS +29 / -2 / -3 / +24 / -16); 90 Hz presentation carries the partial 1/960 s substep, so the 3-slot tap deviates 0.0001 px from the 120 Hz trace (0.81 before) and 60 Hz is byte-identical. No device check of the carry.
- 19 November (night): Ports mirror the Calm tap area (.60 / .53), the pigment recovery tail below 0.45 and the tap-commit rim pulse of the bar (#94, #111); baked navigation tracks are version 3 (1 and 2 still load). The #72/#192 broad-content and light-page lift is not mirrored: a port render of Compose's own scenes (held lens over a page of black type on white) read p10 111 against the Kotlin gate of 205 to 250, probably because the ports' lens chain does not soften the Darken pass as Compose's does, and the port's held lens over black reads 42 against Kotlin's 48. Both are open until the ports' lens chain is brought level. Compose's pill tint change (#192) is carried by the regenerated selector material.
- 24 November: Ports mirror the hold growth (formation 40/s, `heldGrowthOmega` 120), the tap end wall's new reach, knee and `tapEndWallBulge` (#70) and the held shape gate (`heldShapeReferenceSpeed` 2, `heldShapeSpeedPower` 4 in Calm). Hand-written dynamics only: the generated vendor copies and the Kotlin-exported fixtures (`selector-calm.json`, `selector-material.json`) are stale until the lead's regeneration, so the six Calm trajectory comparisons and two material checks in `ports/skia/selector.test.mjs` fail until then. The tab-composition change (tabs under the lens grow about their own centres) and the page-driven lens lift (#72) are not mirrored: no port composes tab content under the lens.
- 19 November (evening): Ports mirror the held-lens release, the tap clock (not the 90 Hz carry), tone 92/255 and the contour shaders; baked navigation tracks are version 2 and version 1 still loads. Skia, npm, React Native, web and .NET tests and the generator checks pass; Playwright browser tests, Flutter analyze/test, the Qt render, Unity D3D11 and the MAUI/WinForms/WPF/Avalonia builds were not run.
- 19 November: Default light is straight overhead, (0, -1), in Compose and every port (was the authored (-0.35, -0.94)): every measured resting iOS 27 rim is lit equally at top and bottom and not at its sides. Port tests and a JVM compile run; no render score or device capture of the new default.
- 19 November: Interactive glass (#196): `GlassInteraction.Fluid`, the search button's press and pull, is the default of `Glass.interactive()`; full up to 80 dp, anchored from 160 dp (authored), no ring after a scroll cancel, Reduce Motion honoured. Search-button render bit-identical to the baseline; the free button of the Skia, web and .NET ports takes `width`/`height`/`radius` and has `cancel()`. Desktop renders and jvmTest, not device-checked.
- 18 November (night): Rim (#202, #109): the outline is a one-pixel box ramp as on iOS (the outermost pixel fully covered); the iOS 27 rim (Material 3, `GlassTabBarStyle.Ios27`) has its measured falloff, +67 +47 +28 +14 at 0-3 px against iOS +66 +46 +31 +12 (dark grey 128; light, outermost pixel, +67 / +58 over grey 0 / 128 against iOS +65 / +58); merged glass draws the same rim as a lone piece; the dark Calm bar's search button rim is a sharp glint on a broad tail (8.7 -> 2.5 levels rms against IMG_6756). Pixel 7: bar rows 0..4 100 80 56 42 40 (iOS 99 79 62 45 41), button top-half peak 98 (iOS 96) ([numbers, no captures](https://github.com/shayann07/liquidglass/blob/main/review/atlas/rim-2026-11-18/README.md)). Open in #202: the stills gate and the cap scores.
- 18 November: Tab bar (#203): dark `CalmClear()` bar on the measured in-app material (flat pages 0 / 10 / 23 / 28: 32 / 42 / 54 / 59 against iOS 32 / 43 / 54 / 58; App Store cards within 6 levels per channel; Pixel 7 within 1 level of desktop); the band over bright text is not re-scored. Held `Calm` and `CalmClear` bars no longer stretch sideways (`AreaPreserving`: a long horizontal bar takes only the vertical part of a pull, resistance included; Pixel 7, captured before the resistance part: right drag 169 px against 167 before, hold 171, up 177 unchanged; [stretch evidence](https://github.com/shayann07/liquidglass/blob/main/review/atlas/tab-bar-stretch-2026-11-18/README.md)). Ports: the clear bar in Skia, npm, React Native and .NET; the stretch fix in Skia, npm, web and .NET. [Evidence](https://github.com/shayann07/liquidglass/blob/main/review/atlas/tab-bar-material-2026-11-18/README.md).
- 18 November: Tint 0 and 100 measured (#208): fitted detail share, one-sided term, bow, opacity and wide sigma on the Photos chrome (1.3 to 2.2 levels rms in Python); the light white end is clipped, interpolation between 0, 50 and 100 is authored, and the held-out tints (29 to 86) and a shader render against the stills are not run. The Python scores are pooled over the Today pill and the toolbar capsule. Per element, the original Today zone failed the 3-level gate in light (3.59 at Tint 0, 3.32 at Tint 100; failed baseline, kept in the evidence); the miss came from text and split-edge pixels inside the zone, and with the zone moved off them both elements pass (0.24 to 0.80, constants unchanged); the jvmTest renders over flat greys are regression checks against the fit's curve, up to 2.8 levels from it. Tint 50 unchanged in every port. [Evidence](https://github.com/shayann07/liquidglass/blob/main/review/atlas/tint-ends-2026-11-18/README.md).
- 18 November: Rim band (#202, part): six measured rim knots in the rest map, synthetic edge gate `GlassRimBandTest` passes (24 checks); the 6-level stills gate, the rim light and the cap and junction scores are open. jvmTest renders, not a device capture. [Evidence](https://github.com/shayann07/liquidglass/blob/main/review/atlas/rim-band-2026-11-18/README.md).
- 18 November: Dome lighting (#214): refraction from the dome field, lighting from the true shape (`GlassDomeLightingTest`). Container parity (#211): legibility, rim fringe, absorbing tint, rotated soft-detail scatter and Glass light in merged glass (`GlassContainerPartsTest`, interior within 2 levels of a lone piece); Android binding not exercised on a device; jvmTest renders only. Evidence: [dome lighting](https://github.com/shayann07/liquidglass/blob/main/review/atlas/dome-lighting-2026-11-18/README.md), [container parts](https://github.com/shayann07/liquidglass/blob/main/review/atlas/container-parts-2026-11-18/README.md).
- 18 November: Switch, Slider, RangeSlider: geometry and timing measured (switch: native UIKit take; slider: Safari web take, about 1.12x native); lens strength, slider thumb shadow, disabled looks, second range thumb, thumbContent authored. Native thumb slider, light-mode switch, drag stretch: not measured. Desktop renders only, no device capture.
- 18 November: Toolbar grouping (#102 item 91): new `GlassToolbarGroup`, one `Glass.Toolbar` capsule behind a row of actions, with the Material 3 `BottomAppBar` and the top bars' actions built on it (layout-identical by construction, not pixel-compared). Geometry (44 dp minimum height, 4 dp item padding, 8 dp to a neighbouring round button in the Material 3 top bars) is authored, not measured; the alert dialog stays authored too.
- 18 November: Menus and sheets (#102): the dark GlassStyle.menu(dark) moves to the measured iOS 27 pop-up menu (Quick Look title-pill menu: 2.80 levels rms over 17 greys, 3.11 over 8 stripe cases); new GlassStyle.sheet(dark) on the measured share sheet (dark 3.00 / 2.79, light 2.25 / 1.82), drawn by ModalBottomSheet; light menu unchanged. Rim, shadow, corner, colour, the sheet scrim (iOS draws none) and a light pop-up menu are open. Pixel 7 frames: review/atlas/menu-sheet-2026-11-18.
- 18 November: GlassStyle.menu(dark): fitted on the Safari <select> popup interior only (dark 2.08, light 3.13 levels rms on 12 stripe cases; 17 greys within 1.0 / 1.4); held-out Photos context menu misses by 10-18 levels (open). Rim, shadow, corner, colour not measured. Desktop renders only.
- 18 November: Scroll edge effect on a Pixel 7 (#207): dark tint 0.3 levels rms against the measured iOS profile at scroll offsets 0 and 40 (gate 5), light 0.2 (no tint), blur sharp at 35 dp from the edge (iOS 34 to 36 pt). Evidence: review/atlas/scroll-edge-device-2026-11-18.
- 18 November: Scroll edge effect: dark tint profile within 1.3 levels rms of the measured median (gate 5), light no tint, blur edge widths within 0.8 px of the measured +-10 row table; fade-in, bottom edge, blur strength above 20 dp from the edge authored/lower bounds; blur = two fitted copies, not a per-pixel variable blur; collapse recipe timing +-3 frames, not asserted. Desktop only; no device frame-time pass; no sample scene.
- 19 November: Quick-action press (#113 item 128, #206): new `GlassInteraction.QuickAction` and `Glass.ControlCenterTile`, additive and not a default. Measured on the lock-screen flashlight `IMG_6667.MP4` (the Control Center circles were not recorded pressed): held 1.605, peak 1.694 at 0.19 s, release minimum 0.90, lightening 0.51 of the way to white (iOS 0.502 over black, 0.525 over a 125 band; levels 18 to 137 and 133 to 197) in 125 ms, dropping at the lift. Scored by `GlassQuickActionPressTest` (jvmTest render, not a device capture; the ports and merged-glass containers do not have the term yet). Authored: other sizes, the light appearance, a moved or cancelled press.
- 18 November: Control Center tile, second pass (#206, #113): the four element classes (toggle, wide, media, slider track) read within 2 levels of
  `CC-over-lab-dark.MP4` at greys 10 / 56 / 102 (rms 0.87), the interior is flat to r 85 px, the slider is a track tile plus an opaque active-tile fill (measured
  250 / 251 / 252), and the rim and contour are fitted by sector (pole peaks within the enforced 5.5, 5.3 at layer 10, diagonals within the enforced 7.5, 7.2 read; the sides' rim is 8.5 to 9.5 too bright). The dark contour was 6 to 31 levels too
  shallow with the shader's earlier 1.5 px band; the 2.5 px band (19 November, above) reads 2 / 11 / 21 at the sides against the measured 0 / 7 / 24 and the poles as measured, on frames that were also the fitting frames (no held-out frame). The lock-screen flashlight
  press (#113 item 128) is 1.69 peak / 1.60 held and +119 over black on `IMG_6667.MP4` against `Calm`'s 1.07 and about +10 (computed, not rendered); the owner approved it as the quick-action press above. Light appearance, a tile's press and hold, Tint Amount and the layer under the tiles against `systemBackdrop()` are not measured.
- 18 November: Control Center tile glass and a public colour-boost setting (#206): `GlassStyle.controlCenterTile(active)` and
  `GlassStyle.chromaGain` (unset = unchanged). Measured on `CC-over-lab-dark.MP4`: the inactive tile is black 0.097 plus a 51.1/255
  lift with no blur and 1.58 times the layer's chroma; over six greys the interior is within 0 to 1 level of the measured map
  (rms 0.41) and over eight hues within 0.7 levels of Y and 4 levels per channel, chroma ratio 1.56 to 1.59 (gate 1.58 +/- 0.10).
  The active tile is a white body at 250 keeping 0.50 of the chroma (fitted on the active readings, n = 8). Rim and contour are
  authored; light appearance, press, hold and Tint Amount are not measured. Merged glass carries it; ports already take the
  three uniforms and have no style layer, so no port changes. No existing style changes (the host passes the same uniforms when
  unset). [Evidence](https://github.com/shayann07/liquidglass/blob/main/review/atlas/control-center-tile-2026-11-18/README.md).
- 18 November: Skia and .NET ports: a free-standing lens has the Compose clear-lens preset by default (#191, `lighting: false` for the bare lens; rim, thin tint,
  contact shadow; authored in Compose, no iOS claim), and a navigation gesture can be baked and drawn at any time (#193,
  `bakeNavigation` / `drawNavigation`, .NET `NavigationBaker`; frames byte-identical to the scene's). A Compose render of `GlassStyle.clearLens` measured the same way reads +62 / +20 over grey 128 and +42 / +15 over black against the port's +64 / +22 and +42 / +15.
  [Evidence](https://github.com/shayann07/liquidglass/blob/main/review/atlas/skia-lens-and-bake-2026-11-18/README.md).
- 17 November: capsules on the measured resting map (Regular, `inApp`, `toolbar`) fold content along their straight
  edges at rest as their round ends do (cards unchanged), so text lines no longer hook where a capsule's round end begins. Scored on the Safari lab
  pill's stripes: the run's outer band 4.5-12.0 levels rms (was 12.0-25.6). Tab bars (legacy map) unchanged (#216).
  [Evidence](https://github.com/shayann07/liquidglass/blob/main/review/atlas/cap-junction-2026-11-17/README.md).
- 17 November: Regular glass keeps and boosts colour (#201): the grey tone applies to the luma and the chroma about it keeps a
  measured per-channel gain, fitted on the private 125-point RGB cube converted from Display P3 to sRGB. Rendered at Tint 50 the
  cube is within 1.05 / 0.85 levels rms (at most 7.1 / 4.8), the colour-pair stripe stills within 1.7 / 1.5, and the grey lab
  stills stay at 1.43 / 1.42; `GlassLabModelTest` asserts 27 cube points. Merged glass and every port carry it; docs/1 replay
  unchanged (0 of 1934 frames). Open: the sRGB gamut (saturated iOS colours outside it read up to 7 levels off), Tint 0/100
  authored (#208), a dark-to-light morph dips toward the grey tone at its midpoint. Pixel 7: the colour fixture's pill interiors match the
  desktop render (0 levels in all 18 cells). [Evidence](https://github.com/shayann07/liquidglass/blob/main/review/atlas/colour-transfer-2026-11-17/README.md).
- 17 November: Calm taps of two tabs or more keep the formed lens's map as they settle, so the ink's teardrops along the
  top rim fade with the transit instead of vanishing the frame the formation falls below half: on docs/1 the 0 to 2
  plateau ends at about 212 ms (iOS 214, was 178). One-tab taps and light Calm unchanged; Skia and .NET mirrored (#70).
  [Evidence](https://github.com/shayann07/liquidglass/blob/main/review/atlas/tap-plateau-2026-11-17/README.md).
- 16 November: Regular glass follows the measured three-term material (#200, fixes #190): the along-axis detail filter that
  drew stepped ghost copies of text is removed, detail is one soft copy over a 15.5 dp wide kernel, and the dark tone is a fitted
  curve; merged glass (`GlassEffectContainer`) draws the same material. 1.43 dark / 1.42 light levels rms on 89 private lab stills at Tint 50 (gate 3.0; main 24.2 / 15.2); public `GlassLabModelTest`
  222 checks. Open: 6 px stripes (6.9 / 4.5), Tint 0/100 authored (#208), colour (#201), rim band (#202), tab bar on the earlier
  fit (#203); npm HTML/CSS engine and `ports/web` not ported, Flutter Dart not compiled. Pixel 7: 90 fps held, calibration
  screen not worse. Evidence: `review/atlas/material-model-2026-11-16/README.md`.
- 16 November: Calm taps that land on the first or last tab meet an end wall (0.03 bar heights past the resting end, authored):
  on docs/1 the lens's end no longer runs 8-10 px past iOS's, and 2 to 0 at 167 ms reads 55.4 (iOS 55.3, was 66.1). Arrival unchanged;
  0 to 2 at 183-217 ms reads 4 levels further from iOS (#94). Internal spec, Skia and .NET mirrored (#70 open). [Evidence](https://github.com/shayann07/liquidglass/blob/main/review/atlas/tap-end-wall-2026-11-16/README.md).
- 2 November: Calm's tap clock runs 1.2× for two-tab trips (internal): they arrive within 6 ms of iOS on docs/1 (was 39 ms
  late); JGEY2190 gains 33 ms and stays 65 ms late. The pill's level through the tap is no closer overall (#70 open). [Evidence](https://github.com/shayann07/liquidglass/blob/main/review/atlas/two-tab-tap-2026-11-02/README.md).
- 2 November (superseded on 24 December: on by default, lower floor): `LocalGlassAdaptiveQuality` (opt-in, Android): the theme lowers its render scale while frames are missed and
  restores it after 3 s, stepping only while the glass is still (#118). Checked on a Pixel 7: no step on ordinary taps,
  forced misses step 1 → 0.5 and back, gestures survive. [Evidence](https://github.com/shayann07/liquidglass/blob/main/review/atlas/adaptive-quality-2026-11-02/README.md).
- 22 December: search mode (#112): `GlassTabBar(..., searchState, searchField)`. Two open layouts (keyboard up: field and close button; keyboard away: also the selected tab's circle) and one spring, **measured** on two 60 Hz iPhone takes. Compose only (ports and Material 3 do not have it). The host supplies `imePadding` and Android back (the sample's `PhoneActivity --ez search true` shows both). Desktop tests only; not yet checked on a device.
- 1 November: the held lens beside the search button leans and grows into it as iOS's does (#107). iOS also draws the
  lens's outline over the button, seen through the lens; ours keeps the button on top (the lens does not refract the
  button yet). [Evidence](https://github.com/shayann07/liquidglass/blob/main/review/atlas/lens-over-search-2026-11-01/README.md).
- 1 November: the light held lens is clear to its lower rim (no inner line) and its shadow is outside it only, 0.35, 11 dp
  down with a 9 dp blur (was 0.45, half inside, 5 dp and 6 dp): 3.43 levels rms below it, was 7.18 (#104).
  [Evidence](https://github.com/shayann07/liquidglass/blob/main/review/atlas/light-lens-shadow-2026-11-01/README.md).
- 1 November: the light held-lens outline reads 227 against iOS's 226 with `heldEdgeTone` 217/255 (was 245 at 243/255) (#128).
  [Evidence](https://github.com/shayann07/liquidglass/blob/main/review/atlas/light-held-outline-2026-11-01/README.md).
- 26 December: that fade is 20/s now (the 12/s below was read with a replay finger that ran behind iOS's lens), and a lens thrown at the bar's
  end is squashed there and springs back. Desktop replays against docs/2 only, not checked on a phone.
- 1 November: a thrown lens's formation falls at 12/s once it slows (was 18/s), so it stays milky as it lands as iOS's
  does (#111 item 124). [Evidence](https://github.com/shayann07/liquidglass/blob/main/review/atlas/landing-lift-2026-11-01/README.md).
- 1 November: a travelling held lens sweeps icons round its caps (its rim mirror band 1.0 while it moves; taps keep 0.3)
  (#121). [Evidence](https://github.com/shayann07/liquidglass/blob/main/review/atlas/held-cap-mirror-2026-11-01/README.md).
- 1 November: the light Calm bar's top is shaded as iOS's is (240-241 over its top ~45 px, 245 below; 0.85 levels rms,
  was 3.15) (internal to light `Calm()`'s bar; no public API change) (#128). [Evidence](https://github.com/shayann07/liquidglass/blob/main/review/atlas/light-top-shade-2026-11-01/README.md).
- 1 November: a thrown lens no longer cuts the label under it (docs/2 8.6 s); the regression came from the 26 October
  band widening and is fixed where the rim faces down only (#94). [Evidence](https://github.com/shayann07/liquidglass/blob/main/review/atlas/label-band-2026-11-01/README.md).
- 1 November: glass follows the platform's accessibility settings by default (#115):
  - `GlassTabBar` follows Reduce Motion on Android and web. Other glass controls still take
    `GlassInteraction.ReducedMotion` from the app.
  - `LiquidGlassTheme` follows Increase Contrast on Android 14+ and web, and Reduce Transparency on web (Android has none).
  [Accessibility](accessibility.md).
- 1 November: a tap's moving selector rises into a glass lens (formation about .74, was .25) (#120). The
  faster tap spring proposed for #123 was dropped: it moved arrival further from iOS (104 ms rms, against main's 39).
  [Evidence](https://github.com/shayann07/liquidglass/blob/main/review/atlas/tap-transit-2026-10-27/README.md).
- 1 November: the bar's press swell starts about 120 ms into a still press, as iOS's does, not at touch-down; taps
  no longer swell the bar (#106). [Evidence](https://github.com/shayann07/liquidglass/blob/main/review/atlas/bar-press-onset-2026-11-01/README.md).
- 1 November: the selected ink brightens under a held lens, (8,151,255) to (30,173,255) against iOS 24-28,174-176, as iOS 27's does (#105).
  [Evidence](https://github.com/shayann07/liquidglass/blob/main/review/atlas/held-ink-lift-2026-11-01/README.md).
- 1 November: the Calm tab bar ticks a selection haptic on a tap and for each tab a held lens crosses, as iOS 27
  does (#116); `LocalHapticFeedback` silences it.
- 1 November: a still press forms the lens only once it is a hold. A still release loses the lens about 75 ms after
  the lift, as IMG_6756 does, instead of about 330 ms (#106). The bar's own press swell still starts about 65 ms
  earlier than iOS's. [Evidence](https://github.com/shayann07/liquidglass/blob/main/review/atlas/press-release-timing-2026-11-01/README.md).
- 27 October: eliminated green/black comb streaks during tap transits (#124) and channel crush at the lens rim (#108). In `GlassContentShaderSource.kt`, chromatic split `delta` scales with `abs(shift)` instead of a static band split, and transit ink dispersion is scaled by `GlassSelectorInkSplitShare`. Outward displacement is clamped to `max(shift - delta, 0.0)` in both shaders, preventing rim channels from sampling past the glass boundary.
  [Evidence](https://github.com/shayann07/liquidglass/blob/main/review/atlas/comb-streaks-2026-10-27/README.md).
- 1 November: the light Calm bar's shadow no longer bridges the gap to the search button (255 there, as iOS; was 251;
  #128). [Evidence](https://github.com/shayann07/liquidglass/blob/main/review/atlas/light-bar-shadow-2026-11-01/README.md).
- 1 November: at large text sizes (font scale 1.5+), holding a tab shows it magnified in a centred viewer, as
  iOS's Large Content Viewer does (#145). Authored threshold and size.
- 1 November: the sample's Calls and Contacts glyph figures are cut out, not painted (#129, sample only).
  [Evidence](https://github.com/shayann07/liquidglass/blob/main/review/atlas/glyph-cutouts-2026-11-01/README.md).
- 1 November: a perfectly still hold forms its lens again: since #133 the frame loop could sleep before the lens
  started to form (found replaying docs/2 5.4 s; a finger's jitter hid it on devices).
- 1 November: right-to-left tab bars put the selector on the tapped tab (it rested over the mirrored one; #161).
  Test: `GlassTabBarRtlTest`.
- 1 November: the resting dark Calm bar's rim dims through its caps as iOS's does (3.1 levels rms, was 8.4; #109). The cap
  outline itself is unchanged. [Evidence](https://github.com/shayann07/liquidglass/blob/main/review/atlas/cap-rim-fade-2026-11-01/README.md).
- 1 November: the focus ring no longer shows after a touch or synthetic press on desktop (every desktop touch replay
  showed it since #143); a pointer press hides it until the next key. Test: `aTouchedTabShowsNoRing`.
- 1 November: keyboard users can see which tab has focus: the focused tab draws a ring over the selector, in keyboard
  mode only (#117). [Evidence](https://github.com/shayann07/liquidglass/blob/main/review/atlas/tab-focus-ring-2026-11-01/README.md).
- 1 November: on desktop and web, the tab under a hovering pointer lifts (content 6% larger; authored, no recording
  measures iPadOS's hover) (#117). Touch paths are unchanged.
- 1 November: the sample matches iOS's Calls badge, icon position, glyph levels and search glyph to within a pixel or a
  level on IMG_6756 (#99, #110, sample only). [Evidence](https://github.com/shayann07/liquidglass/blob/main/review/atlas/sample-parity-2026-11-01/README.md).
- 28 October: held bar growth, overhang h, and search button fusion (#93). The held lens height ratio is
  calibrated to 1.183 (was 1.20), lowering the crown by 2 px to row 436 (height 220 px) and reducing bottom
  overhang h from 13.7 px to 12.3 px (matching iOS IMG_6756 measurements); held lens width on Keypad expands
  towards ~350 px (was ~335 px); search button fusion is disabled in dark appearance so the lens cleanly overlaps
  without bridging. [Evidence](https://github.com/shayann07/liquidglass/blob/main/review/atlas/held-bar-geometry-2026-10-28/README.md).
- 27 October: fast scrubbing flattens the held lens within measured bounds without crushing it to half height
  (minimum height 139 px vs 102 px; 386 × 160 px at 20.0 s vs 589 × 102 px previously, recovering to ~370 × 186 px).
  Rapid reversals decay accumulated strainDrive and suppress the scrub target (#119).
  [Evidence](https://github.com/shayann07/liquidglass/blob/main/review/atlas/scrub-flattening-2026-10-27/README.md).
- 28 October: the search button press flash, upright pull, and see-through overlap (#125).
  Magnifier glyph dims to ~0.50 alpha for 1 frame on touch-down and recovers over 50 ms (internal free-button feedback,
  opted in on `Pullable`). Diagonal pulls constrain to cardinal axes, preventing 20° tilt and eliminating glyph
  shear (internal free-button deformation). Leftward pulls into the tab bar show the bar end
  through translucent glass and soft shadow, eliminating the resting dark ghost.
  [Evidence](https://github.com/shayann07/liquidglass/blob/main/review/atlas/search-button-2026-10-28/README.md).
- 26 October: the held lens's outline is a squircle (a .7 blend toward n = 3, the exponent iOS's lens fits),
  not a capsule; its width profile against iOS moves from 27.5 to 7.1 px rms.
  [Evidence](https://github.com/shayann07/liquidglass/blob/main/review/atlas/lens-squircle-2026-10-26/README.md).
- 26 October: the held lens's refraction and fringes were rebuilt against the recordings (band 1.1, no seam,
  split proportional to the shift, spectral rim, narrow transit stretch); fringe energy is now 0.9-1.4x iOS's
  on four of five recordings, 0.2-0.6x on the long held drag. [Evidence](https://github.com/shayann07/liquidglass/blob/main/review/atlas/fringe-refraction-2026-10-26/README.md);
  the remaining differences are the [audit](https://github.com/shayann07/liquidglass/blob/main/review/atlas/ios-audit-2026-10-26/README.md) (#92-#104).
- Material 3 sliders mirror right to left: the fill now grows from the right edge to the thumb, and the
  range fill sits between the mirrored thumbs (#89). Desktop renders before and after:
  [evidence](https://github.com/shayann07/liquidglass/blob/main/review/atlas/material3-slider-rtl-2026-10-24/README.md).
- Custom-path field builds are about 15% faster on the desktop JVM, with bit-identical fields (paired
  run of `tools/benchmarks/pathfield`).
- A resize of a custom-path panel builds its field off composition and keeps the previous field until
  the new one is ready; the first field and any shape or padding change still build synchronously, so
  no frame shows the wrong outline. Bit-identical fields; seven new tests hold the build and check every
  composed frame:
  [evidence](https://github.com/shayann07/liquidglass/blob/main/review/atlas/pathfield-off-composition-2026-10-24/README.md).
- The custom-path field's distance transform skips the layer's far interior and seed pixels (7 November): 16-41%
  faster paired builds on the desktop JVM (1080 x 720: 53.1 to 31.2 ms p50), byte-identical to the upstream
  algorithm on 59 cases (#81). Desktop JVM only, no device timing:
  [evidence](https://github.com/shayann07/liquidglass/blob/main/review/atlas/pathfield-bounded-2026-11-07/README.md).
- The custom-path field builds in one packed narrow-band pass (9 November), replacing the 7 November bounded transform:
  2.1-2.35x faster than it on the desktop JVM (1080 x 720: 22.8 to 10.1 ms p50) and 78-82% fewer bytes allocated per
  build, byte-identical on #180's 59 cases, the trial's identity suite and a new test at the 1020 px fallback limit
  (#81). Desktop JVM only; Android device check pending:
  [evidence](https://github.com/shayann07/liquidglass/blob/main/review/atlas/pathfield-narrow-band-2026-11-09/README.md).

## Web demo first load (20 October, #78)

- 29 December: a first visit in Chrome on a computer opens the app after about 2 s on plain surfaces; the glass comes in when it is compiled, after about 20 s.
  Before, the app came with the glass. No first press stops the page for more than 0.22 s, the glass coming in for 0.7 to 1.1 s:
  [evidence](https://github.com/shayann07/liquidglass/blob/main/review/atlas/web-app-first-2026-12-29/README.md). Other browsers start as before.
- 27 December: Chromium on a computer links the five large glass programs in a hidden context, in the background, before the app starts; the loader counts them.
  Medians on a busy laptop, first visit: `#material3` 19.9 to 15.3 s, `#atlas` 36.5 to 22.1 s, longest freeze 13.6 to 0.67 s and 35.4 to 1.38 s; repeat visits
  unchanged. A second measurement on a calmer computer: `#material3` 15.6 to 16.2 s, `#atlas` 15.9 to 10.2 s, longest freeze 11.2 to 0.40 s and 15.3 to 0.60 s.
  The rule set beforehand was missed both times, by one and then four of ten first visits that opened later than before:
  [evidence](https://github.com/shayann07/liquidglass/blob/main/review/atlas/web-link-ahead-2026-12-27/README.md). Other browsers start as before.
- The demo showed a black page for 7.6 s unthrottled and 30 s on slow 4G on a first visit (a 4.46 MB gzip
  download, three quarters of it Skia's runtime, then about 2 s per opening frame compiling shaders). A
  loader now shows within 0.05-0.2 s; the time to a usable app is unchanged. Missing WebAssembly GC,
  failed downloads and lost WebGL contexts are reported on the page. Chromium only:
  [measurements](https://github.com/shayann07/liquidglass/blob/main/review/atlas/web-demo-load-2026-10-20/README.md).
- 24 October: both `.wasm` downloads start with the page (preloaded where WebAssembly GC exists), so Skia
  is ready 0.34-0.35 s sooner on emulated 4G (4.60 → 4.26 s fast 4G, 23.6 → 23.3 s slow 4G; unchanged
  unthrottled). Shader compilation is untouched and was not measurable on the software-GL machine used;
  brotli (22% smaller) awaits a hosting decision.
  [Measurements](https://github.com/shayann07/liquidglass/blob/main/review/atlas/web-demo-load-2026-10-24/README.md).

- 7 November: on a first visit the wait is shader compilation, not the download: ready after 11-17 s with the
  download done by 0.6 s, three ~40k-character glass programs taking 85% of the linking (about 3-4 s each); a repeat
  visit is ready in 1.2 s (Chrome, integrated GPU). The loader says so up front and, after 6 s, names the wait (downloading, then compiling). Fewer or cheaper programs is
  open; not measured on Firefox, Safari or a phone.
  [Measurements](https://github.com/shayann07/liquidglass/blob/main/review/atlas/web-demo-shader-compile-2026-11-07/README.md).
- 15 November: the path-field and placeholder images are premultiplied, so Skia compiles fewer glass programs: heavy 5 to 3, total 49 to
  46 on `/#material3`; 6 to 4 and 36 to 33 on Atlas Studio. Pixel-identical on the desktop replay. Load time not re-measured (no quiet
  machine); the wide-input material variant is still a second program.
  [Evidence](https://github.com/shayann07/liquidglass/blob/main/review/atlas/web-demo-one-program-2026-11-15/README.md).
- 22 December: cold first visits of the 1.1.0 candidate against the deployed build, Chrome on an RTX 3050 laptop
  (Direct3D 11), machine busy with other builds: ready in 36-66 s against 31-45 s, almost all of it shader linking. The
  candidate's three large programs are about 10,000 characters longer and linked 1.1-1.9x slower in every paired load.
  All loads rendered. Only the loader's text changed.
  [Measurements](https://github.com/shayann07/liquidglass/blob/main/review/atlas/web-cold-load-2026-12-22/README.md).
- 25 December: glass without a selector's body draws with a smaller program on desktop and web. Cold first visits, five interleaved loads
  each, Chromium headless shell on the same laptop, busy: Atlas Studio ready in 17.1 s, was 27.9 (medians); `#material3` 16.3, was 22.1. Pixels
  unchanged. Open: on `#material3` the first press of the switch still freezes the page, for 8-13 s (14-25 s before), another early press can for 5-7 s
  (7-9 before), and the selector still links the full program. Not measured: an idle machine, installed Chrome, Firefox, Safari, a phone.
  [Measurements](https://github.com/shayann07/liquidglass/blob/main/review/atlas/web-cold-load-2026-12-25/README.md).
- 25 December, later: the first press of the switch on `#material3` freezes the page for 0.6 s, was 17.2 s in the same session, and the second no longer does (was
  6.4 s); medians of six cold loads each, same laptop and browser, busy. A clear lens has a small program of its own on desktop and web, and the card behind it
  reuses its program. The held switch differs on 2 pixels by one level. Atlas Studio loads the small program at the start, 0.4-0.9 s more.
  [Measurements](https://github.com/shayann07/liquidglass/blob/main/review/atlas/web-switch-first-press-2026-12-25/README.md).
- 26 December: pressing the segmented row on `#material3` no longer freezes the page. In six cold loads of the old build one of the first presses stopped it for
  3.4-5.5 s each time (median 4.1); in six of the new one the longest stop was 0.09 s. Same laptop and browser, one or two other builds running. `ready` is not later. Open:
  frosted bars, and clear or legacy glass, are not covered; Firefox, Safari and a phone were not measured. [Measurements](https://github.com/shayann07/liquidglass/blob/main/review/atlas/web-segmented-first-press-2026-12-26/README.md).
- 26 December: a glass shader no longer fails to compile ("division by zero") when the layer it samples holds nothing. Seen on Windows, 126 errors in 1,200 frames of one app, now
  none; no visible glass was missing there. Not checked on Android. The generated ports keep the old text until they are regenerated. [Cause and test](https://github.com/shayann07/liquidglass/blob/main/review/atlas/glass-empty-input-2026-12-26/README.md).

## Scoring tools (7 November, #101)

- Light holds and drags now have a score (`tools/measure_light_hold.py`): against IMG_7049 the
  held and dragged lens dims the bar's upper rim band 5-6.5 levels more than ours and its shadow is 6 lighter; the
  replay and the recording align at 35.7 s, not the 36.0 s the script was cut with. Replays record which script they came
  from and the fringe scorer refuses a mismatch; `--content-split` adds a first page-edge colour-split figure under the lens
  (ours 3.7 px, iOS 0.6). `--content-core 40` (16 November) leaves out the rim band: ours 5.3-5.6 px against iOS 1.1-1.2 on
  16-19 edges (loose), so a split persists away from the rim (not a subtraction from the whole-lens figure: different edges). Desktop replay, no optics changed:
  [record](https://github.com/shayann07/liquidglass/blob/main/review/atlas/scoring-tools-2026-11-07/README.md).

- 18 November: `--content-split --rim-exclude 24` separates page edges inside the rim band from the interior (IMG_6756: ours 2.95
  and 3.02 px, iOS 0.57 and 0.62, away from the lens 0.00 both); `measure_light_hold.py --geometry` scores cropped and phone captures
  (IMG_7049 gate unchanged at +6.5 / -6.2); `tools/pixel/replay_script.sh` replays a finger path on the Pixel (dry run only);
  `tools/measure_formation_continuity.py` (#103) is new. IMG_7048 is cut, not yet rendered or scored. No optics changed.

## First tap after install (20 October, #71)

- The first tab bar tap after install had one 326-352 ms frame on a Pixel 7: the selector's layers were
  reallocated as its pad followed the deforming body, and the first frame at a new size compiled a new GPU
  pipeline for the glass shader (265-286 ms, traced). The pad is now held at its largest: the slowest
  first-tap frame is 67-91 ms, cold start unchanged (medians 135.5 and 136 ms). The library baseline profile is
  removed (no measurable gain). [Evidence](https://github.com/shayann07/liquidglass/blob/main/review/atlas/first-tap-fix-2026-10-20/README.md).

## Material 3 polish (20 October, #79)

- `Slider` and `RangeSlider` tracks run under the thumb's whole travel; they stopped half a thumb short
  of each end. `GlassSliderTrackTest` pins it. The showcase's mini player is inset from the card's edge
  and shows a pause glyph; its hero cover is capped at 280 dp on wide windows. Desktop Skia renders before
  and after, and a Pixel 7 capture: [evidence](https://github.com/shayann07/liquidglass/blob/main/review/atlas/material3-polish-2026-10-20/README.md).
  Browser captures of the web demo (Chrome) show the same fix.

## Compose maintenance on main

Issues #80 and #82 are addressed by active nested-theme view lifetime and matching
cache/build geometry: whole-pixel size and exact recording-grid padding, including fractional
origins at reduced render scales. The first part of #81 adds shader-capability gating and transform-buffer
reuse capped at 256k retained pixels (~4.25 MiB). Larger fields use temporary storage.
Size-only rebuilds now run off composition (24 October) and the transform skips the far interior
(7 November); device timing under #81 remains. Measurements are desktop allocation evidence, not physical-device frame-time evidence; the
first build and shape changes remain synchronous.
See [verification and limits](https://github.com/shayann07/liquidglass/blob/main/review/atlas/compose-cache-field-2026-10-20/README.md).

## 1.0 (20 October)

- **Parity scoreboard.** All five iOS recordings replayed through the 1.0 build and scored in display
  colours: resting bar 0 on all five, tap pill +0.8 / -2 (was -8.9 / -7.7), held lens -0.1 / +1 on black
  pages and -5 over content (was -13), tracking unchanged. No region regressed.
  [Record](https://github.com/shayann07/liquidglass/blob/main/review/atlas/reference-replay-2026-10-13/README.md#remaining-differences).
- **First use on a Pixel 7.** One 317-370 ms frame on the first tap after installing (GPU shader
  compilation, cached per install); later cold starts 29-65 ms. A library baseline profile ships; it did not
  change these numbers measurably. [Evidence](https://github.com/shayann07/liquidglass/blob/main/review/atlas/first-use-2026-10-20/README.md).
- **API.** Kotlin ABI dumps under `api/`, checked in CI. Nothing was deprecated, so nothing was removed.

## Qt Quick and Unity (20 October)

- **Qt Quick** (`ports/qt`): `GlassSurface` over a live `ShaderEffectSource` of the item behind it.
  Shaders generated from the production SkSL, compiled with `qsb` and rendered offscreen under Xvfb on
  Mesa's software OpenGL in CI, with pixel checks. Since then it has run on graphics
  cards on Windows, Linux and an Intel Mac, and CI covers Qt 6.8 to 6.12. [Guide](qt.md).
- **Unity** (`ports/unity`): Built-in and URP shaders plus `GlassSurface`. The generated HLSL compiles
  with FXC (`ps_5_0`) and renders on D3D11 WARP in CI; the material equals the CanvasKit port's. On
  28 December it ran in the Unity editor (6000.7, 6000.3 LTS and 2022.3 LTS, Built-in and URP) and in Windows apps built with 6000.7. No phone, Mac or console yet.
  [Guide](unity.md).

## .NET MAUI (20 October)

`LiquidGlass.Maui` (`ports/dotnet/LiquidGlass.Maui`, published from 1.0.0) puts `GlassSurface` over the app's own
MAUI views on Android and Windows. The backdrop is drawn from the element's native view. The demo runs on a
Pixel 7, with the glass following the page as it scrolls. The first device run found that MAUI's
`CaptureAsync` copies window pixels on Android, so the glass refracted itself; it now draws the view.
Not run: the Windows target (it builds and packs in CI). Not measured: frame timing.
[Guide](native-dotnet.md#net-maui),
[evidence](https://github.com/shayann07/liquidglass/blob/main/review/atlas/maui-2026-10-20/README.md).

## Flutter on pub.dev (20 October)

The Flutter package is publishable as `liquiglass` (pub.dev refuses `liquidglass` as too close to
`liquid_glass`): pub.dev metadata, a package CHANGELOG, a screenshot, platforms without iOS, and
`flutter pub publish --dry-run` clean. Its version follows `VERSION_NAME` (`-SNAPSHOT` as `-dev`).
A `pub-dev` job in the publish workflow publishes each tag through pub.dev's automated publishing, once
the owner's first upload exists ([publishing](publishing.md#pubdev-once)). 1.0.0 was uploaded by hand on
20 October: <https://pub.dev/packages/liquiglass>.

## Flutter (19 October)

`liquiglass`, liquidglass for Flutter (`ports/flutter`) puts `GlassSurface` over the live backdrop on
Impeller: a backdrop filter running the production shader, generated from its SkSL export. The Dart
material equals the CanvasKit port's uniforms to 1e-6, the shader compiles and loads in `flutter test`,
and the example refracts a scrolling list on the Android 17 emulator (OpenGL ES). Approximated: the
wide tone kernel (thirteen taps). On 20 October it ran on a Pixel 7 on Impeller's Vulkan backend too. Frame timing was
measured on 22 December on a budget tablet (Unisoc T606, Mali-G57, Vulkan): the example scrolled at 14-17
frames a second with its two glass surfaces (raster p50 61-71 ms) and 58.5 without them
([measurement](https://github.com/shayann07/liquidglass/blob/main/review/atlas/flutter-frame-timing-2026-12-22/README.md)).
On 25 December the same build kept the 90 Hz of a Pixel 7 with the glass on (raster p50 2.9-3.1 ms, 2.2-2.5 without);
the shader regenerated since then has not been timed. [Guide](flutter.md),
[evidence](https://github.com/shayann07/liquidglass/blob/main/review/atlas/flutter-2026-10-19/README.md).

## React Native (19 October)

`@shayxo.dev/liquidglass-react-native` (`ports/react-native`, on npm from 0.2.1) puts `GlassSurface` and `GlassLens` in a
React Native Skia `<Canvas>` on Android and React Native Web, with the production shaders: a small
adapter runs the CanvasKit painter unchanged on React Native Skia's API. In React Native Skia's headless
build (CanvasKit, software) the adapter's glass equals CanvasKit's, no channel off by more than 1, and
the components render in an element tree. The demo app runs on the Android 17 emulator (a first run
there found surfaces drawing nothing, fixed by raster offscreen surfaces) and, on 20 October, on a Pixel 7. The backdrop
is a snapshot.
[Guide](react-native.md), [evidence](https://github.com/shayann07/liquidglass/blob/main/review/atlas/react-native-2026-10-19/README.md).

## WPF and Avalonia (19 October)

- `LiquidGlass.Wpf` (new): glass over native WPF content. The host's own WPF subtree is captured as
  the backdrop, and the glass is drawn into a `WriteableBitmap` under ordinary WPF labels.
  `WpfDemo --capture` renders it offscreen and checks the pixels; it runs in CI on Windows.
  [Evidence](https://github.com/shayann07/liquidglass/blob/main/review/atlas/wpf-2026-10-19/README.md).
- `LiquidGlass.Avalonia` (new, .NET 8): the same over native Avalonia 12 content on Windows, macOS
  and Linux. Avalonia 12 accepts the painter's SkiaSharp 4. `AvaloniaDemo` renders headlessly with
  Avalonia's Skia renderer and checks the pixels, in CI on Linux and Windows.
  [Evidence](https://github.com/shayann07/liquidglass/blob/main/review/atlas/avalonia-2026-10-19/README.md).

## Public Compose API (18 October)

The Compose API was replaced on 18 October by one root and one modifier, named after SwiftUI's:
`LiquidGlassTheme { App() }` around the app, `Modifier.glassEffect(glass, shape)` on any element,
`Glass` variants (`Regular`, `Clear`, `Identity`, and the measured `Lens`, `TabBar`, `Toolbar`),
`GlassEffectContainer` and `glassEffectID`. `GlassTabBar` takes no state. The state-and-modifier
API and `GlassScene` are internal now; the [API reference](api-reference.md#removed-18-october)
maps each removed name to its replacement.

Glass is drawn in an overlay above the theme's recording, on every platform, so it never samples
itself. Two consequences are open limits: glass draws above content that is not glass, and an
ancestor's alpha does not fade it ([Limitations](limitations.md#glass-draws-above-content-that-is-not-glass)).
Skia's own backdrop (desktop and web) was considered and set aside on 19 October: it fixes the
stacking but blanks glass under any translucent ancestor, which every fade animation creates
([spikes](https://github.com/shayann07/liquidglass/blob/main/review/atlas/backdrop-spikes-2026-10-18/README.md)). The overlay stays on every platform.

Evidence: `GlassEffectTest` in the desktop render suite checks that a lens magnifies the page and
not its own content at the top level, under a `graphicsLayer` and inside a scrolled column; that a
click reaches the element under interactive glass; that `Glass.Identity` draws no glass; the
stand-in without a theme; merging in a container; and a `glassEffectID` morph. These are desktop
JVM renders, not a physical-device record; this page links no device record for the new API yet.

## Web component (18 October)

`<liquid-glass>` (`ports/npm`, npm package `@shayxo.dev/liquidglass`) brings the material to any
web page or framework as a custom element; its content stays ordinary HTML. `engine="html"` refracts
the live page with `backdrop-filter`: an SVG displacement map computed from the shader's own geometry in
Chromium, a frosted blur in Firefox and Safari. It is a CSS approximation of the material, with
inherited numbers checked against the Kotlin sources and the CSS-only values labelled authored.
`engine="canvas"` draws the production shaders through the CanvasKit painter over a source the page
supplies. [Guide](web-component.md).

Evidence: 27 Node unit tests and 7 Playwright tests in Chromium 156 (headless shell), and captures of
both engines in light and dark
([record](https://github.com/shayann07/liquidglass/blob/main/review/web-component-2026-10-18/README.md)).
Firefox 157 and WebKit 27.2 (Playwright, headless) upgrade the element, select the frosted path and
run the canvas engine, but their headless builds render no `backdrop-filter` blur at all, so the frosted
look there is unverified. Not checked: Safari, mobile browsers, a physical device, comparison with iOS.
The ports' surfaces bind `Glass.Regular`'s light, `GlassLight.Default`, with a `light` option (19 October; the default was (-0.35, -0.94) then and is (0, -1) since 19 November, above).

## Material 3, the plugin and the BOM (18 October)

- `liquidglass-material3` (new artifact): glass versions of the Material 3 components with the same
  names and parameters ([guide](material3.md)). Default look: iOS 26 shapes and motion in the app's
  colour scheme; bars take `layout = GlassLayout.Material`. Dialogs, sheets and menus are drawn in the
  app's window (`GlassOverlay`), so their glass refracts the app behind them. The tab bar, segmented
  controls and tab rows use the measured Calm tab bar; the other components' looks are authored, not
  measured against iOS.
- `liquidglass-bom` (new) and the Gradle plugin `dev.shayxo.liquidglass` (new): one line adds the right
  artifacts; `liquidGlassAdopt` switches an app's Material 3 imports once. Published in 0.2.0.
- Release pipeline (19 October): one tag publishes the library, Material 3, the BOM and the plugin to
  Maven Central (the plugin through its marker, no Plugin Portal account needed), the web component to
  npm and the four .NET packages to NuGet, then creates the GitHub release. Pull requests touching it
  run it as a dry run. Rehearsed locally: a new desktop project applied the plugin by its ID, adopted a
  `Button` and compiled. NuGet publishes through trusted publishing; npm uses a token for its first
  release, then trusted publishing too ([publishing](publishing.md)).
- Evidence: [Material 3 renders](https://github.com/shayann07/liquidglass/blob/main/review/atlas/material3-2026-10-18/README.md).
  Android: the showcase and Atlas render on a Pixel 7 (Android 17) with every glass element and its
  content, at the same frame rate as the pre-Phase-2 build in a paired run, and on the Android 37.1
  emulator ([evidence](https://github.com/shayann07/liquidglass/blob/main/review/atlas/android-material3-2026-10-18/README.md)).
  The browser build runs (live demo, `#material3`).

## Android frost fix (19 October)

- Tall frosted glass on Android (a sheet at the bottom of the screen) showed the page only in a band at
  its top. Fixed by blurring the backdrop in a nested layer on Android; desktop and web unchanged.
  [Evidence](https://github.com/shayann07/liquidglass/blob/main/review/atlas/android-frost-2026-10-19/README.md),
  on a Pixel 7.

## Material 3 coverage (19 October)

- Every Material 3 component with a container now has a glass version. New this pass: icon toggle
  buttons, elevated chips, `RangeSlider`, `Surface`, tooltips, drawer sheets and items, the date and
  time picker dialogs, and the leading-icon and scrollable tab rows. The codemod knows them all.
- Two limits closed:
  - Back dismisses the glass dialogs, sheets, menus and tooltips.
  - `ModalBottomSheet` has its partially expanded stop (half the window).
  - Both are covered by `GlassMaterialComponentsTest.backDismissesOverlaysAndATallSheetStopsHalfway`.
- Evidence: [coverage renders](https://github.com/shayann07/liquidglass/blob/main/review/atlas/m3-coverage-2026-10-19/README.md),
  and an interaction test for the toggle and the tooltip.

## iOS 27's rim (19 October)

- `GlassStyle.outerContour` (new, opt-in): iOS 27's dark contour outside the outline, strongest at
  the unlit sides, with measured values (0.61 dark, 0.31 light). The Material 3 components adopt it
  with the measured overhead light and zero dispersion, which is an authored choice of measured
  values. Core presets are unchanged and the core suite's tolerances still hold.
- Evidence: [iOS 27 rim renders](https://github.com/shayann07/liquidglass/blob/main/review/atlas/ios27-rim-2026-10-19/README.md).
  Lone elements and `GlassEffectContainer`'s merged shapes draw it. The tab bar's measured styles
  keep their own cap contour and are unchanged.

## Glass quality pass (18 October)

- Material 3 panels (cards, dialogs, sheets, menus, snackbars, the search results panel) are frosted
  with the measured system-backdrop sigma, 7.7 dp (`GlassMaterialDefaults.panel`). Using it for
  in-app panels is authored. Controls are unchanged. No measured constant changed and the core
  library is untouched.
- The showcase is redesigned (music library, mesh wallpaper, detailed covers).
- Evidence: [glass quality renders](https://github.com/shayann07/liquidglass/blob/main/review/atlas/glass-quality-2026-10-18/README.md),
  on a Pixel 7 and on desktop. They are not a calibrated comparison against iOS. Rim and specular
  work toward iOS followed on 18 November (#202, #109, above) and is on by default, not opt-in; see
  the `Default look changed` lines in the 1.1.0 entries of the changelog.

## Atlas and the current material

![Native Windows Atlas grid scene](https://raw.githubusercontent.com/shayann07/liquidglass/b46207d665725a0aa841102bfbdcbe74aaf4ac3c/review/atlas/wide-input-2026-10-11/static.png)

Native app-buffer capture from the clipped-input checkpoint. The grid shows continuous magnification;
the card and navigation remain anchored. This resting view is not proof of continuous motion or FPS.
Atlas now selects a discrete GPU where available and prints the actual adapter. The owner's tested
hybrid machine selected NVIDIA RTX 3050; an OpenGL override selected Intel and was not an equivalent
backend comparison. [GPU evidence](https://github.com/shayann07/liquidglass/blob/b46207d665725a0aa841102bfbdcbe74aaf4ac3c/review/atlas/gpu-2026-10-11/README.md).

## Features and integration paths

| Use case | Entry point | Responsibility and scope |
| --- | --- | --- |
| Compose app | `LiquidGlassTheme` at the root and `Modifier.glassEffect` | One recording per theme; the element keeps layout, actions and semantics |
| Compose for Web | the same Compose APIs, `wasmJs` target | Same Skia actuals as desktop (`skikoMain`); `:web` runs Atlas in the browser ([record](https://github.com/shayann07/liquidglass/blob/main/review/atlas/web-2026-10-18/README.md)) |
| Full optical control | `Glass(style = GlassStyle(...))`, `GlassEffectContainer`, `glassEffectID` | Every optical parameter and the historical presets; the explicit state API was removed on 18 October |
| Free magnifier | `GlassStyle.clearLens` / native `DrawLens` | Continuous mapping; distinct from a held navigation selector |
| Calm navigation | `GlassTabBarStyle.Calm()` | Tap/held travel, landing recovery, whole-bar off-axis strain and separate appearance |
| Portable production renderer | CanvasKit `createGlassScene` / `createGlassPainter` | Production shaders, explicit source, density, lifecycle and input |
| Any web page or framework | `<liquid-glass>` (npm `@shayxo.dev/liquidglass`) | HTML engine: the live page, a CSS approximation (refraction in Chromium only); canvas engine: production shaders over a supplied source |
| Lightweight browser lens | `ports/web` | Dependency-free lens preview; not the full material |
| Native .NET | `GlassPainter`, `CalmInteraction`, `GlassFeedback` | SkiaSharp material and whole-surface input; host schedules redraws |
| Existing WinForms controls | `ControlBackdrop.Capture` | Owned control subtree only, explicit invalidation/lifetime and supported-type limits |

[Compose setup](getting-started.md), [API](api-reference.md), [generic interaction](generic-interaction.md),
[cross-stack contracts](porting.md) and [.NET setup/examples](https://github.com/shayann07/liquidglass/blob/b46207d665725a0aa841102bfbdcbe74aaf4ac3c/ports/dotnet/README.md).
No adapter silently captures the system desktop or another application.

## Navigation shape and appearance

**13 October: first continuous comparison.** Both iOS recordings were replayed gesture by gesture
through the real renderer at a deterministic 60 fps and compared as sequences (taps, stationary
hold, early and formed throws into both walls, held reversals, the soft landing on Contacts).
Five visible defects in the handoff build were corrected in `GlassTabBarStyle.Calm()`:

- a tapped selector now travels as refracting glass instead of fading to an invisible ghost;
- a thrown lens stays formed through travel and the wall impact, then becomes the inset;
- wall landings are a wide flattened capsule, not the tall circle of the former impact model
  (kept as `GlassPoseSpec.CalmImpact` for comparison);
- the grasp follows a fast throw closely (default 78/s instead of the authored 40/s);
- the held rim is a soft refractive band, not a white specular outline;

and the dark material was recalibrated to the recordings. A second pass added
`GlassTabBarAccessory`: the held bar now fuses with a neighbouring search button through a liquid
neck, as iOS 26's Phone bar does. A third pass matched fast held reversals: the lens stays under
the finger through Video 2's sweeps and a hold forms in about 80 ms. A fourth pass matched the lens's rim, band glow and
interior clarity, and the bar's rim, to measured grey levels; a fifth gave the moving lens a
reflective rim at its caps and selected ink under the whole lens: bar 45 at rest and 53 held, resting
selector 28 against the reference's 24–30 (previously 6–8). A sixth pass (14 October) made wall
landings press into the bar's end and narrow from behind (241 → 285 px, as measured) instead of
flying past it, and corrected the comparison scene's resting pill to the measured 95 pt. A seventh
pass corrected the inferred input (hold onset and wall-throw lift), enlarged the moving lens's
cap swirl with faint fringes, made the held bar reach toward the finger (edges within 2–5 px of
iOS) and redesigned Atlas Studio. An eighth pass matched the bar's release after lift, so the
search-button neck parts on time. A ninth pass (14 October, second half) scored every wall landing
rather than one: after the lift the trailing edge travels on underdamped (rms 4.9 px over nine
landings, 15.4 before; the 9.9 s landing now narrows like the others), a formed lens presses past
the bar's end as iOS's does, the moving lens's caps draw content out radially (and a clamp that had
halved the rim mirror was fixed), and the search button's neck gives way to an arriving lens. A tenth
pass scored the left-wall landings too (rms 4.1 px); an eleventh made the bar relax while its lens is
dragged, as iOS's does, which brought the search-button neck to a median 0 ms of iOS's (67 before),
and the ports now draw the selected ink inside the selector. A twelfth pass fixed the held lens's
selected ink (scaled about the wrong point, 17 px off) and a frame-loop wake that left throws from a
still hold 1.5 frames behind the finger, made the moving lens widen and flatten as iOS's does
(458 x 145 px at its fastest reversal, ours 427 x 144), gave the held lens a thin grey outline
instead of a white ring, and let a tapped selector bend icons along its top and bottom edges. A
thirteenth placed the held lens on the bar's pressed tab with the bar no longer reaching past it,
restored its inward glow as a floor, and matched the page text seen through it. A fourteenth
matched what the held lens shows of the page beneath it and corrected the inferred reversal
input from the recording's own icon-crossing times. The Calm selector's motion, gestures and material are ported to the
CanvasKit and .NET packages, checked against the Kotlin controller and material factory. On Android, the
selector and Atlas Studio were verified on an API 37 emulator through the AGSL path
([emulator record](https://github.com/shayann07/liquidglass/blob/main/review/atlas/android-emulator-2026-10-14/README.md));
no physical device was available.

![Before and after at the same replay instants](https://raw.githubusercontent.com/shayann07/liquidglass/main/review/atlas/reference-replay-2026-10-13/before-after.png)

Our renders only; the private reference is not published. Finger timing is inferred from the
recordings. Method, numbers and the remaining differences (bar/search fusion while held, weaker
stretch on fast reversals, later hold onset, smaller ink magnification in transit, more smeared
text under the bar) are in the
[reference-replay record](https://github.com/shayann07/liquidglass/blob/main/review/atlas/reference-replay-2026-10-13/README.md).

Earlier work this builds on: resting tap travel and held formation are separate; press expansion
and whole-bar strain are separate, and the selector gets no independent perpendicular squeeze;
layout and hit targets stay fixed. The 12 October tap-appearance calibration (25 interior patches,
repeated short-tap width residual up to 20.64 px) predates this comparison and is superseded for
tap optics by the change above.

### Evidence map

| Change / investigation | Primary record |
| --- | --- |
| Continuous magnifier, calm controls, Atlas redesign, original extreme envelopes | [Stabilization record](https://github.com/shayann07/liquidglass/blob/b46207d665725a0aa841102bfbdcbe74aaf4ac3c/review/ATLAS-STABILIZATION.md) |
| Coupled short/long tap shape | [Paired original/source comparison](https://github.com/shayann07/liquidglass/blob/b46207d665725a0aa841102bfbdcbe74aaf4ac3c/review/atlas/phone-tap-volume-2026-10-09/README.md) |
| Both endpoint landings and remaining cap recovery | [Landing sequence](https://github.com/shayann07/liquidglass/blob/b46207d665725a0aa841102bfbdcbe74aaf4ac3c/review/atlas/phone-landing-sequence-2026-10-09/README.md), [shape-aware edge](https://github.com/shayann07/liquidglass/blob/b46207d665725a0aa841102bfbdcbe74aaf4ac3c/review/atlas/phone-edge-2026-10-09/README.md) |
| Rejected dark-disc appearance and corrected substrate tint | [Native before/after](https://github.com/shayann07/liquidglass/blob/b46207d665725a0aa841102bfbdcbe74aaf4ac3c/review/atlas/inset-material-2026-10-10/README.md) |
| Repeated adjacent-trip timing and residual width error | [Short-tap audit](https://github.com/shayann07/liquidglass/blob/b46207d665725a0aa841102bfbdcbe74aaf4ac3c/review/atlas/short-tap-timing-2026-10-10/README.md) |
| Separate tap pigment/ink, calibration and verification | [Initial optical audit](https://github.com/shayann07/liquidglass/blob/b46207d665725a0aa841102bfbdcbe74aaf4ac3c/review/atlas/tap-optics-audit-2026-10-11/README.md), [candidate](https://github.com/shayann07/liquidglass/blob/b46207d665725a0aa841102bfbdcbe74aaf4ac3c/review/atlas/tap-optics-candidate-2026-10-11/README.md), [long-tap recovery](https://github.com/shayann07/liquidglass/blob/b46207d665725a0aa841102bfbdcbe74aaf4ac3c/review/atlas/long-tap-appearance-2026-10-12/README.md) |
| GPU clipping seam and retained blur/input behavior | [Clipped-input regression and native proof](https://github.com/shayann07/liquidglass/blob/b46207d665725a0aa841102bfbdcbe74aaf4ac3c/review/atlas/wide-input-2026-10-11/README.md) |
| Rendering cost, natural recording, retained selection failure | [Frame/input investigation](https://github.com/shayann07/liquidglass/blob/b46207d665725a0aa841102bfbdcbe74aaf4ac3c/review/atlas/frame-cost-2026-10-13/README.md) |
| Portable production shaders and scene | [CanvasKit guide](https://github.com/shayann07/liquidglass/blob/b46207d665725a0aa841102bfbdcbe74aaf4ac3c/ports/skia/README.md) |
| Native .NET material, motion and controls | [Painter](https://github.com/shayann07/liquidglass/blob/b46207d665725a0aa841102bfbdcbe74aaf4ac3c/review/atlas/dotnet-2026-10-10/README.md), [calm interaction](https://github.com/shayann07/liquidglass/blob/b46207d665725a0aa841102bfbdcbe74aaf4ac3c/review/atlas/dotnet-calm-2026-10-13/README.md), [native backdrops](https://github.com/shayann07/liquidglass/blob/b46207d665725a0aa841102bfbdcbe74aaf4ac3c/review/atlas/dotnet-controls-2026-10-13/README.md) |
| Contact shadow inside the backdrop at `renderScale` below 1 (fixed 17 October) | [Performance guide](performance.md#rendering-at-reduced-resolution), `GlassContactShadowScaleTest` |

These links are pinned to a published source checkpoint so the evidence remains reproducible.
For later status, follow the repository's [progress](https://github.com/shayann07/liquidglass/blob/main/dev/PROGRESS.md)
and [full checklist](https://github.com/shayann07/liquidglass/blob/main/dev/TODO.md).

## Native .NET interaction and controls

![Nine native interaction phases](https://raw.githubusercontent.com/shayann07/liquidglass/b46207d665725a0aa841102bfbdcbe74aaf4ac3c/review/atlas/dotnet-calm-2026-10-13/native-phases.png)

`CalmInteraction` takes logical bounds, cumulative displacement and monotonic seconds. It preserves
release/re-grab continuity, viewport containment, reduced-motion reset and resize cancellation.
The native implementation matches 144 portable states and 107,520 independent outline probes. Twelve
native check groups and nine app-owned phases pass. Held/release images match exactly; recovery
and reduced motion return to baseline, with 1,092 foreground pixels remaining anchored.

![Native controls: before, text change, state change, glass and resize](https://raw.githubusercontent.com/shayann07/liquidglass/b46207d665725a0aa841102bfbdcbe74aaf4ac3c/review/atlas/dotnet-controls-2026-10-13/comparison.png)

The separate WinForms adapter records an owned Panel/Label/TextBox/CheckBox subtree. Actual TextBox
glyph changes alter 1,522 pixels within its bounds, independently of background changes. Identity
lens pixels, refraction, resize, retained-source failure and UI-thread checks pass. The example
keeps native controls interactive beside their glass preview. RichTextBox/ActiveX are rejected;
hidden children, custom controls and overlapping container order retain documented limits.

This completes usable whole-surface feedback and one native control-capture path; the native Calm
navigation selector (motion, gestures and the Compose material) is also ported. Additional
frameworks, high-level portable refracted foreground, ported selected ink and universal widget
capture remain incomplete. No NuGet package was published.

Packaging (18 October): the painter is packed as `LiquidGlass` and the Windows Forms host as
`LiquidGlass.WinForms`, at the library's version, with Source Link and symbols. CI packs both on Linux
and Windows and checks each package's readme, NOTICE, licence, version, assembly and embedded shaders.
Publishing waits for the owner.

## Verification and performance

| Evidence | What it proves | What it does not prove |
| --- | --- | --- |
| Inspected cea1913 hosted XML: 344 library passes, 27 optional skips, 3 Atlas passes; Android build | Exact regression/build checkpoint | Full iOS equivalence or physical Android validation |
|43 inspected NVIDIA native motion phases | App-owned rendering and selection/layout assertions | Continuous matching trajectory or presented FPS |
| af333fa: all ten required hosted checks green | Native calm update passes Windows/Linux, docs/security and existing build gates | Later commits need their own CI |
| b46207d: all ten required checks green, including native Windows controls; five local states inspected | Standard-control capture, glyph updates, identity/refraction and failure guards | Other control types, hosts and display performance remain unverified |
| Controlled wide-input old/new/new/old comparison | About 3 ms additional median redraw submission cost | Display latency or all-scene performance |
| Natural recording and JFR | UI picture-recording/dispatch observations; 491 ms Direct3D lock wait inside one forced redraw | GPU execution/presentation timing or a complete lag diagnosis |

The original local V3 gesture timeout is preserved alongside its unchanged-source passing retry.
One natural replay failed bottom-right selection; two later observed replays passed. That failure's
cause remains unresolved. Windows refused the process-filtered PresentMon ETW session; no display
trace was produced and no permission changes were made. See [performance](performance.md).

## What remains

1. Remaining differences from the continuous comparison: the 9.9 s landing peaks 6 px short of
   iOS's and the left width series' first frames narrow up to 11.2 px less, both of the size of one
   frame of the inferred lift; the neck parts 100 ms late at one release (34.8 s). In display
   colours (since 15 October, five recordings) the rest, held and tap levels are within 0-4 grey
   levels; since pass 18 the pill and lens pass page content as iOS's do and text under the bar is
   one soft copy. Since 17 October the held lens no longer passes the raw page, so text under it
   is veiled as under iOS's; it adds the raw page blurred (`GlassStyle.rawBlur`, 0.5 / 50 dp since 18 October), so
   it lifts over content as iOS's does (text p50 83 against 82, black unchanged); its top band near
   the rim still reads 11 below iOS's. `GlassTabBarStyle.slotWidth` lays tabs on set slots as
   WhatsApp's bar does (all five centres within 2 px), in Compose and both ports.
   `GlassTabBarStyle.CalmClear()` was the clearer bar of WhatsApp and the App Store (bar 53 against
   iOS's 54 over a grey card, Calm 46), in Compose and both ports; with `legibility` 2.5 it compresses
   text under it (p50 / p75 67 / 98 against iOS's 69 / 80). WhatsApp's motion lands 14/14 and settles a
   median 21 ms early, read by one tracker on both sides with inferred input. Light `Calm()` is measured
   on the owner's light recording (bar 0.59 of the page + 115, rim, shadow, pill, lens outline, tap
   optics, and since 18 October the held lens's shadow, cast by the lens rather than its node).
   The owner's device check (18 October) changed five things: icons hold still on taps, taps travel
   as a lens, the held lens no longer shows the bar's outline as a second capsule, the search button
   follows a swipe less, and a held lens joins the search button through a neck; the bar's rounded
   ends lens what lies beyond them (`capFold`). The dark held lens is within 4 levels of iOS's in every
   region (2.8 rms), and the search button's sideways release springs as iOS's does (x damping 0.3).
   Text under a tab bar is one soft copy
   in both appearances (IMG_7049), as the Calm presets draw it.
   The search button presses, pulls and lands as iOS's does since pass 17 (centre 2-3 px rms); the
   CanvasKit and .NET ports have its press, pull and landing (`createFreeButton` / `FreeButton`, checked frame
   by frame against Kotlin) and, since 17 October, the bar's fusion with it (`accessoryFuse` /
   `AccessoryFuse`). The owner accepted the Calm tab bar on the device on 18 October, by finger, after the
   six-point check (icons, tap travel, held lens rim, search feel, lens neck, bar ends).
2. Hardware: the physical-device check ran on 17 October (Pixel 7, dark and light: tap, hold, drag,
   throw, the search button pulled 250 px in eight directions, off-axis bar drags; no artefacts;
   [record](https://github.com/shayann07/liquidglass/blob/main/review/atlas/android-device-2026-10-17/README.md)).
   The owner's own-finger check followed on 18 October and was accepted. Landing timing is within one
   frame of the 60 fps recordings (WhatsApp's paths: best shift -17 ms, was -42), its resolution; no
   calibration of the inferred lift moves it further.
3. Performance on a wider range of devices (Pixel 7 at 90 Hz keeps the display rate: UI thread 6.9 ms,
   GPU 8.5 ms p50 per frame, 2-3% janky; `renderScale` barely changes it; the dark lens's wider raw blur
   of 18 October adds 2 ms at GPU p90 and nothing at p50). Atlas Studio wide (1400 x 900) and narrow
   (420 x 880) windows were captured and inspected on both GPUs on 18 October
   ([record](https://github.com/shayann07/liquidglass/blob/main/review/atlas/desktop-2026-10-18/README.md)): every scene intact, the
   compact layout under 480 dp as designed; static redraw submission ~10 ms p50 on the NVIDIA RTX 3050 and
   21-29 ms on Intel UHD, slower than the 11 October record (4.5 / 8.9 ms). A 14 October build times the same
   as this one, so the 18 October changes did not cause it; its cause is not established. Owner visual
   acceptance of the desktop windows is still open.
4. Additional host integrations, with executable evidence.
5. No release/tag is authorized.

The current checklist has 27 completed and 22 open entries of unequal size; this is not a progress
percentage. A passing checkpoint does not narrow the full goal.

## Keeping this documentation current

Each behavior/API change must update its user guide, this status/evidence map, CHANGELOG and the
relevant limitation before publication. Visible changes require app-owned screenshots at stated
size/backend, captions that distinguish measured source from candidate output, reproduction commands
and an exact verification record. Failed attempts stay labelled and historical claims retain their
original scope. Raw/private recordings and full profile traces stay outside the published site.
The maintainer checklist is in [CONTRIBUTING](https://github.com/shayann07/liquidglass/blob/main/CONTRIBUTING.md).
