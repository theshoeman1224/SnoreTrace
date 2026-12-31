# SnoreTrace · Samsung recording test

**Historical M1 procedure.** The current M2 APK saves short clips that can include speech. Use the [M2 checklist](TEST_PLAN.md#samsung-m2) for 0.3.0.

**M1 · 0.2.0 debug (2) · Ubuntu desktop**\
Allow about 45 minutes for the short checks, plus one night on a charger. Run the overnight check last. The phone works independently after installation.

This build counts microphone samples and discards the audio. It saves timing, sample counts and recording status. There is no snoring detection or playback. Test where everyone present agrees to microphone use.

### 1. Prepare the Galaxy

1. Unlock the phone and connect it directly to the desktop with a USB data cable. Disconnect any other USB Android devices. Leave the emulator open if needed. The commands below select the USB phone.
2. Open **Settings → About phone**. Note the model, then open **Software information** and note Android and One UI versions. Leave out serial numbers and IMEI.
3. If Developer options is missing, tap **Build number** seven times in Software information. Confirm your screen lock on the phone if prompted.
4. Return to **Settings → Developer options**. Enable **USB debugging**. Leave **Stay awake** off so the screen can turn off while charging. Note any settings you change.

### 2. Authorize your desktop

Press **Ctrl+Alt+T** on Ubuntu. Paste this block into the terminal. Use the same window for all commands.

```bash
cd /home/josh/repos/phone_apps/SnoreTrace
export ANDROID_HOME="$HOME/Android/Sdk"
export PATH="$ANDROID_HOME/platform-tools:$PATH"
adb -d get-state
```

Unlock the phone and tap **Allow** on the USB debugging request only if it comes from your trusted desktop. A file-transfer prompt is separate. Run `adb -d get-state` again. **Continue only when it prints `device`.** If it fails, see Troubleshooting on the last page.

### 3. Install and open the app

The M1 debug APK is already built on this workstation. Verify the model, then install and launch.

```bash
adb -d shell getprop ro.product.model
adb -d install -r app/build/outputs/apk/debug/app-debug.apk
adb -d shell am start -W -n org.snoretrace.app/.MainActivity
```

Expect your model, **Success**, then **Status: ok**. Tonight should show **Start recording**. Opening the app alone must leave the microphone off. If the APK is missing, use the rebuild steps on the last page.

**Keep your test data.** Skip `:app:connectedDebugAndroidTest` on this phone. That automated suite can uninstall the app. Do not clear app data or uninstall between runs.

You can now disconnect USB, return USB debugging and any changed security settings to their previous values, and use a wall charger. Keep normal battery settings throughout.

## Run the checks

**Before each attempt**, note the battery percentage, power source and app storage under **Settings → Apps → SnoreTrace → Storage**. Select the limit with **Stop after** on Tonight. Check it each time because the last choice carries forward.

**After each attempt**, copy the result before pressing Start again. Tonight shows only the latest attempt. Check that SnoreTrace’s notification disappears and its microphone use ends after a few seconds. Record any continued activity. Use the results sheet on the last page.

### 4. D1 · Screen off while charging

1. Plug in and enable airplane mode when you can be offline. Choose **30 min** and tap **Start recording**. On the first request, allow notifications and deny microphone access. Expect permission guidance and no recording. If already granted, record that the denial check was skipped.
2. Tap **Start recording** again and allow the microphone **While using the app**. If no prompt appears, use **Open app settings → Permissions → Microphone**, grant access, return and tap Start. Allow notifications and the **Recording controls** channel.
3. Confirm **Recording**, an advancing timer and sample coverage, Android’s microphone indicator and the notification. Rotate the phone with auto-rotate enabled. The same timer should continue.
4. Press the side button to lock the phone. Leave it screen off for **20 minutes**. Wake it, expand the SnoreTrace notification and tap **Stop recording**. Avoid swiping the notification away.
5. Open Tonight. Expect **Stopped manually** and about 20 minutes plus setup time. Save the result. Restore your usual airplane mode and rotation settings.

### 5. D3 · Unplugged

Disconnect USB and charging. Choose **15 min**, start, lock for **5–10 minutes**, then unlock and tap **Stop recording** on Tonight. Expect **Stopped manually** and coverage advancing while unplugged. Record the result.

### 6. D4 · Interruptions and recovery

Save other work before restarting the phone. For **each row**, start a separate **15 min** attempt, wait at least **30 seconds** with coverage increasing, then perform just that interruption. Do not tap Stop first.

| ID | Action while recording |
|---|---|
| D4a | Settings → Apps → SnoreTrace → Force stop → confirm. |
| D4b | Settings → Apps → SnoreTrace → Permissions → Microphone → Don’t allow. |
| D4c | Restart the phone from the power menu, then unlock it. |
| D4d | If available, turn off **Microphone access** in Quick settings. |

After each interruption, check for no automatic restart. Reopen SnoreTrace **without tapping Start**. Expect **Interrupted** for D4a–c. D4d may show **Failed** or **Interrupted**. Save the result, restore any revoked access and verify that recording stays off until your next Start. Checkpoints are roughly ten seconds apart. Recovery can lose the unsaved tail and should exclude time spent away.

### 7. D2 · Overnight automatic stop

Choose **8 hr**, connect a wall charger, tap Start and confirm the timer, coverage and notification. Lock the screen and leave it off for at least eight hours. Let the app stop itself. In the morning expect **Stopped at time limit** near **08:00:00**, with no active recording. Copy the result before starting anything else.

## Results and troubleshooting

### 8. Record and return your results

Copy this block into a private note. Fill in **one entry per run** for D1, D3, D4a, D4b, D4c, D4d and D2. Send the completed entries back to Codex for review. Mark anything you could not check as **NOT RUN** or **unknown**. Keep raw logs, screenshots with personal details, device IDs and audio private.

```text
Model / Android / One UI / SnoreTrace version:
First permission denial / retry / rotation:

Run ID / date / PASS, FAIL or NOT RUN:
Power source / selected limit / time screen was off:
Elapsed shown / Sample coverage / Estimated gap:
Exact status on Tonight / unexpected interruption or restart:
Mic indicator and notification while active / both gone after stop:
Battery % before and after / noticeable heat or thermal warning:
App storage before and after / other observations:
```

**Reading the numbers.** Coverage estimates how much audio Android delivered, including silence. The estimated gap is elapsed time minus coverage. Elapsed is displayed in whole seconds, so the numbers may differ slightly. Report the exact figures, even small gaps. Flag any unexplained shortfall, early stop, frozen coverage or automatic restart for review. If recording persists, use **Stop recording** or **Settings → Apps → SnoreTrace → Force stop** before continuing.

**Finish.** Restore any settings you changed, including Microphone access, USB debugging, Auto Blocker, Stay awake and airplane mode. Leave the app installed until your results are reviewed. No desktop connection is needed to keep the records.

### Troubleshooting

| Symptom | What to do |
|---|---|
| No devices found | Unlock, check USB debugging, reconnect the data cable and retry `adb -d get-state`. Try another direct USB port. Ubuntu can see the Galaxy for file transfer even when debugging is off. |
| USB debugging greyed out or installation blocked | Check **Settings → Security and privacy → Auto Blocker**. If Samsung identifies it as the cause, only on your own phone with a trusted desktop, you can temporarily turn it off for setup. Restore it immediately after installation. Respect managed-device restrictions. |
| Unauthorized or offline | Unlock and accept the debugging prompt. Reconnect USB, then retry. If necessary toggle USB debugging off and on. |
| More than one device | Disconnect other USB Android devices. Keep using `adb -d`. |
| Update incompatible or version downgrade | Stop and report the exact installation error. Uninstalling would erase the app’s records. |
| Cannot start or no coverage | Check microphone access, notification permissions and the recording channel. Close other microphone apps. Note the exact error. For storage errors, check free space and tap **Retry recovery**. |

### Rebuild only if needed

From the terminal set up in step 2, run the following, then repeat step 3. If dependencies are missing, retry without `--offline` while the desktop is online.

```bash
export JAVA_HOME=/snap/gradle/current/usr/lib/jvm/java-21-openjdk-amd64
./gradlew --offline :app:assembleDebug
```

**Setup references** · [Samsung Developer options](https://www.samsung.com/us/support/answer/ANS10003430/) · [Samsung Auto Blocker](https://www.samsung.com/ca/support/mobile-devices/protect-your-samsung-galaxy-with-auto-blocker/) · [Android USB authorization](https://developer.android.com/studio/run/device) · [ADB commands](https://developer.android.com/tools/adb)
