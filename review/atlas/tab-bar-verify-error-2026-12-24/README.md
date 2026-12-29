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
- Whether apps built from the published 1.0.0 are affected was not known then (see [29 December](#which-d8-versions-29-december)). A release build of `main` from 18 November,
  whose method had 9222 code units and 263 registers, ran on the Pixel 7.
- Frame timing after the split is not measured (#100).
- **The tablet (Android 14), where the fault was first seen, has not run the split build**: it was away.
- The glass modifier's draw function still has 394 registers (5119 code units). No device has refused it, but it is in
  the range where this fault appeared.
- The dexer fault is not reduced to a small case.

## Which D8 versions (29 December)

An app is dexed by its own Android Gradle Plugin, not by ours. So the classes were given to other D8 versions, alone and without the app, and
[a script](dex_flow.py) followed every method's registers for a float that an `if` tests as a number.

**It finds the known fault:** in the crashing release build of e1222adc it reports one method, at the instruction Android names; in a good
build (116,000 methods) it reports none.

| Classes | D8 | Result |
| :-- | :-- | :-- |
| The tab bar of e1222adc | 8.13.19, 9.0.32, 9.4.24 to 9.4.34 (five), 9.5.21 to 9.5.29 (four) | fault |
| The same | 9.4.36, 9.4.37, 9.4.38, 9.5.31 and every later version tried (eight) | none |
| This library and `liquidglass-material3`, today | fourteen from 8.7.18 to 9.7.0-alpha04 | none |
| The published 1.0.0 of both | the same fourteen | none |

The library's rows are release builds for `minSdk` 24 and 33 and debug builds for 24. R8 commit
[`c2ca194d`](https://r8.googlesource.com/r8/+/c2ca194d4a3a43c7f5020f48b89a896ee37d34fa) (b/582226640), a register allocator fix, came with 9.5.31; that it is
what cures this method is **inferred** from the version and its description. The fault was therefore not reported. AGP 9.5.3 carries D8 9.5.29, so the
method stays split.

**Limits:** the script knows this one kind of fault and does not follow exceptions or switches, so it can miss one; "none" does not mean that Android accepts the class: only a device, or its `dex2oat`, says that.
R8 was not run. 9.4.35 and 9.5.30 are not in Google's Maven repository.
