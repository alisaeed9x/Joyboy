# v14.65 — حذف المحركات القديمة (موجة 1: الملفات والنيتف)

1. [حذف] GroqPipe وWhisperPipe وOffline وOffLang وOffload وStt وLocalMt وModelsUi وModelStore
2. [حذف] كود C++ بالكامل (whisper.cpp وllama.cpp وjni) وإعدادات CMake من gradle
3. [تغيير] Pipe.Id بقى جيميناي بس، وشلنا Pipe.Translator
4. [ملاحظة] ده أول موجة من حذف شامل: لسه فيه إشارات متعلّقة في Engine وPlayer وMain وTrWizard وغيرهم، هتتصلح في الباتشات الجاية. الكود ده لم يتجرّب ولم يتكمبل بعد


## 🗂️ الملفات اللي اتغيّرت (أوتوماتيك)
```
➕ أضاف:  CHANGES_v1465.md
✏️ عدّل:   STATUS.txt
✏️ عدّل:   app/build.gradle.kts
✏️ عدّل:   app/kt_manifest.txt
🗑️ حذف:   app/src/main/cpp/CMakeLists.txt
🗑️ حذف:   app/src/main/cpp/jni.cpp
🗑️ حذف:   app/src/main/cpp/llm_jni.cpp
🗑️ حذف:   app/src/main/cpp/stub.cpp
🗑️ حذف:   app/src/main/java/com/tttt/subtitler/GroqPipe.kt
🗑️ حذف:   app/src/main/java/com/tttt/subtitler/LocalMt.kt
🗑️ حذف:   app/src/main/java/com/tttt/subtitler/ModelStore.kt
🗑️ حذف:   app/src/main/java/com/tttt/subtitler/ModelsUi.kt
🗑️ حذف:   app/src/main/java/com/tttt/subtitler/OffLang.kt
🗑️ حذف:   app/src/main/java/com/tttt/subtitler/Offline.kt
🗑️ حذف:   app/src/main/java/com/tttt/subtitler/Offload.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/Pipe.kt
🗑️ حذف:   app/src/main/java/com/tttt/subtitler/Stt.kt
🗑️ حذف:   app/src/main/java/com/tttt/subtitler/WhisperPipe.kt
```
🔙 نسخة احتياطية قبل التعديل: `backup-v1464-run274` (للرجوع: Actions ← Rollback)
