# Joyboy v2153 — التلفزيون بينزّل اللي يحتاجه بس + المفتاح بيتدخل من الموبايل (فوق v2152)

> **ما اتعملش compile ولا اتجرّب على جهاز.**

## ✨ جديد
- نسخة التلفزيون لوحدها بتنزّل في أول تشغيل: يوتيوب (محرك الجافاسكربت) · مانع الإعلانات (قاعدته ومحركه) · الخطوط الإضافية.
- اللي مابقاش بيتنزّل على التلفزيون: أكواد ريموت الأشعة تحت الحمراء (التلفزيون مابيبعتهاش) · محرك الترجمة الأوفلاين (التلفزيون بيترجم أونلاين بس) · مكتبة الهارد سب. الموبايل زي ما هو وبينزّل كل حاجة.
- على التلفزيون ما بيظهرش أي شاشة أو خانة لإدخال مفتاح، لا في أول التشغيل ولا وقت الترجمة. لو الترجمة محتاجة مفتاح بتظهر رسالة: «وصّل التلفزيون بالموبايل وادخل المفتاح فيه».
- لو التلفزيون متوصّل بالموبايل، المفتاح بتدخله من الموبايل وبيتبعت للتلفزيون لوحده زي الأول.

## ⚠️ خد بالك
- لو التلفزيون نزّل الأكواد أو المكتبات دي قبل كده هتفضل موجودة، مش هتتمسح.
- موديلات الترجمة المحلية في «مركز الموديلات» لسه ما اتغيّرتش على التلفزيون.

<details><summary>التفاصيل التقنية</summary>

`DeviceUi.tvNow()` · `BigAssets.wanted()` · `NativeLibs.wanted()` بتستبعد على التلفزيون (irdb_* / mlkit_translate / ass) وبتتستخدم في `FirstRun` و`FrQueue.allKeys` و`Startup`. المفاتيح: `Onboarding.ask` و`KitKeyAsk.ask` و`gemNeedKey` و`gemNeedVKey` بترجّع رسالة على التلفزيون بدل الشيت.
</details>


## 🗂️ الملفات اللي اتغيّرت (أوتوماتيك)
```
➕ أضاف:  CHANGES_v2153.md
✏️ عدّل:   STATUS.txt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/BigAssets.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/DeviceUi.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/EngGemKeyDialog.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/FirstRun.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/FrQueue.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/NativeLibs.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/Onboarding.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/PlugKit.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/Startup.kt
```
🔙 نسخة احتياطية قبل التعديل: `backup-v2152-run595` (للرجوع: Actions ← Rollback)
