# Unity on Windows, 28 December 2026

Windows 11, Intel UHD Graphics 630. Package code from p9/frost at f843b365. "13 taps" is that code as it is; "24 taps" is
the same code with the wide tone kernel of 24 taps turned per pixel. The package has the 24 taps since later that day.

## Windows players (6000.7.0f1, Linear, release, Mono, 24 taps)

| Pipeline | Direct3D 11 | Direct3D 12 | Largest difference to the editor's Built-in picture |
| :-- | :-- | :-- | :-- |
| Built-in | draws, upright | draws, upright | 1 of 255 levels |
| URP 17.7.0 | draws, upright | draws, upright | 5 of 255 levels |

Each player was started once on each API. No errors in Player.log, and no pixel outside the glass changes when it is switched
on. Pictures: [player-builtin.webp](player-builtin.webp), [player-urp.webp](player-urp.webp), both on Direct3D 11.

## Older versions with 13 taps (Linear, Direct3D 11)

| Unity | Built-in | URP |
| :-- | :-- | :-- |
| 6000.3.31f1 (LTS) | 7 of 7 cases | 17.3.0: 7 of 7 cases |
| 2022.3.62f3 (LTS) | 7 of 7 cases | 14.0.12: 7 of 7 cases |

No pixel changes outside the glass, a saved scene reopens with its glass, and the two versions' pictures are identical.
[older-versions-seven-cases-13-taps.webp](older-versions-seven-cases-13-taps.webp), scaled down: 2022.3 Built-in, 2022.3 URP,
6000.3 Built-in, 6000.3 URP from top to bottom; quad, camera canvas, world canvas, rotated, scaled, 4x MSAA, 1600x720 from left
to right.

## The planet scene (6000.7.0f1, Built-in, Linear, 1280x900)

[planet-13-taps.webp](planet-13-taps.webp) and [planet-24-taps.webp](planet-24-taps.webp). The layout of the Qt picture with this
project's own Jupiter. The bar has `tintAmount` 80, as in Qt; the card has the default 50. With 13 taps, faint steps show beside
the planet's edge under the card.

## The wide tone kernel: 13 fixed, 64 fixed and 24 turned taps

Built-in on 6000.7.0f1, real size: `bar-*.webp`, `card-*.webp`; [enlarged four times](enlarged-4x-13-64-24.webp), 13, 64 and 24 from
left to right; and `moving-*.mp4`, 60 frames at 60 a second, all three compressed with the same settings. Compression softens
the grain of the 24 turned taps, so judge it on the lossless clip, which is kept outside the repository (13.5 MB), or on the
stills. [readme-1600x1000.webp](readme-1600x1000.webp) has 24 taps.

## A Linear project before and after the colour conversion

[linear-bar-before.webp](linear-bar-before.webp), [linear-bar-after.webp](linear-bar-after.webp). The first has 13 taps, the second 24.

## Qt Quick 6.12.1

The version whose blurred taps are laid over the backdrop colour. All nine `--grab` checks pass on the four backends.

| Backend | Frame at 412x860, glass on | Glass off |
| :-- | :-- | :-- |
| Direct3D 11 | 5.25 ms | 5.45 ms |
| Direct3D 12 | 5.25 ms | 5.42 ms |
| OpenGL | 5.22 ms | 5.48 ms |
| Vulkan | 5.30 ms | 5.39 ms |

Medians while scrolling, vertical sync off. The glass is not what limits these frames, so this is not its GPU cost.
[qt-bar-scrolling.webp](qt-bar-scrolling.webp): the bar on Direct3D 11, Direct3D 12, OpenGL and Vulkan from left to right, every
seventh of 40 frames at 2 pixels a frame. From one frame to the next the glass under the text changes by 5.0 levels a pixel (5.7
on Direct3D 12), against 9.0 with the sharp taps. Its mean brightness moves by up to 3.6 levels in one frame (2.7 on Direct3D
12), against 1.6 with the sharp taps.

## Files

The planet and player pictures are WebP at quality 95; every other picture is lossless WebP.

## Not checked

Android, macOS, Linux, WebGL and console players; IL2CPP; players of the older versions; Gamma players; any other GPU; the grain
and the Qt brightness changes judged by eye in motion.
