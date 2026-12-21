# LocalRock app audit

Branch `improve/map-performance-and-usability` · Base `3e25b93` · GitHub snapshot of 20 open issues and 17 open pull requests

## What changed

- **Account boundaries.** Sign out before changing servers. Tap the server on the sign-in screen to edit it. Setup rejects missing hosts, credentials, paths, query strings and out-of-range ports. Delayed sign-in responses cannot restore a signed-out session. Explicit logout clears saved pairing Wi-Fi credentials, admin password, camera PINs and last robot. The server address and general preferences remain.
- **Pairing.** Android requests the relevant Wi-Fi or location permissions when pairing starts. Denial and timeout need a successful retry. The app preserves SSID spaces and stores the admin password only after successful login.
- **Live updates.** The app stops old MQTT callbacks and repository timers, handles partial device lists and avoids replaying unchanged status fields. Live map polling uses a deadline instead of waking four times per second to check the clock. No battery benchmark was run.
- **Maps and controls.** Map geometry is reused, parsing runs off the UI thread, duplicate snapshot writes are reduced and unreadable maps are no longer dumped to disk. Pin & Go stores robot coordinates across resizing. Floor changes reset room selections. Failed room commands keep the selection available for retry on the same floor.
- **Adaptive layout.** The branch includes window-aware controls, hinge handling and alternate map layouts. See docs/foldable-testing.md for the posture matrix. Full Apple and Google conformance requires further device and accessibility checks.

## GitHub findings

| Issue | Disposition |
| --- | --- |
| [#200](https://github.com/DonSidro/LocalRock/issues/200), [#182](https://github.com/DonSidro/LocalRock/issues/182), [#179](https://github.com/DonSidro/LocalRock/issues/179), [#175](https://github.com/DonSidro/LocalRock/issues/175) | Enabled experimental camera testing for a307, a232, a197 and a328 respectively. Reporter evidence supports trying live view. Robot driving controls remain unavailable for these models. See docs/camera-live-view.md. |
| [#195](https://github.com/DonSidro/LocalRock/issues/195) | Partial fix. Flat maps preserve interior wall cells surrounded by floor. B01 segment cells count as floor. This cannot reconstruct missing walls, erase reflections or modify the robot's map. Check against the reporter's map. |
| [#194](https://github.com/DonSidro/LocalRock/issues/194) | A language picker needs broader translation coverage. Most screens still have inline English text. Extract and translate those strings before exposing an app-wide selector. |
| [#189](https://github.com/DonSidro/LocalRock/issues/189), [#184](https://github.com/DonSidro/LocalRock/issues/184), [#174](https://github.com/DonSidro/LocalRock/issues/174) | Android quick actions, MAX_PLUS and per-room repeats overlap with PRs [#199](https://github.com/DonSidro/LocalRock/pull/199), [#185](https://github.com/DonSidro/LocalRock/pull/185) and [#181](https://github.com/DonSidro/LocalRock/pull/181) respectively. Review those implementations before duplicating them. |
| [#188](https://github.com/DonSidro/LocalRock/issues/188) | iOS delivery while suspended needs a decision on an optional push service and its privacy implications. |
| [#183](https://github.com/DonSidro/LocalRock/issues/183) | Positive a144 compatibility report. No actionable defect identified. |
| [#160](https://github.com/DonSidro/LocalRock/issues/160) | This branch covers adaptive layouts. The remaining audio and controller proposals need separate acceptance tests. |
| [#159](https://github.com/DonSidro/LocalRock/issues/159) | Check cruise thumbnails against the changes in [#163](https://github.com/DonSidro/LocalRock/pull/163). Full-resolution and native cruise controls still need device verification. |
| [#152](https://github.com/DonSidro/LocalRock/issues/152) | Map eraser writes need confirmed command semantics and recovery tests on a backed-up map. The wall rendering fix is display-only. |
| [#144](https://github.com/DonSidro/LocalRock/issues/144) | Routine creation and editing require server round-trip tests, including preserving existing steps. |
| [#132](https://github.com/DonSidro/LocalRock/issues/132) | F-Droid distribution needs release and signing decisions. |
| [#128](https://github.com/DonSidro/LocalRock/issues/128) | Product images depend on server-provided URLs. Confirm the server response before adding an external image source. |
| [#103](https://github.com/DonSidro/LocalRock/issues/103) | Verify low-clearance support and commands for each affected model. |
| [#35](https://github.com/DonSidro/LocalRock/issues/35), [#28](https://github.com/DonSidro/LocalRock/issues/28) | Recheck carpet mode and timers against [#163](https://github.com/DonSidro/LocalRock/pull/163) and [#37](https://github.com/DonSidro/LocalRock/pull/37) respectively using current robot firmware and server versions. |

## Verification and release checks

The audit combined a project-wide source inventory and pattern scans with targeted manual review. It does not establish line-by-line coverage or certify all platforms.

- Gradle desktopTest passed 994 tests and testDebugUnitTest passed 1,005, with no failures or skips. Shared tests run on both targets.
- assembleDebug succeeded. lintDebug reported 0 errors and 36 warnings. The lint tooling also emitted Kotlin metadata diagnostics (2.3 versus expected 2.1). Align the Android lint and Kotlin toolchain before relying on full analysis coverage. Review dependency updates, legacy launcher icons and local certificate trust separately.
- An earlier Android emulator demo smoke test covered layout changes. Before release, test real pairing with permission denial and retry, switch accounts during a reconnect, and confirm the old household disappears.
- On a multi-floor robot, change floors with rooms selected, wait for the new map, then verify the next command targets only the new selection. Check the reflected-room case on both light and dark themes.
- Verify each new camera model with opt-in off and on. Check stream startup, teardown and audio permissions. No physical robot was available.
- Run the Apple build in Xcode and verify iPhone Duo resizing, safe areas, keyboard, VoiceOver and larger text. Check Android book and tabletop postures with TalkBack, large fonts and split screen on hardware.
