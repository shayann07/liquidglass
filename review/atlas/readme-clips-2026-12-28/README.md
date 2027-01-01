# Nine clips of the sample app (28 December 2026)

Each clip is the planets app (`apps/desktop`) drawn frame by frame by its own code, with a scripted finger. Nothing is
filmed, and only the last one below is edited. Source revision `c66d8be0`, drawn on 31 December with the new menu and sheet; the first set was of 28 December.

<table>
  <tr>
    <td align="center" valign="top"><a href="clip-swipe.mp4"><img src="clip-swipe.webp" width="250" alt="The finger swipes from Saturn to Uranus and Neptune, and back"></a><br>Swipe: the finger swipes from Saturn to Uranus and Neptune, and back</td>
    <td align="center" valign="top"><a href="clip-sheet.mp4"><img src="clip-sheet.webp" width="250" alt="The finger taps the card, moves the zoom slider, flicks the sheet away"></a><br>Sheet: the finger taps the card, moves the zoom slider, flicks the sheet away</td>
    <td align="center" valign="top"><a href="clip-ink.mp4"><img src="clip-ink.webp" width="250" alt="The finger scrolls the page from its dark to its light half and back"></a><br>Ink: the finger scrolls the page from its dark to its light half and back</td>
  </tr>
  <tr>
    <td align="center" valign="top"><a href="clip-melt.mp4"><img src="clip-melt.webp" width="250" alt="The finger drags one round button into another and out again"></a><br>Melt: the finger drags one round button into another and out again</td>
    <td align="center" valign="top"><a href="clip-pull.mp4"><img src="clip-pull.webp" width="250" alt="The finger pulls the card up, down and up again, and lets go"></a><br>Pull: the finger pulls the card up, down and up again, and lets go</td>
    <td align="center" valign="top"><a href="clip-theme.mp4"><img src="clip-theme.webp" width="250" alt="The finger turns the switch in the menu off and on"></a><br>Theme: the finger turns the switch in the menu off and on</td>
  </tr>
  <tr>
    <td align="center" valign="top"><a href="clip-lens.mp4"><img src="clip-lens.webp" width="250" alt="The finger holds the tab bar's selection and drags it to the last tab and back"></a><br>Lens: the finger holds the tab bar's selection and drags it to the last tab and back</td>
    <td align="center" valign="top"><a href="clip-search.mp4"><img src="clip-search.webp" width="250" alt="The finger opens the search field and closes it"></a><br>Search: the finger opens the search field and closes it</td>
    <td align="center" valign="top"><a href="clip-menu.mp4"><img src="clip-menu.webp" width="250" alt="The finger opens the menu and closes it"></a><br>Menu: the finger opens the menu and closes it</td>
  </tr>
</table>

## The menu, before and now

`menu-before-now.mp4` sets two of these clips side by side: the menu of `4de34e44` (28 December) on the left, that of `c66d8be0` on the right. This one is
edited: the labels are added, and the opening and the closing are shown again six times slower. The menu on the right has one row more, "Clear glass", because
the app got one in between.

## How they were made

- `:desktop:planetsCapture` with the set `clip-<name>` (`PlanetsClips.kt`): one picture for every 1/60 s of the app's
  own clock, at two pixels per dp. Rendered on Linux with an NVIDIA T4, in the app's own Inter lettering.
  The first set was rendered on an Intel Mac by [@itsaqeeldev](https://github.com/itsaqeeldev).
- The `.mp4` files are 60 frames a second, 780 pixels wide. The `.webp` files are the same frames, 540 wide.

## Limits

- The clips show what each frame looks like, not how fast a device draws it. For that see
  [performance](../../../docs/performance.md).
- The grey circle is the clip's own marker for the finger. The app does not draw it.
