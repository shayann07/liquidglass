# Flutter: the smoother blur on a phone, 28 December 2026

The material shader takes its blur samples along a ring turned a little from pixel to pixel, the same change as in the Unity port. Few samples in a
fixed ring showed text under the glass as several faint copies of itself.

![The example's dark bar over a row of text: one soft copy of the text behind the icons](bar-over-text.png)

*Our capture: `ports/flutter/example`, release build, on a realme RMX3939 (720 × 1600). Flutter 3.50.4; the log at launch says "Using the Impeller
rendering backend (Vulkan)". `adb exec-out screencap`, cropped, not scaled.*

![The planet scene's card: the planet under it blurs smoothly, the text on it is sharp](card-over-planet.png)

*Our capture: the scene of the guide's picture (`docs/assets/stacks/flutter.webp`), same phone and build. The text on the card is a Flutter widget
above the glass.*

At twice the size a fine weave is visible where the glass covers one flat colour. It comes from the turned samples. Judged by eye on two still
pictures; not compared with an iPhone, and scrolling was not filmed. Source revision: the commit that adds this page.
