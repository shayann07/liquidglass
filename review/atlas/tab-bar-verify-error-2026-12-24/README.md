# Release builds crashed where a tab bar was shown (#249) — 24 December 2026

A release build of the 1.1.0 candidate's sample died on the first screen with a `GlassTabBar`:

```
java.lang.VerifyError: Verifier rejected class com.wexpa.liquidglass.GlassTabBarKt:
  GlassTabBar$lambda$7$5(...) failed to verify: [0xEEB] type Float unexpected as arg to if-eqz/if-nez
```

| Device | Before the split | After the split |
| :-- | :-- | :-- |
| Huawei JKM-LX1 (Kirin 710), Android 9 (API 28) | crashes on all three screens | runs on all three |
| G-Tab C30 (Unisoc T606, Mali-G57), Android 14 (API 34) | crashes | not run yet |
| Pixel 7, Android 17 (API 37) | crashes on all three screens | runs on all three |

"Before" is `main` at e1222adc on the Pixel 7 and the 1.1.0 candidate f17340a5 on the other two (the same method, 9478 code
units and 276 registers in both); "after" is this change on top of `main`. All are `:sample:assembleRelease` (AGP 9.5.1, D8 in
release mode, no R8). On the Huawei the installer's own compiler (`dex2oat`) also reports the fault while installing, for this method and no
other in the app. The three screens are the sample's `TabBarFixtureActivity`, `PhoneActivity` and `MaterialShowcaseActivity`.

![The split release build on Android 9: Calls, a tap to Contacts, a drag to Keypad, and the Material 3 showcase](android9-after.png)

*Our captures: `adb exec-out screencap` of the split release build on the Huawei; the bottom 620 px of the screen, scaled to
half. Calls at rest, Contacts after a tap, Keypad after a drag, and the showcase. Android 9 has no runtime shaders, so
this is the stand-in, not the glass.*

![The same four states on the Pixel 7, with the shaders](pixel7-after.png)

*The same on the Pixel 7, the shader path: the bottom 620 px of the screen, scaled to half.*

## Cause

The library's JVM bytecode is correct. The method was the content of the bar's `BoxWithConstraints`: the whole bar in one
lambda. In its dex, one register is passed to a function as a float (the bar's height) and then tested as a boolean
(`motionEnabled`). Android's verifier refuses such a method, and with it the whole class. Debug builds ran: there
the same method takes 347 registers and 12149 code units, so D8 very likely keeps apart the values that share a register
in release mode (the debug dex was not disassembled).

## The fix

The body is split into small functions, with the code moved and not rewritten. Sizes from `dexdump` of the release APK
(the first two columns) and from the class file:

| Largest methods of `GlassTabBarKt` | code units | registers | bytecode bytes | locals |
| :-- | --: | --: | --: | --: |
| before: the bar's body | 9478 | 276 | 16261 | 273 |
| before: the lens | 1894 | 133 | 3106 | 132 |
| after: `ItemCell` (not changed here) | 1711 | 47 | 3527 | 88 |
| after: `GlassTabBarCapsuleSelector` | 1487 | 44 | 2852 | 164 |
| after: `glassSelectorMaterial` (not changed here) | 1396 | 217 | | |
| after: `GlassTabBarLens` | 1306 | 116 | | |

The old method was also over the 8000 bytes above which HotSpot never compiles a method, so on desktop the bar's body
always ran interpreted. `GlassTabBarMethodSizeTest` fails if any method of the bar passes 8000 bytes or 200 locals.

## Nothing else changed

- **Replay, pixel for pixel.** One script of three taps, a drag from the first tab past the last one and over the search
  button, a flick, a tap retargeted 100 ms in and a still hold, rendered by the desktop replay (Direct3D, 60 frames a
  second) from `main` (e1222adc) and from this commit:

| Style | Frames | Identical |
| :-- | --: | --: |
| Calm, dark | 553 | 553 |
| Calm, light | 553 | 553 |
| Measured | 553 | 553 |
| V3 | 553 | 553 |

- **Tests.** The 22 classes of the tab bar, its taps, throws and replays (161 tests), the seven others that draw a tab bar (25) and the
  Material 3 suite (47). No expectation changed and no assertion failed. Seven tests ran past their time limits on a loaded
  machine: two passed when run again alone, and five passed in 314-534 s with a longer limit in a local run. `main` ran past the
  limit in the two of those five that were tried on it. The rest of the library's suite was not run.
- The public API dump is unchanged (`checkKotlinAbi`).

## Limits

- Small method sizes make this fault unlikely; they do not prove that a verifier accepts the class. Only a launch does.
- Whether apps built from the published 1.0.0 are affected is not known. A release build of `main` from 18 November,
  whose method had 9222 code units and 263 registers, ran on the Pixel 7.
- Frame timing after the split is not measured (#100).
- **The tablet (Android 14), where the fault was first seen, has not run the split build**: it was away.
- The glass modifier's draw function still has 394 registers (5119 code units). No device has refused it, but it is in
  the range where this fault appeared.
- The dexer fault is not reduced to a small case or reported upstream.
