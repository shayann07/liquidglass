/** Apache-2.0. Liquid Glass for React Native Skia, independent of how React Native Skia is loaded.
 *
 * `index.js` binds this to `@shopify/react-native-skia` for apps; the tests bind it to React Native
 * Skia's headless build, so what they check is the code an app runs.
 */
import {createSkiaKit} from './kit.js';
import {createGlassPainter} from './vendor/skia/painter.js';

/**
 * @param {object} deps React Native Skia's `Skia`, its enums (`TileMode`, `FilterMode`, `MipmapMode`,
 *   `BlendMode`, `ClipOp`), its `Picture` and `Group` components, React, and `pixelRatio()`.
 */
export function bindLiquidGlass({Skia, TileMode, FilterMode, MipmapMode, BlendMode, ClipOp, Picture, Group, React,
  pixelRatio = () => 1}) {
  const kit = createSkiaKit(Skia, {TileMode, FilterMode, MipmapMode, BlendMode, ClipOp});

  /** The production painter (ports/skia) drawing through React Native Skia. Device pixels. */
  function createPainter() {
    const painter = createGlassPainter(kit), {setSource, dispose} = painter;
    painter.setSource = image => { setSource(image); sources.set(painter, kit.unwrap(image)); };
    painter.dispose = () => { sources.delete(painter); dispose(); };
    return painter;
  }
  /** The image each painter refracts now. Setting it again would drop the blur made from it. */
  const sources = new WeakMap();

  /**
   * Record glass into an `SkPicture`, in device pixels. `draw(painter, canvas)` calls the painter's
   * `drawSurface`, `drawLens`, `drawCalmBar` or `drawSelector`; `source` is the backdrop they refract.
   */
  function recordGlass(painter, source, draw) {
    const recorder = Skia.PictureRecorder();
    const canvas = recorder.beginRecording(Skia.XYWHRect(0, 0, source.width(), source.height()));
    if (sources.get(painter) !== source) painter.setSource(kit.wrap(source));
    draw(painter, kit.canvas(canvas));
    return recorder.finishRecordingAsPicture();
  }

  function useGlass(source, ratio, draw, deps) {
    const painter = React.useMemo(createPainter, []);
    React.useEffect(() => () => painter.dispose(), [painter]);
    const picture = React.useMemo(() => source ? recordGlass(painter, source, (p, c) => draw(p, c, ratio)) : null,
      [painter, source, ratio, ...deps]);
    React.useEffect(() => () => picture?.dispose?.(), [picture]);
    if (!picture) return null;
    // Recorded in device pixels for a sharp rim; drawn back in the canvas's own units.
    return React.createElement(Group, {transform: [{scale: 1 / ratio}]},
      React.createElement(Picture, {picture}));
  }
  const px = (value, ratio) => typeof value === 'number' ? value * ratio : value.map(v => v * ratio);

  /**
   * A rounded piece of glass, inside a React Native Skia `<Canvas>`. Position and size are in the
   * canvas's units. `source` is an `SkImage` of what is behind the glass, at device resolution, its
   * top-left at the canvas's origin: `makeImageFromView` of the views underneath, or an image drawn
   * in the canvas. Labels on the glass stay ordinary React Native views or Skia text drawn after it.
   * `clarity` is how clear the glass is: 0 regular, 1 clear, -1 tinted; `tintAmount` is its older name, and `clarity` wins.
   */
  function GlassSurface({source, x, y, width, height, radius = 20, dark = false, clarity = null, tintAmount = 50, tint = null,
    light, materialize = 1, reducedTransparency = 0, increasedContrast = 0, pixelRatio: ratio = pixelRatio()}) {
    return useGlass(source, ratio, (painter, canvas, r) => painter.drawSurface(canvas,
      {x: x * r, y: y * r, width: width * r, height: height * r, radius: px(radius, r)},
      {dark, clarity, tintAmount, tint, light, materialize, reducedTransparency, increasedContrast, density: r}),
    [x, y, width, height, String(radius), dark, clarity, tintAmount, String(tint), String(light), materialize,
      reducedTransparency, increasedContrast]);
  }

  /** A clear magnifier over `source`; `magnification` 1 to 2.5. `lighting: false` draws the magnification alone. Canvas units. */
  function GlassLens({source, x, y, width, height = width, magnification = 1.25, lighting = true, pixelRatio: ratio = pixelRatio()}) {
    return useGlass(source, ratio, (painter, canvas, r) => painter.drawLens(canvas,
      {x: x * r, y: y * r, width: width * r, height: height * r, magnification}, {density: r, lighting}),
    [x, y, width, height, magnification, lighting]);
  }

  return {kit, createPainter, recordGlass, GlassSurface, GlassLens};
}
