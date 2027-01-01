# Controls, dialog, tooltip and solid glass, before and after (31 December 2026)

**How these were drawn.** Our components only, rendered by the library's desktop renderer (Compose `ImageComposeScene`, on the processor) on a Linux
machine, with Inter as the lettering. *Before* is commit `bfa5756d`; *after* is `723d3c3a`, except solid glass, which is `bcc7576e`.

**Limits.** These are desktop renders, not phone captures, and no iOS picture is among them. They show what changed; they do not show how close it is to
iOS, which was compared separately. Nothing here was checked on a phone.

## Switch

At rest only the dark off track differs: it is see-through now. The held lens has its own rim in place of the tab bar's.

![Switch before and after, on and off, at rest and held, dark and light](switch.png)

## Slider

The thumb at rest is unchanged. Held, it has the controls' own rim.

![Slider before and after, at rest and held, dark and light](slider.png)

## Segmented buttons

At rest unchanged. The held lens has its own rim. The picture's edge cuts the lens on the left and top.

![Segmented buttons before and after, at rest and held, dark and light](segments.png)

## Dialog

"Just opened" is the fourth frame at 60 a second: the dialog now comes down from 1.2 of its size, where it grew from 92 % before. Settled, a dark
page is dimmed more, which hardly shows over a page this dark.

![Dialog before and after, just opened and settled, dark and light](dialog.png)

## Tooltip

It is there in the second frame now; before, it faded in. Settled it is unchanged, dark words on the dark theme's tooltip over this pale planet
included.

![Tooltip before and after, just opened and settled, dark and light](tooltip.png)

## Full Reduce Transparency

A card, a button, a chip and a navigation bar over the same picture. They are solid now. These are drawn without our `Scaffold`, which does not pass an
app's own `reduceTransparency` on to what is inside it.

![Glass under full Reduce Transparency before and after, dark and light](solid.png)
