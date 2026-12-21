# Joyboy v2132 — إصلاح فشل البيلد (موديول المشغّل Lite)

> **ما اتعملش compile ولا اتجرّب على جهاز.**

## 🐞 اتصلح
- **البيلد كان بيفشل من v2130:** موديول المشغّل Lite كان ناقصه ملف إعدادات العرض، وفيه 3 استدعاءات مش متوافقة مع نسخة مكتبة الواجهة الجديدة. اتصلّحوا كلهم.
- شريط التقدّم في المشغّل ممكن شكله يبقى أبسط شوية (من غير مقبض مخصّص)، والوظيفة زي ما هي.

<details><summary>التفاصيل التقنية</summary>

- `ViewSettingsRepository.kt` جديد (DataStore، نفس القيم الافتراضية لـ`ViewSettings`، نفس دوال `update*` اللي `SettingsViewModel` بينديها).
- `MediaTracksBottomSheet`: `menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable)`.
- `ModernStylePlayerControls` و`PlayerControls.FlatSeekBar`: اتشال `thumb`/`track` المخصّصين من `Slider` (التوقيع اتغيّر في material3 الجديد)، والألوان الحمرا لسه بـ`SliderDefaults.colors`.
- `VideoScreen`: `NvTrLayer` دالة امتداد على `BoxScope` → import + نداء من غير مسار الباكدج.
</details>


## 🗂️ الملفات اللي اتغيّرت (أوتوماتيك)
```
➕ أضاف:  CHANGES_v2132.md
✏️ عدّل:   STATUS.txt
➕ أضاف:  nvplayer/src/main/java/com/devson/nvplayerlite/repository/ViewSettingsRepository.kt
✏️ عدّل:   nvplayer/src/main/java/com/devson/nvplayerlite/ui/components/MediaTracksBottomSheet.kt
✏️ عدّل:   nvplayer/src/main/java/com/devson/nvplayerlite/ui/components/ModernStylePlayerControls.kt
✏️ عدّل:   nvplayer/src/main/java/com/devson/nvplayerlite/ui/components/PlayerControls.kt
✏️ عدّل:   nvplayer/src/main/java/com/devson/nvplayerlite/ui/screens/VideoScreen.kt
```
🔙 نسخة احتياطية قبل التعديل: `backup-v2131-run574` (للرجوع: Actions ← Rollback)
