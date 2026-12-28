// Apache-2.0. An app's use of the package, as the README shows it. test/host.sh compiles and bundles it.
import React, {useEffect, useRef, useState} from 'react';
import {StyleSheet, Text, View, useWindowDimensions} from 'react-native';
import {Canvas, Picture, makeImageFromView} from '@shopify/react-native-skia';
import type {SkImage} from '@shopify/react-native-skia';
import {GlassLens, GlassSurface, createGlassPainter, recordGlass} from '@shayxo.dev/liquidglass-react-native';

export default function App() {
  const page = useRef<React.ComponentRef<typeof View>>(null);
  const [backdrop, setBackdrop] = useState<SkImage | null>(null);
  const {width, height} = useWindowDimensions();
  // The cast: React Native 0.89 types a view's ref as an element, which React Native Skia 2.14's types do not name yet.
  useEffect(() => { makeImageFromView(page as unknown as Parameters<typeof makeImageFromView>[0]).then(setBackdrop); }, []);
  const bar = backdrop && recordGlass(createGlassPainter(), backdrop, (painter, canvas) =>
    painter.drawCalmBar(canvas, {x: 0, y: 0, width: 300, height: 60}, {dark: true}));
  return (
    <View style={styles.page}>
      <View ref={page} collapsable={false} style={styles.page}><Text>Behind the glass</Text></View>
      {backdrop && (
        <Canvas style={StyleSheet.absoluteFill}>
          <GlassSurface source={backdrop} x={16} y={height - 100} width={width - 32} height={84} radius={28} dark />
          <GlassLens source={backdrop} x={40} y={120} width={140} magnification={1.5} />
          {bar && <Picture picture={bar} />}
        </Canvas>
      )}
    </View>
  );
}

const styles = StyleSheet.create({page: {flex: 1, backgroundColor: 'white'}});
