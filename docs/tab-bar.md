---
description: "The iOS tab bar in Compose: a selection that becomes a lens you can drag and throw, a search button, and motion fitted to iOS recordings."
---

# Tab bar

`GlassTabBar` is iOS's floating tab bar. The selected tab sits on a dark or light pill. Hold it and the pill turns into a glass lens that you
can drag along the bar or throw to another tab.

<p align="center">
  <img src="https://raw.githubusercontent.com/shayann07/liquidglass/main/docs/assets/planets-neptune-held.jpg" width="240" alt="The sample app with the tab bar's selection held and lifted into a lens">
</p>

```kotlin
// Anywhere inside the app's LiquidGlassTheme { … }
Box {
    Content()

    GlassTabBar(
        itemCount = tabs.size,
        selectedIndex = selected,
        onSelected = { selected = it },
        modifier = Modifier
            .align(Alignment.BottomCenter)
            .padding(horizontal = 14.dp)
            .shadow(15.dp, RoundedCornerShape(percent = 50), clip = false),
    ) { index, isSelected ->
        TabLabel(tabs[index], color = if (isSelected) accent else resting)
    }
}
```

What to know before you use it:

- **Change only the colour** between `isSelected = false` and `true`. The row is drawn twice, once on the bar and once inside the lens, and the
  two must line up.
- **Put no click handling on a tab.** The bar owns the gesture and calls `onSelected`.
- **Give the shadow `clip = false`.** The held lens is taller than the bar.
- **Put a `LiquidGlassTheme` above it.** The bar refracts what the theme records. Without one it draws a plain surface and logs a warning.

With Material 3, [`NavigationBar`](material3.md) from `liquidglass-material3` is this bar with Material's names.

## What it does under a finger

- **Tap:** the pill travels to the tab as a clear bubble and is a pill again when it lands. The icons do not move.
- **Hold:** the bar grows a little and lights up, and the pill swells into a lens slightly taller than the bar.
- **Drag:** the lens follows the finger and keeps its shape. Tabs change colour where the lens covers them.
- **Let go or throw:** the lens carries on to a tab and settles there. `onSelected` is called once, on release. At the bar's end it is squashed and
  springs back.
- **Pull away from the bar:** the bar follows a few pixels, 14 at most.

The motion is internal and needs no tuning.

## Choosing a style

