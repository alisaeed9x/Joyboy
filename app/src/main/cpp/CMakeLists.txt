cmake_minimum_required(VERSION 3.22.1)
project(joyboy_native LANGUAGES C CXX)

# (v572) مكتبة فاضية: وجودها بس هو اللي بيخلّي الـAPK فيه lib/armeabi-v7a فالتلفزيونات 32 بت تقبل التثبيت.
add_library(subabi SHARED stub.cpp)

# (v1570) جسر SenseVoice (svbridge): صغير (كيلوبايتات) وبيتبني لكل المعماريات — مكتبات sherpa-onnx/onnxruntime
# نفسها بتتنزّل من مركز الموديلات وتتفتح بـ dlopen وقت التشغيل، فحجم الـAPK مايزيدش (قرار علي).
# (v1583) اتشال محرك ويشبر المحلي بالكامل (subwhisper + whisper.cpp + jni.cpp) — حذف نهائي بطلب علي.
add_library(svbridge SHARED svbridge.cpp ortbridge.cpp)
target_compile_features(svbridge PRIVATE cxx_std_17)
target_link_libraries(svbridge log dl)

# محرك تليجرام (TinyASR): الجسر بس، والمكتبة نفسها بتتنزّل وقت الحاجة
add_library(tabridge SHARED tabridge.cpp)
target_compile_features(tabridge PRIVATE cxx_std_17)
target_link_libraries(tabridge dl)

# (v2228 — طلب علي) تحميل الصوت MP3: مكتبة LAME الصغيرة (LGPL) كمكتبة مشتركة لوحدها
file(GLOB LAME_SRC ${CMAKE_CURRENT_SOURCE_DIR}/lame/*.c)
add_library(mp3bridge SHARED mp3bridge.c ${LAME_SRC})
target_compile_definitions(mp3bridge PRIVATE HAVE_CONFIG_H)
target_include_directories(mp3bridge PRIVATE ${CMAKE_CURRENT_SOURCE_DIR}/lame)
target_link_libraries(mp3bridge m)
