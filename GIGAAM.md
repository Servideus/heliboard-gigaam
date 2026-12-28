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
- `src/main/jniLibs/arm64-v8a`: prebuilt `libgigaam_core.so` and `libonnxruntime.so`. The core is from
  gigaam-android-ime commit 3b9a2ce (branch `feat/gigaam-v4` there); ONNX Runtime is 1.32.0 from its Maven AAR.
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

The mic key opens `gigaam/ModelDownloadActivity` when the model is missing. It downloads the four
files (about 253 MB) from huggingface.co through the system DownloadManager (resumes, waits for the
network, goes on after the screen closes), then checks size and SHA-256 and moves each file in.
`com/servideus/gigaamime/data/ModelRepository.kt` and `ModelSpec.kt` are copied from
gigaam-android-ime; only the folder (`noBackupFilesDir`) and the notification string differ.
The `INTERNET` permission is added for this download only; HeliBoard itself has none.

The model goes to `no_backup/models/gigaam-v4-e2e-rnnt-int8` (kept out of Android backup).
To skip the download on the debug build, copy the files with adb:

```
adb push <model files> /data/local/tmp/gigaam-model/
adb shell "run-as com.servideus.gigaamboard.debug mkdir -p /data/user/0/com.servideus.gigaamboard.debug/no_backup/models/gigaam-v4-e2e-rnnt-int8"
adb shell "cat /data/local/tmp/gigaam-model/<file> | run-as com.servideus.gigaamboard.debug sh -c 'cat > /data/user/0/com.servideus.gigaamboard.debug/no_backup/models/gigaam-v4-e2e-rnnt-int8/<file>'"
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

Before publishing: notices for ONNX Runtime and the GigaAM model are missing. (Added before 1.0.0, in
`third_party/`.)

## Verification: 2026-11-21, release 1.0.0

Signed release APK `heliboard-gigaam.apk`, SHA-256 `9a17e368ebd5f9d036a49bb1877946a8356548ea04fb694852ac14ed1971f44e`,
certificate SHA-256 `2b2f7ac8014cd662d78eafd1638f18edba96f3c7525b7c805908a637851835ad` (the key of
gigaam-android-ime 0.3.x), schemes v2 and v3, `zipalign -c` passed, package `com.servideus.gigaamboard`
1.0.0 (4201001). Fresh install on the Infinix X6833B, Android 14, next to the debug build:

- The setup screen greets «HeliBoard GigaAM»; the keyboard was enabled and selected with `ime`.
- First mic press: the system microphone dialog. Second press: the download window («Модель GigaAM»).
- «Скачать», then the window was closed at 10 %. 90 s later a mic press reopened it, it checked the
  files and said the model was ready. So the download finishes even when the window was closed.
- Dictation after «приве» typed with key taps: «Приве Привет! Как дела? Сегодня я проверяю новую
  клавиатуру.» 1.3 s after stop. No crash in logcat, so R8 kept the JNI bridge and coroutines.

Not tested on the release: Wi-Fi off (the download should wait), a permanent microphone denial,
the cancel button and retry, Android 8 to 13, other phones.

## 2026-11-21: any network, with a warning (1.0.1)

1.0.0 downloaded over Wi-Fi only. The owner decided the network is the user's choice: 1.0.1 has one
«Скачать» button, DownloadManager's defaults (any network, roaming included), and a short warning in
the text that mobile data, roaming above all, may cost money. A two-button version (Wi-Fi / mobile)
was built and tried on the phone and then dropped as needless.

Release 1.0.1 (`heliboard-gigaam.apk`, SHA-256 `cf4640d2537b44e0e859126833633b23fcf2ec258cb90459aabb90767a5b9e2a`,
same certificate) installed over 1.0.0 on the phone: the downloaded model, the microphone permission and
the default-keyboard choice stayed; dictation typed «Обновление установилось, модель на месте.» 0.9 s
after stop. On the debug build the download window showed the warning and one «Скачать» button, the
download started and «Отменить» stopped it. Not tested: a download over real mobile data.

## 2026-11-22: shorter model window, model step in setup

A friend's phone with a large font cut off the model window: the text did not fit and the button was
hidden. The text is now three short sentences, the window scrolls and uses the MinWidth dialog theme.
The setup wizard's last step shows «Скачать модель для диктовки» while the model is missing.

Checked on the debug build (Infinix X6833B, Android 14, normal font size): step 3 showed the new row;
it opened the model window with the short text and one «Скачать» button, all on screen. With the
model copied in, the window said the model is ready, and after «Готово» the row was gone.
Not tested: a large system font, the download from the wizard itself.

Release 1.0.2 (`heliboard-gigaam.apk`, SHA-256 `4ba1f461b8758e85ca8b35c8ba7ec2c7e6969233638ef1d186993b8540dfe3be`,
same certificate, v2 and v3, aligned) installed over 1.0.1: the keyboard stayed the default one and the
microphone permission stayed. Dictation on 1.0.2 itself was not tried; its code did not change.

## 2026-11-27: ONNX Runtime 1.32.0

`libonnxruntime.so` replaced with the one from the `onnxruntime-android:1.32.0` AAR (36 MB, was 18 MB;
the debug APK is now 41 MB). Reason: on the Infinix X6833B the encoder ran 7 to 13 % faster on the
eval clips of gigaam-android-ime, with the same text word for word (details in its
`docs/verification.md`). `libgigaam_core.so` did not change.

Debug build on the Infinix X6833B: the TTS phrase from the PC speakers appeared in a Chrome textarea
word for word 1.1 s after the second mic press (`postStopMs=949`), no crash in logcat. The release
keyboard was then restored as the default and the debug one disabled. Release 1.0.3 (versionCode 4201004) was built unsigned: 36 MB, was 28 MB. Not tested: the release build on a phone.

Release 1.0.3 (`heliboard-gigaam.apk`, SHA-256 `7c7fb528779af2938a829dd4bb42b359df2019335b6178c4f4bbb6e756ae62aa`,
same certificate, v2 and v3, aligned) installed over 1.0.2 on the phone: it stayed the default keyboard
with the model and the microphone permission. Dictation on the release itself typed the TTS phrase
word for word 1.1 s after stop (`postStopMs=901`), no crash in logcat.

## 2026-12-10: review fixes (branch `fix/review-2026-12`)

- If the end of a recording fails to transcribe, the pieces transcribed during the recording are
  still typed, with the note «GigaAM: конец записи не распознан». Before, the whole text was lost.
- If the text field changed before the text was ready, the text goes to the clipboard. The
  suggestion strip then shows HeliBoard's clipboard suggestion (the text; a tap pastes it), or the
  note «поле сменилось, текст скопирован в буфер обмена» when that suggestion is off.
  Before, the text was dropped without a word.
- Dictation messages are notes in the suggestion strip, not toasts. On Android 16 the system hid
  the keyboard's toasts (`Suppressing toast ... by user request`), likely because the app has no
  notification permission. A toast is left only for the case when the keyboard is hidden. A note
  cancels the pending strip update: after typed text (END_FAILED) that update would clear it.
- "Another field" means a new input start (`onStartInput`) after stop. The first version compared
  `packageName#fieldId`, but Chrome gives every web field `fieldId=-1`, so the text went into the
  next field of the same page. Chrome restarts input on each field switch, so the count sees it.