| Style | What it is |
| :-- | :-- |
| `GlassTabBarStyle.Calm(dark)` | The default. iOS 27's tab bar, dark or light; it follows the theme's appearance. |
| `GlassTabBarStyle.CalmClear(dark)` | The same, with WhatsApp's darker resting pill in light appearance. |
| `Measured()`, `Dark`, `Ios27`, `V3()`, `CalmRecordedSpace()` | Earlier fits, kept for apps that use them. [More](#the-measured-bar) |

A style is a data class: start from one and `copy` what you need.

How clear the bar is comes from the theme, not from a style: `LiquidGlassTheme(clarity = 0.5f)`, where 0 is regular glass and 1 clear
([the scale](getting-started.md#regular-clear-and-between)). The bar, its search field and the button beside it follow. The bubble that marks the selection is clear glass at
every step, so it stays the same, and so does the pill at rest. A bar you give a `style` keeps that style's glass whatever the theme says.

## The bar's glass

The bar is the same measured glass as `GlassStyle.toolbar`: it lets the page's colour through and bends its tone as iOS's does. How close it is
in the dark appearance, in display levels of 255 on a desktop render:

| At rest | iOS | `Calm()` |
| :-- | --: | --: |
| Over flat pages 0 / 10 / 23 / 28 | 32 / 43 / 54 / 58 | 32 / 42 / 54 / 59 |
| Over a blue card (R / G / B) | 116 / 167 / 219 | 122 / 170 / 220 |
| Over an orange card (R / G / B) | 209 / 162 / 79 | 211 / 164 / 85 |

Before 2.0 `Calm()` let less of the page through and `CalmClear()` was the clearer bar. It is not clear glass in the sense of `clarity`. [Pictures and method](https://github.com/shayann07/liquidglass/blob/main/review/atlas/tab-bar-material-2026-11-18/README.md).

## Light appearance

Without a `style` the bar follows the theme, so a light theme gets `Calm(dark = false)`: a white glass bar with a thin dark outline just
outside it, a faint shadow, a grey pill and a clear lens. A style you pass yourself follows neither the theme's appearance nor its clarity. `CalmClear()` and `Calm()` are
dark unless you say otherwise, so write `CalmClear(dark = isSystemInDarkTheme())`, or whatever your theme goes by.

<p align="center"><img src="assets/planets-uranus-light.jpg" width="300" alt="The sample app in the light theme: Uranus above a white glass tab bar"></p>

*Our render on the desktop. How it was compared with iOS:
[outline](https://github.com/shayann07/liquidglass/blob/main/review/atlas/light-outline-2026-12-25/README.md),
[held lens](https://github.com/shayann07/liquidglass/blob/main/review/atlas/light-rows-2026-12-26/README.md).*

A bar keeps its own appearance over any page. A dark bar over a white page stays dark glass with light labels, as on iOS.

## Tabs on set slots

The tabs share the bar equally. Some iOS bars instead put them a fixed distance apart, wider than an equal share, and pull the two end tabs
in to where their pill fits. `slotWidth` does that:

```kotlin
GlassTabBar(
    itemCount = 5, selectedIndex = selected, onSelected = { selected = it },
    style = GlassTabBarStyle.Calm().copy(slotWidth = 71.5.dp, pillWidth = 78.dp, pillInset = 4.dp),
    modifier = Modifier.width(348.dp),
) { index, isSelected -> Tab(index, isSelected) }
```

Those are WhatsApp's numbers: its widest label plus 8 dp. The App Store uses 64 dp. The pill, the lens, the touch areas and the drag all follow.

## A neighbouring control: the search button

iOS puts a round search button beside the bar. It is glass of its own, and while the bar is held the two join through a liquid neck. Describe the
button with `trailingAccessory`, and lay it out yourself:

```kotlin
val link = rememberGlassAccessoryLink()
Box {
    GlassTabBar(
        itemCount = 3, selectedIndex = selected, onSelected = { selected = it },
        trailingAccessory = GlassTabBarAccessory(size = 62.dp, gap = 8.dp, link = link),
        modifier = Modifier.offset(x = 21.dp).width(278.dp),
    ) { index, isSelected -> Tab(index, isSelected) }

    // 21 + 278 + 8 dp: the gap beyond the bar's end, centred on it.
    Box(
        Modifier.offset(x = 307.dp).size(62.dp)
            .glassEffect(
                Glass.TabBar.interactive(
                    response = GlassInteraction.Pullable.copy(pullShape = GlassPullShape.Free, pullLiftShare = 0.65f),
                ),
                CircleShape,
                link = link,
            )
            .clickable(onClick = openSearch),
        contentAlignment = Alignment.Center,
    ) { SearchIcon() }
}
```

- `link` and the `interactive` response make the button press and pull as iOS's does. Leave both out for a button that only sits there.
- `gap` is the space between the two, and `fusion` (6 dp) how early they join. Keep `fusion` under twice the `gap`, or they touch at rest.
- `yieldsToLens = true` parts the bar from the button when the held lens reaches that end, as on iOS. It is off by default. In light
  appearance the neck stays under the lens instead, also as on iOS. For a neck between the lens itself and the button, set `lensFusion` too.
- The bar never draws or moves the button. Its place and its touch area stay where you laid them out.
- With Reduce Motion the two do not join.

## Search mode: the button becomes a field

Give the bar a `GlassSearchState` and a field, and it draws the search button itself. A tap widens the button into your field while the bar gives
way, and a round close button appears at the field's end.

```kotlin
var query by rememberSaveable { mutableStateOf("") }
val search = rememberGlassSearchState()
GlassTabBar(3, selected, { selected = it }, search,
    searchField = { BasicTextField(query, { query = it }) },
    modifier = Modifier.width(372.dp),
) { index, isSelected -> Tab(index, isSelected) }
```

The close button, Escape and `search.collapse()` close it, also half way through. The field takes and gives up the focus by itself, and the
selected tab does not change.

Yours to do, on Android:

- **Keep the bar above the keyboard:** anchor it to the bottom of the window and add `Modifier.imePadding()`.
- **Let the window see the keyboard:** `adjustResize` with edge-to-edge. Dragging the keyboard away then leaves a circle with the current tab in front of
  the field; a tap on it closes search.
- **Close search on the back gesture:** `BackHandler(search.expanded) { search.collapse() }`.
- **Keep the text over a rotation:** `rememberSaveable`, as above. The open state is kept for you.

Search mode is in Compose only. The other stacks and Material 3's `NavigationBar` do not have it.

## Readable tabs over any page

The bar looks at the page behind it and can tell your labels which colour reads there. `NavigationBar` does it by itself. In your own `item`, wrap the parts:

```kotlin
GlassTabBar(itemCount = items.size, selectedIndex = selected, onSelected = { selected = it }) { index, isSelected ->
    val color = if (isSelected) accent else Color.White
    GlassForeground(icon = true) { readable -> Icon(items[index].icon, null, tint = readable(color)) }
    GlassForeground { readable -> Text(items[index].label, color = readable(color)) }
}
```

A tab has one colour on the bar and inside the lens, chosen to read on both. [How it works, and how to turn it off](accessibility.md#text-that-follows-the-page).

## Accessibility and input

### Reduce Motion

The bar follows the system's setting. With it on, or with `motionEnabled = false`, there is no lens and no fling. Taps and drags still
select, and the pill jumps to the new tab.

### Keyboard focus

Each tab can take the focus (`Role.Tab` in a selectable group): Tab moves between them, Enter or Space selects. The focused tab has a 2 dp blue ring, only
while the keyboard is in use.

### Pointer hover

With a mouse or a trackpad, the content of the tab under the pointer grows by 6 % in the Calm styles.

### Haptics

The Calm bar ticks once for a tap and once for each tab the lens is dragged into. It does not tick when your app changes the selection. To
silence it, provide your own `LocalHapticFeedback`:

```kotlin
object NoHaptics : HapticFeedback {
    override fun performHapticFeedback(hapticFeedbackType: HapticFeedbackType) = Unit
}

CompositionLocalProvider(LocalHapticFeedback provides NoHaptics) {
    GlassTabBar(itemCount = items.size, selectedIndex = selected, onSelected = onSelected) { index, isSelected -> Tab(index, isSelected) }
}
```

### Right-to-left layouts

The first tab is on the right, and taps, drags and throws follow. A search button sits at the bar's left end. A bar with `slotWidth` does not
mirror yet.

## Where the shader is unavailable

Below Android 13 the bar is a plain light or dark surface, and the pill and the lens are a lighter or darker film under the tabs. Set your own with
`fallbackSurface` on the style's `pill` and `lens`. Every gesture still works.

## Differences from iOS

- iOS's search button can be seen through the lens. Here the button is drawn above the lens.
- In one of iOS's recordings the travelling bubble and the held lens sit 4.5 to 7.5 px lower than ours.
- iOS smears the icons more strongly at the bubble's ends.
- In search mode, iOS also changes the row's outer margins and lights its buttons when pressed.
- On a phone with a weak GPU the bar is slow. [What to expect](limitations.md#weak-gpus).

Everything measured so far is in [the replay record](https://github.com/shayann07/liquidglass/blob/main/review/atlas/reference-replay-2026-10-13/README.md#remaining-differences).

## The measured bar

These styles came before `Calm()`. Apps that use them keep them:

| Style | What it is |
| :-- | :-- |
| `Measured(dark, tintAmount)` | The bar on the material measured on the iOS 27 Photos toolbar, at any Tint Amount, with the pill and lens of the first iOS 27 recording |
| `Dark` | The first preset, from iOS 26 screenshots |
| `Ios27` | `Dark` with iOS 27's rim |
| `V3(dark)` | The deforming lens that `Calm()` was built on |
| `CalmRecordedSpace(dark)` | `Calm()` before its levels were corrected in October 2026 |

`V3(dark = true, spec = GlassSelectorSpec(poseMotion = false))` brings back the first deforming selector, for comparison only.

## Where the numbers come from

The motion and the levels are fitted to recordings of iOS 26 and 27; where a recording could not decide, the value is ours. The record of every
measurement, with dates and pictures, is in the
[tab bar working notes](https://github.com/shayann07/liquidglass/blob/main/dev/tab-bar-measurements.md).
