# Joyboy v2052 — ترتيب بدء التشغيل + تحميلات أول تشغيل + عربي/إنجليزي (فوق v2051)

> **ما اتعملش compile ولا اتجرّب على جهاز.**

## 🐞 اتصلح
- نوافذ أول تشغيل كانت فوق بعض → بقت: اللغة، الأذونات، المفتاح، صفحة التحميلات، وبعدين التحديثات.

## ✨ جديد
- كارت «تحميلات أول تشغيل» في مركز الموديلات: الحالة، إعادة تحميل لكل حاجة، وزرار للكل.
- لغة التطبيق عربي أو إنجليزي بس. الإنجليزي بيتترجم في الخلفية أول مرة (محتاج نت).

## ⚠️ خد بالك
- ترجمة الإنجليزي آلية، وممكن يفضل عربي في جمل فيها أرقام أو رسم خاص أو إشعارات.

<details><summary>التفاصيل التقنية</summary>
Startup.kt, I18n (prefetch + assets/i18n_src.json + watchDialog), Main, ModelCenterUi, FirstRun.
</details>


## 🗂️ الملفات اللي اتغيّرت (أوتوماتيك)
```
➕ أضاف:  CHANGES_v2052.md
✏️ عدّل:   STATUS.txt
✏️ عدّل:   app/kt_manifest.txt
➕ أضاف:  app/src/main/assets/i18n_src.json
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/BigAssets.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/FirstRun.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/Glass.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/I18n.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/LangPicker.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/Main.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/ModelCenterUi.kt
➕ أضاف:  app/src/main/java/com/tttt/subtitler/Startup.kt
```
🔙 نسخة احتياطية قبل التعديل: `backup-v2051-run492` (للرجوع: Actions ← Rollback)
