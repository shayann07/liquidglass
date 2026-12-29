# Frosted panels blur the page less far on the desktop and the web (28 December 2026, #262)

![A dialog over the Moons list, dark and light, before and after](dialog.webp)

![The open search over the first page, dark and light, before and after](search.webp)

**The fault.** A panel's frost was chained ahead of its shader on the desktop and the web, and so it also blurred the quarter-size copy of the page
that the glass takes its tone from. There it reached four times as far as on Android.

**The fix.** The frost is worked into the recording of the page on every platform. A dialog and the open search now show what lies behind them a little
more clearly; a sheet changes by at most 15 of 255 levels at any place, the card on the first page by at most 26. The sample's menu is the same to the last bit: its glass has no such copy.

**How the pictures were made.** The sample's phone pages (390 x 844 dp, density 2) with production shaders on Linux with OpenGL (Tesla T4), one frame
each. Before: `730e275b`. After: `fd578ef7`, which differs from it by this fix only. The full set was 38 pages; where a page has neither a
frosted card nor panel the two are equal.

**Limits.** Not a picture of a phone or of Safari. That Android's glass did not change was read from the code and the unit tests, not photographed.
