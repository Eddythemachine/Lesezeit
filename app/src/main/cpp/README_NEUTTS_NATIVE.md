# NeuTTS Mini 1 Native Android Integration Guide

This folder contains the real JNI + CMake wrapper aligned with Neuphonic's official C runtime API (`neutts.h` from https://github.com/neuphonic/neutts) for **NeuTTS Mini 1** (`neuphonic/neutts-mini-1`).

## Why `externalNativeBuild` is not pre-enabled in the cloud container
The cloud Android build environment does not include the Android NDK/CMake toolchain or prebuilt `libneutts.so` binaries, and `neuphonic/neutts-mini-1` is a gated Hugging Face model repository under the **NeuTTS Open License 1.1**.

## Enabling full local neural synthesis (`arm64-v8a`)
1. Clone `https://github.com/neuphonic/neutts` and run `scripts/build_android.sh` with the Android NDK installed to produce `libneutts.so` (or `neutts.aar`).
2. Place `libneutts.so` at `app/src/main/jniLibs/arm64-v8a/libneutts.so`.
3. Enable `externalNativeBuild` in `app/build.gradle.kts`:
   ```kotlin
   android {
     defaultConfig {
       ndk { abiFilters += listOf("arm64-v8a") }
     }
     externalNativeBuild {
       cmake {
         path = file("src/main/cpp/CMakeLists.txt")
         version = "3.22.1"
       }
     }
   }
   ```
4. Accept the **NeuTTS Open License 1.1** at `https://huggingface.co/neuphonic/neutts-mini-1`, download:
   - `neutts-backbone-q8_0.gguf` (~54.1 MB)
   - `neutts-decoder-q8_0.gguf` (~24.5 MB)
   - *(optional)* `neutts-voice-encoder-q8_0.gguf` (~49.2 MB)
5. Inside Lesezeit's **German Neural Voice** screen, either enter your personal Hugging Face read token to download them directly or import the `.gguf` files from device storage.

No private tokens are ever embedded in the app.
