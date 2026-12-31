# The last changes for 2.0.0, before and after (31 December 2026)

**How these were drawn.** Our components only, rendered by the library's desktop renderer on a Linux machine. No iPhone picture and no phone capture is
among them. *Before* is the code without the change, *after* with it.

**Limits.** Desktop renders show what changed. They do not show how close it is to iOS, and nothing here was checked on a phone.

## Glass cards under a top bar

Page glass in a `Scaffold` is blurred and faint under a top app bar, as content is on iOS 27.4: .25 of its strength in the dark, .17 in the light.
A small bar over glass cards, scrolled, light and dark, drawn at commit `26ab6ecf`. Without the change the first card lies over the title in full.

![Titles over glass cards, light and dark](title.png)
