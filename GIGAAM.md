# HeliBoard GigaAM

HeliBoard 4.2 with on-device Russian dictation from [gigaam-android-ime](https://github.com/Servideus/gigaam-android-ime)
on the mic key. The mic key records; the second press stops and types the text with punctuation.
Licence: GPL-3.0, as HeliBoard.

## What differs from HeliBoard 4.2

- App id `com.servideus.gigaamboard`, name «HeliBoard GigaAM», own provider authorities, so it installs
  next to HeliBoard. minSdk 26, arm64-v8a only (the GigaAM core is built for arm64).
- `RECORD_AUDIO` permission; `gigaam/MicPermissionActivity` asks for it on the first mic press.
- `gigaam/GigaamDictation.kt`: recording and transcription, taken from the GigaAM keyboard.
  `com/servideus/gigaamime/...`: `AudioCapture` and the JNI bridge, kept in their package so the
  JNI names of `libgigaam_core.so` match.
- `src/main/jniLibs/arm64-v8a`: prebuilt `libgigaam_core.so` and `libonnxruntime.so` (ONNX Runtime
  1.22.0) from gigaam-android-ime commit 1cc62f3.
- `LatinIME`: the voice key toggles GigaAM instead of switching to another voice keyboard; the text
  goes in through `onTextInput`, like emoji search. A half-typed word is committed as typed first
  (no autocorrect), and the text ends in a phantom space like a picked suggestion: a word typed next
  gets a space, punctuation does not (`InputLogic.hasPhantomSpace` / `setPhantomSpaceAfterDictation`).
  Hiding the keyboard stops a recording.
- The voice key shows without another voice keyboard and is pinned by default (right of the
  suggestion strip). It turns red while recording and fades while transcribing.
- The model is unloaded 60 s after the last dictation (about 0.4 GB freed) and loads again
  while the next recording runs.

## Model

The mic key opens `gigaam/ModelDownloadActivity` when the model is missing. It downloads the five
files (about 227 MB) from huggingface.co through the system DownloadManager (resumes, waits for the
network, goes on after the screen closes), then checks size and SHA-256 and moves each file in.
`com/servideus/gigaamime/data/ModelRepository.kt` and `ModelSpec.kt` are copied from
gigaam-android-ime; only the folder (`noBackupFilesDir`) and the notification string differ.
The `INTERNET` permission is added for this download only; HeliBoard itself has none.

The model goes to `no_backup/models/gigaam-v3-e2e-rnnt-int8` (kept out of Android backup).
To skip the download on the debug build, copy the files with adb:

```
adb push <model files> /data/local/tmp/gigaam-model/
adb shell "run-as com.servideus.gigaamboard.debug mkdir -p /data/user/0/com.servideus.gigaamboard.debug/no_backup/models/gigaam-v3-e2e-rnnt-int8"
adb shell "cat /data/local/tmp/gigaam-model/<file> | run-as com.servideus.gigaamboard.debug sh -c 'cat > /data/user/0/com.servideus.gigaamboard.debug/no_backup/models/gigaam-v3-e2e-rnnt-int8/<file>'"
```

## Build on Windows

`./tools/gigaam-build.ps1` (debug APK). Needs Android platform 37.0 and NDK 28.0.13004108.

## Verification: 2026-11-21

Debug build on an Infinix X6833B, Android 14, next to the stock HeliBoard 4.2 (both installed at once).

- The mic key sits on the right of the collapsed suggestion strip from the first start.
- First press without the permission opened the system dialog; after «allow», a press without the model
  logged the model path (the toast itself was not captured). The model was then copied with adb.
- TTS phrase from the PC speakers in a Chrome textarea: «Привет! Как дела? Сегодня я проверяю новую
  клавиатуру.» appeared 1.3 s after the second press (first dictation, model loaded during recording).
  The key was red while recording and its usual colour after.
- A second dictation right after: one space between the sentences, 0.9 s after stop.
- Spacing, read exactly (the test page URL-encodes the field into its title, because a page title
  collapses spaces; earlier spacing results above came from the collapsed title): with real key taps,
  «приве» showed Russian suggestions. Dictation after the half-typed word gave «Приве Как дела?»
  (before the fix it autocorrected to «Привело»); after the picked suggestion «Привело Как дела?»
  (before: two spaces); two dictations in a row, one space; a comma right after, «пробелов.,»
  (before: «пробелов. ,»); a letter right after, «дела? п».
- System Back during speech: the phrase was transcribed and inserted, no crash in logcat.
- In-app download (same day): with the model moved away, the mic key opened the download screen;
  «Скачать» fetched 226 MB over home Wi-Fi in about a minute with a progress bar, all five files
  passed the SHA-256 check, and the next dictation typed the phrase 1.6 s after stop.
- Space-bar swipe of 70 px left moved the cursor 2 letters.
- Keyboard process after dictation: 558 MB PSS (the model stayed loaded).
- Later the same day: the model is unloaded 60 s after the last dictation. PSS 179 MB before,
  640 MB right after a dictation, 223 MB 70 s later («Model unloaded» in the log). The next
  dictation reloaded it while recording; its text came 0.9 s after stop.

Not tested: the wrong-field guard (text dropped when the field changes before the result), the release
build, a download cut off by the network, not enough free space, the cancel button, the failed state with
retry, a download over mobile data (DownloadManager allows it by default), finishing a download that
completed while the screen was closed (the files are checked and moved in only while it is open).
Once the model is installed, nothing reopens the download screen or deletes the model.

Before publishing: notices for ONNX Runtime and the GigaAM model are missing.
