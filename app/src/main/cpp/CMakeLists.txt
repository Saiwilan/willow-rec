cmake_minimum_required(VERSION 3.22.1)
# CXX is enabled so the NDK toolchain links the C++ runtime required by
# the vendored libcactus.a (built from C++ sources).
project(willow LANGUAGES C CXX)

add_library(willow SHARED willow_jni.c)

add_library(cactus STATIC IMPORTED)
set_target_properties(cactus PROPERTIES
    IMPORTED_LOCATION ${CMAKE_SOURCE_DIR}/cactus/${ANDROID_ABI}/libcactus.a)

target_include_directories(willow PRIVATE ${CMAKE_SOURCE_DIR}/cactus)

target_link_libraries(willow
    cactus
    c++_static
    c++abi
    android
    log
    m)

target_compile_options(willow PRIVATE -O2 -Wall)
