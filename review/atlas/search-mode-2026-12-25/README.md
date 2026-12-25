# Search mode on a phone: a hole in the field: 25 December 2026

![The open field before and after the fix, dark and light](field-before-after.png)

*Pixel 7, Android 17, release builds, `adb exec-out screencap` of the sample's `PhoneActivity --ez search true`, 2.2 s after a tap on the
search button, keyboard up (cropped out), half size. Left c59b334f, right with the fix (b584f4f8). Our renders, not iPhone frames.*

## Cause

A tab bar tells the button beside it where the neck between them runs, and the button leaves its own glass out where the bar is
nearer. When search opened, the bar left the screen without taking that back. The button, now a wide field, went on drawing itself
against a bar that was gone, and had no glass where that bar would have been nearer. The hole was in `main` (e1222adc) too, with the
keyboard up and away, dark and light. The desktop stills of [22 December](../search-mode-2026-12-22/README.md) do not show it.

## Fix

- A bar that leaves, or lets go of its button, takes back everything it published (`GlassAccessoryLink.release`), unless another
  bar has taken the button over. An app that removes a bar and keeps its button had the same fault.
- As search opens the bar lets go of the button with the tap, before anything moves. It draws its neighbour's outline to join with
  it, and that showed as a second, empty circle beside the bar for a frame or two.

## Checks

- Screen recordings at 90 Hz of opening by a tap, with one closing by the X with the keyboard up and one with it away, dark and
  light, sampled frames looked at: no hole and no second circle.
- Red on the old code, green on the new: `GlassAccessoryLinkTest` (a bar that has left) and
  `GlassTabBarSearchModeTest.theFieldOpenedByATapHasNoHoleAndLeavesNoGhost`. The test in which a second bar takes the link over
  guards the new code; the old code never took anything back.

## The bar after search is closed

![The bar after closing search, before and after the fix](closed-before-after.png)

*Same phone and scene, dark, 3 s (left) and 2 s or more (right) after the tap on the X; top: keyboard up, bottom: keyboard away. Left: a
debug build of b584f4f8 with logging added. Right: release build with the fix (0ad9a4f8). Half size.*

Two separate faults, both older than the fix above (seen on c59b334f and ecd8fad9, dark):

- **Keyboard away: no selection, no search icon.** The bar comes back after the button, so it was drawn over it. The bar paints its
  button's outline too, which hid the icon, and the selection lens, drawn just after the button, ended up under the bar. The bar is
  now always drawn just below its own button.
- **Keyboard up: almost no glass.** The bar's drawn copy was composed for the first time in the same pass in which its parameters
  changed, and by the log no later change reached it, so the glass stayed at the faint value of its first frame. The copy now reads
  the parameters as state.

Release build, screenshot before opening against four after closing (keyboard up at 0.6 s and 2.6 s, away at 1 s and 4 s): 0 px differ in
the bar's area, dark and light. `GlassTabBarSearchModeTest.closingGivesTheRowBackAsItWas` is red on the code before this fix.
