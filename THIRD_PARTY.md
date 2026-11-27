# Attribution and licenses

HeliBoard GigaAM is licensed under GPL-3.0; see [LICENSE](LICENSE). It is a modified [HeliBoard](https://github.com/HeliBorg/HeliBoard) 4.2; HeliBoard's own credits and licences are in [README-HeliBoard.md](README-HeliBoard.md), [LICENSE-Apache-2.0](LICENSE-Apache-2.0) and [LICENSE-CC-BY-SA-4.0](LICENSE-CC-BY-SA-4.0).

The speech model was created by the GigaAM authors, not by this application. The app downloads ONNX exports by Ivan Stupakov after installation; model weights are not included in the APK or this repository.

| Component | Source | License |
|---|---|---|
| HeliBoard keyboard | [HeliBorg/HeliBoard](https://github.com/HeliBorg/HeliBoard) | GPL-3.0; parts from AOSP under Apache-2.0 |
| App icon | HeliBoard icon by Fabian OvrWrt with contributions from The Eclectic Dyslexic; background colour changed here | CC BY-SA 4.0 |
| GigaAM model and original code | [salute-developers/GigaAM](https://github.com/salute-developers/GigaAM) | MIT; notice in [third_party/GigaAM-LICENSE.txt](third_party/GigaAM-LICENSE.txt) |
| GigaAM v3 ONNX conversion | [istupakov/gigaam-v3-onnx](https://huggingface.co/istupakov/gigaam-v3-onnx) | Model card declares MIT |
| GigaAM speech core (`libgigaam_core.so`), audio capture, model download | [Servideus/gigaam-android-ime](https://github.com/Servideus/gigaam-android-ime), commit `1cc62f3` | MIT |
| Rust crates linked into `libgigaam_core.so` | listed in `native/gigaam_core/Cargo.lock` of gigaam-android-ime | MIT, Apache-2.0, ISC or Unlicense (each GPL-3.0 compatible) |
| ONNX Runtime 1.32.0 (`libonnxruntime.so`) | [microsoft/onnxruntime](https://github.com/microsoft/onnxruntime) | MIT; notice in [third_party/ONNX-Runtime-LICENSE.txt](third_party/ONNX-Runtime-LICENSE.txt) |

## Prebuilt libraries

`app/src/main/jniLibs/arm64-v8a` holds two libraries taken from a release-profile build of gigaam-android-ime commit `1cc62f36e4f3f7f4f5059b8d0550a4393b61b129`:

| File | SHA-256 |
|---|---|
| `libgigaam_core.so` | `8cc378bb5fea501ca840a12f9acf69d0d4033a2cab9287a06ce1b17346bdc20e` |
| `libonnxruntime.so` (from the `com.microsoft.onnxruntime:onnxruntime-android:1.32.0` AAR) | `cdb41e8b7d0e3cb5e000c705e9904979c3b11de6e4614d2e4398e04ae8dcb1bb` |
