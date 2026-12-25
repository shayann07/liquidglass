# Pressed glass on top of its neighbours: 25 and 26 December 2026

![Before and after: Shuffle pulled over a chip, and the round button pulled over a dark card](before-after.png)

Top: "Shuffle" pulled down over the chip "Recently added". Bottom, twice the size: "+" pulled down over a dark card.

## What was wrong

- The button was cut off flat at the chip's top: the theme's overlay draws glass in composition order, pressed or not. A pressed button is
  now drawn over the glass that follows it, until its release has settled.
- The "+" carried a ring of pink pixels. The outer contour of light glass writes the page, less a share, read at the place the pixel is laid
  out, and the press and the pull then draw that pixel somewhere else. Displaced glass now darkens what is under it by the same share.

## How it was seen

- Device: Pixel 7, Android 17, the sample's Material showcase, light appearance, release builds.
- Before: the build of 25 December, 20:30, without this change. After: the build of `ccc1b509`.
- Method: `screenrecord` while `input motionevent` pressed "Shuffle", then "+", held 0.4 s, and pulled each 640 px down in 24 steps.
  The page was scrolled to the same place in both, to within 4 px.
- Tests: `GlassPressedOnTopTest` renders both faults on the desktop; `GlassLiftedOrderTest` covers the drawing order.

## Limits

- Injected touches are not a finger. One phone, one recording of each build, light appearance only.
- A displaced contour darkens by a share of what is under it, where iOS's takes away a fixed amount: ours is lighter over mid-tones.
- Not fixed: while a tab bar is held, a second dark rim still shows round its search button, weaker than before over a coloured page.
- The picture shows the letters of "Shuffle" drawn 1.6 times taller at their normal width. A later change (26 December) keeps a wide
  button's content in proportion while its body stretches. That is authored, not measured on iOS, which was only recorded pulling a
  round button; it is covered by `GlassLabelPullTest` and has not been looked at on a phone yet.
- Inside a dialog, a sheet or a `GlassEffectContainer` a pulled button is still drawn in layout order.
