# A glass shader that did not compile on a GPU: "division by zero" - 26 December 2026

**On Windows the console of a desktop app showed `error: ... division by zero` for a glass shader, once for every draw it lost. A tab bar's selector
moving in the planets app gave 126 such errors in 1,200 frames; it now gives none.** No missing glass was seen in that app: the lost draws covered no visible
pixel there.

## Cause

The error comes from Skia's own shader compiler, not from Direct3D or ANGLE. When the layer a panel samples holds nothing in the panel's reach, Skia's GPU
backend writes the sample as the constant `half4(0)`. The material turns a premultiplied sample back into a colour with

```glsl
s.a > half(0.004) ? s.rgb / s.a : uBase
```

With a constant `s` the compiler works the division out, whichever branch is taken, and refuses the program. Skia then skips the draw. In every case seen the
program was the bodiless one with the packed tone strip, in two forms: both inputs empty (92 of 94 errors in one log) or only the strip (2 of 94). In the planets
app the draw is the tab bar, drawn once more into its own selector's small backdrop.

The same Skia code serves every GPU backend. **Measured:** a small program with an empty input gives the error on Direct3D and on OpenGL; no error was seen on
the web demo's `#material3` page. Android was not checked.

## Change

`s.rgb / max(s.a, half(0.004))`, in the four places of the two material sources. The test before it already demands an alpha above 0.004, so no value changes.

## Results (measured, desktop Skia on Direct3D, planets app, phone and wide layouts, light and dark)

| 1,200 frames: tabs, sheet, search | before | after |
| :-- | :-- | :-- |
| Failed shader compiles | 126 | 0 |
| Frames with equal bytes, before against after | | 1,095 |
| Frames that differ | | 105, all in the search step |

The 105 differ in one box of 2 x 48 px (phone) or 1 x 23 px (wide) in the frames sampled. The phone's was rendered again and looked at: it is the search field's
blinking text caret, which follows the clock. Of 100 frames, the old build differs from itself in 29 and from the new one in 28.

![The search field in one frame, before and after](caret.png)

*The frame with the difference, old build above, new below, enlarged twice: the caret, and the same glass.*

## Test

`GlassEmptyInputTest` compiles every program of the library with each of its inputs empty, alone and all together, and fails if a shader source is added that it does
not list. It also compiles the old expression and expects the error. This runs on the CPU, where the empty input is written into the source as a constant.
With `-Pliquidglass.gpu=true` the same cases are drawn on the machine's GPU through a window off the screen: on Direct3D all 41 draw, and the texts from
before the change lose 13 of their draws, with the error of the report at the same line. CI has no GPU and does not run that part.

## Limits

- One machine, Windows 11, Direct3D (and OpenGL for the small program only).
- The copies generated from these sources (`ports/skia`, and through it the npm and React Native packages) have the old expression until they are
  regenerated. `ports/flutter`, `ports/qt` and `ports/unity` carry the division in shaders of their own; not changed, not tested.
