# التغييرات — v1423

1. [إصلاح] إصلاح بيلد v1422: TrNorm كان جوه ملف TrSlider.kt الممسوح — اتفصل في ملف لوحده TrNorm.kt (توحيد قيم الأسلوب/اللهجة القديمة، مش جزء من السلايدر).
2. [إصلاح] إصلاح بيلد v1422: ماسورة جروك كان فيها companion object مكرر — اتدمجوا في واحد.
3. [إصلاح] إصلاح بيلد v1422: prepActive في Engine كان بـoverride من غير واجهة (الغلاف LocalEngine هو اللي بيطبّق EngineBackend) — اتشال الـoverride من Engine واتضاف التفويض في LocalEngine.
المحتوى = محتوى v1422 بالكامل (شيت المحرك الجديد + مسح السلايدر + رسالة جروك + يوتيوب على الاشتراكات + المشاهدات/العمر + رجوع PiP لصفحة الفيديو).


## 🗂️ الملفات اللي اتغيّرت (أوتوماتيك)
```
➕ أضاف:  CHANGES_v1423.md
✏️ عدّل:   STATUS.txt
✏️ عدّل:   app/kt_manifest.txt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/Engine.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/EngineBackend.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/GroqPipe.kt
➕ أضاف:  app/src/main/java/com/tttt/subtitler/TrNorm.kt
```
🔙 نسخة احتياطية قبل التعديل: `backup-v1422-run232` (للرجوع: Actions ← Rollback)
