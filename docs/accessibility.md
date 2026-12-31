---
description: "Liquid Glass with reduced motion, reduced transparency and higher contrast: what the library does by itself and what your app sets. Text that stays readable, keyboard, large text."
---

# Accessibility

Apple's material honours three system settings. Android has an exact analogue for one of them, a
partial one for another, and **none at all** for the third. That asymmetry is the whole content
of this page.

Since 1.1 the library reads what the platform offers by itself (#115):

| Setting | Android | Web | Desktop |
| :-- | :-- | :-- | :-- |
| Reduce Transparency | none exists | `prefers-reduced-transparency: reduce` | not read |
| Increase Contrast | system contrast above standard (API 34+) | `prefers-contrast: more` | not read |
| Reduce Motion | Remove animations (animator duration scale 0) | `prefers-reduced-motion: reduce` | not read |

They are the *defaults* of `LiquidGlassTheme(reduceTransparency, increaseContrast)` and
`GlassTabBar(motionEnabled)`. Pass your own values, as below, to drive them from your app's settings instead;
an explicit argument always wins. A change made while the app is open is followed too: Remove animations on Android and all
three settings on the web are watched while glass is on screen, and Android's contrast level is read again with the
configuration change it causes. The desktop has no portable setting, so nothing is read there.

## Reduce Transparency — no Android setting exists

iOS has it. Android does not, at any API level. So `reduceTransparency` is driven by whatever
control **your app** exposes, and an app that ships this material without offering one is giving
users less control than iOS does.

```kotlin
LiquidGlassTheme(
    background = ground,
    reduceTransparency = if (prefs.reduceTransparency) 1f else 0f,
) { App() }
```

It has the last word over the theme's and a glass's own `clarity`: at 1 no glass is clearer than regular.

At `1` bars, buttons, panels, menus, dialogs and sheets are solid, as on iOS 27.4 (measured: 20 of 255 in dark,
255 in light): nothing of the page shows through, and a tint you gave stays. A lens, a tab bar's selector and a
control's thumb stay clear, as iOS's held bubbles do. Between 0 and 1 the glass only gets more opaque, so it is a
slider, not a boolean, if you want to offer that.

On Android 12 and older, which draw a plain surface instead of glass, both settings act on that surface: it becomes
solid, and Increase Contrast adds a border. A `Glass.Lens` stays clear.

## Increase Contrast — a partial analogue

From Android 14 the system contrast level (`UiModeManager.getContrast()`, Settings → Accessibility →
Colour and motion → Contrast) is the nearest thing, and the library follows it by default: any level above
standard turns `increaseContrast` on. Before Android 14, `AccessibilityManager.isHighTextContrastEnabled` is
the nearest, and it is about *text* rather than materials, so wire it yourself if you want it and say so in your
settings copy.

```kotlin
LiquidGlassTheme(background = ground, increaseContrast = if (highContrastEnabled) 1f else 0f) { App() }
```

Both settings apply to every glass element under the theme. A theme nested inside another
changes them for its subtree only.

The material goes predominantly black or white with a contrasting border. That is Apple's stated
behaviour: the effect becomes solid rather than disappearing, so the element keeps its shape and its
affordance. The library makes one choice for the whole element, on the side its content was coloured for,
and never from the page behind it:

| Glass | Turns |
| :-- | :-- |
| Any glass under `LiquidGlassTheme(dark = false)` | light, with a dark border: use dark content |
| Any glass under `LiquidGlassTheme(dark = true)` | dark, with a light border: use light content |
| `Glass.….tint(color)` with a strong tint | the tint itself, opaque; darkened or lightened only if white or black text on it would miss 4.5:1 |
| Glass made dark in every theme (`GlassStyle.menu(dark = true)`, a Control Center tile) | dark |
| A `GlassTabBar` | the side of its style, so `Calm(dark = false)` stays light in a dark theme |
| A lens: `Glass.Lens`, a switch's knob, the tab bar's selector | not solid; it only gains the border |

So `dark` has to match the text on the glass. White labels under `dark = false` end up white on white.
That includes a button you place beside a tab bar: it follows the theme, not the bar's style, so a light bar and button on a dark phone
need `LiquidGlassTheme(dark = false)` around them. Without a `LiquidGlassTheme`, glass does not react to the setting.

Black or white content on plain glass keeps at least 4.5:1 at 0.5 and at 1, over light, dark, striped and
photographic pages (desktop renders, worst pixel; [evidence](https://github.com/shayann07/liquidglass/blob/main/review/atlas/increase-contrast-2026-12-25/README.md)).
On a strong tint the library assumes white text where white reaches 3:1 on the colour, and black text otherwise: white text on a
light tint such as yellow or iOS's green stays hard to read. `GlassScrollEdge` effects and the cover sheet's edge do not react to this
setting.

## Reduce Motion — a real analogue

Android's Remove animations (`Settings.Global.ANIMATOR_DURATION_SCALE == 0`) is a genuine equivalent, and
`GlassTabBar` follows it by default, and so does every interactive `glassEffect`: with Remove animations on, whatever
response was passed is replaced by `GlassInteraction.ReducedMotion`. To choose it yourself:

Apple's guidance is that Reduce Motion "decreases the intensity of some effects and disables any
elastic properties", which maps cleanly:

```kotlin
val response = if (reduceMotion) GlassInteraction.ReducedMotion else GlassInteraction.Fluid
Modifier.glassEffect(Glass.Regular.interactive(response = response), CircleShape)

GlassTabBar(..., motionEnabled = !reduceMotion)
val materializeSpec = if (reduceMotion) GlassMotion.MaterializeReduced else GlassMotion.MaterializeIn
```

`ReducedMotion` drops the press scale, the bounce and the gel, and halves the glow. The feedback
survives, the elasticity does not — which is what the setting asks for, rather than removing the
response altogether.

## Coloured text on glass

This is what the Material components do with [text that follows the page](#text-that-follows-the-page) turned off.

On iOS the accent stays vivid on glass, and here too: a tab bar's selected item and a glass button's label are drawn in your scheme's
primary colour, light and dark. Glass takes much of its tone from the page, so no fixed colour reads equally well on all of it. Worst
cases with Material's default purple in a light scheme, measured on a Pixel 7: 1.9:1 for the selected tab over dark album art.

- Text on a glass panel in the quieter `onSurfaceVariant`, such as a dialog's body, is darkened (paled in a dark scheme) until it reads
  4.5:1 on panels over dark content.
- An action on a panel (a dialog's, snackbar's or tooltip's button) is darkened a little in a light scheme, up to 3:1 over a strong pink. It keeps
  its hue and at least 80 % of its strength; an accent that cannot do both, such as a bright green or blue, is left as it is.
- Over a black page the same purple action reads about 2.2:1 (calculated).

For more contrast everywhere, pass a darker colour (`contentColor`, or `colors` of the component), and match `dark` to what your screen
shows behind the glass: over a white page even white text reads only 2.0:1 on a dark panel.

## Text that follows the page

From 2.0.0 the text and icons on glass follow what is behind it. The Material components do it by themselves: tabs, buttons, chips, bars, menus,
dialogs, sheets, cards, snackbars and tooltips. For your own content on glass, use [`GlassForeground`](api-reference.md#glassforeground):

```kotlin
Box(Modifier.glassEffect()) {
    GlassForeground { readable -> BasicText("Edit", color = { readable(Color.White) }) }
}
```

- White, black and grey ink turns light or dark with the glass. Greys and colours are made only as much lighter or darker as they need, and a
  colour keeps its hue.
- Text aims at 4.5:1 and icons at 3:1, so an icon keeps more of its colour. Colours you pass to a component are adjusted too; how see-through they are is kept.
- What sets a colour of its own is left alone: a `Text` with a `color`, a `tint` on an `Icon`, and the hours of Material's time picker. The date pickers' colours are adjusted, except on the filled circles Material draws itself.
- The glass itself does not change. Switches, sliders and lenses are left alone, and so are pictures and badges with colours of their own.
- A label on strongly tinted glass, such as a prominent button's, starts from the tint and not from the theme: white on purple stays white while it reads 4.5:1.
- One piece of glass has one answer, and a tab bar has two: its selected tab lies on a darker or lighter pill, so over a mid tone the selected
  label can be white and the others black. A bar that lies half over black and half over white can stay below 4.5:1, and over strong stripes a label can
  read worse than in your own colour: 2.8:1 where that had 4.8, in one of our test pictures.
- On mid-grey glass neither black nor white is much better. The ink then keeps its side, so that it does not flicker, and reads 4.2:1 or more.
- On glass of about that grey no version of a colour reaches 4.5:1. A label gets the best its side has, which is close to black or white.
- The change comes up to half a second after the page's, then fades in 0.18 s.
- The first screen of a theme opens at once; what is on its glass appears a moment later, already in the colour that can be read, or, where the page cannot be read in time (5 frames, 100 ms at most, then a short fade), in the theme's colour. With less motion it appears without a fade. Glass that comes later starts from the page as it was last read. (Before the first screen waited, its colours followed after 0.17 s on a very busy screen on a Pixel 7; that has not been measured again.) A single `ImageComposeScene.render()`, or a test whose clock stands still, draws only the first frame, in which the content on that glass is not there yet: render or advance on for half a second first, or provide `LocalGlassAdaptiveForeground` as `false` for the picture.
- Glass that comes later, such as a row that scrolls in, starts from the page as it was last read.
- On a dialog, sheet, menu or the open search, the desktop and the web work out the colour of the glass below instead of drawing it, so an accent there can
  differ slightly from the one that drawing it would give (at most 1.17 to 1 in our desktop tests).
- An Android Studio preview shows the colours as they were given: nothing reads the page there.

It is on by default. To turn it off and draw every colour as it was given, provide this above the theme:

```kotlin
CompositionLocalProvider(LocalGlassAdaptiveForeground provides false) {
    LiquidGlassTheme { App() }
}
```

Choose once. Changing it while the app runs starts the content of the glass components afresh, so what they remember is lost.

## Keyboard focus

`GlassTabBar`'s tabs draw a focus ring when focused from the keyboard, so a keyboard user can see where focus is.
Pointer input never shows it. Other glass controls take your own `indication` as ordinary Compose controls do.

## Large text: the large content viewer

Tab labels stop being readable long before a tab bar can grow to fit them. As iOS does, at large text sizes
(font scale 1.5 and above) holding a `GlassTabBar` tab shows it magnified, about 2.2 times, on a platter in the
middle of the window. The platter follows the finger from tab to tab and goes away on lift. It draws the tab's
own `item` content with `selected = true`, so it needs no extra content from you. A tap never shows it. Screen
readers do not see it, because they already announce the tab (#145). The threshold and the magnification are
authored, not measured.

## What is not covered

There is no Android equivalent of iOS 26.1's system-level Clear/Tinted "preferred look for
Liquid Glass", nor of 26.2's Lock Screen transparency slider. If your app wants those it has to
offer them itself.

## Vibrancy: the gap you cannot close

Apple's largest legibility mechanism for content *on* glass is automatic — a label "becomes
vibrant based on its textColor", and on the Regular variant everything placed on the glass gets
it, with symbols flipping light/dark in lockstep. That is a compositing mode inside Apple's own
renderer.

Compose has no equivalent, and a fragment shader drawn *behind* content cannot touch that
content. The nearest available approach is one light/dark decision per element (see
[Adaptation](adaptation.md)). The library makes it for the content from the page
behind the glass ([Text that follows the page](#text-that-follows-the-page)); with that turned off it is the app's, through
`LiquidGlassTheme(dark = …)`. Both are coarser: one decision per piece of glass, not per glyph. A label straddling a
light/dark boundary in the backdrop will not track it the way Apple's vibrancy does.

Design around it. Do not put small text over glass that sits on a high-contrast backdrop and
expect the platform to save it.
