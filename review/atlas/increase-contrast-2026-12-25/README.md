# Increase Contrast keeps the content readable (25 December 2026)

**Fault.** With Increase Contrast on, the glass turned solid black or solid white pixel by pixel, opposite to the page behind it. The text on it
was coloured for the theme, so black text ended up on black glass and white on white, and a mixed page gave blotches. Android's contrast
setting (API 34) switches this on by itself at any level above standard, so apps on such a phone showed it without asking. In 1.0.0 the same
code runs when an app passes `increaseContrast`.

**Fix.** One solid for the whole element, on the side its content is coloured for: the theme's, unless the glass has a strong tint of its own or is
made dark in every theme. The solid covers 95 % of the glass at full strength, 71 % at half. A lens is covered by nothing and only gains the
border. Merged glass, which ignored the setting, follows it too.

![Light theme over a photographic page, before and after](light-photo.png)

![Dark theme over a photographic page, before and after](dark-photo.png)

![Dark theme over 8 px stripes, before and after](dark-stripes.png)

![The tab bar with its lens held, light and dark theme, before and after](held-bar.png)

Left before, right after, cropped to the part both show. Black text belongs to the light theme, white to the dark one; the two outlined shapes at the bottom of each sheet are lenses.

## On a phone

Pixel 7, release build of the sample, 26 December, system contrast off (left of each pair) and at 1.0 (right). At 0.5 every resting screen is the same,
pixel for pixel. Source 7517c05a. Taken with `adb screencap` from a fresh start each time; the held bar is an injected touch on its selected tab, shot after 1.2 s.

![Material showcase, light and dark theme](phone-material.png)

![Gallery: clear, regular, thick, squircle, star and merged glass, dark theme](phone-gallery.png)

![Phone scene: the tab bar at rest and held, light then dark](phone-bar.png)

Every element takes one tone, tints stay, merged glass follows, and the held lens stays clear with a border.

The first run found a fault in the sample: on a phone in the dark system theme its light scene declared a dark theme, so the separate search
button turned black under its dark glyph. The scene now declares the theme of its page. With the setting off its resting bar is the same as before
that change, pixel for pixel.

## Contrast of the content, WCAG ratio, worst pixel

Each piece of glass lies across a white, a black, an 8 px striped and a photographic page at once. Black content in a light theme, white in a
dark one; on tints, the content colour named. The aim is 4.5:1.

| Glass, both themes | Before, 0.5 | After, 0.5 | Before, 1.0 | After, 1.0 |
| :-- | --: | --: | --: | --: |
| `Glass.Regular` | 1.98 | 11.55 | 1.20 | 18.76 |
| `Glass.Clear` | 2.01 | 9.28 | 1.14 | 17.62 |
| `Glass.Toolbar` | 1.99 | 11.55 | 1.20 | 18.76 |
| One light style used in both themes | 1.38 | 8.32 | 1.12 | 18.73 |
| `GlassStyle.Thick` | 1.73 | 9.44 | 1.17 | 17.78 |
| Merged glass | 1.96 | 11.55 | 1.96 | 18.76 |
| Tint #007AFF, white content, light theme | 2.17 | 5.13 | 1.23 | 4.71 |
| Tint #0A84FF, white content, dark theme | 1.56 | 4.57 | 1.16 | 4.62 |
| Tint #6750A4 at 62 %, white content, light theme | 2.30 | 5.39 | 1.23 | 6.12 |
| Tint #D0BCFF at 62 %, #381E72 content, dark theme | 3.42 | 6.72 | 1.20 | 7.49 |
| Tab bar | | | 1.21 | 18.43 |
| Its selected tab | | | 1.29 | 17.46 |

Over the white page, the black page and the stripes together, the solid of `Glass.Clear` spans 12 of 255 levels, was 214. The border keeps at least
8.3:1 to the solid.

## Method

- Source: `p4/contrast`, from 9a5d0a34; "before" is that revision's library under the same test, "after" the branch.
- Backend: Skia's software renderer on the desktop JVM. The "before" numbers and all pictures were made on Windows, the "after" numbers on Linux.
- Test: `GlassIncreaseContrastTest`. The pictures come from its `writesTheEvidenceSheets`, with `-Pliquidglass.evidence=<dir>`, all at full strength.
- Without the setting nothing moves: the checksums of seven renders (the sheets in both themes over the photo and the stripes, the held bar in both, a gallery of
  the public materials) are equal before and after, on Linux and again on Windows.
- The host's choice of solid: `GlassContrastSolidTest`, with 125 tint colours at two opacities.

## Limits

- On the phone the frames were looked at, not measured for their worst pixel. One phone, one GPU. Plain and merged glass were seen in the dark theme
  only, and there is no phone picture of the old code.
- The content's own colour is not changed. The sample's selected blue label on the light bar is about 3.2:1 on the phone with and without the setting. Under a
  held lens, which brightens it, it goes from about 3.0 to 2.9 on the light bar and from 3.5 to 4.6 on the dark one (one frame each, the label's bluest pixel
  against the median round it). An app that needs 4.5:1 there has to choose a darker accent.
- Android's setting is read as on or off, so its levels 0.5 and 1.0 both give the full strength. The 0.5 column is an app passing `increaseContrast = 0.5f`.
- The numbers (0.97 and 0.02 for the solids, 95 % cover, the tint rules) are authored. Apple's guidance names a predominantly black or white
  material with a contrasting border; no iOS recording was compared.
- A separate button beside a tab bar follows the theme, not the bar's style. The search row's round button for the current tab does so as well, so
  a light bar style under a dark theme gets it dark, with the tab's own icon on it. Not tested.
- White content on a light tint (yellow, iOS's green) is not covered: the glass is not told its content's colour and assumes black there.
- The generated shaders and hand-written setters under `ports/` do not have the change yet.
