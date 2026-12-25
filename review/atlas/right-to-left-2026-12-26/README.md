# Glass in its place in right-to-left layouts: 26 December 2026

![Left before, right after: two glass buttons that were missing, and a bar whose selector was on the wrong tab](before-after.png)

Left: before. Right: after. Top: a red and a blue button and, below them, a member of a `GlassEffectContainer`, in a right-to-left column.
Before, the two buttons were drawn past the right edge; the container was right already. Bottom: a bar with fixed slots, which do not mirror,
with its first tab selected. Before, the selector and the selected tab's ink were drawn over the last tab.

A position measured from the left was applied to a node that starts at the right edge in these layouts. Version 1.0.0 has the fault.
Menus and tooltips of the Material 3 module had it too and are checked by their bounds, not pictured.

- Method: `GlassRightToLeftPlacementTest` on the desktop test host (Skia, software), 1 px per dp, shown at twice the size, with and without
  the change. `GlassRightToLeftOverlayTest` checks the menus and the tooltip.
- **Not checked:** a phone.
