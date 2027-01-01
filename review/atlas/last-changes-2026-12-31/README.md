# The last changes for 2.0.0, before and after (31 December 2026)

**How these were drawn.** Our components only, rendered by the library's desktop renderer on a Linux machine; the last one is filmed on a phone. No iPhone
picture is among them. *Before* is the code without the change, *after* with it.

**Limits.** Desktop renders show what changed. They do not show how close it is to iOS, and only the last section was checked on a phone.

## Glass cards under a top bar

Page glass in a `Scaffold` is blurred and faint under a top app bar, as content is on iOS 27.4: .25 of its strength in the dark, .17 in the light.
A small bar over glass cards, scrolled, light and dark, drawn at commit `26ab6ecf`. Without the change the first card lies over the title in full.

![Titles over glass cards, light and dark](title.png)

## Hold a menu's button, slide, lift

[`hold-and-slide-pixel7.mp4`](hold-and-slide-pixel7.mp4): the sample app at `10573d7d` on a Pixel 7. One injected touch goes down on the settings button, the menu opens
under it after 0.2 s (authored), the touch slides on to "Atlas Studio", whose row lights up, and lifting opens it. Recorded by the phone at half its resolution, the status
bar cut off. The finger is not drawn. In this menu only the last row is an item; the switches and the slider above it take no light.