- Closing the keyboard during transcription (`release()`) no longer reports a transcription error,
  and the dictation state returns to idle.
- The model window has a «Удалить» button with a confirmation. Settings got the row «Модель для
  диктовки», which opens that window.
- CI: `build-test-auto.yml` also runs on pushes to `gigaam` and uses Java 21 (Robolectric needs it
  for SDK 36). `gradle.properties` sets `android.onlyEnableUnitTestForTheTestedBuildType=false`:
  under AGP 9 the CI task `testRunTestsUnitTest` does not exist without it.

Checked on the PC: the debug APK builds (`HeliBoard-GigaAM-1.0.3-debug.apk`, 41 MB), and the new
`GigaamDictationTest` passes 5 of 5. The Robolectric unit tests did not run: this PC has only Java 17.
Not tested: the phone, the CI run itself.

Checked on BlueStacks (Android 16, arm64 code by translation; TTS from the PC speakers), debug build:
the settings row, model download, «Удалить» with «Отменить» and with the real delete, the mic key
without a model (opens the model window). Dictation in one field types the text; a switch to the
next field of the same page or to Chrome's address bar after stop leaves the field empty and
shows the clipboard suggestion or the note; a tap on the suggestion pastes the text; silence shows
«GigaAM: речь не распознана» in the strip. END_FAILED was checked with a temporary build that
reported it after every text: the text was typed and the note stayed until the next key press.

Checked on the phone (Infinix X6833B, Android 14; TTS from the PC speakers), debug build
`950a6b04`: dictation in one Chrome field types the text (1.4 s after stop); a switch to the next
field after stop leaves it empty and shows the clipboard suggestion, and a tap pastes the text;
silence shows «GigaAM: речь не распознана»; a word dictated into the native settings search field
is typed there, nothing goes to the clipboard. Not tested: a real END_FAILED.

Upstream: HeliBoard `main` is 67 commits past 4.2, with only 4.3 betas. A trial merge
(`git merge-tree`) conflicts in 3 files: `app/build.gradle.kts`, `KeyboardSwitcher.java`,
`InputLogic.java`. Plan: merge after 4.3 is released.

