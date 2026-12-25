# Web demo: cold first visits, 1.1.0 candidate against the deployed main build (#78) - 22 December 2026

**The first visit is shader compilation, and the 1.1.0 candidate makes it slower: its glass shaders are about 10,000
characters longer than the deployed build's, and it took 1.1 to 1.9 times as long to link them in every paired load.**
The machine was never idle, so the seconds below are upper figures, not a clean first-visit time.

## Method

- **Candidate:** revision `94a6c649`, production `:web:wasmJsBrowserDistribution`, served from localhost with gzip and
  `Cache-Control: max-age=600`. **Live:** <https://liquidglass.shayxo.dev/demo/>, deployed by the docs workflow from
  `main` `9effb52b`, over the network.
- `MEASURE_HEADED=1 MEASURE_SHOTS=<dir> node tools/measure_web_demo.mjs <target> 1`, one process per load: a new browser
  and a new profile (cold HTTP and Chrome shader caches), network cache disabled, a visible window at 1280 x 800.
- Chrome 159.0.8154.59, ANGLE (NVIDIA GeForce RTX 3050 6GB Laptop GPU, Direct3D 11), Windows 11, i5-13420H.
- Loads were interleaved, candidate then live, so both saw the same machine.
- `ready` is the page's loader being dismissed after settled frames (the first moment the app is visible). Long tasks are
  the browser's `longtask` entries before `ready`. Link time is `linkProgram` plus the first `LINK_STATUS` query.

## Results (seconds; median, with the range)

| Route and build | loads | `ready` | link time | longest main-thread task | three largest programs (characters) |
| :-- | --: | --: | --: | --: | :-- |
| Atlas Studio, candidate | 10 | 53.7 (36.2-65.8) | 50.4 (34.0-62.6) | 51.6 (34.7-63.6) | 52,087 / 52,724 / 53,295 |
| Atlas Studio, live | 5 | 37.0 (30.6-44.5) | 29.8 (26.3-37.2) | 30.6 (27.0-39.0) | 41,947 / 42,584 / 43,155 |
| `#material3`, candidate | 3 | 50.4 (48.1-51.8) | 45.6 (44.8-48.5) | 31.9 (31.5-34.8) | 52,064 / 52,087 / 53,295 |
| `#material3`, live | 3 | 30.9 (29.6-35.6) | 25.5 (25.0-28.4) | 18.1 (17.7-19.6) | 41,924 / 41,947 / 43,155 |

- **Every load rendered:** the 21 above, each with a screenshot that was looked at (`candidate-atlas.jpg`,
  `candidate-material3.jpg` are two of them), and three earlier candidate loads while the script was being set up.
  No page error, no lost context, no failure state, no hidden tab. The "never renders" report did not reproduce.
- The only console lines were two `WEBGL_debug_renderer_info not enabled` warnings per load, from both builds.
- **Downloads are not the cost.** First paint of the loader 0.3-4.9 s, Wasm started by 0.3-6.8 s. Transferred:
  Skia's `.wasm` 3.28 MB, the app's 1.15 MB, `atlas.js` 97 kB (4.59 MB in all with a fallback font; live 4.57 MB).
  Each `.wasm` was requested once: the preload is reused.
- **The main thread is blocked while they link.** Atlas Studio links them back to back in one task of 27 to 64 s;
  `#material3` in two, of 18-35 s and 9-14 s. The loader cannot change its text during that.
- **GPU:** the GPU process's 3D engine stayed near idle (mean under 2 %); its CPU time about equals the link time. The
  wait is Direct3D's shader compiler on one processor core, not the graphics card. (Windows 3D-engine counter, one
  sample every few seconds, 6 to 30 samples a load.)

## Limits

- **Not an idle machine.** Other sessions' Gradle builds and tests held the processor at about 100 % through every load,
  so absolute times are inflated by an unknown amount. The comparison between the two builds is interleaved, not controlled:
  single pairs differ from 1.1x to 1.9x.
- The live build came over the network and the candidate from localhost. This changes download time, not link time.
- One machine, one browser. No Firefox, Safari, phone or idle-machine figure. Whether the demo alone makes a machine lag
  (the report on 18 November) is still not answered: the machine was already saturated.
- The earlier 11-17 s (7 November) was an AMD integrated GPU with shaders of about 40,000 characters; it does not compare.

## What changed

The loader's text promised "a few seconds on a laptop". It now says a first visit can take a minute or more and that
the page may not respond meanwhile. No shader, optics or download change. The measuring script gained the headed,
long-task, link-time, backend and GPU-process readings used here; its default mode (screenshot polling) was not run
again after that.

The new text was not seen on screen that day. It was on 25 December, the first text and the slow-download one:
[screenshots](../web-cold-load-2026-12-25/README.md#the-loaders-texts).

## What would make it faster (not done)

1. **Shorten the candidate's glass programs**, or keep optional features out of the programs the opening frame needs. The
   candidate added about 10,000 characters to each of the three material programs.
2. **Link one material program instead of three variants.** The three are 85-95 % of the link time.

   To check first for either: Direct3D's compiler inlines every call (commit `94a6c649` cut the outline's call sites
   from thirteen to nine to stop it running out of stack), so fewer call sites may save more than fewer characters. Not
   measured.
3. Either change touches the optical path and every port, so it needs its own design and a pixel-identity gate against the
   desktop renders.

Brotli would take the transfer from 4.65 MB to 3.58 MB (`brotli` quality 11 over the built files, against gzip level 6).
GitHub Pages cannot serve it; it needs a CDN or another host. That saves about 1 s on a 9 Mbit/s link and nothing
against a 30-60 s compile.

## Reproduce

```
cd ports/web && npm ci && cd ../..
./gradlew :web:wasmJsBrowserDistribution
MEASURE_HEADED=1 MEASURE_SHOTS=<dir> node tools/measure_web_demo.mjs apps/web/build/dist/wasmJs/productionExecutable 1
```

`raw/interleaved-cold-loads.txt` is the script's output for the 21 loads.
