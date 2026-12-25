# apps

The apps built from the library. Their Gradle paths are unchanged by the move here on 20 October 2026
(`settings.gradle.kts` points `:sample`, `:desktop` and `:web` at these folders), so every
`./gradlew :desktop:run`-style command still works. Records written before that date call them
`sample/`, `desktop/` and `web/`.

| Folder | Gradle | What it is |
| :-- | :-- | :-- |
| [`sample`](sample) | `:sample` | the Android sample: the planets app (its first screen, all `liquidglass-material3`), Atlas Studio's Loupe screen, and the deterministic device fixtures |
| [`desktop`](desktop) | `:desktop` | Atlas Studio on the desktop JVM, and the replay and capture harnesses (`:desktop:phoneReplay`) |
| [`web`](web) | `:web` | the same app on Compose for web (Wasm): the [live demo](https://liquidglass.shayxo.dev/demo/) |

`apps/sample/src/main/kotlin/shared` holds the scenes all three share, and `apps/sample/src/main/assets/planets` their planet pictures.
The web demo opens on the planets app, with Atlas Studio at `#atlas`; the desktop opens on Atlas Studio (`-Patlas.app=planets` for the other).
