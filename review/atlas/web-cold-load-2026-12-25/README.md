# Web demo: a smaller program for glass without a body, and the loader's texts on screen (#78) - 25 December 2026

## The loader's texts

| First text (1.1 s after navigation) | Slow download (from 6 s, app not started) |
| :-- | :-- |
| ![The loader's first text](loader-first.png) | ![The loader's slow-download text](loader-slow-download.png) |

*The loader of the web demo, built from `fb5b80a0` (`:web:wasmJsBrowserDistribution`). Playwright's Chromium headless shell
156.0.8078.4 on Windows 11, 960 x 600, `page.screenshot`. The page came from localhost with the script and both `.wasm`
files held back, so the page's own six-second timer changed the text; nothing on the page was edited. Both fit without clipping.*

Limits: one window size, one browser, no phone. The loader is HTML, so no WebGL backend is involved.
