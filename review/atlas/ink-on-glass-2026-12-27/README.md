# Text on glass that follows the page - 27 December 2026

`LocalGlassAdaptiveForeground` (on by default) and `GlassForeground`: the text and icons on a piece of glass turn lighter or darker with the page
behind it, so that text reads at 4.5:1 and icons at 3:1. The glass is the same with it and without.

## On a phone

![Two phone screens side by side: cards over pink, black and white bands. Left, white and lilac text fades into the light grey cards; right, it is black and dark purple there](phone-off-on.png)

*Off on the left, on on the right. Pixel 7, release build of the demo app at 52af5c71 with a test screen that is not part of the repository: a dark
Material theme, 60 glass cards with buttons and chips over bands of five colours, an app bar and a tab bar. Last frames of two screen recordings, the status
bar cut off, 0.6 of the original size. The accent is Material's lilac; over the light bands it becomes a dark purple.*

Seen in it:

- The first pink card keeps white text at 3.5:1 where black would read 5.2:1, the second one is right. Its tone beside the black app bar is predicted too dark.
- When the screen opens, the text has the theme's colours for its first 0.17 s, during the opening, and then changes at once.

## Checks

- `GlassForegroundContrastTest` draws each component over five flat pages in both schemes and compares its colours with the glass really under them. Tabs, buttons, chips,
  bars, cards, snackbars, tooltips, dialogs, sheets and menus pass: text reads at least 4.39:1 (limit 4.2) and icons at least 2.97:1 (limit 2.91), the tab bar
  at the top and at the bottom of the page. Three missed at first: a
  selected segment's label (4.05), a one-line tooltip (4.07) and a selected tab's label in a bar at the bottom of a black page (4.18). The prediction left out the light bar's
  top shade and the app's background at the page's edge, and read a last row of the page that was half app background.
  The corrections were checked on the CPU only, after the pictures above and the Pixel's figures.
- At the page's edge the predicted tone is within 4 levels of 255 of the drawn one: Regular glass with and without a panel's frost, 28, 62 and 120 dp high, 0 and 12 dp from the
  top and the bottom, over a grey page with a black and a white background, both schemes, three rows of each (96 cases, desktop renderer; Android blurs the frost otherwise and was not measured).
- Which places count is authored: at least 20 dp in, the middle of a line of text or an icon. The page behind the glass counts up to its rim; the app's
  background and the light bar's top shade are taken where the content is. Until the shade was, a selected tab's label over a black page could keep black at 3.83:1.
- The first sample takes whichever of light and dark reads better. After that the other side has to be 15 % better (authored), so that text does not flicker: scrolled on to a
  page where both are nearly as good, text keeps the side it had. With that margin on the first sample too, which is the choice the theme's own colours get after a scroll, the same
  tests pass with text at 4.28:1 at least and icons at 2.97:1 (Compose 1.12). No case failed because of that margin: taking the better side first is a choice, not a correction.
- With the setting off, 16 scenes with every Material component (light and dark) have the same bytes as at a2b326b4, before the components took part.
- Frame times: [performance](../../../docs/performance.md#text-that-follows-the-page).
- Large pictures of the test suite on the CPU renderer, setting on and off: two catalogue pages 596 and 327 s, the showcase 602 and 606 s in light and 549 and 551 s in dark, a slider
  in a dialog 129 and 127 s. The catalogue pages draw two more frames as they open, and have menus and tooltips open, where each reading takes over half a frame
  (likely the glass behind them, drawn again). Judged by the ratio to other tests on two machines, seven more tests of the component suite are 1.3 to 1.7 times slower.

## Limits

- The test computes glass on the CPU over flat pages; pictures behind the glass are not in it.
- One piece of glass has one answer, judged over all of it. On the striped page of the dark catalogue picture that is worse than the theme's own colour for four of seven, measured
  against the glass right round the ink: two floating buttons' icons 4.8 and 4.6 to 2.8:1, "Compose" 4.2 to 3.4, "Tonal" 4.2 to 3.8. Three icons gain: 3.3 to 4.6, 3.0 to 4.4, 2.6 to 5.0.
- Pictures and frame times are from one phone, a Pixel 7. `ReadableTextOnDeviceTest` also ran on a Redmi Note 13 (Android 15, 27 December, twice): text follows the page also after its
  view left the window and came back, a removed screen is let go (the version before held three of three), and a change just before a reading is drawn.
- Not checked: Android 13, a browser, the desktop on a GPU, other phones.
- A `Text` with a colour of its own, a tinted `Icon` and the days of Material's date and time pickers are not reached.
