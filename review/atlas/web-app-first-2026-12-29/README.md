# Web demo: the app before its glass, 29 December 2026 (#78)

On a first visit Chrome compiles the glass for some 20 seconds. The page waited for that behind its loader. Now the app opens at once on plain
surfaces, a line at the top counts the parts that are ready, and the real glass comes in while the app runs.

![Above: the demo with plain bars and cards and a line saying that 1 of 4 parts is ready. Below: the same page with glass](first-visit.webp)

*Our capture: Chrome on Windows 11, RTX 3050 laptop, 1280 x 800. Above 3.4 s after opening, below 24.5 s. Revision `30108f22`.*

## First visits

A new browser profile for each, one visit apiece, the computer in normal use. Milliseconds after opening the page.

| Page | App usable | Real glass |
| :-- | --: | --: |
| Planets | 2141 and 2917 | 21273 and 21948 |
| `#atlas` | 1730 and 1775 | 19265 and 23202 |

Before, the app was usable only when the glass was there. The page stops for 0.7 to 1.1 s when the glass comes in; from the next revision on that waits until
nobody has touched the app for half a second.

## First presses

The longest gap between two frames after each action, in a browser that had never seen the demo, once.

| Action | With glass | On the plain surfaces |
| :-- | --: | --: |
| Tap another tab | 217 ms | 150 ms |
| Tap back | 67 ms | 50 ms |
| Drag the bubble | 83 ms | 67 ms |
| Open the sheet | 84 ms | 50 ms |
| Open search | 83 ms | 50 ms |

## Limits

Chrome with this one graphics card. Browsers without `KHR_parallel_shader_compile` (Firefox, software rendering), Safari and phones start as before: there
nothing was recorded ahead. Leaving the page while it compiles can hold the browser up until the compiler is through, as before.
