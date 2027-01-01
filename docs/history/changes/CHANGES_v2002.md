# Joyboy v2002 — توحيد حركة كل النوافذ المنبثقة (تراكمي فوق v2001)

> **ما اتعملش compile ولا اتجرّب على جهاز.** الباتش ده بيحتوي تعديلات v2001 كمان (تراكمي) عشان يلغي بيلدها لو لسه شغال.

## ✨ اتغيّر
- **حركة واحدة لكل النوافذ المنبثقة** (فيد + تكبير من 0.94، دخول 180ms وخروج 120ms): ستايل جديد `JoyPopupAnim` (`res/anim/joy_popup_enter|exit.xml` + `res/values/joy_popup.xml`).
- **`PopupMenu` (13 مكان)**: ثيم `Theme.NewTube` بقى فيه `android:popupMenuStyle` = `JoyPopupMenu` بنفس الحركة.
- **`Dialog` العادي**: 13 مكان (`EndOverlay` · `YtCodeLogin` · `LibraryUi` · `BottomNav` · `LangPicker` · `PlayerPad` · `TvSkinGlass`×2 · `TvSkinHub` · `TrSheetUi` · `Player`×3) بقوا بينادوا `Glass.unify(d)` عشان ياخدوا نفس الحركة.
- **v2001 جوّه الباتش (للتراكم)**: الزرار الأحمر 🚨 يمسح فيديوهات الموقع المصطادة · شيل صفحة اللودنج · أنيميشن شاشات موحّد 220/120 · بلور المشغّل الموسيقي · تسخين الخط.

## ⚠️ ما اتعملش
- **Compose** `DropdownMenu`/`ModalBottomSheet` في Clint: حركتهم من Material3 نفسه (فيد+تكبير للأولى، انزلاق للتانية) ومش بتتغيّر بستايل.
- **`PopupWindow`** (بتاعة التلفزيون والريموت) و**`Dialog` متعدد الأسطر في Clint** (7 أماكن) و**الـDialogs الكاملة الشاشة** (صفحات مش نوافذ): ما اتلمسوش.
- **تصحيح لمعلومة v2000**: سبلاش `MainActivity` أصلًا أسود (`AppMainPlain`)، فتغيير `splash_bg` ما أثّرش عليه. الشاشة الغامقة اللي ظهرت في الصورة على الأغلب خلفية الـskin قبل ما الصفحة ترسم. ما اتصلحتش.


## 🗂️ الملفات اللي اتغيّرت (أوتوماتيك)
```
✏️ عدّل:   CHANGES_v2001.md
➕ أضاف:  CHANGES_v2002.md
✏️ عدّل:   STATUS.txt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/BottomNav.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/EndOverlay.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/Glass.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/LangPicker.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/LibraryUi.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/Player.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/PlayerPad.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/TrSheetUi.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/TvSkinGlass.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/TvSkinHub.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/YtCodeLogin.kt
➕ أضاف:  app/src/main/res/anim/joy_popup_enter.xml
➕ أضاف:  app/src/main/res/anim/joy_popup_exit.xml
➕ أضاف:  app/src/main/res/values/joy_popup.xml
✏️ عدّل:   app/src/main/res/values/mt_res_v1074.xml
```
🔙 نسخة احتياطية قبل التعديل: `backup-v2001-run471` (للرجوع: Actions ← Rollback)
