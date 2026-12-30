#!/usr/bin/env bash
# Exercise target selection and cold starts without touching a real emulator or phone.
set -euo pipefail
tmp=$(mktemp -d)
trap 'rm -rf -- "$tmp"' EXIT
cp "$(dirname "$0")/../run-emulator.sh" "$tmp/"
export ANDROID_HOME="$tmp/sdk" JAVA_HOME="$tmp/jdk" DISPLAY=:test
mkdir -p "$ANDROID_HOME"/{emulator,platform-tools} "$JAVA_HOME/bin"
for tool in "$tmp/gradlew" "$JAVA_HOME/bin/javac"; do
    ln -s /bin/true "$tool"
done
cat > "$ANDROID_HOME/emulator/emulator" <<'EOF'
#!/usr/bin/env bash
[[ $1 == -accel-check ]] && exit 0
[[ $1 == -list-avds ]] || exit 2
echo Pixel_9_Pro
echo Custom_AVD
EOF
export PATH="$tmp:$PATH" XDG_CACHE_HOME="$tmp/cache"
cat > "$tmp/systemd-run" <<'EOF'
#!/usr/bin/env bash
echo "$*" > launch-args
EOF
cat > "$tmp/sleep" <<'EOF'
#!/usr/bin/env bash
[[ $1 == 10 ]] && touch waited
EOF
chmod +x "$tmp/systemd-run" "$tmp/sleep"
cat > "$ANDROID_HOME/platform-tools/adb" <<'EOF'
#!/usr/bin/env bash
[[ $1 == start-server ]] && exit 0
[[ $1 == -s && $2 == emulator-5580 ]] || exit 2
shift 2
case "$*" in
    get-state) [[ ${COLD_BOOT:-} == yes ]] && exit 1; echo device ;;
    "emu avd name") echo "$TEST_AVD"; echo OK ;;
    "shell getprop sys.boot_completed") echo 1 ;;
    "install -r "*) touch installed ;;
    "shell wm dismiss-keyguard") ;;
    "shell am start "*) echo "Status: ok" ;;
    "shell pidof org.snoretrace.app")
        [[ ${EARLY_EXIT:-} == yes && -e waited ]] && exit 1
        echo 1234 ;;
    *) exit 2 ;;
esac
EOF
chmod +x "$ANDROID_HOME"/{emulator/emulator,platform-tools/adb}
cd "$tmp"
export TEST_AVD=Another_Device
if ./run-emulator.sh Missing >out 2>&1; then exit 1; fi
grep -q 'No AVD named Missing' out
if ./run-emulator.sh >out 2>&1; then exit 1; fi
grep -q "expected 'Pixel_9_Pro'" out
[[ ! -e installed ]]
export TEST_AVD=Pixel_9_Pro
./run-emulator.sh >out
grep -q 'SnoreTrace is open' out
[[ -f installed && ! -e launch-args && ! -e waited ]]

export COLD_BOOT=yes
if EARLY_EXIT=yes ./run-emulator.sh >out 2>&1; then
    echo "Launcher reported success after the app died" >&2
    exit 1
fi
grep -q 'SnoreTrace exited' out
grep -q -- '-memory 6144 ' launch-args
./run-emulator.sh >out
grep -q 'SnoreTrace is open' out
TEST_AVD=Custom_AVD ./run-emulator.sh Custom_AVD >out
grep -q -- '-avd Custom_AVD ' launch-args
if grep -q -- '-memory ' launch-args; then
    echo "Launcher overrode custom AVD memory" >&2
    exit 1
fi
echo "Emulator launcher checks passed."
