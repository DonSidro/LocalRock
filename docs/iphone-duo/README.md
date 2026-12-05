# iPhone Duo support: layout spec

LocalRock should adapt to Apple's iPhone Duo (foldable, released October 2026):
a short, wide **outer display** when closed, a large, almost square **inner display**
when open, and **half-folded poses** (book or laptop). The four PNGs in this folder
are the target layouts. They are design sketches: copy their structure, hierarchy and
placement, and keep using the app's existing components, theme and strings.

| Sketch | When | File |
| --- | --- | --- |
| 1 | Closed, outer display (compact width, short height) | `01-closed-outer-display.png` |
| 2 | Open, inner display, robot detail | `02-open-map-and-panel.png` |
| 3 | Open, inner display, room picker in the side pane | `03-open-room-picker.png` |
| 4 | Half-folded, laptop pose (fold is horizontal) | `04-half-folded-remote-drive.png` |

## Apple's rules this follows

- Design for two size classes, **compact** (outer) and **regular** (inner). Don't build a
  layout per pose, and don't key layouts to fixed pixel sizes or device checks.
- Toolbars, tab bars and navigation controls go **vertically on the side** of the
  display, so content keeps the height.
- On the inner display, use the space for a split view or two columns.
- Folding and unfolding is a **size/trait change, not a restart**. The process stays
  alive, and all state (selected rooms, open panel, map zoom and rotation) must survive it.
- Keep interactive elements off the fold. Full-bleed, non-interactive content (the map)
  may cross it.
- Test in the iPhone Duo simulator (Xcode 27.1, Device Hub). It has buttons to open,
  close, rotate and fold the device.

## Where the code is today

- `ui/adaptive/WindowLayout.kt`: `windowLayoutFor(widthDp, heightDp)` returns
  `WindowLayout(twoPane)`. twoPane is true at ≥ 600 × 500 dp. Provided in `App.kt` via
  `ProvideWindowLayout`.
- `ui/vacuum/VacuumDetailScreen.kt` (around line 686):
  - `twoPane` → `Row { MapHero(weight 1f) ; Column(widthIn(320..480.dp).fillMaxWidth(0.42f)) { panel or MoreActionsSheetContent ; ControlBand() } }`
  - else → `Column { MapHero(weight 1f) ; ControlBand() }`, with panels opened as `ModalBottomSheet`.
- `ui/vacuum/DetailPanel.kt`: `enum DetailPanel { More, Routines, Rooms, Order, Dock, CleaningMode, Maps }`.
  `sidePaneShowsPanel()` already puts every panel except `More` into the side pane on
  wide windows.
- iOS host: `iosMain/.../MainViewController.kt` (`ComposeUIViewController { App(container) }`) and `iosApp/iosApp/*.swift`.

## Tasks

### 1. Make the layout model richer (`WindowLayout.kt`)

Replace the boolean with a mode, and keep `twoPane` as a derived property so existing
callers keep compiling:

```kotlin
enum class LayoutMode { Compact, CompactShort, TwoPane, Tabletop }
data class WindowLayout(val mode: LayoutMode, val foldBoundsDp: FoldBounds? = null) {
    val twoPane get() = mode == LayoutMode.TwoPane || mode == LayoutMode.Tabletop
}
```

