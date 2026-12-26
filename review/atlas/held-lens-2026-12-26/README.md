# The dark tab bar's held lens against the iPhone (#247): 26 December 2026

`GlassTabBarStyle.Calm()`, dark, against the iOS recordings docs/2, LOLL8185 and IMG_6756 and one take of 18 November whose finger is known.
All lengths are pixels at 3 px per dp; the bar is 834 x 186, its resting pill 285 wide. The recordings are private: only our renders and the
numbers are here. "Before" is `733d1000`. Not checked on a phone. Compose only: the ports have neither the shaders nor the motion yet.

"Model" marks a figure from a script port of the selector's motion, played with the recording's inferred finger; "render" one read from desktop GPU
replays of the sample's phone scene. iOS's figures are measured; our constants are authored against them.

## 1. Dark crescents along the bar's edge

While the lens is held, the page's black shows between its rim and the bar's edge as two dark crescents. Ours ran on and ended in straight cuts;
iOS's close in a curl. Twelve rows under iOS's crown all show the page row 2 px inside the rim, so the lens's source depth levels off there.

| At half the bar's grey | iOS | Before | After |
| :-- | --: | --: | --: |
| Crescent width, LOLL8185 24.38 s (render) | 182 | cut straight | 168 |

An earlier reading, at another level, gave 205-210 for iOS and 233-245 for ours.

## 2. The lens in motion

| | iOS | Before | After | |
| :-- | --: | --: | --: | :-- |
| Size in a fast scrub, docs/2 19.4-21.9 s | 364 x 189 | 390-430 x 146-168 | | measured, model |
| Width and height over it, rms difference | | 58 / 44 | 8 / 7 | model, 22 frames |
| Let go moving onto the middle tab, 6.79 s: left / right edge, rms | | 18.7 / 14.2 | 8.1 / 4.0 | model |
| Thrown at an end: how far the trailing edge passes its rest | 31-38 | 42-43 | 38-40 | model, 16 throws |
| Height after a stroke, LOLL8185 21.4-22.1 s | 207, 225, 219 | flat | peak 221 | model |

- The older rule, a lens that flattens with speed, came from one frame whose lens stands 10-14 px below the bar's middle. The likely cause is
  a finger that had left the bar downwards. How iOS's lens answers a finger below the bar cannot be read from these recordings.
- Three quick throws (docs/2 8.62, 10.99 and 24.06 s) and 15.77 s stay 9-16 px rms off.
- Of the four releases named for the middle tab only docs/2 6.79 s is one: at JGEY2190 13.39 s the page changes under it, at 24.40 s the lens goes
  on to the left end, and at IMG_6756 50.36 s it is still held.

