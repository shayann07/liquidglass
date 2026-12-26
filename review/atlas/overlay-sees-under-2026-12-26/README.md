# Sheets see their scrim, and page glass stays under them: 26 December 2026

Glass in a `GlassOverlay` (a sheet, a dialog, a menu, a search panel) looked through to the bare page. It did not see the scrim laid over the
page, glass on the page, or a sheet that a menu was opened over. A card composed in the same frame as a sheet, or later, was drawn over it.

## What it does now

- The overlay hands its glass a recording of everything under it: the page, the glass on the page, overlays opened before it, and what
  the overlay itself lays out before its first glass. Glass outside an overlay is drawn as before.
- The order is the page's glass, then each overlay with what is in it, whenever each of them was composed.

## Results

White text against the brightest 1 % of its background, planets app, dark appearance over Jupiter:

| | Before | Now |
| :-- | --: | --: |
| Text on the sheet | 3.4 : 1 | 6.1 : 1 |
| Text on the search panel (the app lays a scrim of 0.8 under it) | 1.9 : 1 | 9.0 : 1 |

"Before" was measured in the desktop mirror at the library's defaults, "now" on the Pixel captures below, so read them as the size of
the change and not as a paired test. The paired test is `GlassOverWhatIsUnderItTest` (desktop JVM): glass over a scrim, over glass on the page, in
a menu over a sheet, and under a list composed late is within 2 levels of the same glass over a page that already has that colour, also
frame by frame while the scrim fades in.

![A dark sheet, dark search, a light sheet, light search, and the tab bar at a font scale of 2](pixel.png)

*Pixel 7, Android 17, release build, `adb exec-out screencap`, cut to the app's own content. The blurred shapes at the sheet's lower edge are the page's card and tab
bar under it. Right: the bar at a font scale of 2, where "Planets" was cut to "Plane".*

## In the same change

- `GlassMaterialDefaults.prominent` in a light scheme carries 0.88 of its colour, was 0.62: white text over a pale page read 3.2 : 1 and now reads at
  least 4.5 : 1 (`GlassInkContrastTest`, four pages, two accents). The value is **authored**; no iPhone recording at hand shows a light tinted button.
- A segmented control takes touches 4 dp above and below its 40 dp (48 dp in all: 126 px on the Pixel). Its drawing is unchanged.

## Limits

- Two separate pieces of glass on the page that overlap still both show the bare page.
- A scrim that wraps the glass, or is laid out after it, is not seen by it.
- No iPhone recording was used here: that iOS sheets show their dimmed page is taken from use, not measured.
