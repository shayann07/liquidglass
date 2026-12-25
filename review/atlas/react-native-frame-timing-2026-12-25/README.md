# React Native frame timing on a Pixel 7, 25 December 2026

Issue #66. An ordinary React Native list with two glass surfaces over a snapshot scrolls at the display's full rate (**88.5-89.9
frames a second** at 90 Hz). Glass that refracts a page drawn in Skia, re-recorded at every scroll position, ran at **about 20**:
the port blurred the whole page again for every new position. It now blurs the page once and runs at **83-86**, as without glass.

## Setup

| | |
| :-- | :-- |
| Device | Pixel 7 (Tensor G2, Mali-G710, Android 17), portrait, 90 Hz, no thermal throttling reported |
| Revision | `ports/react-native` of this batch, before and after the fix below; its shaders are the library's of 25 December |
| Versions | React Native 0.87.1, React 19.2.3, React Native Skia 2.14.0; Reanimated not installed |
| Build | release, arm64, JavaScript bundled; a throwaway app, not in the repository |
| Screen | rows of coloured cards with text, a light surface at the top and a dark bar at the bottom |

## Method

Three runs of each mode: 16 swipes of 350 ms, up and down, by `adb`. "Window" is the gap between frames the system presented
(`dumpsys SurfaceFlinger --latency`). "Content" is the gap between scroll positions React committed, on the JavaScript clock: in the
Skia modes an invisible scroll view keeps presenting frames at 90 Hz, so the window's rate hides how often the page itself moves.
"Late" is a gap over 16.7 ms. The screenshots were checked for the glass being drawn.

## Results

| Mode | Measured on | Frames a second | p50 / p90 / p99, ms | Late |
| :-- | :-- | --: | :-- | --: |
| Native list, no glass | window | 89.8-89.9 | 11.1 / 11.1 / 11.2 | 0.2-0.3 % |
| Native list, glass over one snapshot (the README's method) | window | 88.5-89.9 | 11.1 / 11.1 / 11.2 | 0.2-0.5 % |
| Page drawn in Skia, no glass | content | 82.5-83.7 | 11.1-11.2 / 12.6-12.9 / 22-25 | 4.7-5.1 % |
| Page drawn in Skia, live glass, before the fix | content | 19.6-19.8 | 47 / 51-57 / 77-106 | 100 % |
| Page drawn in Skia, live glass, after the fix | content | 82.6-85.8 | 11.1-11.2 / 12.4-12.8 / 21.2-22.6 | 3.5-4.8 % |
| Page drawn in Skia, no glass, same build as after | content | 83.2-83.8 | 11.1 / 12.4-12.7 / 21.7-22.6 | 3.8-4.5 % |

The last row leaves out its first run, straight after installing: 54.4 frames a second, 57 % late, cause not known. The two runs
after it are shown.

The snapshot is taken once, so that glass does not follow the page. The live page image was 1080 x 7287 px, about three screens;
20 frames a second belongs to that size and is not a general figure for the port.

## Cause and fix

The painter keeps one blurred copy of the page. In React Native it was dropped on every frame, twice over: each recorded picture has a
new canvas, and the copy was tied to the canvas it was made for; and `recordGlass` set the same source again, which clears it. Offscreen
surfaces are plain memory in this port, so the copy is now used on any canvas, and a painter keeps a source it already has. A test
counts the blurs: one for three positions, and the reused blur draws the same pixels as a new one. On the phone each timed run
logged two, one for each surface.

## Limits

- One phone. A screen-sized live source, and capturing native views again while they scroll, are not measured.
