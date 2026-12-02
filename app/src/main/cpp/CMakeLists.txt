cmake_minimum_required(VERSION 3.22.1)
project(subwhisper LANGUAGES C CXX)

# (v1532) whisper.cpp لوحده (ggml بتاعه هو): من غير llama. بيتبني على arm64 بس؛ باقي المعماريات بتاخد مكتبة فاضية عشان الـAPK يتثبّت.
add_library(subabi SHARED stub.cpp)

if(ANDROID_ABI STREQUAL "arm64-v8a")
    set(CMAKE_C_FLAGS "${CMAKE_C_FLAGS} -ffunction-sections -fdata-sections")
    set(CMAKE_CXX_FLAGS "${CMAKE_CXX_FLAGS} -ffunction-sections -fdata-sections")
    include(FetchContent)
    set(BUILD_SHARED_LIBS OFF CACHE BOOL "" FORCE)
    set(GGML_NATIVE OFF CACHE BOOL "" FORCE)
    set(GGML_OPENMP OFF CACHE BOOL "" FORCE)
    # (v1536) armv8-a الافتراضي بس: أأمن لكل معالجات arm64 — dotprod كان بيموّت التطبيق على أجهزة من غيره
    set(WHISPER_BUILD_TESTS OFF CACHE BOOL "" FORCE)
    set(WHISPER_BUILD_EXAMPLES OFF CACHE BOOL "" FORCE)
    set(WHISPER_BUILD_SERVER OFF CACHE BOOL "" FORCE)
    set(WHISPER_SDL2 OFF CACHE BOOL "" FORCE)
    FetchContent_Declare(whisper_src
        GIT_REPOSITORY https://github.com/ggml-org/whisper.cpp.git
        GIT_TAG v1.9.5
        GIT_SHALLOW TRUE)
    FetchContent_MakeAvailable(whisper_src)

    add_library(subwhisper SHARED jni.cpp)
    target_compile_features(subwhisper PRIVATE cxx_std_17)
    target_link_libraries(subwhisper whisper log)
    target_link_options(subwhisper PRIVATE -Wl,--gc-sections -Wl,--exclude-libs,ALL)
endif()

# (v1570) جسر SenseVoice (svbridge): صغير (كيلوبايتات) وبيتبني لكل المعماريات — مكتبات sherpa-onnx/onnxruntime
# نفسها بتتنزّل من مركز الموديلات وتتفتح بـ dlopen وقت التشغيل، فحجم الـAPK مايزيدش (قرار علي).
add_library(svbridge SHARED svbridge.cpp)
target_compile_features(svbridge PRIVATE cxx_std_17)
target_link_libraries(svbridge log dl)
