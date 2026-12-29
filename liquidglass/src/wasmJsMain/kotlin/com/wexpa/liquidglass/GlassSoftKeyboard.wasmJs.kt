package com.wexpa.liquidglass

import kotlin.js.js

/** An unseen field takes the focus within the tap and is gone a second later; Compose's own field takes it over from there. */
internal actual fun glassExpectTyping(): Unit = js(
    """(function () {
        var held = document.createElement('input');
        held.setAttribute('aria-hidden', 'true'); held.autocomplete = 'off';
        held.style.cssText = 'position:fixed;left:0;top:0;width:1px;height:1px;border:0;padding:0;opacity:0;font-size:16px;pointer-events:none';
        document.body.appendChild(held); held.focus({ preventScroll: true });
        setTimeout(function () { held.remove(); }, 1000);
    })()""")
