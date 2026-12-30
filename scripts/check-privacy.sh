#!/usr/bin/env bash
set -eu
aapt="$ANDROID_HOME/build-tools/36.0.0/aapt2"
apk=app/build/outputs/apk/debug/app-debug.apk
permissions=$("$aapt" dump permissions "$apk")
manifest=$("$aapt" dump xmltree "$apk" --file AndroidManifest.xml)
echo "$permissions"
expected=(FOREGROUND_SERVICE FOREGROUND_SERVICE_MICROPHONE POST_NOTIFICATIONS RECORD_AUDIO WAKE_LOCK)
diff -u <(printf 'android.permission.%s\n' "${expected[@]}"; echo org.snoretrace.app.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION) \
    <(sed -n "s/^uses-permission[^']*'\([^']*\)'.*/\1/p" <<<"$permissions" | LC_ALL=C sort)
service=$(grep -A2 'org.snoretrace.app.recording.RecordingService' <<<"$manifest")
grep -E 'android:exported\([^)]+\)=false' <<<"$service"
grep -E 'android:foregroundServiceType\([^)]+\)=0x0*80$' <<<"$service"
grep -E 'android:allowBackup\([^)]+\)=false' <<<"$manifest"
grep 'android:dataExtractionRules(' <<<"$manifest"
