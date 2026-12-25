# Glass that its layout no longer places is not drawn: 25 December 2026

![The end of the card list as it first opens, before and after](first-open.png)

*Pixel 7, Android 17, release builds, `adb exec-out screencap`, the bottom 900 px of the sample's `MaterialConversionActivity`
three to four seconds after it opened, at half size. Left c59b334f: Card 5 over the end of Card 4. Right: with the fix (b6a1652c).*

## Cause

Glass in a `LiquidGlassTheme` is drawn by the theme's overlay from a list that followed composition only. A layout may keep an
element composed that it has stopped placing; Compose does not draw such an element, but the overlay went on drawing its glass
and content where it last was. In this list the first layout ran before the window insets arrived. With them every card moved
down 136 px, Card 5 went past the end of the screen and was never placed again, and its glass stayed. The first scroll placed it
again. The same list without glass is right, and so was the build of 11 September, which drew glass in place.

## Fix

Each piece of glass now knows whether it is placed (`GlassPlacement.kt`, on Compose's public `UnplacedAwareModifierNode`), and
the overlay leaves out what is not. It covers `glassEffect`, `GlassEffectContainer` and the pieces in one, and the tab bar.
A container that was composed but had never been placed used to be drawn at the top left of the screen; that is gone too.

## Checks

`GlassUnplacedTest`, on the desktop renderer, exact pixels: six cases, five failing before the fix and none after.

| Case | Pixels left behind before | After |
| :-- | --: | --: |
| An element whose layout stops placing it | 10708 | 0 |
| A container | 20597 | 0 |
| A piece in a container | 10706 | 0 |
| A list that keeps items past its end, insets arriving late | 1980 | 0 |
| The same with a container in each item | 12878 | 0 |
| A list with the default state, insets arriving late | 0 | 0 |

The default list passes on the desktop either way: there it lets go of the item, where the phone's kept it. So the exact case
of the picture is shown on the phone only, and the two lists with a cache window stand in for it.

On the phone the list also looks right after a scroll, and the Phone, search, Material 3 showcase and gallery screens open as
before. GPU time of the list is unchanged (25.5 and 25.1 ms a frame, against 24.8-25.6).
