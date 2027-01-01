# v15.74 — تشيك لوج (سجل فحص تفاعلي)

1. **تشيك لوج جوه البرنامج**: كل دوسة زرار أو حدث مهم بيتسجل — الزرار، المتوقع منه، اللي حصل فعلًا (✅/❌).
2. **لوج عام + لوجات فرعية لكل تجربة**: مواضيع (تنقّل · مشغّل · بصري · تحميلات · عام) — ولوج البصري الفرعي بيسجل كل نص مقروء: الأصلي + الترجمة.
3. **فحوص بمعرّفات ثابتة للمقارنة بين النسخ**: بدء الترجمة (بيفحص تلقائيًا بعد ١٢ ثانية: اشتغل؟ وقف بخطأ؟ ولا اتعلّق؟) · تنزيل الموديلات (اكتمل/فشل/إيقاف مؤقت) · فحص التحديثات.
4. **قسم «📋 تشيك لوج» جديد** في الإعدادات ← عام: سويتش تشغيل · سويتش مراقبة حية · زرار تصدير (مشاركة الملف) · زرار مسح.
5. **مراقبة حية**: لما نفعّلها من الريبو (testlog/live.json برابط مؤقت ليه تاريخ انتهاء) البرنامج بيبعت الأسطر الجديدة كل ١٥ ثانية — نتابع كل زرار لحظيًا. مفيش أي مفاتيح في البرنامج.
6. **على الريبو**: testlog/README.md (الصيغة) · testlog/history.json (تاريخ تراكمي لكل فحص ونسخة) · dev-tests/checklog_compare.py (مقارنة جلسة بالتاريخ: اتصلح/اتكسر/لسه بايظ/جديد).

ما اتجرّبش على جهاز لسه.


## 🗂️ الملفات اللي اتغيّرت (أوتوماتيك)
```
➕ أضاف:  CHANGES_v1574.md
✏️ عدّل:   STATUS.txt
✏️ عدّل:   app/kt_manifest.txt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/BottomNav.kt
➕ أضاف:  app/src/main/java/com/tttt/subtitler/CheckLog.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/Core.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/Main.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/ModelCenterUi.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/ModelDl.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/Player.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/VisualMode.kt
➕ أضاف:  dev-tests/checklog_compare.py
➕ أضاف:  testlog/README.md
➕ أضاف:  testlog/history.json
➕ أضاف:  testlog/live.json
```
🔙 نسخة احتياطية قبل التعديل: `backup-v1573-run384` (للرجوع: Actions ← Rollback)
