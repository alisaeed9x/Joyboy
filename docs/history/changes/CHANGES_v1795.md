# Joyboy v17.95 — استقرار + أول دفعة كنس (تدقيق المحلّل)

## بسم الله الرحمن الرحيم

---

1. استقرار (نمط تدقيق ٣-٢): مسابح الخيوط الدائمة في LiveCaption وRemoteLibrary (٢) وVideoScan بقت daemon زي باقي التطبيق. المسابح المحلية اللي بتتقفل بعد شغلها اتفحصت واتسابت.
2. كنس مفاتيح Cfg ميتة: gh_fail_id/name/url/sum (كتابة بلا أي قارئ — الإشعار بيستخدم المتغير المحلي) وui_new (كتابة بلا قارئ من v1248).
3. كنس دالة ميتة: GhCi.reschedule (بلا مُنادٍ).
4. كنس موارد ميتة (بلا أي مرجع): res/drawable/ic_stat_skipii.xml · res/drawable-nodpi/mc_ocr.png · res/interpolator/mt_emphasized_decelerate.xml.
5. تصحيح للمحلّل: TvPanic.kt مش ملف فاضي — هو تنفيذ قفل الطوارئ من v17.85 (موصول في ControllerPad)، والمعلومة عنده كانت قبل التنفيذ.

ما اتجرّبتش على جهاز.
