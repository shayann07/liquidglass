// Apache-2.0. Saturn under Liquid Glass in React Native: a card (`GlassSurface`), and a navigation bar with a moving selector, drawn by
// the package's painter (`createGlassPainter`, `recordGlass`). One slider for how clear all of it is, and dark and light.
import React, {useEffect, useMemo, useRef, useState} from 'react';
import {AccessibilityInfo, PixelRatio, Pressable, StatusBar, StyleSheet, Switch, Text, View} from 'react-native';
import type {GestureResponderEvent} from 'react-native';
import {Canvas, Group, Image, Path, Picture, Skia, useImage} from '@shopify/react-native-skia';
import type {SkImage} from '@shopify/react-native-skia';
import {GlassSurface, createGlassPainter, recordGlass} from '@shayxo.dev/liquidglass-react-native';

const RATIO = PixelRatio.get(), MARGIN = 28, CARD = {top: 330, height: 100}, BAR = 72, INSET = 6;
const PLANET = {x: 318, y: 660, size: 1050}, TRACK = 130;
const COLOURS = {
  dark: {ground: '#05060b', ink: '#f6efe6', quiet: '#b9aea2', onGlass: '#ffffff', accent: '#f7dda6'},
  light: {ground: '#dbe3e6', ink: '#101820', quiet: '#44505a', onGlass: '#101820', accent: '#6b4a08'},
};
/** The bar's tabs, each with what the card says while it is selected, and its icon: 24 units across, centred on 0, 0. */
const TABS = [
  {label: 'Planets', title: 'The rings', line: 'Mostly ice, often 10 m thin',
    icon: 'M-5.4 0A5.4 5.4 0 1 1 5.4 0A5.4 5.4 0 1 1 -5.4 0ZM4.5 -5A10.8 3.6 -22 1 1 -6.7 -.5'},
  {label: 'Moons', title: 'Titan', line: '5,150 km across, with rain of methane',
    icon: 'M8 2.4A8.4 8.4 0 1 1 -2.4 -8A8 8 0 0 0 8 2.4Z'},
  {label: 'Saved', title: 'On your list', line: 'Saturn, the only planet so far',
    icon: 'M-6 -6.5A2 2 0 0 1 -4 -8.5H4A2 2 0 0 1 6 -6.5V8.5L0 4.4L-6 8.5Z'},
];
type Size = {width: number; height: number};

/** What the glass refracts, and what the screen shows: the ground and the planet, opaque, at device resolution. */
function drawPage(planet: SkImage, {width, height}: Size, ground: string) {
  const surface = Skia.Surface.Make(Math.round(width * RATIO), Math.round(height * RATIO))!;
  const canvas = surface.getCanvas();
  canvas.drawColor(Skia.Color(ground));
  canvas.scale(RATIO, RATIO);
  const {x, y, size} = PLANET;
  canvas.drawImageRectCubic(planet, Skia.XYWHRect(0, 0, planet.width(), planet.height()),
    Skia.XYWHRect(x - size / 2, y - size / 2, size, size), 1 / 3, 1 / 3, Skia.Paint());
  return surface.makeImageSnapshot();
}

/** The selected tab's place, gliding to `index` in 280 ms, and how far on its way it is (0 and 1 at rest). */
function useGlide(index: number) {
  const [glide, setGlide] = useState({at: index, progress: 1});
  const at = useRef(index), still = useRef(false);
  useEffect(() => { AccessibilityInfo.isReduceMotionEnabled().then(on => { still.current = on; }); }, []);
  useEffect(() => {
    const from = at.current, start = Date.now();
    if (from === index) return;
    let frame = 0;
    const step = () => {
      const progress = still.current ? 1 : Math.min((Date.now() - start) / 280, 1);
      at.current = progress < 1 ? from + (index - from) * (1 - (1 - progress) ** 3) : index;
      setGlide({at: at.current, progress});
      if (progress < 1) frame = requestAnimationFrame(step);
    };
    step();
    return () => cancelAnimationFrame(frame);
  }, [index]);
  return glide;
}

