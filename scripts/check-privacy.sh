#!/usr/bin/env bash
set -eu
aapt="$ANDROID_HOME/build-tools/36.0.0/aapt2"
apk=app/build/outputs/apk/debug/app-debug.apk
permissions=$("$aapt" dump permissions "$apk")
manifest=$("$aapt" dump xmltree "$apk" --file AndroidManifest.xml)
echo "$permissions"
if grep -E 'uses-permission.*android\.permission\.(INTERNET|RECORD_AUDIO)' <<<"$permissions"; then
    echo "Unexpected network or microphone permission in M0" >&2
    exit 1
fi
grep -E 'android:allowBackup\([^)]+\)=false' <<<"$manifest"
grep 'android:dataExtractionRules(' <<<"$manifest"
