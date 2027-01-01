---
description: Moving from LiquidGlass 1.0.0 to 2.0.0 - the glass presets that are gone, what looks different by default, how to keep the old behaviour, and notes for Android and the ports.
---

# Migrating from 1.0 to 2.0

## In short

1. On Android, set `compileSdk` to 37.1 with an Android Gradle Plugin from 9.3.1 on ([how](getting-started.md#what-your-app-needs)).
2. Move to Kotlin 2.5 if you can.
3. Change the LiquidGlass version to `2.0.0` and rebuild. If the compiler no longer finds a preset such as `GlassStyle.Thick`, [the table](#names-that-are-gone) says what to write.
4. Look at your screens. [The glass looks different](#what-looks-different-by-default), and [text and icons on it can change colour](#readable-text-over-any-page).
5. If a `DropdownMenu` belongs under a text field, [pass an offset](#a-menu-under-a-text-field): it now covers its anchor.

## Code

**Only code that names an old glass preset has to change to build.** A menu under a text field also needs [an offset](#a-menu-under-a-text-field).

The library is built with Kotlin 2.5 (1.0 used 2.4). Move your app to 2.5 too if you can; what older versions can read is in
[Support and compatibility](compatibility.md#platforms).

The committed ABI dumps of `liquidglass` and `liquidglass-material3` were compared with the `v1.0.0` tag.
Apart from the names below no public declaration was removed: the `ComposableSingletons` classes missing from the new dumps are the compiler's own, which
Kotlin 2.5 no longer lists. One changed: `GlassStyle` has three new properties at the end
(`detailLift`, `toneCurve`, `chromaGain`), so `copy` has a longer signature. The earlier `copy` and
constructor are kept for code compiled against 1.0.0.

### Names that are gone

2.0 has one kind of glass with a scale: `Glass.Regular` at 0, `Glass.Clear` at 1, and `clarity` for every step. The presets that came before it are no longer public.
"The same" below means the same style in 2.0. Regular glass itself [looks different from 1.0](#what-looks-different-by-default).

| In 1.0 | In 2.0 | The same? |
| :-- | :-- | :-- |
| `Glass.Toolbar` | `Glass.Regular` | yes |
| `GlassStyle.inApp(dark)`, `GlassStyle.toolbar(dark)` | `Glass.Regular`, or `Glass.Regular.style(dark)!!` for the style itself | yes; `Glass.Regular` follows the theme, a style of yours keeps its side |
| the same with a `tintAmount` | `Glass.Regular.clarity(1f - tintAmount / 50f)` | yes |
| `GlassStyle.Regular` | `Glass.Regular` | no: it was light in every theme and had another rim |
| `GlassStyle.Clear` | `Glass.Clear` | no: [its numbers](#the-exact-old-looks) |
| `GlassStyle.Thick` | `Glass.Regular.clarity(-0.5f)` | no: [its numbers](#the-exact-old-looks) |
| `GlassStyle.Chrome` | `Glass.Regular.clarity(-1f)` | no: [its numbers](#the-exact-old-looks) |
| `GlassStyle.DarkChrome` | `Glass.Regular` in a dark theme | no: [its numbers](#the-exact-old-looks) |
| `GlassStyle.menu()` | `GlassStyle.menu(dark = true)` | no: a newer measurement |
| `GlassStyle.systemBackdrop()`, `shellIcon()`, `dock()` | none: they are iOS's own surfaces, not an app's | |
| `GlassStyle.coverSheet()` | leave out the `style` of `LiquidGlassCoverSheet` | yes |
| `GlassTabBarStyle.CalmClear(dark)` | `GlassTabBarStyle.Calm(dark)` | in dark yes; in light its pill at rest is 9 levels of 255 lighter |
| `GlassTabBarStyle.Dark`, `RestingInset`, `HeldLens` | `GlassTabBarStyle.Calm()`; for the old look `GlassTabBarStyle()`, its `pill` and its `lens` | `GlassTabBarStyle()` and its parts: yes |
| `GlassTabBarStyle.Ios27`, `Measured()`, `V3()`, `CalmRecordedSpace()` | `GlassTabBarStyle.Calm(dark)` | no |
| `GlassTabBarStyle.RestingInsetMeasured`, `HeldLensMeasured` | `GlassTabBarStyle.Calm(dark).pill` and `.lens` | no |
| `GlassMaterialDefaults.control`, `GlassMaterialDefaults.toolbar` | `GlassMaterialDefaults.regular`, which is read in a composable | yes, except on a sheet, card or menu, where it takes the panel's frost |

A bar you give no `style` follows the theme's appearance and clarity. One with `Calm(dark)` follows neither.

### The exact old looks

A `GlassStyle` of your own still draws all of them. These are the numbers of the 1.0 presets:

```kotlin
val OldClear = GlassStyle(
    profile = GlassProfile.Legacy, blurRadius = 4.dp, refractionBand = 28.dp, refractionDepth = 16.dp, dispersion = 0.030f, mirror = 0.22f,
    bevel = 4.dp, tint = Color.White.copy(alpha = 0.04f), adaptivity = 0f, legibility = 0f, specular = 0.70f, fresnel = 0.14f,
    innerShadow = 0.05f, invertsWithBackdrop = false, dimmingLayer = 0.35f,
)
val OldThick = GlassStyle(
    profile = GlassProfile.Legacy, blurRadius = 16.dp, refractionBand = 22.dp, refractionDepth = 12.dp, dispersion = 0.015f, mirror = 0.14f,
    bevel = 5.dp, tint = Color.White.copy(alpha = 0.13f), adaptivity = 0.80f, legibility = 0.5f, specular = 0.45f, specularPower = 7f,
    fresnel = 0.08f, innerShadow = 0.10f, invertsWithBackdrop = false,
)
val OldChrome = GlassStyle(
    profile = GlassProfile.Legacy, blurRadius = 0.dp, backdropBlur = 14.dp, refractionBand = 14.dp, refractionDepth = 9.dp, dispersion = 0.010f,
    mirror = 0.08f, bevel = 3.dp, tint = Color.White.copy(alpha = 0.11f), adaptivity = 0.90f, legibility = 0.9f, specular = 0.50f,
    fresnel = 0.08f, innerShadow = 0.06f,
)
val OldDarkChrome = GlassStyle(
    profile = GlassProfile.Legacy, blurRadius = 0.dp, backdropBlur = 3.dp, refractionBand = 12.dp, refractionDepth = 6.dp, dispersion = 0.010f,
    mirror = 0.05f, bevel = 1.2.dp, tint = Color(0xFF373737).copy(alpha = 0.36f), adaptivity = 0.4f, legibility = 0.5f, specular = 0.06f,
    specularPower = 4f, counterLight = 1f, edgeLight = 5.1f, fresnel = 0f, innerShadow = 0f, highlightChroma = 0f, invertsWithBackdrop = false,
)
```

Use one with `Glass(OldClear)`. For the light of 1.0 as well, write `Glass(OldClear, light = GlassLight(-0.35f, -0.94f))`.

## What looks different by default

A 2.0 app does not look the same as a 1.0 app. There is no single switch back. To keep the 1.0 look
exactly, stay on `1.0.0`. The full list is in the
[detailed notes](https://github.com/shayann07/liquidglass/blob/main/dev/changelog-2.0-details.md).

| What | 2.0 | To keep the earlier behaviour |
| :-- | :-- | :-- |
| Regular glass | the measured iOS 27 material; colours read more saturated, most on dark glass | no switch |
| `Glass.Clear` | regular glass at the clear end of iOS 27's own setting: the page is sharp behind it, under a white or black tint of about 0.4 that follows the theme's appearance. In 1.0 it was one light preset for both themes with a white tint of 0.04, a 4 dp blur and a wide bend at its rim, and dimmed the page by 0.35 | [its numbers](#the-exact-old-looks) |
| Rim highlight | at the top and bottom, not toward the upper left | `GlassLight(-0.35f, -0.94f)` |
| `Glass.interactive()` | presses and pulls like iOS 27's search button and follows Reduce Motion; surfaces from 160 dp stretch toward the finger and keep the opposite edge in place | `interactive(response = GlassInteraction.Calm)` for the press |
| `Calm` tab bar | new tap motion, held lens, rim and light outline; selection haptics | no switch for the look; provide your own `LocalHapticFeedback` to silence the haptics |
| Accessibility | follows the platform's motion, transparency and contrast settings | pass the values yourself |
| Text and icons on Material components | lighter or darker with the page behind the glass | `LocalGlassAdaptiveForeground provides false` |
| `Switch` | 63 x 28 dp, iOS's green and grey tracks, a larger clear lens while held | `colors` for the colours |
| `Slider`, `RangeSlider` | a 37 x 24 dp white thumb that turns into a clear glass bubble while it is held (it was a glass lens at all times), and a dot under the track at each of its `steps` | no switch |
| Single-choice segmented buttons, tab rows that do not scroll | iOS's solid thumb that turns into a clear lens while held; the selected label has the others' colour | `activeContentColor` or `selectedContentColor` for the label |
| `DropdownMenu` | menu material that keeps the page's colour, 32 dp corners (was 24) | `glass = GlassMaterialDefaults.panel` for the material |
| `DropdownMenu`'s place | over its button; it opened below it | [an `offset`](#a-menu-under-a-text-field) |
| `Calm` tab bar height | 62 dp, iOS 27.4's (was 64) | `GlassTabBarStyle.Calm().copy(height = 64.dp)` |
| `ModalBottomSheet` | frosted sheet material | `glass = GlassMaterialDefaults.panel` |

`GlassLight` is the `light` argument of `Glass(style, light = ...)`.

## A menu under a text field

A `DropdownMenu` now covers its anchor, the layout it is placed in: its top is `offset`'s height below the anchor's top (0 by default; it was 4 dp), and with no
room downward its bottom is that far above the anchor's bottom. In 1.0 it stood below the anchor. That suits a button, not a text field whose text must
stay visible. To keep the earlier place, add the anchor's height to the offset:

```kotlin
val density = LocalDensity.current
var fieldHeight by remember { mutableIntStateOf(0) }
Box(Modifier.onSizeChanged { fieldHeight = it.height }) {
    OutlinedTextField(value = text, onValueChange = onText)
    DropdownMenu(
        expanded = open,
        onDismissRequest = { open = false },
        offset = DpOffset(0.dp, with(density) { fieldHeight.toDp() } + 4.dp),
    ) { /* items */ }
}
```

The same offset keeps the place above the field when there is no room below.

A round button shows a little past the corner of the menu that lies over it. On iOS the button is not there while its menu is: give it
`glass = if (open) Glass.Identity else GlassMaterialDefaults.regular` and its icon `Modifier.alpha(if (open) 0f else 1f)`.

A menu's items have more room at their sides, 28 dp before the words and 20 dp after them (12 dp in Material), so that the words stand clear of the light
under a finger, and their text is `bodyLarge` without extra letter spacing (`labelLarge` in Material). `contentPadding` and a `style` on the text change both.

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

How clear the glass is has one name everywhere, `clarity`. The two older ways to say it are gone; what they drew stays the same:

| Stack | In 1.0 | In 2.0 |
| :-- | :-- | :-- |
| Skia, React Native, Flutter, Qt Quick | `tintAmount: t` | `clarity: 1 - t / 50` |
| .NET | `new GlassSurfaceOptions(TintAmount: t)` | `new GlassSurfaceOptions(Clarity: 1 - t / 50f)` |
| .NET MAUI | `TintAmount` | `Clarity = 1 - t / 50` |
| Unity | `tintAmount` in the inspector | `clarity = 1 - t / 50`, set once per scene |
| Skia, React Native | `clear: true` | `clarity: 1` |
| .NET | `clear: true` | `Clarity = 1` in the options, or `clarity: 1` |

In .NET an old call that gives the tint by position, `new GlassSurfaceOptions(true, 30)`, does not compile any more; the message says what to write.

- **React Native, Skia and .NET:** a free-standing lens now draws a rim, tint and shadow. Pass
  `lighting: false` (.NET: `Lighting: false`) for the bare magnifier.
- **Web component, React Native, Skia and .NET:** the Calm selector's motion follows Compose's.
- **.NET:** code should compile as before, except that deconstructing `FreeButtonTransform` by position
  needs one more name. Rebuild anything compiled against 1.0.0: `DrawCalmBar`, `CalmMaterial.Bar`,
  `CalmSelector.AdvanceTo` and the `FreeButton` constructor gained optional parameters, which changes
  their binary signatures.
