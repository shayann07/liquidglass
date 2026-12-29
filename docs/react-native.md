---
description: "Liquid Glass for React Native on Android and the web: GlassSurface and GlassLens on React Native Skia with the production shaders."
---

# React Native

`@shayxo.dev/liquidglass-react-native` draws Liquid Glass in React Native with
[React Native Skia](https://shopify.github.io/react-native-skia/), using the library's production
shaders: the SkSL the Compose library runs, measured against iOS recordings. It targets Android and
React Native Web. iOS is not a target; on iOS 26 the system's own glass is the native choice.

<p align="center"><img src="assets/stacks/react-native.webp" width="300" alt="Saturn behind a glass card and a glass tab bar, drawn by the React Native port"></p>

*Our capture: a React Native app on a Pixel 7, Android 17, release build. [Source and settings](https://github.com/shayann07/liquidglass/blob/main/review/atlas/stack-renders-2026-12-27/README.md).*

```sh
npm install @shayxo.dev/liquidglass-react-native @shopify/react-native-skia
```

**Versions.** Built into an app on React Native 0.89 with React 19.3 and React Native Skia 2.14, and run on a Pixel 7 on React Native 0.87. The oldest
the package accepts is React Native 0.78 with React 19.0 and React Native Skia 2.0; an app is built there too, not run.

```jsx
import {Canvas, makeImageFromView} from '@shopify/react-native-skia';
import {GlassSurface, GlassLens} from '@shayxo.dev/liquidglass-react-native';

const [backdrop, setBackdrop] = useState(null);
useEffect(() => { makeImageFromView(pageRef).then(setBackdrop); }, []);

<View ref={pageRef} collapsable={false}>{/* the page */}</View>
<Canvas style={StyleSheet.absoluteFill} pointerEvents="none">
  <GlassSurface source={backdrop} x={16} y={height - 100} width={width - 32} height={84} radius={28} dark />
  <GlassLens source={backdrop} x={40} y={120} width={140} magnification={1.5} />
</Canvas>
```

`source` is an opaque image of what is behind the glass (give the captured view a background), at
device resolution, its top-left at the canvas's origin; positions and sizes are in the canvas's units. `GlassSurface` takes the material's options:

- `radius`;
- `dark`, `clarity` and `tint`;
- `light` (`[0, -1]` is iOS 27's overhead light);
- the accessibility settings (`reducedTransparency`, `increasedContrast`).

`GlassLens` takes `magnification` and `lighting` (on by default). For the navigation bar and its selector, `createGlassPainter()` and
`recordGlass()` expose the full painter. The [package README](https://github.com/shayann07/liquidglass/blob/main/ports/react-native/README.md)
has every prop.

## Regular, clear and everything between

`clarity` is one number for how clear the glass is: `0` is regular glass, the default, and `1` is clear glass, which leaves the page sharp behind it.
Any step between works, and below zero, down to `-1`, the glass gets more solid than regular, like the tinted end of the iOS slider.
It is a plain prop: keep it in your app's state or a context to set every piece at once.

```jsx
<GlassSurface source={backdrop} x={16} y={40} width={200} height={64} clarity={0.5} />
```

`tintAmount` (0 to 100) is the older name of the number: `tintAmount = 50 * (1 - clarity)`. A `clarity` that is given wins.

## How it is checked

The painter in `ports/skia` is written against CanvasKit, and React Native Skia's API is nearly the
same. A small adapter covers the differences: `dispose()` in place of `delete()`, numeric enums, matrix
objects and offscreen surfaces. The painter and shaders run unchanged.

In React Native Skia's headless build, the glass drawn through the adapter equals the glass drawn on
CanvasKit directly, with no channel off by more than 1. The components also render inside a React
Native Skia tree. [Evidence](https://github.com/shayann07/liquidglass/blob/main/review/atlas/react-native-2026-10-19/README.md).

## Limits

- Run on one phone (Pixel 7) and the Android emulator; inspected by eye there.
- The backdrop is a snapshot: capture it again when the page changes.
- No touch response yet. The press and pull motion exists in the painter's controllers, but these
  components do not use it.
