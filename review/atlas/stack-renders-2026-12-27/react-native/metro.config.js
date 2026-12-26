const {getDefaultConfig, mergeConfig} = require('@react-native/metro-config');
const base = getDefaultConfig(__dirname);
// ports/skia ships .mjs files.
module.exports = mergeConfig(base, {resolver: {sourceExts: [...base.resolver.sourceExts, 'mjs']}});
