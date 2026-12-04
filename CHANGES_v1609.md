# v16.09 — إصلاح تجميع: أدوات الترجمة

ما اتجرّبش على جهاز (CI compile + بوابة وصل مانعة + اختبارات محتوى JVM).

1. إصلاح خطأ تجميع في SubTools.decodeSmart: سطر `utf to badCount(utf) > 0` كان بيتفسّر `(utf to badCount) > 0` (أولوية العمليات في كوتلن) — بقى `utf to (badCount(utf) > 0)`. الخطأ وقّع بناء v1606/v1607 في CI.
