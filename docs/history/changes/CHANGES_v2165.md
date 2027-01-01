# Joyboy v2165 — رجوع فصل الصوت ودمج المتكلمين + الدبلجة تشغّل الترجمة لوحدها (فوق v2164)

> **ما اتعملش compile ولا اتجرّب على جهاز.**

## 🐞 اتصلح
- النسخة اللي قبلها رجّعت البرنامج خطوة لورا من غير قصد (فصل الصوت ودمج المتكلمين اختفوا) → كله رجع.
- لما الدبلجة تتفعّل على محرك، دوسة «▶ دبلج» بقت تشغّل الترجمة لوحدها بدل ما تقولك «شغّل الترجمة الأول».
- الدبلجة بقت تكمّل مع كل جملة جديدة، وتبدأ من مكان ما انت واقف.
- تغيير صوت الشخصية بقى بيأثر فعلاً.
- لو الصوت العربي الأساسي ما اشتغلش → بيكمّل بصوت الموبايل ويقولك.

<details><summary>التفاصيل التقنية</summary>

- v2164 (`patch-v2158.zip` التاني) كان مبني قبل v2158–v2163 فداس عليهم؛ الملفات رجعت لحالة `75a34b5` (v2163) وبعدين اتدمج فوقها تعديل `Dubber.kt` و`Player.kt` و`DubUi.kt` (3-way).
- `regenSegs` بقى `reset` بس (خيط توليد واحد)، ودمج/فصل المتكلمين تحت `lock`.
</details>


## 🗂️ الملفات اللي اتغيّرت (أوتوماتيك)
```
✏️ عدّل:   CHANGES_v2136.md
✏️ عدّل:   CHANGES_v2137.md
✏️ عدّل:   CHANGES_v2158.md
🗑️ حذف:   CHANGES_v2164.md
➕ أضاف:  CHANGES_v2165.md
✏️ عدّل:   STATUS.txt
✏️ عدّل:   app/kt_manifest.txt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/DubUi.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/Dubber.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/Main.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/Player.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/PlayerPlug.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/PlayersUi.kt
➕ أضاف:  app/src/main/java/com/tttt/subtitler/PlyNvLane.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/PlyNvPlug.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/PlyNvTr.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/Settings.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/TrLaneUi.kt
✏️ عدّل:   nvplayer/src/main/java/com/devson/nvplayerlite/NvTr.kt
✏️ عدّل:   nvplayer/src/main/java/com/devson/nvplayerlite/ui/screens/VideoScreen.kt
```
🔙 نسخة احتياطية قبل التعديل: `backup-v2164-run607` (للرجوع: Actions ← Rollback)
