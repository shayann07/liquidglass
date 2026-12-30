---
description: "What LiquidGlass does not do yet, platform by platform: the honest list of gaps between it and iOS 26's Liquid Glass."
---

# Limitations

## Current development gaps

See the [visual status guide](development-status.md) for the exact tested checkpoints. Current
open items include complete motion/contour/ink agreement across the supplied gestures, Android
endpoint equivalence, ordinary input/display performance and final Atlas acceptance. Native.NET
has whole-surface feedback and a standard WinForms control-capture path; it does not yet supply
the navigation-selector controller or universal native-widget capture. Other native frameworks
remain integration work. Historical measurements below must not be read as current device proof.

This page separates current integration limits from historical measurement gaps. Full iOS parity
is not established. New renderers and capture paths may change these limits; support requires tests
on the actual host, not only a successful shader compilation.

## Android 13+ for the real material

`RuntimeShader` is API 33. Below that there is no optical path at all — the material degrades to
a plain light or dark surface in the glass's shape, with its tint and an edge. It does not refract, blur, magnify
or join neighbouring pieces, and a tab bar's selector is a film under the labels ([on Android 9](https://github.com/shayann07/liquidglass/blob/main/review/atlas/android-stand-in-2026-12-25/README.md)).

Give the glass your theme's text colours. The surface follows the theme for every glass variant. A style made for one appearance, such as `GlassStyle.menu(dark = true)`, keeps that one.
`fallbackSurface` sets a colour of your own.
Check `LiquidGlassSupport.hasShaders` if you want to change the design rather than the colour.

## Weak GPUs

