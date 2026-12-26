# Glass on the frame its page appears: 26 December 2026

![Four frames in a row of two tab changes, before and after, dark and light](tab-change.webp)

*Pixel 7, release builds, `screenrecord`, the sample's planets app. In the "before" rows the new page's first frame has no fact card and no
heart; in the "after" rows both are on it. The clock and the search button's resolution differ between the runs; a status bar icon is painted over.*

## What was wrong

The theme draws glass in a layer above the page. An element told that layer about itself after the frame it was composed in, and the layer
was composed before the page was laid out. So new glass was drawn one frame after its page, and glass composed during layout (in a lazy
list or a `BoxWithConstraints`) took a theme change one frame late.

The layer now composes its glass while it is being placed, which is after the page. An element that changes has it composed again in the
same pass.

## How it was checked

- Phone: eight tab changes a build (four dark, four light), every frame of the recordings looked at. Glass was missing for one frame in
  eight of eight before, in none of eight after.
- Desktop: `GlassSameFrameTest` renders a scene one frame at a time. Before the change, new glass was missing from its first frame in five
  of six arrangements, and a theme change was late in the two that compose during layout.

## Limits

- The "after" build also carried other work of the same day (the search button's rim, controls on a sheet).
- Injected taps, one phone, one recording of each appearance. A theme change was checked on the desktop only.
