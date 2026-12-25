# Glass stays on screen when a theme setting changes (25 December 2026, #250)

**Fault.** `LiquidGlassTheme` made a new region, the object that holds all its glass, whenever its render scale, background, transparency or
contrast changed. Every glass element was removed and composed again: one frame without any glass, then about two in which the tab row and
the bottom bar had a height of 0, so the content below and above them moved. Adaptive resolution, on by default, changes the render scale
by itself, so an app showed this without doing anything.

**Fix.** The region stays for as long as the theme does and takes the new settings, already pointing at the recording there is.

![Five frames in a row before the fix, and five after](blink.png)

Screen recordings (`screenrecord`) of the sample's Material showcase, release builds on a Pixel 7 with Android 17, drawn by the Android runtime
shaders; without the status bar. Top: five consecutive recorded frames of the 2.0.0 candidate (main at 448acca0); the second has no glass, the third and fourth have the bars out of place. Bottom: five consecutive frames of the fixed
build (the change of 38054256, before a last edit that only spares a recomposition). The two rows are not the same moment or tab.

| Ten seconds, six tab taps | Runs | Recorded frames | Frames without glass |
| :-- | :-- | :-- | :-- |
| 2.0.0 candidate, before the fix | 1 shown here | 189 | 3 |
| Fixed | 3 | 356, 332, 350 | 0, 0, 0 |
| Fixed, as committed in 38054256 | 2 | 318, 351 | 0, 0 |

A frame counts as without glass when the Play button's colour is missing from its place. The build of 18 November, before adaptive
resolution, had none in two runs (157 and 171 frames).

**Tests.** `GlassThemeStepKeepsGlassTest` changes the render scale, dark mode and Reduce Transparency; all three cases failed before the fix.
`GlassRegionLifecycleTest` expected a new region after a changed setting and now expects the same one, with the old settings released.

**Light and dark.** Switched five times on the same phone: the glass and the bars stay in every recorded frame. For one frame after a switch the
glass still has the old appearance over the new page, because a scaffold composes its content after the layer that draws the glass.

**Limits.** One phone, one screen. Transparency and contrast were not recorded on the phone. The recorder does not capture every frame the
phone draws.
