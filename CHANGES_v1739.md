# Joyboy v1739 — التلفزيون/الريموت أونلاين بس (جيميناي + جروك) + قايمة «يلا ابدا» من مكان واحد · فوق v1738

> **ما اتعملش compile ولا اتجرّب على جهاز.**

## 🐞 اتصلح
- على التلفزيون كان «▶ ترجم» بيفرض جيميناي حتى لو انت مختار جروك. دلوقتي بيشتغل بالمحرك الأونلاين اللي اخترته، ولو المختار محرك بينزّل موديل على الجهاز بيتحوّل لمحرك أونلاين لوحده.

## ✨ جديد
- قاعدة واحدة: على التلفزيون ومن الريموت المحركات المتاحة هي الأونلاين بس (جيميناي وجروك). أي محرك بيحتاج تنزيل موديل على الجهاز مش بيظهر ومش بيشتغل هناك.
- قايمة المفاتيح اللي تغييرها بيفعّل «🚀 يلا ابدا» بقت في مكان واحد (`TrState`) بدل ما كانت منسوخة في شيتين (الطولي والأفقي).

## ⚠️ خد بالك
- جروك بيفرّغ ويترجم من الصوت بس، فالقسم البصري على التلفزيون لسه بيحتاج جيميناي.
- مفاتيح جروك لازم تكون واصلة للتلفزيون، ولو ناقصة هيسأل عليها.
- جرّب على التلفزيون: ترجم بجيميناي، وبعدها بجروك، وتأكد إنه ما بيرجعش لجيميناي لوحده.

<details><summary>التفاصيل التقنية</summary>

- `TrPure.tvAllowed(onDevice)` = القاعدة النقية (!onDevice) وعليها صفين في `TrPureTable`.
- `EnginePlug.tvOk` بقت مشتقة: `TrPure.tvAllowed(caps.onDevice)` (كانت false لكل محرك ما عدا جيميناي).
- `Player.translateMenu` (تلفزيون): `tvEngineGuard(); engineStart()` بدل `TrState.setEngine(tvPlug())`.
- `Player.rState` (قايمة المحركات اللي بتتبعت للريموت) وقوائم `audioEngs/visualEngs` في الشيتين بقت `EngineRegistry.enginesFor(DeviceUi.isTv(this))`.
- `TrState.armKeys()` + `settingsSnapshot()` بدل `val sk` و`snap()` المنسوخين في Player. حارس جديد في `check_decision_owners.sh` بيمنع رجوع النسخة اليدوية.
- مسارات `engineStart/engineTranscribeStart` بتعدّي فعلًا على `runPlan` ← `beginTranslate` ← `startTranslation`، فمفيش مسار بيتخطّى الباب.
</details>


## 🗂️ الملفات اللي اتغيّرت (أوتوماتيك)
```
➕ أضاف:  CHANGES_v1739.md
✏️ عدّل:   STATUS.txt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/EngGemPlug.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/EngineApi.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/EngineRegistry.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/Player.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/TrPure.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/TrState.kt
✏️ عدّل:   app/src/test/java/devtests/trpuretest/TrPureTable.kt
✏️ عدّل:   dev-tests/check_decision_owners.sh
```
🔙 نسخة احتياطية قبل التعديل: `backup-v1738-run399` (للرجوع: Actions ← Rollback)
