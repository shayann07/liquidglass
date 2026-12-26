# The planets app, 26 December 2026

The demo app on Android, the desktop and the web, built from `liquidglass-material3`. The planets are our own renders.

| Picture | What it shows |
| :-- | :-- |
| ![Dark theme](pages-dark.webp) | Pixel 7, dark: Jupiter, Saturn, Neptune, Neptune's sheet, search with the keyboard up (keyboard included), the end of the moons |
| ![Light theme](pages-light.webp) | Pixel 7, light: Jupiter, Neptune and its sheet, Jupiter's moons, the settings menu, the dialog |
| ![Landscape](landscape.webp) | Pixel 7 on its side: Saturn, Jupiter's sheet, search with the keyboard up (its word suggestions are painted over) |
| ![Android 9](android-9.webp) | Huawei JKM-LX1, Android 9: no shaders, so the library's plain stand-in surfaces |
| ![Wide window](wide.webp) | Desktop, 1280 x 800 dp, dark and light |

- **Pixel 7:** Android 17, 1080 x 2400, release build of `e7a4eaa6`; search, the end of the moons and the landscape sheet and search are from
  `60b0a4fc`. **Huawei:** 1080 x 2340, font scale 0.85, release build of `60b0a4fc`. `adb exec-out screencap` after scripted taps; the status bar
  is cut off.
- **Desktop:** `:desktop:planetsCapture` on Direct3D (Skia), off screen, at `6b037959`.

## Contrast (measured)

Every visible text of eight screens, for all eight planets in both themes: 1704 texts on GPU captures at `6b037959`, none below 4.5:1. Each text's
real colour is compared with the least favourable 1 % of the pixels behind it.

| Screen | Dark, worst | Light, worst |
| :-- | --: | --: |
| Planet page | 5.78 | 5.2 |
| Sheet, facts | 7.5 | 4.62 |
| Sheet, moons | 6.3 | 4.62 |
| Search | 4.57 | 7.62 |
| Moons | 6.28 | 4.59 |
| Saved | 7.31 | 4.59 |
| Wide page | 6.53 | 5.27 |
| Wide sheet | 7.31 | 4.63 |

The app helps in four places: it dims its page under a dark sheet and under the search, fades the page out behind the tab bar, and tints the
light theme's filled buttons more strongly than the library's default.

## Tab change on the Pixel 7 (measured)

`dumpsys gfxinfo`, release build with switches that are not in the app; Planets to Moons and back, two starts each, the first shown.

| | Median | 90th percentile | Missed |
| :-- | --: | --: | --: |
| First change after a start | 61 ms | 89 ms | 34 of 134 |
| The same, stand-in instead of glass | 10 ms | 12 ms | 2 of 166 |
| Later changes | 18 ms | 34 ms | 11 of 660 |
| Later, without the planet | 18 ms | 31 ms | 14 of 653 |
| Later, stand-in instead of glass | 9 ms | 11 ms | 8 of 662 |

The planet is drawn once per appearance, not per frame, and is not the cost. The glass is.

## Library faults seen here, not fixed in the app

| Picture | Fault |
| :-- | :-- |
| ![Segmented control](fault-segmented-rim.webp) | A segmented control in a sheet: its rim bends the sharp page, not the sheet's frosted picture |
| ![Five frames](fault-late-glass.webp) | Five frames of a tab change: in the second the card and the heart are missing (a status bar icon is painted over) |
| ![Right to left](fault-right-to-left.webp) | Right to left: the glass is drawn away from its place |

The rest are in `dev/TODO.md`, "Found by the planets app".

## Limits

One phone with shaders and one without. Not run in a browser, on a tablet, or with TalkBack. Right to left was looked at on desktop captures only.
