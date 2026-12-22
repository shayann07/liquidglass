# Dark type under the held dark lens (#192, 22 December)

![Our render before (top) and after (bottom): dark Calm held lens over black text on a white page](before-after.png)

*Our renders only. Desktop JVM GPU replay at 3x, a hold on Keypad, frame at 4.2 s, over a temporary white text page
(not a committed replay option). Top: source `94a6c649` (the base `3675b03f` adds only test-harness changes). Bottom:
`186 + 0.33 x source`. No iOS frame is published.*

| Luma, 0-255 | iOS | Before | After |
| :-- | --: | --: | --: |
| Text stroke cores under the lens (darkest 2 %, two text rows) | 185-190 | 121-123 | 189-190 |
| 10th percentile of the same patches | 196-206 | 136-145 | 196-200 |
| 10th percentile of the narrower centre patch the old fit used | 213-214 | 134.5 | 196 |
| 10th percentile on the 1 dp stripe page of `GlassCalmBarRenderTest` | not measured | 213 | 235 |

iOS values are measured on the owner's recording `T192-dark` (iPhone 13 mini, iOS 27.3, Photos, the regular dark tab
bar). The offset is fitted to them; the slope is authored.

Limits: black ink on white only; regular dark bar, not a clear one; fonts differ; desktop only (no Android device, web or
port); mid-tone pages not measured.
