# Search mode (#112), second pass, 22 December

Our renders only: Skia software renderer in the desktop test host, 3 px per dp, over a colourful ground, settled states
(`GlassSearchToolbarEvidenceTest`, `EVIDENCE_DIR`), branch `p3/search112`. Not a device capture and not an iPhone frame.
The host is 1024 px wide, so the row is narrower than the 372 dp asked for. The field and the tab icons are placeholders.

| File | What it shows |
| :-- | :-- |
| `112-search-rest-{dark,light}.png` | the bar and its search button |
| `112-search-expanded-{dark,light}.png` | open with no keyboard: the selected tab's circle, the field, the close button |
| `112-search-keyboard-{dark,light}.png` | open as under a software keyboard (test hook): the field and the close button |

![Open without a keyboard, dark](112-search-expanded-dark.png)

![Open with the keyboard up, dark](112-search-keyboard-dark.png)

Sizes, gaps and the spring are **measured** on two 60 Hz iPhone takes (F-searchmode-dark and -light); when the close
button appears is **authored**. Stills do not show the motion, which is covered by `GlassTabBarSearchModeTest` only.
