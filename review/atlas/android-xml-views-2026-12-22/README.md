# Liquid Glass on a screen built from Views (22 December 2026, #140)

`LiquidGlassView` and `View.glassBackground` on a device: the sample's `XmlInteropActivity`
(`apps/sample/src/main/res/layout/activity_xml_interop.xml`), a scrolling list of plain Views with a
glass bar and a glass button marked in XML and a clear glass card marked from code.

| At rest | The list scrolled |
| :-- | :-- |
| ![The XML screen: a clear glass card in the middle, a round glass button at the top end, a glass bar at the bottom, over coloured rows](xml-views-rest.png) | ![The same screen after a scroll: the card and the bar refract the rows now under them](xml-views-scrolled.png) |

*Our own captures: the working tree on top of 3675b03f, debug build of the sample, G-Tab C30 tablet
(Unisoc T606, Mali-G57, Android 14 / API 34, 1920 x 1200), `adb exec-out screencap`; the status bar
and the gesture bar are cropped.*

## What was checked, and how

`apps/sample/src/androidTest/.../LiquidGlassViewTest.kt`, eight tests, run on the tablet with
`am instrument` (window animations off for the run, restored after it): all eight pass. The same
build then passed all eight on a Pixel 7 (Android 17 / API 37), over wireless debugging; no capture
was kept from that run.

| Test | What it proves |
| :-- | :-- |
| `xmlChildrenAreFoundByIdAndLaidOutAsAFrameLayoutWould` | `findViewById` reaches the children straight after inflation; gravity, margins and fixed sizes land within 1.5 px |
| `aGlassChildKeepsItsOwnClick` | a tap on the interactive glass button runs the button's own click listener, twice |
| `aChildAddedInCodeIsPlacedAndARemovedOneIsFreeAtOnce` | `addView` places a child; `removeView` frees it in the same call, so it can be added elsewhere |
| `takingTheGlassAwayChangesWhatTheChildShows` | `glassBackground(null)` and back: the bar's pixels change and return |
| `glassBlursTheRowsBelowIt` | through the bar the rows' edges are less than half as sharp as beside it |
| `scrollingTheListRedrawsTheGlass` | scrolling the list changes what the bar shows |
| `detachingAndReattachingKeepsTheChildrenAndTheirClicks` | removed from its parent and added back: same pixels, clicks still arrive |
| `theViewsAlphaFadesGlassAndContentTogether` | `alpha = 0.5` over a black window halves the card |

## Limits

- Two devices (Android 14 and 17), the shader path only. The stand-in below Android 13 runs the same
  code as in Compose and was not run for this view.
- The glass sees only what is inside the `LiquidGlassView`.
- Not run: right-to-left layouts, a Fragment host, state restoration across process death, a
  `RecyclerView` (the sample scrolls a `ScrollView`).
- The device tests are not part of CI: the repository has no emulator job.
- A run that is killed part-way leaves the window and transition animation scales at 0 (the tests
  restore them only when they finish): set them back with `adb shell settings put global ...`.
