# Joyboy v2006 — المكتبات الكبيرة بتتنزّل بعد التثبيت (فوق v2005)

> **ما اتعملش compile ولا اتجرّب على جهاز.**

## ✨ جديد
- البرنامج بقى أخف في التحميل (حوالي 28 ميجا أقل): محرك يوتيوب (J2V8) ومحرك الترجمة الأوفلاين (ML Kit) بقوا بيتنزّلوا بعد التثبيت.
- **بعد التثبيت/التحديث:** لو فيه Wi-Fi المحركين بيتنزّلوا لوحدهم في الخلفية، وبيظهروا في «مركز التحميلات».
- **لو دوست على ميزة محتاجة محرك لسه ما اتنزّلش:** بتظهر رسالة «المكتبة مش متنزّلة، تحمّلها؟» وزرار «تحميل» بيفتح مركز التحميلات.
- **مركز الموديلات:** قسم جديد «🧱 المكتبات» بحالة كل محرك (جاهزة / بتتنزّل / مش متنزّلة) وزرار تحميل.
- المحرك بعد ما يتنزّل بيشتغل على طول من غير إعادة تشغيل، وبيفضل موجود بعد تحديث البرنامج.

## ⚠️ خد بالك
- أول تثبيت نضيف: يوتيوب والترجمة الأوفلاين مش هيشتغلوا لحد ما المحركين يخلصوا تنزيل (محتاج نت مرة واحدة).
- على الداتا مفيش تنزيل تلقائي — بيسألك لما تفتح الميزة.
- **للاختبار:** ضغطة مطوّلة على كارت المكتبة في مركز الموديلات بتشغّل اختبار التحميل بالمسار، والنتيجة في السجل (🧪).

<details><summary>التفاصيل التقنية</summary>

- `NativeLibs.kt` (جديد، المالك الوحيد لقرار «المكتبة جاهزة؟»): جدول المكتبات + SHA-256 للملف الخام جوه الكود، تنزيل عبر `ClintDownloadManager`، فك gzip + تحقق + rename ذرّي + `setReadOnly`، `System.load(path)` + hook (`TranslateJni.zza` / `V8.nativeLibraryLoaded`)، `autoStart` على Wi-Fi، `promptIfMissing`، `spike`.
- `V8Gate.java` (جديد في `youtubeapi`): `create()` بدل `V8.createV8Runtime()` في `V8Runtime.java` ×3 و`V8Wrapper.kt` و`V8ChallengeProvider.kt`.
- `MlKitTr.translate`: بوابة `NativeLibs.use("mlkit_translate")` قبل `Translation.getClient` (من غير fallback صامت). `TrRouter`: حالة المحرك + سؤال «تحمّله؟» عند اختيار ML Kit.
- `ModelCenterUi`: قسم المكتبات (`libCard`) + ربط `NativeLibs.addListener`. `JoyApp`: `NativeLibs.init/autoStart` + `V8Gate.loader` + ربط `onDownloadDone`.
- `app/build.gradle.kts`: `excludes += "**/libtranslate_jni.so", "**/libj2v8.so"` (س4). الرجوع = شيل السطرين.
- الأصول: `native-libs/*.so.gz` (4 ملفات) على main من ريليز build-1521، بصماتها في `docs/JOYBOY_MLKIT_SEPARATION_PLAN.md`.
- `docs/JOYBOY_MLKIT_SEPARATION_PLAN.md` (الخطة الكاملة + الحالة) و`docs/JOYBOY_LIGHT_APK_PLAN.md` (الهدف 2 اتحدّث). `app/kt_manifest.txt` فيه `NativeLibs.kt`.
</details>


## 🗂️ الملفات اللي اتغيّرت (أوتوماتيك)
```
➕ أضاف:  CHANGES_v2006.md
✏️ عدّل:   STATUS.txt
✏️ عدّل:   app/build.gradle.kts
✏️ عدّل:   app/kt_manifest.txt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/JoyApp.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/MlKitTr.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/ModelCenterUi.kt
➕ أضاف:  app/src/main/java/com/tttt/subtitler/NativeLibs.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/TrRouter.kt
✏️ عدّل:   docs/JOYBOY_LIGHT_APK_PLAN.md
➕ أضاف:  docs/JOYBOY_MLKIT_SEPARATION_PLAN.md
➕ أضاف:  meetube/MediaServiceCore/youtubeapi/src/main/java/com/liskovsoft/googlecommon/common/js/V8Gate.java
✏️ عدّل:   meetube/MediaServiceCore/youtubeapi/src/main/java/com/liskovsoft/googlecommon/common/js/V8Runtime.java
✏️ عدّل:   meetube/MediaServiceCore/youtubeapi/src/main/java/com/liskovsoft/youtubeapi/app/nsigsolver/impl/V8ChallengeProvider.kt
✏️ عدّل:   meetube/MediaServiceCore/youtubeapi/src/main/java/com/liskovsoft/youtubeapi/app/potokennp2/misc/V8Wrapper.kt
```
🔙 نسخة احتياطية قبل التعديل: `backup-v2005-run476` (للرجوع: Actions ← Rollback)
