---
description: "The <liquid-glass> web component: Liquid Glass for any web page or framework, refracting the live page in Chromium or drawing the production shaders."
---

# Web component

`<liquid-glass>` is a standard custom element for any web page: plain HTML, React, Vue, Svelte,
Angular or anything else that renders DOM. What you put inside it stays ordinary HTML above the glass:
buttons keep their clicks, focus and accessible names. The package is `@shayxo.dev/liquidglass` on npm (`npm install @shayxo.dev/liquidglass`). The full
package guide is [ports/npm/README.md](https://github.com/shayann07/liquidglass/blob/main/ports/npm/README.md).

```html
<script type="module">import '@shayxo.dev/liquidglass';</script>

<liquid-glass interactive>
  <button>Back</button><button>Share</button>
</liquid-glass>

<liquid-glass shape="rect" radius="24" clarity="0.5" style="padding: 20px">
  <h3>Weather</h3><p>Partly cloudy</p>
</liquid-glass>
```

![A glass toolbar with two buttons over Mars, drawn by the web component in Chromium](assets/stacks/web.webp)

*Our capture: the element on the [front page](https://liquidglass.shayxo.dev/#stacks) in headless Chromium, at 2 device pixels per CSS pixel. Not compared with iOS.
More captures and their limits: [October's record](https://github.com/shayann07/liquidglass/blob/main/review/web-component-2026-10-18/README.md).*

## Two engines

**`engine="html"`** (the default) refracts the **live page** behind the element with CSS
`backdrop-filter`. In Chromium it uses an SVG displacement filter whose map is computed from the
production shader's own geometry (the measured resting-corner map), over the material's two blur kernels. Firefox and Safari do not render `url()` in
`backdrop-filter`, so there it frosts: the same kernels, tint, lift and edge light, without refraction.
This engine is an **approximation**: CSS cannot run the shader, and the package README lists what is
reproduced and what is not.

**`engine="canvas"`** draws the **production shaders unchanged**, through the
[CanvasKit painter](https://github.com/shayann07/liquidglass/blob/main/ports/skia/README.md), over a
`source` the page provides (an image, canvas, video or ImageBitmap). It is exact for what it draws, but
it only refracts that source, not the rest of the page, and it loads CanvasKit (`canvaskit.wasm` is
7.3 MB) the first time an element asks for it.

```js
import {configureCanvasKit} from '@shayxo.dev/liquidglass';
configureCanvasKit({locateFile: file => `/canvaskit/${file}`}); // where canvaskit.wasm is served
document.querySelector('liquid-glass[engine=canvas]').source = document.querySelector('#art');
```

## Regular, clear and everything between

`clarity` is one number for how clear the glass is: `0` is regular glass, the default, and `1` is clear glass, which leaves the page sharp behind it.
Any step between works, and below zero, down to `-1`, the glass gets more solid than regular, like the tinted end of the iOS slider.
Set it on one element, or on all of them for the whole page.

```html
<liquid-glass clarity="0.5">Halfway</liquid-glass>
<liquid-glass variant="clear">Clear, the same as clarity="1"</liquid-glass>
<script type="module">
  for (const glass of document.querySelectorAll('liquid-glass')) glass.clarity = 0.5; // the whole page
</script>
```

`clarity` wins over `variant`. The canvas engine draws the measured material at that clarity. The default HTML engine cannot run the
shader, so there it is a CSS **equivalent**: less blur and a thinner tint towards clear, the same bend and rim. Text on clear glass needs a calm page behind it.

## Attributes

| Attribute | Values | Default |
| :-- | :-- | :-- |
| `clarity` | a number from -1 to 1: 0 regular, 1 clear, -1 tinted | `0` |
| `variant` | `regular`, `clear` (the same as `clarity="1"`), `lens` (a loose lens to look through: a strong bend, next to no tint, no clarity) | `regular` |
| `shape` | `capsule`, `rect` | `capsule` |
| `radius` | corner radius in px for `rect` | `16` |
| `tint` | any CSS colour, as `Glass.tint(color)`: its alpha is the tint's opacity | none |
| `scheme` | `auto` (follows `prefers-color-scheme`), `light`, `dark` | `auto` |
| `engine` | `html`, `canvas` | `html` |
| `interactive` | boolean: the Calm press and a glow under the pointer. On a touch screen a pull up or down scrolls the page and lets the glass go; `touch-action: none` on the element keeps it, for a bar that stays in place | off |
| `lensing` | `auto`, `off` (frost everywhere) | `auto` |

`prefers-reduced-motion` stops the press motion; `prefers-reduced-transparency` and `prefers-contrast:
more` raise the material's opacity as the Kotlin library's settings do.

## Browser support

| Browser | HTML engine | Canvas engine | Checked |
| :-- | :-- | :-- | :-- |
| Chromium (Chrome, Edge, Opera) | refraction | yes | browser suite in Playwright's Chromium 156 |
| Firefox | frosted | yes (WebGL) | Playwright Firefox 157, headless: see below |
| Safari | frosted | yes (WebGL) | Safari on iOS 27.4: [pictures](https://github.com/shayann07/liquidglass/blob/main/review/atlas/web-component-iphone-2026-12-29/README.md). Playwright WebKit 27.2 on Windows: see below |

Lensing is used only when the CSS parser accepts `backdrop-filter: url(#…)` **and** the browser reports a
Chromium brand through User-Agent Client Hints, because Firefox accepts the value but renders nothing.
The browser suite runs in Chromium. Firefox 157 and WebKit 27.2 (Playwright builds, headless) were
checked for upgrade, frosted-path selection, clicks and the canvas engine; their blur itself did not
render in those headless builds, so the frosted look there is unverified.

## Numbers and provenance

The HTML engine **inherits** its numbers from the Kotlin library (`GlassStyle.inApp`,
`GlassMaterial`, the shader's lighting and source-map functions) and says which of them Kotlin
measured and which it authored. A few values are **authored** here for CSS: 1 CSS px = 1 dp, the 32 px
filter pad, the frosted path and `saturate(1)`. A unit test
parses the Kotlin sources and fails if an inherited value drifts. The canvas engine sets none of these;
the production shader does. The table is in the
[package guide](https://github.com/shayann07/liquidglass/blob/main/ports/npm/README.md#where-the-numbers-come-from).

## Limits

- The glass refracts only up to the nearest *backdrop root*: an ancestor with `filter`, `opacity` below
  1, `mask`, `clip-path`, `mix-blend-mode`, `backdrop-filter` or `will-change` of those.
- The HTML engine does not reproduce the legibility term, dispersion or the press's backdrop swell; its rim is composited over the material
  rather than added.
- Seen on one iPhone (iOS 27.4), in pictures. Not checked: Safari on a Mac, Android phones.
