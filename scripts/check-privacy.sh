#!/usr/bin/env bash
set -eu
aapt="$ANDROID_HOME/build-tools/36.0.0/aapt2"
apk=${1:-app/build/outputs/apk/debug/app-debug.apk}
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

# The model hash also pins its embedded 521 labels.
unzip -p "$apk" assets/yamnet.tflite | sha256sum -c <(echo '4d8b4a53282dc83ef04e3e7dbc4fbc98082e34e44ed798e16c3a0cdd4c584faf  -')
for notice in Apache-2.0.txt LiteRT-LICENSE.txt NOTICE.txt; do
    unzip -p "$apk" "assets/$notice" | cmp - "app/src/main/assets/$notice"
done
if unzip -Z1 "$apk" | grep -Ei '\.(pcm|wav|flac|mp3|aac|m4a|opus|ogg)$'; then
    echo "Unexpected packaged audio" >&2
    exit 1
fi
