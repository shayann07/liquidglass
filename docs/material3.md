---
description: "Glass versions of every Material 3 component with the same names and parameters: change the imports and a Compose app gets iOS 26's Liquid Glass."
---

# Material 3, in Liquid Glass

`liquidglass-material3` has a Liquid Glass version of the Material 3 components, with the same
names and parameters. An app that uses Material 3 changes its imports and gets iOS 26's glass,
shapes and motion in its own colour scheme.

<p align="center">
  <img src="assets/material3-planets-light.webp" width="300" alt="The planets app in glass, light theme: the list of moons with filter chips, an open settings menu with two switches and a slider, and the tab bar">
  <img src="assets/material3-planets-dark.webp" width="300" alt="The planets app in glass, dark theme: Jupiter under a card, a round heart button and the tab bar with its search button">
</p>
<p align="center"><sub>The demo app, built only from these components. Our renders: desktop Skia on Direct3D, 390 × 844 dp at density 2, with the components' defaults except the tint of filled buttons and selected chips in the light theme, which is stronger for contrast. The same app runs on Android and in the browser. <a href="https://github.com/shayann07/liquidglass/blob/main/review/atlas/planets-2026-12-26/README.md">Phone pictures, contrast and limits</a>.</sub></p>

[Try it in your browser](demo.md). The change is the imports:

```kotlin
// before
import androidx.compose.material3.Scaffold
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
// after
import com.wexpa.liquidglass.material3.Scaffold
import com.wexpa.liquidglass.material3.NavigationBar
import com.wexpa.liquidglass.material3.NavigationBarItem
```

Use explicit imports for the glass components. They take precedence over a
`import androidx.compose.material3.*` star import, so `Text`, `Icon`, `MaterialTheme` and everything
else keep coming from Material.

```kotlin
MaterialTheme(colorScheme = darkColorScheme()) {
    Scaffold(
        topBar = { TopAppBar(title = { Text("Inbox") }, actions = { IconButton(onClick = {}) { Icon(Icons.Default.Edit, null) } }) },
        bottomBar = {
            NavigationBar(accessory = { Icon(Icons.Default.Search, null) }, onAccessoryClick = { /* search */ }) {
                tabs.forEachIndexed { i, tab ->
                    NavigationBarItem(selected = i == selected, onClick = { selected = i },
                        icon = { Icon(tab.icon, null) }, label = { Text(tab.label) })
                }
            }
        },
        floatingActionButton = { FloatingActionButton(onClick = {}) { Icon(Icons.Default.Add, null) } },
    ) { padding ->
        LazyColumn(contentPadding = padding) { /* the list scrolls under the glass */ }
    }
}
```

The glass `Scaffold` is the root: it records the screen once and every glass component and
`Modifier.glassEffect` below it refracts it. Without the glass `Scaffold`, wrap the screen in
`LiquidGlassTheme { }`.

