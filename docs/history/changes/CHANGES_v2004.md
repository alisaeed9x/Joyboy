# Joyboy v2004 — مسح بلجن Aniyomi + تحديث خطة تخفيف الـAPK (فوق v2003)

> **ما اتعملش compile ولا اتجرّب على جهاز.**

## 🗑️ اتشال
- **بلجن Aniyomi اتمسح كله** (كان مشروع ما اكتملش ومفيش حاجة في البرنامج بتستعمله). اتشال كمان من إعدادات المشروع، وخطوات بنائه ونشره اتشالت من البيلد.

## ✨ جديد
- ملف خطة تخفيف الحجم اتحدّث: نسخة universal واحدة بس، وفصل محرك يوتيوب (J2V8)، وخطة منفصلة لفصل ترجمة ML Kit مع تجربة (spike) قبل أي تنفيذ.

## ⚠️ خد بالك
- ده مسح وتخطيط بس؛ مفيش تغيير في شكل البرنامج.
- الـRelease القديم اسمه `plugin-aniyomi` لسه ظاهر على GitHub (ما اتمسحش).

<details><summary>التفاصيل التقنية</summary>

- مسح المجلد `plugin-aniyomi/` (`_delete.txt`) وسطر `include(":plugin-aniyomi")` من `settings.gradle.kts`.
- `build.yml` اتعدّل بـcommit مباشر قبل الباتش (مش جزء منه): شيل 3 خطوات (بناء البلجن · تقرير أخطائه · نشره) ومتغيّر `PLG` من خطوة اكتشاف التغيير.
- `docs/JOYBOY_LIGHT_APK_PLAN.md`: إعادة كتابة (الهدف 1: universal + J2V8 · الهدف 2: ML Kit بالـspike والخيارات أ/ب/ج).
</details>


## 🗂️ الملفات اللي اتغيّرت (أوتوماتيك)
```
➕ أضاف:  CHANGES_v2004.md
✏️ عدّل:   STATUS.txt
✏️ عدّل:   docs/JOYBOY_LIGHT_APK_PLAN.md
🗑️ حذف:   plugin-aniyomi/build.gradle.kts
🗑️ حذف:   plugin-aniyomi/src/main/AndroidManifest.xml
🗑️ حذف:   plugin-aniyomi/src/main/java/com/tttt/joyboy/plugin/aniyomi/BridgeProvider.kt
✏️ عدّل:   settings.gradle.kts
```
🔙 نسخة احتياطية قبل التعديل: `backup-v2003-run473` (للرجوع: Actions ← Rollback)
