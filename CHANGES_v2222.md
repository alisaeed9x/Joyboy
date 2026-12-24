# Joyboy v2222 — متكلمين أثبت ودقة أعلى في جيميناي (فوق v2221)

> **ما اتعملش compile ولا اتجرّب على جهاز.**

## 🐞 اتصلح
- صوت الشخصية كان بيتغيّر من باتش للتاني → وقت الدبلجة كل متكلم بقى ليه رقم ثابت، وبنبعت لجيميناي عينة من صوته مع كل باتش.
- الجملة كانت بتتقطع بعد حرف الجر («في» لوحدها) فالنطق يطلع مكسّر → بقت تتلزق في اللي بعدها.

## ✨ جديد
- جيميناي بقى يسمع المقطع كله ويفهمه الأول، وبعدين يترجم بالمعنى بجملة عربي سليمة.
- الدبلجة ما بقتش تستنى تحديد المتكلمين على الجهاز في الجمل اللي ليها رقم.

## ⚠️ خد بالك
- جرّب على ترجمة جديدة من الأول، الترجمة المحفوظة مفيهاش أرقام المتكلمين.
- وقت الدبلجة الباتشات بتمشي ورا بعض، فالترجمة أبطأ.
- الدقة الأعلى بتخلّي كل باتش أبطأ شوية في غير الوضع السريع.

<details><summary>التفاصيل التقنية</summary>
DubCast.kt (جديد): DubCast + GemAccuracy. EngGemEngine: التوالي، deepListen. EngGemApi: أجزاء صوت مرجعية. Core.kt: speaker_id، joinDangling. Dubber: cast ids. panic_registry: cast.json.
</details>


## 🗂️ الملفات اللي اتغيّرت (أوتوماتيك)
```
➕ أضاف:  CHANGES_v2222.md
✏️ عدّل:   STATUS.txt
✏️ عدّل:   app/kt_manifest.txt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/Core.kt
➕ أضاف:  app/src/main/java/com/tttt/subtitler/DubCast.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/Dubber.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/EngGemApi.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/EngGemEngine.kt
✏️ عدّل:   dev-tests/panic_registry.txt
✏️ عدّل:   docs/OPEN.md
```
🔙 نسخة احتياطية قبل التعديل: `backup-v2221-run665` (للرجوع: Actions ← Rollback)