/** The bar's glass and its selector as two pictures, in device pixels. */
function useBar(page: SkImage | null, size: Size | null, dark: boolean, clarity: number, {at, progress}: {at: number; progress: number}) {
  const painter = useMemo(createGlassPainter, []);
  useEffect(() => () => painter.dispose(), [painter]);
  const bar = useMemo(() => size && {x: MARGIN * RATIO, y: (size.height - MARGIN - BAR) * RATIO,
    width: (size.width - 2 * MARGIN) * RATIO, height: BAR * RATIO}, [size]);
  // The selector looks through the bar, so the page with the bar's glass over it is made once for each look.
  const glass = useMemo(() => {
    if (!page || !bar) return null;
    const picture = recordGlass(painter, page, (p, canvas) => p.drawCalmBar(canvas, bar, {dark, clarity, density: RATIO}));
    const over = Skia.Surface.Make(page.width(), page.height())!;
    over.getCanvas().drawImage(page, 0, 0);
    over.getCanvas().drawPicture(picture);
    return {picture, through: over.makeImageSnapshot()};
  }, [painter, page, bar, dark, clarity]);
  const selector = useMemo(() => {
    if (!page || !bar || !glass) return null;
    // An upright pill: its centre in the bar, then its straight half, its radius, no stretch, and the band its edge bends over.
    const slot = (bar.width - 2 * INSET * RATIO) / TABS.length, radius = bar.height / 2 - 4 * RATIO;
    const pose = {a: [1, 0, 0, 1], aInv: [1, 0, 0, 1], c: [INSET * RATIO + slot * (at + 0.5), bar.height / 2, 0, 0],
      d: [slot / 2 - radius, radius, 1, 0.6 * radius]};
    // Half way between two tabs it is a clear bubble, at rest a pill.
    const transit = progress < 1 ? 0.8 * Math.sin(Math.PI * progress) : 0;
    return recordGlass(painter, page, (p, canvas) =>
      p.drawSelector(canvas, bar, {pose, transit}, {dark, density: RATIO, through: glass.through}));
  }, [painter, page, bar, dark, glass, at, progress]);
  return glass && selector && {glass: glass.picture, selector};
}

/** React Native has no slider of its own: a track that follows the finger, in steps of 0.1 from -1 to 1. */
function ClaritySlider({value, onChange, colour}: {value: number; onChange: (value: number) => void; colour: string}) {
  const set = (next: number) => onChange(Math.min(1, Math.max(-1, Math.round(next * 10) / 10)));
  const follow = (event: GestureResponderEvent) => set((event.nativeEvent.locationX / TRACK) * 2 - 1);
  return (
    <View style={styles.track} onStartShouldSetResponder={() => true} onResponderGrant={follow} onResponderMove={follow}
      accessible accessibilityRole="adjustable" accessibilityLabel="Clarity" accessibilityValue={{text: value.toFixed(1)}}
      accessibilityActions={[{name: 'increment'}, {name: 'decrement'}]}
      onAccessibilityAction={event => set(value + (event.nativeEvent.actionName === 'increment' ? 0.1 : -0.1))}>
      <View pointerEvents="none" style={[styles.rail, {backgroundColor: colour}]} />
      <View pointerEvents="none" style={[styles.knob, {backgroundColor: colour, left: ((value + 1) / 2) * TRACK - 11}]} />
    </View>
  );
}

