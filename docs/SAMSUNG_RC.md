# Samsung hardware checklist

**NOT RUN on the release candidate.** Josh authorized assuming matching emulator passes for milestone progression only. Earlier M1 confirmation predates detection. Emulator results cannot establish real microphone quality, overnight reliability, audibility, battery, heat or OEM behavior.

Use an authorized Samsung test phone or disposable profile with room for clips. Check the model, Android 17 and One UI 9.0 under About phone. Keep normal battery settings. Everyone nearby must agree to recording. Use headphones for private playback. Avoid the connected test suite on personal devices.

1. **Install and onboard.** On a trusted computer with one authorized USB phone, run the commands below. Check version 0.7.0-rc1. On a fresh installation choose separate audio and statistics windows. Verify no permission prompt until Start. Check system, light and dark themes, enlarged text, rotation, TalkBack navigation and all four tabs. Disable network connections for the offline checks.
2. **Recording controls.** Deny microphone access once, then allow microphone and notifications. Check the visible microphone indicator, ongoing notification, duplicate Start prevention and both Stop controls in separate runs. Verify release after stopping. Repeat a one-minute automatic stop with the screen locked and an unplugged 15-minute run.
3. **Detection and review.** Follow [D5](TEST_PLAN.md#samsung-m2) with ordinary background noise and a known example. Confirm usable detections without noise flooding storage. Follow [D7](TEST_PLAN.md#d7--samsung-nightly-review) to play privately, exclude, restart, undo and check the original metrics. Check display of missing and expired clips.
4. **Recovery.** Use separate 20-second runs to force-stop, revoke microphone permission and reboot. Verify no automatic resume. Check interruption and last confirmed progress on reopening.
5. **Three overnight runs.** Follow [D6](TEST_PLAN.md#samsung-m2) for three representative locked runs including one with ordinary background noise, at least one charging for eight hours or longer. Record start and end battery, heat, storage growth, memory if available, elapsed time, coverage, gaps, detector skips, peak delay, clip count, stop reason and any interruptions. Investigate unexpected gaps, crashes, high battery cost or repeated false positives.
6. **History.** Set a custom choice and defaults, record twice with different values, edit one night and change the default. Confirm the other night keeps its old label and value. Compare two sessions and check filtered sample counts and means. Correct one detection and verify the updated trend.
7. **Storage and portability.** On disposable data only, follow D8 in the [test plan](TEST_PLAN.md). Check preview and cancellation before confirmation. Test a shorter audio window with older clips and confirm statistics survive. Verify automatic cleanup after reopening. Check the 512 MiB warning if real storage reaches it, de-duplication on reopening and re-arming after dropping below the threshold. Leave unobserved crossings unverified. Confirm deleting a session removes its clips. Test Delete all only when every record is disposable.

```bash
adb -d install -r app/build/outputs/apk/debug/app-debug.apk
adb -d shell am start -W -n org.snoretrace.app/.MainActivity
adb -d shell dumpsys package org.snoretrace.app | grep versionName
```

A signing mismatch requires a separate test installation or a deliberate data migration. Do not uninstall to troubleshoot without assessing data loss. Restore connectivity and debugging settings afterward. Report device and version once, then each check’s status, expected and observed measurements and blockers. Keep audio, notes, screenshots, identifiers and device logs private.
