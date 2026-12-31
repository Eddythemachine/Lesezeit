cmake_minimum_required(VERSION 3.22.1)
project("neutts_jni" LANGUAGES C CXX)

# Official Neuphonic NeuTTS Mini 1 native bridge
# Expects libneutts.so / neutts.aar (built from https://github.com/neuphonic/neutts
# via scripts/build_android.sh for arm64-v8a) to be placed in jniLibs/arm64-v8a/
# or provided via Prefab when building locally with Android NDK + CMake.

add_library(neutts_jni SHARED neutts_jni.cpp)

target_include_directories(neutts_jni PRIVATE ${CMAKE_CURRENT_SOURCE_DIR})
target_compile_features(neutts_jni PRIVATE cxx_std_17)

find_library(log-lib log)

if(EXISTS "${CMAKE_CURRENT_SOURCE_DIR}/../jniLibs/${ANDROID_ABI}/libneutts.so")
    add_library(neutts SHARED IMPORTED)
    set_target_properties(neutts PROPERTIES
        IMPORTED_LOCATION "${CMAKE_CURRENT_SOURCE_DIR}/../jniLibs/${ANDROID_ABI}/libneutts.so"
    )
    target_compile_definitions(neutts_jni PRIVATE HAS_LIBNEUTTS=1)
    target_link_libraries(neutts_jni neutts ${log-lib})
else()
    target_compile_definitions(neutts_jni PRIVATE HAS_LIBNEUTTS=0)
    target_link_libraries(neutts_jni ${log-lib})
endif()
