# Joyboy v1732 — المرحلة 2c: السرعة واللهجة من مكان واحد · فوق v1731

> **ما اتعملش compile ولا اتجرّب على جهاز.**

## 🐞 اتصلح
- لما بتطبّق بريست سرعة من الريموت أو بتفتح فيديو بإعدادات محفوظة، السرعة كانت بتتغير على المفاتيح الشغّالة بس، وذاكرة السرعة بتاعة المحرك بتفضل قديمة. فلو بدّلت المحرك وبعدين رجعت، كانت بترجع سرعة قديمة. دلوقتي بتتسجّل.
- نفس الكلام على اللهجة لما تتسترجع من الإعدادات المحفوظة.

## ✨ جديد
- كل أماكن تغيير السرعة والمحرك واللهجة (الشيت الطولي والأفقي وصف الافتراضيات والريموت) بقت تنادي نفس الدوال في `TrState`، بدل ٤ نسخ مكررة من الكود.

## 🗑️ اتشال
- النسخ المكررة من `engSync` و`setSpeedSt` و`loadEng` و`engKey` و`rSetSpeed` وكود اختيار اللهجة (٨ مرات).

## ⚠️ خد بالك
- جرّب: غيّر سرعة محرك، بدّل لمحرك تاني ورجّع — المفروض السرعة والّلهجة ترجع زي ما سيبتها. وجرّب بريست سرعة من الريموت.

<details><summary>التفاصيل التقنية</summary>

- `TrState`: `engKey` · `setSpeedLive` · `rememberSpeed` · `rememberDialect` · `applyDialectChoice` · `loadEngineMemory` · `rememberCurrentSpeed` · `applySpeedPreset`.
- `TrPure`: `speedFlags` · `speedStOf` · `isMsaChoice`.
- `Player`: دوال الأعضاء `engSync` · `speedNow` · `setSpeedSt` · `loadEng` بدل النسخ المحلية في الشيتين وبدل `rSetSpeed`، وبنفس السلوك. ريموت `eng` بقى ينادي `loadEng`، وصف المحرك الافتراضي نفس الشيء، وبريست السرعة من الريموت عن طريق `TrState.applySpeedPreset`.
- `TrProfile.restore`: بعد الاستعادة بيسجّل السرعة/اللهجة في ذاكرة المحرك الحالي.
- `TrPureTable`: صفوف D6/D7.
</details>


## 🗂️ الملفات اللي اتغيّرت (أوتوماتيك)
```
➕ أضاف:  CHANGES_v1732.md
✏️ عدّل:   STATUS.txt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/Player.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/TrProfile.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/TrPure.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/TrState.kt
✏️ عدّل:   app/src/test/java/devtests/trpuretest/TrPureTable.kt
```
🔙 نسخة احتياطية قبل التعديل: `backup-v1731-run396` (للرجوع: Actions ← Rollback)
