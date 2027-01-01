# Joyboy v2210 — صوت ونوع أثبت في الدبلجة، وجمل ياباني من غير تقطيع (فوق v2209)

> **ما اتعملش compile ولا اتجرّب على جهاز.**

## 🐞 اتصلح
- الحلقة المحفوظة كانت بترجع والجملة متقطّعة حتت (والأصل متكرر)، وكل حتة بتتنطق لوحدها → الجملة بقت تتحفظ كاملة، والمحفوظ المتقطّع بيتلزق.
- الراجل اللي صوته عالي كان ممكن يتحسب ست → النوع بقى على اللي المترجم سمعه، وطبقة الصوت للتعادل بس.
- الصوت كان بيتحدد قبل ما النوع يبان ويفضل غلط → بقى بيتصلّح.
- شخصية جديدة بتتعمل من كلام قصير → بقت محتاجة ٣ ثواني كلام.
- أكواد أصوات مؤقتة كانت بتدّي نفس الشخص كذا صوت → اتلغت.
- لما حد صوت جيميناي يخلص مؤقتًا كان بيقلب لصوت تاني → بقى يستنى ويكمّل بنفس الصوت.

## ⚠️ خد بالك
- التفريغ الياباني والكوري والصيني بقى بتفكير أعلى شوية، فممكن يبقى أبطأ سنة. ده للجمل الجديدة بس: أعد ترجمة الحلقة عشان تحس الفرق.

<details><summary>التفاصيل التقنية</summary>
Dubber: resolveSpeaker, loadSpeakers, fallbackKey، وانتظار 429. DubDiar.MIN_NEW=3. EngGemApi: deepListen. EngGemEngine: من غير readabilityAll في الحفظ. Subs.rejoinSplit.
</details>


## 🗂️ الملفات اللي اتغيّرت (أوتوماتيك)
```
➕ أضاف:  CHANGES_v2210.md
✏️ عدّل:   STATUS.txt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/Core.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/DubDiar.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/Dubber.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/EngGemApi.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/EngGemEngine.kt
✏️ عدّل:   docs/OPEN.md
```
🔙 نسخة احتياطية قبل التعديل: `backup-v2209-run653` (للرجوع: Actions ← Rollback)
