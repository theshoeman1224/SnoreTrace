# Offline detection · yamnet-1/r1

## Reproducible inputs

The app bundles the unmodified [MediaPipe YAMNet float32/1 model](https://storage.googleapis.com/mediapipe-models/audio_classifier/yamnet/float32/1/yamnet.tflite) with its embedded labels. The SHA-256 matches [Google's sample](https://github.com/google-ai-edge/mediapipe-samples/blob/main/examples/audio_classifier/android/app/download_model.gradle.kts). To independently verify from the repository root, run the following on a connected development host.

```bash
curl -fsSL --proto '=https' --proto-redir '=https' https://storage.googleapis.com/mediapipe-models/audio_classifier/yamnet/float32/1/yamnet.tflite -o build/yamnet-check.tflite
echo '4d8b4a53282dc83ef04e3e7dbc4fbc98082e34e44ed798e16c3a0cdd4c584faf  build/yamnet-check.tflite' | sha256sum -c -
cmp build/yamnet-check.tflite app/src/main/assets/yamnet.tflite
unzip -p app/src/main/assets/yamnet.tflite yamnet_label_list.txt | nl -v0
```

Run after building so `build/` exists. The packaged check hashes the APK asset on every CI build. Metadata and the [model card](https://huggingface.co/litert-community/MediaPipe-AudioClassifier-YAMNet) identify Apache 2.0. The APK includes attribution, Apache 2.0 and the complete LiteRT AAR licence, including third-party terms. Retain them on redistribution.

Use the standalone [LiteRT CPU Interpreter](https://ai.google.dev/edge/litert/android) 1.4.2, one thread, one instance per session. Inspected the [MediaPipe Tasks Audio 1.5.0 AAR](https://dl.google.com/dl/android/maven2/com/google/mediapipe/tasks-audio/1.5.0/tasks-audio-1.5.0.aar) and [core dependencies](https://dl.google.com/dl/android/maven2/com/google/mediapipe/tasks-core/1.5.0/tasks-core-1.5.0.pom). That wrapper requires API 28 and pulls in Data Transport. Direct inference preserves API 26 and avoids those dependencies. No Play Services runtime or network request is needed.

## Fixed rules

- Mono PCM16 at 16,000 Hz divided by 32,768. Input float32 `[15600]`, output `[1,521]`. Window 975 ms, hop 480 ms. Skip incomplete tails. Each full window owns its central 7,680 frames. This leaves 247.5 ms at each edge for context. No positive interval shorter than one hop.
- Accept Snoring (zero-based index 38) at ≥0.35 and strictly above the maximum of speech classes 0–5, cough 42, mechanical fan 406 and silence 494. Reject invalid scores. [Breathing](https://research.google.com/audioset/ontology/breathing.html) includes snoring. Treating it as a veto missed a strong positive in the [fixture run](TEST_RESULTS.md#m2-verification).
- Combine adjacent hits into intervals of up to eight hops, splitting longer runs without overlap. Group intervals separated by at most two missed hops (960 ms) into one episode. Exclude those missed hops from detected time. A sample discontinuity always starts a new window and episode.
- Save one example per episode, covering the first interval plus 3,960 frames on each side. Source duration 0.975–4.335 s. The AAC encoder may add padding. Even continuous positives produce a single bounded example per uninterrupted episode. Negative windows alone never trigger storage. Context and false positives can contain speech.
- Relative intensity uses RMS of the interval's central samples divided by 32,768. Light below 0.02, moderate from 0.02 to below 0.10, loud from 0.10. Gain, distance and hardware affect these values. They convey neither sound pressure nor clinical severity. No sensitivity control.

These are initial engineering choices. [M2 acceptance by exception](TEST_RESULTS.md#m2-verification) leaves [real microphone and overnight checks](TEST_PLAN.md#samsung-m2) open. Preserve the version on existing sessions if any rule changes.

## Development fixtures only

Use [Karol J. Piczak's ESC-50](https://github.com/karolpiczak/ESC-50/tree/33c8ce9eb2cf0b1c2f8bcf322eb349b6be34dbb6) under [CC BY-NC 3.0](https://creativecommons.org/licenses/by-nc/3.0/) for local noncommercial evaluation. See the [source credits](https://github.com/karolpiczak/ESC-50/blob/33c8ce9eb2cf0b1c2f8bcf322eb349b6be34dbb6/LICENSE). The script resamples five-second clips to 16 kHz mono PCM16. Freesound IDs and creators follow.

| Case | Source |
|---|---|
| snore1–4 | 20545 sirplus, 27403 and 27405 ermine, 39937 dobroide |
| breathing, cough, wind | 18631 Walter_Odington, 19111 Fratz, 137296 Benboncan |
| quiet, speech, fan | FFmpeg silence, Flite SLT synthesis and seeded low-pass pink noise as a fan proxy |
| mixed | Equal-weight snore1 and synthesized speech |

Only the optional test APK gets the generated files. Do not commit or redistribute the fixtures or that APK. `./gradlew :app:clean` clears generated test assets along with other app build outputs. See the [test plan](TEST_PLAN.md#m2-checks).
