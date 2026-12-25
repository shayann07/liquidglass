# Glass on Android 12 and older, 25 December 2026

These devices have no runtime shaders, so the library draws a plain surface in the glass's place. Each picture
pairs the same screen before (left) and after (right).

| Picture | What to look at |
| :-- | :-- |
| ![Library screen, light](showcase-light.webp) | Light theme: the bars, the selected tab and segment; second pair, the switch while held |
| ![Library screen, dark](showcase-dark.webp) | Dark theme: the same, and the tinted buttons' lower edge |
| ![Menu, dialog and sheet, light](overlays-light.webp) | Menu, dialog and sheet in the light theme |
| ![Menu, dialog and sheet, dark](overlays-dark.webp) | The same in the dark theme |
| ![Gallery](gallery.webp) | The star's shape; the merged pieces, which were missing; Reduce Transparency and Increase Contrast |
| ![Atlas](atlas.webp) | The loupe, which hid the chart |

- **Device:** Huawei JKM-LX1, Android 9 (API 28), 1080 x 2340, font scale 0.85.
- **Builds:** the sample's release build. Before: the sample already installed on the phone, built earlier the same
  day; its library and app sources match `9a5d0a34`, going by the build time and the later commits. After: `4531979e`.
- **Method:** `adb exec-out screencap` after the same scripted taps. The status bar is cut off and the pictures are
  scaled to 420 px wide.
- **Changed since the pictures, not yet photographed:** the selected tab's and segment's film in the light theme is 7 %
  black instead of 8 %, and a held switch knob has the slider thumb's faint shadow. Both are covered by desktop tests.
- **Limits:** one device. Android 10 to 12 take the same path but were not run. The switch was held by an injected
  touch. The surface's colours are authored; iOS has nothing to compare them with. Contrast was measured in desktop
  tests, not from these pictures.
