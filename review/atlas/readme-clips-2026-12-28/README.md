# The README's nine clips (28 December 2026)

Each clip is the planets app (`apps/desktop`) drawn frame by frame by its own code, with a scripted finger. Nothing is
filmed or edited. Source revision `4de34e44`, drawn on 29 December with the tab bar's new grey; the first set was of 28 December.

| Clip | What the finger does |
| :-- | :-- |
| `clip-swipe` | swipes from Saturn to Uranus and Neptune, and back |
| `clip-sheet` | taps the card, moves the zoom slider, flicks the sheet away |
| `clip-ink` | scrolls the page from its dark to its light half and back |
| `clip-melt` | drags one round button into another and out again |
| `clip-pull` | pulls the card up, down and up again, and lets go |
| `clip-theme` | turns the switch in the menu off and on |
| `clip-lens` | holds the tab bar's selection and drags it to the last tab and back |
| `clip-search` | opens the search field and closes it |
| `clip-menu` | opens the menu and closes it |

## How they were made

- `:desktop:planetsCapture` with the set `clip-<name>` (`PlanetsClips.kt`): one picture for every 1/60 s of the app's
  own clock, at two pixels per dp. Rendered on Linux with an NVIDIA T4, in the app's own Inter lettering.
  The first set was rendered on an Intel Mac by [@itsaqeeldev](https://github.com/itsaqeeldev).
- The `.mp4` files are 60 frames a second, 780 pixels wide. The `.webp` files are the same frames, 540 wide.

## Limits

- The clips show what each frame looks like, not how fast a device draws it. For that see
  [performance](../../../docs/performance.md).
- The grey circle is the clip's own marker for the finger. The app does not draw it.