- `CompactShort`: compact width, and the window is short relative to its width (the
  Duo's outer display, and also phones in landscape). Pick the threshold from the
  window's aspect ratio, not from a device check. Add cases to `WindowLayoutTest`.
- `TwoPane`: as today.
- `Tabletop`: two-pane-sized window **and** a horizontal fold reported by the platform (task 5).
- Prefer the real iOS horizontal/vertical size classes when they're available (task 5).
  The dp thresholds stay as the fallback (Android, web, iPhone Mirroring).

### 2. Sketch 1: closed, outer display (`CompactShort`)

- The map fills the screen. The title row ("← S8 Pro Ultra") and the map picker ("Hus")
  sit at the top left, over the map's area.
- `ControlBand()` moves from the bottom into a **vertical rail on the right edge** (about
  84 dp wide, slightly lighter surface, 1 dp divider on its left). From top to bottom:
  settings gear, flexible space, Cleaning mode, Dock (home), More (…), then a tall pill
  **Clean** button (play icon over the label) at the bottom, under the thumb.
- Leave room at the top of the rail for the outer camera, which is in the top-right
  corner. Use the safe-area insets for this, not a hard-coded value.
- The status card ("Charging · 25.8 m² last clean · 32m · ⚡100%") stays under the map,
  left of the rail.
- Panels still open as bottom sheets in this mode. Sheet buttons may lay out vertically.
- Build this as a variant of `ControlBand` (for example `ControlRail`) that reuses the
  same actions and state, so there's no duplicated logic.

### 3. Sketch 2: open, inner display (`TwoPane`)

- Split **50/50**, so the pane divider sits on the fold. Today it's `fillMaxWidth(0.42f)`
  capped at 480 dp. On a Duo-sized window (or when a vertical fold is reported), use
  exactly half the width. Keep the current behaviour for other wide windows (tablets,
  Android foldables, web).
- Left pane: the map (`MapHero`). The map tools (map picker, edit, rotate, 3D) move into
  a **floating vertical toolbar** at the left edge of the map instead of the corner FABs.
- Right pane home content (when no panel is open) becomes a status overview instead of
  only `MoreActionsSheetContent`. From top to bottom:
  1. "Status" header + settings gear
  2. Status card (state, last clean, battery)
  3. Cleaning mode chips (Vac & Mop / Vacuum / Mop / SmartPlan, as the robot supports them)
  4. Dock status rows (clean tank, dirty tank, dust bag → OK) + Empty / Wash / Dry tiles
     (reuse the Dock panel's content and only show what the dock supports)
  5. More actions stay reachable through the ⋯ button
  6. `ControlBand()` at the bottom: wide Clean pill, Dock, More
- Opening a panel still replaces the right pane with a headed panel (the back arrow
  returns to the overview). That already works.

### 4. Sketch 3: room picker in the side pane

The `Rooms` panel already shows in the side pane on wide windows. Improve it there:

- Show **selected rooms as an ordered list** (number badge, name, a summary line of that
  room's suction and water, a per-room settings button that opens the existing per-room
  settings) with a **drag handle to reorder**. Merge in the `Order` panel's behaviour.
- Below it: "Other rooms" as the existing outlined chips. Tapping one adds it to the end
  of the list.
- Tapping a room on the map adds or removes it too. Selected rooms are highlighted on the
  map, and their label shows the order number ("1 · Køkken").
- A full-width "Clean N rooms" button sits at the bottom of the pane.
- On compact layouts, keep today's bottom sheet.

### 5. Sketch 4: half-folded, laptop pose (`Tabletop`)

- The fold is horizontal. **Top half**: the camera live view (`CameraLiveViewScreen`
  content) on robots with a camera, otherwise the live map. Add a Camera/Map toggle in the
  top-right and a small map thumbnail in the bottom-right when the camera is showing.
  "● Live · <model>" in the top-left.
- **Bottom half**: remote control. A D-pad (forward, back, left, right) with a red
  **Stop** in the centre, and on the right: Pin & Go (primary), Back to dock (outlined),
  battery and speed.
- Nothing interactive may sit on the fold line.
- Only enter this mode when the platform reports a horizontal fold. Otherwise fall back
  to `TwoPane`.
- **Platform bridge** (iOS): Compose Multiplatform doesn't expose the Duo's pose or fold.
  Add an `expect`/`actual` (for example `FoldState` in `ui/adaptive/`) whose iOS actual
  gets the size classes and fold/pose information from the hosting `UIViewController`
  (Swift side in `iosApp/` if needed) and pushes changes into a Compose state. On
  Android, use Jetpack WindowManager `FoldingFeature` (`state == HALF_OPENED`,
  horizontal orientation) to get the same pose on Android foldables. Web: no fold.
  Before writing the iOS bridge, look up Apple's current iPhone Duo APIs for this.
  Don't guess the API names.

### 6. iOS project settings

- Opt into the full-screen iPhone Duo experience. Build with the iOS 27 SDK / Xcode 27.1.
- Don't rely on `UIRequiresFullScreen` or supported orientations for layout. The inner
  display ignores orientation, so lay out from size and size classes.
- Make sure the root Compose view handles **asymmetric safe-area insets**. The outer
  camera sits in a corner, and bars sit on the side.

## Done when

- All four sketches match on the Duo simulator in each pose, and closing/opening the
  device keeps the current screen, selection, open panel and map view.
- Phones, iPads, Android and web look exactly as they do today, except that wide windows
  also get the Sketch 2 overview and the Sketch 3 room list.
- `WindowLayoutTest` covers every mode, and the existing tests still pass.
- Strings go through the existing resources (en + de).
