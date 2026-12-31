# Personal release candidate

0.7.0-rc1 (7), application ID `org.snoretrace.app`. Compile and target SDK 37, minimum 26. The disposable API 37 emulator runs with host audio off. Earlier Samsung M1 testing predates inference. No later physical performance, battery or detection claim. See the [hardware checklist](SAMSUNG_RC.md) before relying on the app.

## Build

Use a clean checkout and the pinned tools in the [README](../README.md#build-on-ubuntu). Run the debug, lint and privacy commands there, then run these additional commands. Omit `--offline` for first-time dependency resolution. The release APK has no signing configuration. These steps reproduce the build procedure without promising byte-identical output.

```bash
./gradlew --offline :app:assembleRelease
bash scripts/check-privacy.sh app/build/outputs/apk/release/app-release-unsigned.apk
./gradlew --offline :app:dependencies --configuration releaseRuntimeClasspath
```

Review merged permissions, backup exclusions and assets on both variants. Preserve the [notices](../app/src/main/assets/NOTICE.txt), Apache license and full embedded LiteRT terms. Reviewed release runtime POM license declarations for AndroidX, Kotlin, coroutines, JetBrains annotations, JSpecify and LiteRT. Guava ListenableFuture inherits the [Guava license](https://github.com/google/guava/blob/master/LICENSE). See [model provenance and fixture restrictions](DETECTION.md). Keep test fixtures outside release sources.

## Sign locally only when ready

Use one long-lived personal key with the [Android command-line signing procedure](https://developer.android.com/build/building-cmdline#sign_cmdline). Keep the private keystore and its secure recovery copy outside this checkout. Protect passwords independently. Enter passwords at prompts. Create the key once only, skipping the first block for existing keys.

```bash
umask 077
mkdir -p "$HOME/.local/share/snoretrace-keys"
keytool -genkeypair -keystore "$HOME/.local/share/snoretrace-keys/personal.jks" \
  -alias personal -keyalg RSA -keysize 3072 -validity 10000
```

```bash
tools="$ANDROID_HOME/build-tools/36.0.0"
out=app/build/outputs/apk/release
"$tools/zipalign" -P 16 -f 4 "$out/app-release-unsigned.apk" "$out/aligned.apk"
"$tools/apksigner" sign --ks "$HOME/.local/share/snoretrace-keys/personal.jks" \
  --ks-key-alias personal --out "$out/personal.apk" "$out/aligned.apk"
"$tools/apksigner" verify --verbose "$out/personal.apk"
bash scripts/check-privacy.sh "$out/personal.apk"
```

[apksigner](https://developer.android.com/tools/apksigner) must run after alignment. Increment versionCode for subsequent releases. Updates require the same signing identity. Debug and personal builds typically use different identities. Uninstalling deletes all local data including irreplaceable clips. Prefer a separate test profile or device. A metadata backup cannot restore clips. There is no automatic publication step.
