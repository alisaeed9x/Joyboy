# Joyboy v2133 — النمباد مايتقفلش بدوسة المتصفح + جودات الفيديو بترجع + لوج الاسترجاع

> **ما اتعملش compile ولا اتجرّب على جهاز.**

## 🐞 اتصلح
- **النمباد (الرقم السري):** بعد الـ5 دوسات على «المتصفح»، الدوسة السادسة على زرار المتصفح مابتقفلش الشاشة. بتتقفل بزرار ✕ أو بالدوس على أي حتة تانية برّاها.
- **الجودات المتعددة:** الجودات الملقوطة من المتصفح بقت بتتحفظ، ولما تفتح الفيديو تاني (رجوع للتطبيق، من الإشعار، من آخر المشاهدات) قايمة الجودات بترجع وتقدر تبدّل. محتاجة إن الفيديو يكون اتفتح مرة بعد الباتش ده بالجودات الأول.

## ⚠️ خد بالك
- **كراش استرجاع الجلسة:** لسه ما اتأكدتش من سببه. أضفت سطر في لوج الجلسة بيقول لو الاسترجاع اتطبّق أول التشغيل ولا فشل (بيظهر بعد حوالي ثانيتين). بعد ما تجرّب ابعتلي اللوج كله، والكراش نفسه (`last_crash.txt`) لو ظهر.
- لينكات الجودات القديمة ممكن تنتهي (بعض المواقع بتنهي صلاحية اللينك)، وساعتها اختيار جودة ممكن يفشل لحد ما تفتح الفيديو من الصفحة من جديد.

<details><summary>التفاصيل التقنية</summary>

- `VaultPin.open(act, ignore: Rect?, onOk)`: الـDialog بيتجاهل ACTION_DOWN/OUTSIDE جوه المستطيل (زرار المتصفح، من `VaultHold.openPin`).
- `AltsStore.kt` جديد (`alts.json`، آخر 100 مجموعة): `Player.onCreate` بيحفظ `alts` لو جت، وإلا بيدوّر عليها بلينك الفيديو ويحطها في `intent`. `alts.json` في `PanicVault.SWEEP` و`panic_registry`.
- `PanicVault.applyPending`: سطر لوج متأخر ثانيتين بنتيجة الاسترجاع.
</details>


## 🗂️ الملفات اللي اتغيّرت (أوتوماتيك)
```
✏️ عدّل:   CHANGES_v2132.md
➕ أضاف:  CHANGES_v2133.md
✏️ عدّل:   STATUS.txt
✏️ عدّل:   app/kt_manifest.txt
➕ أضاف:  app/src/main/java/com/tttt/subtitler/AltsStore.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/PanicVault.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/Player.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/VaultHold.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/VaultPin.kt
✏️ عدّل:   dev-tests/panic_registry.txt
```
🔙 نسخة احتياطية قبل التعديل: `backup-v2132-run575` (للرجوع: Actions ← Rollback)
