v1543 — بناء تشخيصي + إصلاحي لموتة الفتح (بطلب علي)

1) صيّاد الكراش بقى أول سطر في التطبيق (JoyApp.onCreate قبل أي تهيئة) — أي موتة جافا في أي خيط بتتكتب تتبّعها كاملًا.
2) التتبّع بيتنسخ كمان في Downloads/joyboy-crash.txt (أندرويد 10+) — يتقرى من أي مدير ملفات من غير adb.
3) شاشة كراش مستقلة خفيفة (CrashAct): أول فتح بعد الموتة بتظهر قبل أي حاجة — النص كامل + نسخ + مشاركة + زرار «فتح التطبيق».
4) عزل التهيئة: كل محرك في قائمة المحركات بيتهيأ لوحده جوه صيد (محرك ميت مايوقفش البرنامج)، وتحميل المكتبات الأصلية كسول أصلًا (مش بيحصل عند الفتح).
5) تهيئات JoyApp اللي كانت من غير صيد (MtYt/NavOrigin/NavSnap/MtFeed) اتلفّت.
6) قواعد ProGuard لحفظ أسماء كلاسات مكتبة مونشاين (الـAAR جاي من غير قواعد حفظ — مطلوب لـJNI وقت الترجمة).
7) مراجعة الفرق من v15.31/build-884: مفيش أي تعليمات dotprod في أي مكتبة أصلية في build-896 (اتفحص بالتفكيك) — سبب 888 القديم اتعالج فعلًا؛ الموتة الحالية سببها مختلف وهيوضحه اللوج من الشاشة/الملف.

ما اتجرّبش على جهاز.


## 🗂️ الملفات اللي اتغيّرت (أوتوماتيك)
```
➕ أضاف:  CHANGES_v1543.md
✏️ عدّل:   STATUS.txt
✏️ عدّل:   app/kt_manifest.txt
✏️ عدّل:   app/proguard-rules.pro
✏️ عدّل:   app/src/main/AndroidManifest.xml
➕ أضاف:  app/src/main/java/com/tttt/subtitler/CrashAct.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/CrashLog.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/EngineList.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/JoyApp.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/Main.kt
```
🔙 نسخة احتياطية قبل التعديل: `backup-v1542-run353` (للرجوع: Actions ← Rollback)
