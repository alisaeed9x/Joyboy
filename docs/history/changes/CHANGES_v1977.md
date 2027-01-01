# Joyboy v1977 — لوج على مستوى الكود (آلي) يكشف سبب التهنيج + تنضيف زحمة اللوج (فوق v1976)

> **ما اتعملش compile ولا اتجرّب على جهاز.**

## ✨ جديد — لوج كودي بيشتغل لوحده
أي زرار أو شاشة أو ميزة جديدة هتبان في اللوج من غير ما حد يعدّل اللوج، لأنه بيلتقط من أماكن عامة مش من سطور مكتوبة بالإيد:
- **الدوسة**: بتتسجل ومعاها اسم الكود اللي اتنفّذ فعلًا (الزرار + الـlistener بتاعه).
- **أي حاجة بطيئة**: أي شغل على الواجهة خد أكتر من 200ms بيتسجل باسم الكود اللي اتنفّذ: «🐢 رسالة خدت Xms · …».
- **أي وقوف أو تقلة في الواجهة**: «🐌 / ⛔» ومعاها «🔥 كود:» وهو أكتر سطر كود عندنا اتلاقى وقت الوقوف + «بيعمل:» وهو إيه اللي كان بيتنفّذ. بدل ما كنا بنشوف داخل Compose بس.
- **أي شاشة بتتفتح**: «🪟 اتبنت (onCreate Xms)» و«🎬 ظهر أول فريم بعد Xms» ومعاها كام ms من آخر دوسة. ده بيغطّي التنقل للمتصفح ومركز التحميل ويوتيوب من غير تقسيم يدوي.
- **قراءة/كتابة قرص على الواجهة**: «💾 قراءة قرص على الخيط الرئيسي · الملف.الدالة:السطر» (مرة كل 30ث لكل مكان، حد أقصى 60 سطر في الجلسة).
- بيتقفل من Cfg: `codetrace_on=false` (الكل) أو `codetrace_strict=false` (القرص بس).

## 🐞 اتصلح (زحمة اللوج)
- سطر «⏪ آخر خروج قبل الجلسة دي» كان بيتكرر 6 مرات في نفس الجلسة، دلوقتي مرة واحدة.
- إعداد بيتكتب بنفس قيمته (زي `exit_seen_ts`) كان بيتسجل كل ثواني كأنه تعديل، دلوقتي بيتسجل لما القيمة تتغير بس.

<details><summary>التفاصيل التقنية</summary>

- `CodeTrace.kt` (جديد): `Looper.setMessageLogging` (رسائل ≥200ms) · `ActivityLifecycleCallbacks` (PreCreated→Created + أول PreDraw) · `StrictMode.ThreadPolicy` بـ`penaltyListener` (API 28+) · `codeAt()` بيجيب الـOnClickListener بالـreflection (`getListenerInfo`/`mOnClickListener`) ويرجّع اسم الكلاس.
- `UiWatchdog`: نبض كل 200ms، عينات stack لما الوقوف > 600ms، `summarize()` بيطلّع أكتر frame من `com.tttt/com.jhaiian/com.liskovsoft/org.schabi`، وتقرير «🐌» لما الوقوف يخلص (≥800ms).
- `CheckLog.autoTap` بيمرّر الدوسة والكود لـ`CodeTrace.tap` · `CheckLog.set` بيتجاهل نفس القيمة · `CrashLog.showIfAny` مرة واحدة + `Cfg.put` لو التاريخ اتغيّر.
- `TrPure.denyPrefix` + `codetrace_` (إعداد خاص بالجهاز، مش بيتزامن للتلفزيون) · `kt_manifest.txt` + `CodeTrace.kt`.
</details>


## 🗂️ الملفات اللي اتغيّرت (أوتوماتيك)
```
➕ أضاف:  CHANGES_v1977.md
✏️ عدّل:   STATUS.txt
✏️ عدّل:   app/kt_manifest.txt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/CheckLog.kt
➕ أضاف:  app/src/main/java/com/tttt/subtitler/CodeTrace.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/CrashLog.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/JoyApp.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/TrPure.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/UiWatchdog.kt
```
🔙 نسخة احتياطية قبل التعديل: `backup-v1976-run466` (للرجوع: Actions ← Rollback)
