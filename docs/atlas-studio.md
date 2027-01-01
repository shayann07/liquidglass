---
description: "Atlas Studio, the desktop app for looking at Liquid Glass up close: move the glass, change the page and every setting."
---

# Atlas Studio

Atlas Studio is the shared sample in `:desktop`, the Android sample and the web demo, opened from the settings menu of the planets app there.
A planet fills the window and a clear glass magnifier is dragged across it: it shows the swirls, craters
and rings larger and bends them towards its edge. The planets are our own renders, not photographs; their
figures are NASA's.

![Atlas Studio, Jupiter in the dark theme](assets/atlas-planets.jpg)

![Atlas Studio, Neptune in the light theme](assets/atlas-planets-light.jpg)

![Atlas Studio, the Type scene](assets/atlas-type.jpg)

*Our own renders by `:desktop:atlasStills`, 1200 × 750 dp at 1.5×, 26 December 2026, drift stopped. They show the
layout and the material, not performance or a phone.*

## Run and inspect

```sh
./gradlew :desktop:run
./gradlew :web:wasmJsBrowserDevelopmentRun   # the same app in the browser (Compose for Web)
```

The Calm navigation bar (`GlassTabBarStyle.Calm()`) is the only scene switcher:

- **Planets.** Choose any of the eight by name, or by the row of dots in a small window. Swipe the page, use
  the previous and next buttons, or press the left and right arrow keys.
- **Type.** The planets' names in letters as wide as the page, passing slowly upwards. Drag to scroll.
- **Lines.** The eight orbits as circles, their distances to one scale, over a ruled protractor. The card carries
  the scale bar: ten of Earth's distances from the Sun. The distances follow from each planet's year by
  Kepler's third law. Planet sizes are not to scale and where each planet starts is not a date.

The round button beside the bar puts the magnifier away and brings it back over the planet's best-known
feature. The magnifier slides under the card and the controls. The control rail holds its zoom (1 to 2.5,
1.8 at the start, also the scroll wheel over the magnifier and the plus and minus keys), the motion switch and
the theme switch. The theme follows the system until you switch it. On the desktop and the web the rail's last
button opens the planets app. The card can be dragged; its glass stretches as it catches up with the pointer.

In the dark theme the card and the rail use the library's glass at Tint Amount 100, iOS's Tinted setting. At the
default, white text on them reads at about 2:1 over a bright planet.

The scenes drift slowly. Reduce Motion or the motion switch stops the drift, disables elasticity and turns a
planet's arrival into a short fade. The drift also rests while the window is minimised or the app is in the
background. With the keyboard, Tab reaches every control and the arrow keys move the magnifier while it has focus.

The lens has one source image. Labels are part of the recorded backdrop and are magnified with their
surroundings; no duplicate foreground text is drawn inside it. Its position is clamped in canvas-local
coordinates when dragged or resized. Sidebars never enter that coordinate system.

## Reproducible desktop evidence

```sh
./gradlew :desktop:run -Patlas.capture=/absolute/path/planets.png -Patlas.scene=0
./gradlew :desktop:run -Patlas.capture=/absolute/path/type.png -Patlas.scene=1
./gradlew :desktop:run -Patlas.capture=/absolute/path/lines.png -Patlas.scene=2
./gradlew :desktop:run -Patlas.capture=/absolute/path/light.png -Patlas.theme=light
./gradlew :desktop:desktopTest
```

Every planet, scene, theme and window size at once, off screen, with the contrast of each text in `texts.csv`
and any control under 48 dp in `targets.csv`:

```sh
./gradlew :desktop:atlasStills -Patlas.stills.out=/absolute/path/stills -Patlas.stills.pick='wide-.*'
```

The application reads its own native Skia buffer and exits after capture. It never photographs the
owner's desktop, and it does not force itself above other applications. The adjacent timing JSON
records 120 forced redraw submissions after ten warmups. This is a static-scene diagnostic, not an
FPS benchmark, gesture-latency measurement or claim about Android performance.

Desktop tests send Compose pointer events and verify controls, edge placement and recovery. Their
screenshots use the test renderer; native app captures are labelled separately in the
[stabilization record](https://github.com/shayann07/liquidglass/blob/main/review/ATLAS-STABILIZATION.md).
The production window uses the operating system's available Skia backend; Atlas does not guess its name.

## GPU selection

Atlas defaults to `-Patlas.gpu=discrete`. Override with `auto` or `integrated` when comparing
adapters. This is a process preference, not a Windows-wide graphics change. Read `ATLAS_RENDERER`
at startup and `rendererInfo` in capture metadata; a requested adapter is not proof it was chosen.
The tested Direct3D path used NVIDIA; the OpenGL comparison used Intel, so it was not a controlled
same-GPU backend comparison. [Current performance findings](performance.md).

## Motion phases and natural recording

```sh
# 33 independent native phases, selection/layout checks and app-owned snapshots:
./gradlew :desktop:run -Patlas.motionCapture=/absolute/new/path/motion
# 10 adjacent-tap phases:
./gradlew :desktop:run -Patlas.motionCapture=/absolute/new/path/short -Patlas.motionShortTaps=true
#Natural recording callbacks and own-component input/focus events; no screenshots:
./gradlew :desktop:run -Patlas.motionCapture=/absolute/new/path/natural -Patlas.motionReadback=false -Patlas.motionObserveFrames=true
```

Use a new directory per run. `capture.json` must report `checksPassed=true`; a failed run still
writes evidence and must not be counted as a pass. `events.csv` records actual event times,
dispatch and, in forced mode, redraw/readback duration. Initial layout stabilization happens
before input. The natural mode adds `frames.csv` and `input-observed.csv`, and disables forced
redraw during gestures. It measures Compose picture recording, not GPU completion or display
presentation. Missing callbacks after unchanged input are not automatically missed frames.

The complete sequence covers held travel, early/formed throws in both directions, eight drawable
window edges/corners, held reversals and intermediate landing/recovery. These are app-window bounds,
not coordinates on a physical iPhone. Each photographed phase replays input independently because
readback can be slow. A contact sheet cannot establish continuous timing agreement.

![Native adjacent tap phases](https://raw.githubusercontent.com/shayann07/liquidglass/b46207d665725a0aa841102bfbdcbe74aaf4ac3c/review/atlas/long-tap-appearance-2026-10-12/native-short.png)

The [visual status guide](development-status.md) distinguishes current proof, original-reference
measurements, retained failures and open performance/visual-acceptance requirements.
