# A held switch inside glass shows the glass, not the page: 25 December 2026

![A held switch in a card, a sheet and a menu, before and after](held-switch-before-after.png)

*Our own synthetic scene: a glass card, a bottom sheet and a menu over 4 dp red and white stripes, dark scheme, the switch on and
its knob held. Left: before (1814a761). Right: with the fix (bbb79f6f). Desktop renderer (Skia software, 2 px per dp) from
`GlassKnobInGlassTest`; not a device capture.*

## Cause

Glass in a `LiquidGlassTheme` is drawn by the theme's overlay from one recording of the page. That recording leaves out all glass
and what lies on it, so that no glass sees itself. The switch's knob turns into a `Glass.Lens` while held; in a glass card it
therefore showed the sharp page behind the card, without the card's glass or the switch's track. In dialogs, sheets and menus,
where glass is drawn in place, the lens read the same recording and had the same fault.

## Fix

A `Glass.Lens` inside a `glassEffect` element finds that element and looks through it, as the tab bar's lens looks through its
bar. The element is drawn from a recording of itself while a lens lies on it, and as before otherwise. The lens is never in that
recording: it draws nothing where it is laid out. In a dialog, sheet or menu such a lens is now drawn over the panel.

## Checks

`GlassLensInGlassTest` (a lens over a green track on a glass card, black and white stripes behind) and `GlassKnobInGlassTest`
(the real `Switch`), desktop renderer. Stripe contrast is the mean difference of half a stripe period, 0-255.

| | Before | After |
| :-- | --: | --: |
| Lens centre over the green track (0, 200, 80) | 225, 225, 225 | 4, 201, 83 |
| Page stripes through the lens beside the track (the card's own: 40) | 234 | 37 |
| The same two in the overlay | 225, 225, 225 and 234 | 4, 201, 83 and 37 |

- Press, change of the track's colour, drag and release, frame by frame: no frame shows the page, and a change under the lens
  shows in the next frame. After release the picture is the one before the press, pixel for pixel.
- Pixel-identical before and after: the switch at rest in a card, sheet and menu; the held switch in a plain card; a lens on no
  glass, on the page and in the overlay; the card away from the lens.

## Limits

- Only `Glass.Lens` looks through. Other glass in glass (a glass button in a glass card) still samples the page under the card, as
  documented for Material 3 controls: over the same green track it reads (137, 137, 137).
- The lens sees the element it lies in. Where it reaches past that element's edge, it sees the page, also when that element
  itself lies in other glass, and in a dialog without the scrim.
- A lens in a dialog, sheet or menu whose panel is not glass still shows the page behind.
- Inside a `GlassEffectContainer` a lens is a piece of the merged body, as before.
- On a Pixel 7 (Android 17, release sample, Material showcase, light) the held switch in the glass card shows its green track and the
  card's glass. Not run on the web, and the cost of the extra recording while a switch is held is not measured.