A screen full of glass is too slow on a budget tablet. Measured on 22 December on a G-Tab C30 (Unisoc T606, Mali-G57,
Android 14, 1920 x 1200), release build of the 1.1.0 candidate at full resolution, scrolling: 750 ms a frame (median) on the
sample's gallery and 700 ms on its Material list, every frame late
([#250](https://github.com/shayann07/liquidglass/issues/250)).

On such a device the theme lowers the glass's resolution by itself, down to a quarter
([how](performance.md#letting-the-theme-lower-it-by-itself)). Expect softer rims there. Measured on that tablet on 26 December, in the
sample's planets app (a bar, a search button, a card and a round button), with the theme choosing the resolution: 37 to 41 ms a frame while the bar's lens is dragged and 53 while a sheet is
(a build from before that day's last changes; [figures](https://github.com/shayann07/liquidglass/blob/main/review/atlas/tab-bar-gpu-2026-12-26/README.md)). That is usable, not smooth. Use fewer pieces of glass on a screen that must run on such hardware.

The two screens above are full of glass. On 29 December they were scrolled again, 1.0.0 against the 2.0.0 candidate (`cd6e729a`), each as it comes
out of the box: release builds, compiled ahead of time, six half-second swipes, one round. Pictures drawn, and the median time from a frame's start to the
screen (`gfxinfo`, not the cost of a frame):

| Phone | Screen | 1.0.0 | 2.0.0 candidate |
| :-- | :-- | :-- | :-- |
| G-Tab C30 (Mali-G57) | Material list | 25, 750 ms | 100, 109 ms |
| G-Tab C30 (Mali-G57) | Gallery | 26, 750 ms | 62, 250 ms |
| realme RMX3939 (Mali-G57) | Material list | 52, 150 ms | 149, 16 ms |
| realme RMX3939 (Mali-G57) | Gallery | 45, 200 ms | 147, 40 ms |

The tablet's gallery is still not smooth. Part of the gain is the lower resolution the theme now chooses by itself.

The very first start after an install is slow on such chips, because they prepare the glass's programs then. The page comes first and its glass follows:
the page after about 1 s on both devices, the glass 4 to 5 s later. Every other start has both at once.

[@lukesmith-eng](https://github.com/lukesmith-eng) measured the release sample (commit `c2bfbbd3`) on four Samsung phones on 27 and 28 December, two runs
each ([Galaxy A51](https://github.com/shayann07/liquidglass/issues/65#issuecomment-8119697505),
[the other three](https://github.com/shayann07/liquidglass/issues/65#issuecomment-8137733953)). Nothing crashed in 76 cold starts. The three phones on
Android 13 draw the glass with the shaders and are slow, also with the automatic lower resolution. Median time from a frame's start to the screen
(`gfxinfo`, not the cost of a frame), at full resolution and then lowered by itself, which is the default:

| Screen | Galaxy S20 Ultra (Mali-G77) | Galaxy Note10 Lite (Mali-G72) | Galaxy A51 (Mali-G72) |
| :-- | --: | --: | --: |
| Phone tab bar, dark | 450-500, then 57-69 ms | 48-89, then 36-40 ms | 150, then 65 ms |
| Glass gallery, scrolling | 750, then 117 ms | 200-250, then 77-85 ms | 300, then 125-133 ms |
| Material list, scrolling | 150, then 46-53 ms | 150-200, then 97 ms | 200, then 101-113 ms |

Why the S20 Ultra is the slowest of them at full resolution is not known. A Galaxy A70 on Android 11 draws the
[plain surface](#android-13-for-the-real-material) in 6 to 10 ms.

## Compose web apps: pulls up and down on a touch screen

Compose for the web leaves `touch-action: pan-y pinch-zoom` on its canvas, so a finger that moves up or down belongs to the browser: it cancels
the touch, and pulled glass lets go. In an app that fills the page and does its own scrolling, keep those moves for the app. The canvas is inside Compose's shadow root, where a style sheet of the page does not reach it, so this goes
into the `<head>` of your `index.html`, before the app's own script:

```html
<script>
(function () {
  var getContext = HTMLCanvasElement.prototype.getContext;
  HTMLCanvasElement.prototype.getContext = function (type) {
    if (/webgl/.test(type)) this.style.touchAction = 'pinch-zoom';
    return getContext.apply(this, arguments);
  };
})();
</script>
```

The live demo does the same; there, pulled glass follows the finger up and down in Safari on an iPhone 13.

Do not use it where the page itself must scroll with a finger on the canvas. The `<liquid-glass>` element follows the page in the same way: give a bar
that stays in place `touch-action: none` if its buttons should follow a finger up and down.

## Compose web apps on an iPhone over plain http

Test your page over `https`. Since iOS 27, Safari runs a page that was opened from a plain `http://` address without its fast code for JavaScript and
WebAssembly, and that includes the address of your own computer on the home network. WebKit's developers say this is intended
([WebKit bug 324968](https://bugs.webkit.org/show_bug.cgi?id=324968)). On our iPhone 13 a loop in WebAssembly took nine times as long there, and the live
demo drew two to five pictures a second and took 16 seconds to start instead of one. The same demo with fast code draws about 60 while a tab changes.
Any Compose web app meets this, with or without glass. By the same report a page served over `https` runs at full speed.

## Compose web apps in Safari 27.2 on a Mac

In this browser a Compose Multiplatform web app loses decimal numbers it hands to Skia: a 0 or 1 arrives as nonsense. An app with
this library stops at its first picture with `Can't wrap nullptr`; others show a white page or lose their round corners. It is a fault
in Safari 27.2 ([WebKit bug 329421](https://bugs.webkit.org/show_bug.cgi?id=329421)), and JetBrains reports it gone in the beta of 27.3
([CMP-10986](https://youtrack.jetbrains.com/issue/CMP-10986)). iPhones and iPads with 27.2 have it too, by the same report.

Visitors with 27.2 need a way round it. Skiko puts a small function between your app and each of Skia's, `(...a) => skia(...a)`, and
Safari garbles numbers in calls that end a function like that. This script gives the app functions that end differently. Make it the
**first script** in the `<head>` of your `index.html`. With an earlier version of it the demo started in Safari 27.2 on an Intel Mac and on
one with Apple silicon each time, without it never. The version below also copes with other WebAssembly modules on the page; that part has
run in Chromium only. Linking the app to Skia's functions themselves is not a safe way round:
[a second report](https://bugs.webkit.org/show_bug.cgi?id=334387) has numbers going wrong there as well.

```html
<script>
(function () {
  if (typeof WebAssembly !== 'object' || !WebAssembly.compileStreaming) return;
  var instantiate = WebAssembly.instantiate, streaming = WebAssembly.instantiateStreaming, skia = null;
  function note(result) {  // Remembers Skia's own functions. Another module, or one that did not load, leaves them as they were.
    var before = skia;
    skia = result.then(function (r) {
      var own = (r.instance || r).exports;
      return Object.keys(own).some(function (name) { return name.indexOf('org_jetbrains_sk') === 0; }) ? own : before;
    }, function () { return before; });
  }
  function pass(f) {  // WebAssembly leaves out the parameters a function does not have.
    return function (a, b, c, d, e, g, h, i, j, k, l, m, n, o, p, q, r, s, t, u, v, w, x, y) {
      var result = f(a, b, c, d, e, g, h, i, j, k, l, m, n, o, p, q, r, s, t, u, v, w, x, y);
      return result;  // Not `return f(…)`: a tool that makes this strict code would bring the fault back.
    };
  }
  function mayBeSkia(imports) { return imports && imports.env && !imports['./skiko.mjs']; }
  WebAssembly.instantiate = function (source, imports, options) {
    var result = instantiate.call(WebAssembly, source, imports, options);
    if (mayBeSkia(imports)) note(result);
    return result;
  };
  WebAssembly.instantiateStreaming = function (source, imports, options) {
    if (imports && imports['./skiko.mjs'] && skia) {
      return Promise.all([WebAssembly.compileStreaming(source, options), skia]).then(function (both) {
        var linked = Object.assign({}, imports['./skiko.mjs']);
        Object.keys(linked).forEach(function (name) {
          var own = both[1] && both[1][name];
          if (typeof linked[name] === 'function' && typeof own === 'function' && own.length <= 24) linked[name] = pass(own);
        });
        return instantiate.call(WebAssembly, both[0], Object.assign({}, imports, { './skiko.mjs': linked }), options)
          .then(function (instance) { return { module: both[0], instance: instance }; });
      });
    }
    var result = streaming.call(WebAssembly, source, imports, options);
    if (mayBeSkia(imports)) note(result);
    return result;
  };
})();
</script>
```

It relies on how Kotlin 2.5 and Compose Multiplatform 1.13 name their files. If a later version changes that, the script does nothing.
The JetBrains issue also has a way to do it in the Gradle build.

## There is no system backdrop — every element pays for its own

Apple's material is composited by the OS. Android has no equivalent, so `LiquidGlassTheme`
*records* what the app draws below it into a layer and hands it to the shader. Consequences:

- An extra full-screen layer for the recording, and a `RenderEffect` per glass element.
- Glass can only sample **what your app drew** inside the theme. Never the wallpaper, never
  another app, never the system UI beneath. A "translucent" status bar is not available to you.
- Glass on the page does not see other glass beside or behind it: the recording holds none, so two glass elements that overlap there
  both refract the content beneath them. Glass inside a glass element refracts that element. Glass in a `GlassOverlay` (a sheet,
  a dialog, a menu) refracts everything the overlay lies on: the page with its glass, an overlay opened before it, and what the
  overlay itself draws beside and before its glass, such as a scrim. A scrim that wraps the glass, or is drawn after it, is not seen.

## Glass draws above content that is not glass

`LiquidGlassTheme` draws every glass element, with its content, in an overlay above the recorded
screen, so that no glass samples itself. The consequence is z-order: a glass element is drawn
above **every** non-glass element inside the theme, including ones that come later in the tree or
sit in a layer above it, such as a sheet or a menu drawn as a later sibling. Its layout, hit targets and
semantics stay where they were, so a covering element still receives the touches.

Keep content that must cover glass out of the glass's area, or switch the glass off while it is
covered (`Glass.Identity`). Skia's own backdrop would draw glass in place on desktop and web and
remove this limit there, but it blanks glass under a translucent ancestor (next section), so it is
not planned ([spikes](https://github.com/shayann07/liquidglass/blob/main/review/atlas/backdrop-spikes-2026-10-18/README.md)).

## An ancestor's alpha does not fade glass

For the same reason, glass is not drawn by its parent, so an ancestor's `alpha` or
`graphicsLayer { alpha = … }` fades the element's siblings but not the glass or its content. Fade
glass by changing its `Glass` (to `Glass.Identity`, or through `animateGlassStyle`), or with
`GlassTabBar`'s `materialize`. Skia's own backdrop would not help here: inside a translucent layer
its backdrop is empty, so the glass goes blank instead of ignoring the fade.

## Glass inside a scroll

With the state-and-modifier API (removed on 18 October) a glass element inside a scrolling
container whose backdrop source was outside it could not find its own offset, and the backdrop
slid out from under it as the content scrolled.

`LiquidGlassTheme` records the whole screen and places each glass element by its position in
the root, so glass inside a scroll is an ordinary arrangement now. A render test in the desktop
suite (`GlassEffectTest`) places a lens inside a scrolled `Column` and checks that it magnifies the
page behind it and not itself. It has not yet been checked on an Android device.

## No vibrancy

Apple's biggest legibility mechanism for content *on* glass is automatic and lives inside their
compositor. A fragment shader drawn behind content cannot recolour that content.

Backdrop-driven inversion was the workaround, and it is coarser: one decision per element per
frame, not per glyph. It is internal since 18 October; choose the appearance with
`LiquidGlassTheme(dark = …)`. See [Accessibility](accessibility.md#vibrancy-the-gap-you-cannot-close).

## No Reduce Transparency setting

Android has none, at any API level, so on Android `LiquidGlassTheme(reduceTransparency = …)` must be driven by
an in-app control (the web's `prefers-reduced-transparency` is followed by default). Reduce Motion has a real
analogue, followed by default by `GlassTabBar` only: other glass controls need the app to pass
`GlassInteraction.ReducedMotion`. Increase Contrast has a partial one (Android 14+), followed by default by
`LiquidGlassTheme`. The desktop JVM reads none of the three. See [Accessibility](accessibility.md).

## Readable text on glass is one decision per piece

`LocalGlassAdaptiveForeground` (on by default) makes text and icons lighter or darker with the page behind the glass. It is not Apple's
vibrancy:

- One colour for the whole piece of glass, and one more for a tab bar's selection. Half over black and half over white, a bar's text can stay under 4.5:1.
- It is late when the page changes: up to half a second, plus a 0.18 s fade. On Android 13, and while a device cannot keep up, it waits until the page rests.
- It sees what the page draws with Compose. Video and other surfaces the page's recording does not hold are not followed.
- The glass keeps its appearance. Apple also turns small glass light or dark.
- Not covered: text and icons with a colour set on them directly, Material's time picker, `LiquidGlassView`, the ports, and the built-in icons of the tab bar's search field.

See [Text that follows the page](accessibility.md#text-that-follows-the-page).

## The interior blur is grainy at large radii

Nineteen taps cannot blur legible text, so the tap disc is rotated per pixel and the ghosting
becomes noise. Noise reads as blur — but at large radii it is visibly noise.

A separable Gaussian would be cleaner but has to run *before* the shader, which destroys the
sharp rim. That is the `backdropBlur` knob, and it is exactly the trade 1.0's `Chrome`
preset made. Apple's composited pipeline has no such either/or.

## A real blur loses the signature edge

Over a plain dark ground with sparse high-contrast text there is almost nothing to refract, and
the little there is arrives half-legible, smeared along the rim and sitting under the labels.
A style with a `backdropBlur` and a shallow bend trades Apple's most
recognisable feature for legibility. This is a real cost and a direct
consequence of the point above; `Glass.Regular.clarity(-1f)` is the solid end that keeps the edge.

## Path shapes rebuild on resize

The distance field for an arbitrary path is measured, not computed — see [Shapes](shapes.md).
It is rebuilt whenever the shape or size changes, on the calling thread. Animating a path
shape's size continuously will rebuild every frame and you will feel it.

## Morph identity is partial

Apple's morphing is identity-driven (`glassEffectID`, `glassEffectUnion`). `Modifier.glassEffectID`
covers the first: inside a `GlassEffectContainer`, a piece that appears where another with the
same id was grows out of the old outline with a spring. It is not Apple's transition; its timing is
authored, not measured. There is no `glassEffectUnion`. Forcing shapes into one silhouette at rest
has to be emulated by giving the container an artificially large `spacing`, which also inflates
the bevels — an approximation, not an equivalent.

## Eight pieces per container

SkSL needs an unrollable loop, so the cap is compiled in. Every piece is evaluated at every
pixel, which is precisely what lets the fields interact, and is also why the cap exists.

## Historical refractive profiles contain a caustic fold

Where displacement is steep the sampling Jacobian passes through zero — that fold *is* the
compressed inverted rim image that defines the material. AGSL exposes no per-pixel mip bias over
a recorded layer, and an isotropic bias would blur the tangential direction and destroy the
sharp rim anyway. The mitigations are bounded displacement (the exact-Snell form self-bounds)
and a 1.5px rim guard, not filtering.

This describes the historical material/navigation profiles. The new `GlassProfile.Lens` uses a
monotonic continuous map without that internal fold; it is intended for free magnifiers.

## Desktop evidence covers Windows, not every desktop backend

Atlas has native Windows Direct3D screenshots plus desktop-renderer gesture and optical tests in the
[stabilization record](https://github.com/shayann07/liquidglass/blob/main/review/ATLAS-STABILIZATION.md).
The record labels native captures separately from test-renderer images. Static redraw/submission
timings do not establish presented-frame latency. That record does not cover macOS or Linux.

On Linux, Atlas Studio and the planets app were run on 28 December 2026 on an NVIDIA Tesla T4 under X11, on a
virtual monitor, and under Wayland drawn by the processor ([pictures and limits](https://github.com/shayann07/liquidglass/blob/main/review/atlas/linux-desktop-2026-12-28/README.md)).
On macOS the library has run on one Intel Mac. Not run yet: Apple silicon, a graphics card under Wayland, AMD and
Intel graphics on Linux, and a Linux PC with a physical monitor.

## Containers are chrome at rest

`GlassEffectContainer` runs the measured optics too, but a container has no drag to track, so
its lens formation is fixed at 0: fused bodies get the two-kernel tone, the lift and the
inward rest profile, never the fold. Its pieces also share one `Glass`, so a container cannot
mix roles. Merged glass does not yet have every term of the single-element shader (see
[the material is measured at Tint 0, 50 and 100 only](#the-material-is-measured-at-tint-0-50-and-100-only); #211).

## The measured tone is within a few levels, not exact

Against the phone, same test image, same tools: light in-app glass lands within 6 levels of
the reference at every Tint Amount and the edge profile within 5; dark in-app glass over white
reads 6-11 levels low above the default Tint Amount. The phone's tone responds more to a
brightening neighbourhood than to a darkening one, which a symmetric blur in either sRGB or
linear light does not reproduce; the residual is documented in the measured model's section 11
and in [the calibration study](research/ios27-calibration-study.md).

## The rest lens is measured at one size, and selected per style

The corner lens of chrome at rest has two source maps, selected by `GlassStyle.restMap`.
`GlassRestMap.Legacy`, the constructor's default, is the map that shipped: the ring 0.55 W inside mapped onto
the outer band. `GlassRestMap.Measured` is the resting-corner table fitted in the closeout on
190 display-to-source landmark pairs read off the Photos toolbar's 72 px ends (24 pt on the phone, the library's 24 dp design unit by convention) in both
appearances over both calibration targets; against the same pairs the shipping map is 6-7 px
off at every depth from 6 to 26 px and the table is within 1 px. As fitted it changed only the
resting corner; since 2.0.0 it also replaces the straight-run term (see below). The fully formed
fold, the held-lens family, coverage, padding, normals, dispersion and lighting are untouched, and
formation blends it toward the same fold.
Regular glass uses it by default since 26 October: over the calibration chart it
gives its caps the dark fold iOS shows ([evidence](https://github.com/shayann07/liquidglass/blob/main/review/atlas/inapp-rest-map-2026-10-26/README.md)).

What it does not establish: any other radius. The table is dimensionless in `u = d / W`, so at
another radius the shader evaluates the same curve scaled by the band — an explicit scale
extrapolation, verified for implementation consistency on the JVM and on a Pixel 7 at the
Vitals nav bar's 31 dp corner, not measured against the phone there. The shallow region under
the rim (`d < 6` reference px) is a constant extension of the first knot, also unmeasured. The
width of the blend between an arc and a straight run cannot be seen over vertical stripes; for
the legacy map the library blends over 0.2 R along the edge. Since 2.0.0 the measured map holds
along a capsule's straight runs too, as the Safari lab pill's horizontal stripes show (16 November
stills); that is one element at one radius (R = 71.5 px). Cards and other shapes with smaller
corners keep the corner-only lens, blended over one radius (authored), because the dock's and a resting sheet's straight edges were
measured in place; no non-capsule panel has been measured at rest over lines. Larger arcs (the dock's 126 px ends) did not measure
through the Home Screen wallpaper's warped reference. All three are on the capture list.

Two things the closeout's render comparison also shows and this map does not fix: the library's
interior stripe rendering under the toolbar has less contrast than the phone's, so the landmark
estimator cannot localise the render at depths past about 26 px (a photometry question, not a
geometry one); and the content and container shaders difference the distance field for their
normal where the panel shader uses the closed form, which puts the three within 1.5 px of each
other at a corner rather than within a quarter pixel.

The earlier toolbar fit matches the phone within 4 levels at every slider
position, but over the stripes it was measured on; its opacity and fine share were solved with
the kernels held at the pill's, and a different split (a 230 grey at 0.70 with more fine
detail) fits the same stripes. Over a flat backdrop the two readings differ by up to 15
levels. A capture of a toolbar over a flat region settles it.

## The deforming selector costs several milliseconds a frame under a continuous drag

The opt-in deforming selector (`GlassTabBarStyle.selector`) steps a small constrained body on a
1/240 s clock and composites its ink through one more offscreen layer than the capsule selector
does. Measured on a Pixel 7 against the same scene and the same injected drag, alternated, 30 s
runs: its **median completion latency is 4 to 6 ms higher** than the capsule path's, and its p95
frame cost is higher too. Neither selector meets a 90 Hz budget while a lens is being dragged, and
that part is the baseline's own limitation.

Where the cost is has **not** been established, and an earlier version of this page said otherwise.
The extra time shows up in the animation/frame-callback stage (about +1.2 ms mean), in draw
recording (about +1.0 ms) and in GPU time (about +0.6 ms mean) — so it is not "entirely CPU-side",
and no trace attributes the completion-latency delta to any one of them. The idea that a small
per-frame cost is *amplified* by a pipeline already over budget is a plausible explanation, not a
measurement.

If those milliseconds matter more than the deformation, leave `selector` null.

## The straight-run fold's strength is authored

`GlassStyle.edgeFold` produces the right structure at a straight edge — one fold, page content
appearing twice with opposite orientation, which is what makes text bend into the edge instead of
showing through it — and its turning point and paired-image separation are verified against the
polynomial that defines it. But the strength itself is a design constant. It was not fitted to a
capture, and the reference stills it was compared against are over a different page than ours.

## The tab-bar lens carries its content a frame late while it moves

The lens draws the selected copy of the row through its own optics, pinned to the bar so it
lands on the resting copy; held still — on a tab or between two — the copies coincide. While
the lens is moving the copy inside it lags a frame, so a glyph shows two colours for that
frame. The reference does the same (its content sits 12-20 px toward the lens centre mid-drag
in the iOS 27 recording), so it is left as it is.

## The material is measured at Tint 0, 50 and 100 only

The three-term material ([measured model](research/measured-model.md), section 2e) is measured at
three tints: Tint 50 in the Safari lab and Tint 0 and 100 on the Photos chrome (#208). At the ends it uses
the fitted opacity, the lab lift and the 15.5 dp wide kernel (at every tint), with the fitted detail
share, one-sided term and tone bow. Between the three nodes the values are linear, which is authored;
the held-out tints (29 to 86) were not scored. The ends were fitted on two elements pooled (the Today
pill and the toolbar capsule), and the light white end is clipped, so its slope is not identifiable.

- **6 px stripes.** Over 6 px stripes the toolbar pill reads 6.9 (dark) and 4.5 (light) levels rms from the
  measured stills; 2 px bars read 3.7 and 4.5. The four-tap detail kernel keeps 0, 50, 75 and 85 %
  of 2, 4, 6 and 8 px stripes where iOS keeps 0, 49, 73 and about 100 %.
- **Colour** (#201, section 2f) is measured at Tint 50 only. Its weight follows the one-sided term
  (`detailLift`): at Tint 0 the fitted term makes the weight 1, so the Tint 50 transfer applies there as an
  authored extrapolation; at Tint 100 the term is 0 and the transfer is off (the per-channel tone alone); between
  50 and 100 the weight falls linearly (authored). It works in sRGB: where iOS shows a saturated colour
  outside the sRGB gamut (dark glass over pure red reads 255, 62, 46 in Display P3), the library
  shows the nearest sRGB colour, and the zero channels of such colours read up to 7 levels from iOS.
  The transfer rides on `detailLift`, so a style morphing between the light and dark lab materials
  passes through the per-channel tone at the midpoint, where c is zero. The **rim band**'s outer 6 px
  are measured (#202); its rim light and the gate against the lab stills are open.
- **Merged glass** (`GlassEffectContainer`) draws the same three-term material, colour transfer,
  legibility term, rim fringe, absorbing tint, rotated `softDetail` scatter and `Glass.light` as a lone
  piece (#211). It deliberately leaves out the legacy mirror echo, the per-size tint scale, the tint
  mask, the flip, the Reduce Transparency frost, the touch magnifier and the held paths (listed in
  the container shader's KDoc), and its rim and junction geometry still differ from a lone piece by
  about 3 levels rms.
- **Ports.** The npm HTML/CSS engine and `ports/web` keep their own two-kernel approximation and are
  not ported to the three-term material. The Flutter Dart port carries the change but has not been
  compiled. Every port that carries the three-term material also carries the colour transfer (#201):
  each sets `uChromaGain`, `uChromaSlope` and `uChromaWeight` from the detail lift on every call, zeros
  included, so Qt, which keeps uniforms between calls, never keeps a stale value.

## The detail's sharp axis is assumed to be the element's long one (superseded)

Superseded by #200: the lab stills show iOS keeping the same detail along and across a bar, and the
along-axis term is removed from the shader. The note below is the earlier assumption, kept as record.

The material's fine term was a high-pass along a bar and nothing across it, which is what the
phone appeared to do (measured model, section 2a). Both elements it was measured on were horizontal bars,
so the captures could not say whether the sharp axis was the screen's x or the element's own long
axis.

## The pill's dark contour is not drawn

The phone's pill has a one-pixel dark contour at its outermost pixel. It is not drawn, because
the shader's contour sits 1.5 px inside the edge where the measured bead peaks (measured model,
FINDINGS 21).

## Astra review limits

The shared anchored interaction is documented in [generic interaction](generic-interaction.md).
The nav pose controller and generic material transform remain distinct. Parent-driven
`GlassPressSource.press(point, pullOffset)` now exposes cumulative parent-driven pull; normal
self-interacting controls do not need it. Rim chroma and exact original
pointer timing remain unresolved. The historical/Android endpoint error is 1.4256 code values against a
1.0 limit; the internal 1.5 tolerance is not a strict pass. Separate-input Desktop Calm now measures
0.9569 on the same gate; see [endpoint precision](research/atlas-stabilization.md#endpoint-precision-and-native-clipping)
for its scope and backend costs. Optional glass cards stay off by
default because their measured cost is high. See [implementation status](implementation-status.md).


## Continuous lens and calm response preview

`GlassStyle.clearLens` fixes the free magnifier's internal map discontinuity. It is an authored
elliptical magnifier field, not the measured held navigation profile or a full physical lens simulation.
Its optional foreground pass uses the same source mapping. The factory suppresses dispersion; setting
`dispersion` on this profile does not enable the navigation model's spectral bands.

`GlassInteraction.Calm` and `GlassTabBarStyle.Calm()` use authored input/timing choices. Original
reference videos do not expose finger coordinates; screen-edge travel is tested as an interaction
bound, not claimed as a recovered Apple input gain. Existing expressive presets remain available.

The dependency-free web preview supports the continuous lens only. The separate CanvasKit kit exports
all three production passes, with a high-level clear-lens painter and lower-level material bindings.
Both accept host-supplied backdrops; neither captures arbitrary DOM, protected video or other apps.
Flutter, React Native, Qt Quick and Unity have ports with their own limits (Unity's has run in the editor and in Windows apps, not yet on a phone, a Mac or a console); SwiftUI is not a target. See [porting](porting.md).
