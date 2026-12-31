cmake_minimum_required(VERSION 3.22.1)
project("neutts_jni" LANGUAGES CXX)

# libneutts.so and neutts.h come from app/libs/neutts.aar (prefab).
find_package(neutts REQUIRED CONFIG)

add_library(neutts_jni SHARED neutts_jni.cpp)
target_compile_features(neutts_jni PRIVATE cxx_std_17)
target_link_libraries(neutts_jni neutts::neutts log)
