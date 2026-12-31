# The last changes for 2.0.0, before and after (31 December 2026)

**How these were drawn.** Our components only, rendered by the library's desktop renderer on a Linux machine. No iPhone picture and no phone capture is
among them. *Before* is the branch point of these changes, `97de60ea`; *after* is the same code with the change named below.

**Limits.** Desktop renders show what changed. They do not show how close it is to iOS, and nothing here was checked on a phone.

## Glass cards under a top bar

Page glass in a `Scaffold` now fades out under a top app bar (commit `743d49e7`). Top to bottom: a small bar over glass cards, dark and light; a medium bar,
dark; a large bar, light. Before, a card lay over the title or covered it. The page's own colour is what the title then lies on: in the light pair it is a
dark ground under dark lettering.

![Titles over glass cards, before and after](title.png)
