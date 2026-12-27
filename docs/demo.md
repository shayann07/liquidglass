---
description: "Try LiquidGlass in your browser: the Compose Multiplatform demo running on WebAssembly, with glass over a planet you can swipe."
---

# Live demo

The planets app, built only from `liquidglass-material3` (see the [Material 3 guide](material3.md)), running in your
browser: Compose for Web (WebAssembly) drawing the same production shaders as Android and desktop. Swipe or drag from
planet to planet (the mouse wheel and the arrow keys work too), tap the card for its facts and moons, and use the round
button to search. The settings button on Moons and Saved changes the theme. The planets are our own renders, not photographs.

<iframe loading="lazy" src="https://liquidglass.shayxo.dev/demo/" title="Planets live demo" style="width:100%;height:720px;border:0;border-radius:16px;"></iframe>

[Open the demo full screen](https://liquidglass.shayxo.dev/demo/).

## Atlas Studio

Glass over a scene that keeps moving. Tap, hold and drag the tab bar; drag the magnifier; hold and pull the card.

<iframe loading="lazy" src="https://liquidglass.shayxo.dev/demo/#atlas" title="Atlas Studio live demo" style="width:100%;height:720px;border:0;border-radius:16px;"></iframe>

[Open Atlas Studio full screen](https://liquidglass.shayxo.dev/demo/#atlas). It needs a browser with
WebAssembly garbage collection (current Chrome, Edge, Firefox and Safari 18.2 or later).

## First load

A first visit downloads about 4.5 MB (gzip), three quarters of it Skia's WebAssembly runtime, and then
compiles the glass shaders for your graphics card. In Chrome and Edge on a computer that now happens in the background while the
loader counts the parts, so the page keeps responding: the longest freeze fell from 11-35 s to 0.4-1.4 s on one laptop. The wait itself was 10 to 22 s there, shorter
than before for Atlas Studio and about the same for the Material 3 demo ([measurements, and where they miss their own rule](https://github.com/shayann07/liquidglass/blob/main/review/atlas/web-link-ahead-2026-12-27/README.md)). A repeat visit takes 1 to 3 s. Firefox gains nothing from
this, and Safari and phones still compile as the page starts; they were not measured. A browser without WebAssembly garbage collection,
a failed download or a lost graphics context is reported on the page instead of leaving it black. The
two demos above load lazily, as each approaches the viewport (`loading="lazy"`, a hint the browser
may start early). Both WebAssembly files start downloading with the page rather than after its script
has loaded: on an emulated 4G connection Skia's runtime was loaded and drawing (its first WebGL context)
about 0.3 s sooner. The time until the app is usable was not measured. Browsers that cannot run the
demo download nothing.
The loader's first text says a first visit downloads and compiles and later visits are faster; after 6 s it names the wait: downloading, or (once the app has started) compiling shaders. Measurements:
[where the time goes](https://github.com/shayann07/liquidglass/blob/main/review/atlas/web-demo-shader-compile-2026-11-07/README.md),
[loader and failures](https://github.com/shayann07/liquidglass/blob/main/review/atlas/web-demo-load-2026-10-20/README.md),
[preloading](https://github.com/shayann07/liquidglass/blob/main/review/atlas/web-demo-load-2026-10-24/README.md).
