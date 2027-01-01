# Joyboy v2228 — صوت MP3، وتاريخ ومشاهدات الكروت (فوق v2227)

> **ما اتعملش compile ولا اتجرّب على جهاز.**

## ✨ جديد
- وانت بتنزّل صوت بيسألك: MP3 ولا M4A.
- تاريخ رفع الفيديو بقى قبل عدد المشاهدات في الرئيسية والاشتراكات والقنوات وصفحة المشاهدة.

## 🐞 اتصلح
- كروت كانت ناقصها التاريخ أو المشاهدات → بيتكمّلوا لوحدهم بعد ما تظهر بشوية.

## ⚠️ خد بالك
- التحويل لـMP3 بياخد وقت بعد ما التحميل يخلص، ولو قفلت التطبيق قبلها الملف بيفضل M4A.
- البث المباشر ممكن يفضل من غير تاريخ.

<details><summary>التفاصيل التقنية</summary>
Mp3.kt + cpp/mp3bridge.c + LAME 3.100 (LGPL). YtAgeLazy اتكتب من جديد.
</details>


## 🗂️ الملفات اللي اتغيّرت (أوتوماتيك)
```
➕ أضاف:  CHANGES_v2228.md
✏️ عدّل:   STATUS.txt
✏️ عدّل:   app/kt_manifest.txt
✏️ عدّل:   app/src/main/cpp/CMakeLists.txt
➕ أضاف:  app/src/main/cpp/lame/COPYING
➕ أضاف:  app/src/main/cpp/lame/VbrTag.c
➕ أضاف:  app/src/main/cpp/lame/VbrTag.h
➕ أضاف:  app/src/main/cpp/lame/bitstream.c
➕ أضاف:  app/src/main/cpp/lame/bitstream.h
➕ أضاف:  app/src/main/cpp/lame/config.h
➕ أضاف:  app/src/main/cpp/lame/encoder.c
➕ أضاف:  app/src/main/cpp/lame/encoder.h
➕ أضاف:  app/src/main/cpp/lame/fft.c
➕ أضاف:  app/src/main/cpp/lame/fft.h
➕ أضاف:  app/src/main/cpp/lame/gain_analysis.c
➕ أضاف:  app/src/main/cpp/lame/gain_analysis.h
➕ أضاف:  app/src/main/cpp/lame/id3tag.c
➕ أضاف:  app/src/main/cpp/lame/id3tag.h
➕ أضاف:  app/src/main/cpp/lame/l3side.h
➕ أضاف:  app/src/main/cpp/lame/lame-analysis.h
➕ أضاف:  app/src/main/cpp/lame/lame.c
➕ أضاف:  app/src/main/cpp/lame/lame.h
➕ أضاف:  app/src/main/cpp/lame/lame_global_flags.h
➕ أضاف:  app/src/main/cpp/lame/lameerror.h
➕ أضاف:  app/src/main/cpp/lame/machine.h
➕ أضاف:  app/src/main/cpp/lame/newmdct.c
➕ أضاف:  app/src/main/cpp/lame/newmdct.h
➕ أضاف:  app/src/main/cpp/lame/presets.c
➕ أضاف:  app/src/main/cpp/lame/psymodel.c
➕ أضاف:  app/src/main/cpp/lame/psymodel.h
➕ أضاف:  app/src/main/cpp/lame/quantize.c
➕ أضاف:  app/src/main/cpp/lame/quantize.h
➕ أضاف:  app/src/main/cpp/lame/quantize_pvt.c
➕ أضاف:  app/src/main/cpp/lame/quantize_pvt.h
➕ أضاف:  app/src/main/cpp/lame/reservoir.c
➕ أضاف:  app/src/main/cpp/lame/reservoir.h
➕ أضاف:  app/src/main/cpp/lame/set_get.c
➕ أضاف:  app/src/main/cpp/lame/set_get.h
➕ أضاف:  app/src/main/cpp/lame/tables.c
➕ أضاف:  app/src/main/cpp/lame/tables.h
➕ أضاف:  app/src/main/cpp/lame/takehiro.c
➕ أضاف:  app/src/main/cpp/lame/util.c
➕ أضاف:  app/src/main/cpp/lame/util.h
➕ أضاف:  app/src/main/cpp/lame/vbrquantize.c
➕ أضاف:  app/src/main/cpp/lame/vbrquantize.h
➕ أضاف:  app/src/main/cpp/lame/vector/lame_intrin.h
➕ أضاف:  app/src/main/cpp/lame/version.c
➕ أضاف:  app/src/main/cpp/lame/version.h
➕ أضاف:  app/src/main/cpp/mp3bridge.c
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/Downloader.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/JoyDl.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/Main.kt
➕ أضاف:  app/src/main/java/com/tttt/subtitler/Mp3.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/Player.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/YtAgeLazy.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/YtChannel.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/YtModels.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/YtProUi.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/YtWatch.kt
✏️ عدّل:   docs/OPEN.md
```
🔙 نسخة احتياطية قبل التعديل: `backup-v2227-run671` (للرجوع: Actions ← Rollback)
