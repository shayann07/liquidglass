# A dialog's corners without a line: 26 December 2026

![Before and after: two corners of the dialog in portrait and two in landscape](pixel7-corners.png)

The Material showcase's dialog on a Pixel 7, corners enlarged twice. Before, a line crosses the glass where the straight edge meets the
round corner: at the top left and lower right in portrait, at both ends of the lower edge in landscape. After, there is none.
The nearly black button text in the second pair is not what ships: that build carried a colour change that was withdrawn the same day.

## What was wrong

- Glass bends the page towards its rim. On the measured map a round corner shows, at the rim, content 0.85 of the corner's radius further in;
  a straight edge beside it shows almost what is under it.
- One was handed over to the other within 0.2 of a radius along the edge. That width was authored for the older map, whose shift is small.
  On the measured map it sheared the page about 5 px for every px along the edge, which reads as a line.
- It is the refraction and not the light: `GlassCornerRunSeamTest` decodes only the source position of each pixel, with no light, tint or
  blur, and finds the step.

The corner's lens now fades out over one radius. Capsules, circles, the corner itself and the older map draw as before, which the test
checks too.

## Provenance

- The shift at the rim is measured on iOS and was not changed.
- The width of one radius is **authored**, as 0.2 was: no recording at hand shows how iOS blends a corner of this kind into a straight edge.

## How it was seen

- Device: Pixel 7, Android 17, release builds of the sample, light scheme, still screenshots.
- Before: `p4/feel` as installed on the phone that morning. After: the build of `6def2b36`.
- The same script drove both builds: portrait at 420 and 480 dpi, landscape at 420 dpi.
- Test: `GlassCornerRunSeamTest`, desktop. The largest shear was 4.96 px per px before the fix; the gate is 1.5.

## Limits

- One phone, stills only. A menu and a sheet were looked at in the new build and show no line, without a picture of them before.
- The older map keeps its 0.2 of a radius. Its shift at the rim is smaller, so it shears less (about 2 px per px by its formula, not measured).
- The JavaScript, .NET, Flutter, Unity and Qt ports still draw the old width until their shaders are regenerated.
