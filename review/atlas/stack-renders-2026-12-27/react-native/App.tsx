// Saturn behind two pieces of Liquid Glass, drawn by React Native Skia with the library's own painter: a `GlassSurface`
// card, and the navigation bar with its selector from `createGlassPainter` and `recordGlass`, as the README describes.
import React, {useEffect, useMemo, useState} from 'react';
import {PixelRatio, StyleSheet, Text, View} from 'react-native';
import {Canvas, Group, Image, Path, Picture, Skia, useImage} from '@shopify/react-native-skia';
import type {SkImage} from '@shopify/react-native-skia';
import {GlassSurface, createGlassPainter, recordGlass} from '@shayxo.dev/liquidglass-react-native';
import {bakeNavigation} from 'liquidglass-skia-preview/bake';

const GROUND = '#05060b', INK = '#f6efe6', QUIET = '#b9aea2', ACCENT = '#ffd9a0';
const MARGIN = 28, CARD = {top: 0.443, height: 100}, BAR = 72;
const PLANET = {x: 318, y: 0.72, size: 1050};
const RATIO = PixelRatio.get();
type Size = {width: number; height: number};

/** What the glass refracts, and what the screen shows: the ground and the planet, opaque, at device resolution. */
function drawPage(planet: SkImage, {width, height}: Size) {
  const surface = Skia.Surface.Make(Math.round(width * RATIO), Math.round(height * RATIO))!;
  const canvas = surface.getCanvas();
  canvas.drawColor(Skia.Color(GROUND));
  canvas.scale(RATIO, RATIO);
  const {x, y, size} = PLANET;
  canvas.drawImageRectCubic(planet, Skia.XYWHRect(0, 0, planet.width(), planet.height()),
    Skia.XYWHRect(x - size / 2, height * y - size / 2, size, size), 1 / 3, 1 / 3, Skia.Paint());
  return surface.makeImageSnapshot();
}

/** The bar's glass and its resting selector. The selector looks through the bar, so the page with the bar over it is made first. */
function drawBar(page: SkImage, size: Size) {
  const painter: any = createGlassPainter();
  const bounds = {x: MARGIN, y: size.height - MARGIN - BAR, width: size.width - 2 * MARGIN, height: BAR};
  const bar = {x: bounds.x * RATIO, y: bounds.y * RATIO, width: bounds.width * RATIO, height: bounds.height * RATIO};
  const material = {dark: true, density: RATIO};
  const glass = recordGlass(painter, page, (p, canvas) => p.drawCalmBar(canvas, bar, material));
  const over = Skia.Surface.Make(page.width(), page.height())!;
  over.getCanvas().drawImage(page, 0, 0);
  over.getCanvas().drawPicture(glass);
  const through = over.makeImageSnapshot();
  // The selector's resting state on the first of three tabs, in device pixels.
  const {selector} = bakeNavigation({bounds, count: 3, selected: 0, viewport: size}, [], {duration: 0.1}).sample(0);
  const {a, aInv, c, d, e} = selector.pose as any, r = RATIO;
  const pose = {a, aInv, e, c: [c[0] * r, c[1] * r, c[2] / r, c[3] / r], d: [d[0] * r, d[1] * r, d[2], d[3] * r]};
  const pill = recordGlass(painter, page, (p: any, canvas) =>
    p.drawSelector(canvas, bar, {pose, formation: selector.formation}, {...material, through}));
  return {glass, pill};
}

export default function App() {
  const planet = useImage(require('./assets/saturn.png'));
  const [size, setSize] = useState<Size | null>(null);
  const page = useMemo(() => (planet && size ? drawPage(planet, size) : null), [planet, size]);
  const bar = useMemo(() => (page && size ? drawBar(page, size) : null), [page, size]);
  useEffect(() => { if (bar) console.log('SCENE drawn', JSON.stringify(size), RATIO); }, [bar, size]);
  const width = (size?.width ?? 0) - 2 * MARGIN, cardTop = (size?.height ?? 0) * CARD.top;
  const barTop = (size?.height ?? 0) - MARGIN - BAR, slot = (width - 12) / 3;
  return (
    <View style={styles.page} onLayout={event => {
      const {width: w, height: h} = event.nativeEvent.layout;
      setSize(old => (old?.width === w && old.height === h ? old : {width: w, height: h}));
    }}>
      {size && page && bar && (
        <>
          <Canvas style={StyleSheet.absoluteFill}>
            <Image image={page} x={0} y={0} width={size.width} height={size.height} />
            <GlassSurface source={page} x={MARGIN} y={cardTop} width={width} height={CARD.height} radius={28} dark />
            <Group transform={[{scale: 1 / RATIO}]}>
              <Picture picture={bar.glass} />
              <Picture picture={bar.pill} />
            </Group>
            {ICONS.map((icon, i) => (
              <Group key={i} transform={[{translateX: MARGIN + 6 + slot * (i + 0.5)}, {translateY: barTop + 27}, {scale: 26 / 24}]}
                color={i === 0 ? ACCENT : 'white'} style="stroke" strokeWidth={1.8} strokeCap="round" strokeJoin="round">
                {icon}
              </Group>
            ))}
          </Canvas>
          <View style={styles.heading}>
            <Text style={styles.name}>Saturn</Text>
            <Text style={styles.line}>Sixth from the Sun</Text>
          </View>
          <View style={[styles.card, {top: cardTop, width}]}>
            <Text style={styles.cardTitle}>The rings</Text>
            <Text style={styles.cardLine}>Often 10 m thin</Text>
          </View>
          {['Planets', 'Moons', 'Saved'].map((label, i) => (
            <Text key={label} style={[styles.label, {left: MARGIN + 6 + slot * i, width: slot, top: barTop + 44},
              i === 0 && {color: ACCENT, fontWeight: '700'}]}>{label}</Text>
          ))}
        </>
      )}
    </View>
  );
}

// Plain stroked icons, 24 units across, centred on 0, 0.
const ICONS = [
  <>
    <Path path="M-5.4 0A5.4 5.4 0 1 1 5.4 0A5.4 5.4 0 1 1 -5.4 0Z" />
    <Group transform={[{rotate: (-22 * Math.PI) / 180}]}>
      <Path path="M6.04 -2.985A10.8 3.6 0 1 1 -6.04 -2.985" />
    </Group>
  </>,
  <Path path="M8 2.4A8.4 8.4 0 1 1 -2.4 -8A8 8 0 0 0 8 2.4Z" />,
  <Path path="M-6 -6.5A2 2 0 0 1 -4 -8.5H4A2 2 0 0 1 6 -6.5V8.5L0 4.4L-6 8.5Z" />,
];

const styles = StyleSheet.create({
  page: {flex: 1, backgroundColor: GROUND},
  heading: {position: 'absolute', left: MARGIN, top: 84},
  name: {color: INK, fontSize: 68, lineHeight: 72, fontWeight: '700', letterSpacing: -2.5, marginLeft: -1.5},
  line: {color: QUIET, fontSize: 20, marginTop: 10},
  card: {position: 'absolute', left: MARGIN, height: CARD.height, justifyContent: 'center', paddingHorizontal: 24},
  cardTitle: {color: 'white', fontSize: 22, fontWeight: '700', letterSpacing: -0.3},
  cardLine: {color: '#ffffffe6', fontSize: 16, marginTop: 4},
  label: {position: 'absolute', textAlign: 'center', color: 'white', fontSize: 12.5, fontWeight: '500'},
});
