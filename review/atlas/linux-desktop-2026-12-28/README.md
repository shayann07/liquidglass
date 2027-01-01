# Atlas Studio, the planets app and Qt on a Linux desktop (28 December 2026)

Real windows on a Linux desktop, for issues [#67](https://github.com/shayann07/liquidglass/issues/67) and
[#75](https://github.com/shayann07/liquidglass/issues/75). Our captures, source revision `6773177f`.

| Picture | Window | Drawn by |
| :-- | :-- | :-- |
| `x11-atlas-dark.webp`, `x11-atlas-light.webp` | Atlas Studio, X11, openbox | the card, OpenGL |
| `x11-planets.webp` | the planets app, X11, openbox | the card, OpenGL |
| [`planets-x11.mp4`](planets-x11.mp4) | the planets app on 31 December (`fabb4b6e`), filmed from the X server at 60 pictures a second while a script moves the mouse | the card, OpenGL |
| `wayland-atlas.webp` | Atlas Studio, Weston through Xwayland | the processor (Skiko's software renderer) |

![Atlas Studio in its dark theme on a Linux desktop](x11-atlas-dark.webp)

![Atlas Studio in its light theme on a Linux desktop](x11-atlas-light.webp)

## How it was made

- A rented Linux machine (Ubuntu 24.04) with an NVIDIA Tesla T4, driver 580.82.07.
- NVIDIA's own X server ran on the card with a virtual monitor of 1600x1200 at 60 Hz. The window manager is openbox.
- For Wayland, the Weston compositor ran on the same machine. The app reaches it through Xwayland, as every Skiko app does.
- The pictures are taken from the X server and from Weston, not from inside the app.

## Result

- The glass, the page behind it, icons and text draw correctly under both, in the light and the dark theme.
- The Qt Quick example also ran: under X11 on the card with OpenGL, under Wayland on Mesa's software driver.
- Under Wayland no window reached the card on this machine: Skiko could not make an OpenGL context there and changed to its
  software renderer by itself.

## Limits

- The monitor is virtual. Nobody has looked at this on a physical screen.
- Not run: a graphics card under Wayland, AMD or Intel graphics, scaling other than 100 %, GNOME or KDE.
- These pictures and the film say nothing about speed.
