#!/usr/bin/env bash
# Apache-2.0. The packed package in an app on one React Native release: it installs beside its peers, the
# app's types and the example's compile and Metro bundles both for Android. Nothing runs here: that needs a device.
#   bash test/host.sh REACT_NATIVE REACT REACT_NATIVE_SKIA
set -euo pipefail
here=$(cd "$(dirname "$0")" && pwd)
app=$(mktemp -d)
trap 'rm -rf "$app"' EXIT
(cd "$here/.." && npm pack --silent --pack-destination "$app")
cp "$here"/host/* "$app"
mkdir "$app/example" "$app/example/assets"
cp "$here"/../example/App.tsx "$app/example"
cp "$here"/../../../docs/assets/planets/saturn-{dark,light}.webp "$app/example/assets"
cd "$app"
echo '{"name": "host", "version": "0.0.0", "private": true}' > package.json
echo '{"extends": "@react-native/typescript-config", "compilerOptions": {"types": []}, "files": ["App.tsx", "example/App.tsx"]}' > tsconfig.json
echo "module.exports = {presets: ['module:@react-native/babel-preset']};" > babel.config.js
echo "module.exports = require('@react-native/metro-config').getDefaultConfig(__dirname);" > metro.config.js
npm install --no-audit --no-fund --ignore-scripts "react-native@$1" "react@$2" "@shopify/react-native-skia@$3" ./shayxo.dev-liquidglass-*.tgz \
  "@react-native/metro-config@$1" "@react-native/babel-preset@$1" "@react-native/typescript-config@$1" "@types/react@~${2%.*}" typescript@6
npm ls react react-native @shopify/react-native-skia
npx tsc --noEmit
npx metro build index.js --platform android --dev false --config metro.config.js --out bundle.js
grep -q GlassSurface bundle.js
grep -q 'Sixth from the Sun' bundle.js
echo "React Native $1, React $2, React Native Skia $3: types and Android bundle pass"
