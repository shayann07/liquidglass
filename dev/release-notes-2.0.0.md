<!-- Draft. Before tagging, copy to .github/release-notes/v2.0.0.md without this line. -->
Liquid Glass 2.0.0. The material and the tab bar's motion are closer to iOS 27 recordings, and several faults are fixed.
No public Compose API was removed since 1.0.0, so Compose code does not need changes. **The default look does change.**
Read [Migrating to 2.0](https://liquidglass.shayxo.dev/migrating-to-2/) before updating.

## Install

`plugins { id("dev.shayxo.liquidglass") version "2.0.0" }`, or the BOM `dev.shayxo.liquidglass:liquidglass-bom:2.0.0`.
npm: `@shayxo.dev/liquidglass`, `@shayxo.dev/liquidglass-react-native`. NuGet: `LiquidGlass` and its view packages.
Flutter: `liquiglass`.

## Since 1.0.0

- Regular glass follows newly measured iOS 27 material. The default light is now straight overhead.
- Calm tab bar: taps, the held lens, the join to the search button and the light outline.
- Search mode, menu and sheet materials, a scroll edge effect, toolbar groups and a Control Center tile.
- Android: `LiquidGlassView` for screens built from Views. Adaptive resolution is on by default.
- Fixed: the stall on the first tab bar tap. After a cold start its slowest frame is 70-138 ms (Pixel 7).
- React Native: glass moving over an unchanged page blurs it once: 83-86 positions a second (Pixel 7).

The full list is in [CHANGELOG.md](https://github.com/shayann07/liquidglass/blob/main/CHANGELOG.md).

## Known limits

- A list of glass cards on a Pixel 7 misses a 90 Hz frame at full resolution: 15 ms of the 11.1 ms allowed.
- Once per install, the first tab bar opened after a screen of cards holds one frame for about half a second.
- The release-build crash (#249, fixed) and weak-GPU speed (#250) have not yet been checked on the Android 14 tablet
  where they were found. On that tablet the earlier build took 700-750 ms a frame.
- The glass is close to iOS, not identical.
- iOS is not a target. The Qt and Unity ports are previews.
