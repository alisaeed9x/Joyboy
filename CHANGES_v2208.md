# Joyboy v2208 — أصوات «ممم» بصوت الأصل، وشيل Supertonic وMMS (فوق v2207)

> **ما اتعملش compile ولا اتجرّب على جهاز.**

## 🐞 اتصلح
- الدبلجة كانت بتقرا «ممم» و«أمم» و«آه» والضحك كأنها كلام → بقت مابتتنطقش، وصوت الشخصية الأصلي هو اللي بيتسمع.
- لو الصوت ده وسط جملة، باقي الكلام بيتدبلج عادي من غيره.

## 🗑️ اتشال
- صوت Supertonic (السريع والدقيق) وصوت MMS الرجالي الواحد. ملفاتهم المتنزّلة بتتمسح لوحدها.
- لو كنت مختار واحد منهم، الدبلجة بترجع على Tiny-Voca.

## ⚠️ خد بالك
- لو فيه صوت لسه بيتقري غلط، ابعتلي الكلمة زي ما هي مكتوبة في الترجمة.
- «اه» لوحدها لسه بتتنطق عشان معناها «أيوه».
- الدبلجة المباشرة بجيميناي ما اتغيّرتش.

<details><summary>التفاصيل التقنية</summary>
DubVocal.kt جديد · DubSegStatus.SKIPPED · حذف SupertonicTts وMmsTts وStLib وبطاقاتهم · ModelDl.init بيمسح dub-supertonic3 وdub-mms-ara.
</details>


## 🗂️ الملفات اللي اتغيّرت (أوتوماتيك)
```
➕ أضاف:  CHANGES_v2208.md
✏️ عدّل:   STATUS.txt
✏️ عدّل:   app/kt_manifest.txt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/DubCore.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/DubEngines.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/DubSet.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/DubTts.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/DubUi.kt
➕ أضاف:  app/src/main/java/com/tttt/subtitler/DubVocal.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/Dubber.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/ModelDl.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/ModelReport.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/TrLaneUi.kt
✏️ عدّل:   docs/OPEN.md
```
🔙 نسخة احتياطية قبل التعديل: `backup-v2207-run651` (للرجوع: Actions ← Rollback)
