# Foldable layout checks

The shared layout uses the current window and its fold bounds. Android gets separating
features from Jetpack WindowManager. iOS uses UIKit size classes and, with the iOS
27.1 SDK on supported devices, reserved regions and hinge updates.

## Automated checks

Run `gradlew.bat :composeApp:desktopTest :composeApp:testDebugUnitTest :composeApp:assembleDebug`
on Windows. Shared tests cover resizing, posture selection, hinge offsets, occlusions,
panel routing, viewport identity and map cache invalidation.

## Folded map and navigation regression checks

The desktop RailLayoutTest renders a 466 × 678 window with a simulated camera, an 84-point
trailing rail, five long warnings, a 64-point title and an 80-point status band. It taps
Dismiss and verifies that the map stays in place against the rail and band. It uses placeholders for map pixels
and controls. It does not run UIKit.

In Xcode, repeat with the rail on both sides. Check a warning and an error together,
dismiss each, and confirm the map reaches the rail and status card. A floor plan should
retain its aspect ratio. Check the device name above the map. After six seconds, tap the compact alert indicator to see all messages. Open More
on the inner screen, then use Back once to return to the overview and again to return
to the device list. Repeat with the system back gesture.
In tabletop pose, check the camera/map selector, the single Back button and the remote
pad below the hinge. Verify Stop cancels a pending move and that the next tap can start a new session.

## Android demo smoke test

Tested with an isolated API 34 emulator at 320 dpi. Use **Explore the demo instead**
on the server screen. These checks cover UI behavior without connecting a robot.

| Window or posture | Verified behavior |
| --- | --- |
| 800 × 900 dp, flat | Robot list uses two columns. Detail shows the map area and status side by side. |
| 400 × 850 dp | Detail uses one pane with actions underneath. |
| 600 × 390 dp | Clean stays visible in the rail. Additional actions scroll. |
| Simulated vertical fold at 400 dp | Cards and detail panes avoid the hinge. |
| Simulated horizontal fold at 450 dp | Map area stays above controls. Opening More and returning to book posture retains the panel. |

The posture checks used explicit half-open display features in the emulator.
The demo showed the empty map state. Live mapping, camera streaming and robot motion
still need hardware checks.

## Remaining platform checks

- Build the iOS target with Xcode 27.1 or later. In Device Hub test the iPhone Duo outer
  and inner displays, both rotations, partial folding and Split View. Check the rail
  against the camera, vertical status bar and home indicator.
- On both platforms, select rooms, pan and zoom a live map, open a panel and resize.
  Check the selection, map focus and panel. Folding alone must never initiate a command
  or a video session.
- Check settings, scheduling, onboarding, map edits and confirmation dialogs with large
  text, the keyboard open, screen readers and light and dark appearances. Verify that
  actions stay reachable and text avoids hardware obstructions.
- On a physical Android foldable check cover-to-inner display continuity, book and
  tabletop postures, multi-window resizing and resuming from the background.

See [Apple’s iPhone Duo guidance](https://developer.apple.com/design/human-interface-guidelines/designing-for-iphone-duo)
and [Google’s foldable quality tests](https://developer.android.com/develop/adaptive-apps/quality-guidelines/adaptive-app-quality/experiences/foldables).
