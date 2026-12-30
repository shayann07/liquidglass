# Regular, clear and between (30 December 2026)

`LiquidGlassTheme(clarity = ...)` at 0 (regular), 0.5 and 1 (clear), from left to right. First and second row: one page with every kind of component, dark and light. Third row: the sample
app's sheet, dark.

![Three steps of clarity on every component](clarity.webp)

- Buttons, chips, cards and the tab bar go from a soft page to a sharp one. Menus and sheets stay soft at every step and let more light through, as iOS 27.4's menu does over its own
  Liquid Glass slider (stills at its clear, default and tinted marks; the fit is in `GlassMaterial`). A sheet's steps are authored from the menu's.
- **Contrast of the segmented control's two words on the dark sheet**, read from these pictures, the selected one first: regular 4.6 and 9.7 (both white), half 5.5 (black) and 6.4 (white), clear
  6.7 and 5.3 (both black). They share a colour unless that would cost one of them its contrast, as at half.

Drawn off screen by `:desktop:planetsCapture` (set `clarity`) at `f46f7563` on a Tesla T4 with OpenGL. Inter stands in for the platform's font. Not a phone's screen.
