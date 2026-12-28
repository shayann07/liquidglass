# The web demo on an iPhone no longer stops when a sheet opens (28 December 2026)

![The planets page, its sheet, and the Saved tab after the sheet closed](page-sheet-saved.webp)

**The fault.** Readable text reads the page behind a sheet, a menu, a dialog or the open search. On the desktop and the web that reading was
drawn on the CPU, and it included the page's own glass. A desktop browser went more than 400 s without a frame after the first sheet; on the
iPhone the app stopped for good.

**The fix.** On the desktop and the web the reading leaves the glass out and works out its colour instead (`GlassPageProbe`). A panel's shader
also runs for the panel's own layer now, not for the whole window. Android reads the page as before.

**Checked on an iPhone 13 (iOS 27.4, Safari),** a production build of revision `5f09892b`, scripted touches, 28 December:

- The page opened under an address Safari had not seen before. Then: the planet's sheet five times, the Saved tab, its menu, a dialog, and the
  search with typed letters. The app answered to the end. The build before the fix stopped after the first tap on the card.
- With one tab open the sheet is up about 0.7 s after the tap, in three pictures, so its opening does not look smooth yet.
- With four older demo tabs still open in Safari the same sheet took about 3 s, and taps meanwhile were lost. A demo tab in the background
  should cost nothing; that is still to be fixed.

**Desktop browser** (RTX 3050 laptop, busy, revision `770ac251`): the longest gap after the first sheet is 350 ms, after opening the search 133 ms.

**What it changes in colour.** `GlassProbeOnCpuTest` compares 144 text and accent colours on sheets, menus, dialogs and search with those the old
reading gave; once, on 28 December, 216 with two more greys as the page. Of the 216, twelve accents differ, at most 1.17 to 1 apart, and no text colour does. On the glass as drawn, text reads at least 4.75:1 and accents at least 4.5:1.

**After the review** two mistakes in this reading were put right, both only on the web and the desktop. What each piece of glass lies on was found
anew for every piece above it: 25 pieces on each other under a sheet ran out of memory, and now each is looked at once (0.2 s for that whole
test). And glass lying on a sheet took the sheet twice: an accent there was 1.05 to 1.07 to 1 from the one that drawing gives, now 1.01. The 144 colours
above did not change. The later revision was opened in Edge in both themes (sheet, menu, dialog, search); the iPhone ran `5f09892b`.

**On Android** the reading is unchanged. The sample at `5f09892b` was run on a Redmi Note 13 in the dark theme: sheet, menu, dialog and search work, as fast as before.

**Limits.** Dark theme only on the phone. The pictures are frames of an HDR screen recording, turned into sRGB, cut to the page and scaled down.
