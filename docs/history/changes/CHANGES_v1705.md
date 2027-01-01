# v1705 — كراش علي ٠٠:٣٠ (v17.03) + تنزيل ML Kit

1. لوب «مكان التشغيل اتغيّر — مسح من 154» (١٧ مرة من غير تقدّم): runStart كان = نتيجة skipDone (بتقفز قدّام المناطق المتمسوحة) فـ pos < runStart-1 تفضل صح وكل دورة تعيد المسح. الأساس بقى floor(pos) + حاجز ٢٥٠ms.
2. سبام «اختفى نهائيًا»: rebuildEvents كان بيرجّع visible=true لأي نص قديم في الخريطة كل دورة ثم يطلّع «اختفى» تاني (آلاف الأسطر + ضغط ذاكرة). دلوقتي visible=true للنص الحيّ بس (nowQ-endQ<=8).
3. الكراش النيتف (RSS 600MB): السبب المرجّح ضغط الذاكرة/الفريمات من اللوب والسبام؛ ما قدرتش أثبت مصدره من اللوج (من غير tombstone). لو اتكرر ابعت اللوج وهنشوف.
4. ML Kit «Attempt to invoke virtual method … Task com.google.mlkit.commo…»: ما فيش قواعد keep لـML Kit/gms tasks/firebase components فالـR8 غالبًا قصّ تسجيل المكوّنات. اتضافت قواعد keep في proguard-rules.pro + MlKitContext.initializeIfNeeded قبل الاستخدام. (لو الفشل على جهاز من غير Play Services لسه بيطلع رسالة الخطأ.)
ما اتجرّبش على جهاز.