export default function App() {
  const pictures = {dark: useImage(require('./assets/saturn-dark.webp')), light: useImage(require('./assets/saturn-light.webp'))};
  const [size, setSize] = useState<Size | null>(null);
  const [dark, setDark] = useState(true);
  const [clarity, setClarity] = useState(0);
  const [tab, setTab] = useState(0);
  const colours = dark ? COLOURS.dark : COLOURS.light, planet = dark ? pictures.dark : pictures.light;
  const page = useMemo(() => (planet && size ? drawPage(planet, size, colours.ground) : null), [planet, size, colours]);
  const bar = useBar(page, size, dark, clarity, useGlide(tab));
  const width = (size?.width ?? 0) - 2 * MARGIN, barTop = (size?.height ?? 0) - MARGIN - BAR, slot = (width - 2 * INSET) / TABS.length;
  const ink = {color: colours.ink}, onGlass = {color: colours.onGlass};
  return (
    <View style={[styles.page, {backgroundColor: colours.ground}]} onLayout={event => {
      const {width: w, height: h} = event.nativeEvent.layout;
      setSize(old => (old?.width === w && old.height === h ? old : {width: w, height: h}));
    }}>
      <StatusBar barStyle={dark ? 'light-content' : 'dark-content'} />
      {size && page && bar && (
        <Canvas style={StyleSheet.absoluteFill} pointerEvents="none">
          <Image image={page} x={0} y={0} width={size.width} height={size.height} />
          <GlassSurface source={page} x={MARGIN} y={CARD.top} width={width} height={CARD.height} radius={28} dark={dark} clarity={clarity} />
          <Group transform={[{scale: 1 / RATIO}]}>
            <Picture picture={bar.glass} />
            <Picture picture={bar.selector} />
          </Group>
          {TABS.map(({label, icon}, i) => (
            <Group key={label} transform={[{translateX: MARGIN + INSET + slot * (i + 0.5)}, {translateY: barTop + 27}, {scale: 26 / 24}]}>
              <Path path={icon} color={i === tab ? colours.accent : colours.onGlass} style="stroke" strokeWidth={1.8} strokeCap="round" strokeJoin="round" />
            </Group>
          ))}
        </Canvas>
      )}
      <Text style={[styles.name, ink]}>Saturn</Text>
      <Text style={[styles.place, {color: colours.quiet}]}>Sixth from the Sun</Text>
      <View style={styles.controls}>
        <Text style={[styles.control, styles.clarity, ink]}>Clarity {clarity.toFixed(1)}</Text>
        <ClaritySlider value={clarity} onChange={setClarity} colour={colours.accent} />
        <Text style={[styles.control, ink]}>Dark</Text>
        <Switch value={dark} onValueChange={setDark} accessibilityLabel="Dark" />
      </View>
      <View style={[styles.card, {width}]}>
        <Text style={[styles.cardTitle, onGlass]}>{TABS[tab]!.title}</Text>
        <Text style={[styles.cardLine, onGlass]}>{TABS[tab]!.line}</Text>
      </View>
      {TABS.map(({label}, i) => (
        <Pressable key={label} onPress={() => setTab(i)} accessibilityRole="tab" accessibilityState={{selected: i === tab}}
          style={[styles.tab, {left: MARGIN + INSET + slot * i, width: slot, top: barTop}]}>
          <Text style={[styles.label, {color: i === tab ? colours.accent : colours.onGlass}]}>{label}</Text>
        </Pressable>
      ))}
    </View>
  );
}

const styles = StyleSheet.create({
  page: {flex: 1},
  name: {position: 'absolute', left: MARGIN, top: 72, fontSize: 68, lineHeight: 76, fontWeight: '700', letterSpacing: -2.5},
  place: {position: 'absolute', left: MARGIN, top: 156, fontSize: 20},
  controls: {position: 'absolute', left: MARGIN, top: 208, height: 48, flexDirection: 'row', alignItems: 'center', gap: 10},
  control: {fontSize: 15},
  clarity: {width: 88},
  track: {width: TRACK, height: 48, justifyContent: 'center'},
  rail: {height: 3, borderRadius: 1.5, opacity: 0.4},
  knob: {position: 'absolute', top: 13, width: 22, height: 22, borderRadius: 11},
  card: {position: 'absolute', left: MARGIN, top: CARD.top, height: CARD.height, justifyContent: 'center', paddingHorizontal: 24},
  cardTitle: {fontSize: 22, fontWeight: '700'},
  cardLine: {fontSize: 16, marginTop: 4},
  tab: {position: 'absolute', height: BAR, justifyContent: 'flex-end', alignItems: 'center', paddingBottom: 11},
  label: {fontSize: 12.5, fontWeight: '600'},
});
