# Joyboy v2007 — إصلاح البيلد + تنزيل الموديلات من مركز التحميلات (فوق v2006)

> **ما اتعملش compile ولا اتجرّب على جهاز.**

## 🐞 اتصلح
- بيلد v2006 كان بيفشل قبل ما يبدأ: سطر إعدادات البيلد اتلخبط وبقى ناقصه قوس. اتصلح، وشيل المكتبتين من الـAPK فاضل زي ما هو.

## ✨ جديد
- أي موديل بتنزّله (من مركز الموديلات، أو من النافذة الصغيرة «مش متنزّلة») بقى بيتنزّل **في مركز التحميلات** زي أي تنزيل، وبتشوف تقدمه وسرعته هناك.
- لما تدوس «تنزيل» أو «استكمال» أو «من الأول» أو «حدّث» في مركز الموديلات، مركز التحميلات بيتفتح لوحده.
- النافذة الصغيرة بتفضل بتعرض الدايرة والنسبة، وبتقولك إن التنزيل في مركز التحميلات.
- الإيقاف المؤقت والاستكمال والحذف شغالين برضه مع تنزيلات المركز.

## ⚠️ خد بالك
- الموديل بيتنزّل الأول في مكان تنزيلات مدير التحميل وبعدين بيتنقل لمكانه، فمحتاج مساحة فاضية تقريبًا ضعف حجم الموديل لحد ما ينتقل.
- لو قفلت البرنامج والتنزيل ماشي، مدير التحميل بيكمّل. زرار الموديل ممكن يفضل «استكمال» لحد ما تدوس عليه مرة.
- لو مدير التحميل مش جاهز لأي سبب، التنزيل بيرجع للطريقة القديمة (من غير ظهور في مركز التحميلات).
- حزم لغات الترجمة الأوفلاين (ML Kit) لسه بتتنزّل من جوجل نفسها، فمش بتظهر في مركز التحميلات.
- لو الموديل خلص تنزيل وفشل تثبيته، بيظهر الخطأ على الكارت، وزرار «من الأول» بيعيده.

<details><summary>التفاصيل التقنية</summary>

- **الإصلاح:** `app/build.gradle.kts` سطر `packaging { jniLibs {…} }`: تعليق `//` (v2006) كان وسط السطر وبلع `resources { … } }`. اتنقل لآخر السطر. (نفس القاعدة اللي في AI_GUIDE: ممنوع تعليق `//` قبل كود في نفس السطر.)
- **المالك:** `ModelDl.start(e)` هو الباب الوحيد. `startViaCenter(e)` بيعمل `ClintDownloadManager.enqueue` لكل جزء ناقص باسم `JoyboyModel-<id>__<رقم>__<اسم الجزء>`؛ لو فشل أو `appCtx` مش متسجّل بيرجع لـ`startDirect` (المنزّل القديم، ما اتلمسش).
- **الحالة:** مراقب خيط واحد (`centerTick` كل 900ms) بيحدّث `State` (done/total/bps/error/paused) من `downloadsFlow`، ويكتشف الفشل والإيقاف والإلغاء من مركز التحميلات. لو عنصر COMPLETE ولسه الجزء مش متثبّت بعد 4 ثواني بيثبّته بنفسه.
- **التثبيت:** `ModelDl.onCenterDone` (متوصّل في `JoyApp.onDownloadDone` جنب `Upd` و`NativeLibs`) ← `installPart`: نسخ لـ`.part` ← تحقق `minBytes` (+`sha256` لو متسجّل) ← rename ← `finishCenter` (فك zip للأجزاء `unzip` + meta + حالة الجاهزية) لما كل الأجزاء توصل.
- `pause/cancel/restart/delete` بتعدّي على `pauseCenter/cancelCenter` للتنزيلات اللي ماشية في المركز. `ModelDl.attach(ctx)` من `JoyApp`.
- `ModelCenterUi`: `openDownloads(id)` بعد `start/restart/update/reload` (بس لو `ModelDl.viaCenter(id)`). `InPlaceDl`: نص النافذة بس.
- **اللي ما اتلمسش:** حزم ML Kit (`MlKitTr.downloadPack`)، `NativeLibs`، فحص التحديثات (`checkUpdates`).
- **تحذير بيلد سابق مش من الباتش ده:** بوابة `check_feature_wiring` بتشتكي من مفتاحي `joy_acc_d` و`joy_acc_l` (بتتكتب ومحدش بيقراها) — موجودة قبل v2007.
</details>


## 🗂️ الملفات اللي اتغيّرت (أوتوماتيك)
```
➕ أضاف:  CHANGES_v2007.md
✏️ عدّل:   STATUS.txt
✏️ عدّل:   app/build.gradle.kts
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/InPlaceDl.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/JoyApp.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/ModelCenterUi.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/ModelDl.kt
✏️ عدّل:   docs/JOYBOY_MLKIT_SEPARATION_PLAN.md
```
🔙 نسخة احتياطية قبل التعديل: `backup-v2006-run477` (للرجوع: Actions ← Rollback)
