[Русская версия](README.md)

# HeliBoard GigaAM

An Android keyboard whose dictation adds punctuation. It is [HeliBoard](https://github.com/HeliBorg/HeliBoard), an open keyboard much like Gboard, where the microphone key transcribes Russian speech with the [GigaAM v3](https://github.com/salute-developers/GigaAM) model on the phone, without the internet.

**[Download heliboard-gigaam.apk](https://github.com/Servideus/heliboard-gigaam/releases/latest/download/heliboard-gigaam.apk)** (latest version). Release notes are on the [releases page](https://github.com/Servideus/heliboard-gigaam/releases).

## Features

- **Dictation with punctuation.** Tap the microphone, speak, tap again. About a second later the field gets, for example: «Привет! Как дела? Сегодня я проверяю новую клавиатуру.»
- **The microphone is always visible**, on the right above the keys, as in Gboard.
- **Everything else is HeliBoard:** word suggestions, autocorrect, moving the cursor by swiping the space bar, deleting by swiping from Backspace, clipboard, themes, layouts.
- **Offline.** Voice and text stay on the phone. The internet is needed once, to download the model.

This is an unofficial build based on HeliBoard 4.2 (October 2026). It is not affiliated with the HeliBoard authors or with Sber.

## Requirements

- An arm64 phone. Almost every phone released since 2017 is one.
- Android 8.0 or newer. Tested on Android 14 (Infinix X6833B).
- About 500 MB of free space while the model downloads. After that the model takes 226 MB.
- Internet, once, to download the model (226 MB). Over mobile data, and roaming above all, the carrier may charge for it; Wi-Fi is easier.

## Install

1. Download [heliboard-gigaam.apk](https://github.com/Servideus/heliboard-gigaam/releases/latest/download/heliboard-gigaam.apk) and open it on the phone.
2. Android asks whether apps from this source may be installed. Allow it. Google Play Protect may warn about an unknown app; it does so for every app from outside the Play Store.
3. Open «HeliBoard GigaAM». The setup wizard enables and selects the keyboard. Android warns that a keyboard can collect typed text; it shows this for every third-party keyboard (see Privacy).
4. On the wizard's last step, tap «Скачать модель для диктовки», then «Скачать». The download runs in the background, so the window can be closed: the microphone opens it again later and checks the files. If you skip this step, the same window opens on the first microphone tap.
5. Open any text field and tap the microphone on the right above the keys. The first time, allow microphone access.
6. Done. Tap the microphone, speak, tap it again.

The Russian suggestion dictionary is built in. Other settings are described in the [HeliBoard wiki](https://github.com/HeliBorg/HeliBoard/wiki).

## Glide typing

Glide typing means entering a word with one finger stroke across the letters. As in HeliBoard, it needs Google's closed-source library. It cannot be shipped with the app, so it is loaded once by hand:

1. Download `libjni_latinime.so` from the **arm64-v8a** folder [here](https://github.com/erkserkserks/openboard/tree/master/app/src/main/jniLibs) to the phone (the link comes from the [HeliBoard FAQ](https://github.com/HeliBorg/HeliBoard/wiki/FAQ)).
2. Open the keyboard settings (gear on the bar) → **Advanced** → **Load gesture typing library** and pick the file.
3. The app checks the file's checksum. If it warns about an unknown file, the download is the wrong one: better not load it.
4. In **Gesture typing**, turn on **Enable gesture typing**.

The library does not affect GigaAM dictation. Loading outside code means trusting its source; the app only checks that the file matches a known version.

## Privacy

- Speech is transcribed only on the phone. Neither sound nor text is sent anywhere.
- The app asks for internet access only to download the model from huggingface.co through Android's download manager. Each model file is checked against its SHA-256 hash. Stock HeliBoard uses no internet at all; apart from the microphone, this is the only permission difference.
- Recording runs only from one tap on the microphone to the next.

## Limits

- Dictation is Russian only, as is the GigaAM model.
- Glide typing has to be enabled by hand; see «Glide typing».
- After a dictation the model stays in memory for a minute (about 0.4 GB), then it is unloaded. The next recording loads it again while you speak.
- The model cannot be deleted or downloaded again from the app yet, only by uninstalling the app.
- Stock HeliBoard settings do not carry over by themselves. HeliBoard's settings backup can save and restore them.

## For developers

What differs from HeliBoard 4.2 and how to build: [GIGAAM.md](GIGAAM.md). The speech core (Rust, ONNX Runtime) lives in [gigaam-android-ime](https://github.com/Servideus/gigaam-android-ime); this repository holds its built libraries.

## License

GPL-3.0, as HeliBoard ([LICENSE](LICENSE)). The icon is HeliBoard's with a changed background colour, under CC BY-SA 4.0. Credits for the model, ONNX Runtime and other parts: [THIRD_PARTY.md](THIRD_PARTY.md). HeliBoard's own description: [README-HeliBoard.md](README-HeliBoard.md).
