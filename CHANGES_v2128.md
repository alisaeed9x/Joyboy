# Joyboy v2128 — شاشة «المشغّلات» وعقد المشغّل الجديد (فوق v2127)

> **ما اتعملش compile ولا اتجرّب على جهاز.**

## ✨ جديد
- بلاطة جديدة «🎬 المشغّلات» تحت «المزيد»: بتختار المشغّل الافتراضي، وبتحدّد مكان كل زرار من أزرار Joyboy (ترجم، المحرك، الجمل، اللوج...) لكل مشغّل: فوق · تحت · جنب · قايمة ⋯ · على الفيديو · مخفي.
- كل مشغّل جديد هيعلن إيه اللي بيدعمه (روابط، محلي، بث، يوتيوب، تلفزيون...)، واللي مش بيدعمه بيتحوّل تلقائي للمشغّل الأساسي.

## ⚠️ خد بالك
- دلوقتي فيه مشغّل واحد (الأساسي) وشكله ثابت، فالتخصيص مالوش أثر ظاهر لحد ما نضيف مشغّل جديد.
- جرّب: افتح «المزيد» ← «المشغّلات»، دوس على زرار يلف على الأماكن، وارجع افتح الشاشة تلاقيه محفوظ.

<details><summary>التفاصيل التقنية</summary>

`PlayerPlug` بقى فيه `caps` و`slots` (`PlayerCaps`/`PlayerSlots` في `PlayerPlug.kt`)؛ الأساسي بيعلن الكل. `PlayerRegistry.chosenFor(cap)` بيرجّع المختار لو بيدعم القدرة وإلا الأساسي. سجل أزرار JoyKit (`JoyKitButtons.kt`: 23 زرار بـIDs) وتخصيص كل مشغّل بمفتاح `pbtn.<مشغّل>.<زرار>`. الشاشة `PlayersUi.kt` والبلاطة في `BottomNav.kt`. اختيار الافتراضي بيكتب `player_id` (اللي بيقراه `PlayerRegistry`).
مصفوفة الميزات `docs/PLAYER_FEATURE_MATRIX.md`: كل دوال `PlayerActivity` (603) مسجّلة؛ التصنيف مبدئي بالاسم. بوابة `dev-tests/check_player_matrix.sh` (متنادية من `check_feature_wiring.sh`) بتفشل لو دالة جديدة مش مسجّلة أو مشغّل مش معلن `caps`/`slots`/`control`. القالب `docs/PLAYER_TEMPLATE.md`.
الملفات الجديدة `JoyKitButtons.kt` و`PlayersUi.kt` اتضافت في `app/kt_manifest.txt`.
لسه: أزرار JoyKit نفسها (مرحلة 6) فلسه مفيش مشغّل بيركّبها؛ باقي 3ب/3ج/3د و4 → 9 و11 → 14.
</details>


## 🗂️ الملفات اللي اتغيّرت (أوتوماتيك)
```
➕ أضاف:  CHANGES_v2128.md
✏️ عدّل:   STATUS.txt
✏️ عدّل:   app/kt_manifest.txt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/BottomNav.kt
➕ أضاف:  app/src/main/java/com/tttt/subtitler/JoyKitButtons.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/PlayerPlug.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/PlayerRegistry.kt
➕ أضاف:  app/src/main/java/com/tttt/subtitler/PlayersUi.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/PlyClassicPlug.kt
✏️ عدّل:   dev-tests/check_feature_wiring.sh
➕ أضاف:  dev-tests/check_player_matrix.sh
➕ أضاف:  docs/PLAYER_FEATURE_MATRIX.md
➕ أضاف:  docs/PLAYER_TEMPLATE.md
```
🔙 نسخة احتياطية قبل التعديل: `backup-v2127-run570` (للرجوع: Actions ← Rollback)
