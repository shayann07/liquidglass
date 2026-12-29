# The web component in Safari on an iPhone, 29 December 2026 (#64)

The example of `ports/npm` in Safari on an iPhone 13 with iOS 27.4. Both engines draw.

![The HTML engine in dark and light, then the canvas engine in dark and light](safari.webp)

*Our captures: the phone's own screenshot, scaled to 390 px wide, without the browser's bars. Package files of `d143624a`, served from a computer on the
same network.*

| Engine | What Safari draws |
| :-- | :-- |
| `html` | Frosted glass: tint, blur and edge light. Safari cannot bend a live page, and the component says so (`frost`). |
| `canvas` | The production shaders through CanvasKit, with the bend at the rim (`shader`). |

The page reported these paths itself for all six elements. Dark and light were switched by the page's own buttons.

## Not checked

Safari on a Mac, presses and drags by hand, speed, older versions of iOS. The example's source canvas is squeezed on a narrow screen; that is the
example's layout, not the glass.
