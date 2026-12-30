# @shayxo.dev/liquidglass-react-native

Liquid Glass for React Native, drawn by [React Native Skia](https://shopify.github.io/react-native-skia/)
with the library's production shaders: the same SkSL the Compose library runs, measured against iOS
recordings. For Android and React Native Web. iOS is not a target. On iOS 26, use the system's own glass,
for example through `expo-glass-effect`.

```sh
npm install @shayxo.dev/liquidglass-react-native @shopify/react-native-skia
```

**Versions.** Built into an app on React Native 0.89 with React 19.3 and React Native Skia 2.14, and run on a Pixel 7 on React Native 0.87. The oldest
the package accepts is React Native 0.78 with React 19.0 and React Native Skia 2.0; an app is built there too, not run.

<img src="https://raw.githubusercontent.com/shayann07/liquidglass/main/docs/assets/stacks/react-native.webp" width="300" alt="Saturn behind a glass card and a glass tab bar, drawn by this package">

*Our capture: a React Native app on a Pixel 7, Android 17, release build. [Source and settings](https://github.com/shayann07/liquidglass/blob/main/review/atlas/stack-renders-2026-12-27/README.md).*

## Use

```jsx
import {Canvas, Image, makeImageFromView} from '@shopify/react-native-skia';
import {GlassSurface, GlassLens} from '@shayxo.dev/liquidglass-react-native';

// What the glass refracts: the views behind it, captured once their content is laid out.
const [backdrop, setBackdrop] = useState(null);
useEffect(() => { makeImageFromView(pageRef).then(setBackdrop); }, []);

<View ref={pageRef} collapsable={false}>{/* the page */}</View>
<Canvas style={StyleSheet.absoluteFill} pointerEvents="none">
  <GlassSurface source={backdrop} x={16} y={height - 100} width={width - 32} height={84} radius={28} dark />
  <GlassLens source={backdrop} x={40} y={120} width={140} magnification={1.5} />
</Canvas>
```

- **`source`** is an **opaque** `SkImage` of what is behind the glass, at device resolution, with its
  top-left at the canvas's origin. Give the captured view a background colour: where the image is
  transparent the glass sees black. `makeImageFromView` of the views underneath gives exactly that. So does an image
  you draw in the same canvas. Capture again when the page changes, not on every frame.
- Positions and sizes are in the canvas's units. The glass is recorded at device resolution
  (`pixelRatio`, `PixelRatio.get()` by default), so the rim stays sharp.
- Labels and icons on the glass stay ordinary React Native views above the canvas, or Skia text drawn
  after the glass.

| `GlassSurface` prop | Default | |
| :-- | :-- | :-- |
| `radius` | 20 | one radius or four (top-left, top-right, bottom-right, bottom-left) |
| `dark` | false | the dark material |
| `clarity` | 0 | how clear the glass is: 0 regular, 1 clear, -1 tinted |
| `tint` | none | `[r, g, b, a]` in sRGB 0..1, as Compose's `Glass.tint(color)` |
| `light` | `[0, -1]` | toward the light; straight overhead, as every measured resting iOS 27 rim is lit |
| `materialize`, `reducedTransparency`, `increasedContrast` | 1, 0, 0 | 0 to 1 |

`GlassLens` takes `magnification` (1 to 2.5, 1.25 by default) and `lighting` (on by default; off leaves the magnification alone).

A whole screen, a planet with a card, a bar whose selector moves, a clarity slider, dark and light, is in
[`example/`](https://github.com/shayann07/liquidglass/tree/main/ports/react-native/example).

## Regular, clear and everything between

`clarity` is one number for how clear the glass is: `0` is regular glass, the default, and `1` is clear glass, which leaves the page sharp behind it.
Any step between works, and below zero, down to `-1`, the glass gets more solid than regular, like the tinted end of the iOS slider.
It is a plain prop: keep it in your app's state or a context to set every piece at once.

```jsx
<GlassSurface source={backdrop} x={16} y={40} width={200} height={64} clarity={0.5} />
```

1.0.0 had the same number as `tintAmount`, 0 to 100: `clarity={1 - tintAmount / 50}`. It went in 2.0.0.

## The painter

For the navigation bar and its selector, use the painter directly. `createGlassPainter()` returns the
[CanvasKit port's painter](../skia/README.md) running on React Native Skia (`drawSurface`, `drawLens`,
`drawCalmBar`, `drawSelector`); `drawCalmBar` takes `clarity` too. `recordGlass(painter, source, draw)` records its calls into an
`SkPicture` you draw with `<Picture>`.

## How it works

The painter in [`ports/skia`](../skia/README.md) is written against CanvasKit. React Native Skia's
`Skia` object is nearly the same API. `kit.js` adapts the rest:
- `dispose()` in place of `delete()`;
- numeric enums;
- `SkMatrix` objects;
- offscreen surfaces from `Skia.Surface`.

The painter and the shaders therefore run unchanged; `vendor/skia` holds a byte-for-byte copy, checked
by `npm test`.

## Checks

`npm test` runs React Native Skia's headless build, which is its JSI API over CanvasKit:

- **The same glass, both ways.** Two lenses and two surfaces drawn through the adapter equal the same
  glass drawn by the painter on CanvasKit directly (no channel off by more than 1).
- **`GlassSurface` and `GlassLens` inside a React Native Skia tree.** They change the page under them
  and leave the rest alone.
- **Lifetime.** Disposing twice is safe, and a shader that does not compile is reported.
- **Types.** `tsc` compiles the declared types.

`bash test/host.sh 0.89.1 19.3.1 2.14.0` packs the package into an app on that React Native, React and React Native Skia,
compiles the app's types and bundles it for Android. CI does so on those, the newest, and on the lowest the package accepts:
0.78.0, 19.0.0 and 2.0.0.

## Limits

- **Checked on one phone.** The automated checks run React Native Skia's web implementation; the
  demo app ran on a Pixel 7 and the Android 17 emulator, inspected by eye.
- **The backdrop is a snapshot.** Glass refracts the image you give it. A page that scrolls under the
  glass needs a new snapshot, or a backdrop drawn in the same Skia canvas.
- **Speed.** On a 90 Hz Pixel 7 a native list with glass over one snapshot keeps the full rate. Glass that moves over one page image
  blurs that image once; a new image is blurred again, so keep it no larger than what the glass can reach.
- **No touch response yet.** The press and pull motion of the Compose library is in the painter's
  controllers (`createCalmInteraction` in `ports/skia`). It is not wired into these components.

Apache-2.0. LICENSE and NOTICE are the repository's copies.
