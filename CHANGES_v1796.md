# Joyboy v17.96 — كنس الكود الميت: دفعة المشغّل + GhAudio

## بسم الله الرحمن الرحيم

---

تنفيذ دفعة المحلّل (كنس الكود الميت — دوال بلا مُنادٍ إنتاج ولا تست، اتأكدنا بغريب قبل كل حذف):

1. Player.kt — ١٣ دالة ميتة اتشالت: exportBatches · stopRuns · trTranscriptWith · subSelectSheet · sfChoiceDialog · trSettingsKeysSheet · sfClearForBatch · sfRemote · subFileDialog · trComplete · replaceOld · hideOldRuns · tvHasPrevNext.
2. GhAudio.kt — دالتان ميتتان اتشالتا: pickAndStart · extractRange.
3. ⚠️ تصحيح مهم للمحلّل: قال إن إصلاح pts بتاع v17.86 واقع في مسار ميت (exportBatches المُنادي الوحيد لـ GhAudio.start) — غير صحيح: GhAudio.start مُناداه الحقيقي ghUpload (v1361 — بطلب علي: «📋 باتش الصوت محلي»، Player.kt:9673)، وcopyLast مُناداه من قايمتين. فالإصلاح في مسار حي، واتمسح بس الميت فعلًا.

ما اتجرّبتش على جهاز.
