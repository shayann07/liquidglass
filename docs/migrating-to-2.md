---
description: Moving from LiquidGlass 1.0.0 to 2.0.0 - no Compose code changes, what looks different by default, how to keep the old behaviour, and notes for Android and the ports.
---

# Migrating from 1.0 to 2.0

## In short

1. On Android, set `compileSdk` to 37.1 with an Android Gradle Plugin from 9.3.1 on ([how](getting-started.md#what-your-app-needs)).
2. Move to Kotlin 2.5 if you can.
3. Change the LiquidGlass version to `2.0.0` and rebuild. Your Compose code stays as it is.
4. Look at your screens. [The glass looks different](#what-looks-different-by-default), and [text and icons on it can change colour](#readable-text-over-any-page).

## Code

**Compose apps need no code changes.**

The library is built with Kotlin 2.5 (1.0 used 2.4). Move your app to 2.5 too if you can; what older versions can read is in
[Support and compatibility](compatibility.md#platforms).

The committed ABI dumps of `liquidglass` and `liquidglass-material3` were compared with the `v1.0.0` tag.
No public declaration was removed: the `ComposableSingletons` classes missing from the new dumps are the compiler's own, which
Kotlin 2.5 no longer lists. One changed: `GlassStyle` has three new properties at the end
(`detailLift`, `toneCurve`, `chromaGain`), so `copy` has a longer signature. The earlier `copy` and
constructor are kept for code compiled against 1.0.0.

## What looks different by default

A 2.0 app does not look the same as a 1.0 app. There is no single switch back. To keep the 1.0 look
exactly, stay on `1.0.0`. The full list is in the
[detailed notes](https://github.com/shayann07/liquidglass/blob/main/dev/changelog-2.0-details.md).

| What | 2.0 | To keep the earlier behaviour |
| :-- | :-- | :-- |
| Regular glass | the measured iOS 27 material; colours read more saturated, most on dark glass | no switch |
| `Glass.Clear` | regular glass at the clear end of iOS 27's own setting: the page is sharp behind it, under a white or black tint of about 0.4 that follows the theme's appearance. In 1.0 it was one light preset for both themes with a white tint of 0.04, a 4 dp blur and a wide bend at its rim, and dimmed the page by 0.35 | `Glass(GlassStyle.Clear)` |
| Rim highlight | at the top and bottom, not toward the upper left | `GlassLight(-0.35f, -0.94f)` |
| `Glass.interactive()` | presses and pulls like iOS 27's search button and follows Reduce Motion; surfaces from 160 dp stretch toward the finger and keep the opposite edge in place | `interactive(response = GlassInteraction.Calm)` for the press |
| `Calm` tab bar | new tap motion, held lens, rim and light outline; selection haptics | no switch for the look; provide your own `LocalHapticFeedback` to silence the haptics |
| Accessibility | follows the platform's motion, transparency and contrast settings | pass the values yourself |
| Text and icons on Material components | lighter or darker with the page behind the glass | `LocalGlassAdaptiveForeground provides false` |
| `Switch` | 63 x 28 dp, iOS's green and grey tracks, a larger clear lens while held | `colors` for the colours |
| `Slider`, `RangeSlider` | a 37 x 24 dp white thumb that stays opaque while dragged (was a glass lens) | no switch |
| Single-choice segmented buttons, tab rows that do not scroll | iOS's solid thumb that turns into a clear lens while held; the selected label has the others' colour | `activeContentColor` or `selectedContentColor` for the label |
| `DropdownMenu` | menu material, 34 dp corners (was 24) | `glass = GlassMaterialDefaults.panel` for the material |
| `ModalBottomSheet` | frosted sheet material | `glass = GlassMaterialDefaults.panel` |

`GlassLight` is the `light` argument of `Glass(style, light = ...)`.

## How clear the glass is

New in 2.0: one number from regular glass (0) to clear glass (1), on a piece of glass (`Glass.Regular.clarity(0.5f)`) or for the whole app
(`LiquidGlassTheme(clarity = 0.5f)`). At 0, the default, nothing changes. [The scale](getting-started.md#regular-clear-and-between). Glass made from a
`GlassStyle` or a `GlassTabBarStyle` you pass does not follow it. In the Android View the attribute `app:layout_liquidGlass="clear"` is the new clear glass too.

## Adaptive resolution is on

On Android 13 and later, `LiquidGlassTheme` now lowers its `renderScale` while the GPU falls behind,
and raises it again. The rim gets softer at the lower steps. To keep the resolution fixed, provide this
above the outermost theme ([rule](performance.md#letting-the-theme-lower-it-by-itself)):

```kotlin
CompositionLocalProvider(LocalGlassAdaptiveQuality provides false) {
    LiquidGlassTheme { App() }
}
```

## Readable text over any page

Text and icons on the Material 3 components now turn lighter or darker with the page behind the glass, and so do colours you pass to them
([how it works](accessibility.md#text-that-follows-the-page)). Glass you draw yourself changes nothing until you use `GlassForeground`.
To keep every colour as you gave it, provide this above the outermost theme:

```kotlin
CompositionLocalProvider(LocalGlassAdaptiveForeground provides false) {
    LiquidGlassTheme { App() }
}
```

## Android

- Compose is 1.13 now, and it needs `compileSdk` 37.1 in your app (1.0 needed 37): `compileSdk = 37` with `compileSdkMinor = 1`. Without it the
  build stops at `checkDebugAarMetadata`. [The whole list, and the multiplatform form](getting-started.md#what-your-app-needs).
- `minSdk` (24) is unchanged. The full shader still needs Android 13.
- On Android 12 and older, which have no shaders, glass is a light or dark surface that follows your theme, in the
  glass's own shape; it was near-black under every style. A `fallbackSurface` you set is painted as before.
  The tab bar's selector there is the right size and lies under the labels.
- `LiquidGlassView` is new, for screens built from Views. The Android artifact now carries resources.
- The library no longer ships a baseline profile. It showed no measurable gain.
- A list of glass cards can still miss 90 Hz at full resolution. See [Performance](performance.md).

## Other stacks

In every port the default light is now straight overhead. Pass `(-0.35, -0.94)` as `light` (.NET:
`LightX`, `LightY`) for the earlier one. Regular glass follows the new material, except in the npm
component's HTML/CSS engine, which keeps its own approximation.

- **React Native, Skia and .NET:** a free-standing lens now draws a rim, tint and shadow. Pass
  `lighting: false` (.NET: `Lighting: false`) for the bare magnifier.
- **Web component, React Native, Skia and .NET:** the Calm selector's motion follows Compose's.
- **.NET:** code should compile as before, except that deconstructing `FreeButtonTransform` by position
  needs one more name. Rebuild anything compiled against 1.0.0: `DrawCalmBar`, `CalmMaterial.Bar`,
  `CalmSelector.AdvanceTo` and the `FreeButton` constructor gained optional parameters, which changes
  their binary signatures.