Text and icons on the glass start from your scheme's colours and become lighter or darker with the page behind the glass, so that they stay readable.
A selected tab's label can be a very dark or pale shade of the accent over a mid-tone picture; its icon stays closer to it. This also adjusts colours you pass.
To draw all of them exactly as given, provide `LocalGlassAdaptiveForeground provides false` above the theme
([Text that follows the page](accessibility.md#text-that-follows-the-page)).

## What each component becomes

<p align="center">
  <img src="assets/material3-catalogue-controls.png" width="300" alt="Glass buttons, icon buttons, floating action buttons, chips, switches, a slider and cards over diagonal colour bands, dark scheme">
  <img src="assets/material3-catalogue-navigation.png" width="300" alt="Glass top app bars, a tab row, multi-choice segmented buttons, an open search bar, a snackbar and a bottom app bar, light scheme">
</p>
<p align="center"><sub>Every component over diagonal colour bands, so each glass edge crosses a boundary and shows its refraction. Rendered by the library (desktop Skia, 390 × 844 dp at density 2) by <code>GlassMaterialCatalogueTest</code> on 27 December 2026.</sub></p>

| Material 3 | Glass version (iOS 26 look, your colours) |
| :-- | :-- |
| `Scaffold` | records the screen for everything glass in it; content runs under the bars |
| `NavigationBar`, `NavigationBarItem` | iOS's floating tab bar: a glass capsule with a lens you can tap, hold, drag and throw. `accessory` adds the round search button that the bar fuses with |
| `TopAppBar`, `CenterAlignedTopAppBar`, `MediumTopAppBar`, `LargeTopAppBar` | no container; the navigation icon in a round glass button, the actions grouped on one glass capsule (`GlassToolbarGroup`; the capsule's height and padding are authored) |
| `BottomAppBar` | the actions on a floating glass capsule (iOS's toolbar: `GlassToolbarGroup` in the measured toolbar material, its 52 dp height and padding authored), the FAB beside it |
| `NavigationRail`, `NavigationRailItem` | a floating glass panel |
| `Button` | prominent glass (SwiftUI's `.glassProminent`), tinted with the primary colour |
| `FilledTonalButton` | glass tinted with the secondary container colour |
| `ElevatedButton`, `OutlinedButton` | plain glass (SwiftUI's `.glass`) |
| `TextButton` | no glass, as an iOS borderless button; pass `glass` to add it |
| `IconButton`, `FilledIconButton`, `FilledTonalIconButton`, `OutlinedIconButton` | round glass buttons; inside a bar's capsule they draw no glass of their own |
| `FloatingActionButton`, `SmallFloatingActionButton`, `LargeFloatingActionButton`, `ExtendedFloatingActionButton` | prominent glass tinted with `containerColor` |
| `Card` (both), `ElevatedCard`, `OutlinedCard` | frosted glass panels; a clickable card is interactive glass |
| `AssistChip`, `FilterChip`, `InputChip`, `SuggestionChip` | glass capsules; a selected chip is prominent glass |
| `Switch` | an iOS switch: a 63 x 28 dp track (iOS's on green and off grey: measured on the native switch in a dark scheme, on Safari's in a light one) and a 37 x 24 dp knob (measured) that turns into a clear glass lens 1.56 x 1.6 times larger while pressed; dragged, the track takes the other side's colour as the knob gets there (measured on iOS 27.4), and `onCheckedChange` is called on release; on a glass card, dialog, sheet or menu the lens shows the track and the panel's glass |
| `Slider` | iOS's continuous 6 dp track, filled in the primary colour, running under the thumb's whole travel, and a 37 x 24 dp opaque white thumb (both measured on iOS 27's native slider at rest). Held, the thumb is a clear glass bubble. With `steps`, a dot under the track marks each step, as on iOS; an `inactiveTickColor` of your own colours it |
| `SingleChoiceSegmentedButtonRow`, `SegmentedButton` | iOS's segmented control: a solid thumb that turns into a clear lens while it is held and dragged; a press on another segment dims its label and selects it on release. On a card, dialog or sheet the track is iOS's flat fill, elsewhere a glass capsule. Every label has the same colour, as on iOS; `activeContentColor` sets another for the selected one |
| `MultiChoiceSegmentedButtonRow`, `SegmentedButton(checked)` | a glass capsule; checked segments are prominent glass |
| `PrimaryTabRow`, `SecondaryTabRow`, `TabRow`, `Tab` | the same segmented control |
| `ScrollableTabRow` | Material's tabs scrolling inside a glass capsule |
| `SearchBar`, `DockedSearchBar` | a glass capsule field and, while active, a glass results panel (the classic `query`/`active` parameters) |
| `AlertDialog`, `BasicAlertDialog` | an iOS alert: a glass panel over a scrim. It comes down from 1.2 of its size as it fades in and leaves by fading alone, over black .48 in a dark scheme and .2 in light: measured on iOS 27.4's system alert. Its size, shape and glass are authored |
| `ModalBottomSheet`, `rememberModalBottomSheetState` | an iOS sheet: a floating glass panel in the measured sheet material (`GlassMaterialDefaults.sheet`: a 7.17 / 8.67 dp blur and a compressed tone, no detail term); drag down or tap outside to dismiss; pass `glass = GlassMaterialDefaults.panel` for the card-like look before 2.0.0 |
| `DropdownMenu`, `DropdownMenuItem` | an iOS menu: with `Modifier.opensMenu` on its button, a finger holds the button, slides on to an item and picks it in one movement. A glass panel that covers its anchor ([for a menu under a text field](migrating-to-2.md#a-menu-under-a-text-field)), that keeps the page's colour and lets a finger slide over its items to pick one. It is 250 dp wide on a phone and 224 dp where the window's shorter side is 600 dp or more (iOS's widths; a `modifier` with a width replaces them), in the measured menu material (`GlassMaterialDefaults.menu`: an 8.17 / 11.8 dp blur and a compressed tone, no detail term); pass `glass = GlassMaterialDefaults.panel` for the card-like look before 2.0.0. It grows out of its anchor and shrinks away about its own middle (measured on an iPhone 13, iOS 27.4) |
| `Snackbar` (both) | a glass capsule |
| `IconToggleButton`, `FilledIconToggleButton`, `FilledTonalIconToggleButton`, `OutlinedIconToggleButton` | round glass buttons: plain glass when off, prominent glass when on |
| `ElevatedAssistChip`, `ElevatedFilterChip`, `ElevatedSuggestionChip` | the glass chips (glass carries its own depth) |
| `RangeSlider` | iOS's thin track filled between two thumbs, each like `Slider`'s |
| `Surface` (both) | a frosted glass panel; `color` tints it |
| `TooltipBox`, `PlainTooltip`, `RichTooltip` | a glass capsule or panel in the app's window, placed by Material's position provider; long press or hover shows it. It is there at once and leaves with a fade |
| `ModalDrawerSheet`, `DismissibleDrawerSheet`, `PermanentDrawerSheet`, `NavigationDrawerItem` | iPadOS's sidebar: a floating frosted panel inside Material's drawer; the selected item is a prominent glass capsule |
| `DatePickerDialog`, `TimePickerDialog`, `DatePicker`, `DateRangePicker` | a glass dialog in the app's window; the pickers lose their opaque container |
| `LeadingIconTab`, `PrimaryScrollableTabRow`, `SecondaryScrollableTabRow` | glass segments; Material's scrolling tabs in a glass capsule |

Text fields, checkboxes, radio buttons, progress indicators, dividers, badges and list items have no
container that iOS draws as glass, so they keep coming from Material.

<p align="center">
  <img src="assets/material3-catalogue-more.png" width="300" alt="Glass icon toggle buttons, elevated chips, a range slider, leading-icon tabs, a scrollable tab row, a Surface and two tooltips over colour bands">
  <img src="assets/material3-catalogue-drawer.png" width="300" alt="A glass navigation drawer sheet with its items over colour bands">
</p>

How clear the glass is, is one number on the theme, and every component follows it: `LiquidGlassTheme(clarity = 0.5f) { Scaffold(...) { ... } }`, where 0 is
regular glass and 1 clear ([the scale](getting-started.md#regular-clear-and-between)). Menus and sheets stay soft at every step, as iOS's do, and let more
of the page's light through. The switch's and the slider's bubble and the segmented control's are clear glass already and do not change.

Every component also takes a `glass` parameter. For one component's own clarity write `glass = GlassMaterialDefaults.panel.clarity(1f)`,
for another press response `GlassMaterialDefaults.regular.interactive(response = GlassInteraction.Calm)`; a tint or
`Glass(GlassStyle(...))` works too. Large surfaces (cards, dialogs, sheets, menus, snackbars
and the search results panel; `SearchBar` takes it as `panelGlass`) default to
`GlassMaterialDefaults.panel`: the same glass over a frosted backdrop, as iOS draws its sheets and
alerts, so text behind a panel does not smear along its edge. The frost goes as the glass gets clearer; a clear panel has none. All of it carries iOS 27's measured
rim: a bright chamfered edge whose highlight wraps round the
shape from straight above and below, a dark contour outside the outline at the unlit sides, and no
colour fringes. Controls default to unblurred glass;
on a panel they take the panel's frost and look through the panel (a `Glass.Lens`, as in a held `Switch`, does too). A sheet, dialog or menu also shows what it lies on: its scrim, glass on the page, and a sheet under it. The bars and the navigation bar take
`layout = GlassLayout.Material` to keep Material's own full-width layout, made of glass.

Glass in the content of a glass `Scaffold` is blurred and faint while it is under one of its top app bars (iOS layout), as on iOS 27, so the title stays readable. At rest nothing changes, and
content that is not glass is drawn as Material draws it.

## Behaviour and limits

- **Room for a pressed button.** Glass grows by a few dp under a finger and leans after it. In a sheet, a dialog or a menu it is drawn where it is laid out, so a
  scroll whose edge a button touches cuts it. Keep 16 dp inside the scroll: `Modifier.verticalScroll(state).padding(vertical = 16.dp)`. On the page itself nothing is cut.
- Dialogs, sheets and menus are drawn in the app's window, in `GlassOverlay`, not in a separate
  window. That is what lets their glass refract the screen behind them. The platform's back gesture
  dismisses them (and tooltips) through Compose's navigation-event dispatcher, which Compose
  provides everywhere. On Android it is the system back. On desktop and the web, Compose
  Multiplatform sends Escape as back. Back and Escape also close an active `SearchBar`: it calls
  `onActiveChange(false)`, as Material's does. A host that provides no dispatcher gets no back
  dismissal, and nothing fails.
- `SheetState` supports `show()`, `hide()`, `expand()`, `partialExpand()`, `isVisible`,
  `currentValue`, `targetValue` and `hasPartiallyExpandedState`. A sheet taller than half the window
  opens at a partially expanded stop showing half of it (iOS's medium detent), unless
  `skipPartiallyExpanded`. Dragging settles at the nearest stop, and a fast flick moves one stop.
- The navigation bar draws each item's icon and label twice (on the bar and inside the lens), so
  keep them the same shape and let the colours change.
- The limits of glass apply: glass draws above other content, and fading a parent does not fade it
  ([limitations](limitations.md)).

Evidence: [review/atlas/material3-2026-10-18](https://github.com/shayann07/liquidglass/blob/main/review/atlas/material3-2026-10-18/README.md).

Evidence for the measured controls and menu, with captions, sources and limits: the Switch and Slider
([`review/atlas/switch-slider-2026-11-18`](https://github.com/shayann07/liquidglass/blob/main/review/atlas/switch-slider-2026-11-18/README.md), and the
native slider and light colours in
[`review/atlas/native-controls-2026-12-22`](https://github.com/shayann07/liquidglass/blob/main/review/atlas/native-controls-2026-12-22/README.md)) and the menu panel
([`review/atlas/menu-panel-2026-11-18`](https://github.com/shayann07/liquidglass/blob/main/review/atlas/menu-panel-2026-11-18/README.md)).