The first CI run (PR #1) failed in two link tests of `XLinkTest` that had never run on this fork.
`readmeLinks` took file names in the README (`heliboard-gigaam.apk`, `README-HeliBoard.md`) for
links; it now checks only http(s) links. `layoutsLinks` hit the site of Roccobot's Layout Maker,
which is gone (404, its repository too); `layouts.md` now points only to its discussion.

Release 1.0.4 (versionCode 4201005, merge of PR #1; `heliboard-gigaam.apk`, 35.7 MB, SHA-256
`c5e7a2b7263ee4dc366c7d96b17d326b423831592cf62c270bec5a64ac41b07b`, same certificate, v2 and v3,
aligned) installed over 1.0.3 on the phone: it stayed the default keyboard with the model and the
microphone permission. Dictation on the release typed the TTS phrase word for word 1.2 s after stop
(`postStopMs=1227`); a switch to the next field after stop left it empty and showed the clipboard
suggestion. No crash in logcat.

## 2026-12-10: spaces before signs (branch `fix/space-before-symbols`)

Dictation lost the space before some signs: «стоит$50», «обед— 20€», «Москва— столица». The cause
was the core's decoder (gigaam-android-ime `gigaam.rs`): it dropped every space before a non-word
character, though the model marks these spaces itself (`▁—`, `▁«`, `▁₽`, a lone `▁` before `$`).
`libgigaam_core.so` is now built from gigaam-android-ime commit 8534962, which drops a space only
before closing punctuation (`. , ? ! : ; … » % °`).

Debug build on the Infinix X6833B (TTS from the PC speakers): «Билет стоит $50, а обед — 20 €.» and
«Москва — столица России. Утро — лучшее время для работы.»; release 1.0.4 gave «стоит$50»,
«обед— 20€», «Москва— столица» for the same phrases.

Release 1.0.5 (versionCode 4201006; `heliboard-gigaam.apk`, 35.7 MB, SHA-256
`8330c517d773759f79e1ba27159acf289815c0a4e61b8a4bb2025a00cecd5bf5`, same certificate, v2 and v3,
aligned) installed over 1.0.4 on the phone: it stayed the default keyboard. Dictation on the release
typed «Билет стоит $50, а обед — 20 €.» and «Москва — столица России. Утро — лучшее время для
работы.» No crash in logcat.

## 2026-12-28: GigaAM v4 (branch `feat/gigaam-v4`)

The model is GigaAM v4 e2e-RNNT int8 instead of v3; reasons and PC measurements are in `docs/verification.md`
of gigaam-android-ime. After an update the mic key opens the model window, because v4 must be downloaded;
once it is installed, the v3 folder is deleted. `GigaamDictation` takes the model id and file list from
`ModelSpec.kt` instead of its own copy.

Checked on the PC: the debug APK builds, `GigaamDictationTest` passes, the four download addresses answer
with the expected sizes.

Checked on the phone (Infinix X6833B, Android 14; TTS from the PC speakers), debug build `57687a73` installed
over 1.0.4, model copied with adb: two dictations in one Chrome field typed «Привет. Сегодня хорошая погода, и я
проверяю голосовой ввод. Билет стоит 2500 рублей, встреча 12 октября в 15:30.» (`postStopMs` 902 and 907). PSS
170 MB before, 503 and 517 MB after the dictations, 227 MB after the model was unloaded. No crash in logcat.
Speed and memory next to v3 are in `docs/verification.md` of gigaam-android-ime.

The user then dictated with their own voice on the same build and reported every word correct. The log has two
dictations (`postStopMs` 710 and 1546) and no crash; the texts were not read from the phone.

In-app download, same build, with only the v3 folder in the app: the mic key opened the model window (253 MB),
the download over home Wi-Fi and the check took under 30 s, all four files match the SHA-256 in `ModelSpec.kt`,
and the v3 folder was gone. The first dictation after it typed «Билет стоит 200 рублей встреча 12 октября в
15:30.» instead of «2500 рублей, встреча». The cause is unknown (room noise or lost audio are both possible).
It did not come back: the same phrase was right in 13 later dictations, 6 of them right after the encoder file
was rewritten and the process restarted. Four more results could not be read and two attempts gave no text; the
script tapped the mic without waiting for the keyboard, and with the wait 6 of 6 gave text.

Release 1.0.6 (versionCode 4201007; `heliboard-gigaam.apk`, 35.7 MB, SHA-256
`0134d31ba1f338abc55e78a8ce024f4c77f42e948e22592835b58bd013cdac97`, same certificate, v2 and v3, aligned)
installed over 1.0.5 on the phone: keyboard settings and the microphone permission stayed. The mic key opened
the model window; v4 was in place 31 s after «Скачать». Free space fell by 31 MB, which fits 253 MB added and
the 226 MB of v3 removed (a release build does not let adb list its folder). Three dictations of two TTS
phrases came out word for word (`postStopMs` 1038, 771 and 934). No crash in logcat.

Not tested: a v4 download cut off by the network.
