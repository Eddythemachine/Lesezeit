# NeuTTS Mini 1 setup
1. Put `neutts.aar` (built with neutts/runtime/scripts/build_android.sh) in `app/libs/`.
2. Put `jonas.mtv` in `app/src/main/assets/voices/`.
3. In Android Studio's SDK Manager install "NDK (Side by side)" and "CMake".
4. Build for a 64-bit ARM phone. Do not put libneutts.so in jniLibs.
