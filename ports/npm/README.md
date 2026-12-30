# liquidglass — the `<liquid-glass>` web component

One custom element for any web page or framework. What you put inside it stays ordinary HTML
(buttons, links, text: focusable, selectable, read by assistive technology); the glass is drawn
behind it, in the element's shadow root, and never takes clicks or focus.

```html
<script type="module" src="liquidglass/index.mjs"></script>

<liquid-glass interactive>
  <button>Back</button><button>Share</button>
</liquid-glass>
```

```sh
npm install @shayxo.dev/liquidglass
```

> The repository keeps `"private": true` and version `0.0.0` in `package.json`; the release workflow
> stamps the version and publishes with provenance. To run it from a checkout, see
> [From a checkout](#from-a-checkout). Apache-2.0; LICENSE and NOTICE are the repository's copies.

![A glass toolbar with two buttons over Mars, drawn by the web component in Chromium](https://raw.githubusercontent.com/shayann07/liquidglass/main/docs/assets/stacks/web.webp)

*Our capture: the element on the [front page](https://liquidglass.shayxo.dev/#stacks) in headless Chromium, at 2 device pixels per CSS pixel. Not compared with iOS.
More captures and their limits: [October's record](https://github.com/shayann07/liquidglass/blob/main/review/web-component-2026-10-18/README.md).*

## Two engines

| | `engine="html"` (default) | `engine="canvas"` |
| :-- | :-- | :-- |
| Refracts | the **live page** behind the element, whatever it is | only the **`source`** you give it (image, canvas, video, ImageBitmap) |
| Optics | the material's numbers re-expressed in CSS: an SVG displacement filter baked from the shader's own geometry (Chromium), or a frosted blur (Firefox, Safari) | the **production shaders, unchanged** (`GlassStyle.inApp` through the [CanvasKit painter](../skia/README.md)) |
| Exact? | no: an approximation; see [What the HTML engine reproduces](#what-the-html-engine-reproduces) | yes, for what it draws (one known difference, see [Open issues](#open-issues)) |
| Cost | about 78 kB of unminified JavaScript; no WebAssembly | adds CanvasKit: `canvaskit.wasm` is 7.3 MB (7.0 MiB) plus 121 kB of JS, loaded only when an element asks for it |
| Clarity | a CSS equivalent: less blur and less tint towards clear | the shaders' own numbers, measured at regular, clear and tinted |

The HTML engine's **lensing is Chromium-only**. Chromium applies an SVG filter referenced by `url()`
in `backdrop-filter`; Firefox parses the same value but does not render it, and Safari does not support
it. Elsewhere the element frosts: the same two blur kernels, tint, lift and edge light, with no
refraction.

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

If an element has both, `clarity` wins over `variant`. The canvas engine draws the production material at that clarity, the same numbers as the Compose
library. The default HTML engine is CSS and SVG and cannot: what it draws is an **equivalent**, not the same glass. Towards clear its tint
gets thinner (0.565 to 0.435 in the light scheme, 0.451 to 0.416 in the dark), its sharp copy sharper (a 0.875 px blur to 0.5 px) and its
10 px blur fades from two thirds of the picture to a twentieth. The bend and the rim stay as they are.

Text on clear glass depends on the page behind it: keep that page calm, or stay nearer to `0`.

## Attributes and properties

| Attribute | Values | Default | |
| :-- | :-- | :-- | :-- |
| `clarity` | a number, -1 to 1 | `0` | how clear the glass is: 0 regular, 1 clear, -1 tinted |
| `variant` | `regular`, `clear`, `lens` | `regular` | `clear` is `clarity="1"` in a word; a `clarity` wins over it. `lens` is a loose lens to look through, with a strong bend and no clarity |
| `shape` | `capsule`, `rect` | `capsule` | a capsule is rounded by half its short side |
| `radius` | px | `16` | corner radius for `shape="rect"`, limited to half the short side |
| `tint` | any CSS colour | none | `Glass.tint(color)`: replaces the tint, **its alpha is the tint's opacity** (`rgb(10 132 255 / 0.5)`; an opaque colour gives 95% coverage, as in Kotlin) |
| `scheme` | `auto`, `light`, `dark` | `auto` | `auto` follows `prefers-color-scheme` |
| `engine` | `html`, `canvas` | `html` | see above |
| `interactive` | boolean | off | press feedback: the Calm press (scale and pull) and a glow under the pointer; Space/Enter on a slotted control presses too. On a touch screen a pull up or down scrolls the page and lets the glass go; `touch-action: none` on the element keeps it, for a bar that stays in place |
| `lensing` | `auto`, `off` | `auto` | `off` uses the frosted path in Chromium too, for the same look in every browser |

Each attribute is also a property (`el.clarity = 0.5`). Property-only:

- `source`: what `engine="canvas"` refracts. An element that is laid out on the page (an `<img>`,
  `<canvas>` or `<video>`) is placed where it is on screen relative to the glass; anything else covers the
  glass's own box. Cross-origin images need CORS.
- `refresh()`: draw again after the pixels of a canvas `source` change. Videos redraw on each frame while the glass is
  on screen or within 200 px of it.
- `renderState`: `{engine, optics, reason}`: which engine is drawing (`optics` is `shader`, `lens`,
  `frost` or `flat`) and why a canvas request is drawing with HTML (`canvas-loading`, `canvas-no-source`,
  `canvas-source-pending`, `canvas-unavailable`). Also reflected as `data-engine` and
  `data-optics` on the element, for styling.
- `LiquidGlassElement.lensingSupported` (static): whether this browser lenses.

The element is `display: inline-block` and sizes to its content: give the content its own padding, or
style the element (`liquid-glass { padding: 6px }`). It re-renders on resize (ResizeObserver) and
releases its observers and listeners when removed.

**Styling.** Shadow parts: `material` (every glass layer; the press transform applies here), `glass`
(the backdrop-filter layer), `tint`, `rim`, `highlight` (the press glow), `canvas` (the canvas engine's
output) and `content` (the slot wrapper). Custom properties: `--liquid-glass-saturation` (frosted path,
default `1`) and `--liquid-glass-ground` (the canvas engine's colour behind the source, default black).

## Use it

**Plain HTML**

```html
<script type="module">
  import '@shayxo.dev/liquidglass'; // registers <liquid-glass>
</script>
<liquid-glass shape="rect" radius="24" style="padding: 20px">
  <h3>Weather</h3><p>Partly cloudy</p>
</liquid-glass>
```

`import '@shayxo.dev/liquidglass'` registers the element once (guarded by `customElements.get`). To register
under another name, or not at all: `import {define} from '@shayxo.dev/liquidglass/element'; define('my-glass')`.
Importing is safe during server rendering: nothing touches the DOM until the element connects.

**React** (19 sets properties on custom elements; in 18 use a ref for `source`)

```jsx
import '@shayxo.dev/liquidglass';

export function Toolbar() {
  return (
    <liquid-glass interactive="" tint="rgb(10 132 255 / 0.5)">
      <button onClick={share}>Share</button>
    </liquid-glass>
  );
}
// TypeScript: declare the tag once.
// declare module 'react' { namespace JSX { interface IntrinsicElements {
//   'liquid-glass': React.DetailedHTMLProps<React.HTMLAttributes<HTMLElement>, HTMLElement> &
//     {variant?: string; clarity?: number | string; shape?: string; radius?: number | string; tint?: string; scheme?: string;
//      engine?: string; interactive?: boolean | ''; lensing?: string} } } }
```

**Vue**: tell the compiler the tag is a custom element, then use it like any element.

```js
// vite.config.js
vue({template: {compilerOptions: {isCustomElement: tag => tag === 'liquid-glass'}}})
```

```vue
<liquid-glass interactive :scheme="dark ? 'dark' : 'light'"><button>Back</button></liquid-glass>
<liquid-glass engine="canvas" :source.prop="canvasRef">...</liquid-glass>
```

**Svelte**: works as is; Svelte sets `source` as a property.

```svelte
<script>import '@shayxo.dev/liquidglass'; let canvas;</script>
<canvas bind:this={canvas}></canvas>
<liquid-glass engine="canvas" source={canvas}>Library</liquid-glass>
```

**Angular**: add `CUSTOM_ELEMENTS_SCHEMA` to the component (or module) that uses it.

```ts
@Component({selector: 'app-bar', standalone: true, schemas: [CUSTOM_ELEMENTS_SCHEMA],
  template: `<liquid-glass interactive [attr.tint]="accent"><button>Share</button></liquid-glass>`})
export class BarComponent { accent = 'rgb(10 132 255 / 0.5)'; }
```

**The canvas engine** needs CanvasKit, an optional peer dependency (`npm install canvaskit-wasm@0.42.0`),
loaded only when an element uses `engine="canvas"`. Tell the package where it is, once:

```js
import {configureCanvasKit} from '@shayxo.dev/liquidglass';
// With a bundler (Vite shown): pass CanvasKitInit and the wasm URL.
import CanvasKitInit from 'canvaskit-wasm';
import wasm from 'canvaskit-wasm/bin/canvaskit.wasm?url';
configureCanvasKit({init: CanvasKitInit, locateFile: () => wasm});
// Or with <script src=".../canvaskit.js">: configureCanvasKit({locateFile: f => `/canvaskit/${f}`}).
```

```html
<canvas id="art" width="960" height="360"></canvas>
<liquid-glass engine="canvas" id="bar">Library</liquid-glass>
<script type="module">
  const bar = document.querySelector('#bar');
  bar.source = document.querySelector('#art'); // call bar.refresh() after drawing on it again
</script>
```

Until CanvasKit has loaded and the source has pixels, the element draws with the HTML engine, so the
content is never on bare page. All canvas-engine elements share one WebGL context (browsers cap them at
about 16); without WebGL CanvasKit's CPU raster surface is used.

## Browser support

| Browser | HTML engine | Canvas engine | Checked |
| :-- | :-- | :-- | :-- |
| Chromium (Chrome, Edge, Opera, Samsung Internet) | lens (SVG refraction) | yes | Playwright Chromium 156 headless shell: the browser suite and the captures. Chrome and Edge (headless) for the backdrop-filter behaviour checks only |
| Firefox | frost | yes (WebGL) | see [the review record](../../review/web-component-2026-10-18/README.md) |
| Safari | frost (`-webkit-backdrop-filter`) | yes (WebGL) | Safari on iOS 27.4 (iPhone 13): [both engines, dark and light](../../review/atlas/web-component-iphone-2026-12-29/README.md). Safari on a Mac: not checked |
| No `backdrop-filter` | flat: the tint at 0.9 or more, no blur | | not checked |

Lensing is detected with **both** `CSS.supports('backdrop-filter', 'url(#a)')` and a Chromium brand in
`navigator.userAgentData.brands` (User-Agent Client Hints, which only Chromium-based browsers ship).
The CSS check alone is not trustworthy: Firefox answers `true` and renders nothing. A Chromium browser
that hides its brands gets the frosted path, the safe failure.

**Where the glass can see.** `backdrop-filter` reads only up to the nearest *backdrop root*: an
ancestor with `filter`, `opacity` below 1, `mask`, `clip-path`, `mix-blend-mode`, `backdrop-filter` or
`will-change` of those. Inside one, the glass refracts what that ancestor paints, not the page outside it.
Transforms are fine (on the element or its ancestors). The element itself uses no blend modes for this
reason.

## Accessibility

- Content is light DOM: roles, names, focus order and hit targets are yours, unchanged.
- The glass layers are `aria-hidden` and `pointer-events: none`.
- `prefers-reduced-motion: reduce` stops the press scale and pull; the glow still appears (it is
  feedback, not motion) without a fade.
- `prefers-reduced-transparency: reduce` raises the tint by 0.35 (Kotlin's `uFrost` term), and
  `prefers-contrast: more` turns the glass near-solid, white in the light scheme and black in the dark one
  (0.95; strongly tinted glass keeps its tint), as Kotlin's Increase Contrast does, in both engines.
- Check your own contrast: glass over arbitrary content can fail WCAG ratios. Clear glass in
  particular needs a calm or dimmed background, as Apple's guidance and the Kotlin docs say.

## What the HTML engine reproduces

CSS cannot run the shader. The HTML engine bakes the parts that depend only on the shape into two
images and lets CSS do the rest:

- **Refraction** (Chromium): a displacement map for `feDisplacementMap`, computed by line-by-line ports
  of the production shader's geometry (`optics.mjs`: signed distance, normals, the measured
  resting-corner source map). The tests evaluate the production
  SkSL text of those functions next to the ports.
- **Backdrop**: a fine Gaussian (0.875 px) and a 10 px one, mixed by the fine share 0.336 (an SVG
  `feComposite` in Chromium; two stacked `backdrop-filter` layers in the frosted path). `clarity` moves the fine
  one and the share: 0.5 px and 0.95 at clear, 2 px and 0 at the tinted end.
- **Tint and lift**: one normal-blend colour. `mix(bg, tint, s) + lift` equals one layer of colour
  `tint + lift / s` at alpha `s`, which is exact while that colour stays within 0..1.
- **Edge light**: a rim image from the shader's lighting terms, at device resolution.

Not reproduced: the legibility term (it reads the backdrop's local contrast), dispersion, and the press's backdrop swell. The rim
is composited as white over the material (bg + a(1 - bg)) where the shader adds (bg + a).

### Where the numbers come from

Every number is **inherited** from the Kotlin library (which says whether it was measured on iOS
captures or authored there) or **authored** here for CSS. `test/provenance.test.mjs` parses the Kotlin
sources and fails if an inherited value drifts. The table is `PROVENANCE` in `material.mjs`.

| Number | Value | Here | In Kotlin | Kotlin source |
| :-- | :-- | :-- | :-- | :-- |
| Regular light tint | 241/255 grey at 0.565 (stored as 144/255) | inherited | measured | `GlassMaterial.lightTint`, `LIGHT_OPACITY` |
| Regular dark tint and lift | black at 0.451 (115/255) + 35/255 | inherited | measured | `GlassMaterial.DARK_OPACITY`, `DARK_LIFT` |
| Fine kernel sigma | 0.875 dp at Tint 50 | inherited | measured | `GlassMaterial.fineKernel` |
| Wide kernel sigma | 10 dp | inherited | measured | `GlassMaterial.wideKernel` |
| Fine share | 0.95 (1 - t/100)^1.5 = 0.336 | inherited | measured | `GlassMaterial.fineShare` |
| Refraction band | 0.6 of the corner radius | inherited | measured | `GlassMaterial.BEVEL_RATIO` |
| Resting corner source map | `restSourceLegacy`; runs `u + 0.06 (1 - u)²` | inherited | measured | `GlassRestMap.kt`, `foldSource` |
| Regular rim | bevel 1.33 dp, peak 0.25, specular 0.25, power 6, counter-light 1, glow 0.05 | inherited | measured | `GlassStyle.inApp`, shader lighting |
| Light direction | (0, -1) | inherited | measured | the resting rims, `GlassLight.Default` |
| Clear (`clarity` 1) | tint 0.435 light, 0.416 dark; fine kernel 0.5 dp, fine share 0.95 | inherited | measured | the same functions at Tint 0 |
| Tinted (`clarity` -1) | tint 0.733 light, 0.737 dark; fine kernel 2 dp, fine share 0 | inherited | measured | the same functions at Tint 100 |
| Press glow | +0.06, Gaussian sigma = short edge | inherited | authored (tuned against a device) | shader touch term |
| Press feedback | Calm: scale 1.03, 2 px per edge, springs | inherited | authored | `ports/web/interaction.mjs` |
| 1 CSS px = 1 dp | | authored | | iOS Safari maps 1 CSS px to 1 pt, the unit the numbers were measured in |
| Filter pad | 32 px | authored | | |
| Frosted path | the same two kernels, no refraction | authored | | |
| Fallback saturation | `saturate(1)` | authored | | the measured model has no saturation term |
| Increase Contrast solid | 0.97 (light) or 0.02 (dark) at 0.95, or a strong tint of its own | inherited | authored | `GlassContrast.kt` |
| No `backdrop-filter` | tint alpha at least 0.9 | authored | | |

The canvas engine sets none of these: it calls the production painter with `dark`, `density`, `clarity` and the
optional tint, and the shader does the rest.

## Open issues

- Phones: one iPhone (iOS 27.4), pictures only; no Android phone. Safari on a Mac is not checked. Firefox as recorded in the review folder.
- The HTML engine re-renders the displacement map on resize (tens of milliseconds for a large card
  on first use); it does not animate shape changes smoothly.

## From a checkout

The package is plain ES modules with no build step. From a checkout:

```sh
cd ports/npm
npm ci --ignore-scripts
npm test               # unit tests, vendored-file and type checks
npm run test:browser   # Playwright (npx playwright install chromium first)
npm run serve          # the example at http://127.0.0.1:8767/
```

In another project, `npm install ../path/to/liquidglass/ports/npm` links it.

**How it reuses `ports/skia`.** The canvas engine draws through the CanvasKit painter in
`ports/skia`. A published package cannot import a sibling directory, so the files it needs are copied
byte for byte into `vendor/skia/` by `npm run vendor`; `npm test` fails if they drift from `ports/skia`.
The same files work from the repository and from the published layout, with no bundler.
