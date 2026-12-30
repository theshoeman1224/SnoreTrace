#!/usr/bin/env bash
# Build SnoreTrace and run it in a disposable desktop Android emulator.
set -euo pipefail
cd "$(dirname "$0")"

fail() { echo "SnoreTrace: $*" >&2; exit 1; }

avd=${1:-Pixel_9_Pro}
port=5580
serial=emulator-$port
if [[ $avd == --help || $# -gt 1 ]]; then
    echo "Usage: ./run-emulator.sh [AVD_NAME]  (default: Pixel_9_Pro)"
    exit 0
fi
[[ -n ${DISPLAY:-}${WAYLAND_DISPLAY:-} ]] || fail "Run this from your Ubuntu desktop terminal."

export ANDROID_HOME="${ANDROID_HOME:-${ANDROID_SDK_ROOT:-$HOME/Android/Sdk}}"
emulator="$ANDROID_HOME/emulator/emulator"
adb="$ANDROID_HOME/platform-tools/adb"
[[ -x $emulator && -x $adb ]] || fail "Check ANDROID_HOME ($ANDROID_HOME). Install Emulator and Platform Tools in SDK Manager."
if [[ -z ${JAVA_HOME:-} || ! -x $JAVA_HOME/bin/javac ]]; then
    for jdk in /usr/lib/jvm/java-21-openjdk-* /snap/gradle/current/usr/lib/jvm/java-21-openjdk-*; do
        if [[ -x $jdk/bin/javac ]]; then
            export JAVA_HOME="$jdk"
            break
        fi
    done
fi
[[ -n ${JAVA_HOME:-} && -x $JAVA_HOME/bin/javac ]] || fail "Install OpenJDK 21 with sudo apt install openjdk-21-jdk or set JAVA_HOME."

available=$("$emulator" -list-avds)
grep -Fxq -- "$avd" <<<"$available" || fail "No AVD named $avd. Create it in Android Studio Device Manager or pass an existing name. Available: $available"

device() { "$adb" -s "$serial" "$@"; }
check_target() {
    local name
    name=$(timeout 10 "$adb" -s "$serial" emu avd name | sed -n '1p' | tr -d '\r') || fail "Cannot identify $serial."
    [[ $name == "$avd" ]] || fail "$serial is running '$name', expected '$avd'. No APK installed."
}

echo "Building SnoreTrace..."
./gradlew --quiet :app:assembleDebug
"$adb" start-server
if device get-state >/dev/null 2>&1; then
    check_target
    echo "Reusing $avd ($serial)."
else
    "$emulator" -accel-check || fail "Enable virtualization and KVM access first."
    log_dir="${XDG_CACHE_HOME:-$HOME/.cache}/snoretrace"
    mkdir -p "$log_dir"
    log="$log_dir/emulator.log"
    echo "Opening $avd ($serial). Emulator log: $log"
    # At 3 GiB the API 37 Play image killed both the home screen and SnoreTrace during boot.
    memory_args=()
    if [[ $avd == Pixel_9_Pro ]]; then
        memory_args=(-memory 6144)
    fi
    # Give the window its own lifetime, independent of the launching terminal.
    unit=snoretrace-emulator-$port.service
    systemd-run --user --collect --unit="$unit" \
        -E DISPLAY -E WAYLAND_DISPLAY -E ANDROID_HOME -E ANDROID_AVD_HOME -E ANDROID_USER_HOME \
        -p "StandardOutput=truncate:$log" -p StandardError=inherit \
        "$emulator" -avd "$avd" -port "$port" "${memory_args[@]}" -read-only -no-snapshot -gpu software -no-audio
fi

echo "Waiting for Android to finish booting..."
deadline=$((SECONDS + 240))
until [[ $(timeout 5 "$adb" -s "$serial" shell getprop sys.boot_completed 2>/dev/null | tr -d '\r') == 1 ]]; do
    if [[ -n ${unit:-} ]] && ! systemctl --user is-active --quiet "$unit"; then
        fail "Emulator stopped during startup. See $log"
    fi
    (( SECONDS < deadline )) || fail "Timed out waiting for $serial. Check the emulator window."
    sleep 2
done
check_target
echo "Installing the debug APK on $serial..."
device install -r app/build/outputs/apk/debug/app-debug.apk
device shell wm dismiss-keyguard
result=$(device shell am start -W -S -n org.snoretrace.app/.MainActivity)
echo "$result"
grep -q '^Status: ok' <<<"$result" || fail "Android did not confirm launch."
if [[ -n ${unit:-} ]]; then
    echo "Checking that SnoreTrace stays running during startup (10 seconds)..."
    sleep 10
fi
device shell pidof org.snoretrace.app >/dev/null || fail "SnoreTrace exited or lost connection. Check: $adb -s $serial shell dumpsys activity exit-info org.snoretrace.app"
echo "SnoreTrace is open. Run this script again to refresh, or close the emulator window to quit."
