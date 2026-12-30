# The React Native example

Saturn behind a glass card and a glass bar: tap a tab and the selector glides to it as a clear bubble, drag the slider and all of the
glass gets clearer or more solid, switch between dark and light. The code is [`App.tsx`](App.tsx), one screen for an app of your own:

```sh
npx @react-native-community/cli init Planet && cd Planet
npm install @shayxo.dev/liquidglass-react-native @shopify/react-native-skia
cp LIQUIDGLASS/ports/react-native/example/App.tsx .                       # LIQUIDGLASS: your clone of the repository
mkdir assets && cp LIQUIDGLASS/docs/assets/planets/saturn-{dark,light}.webp assets/
npm run android
```

The bar is drawn on the JavaScript thread, one picture a frame while the selector moves. The selector's path here is a plain ease: the
measured motion is in the painter's controllers (`ports/skia`), which this package does not export. `node example.js` beside this folder
draws a small test picture without a phone.
