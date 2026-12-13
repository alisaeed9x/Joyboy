# Joyboy v1924 — الفيديو الملتقط من المتصفح بيوصل المشغّل بنفس بيانات المتصفح

> **ما اتعملش compile ولا اتجرّب على جهاز.**

## 🐞 اتصلح
- لما تشغّل فيديو ملتقط من المتصفح في Joyboy، المشغّل كان بياخد User-Agent وReferer والكوكيز بس. متصفح Clint الأصلي بيبعت لمشغّله كل هيدرز الطلب الأصلي (Origin وAccept وSec-Fetch وX-Requested-With وغيرهم)، وبعض السيرفرات بترفض أو بترجّع صفحة بدل الفيديو من غير الهيدرز دي. دلوقتي كلها بتوصل المشغّل.
- لينكات من غير امتداد (زي `/images/…/xxxx`) كان المتصفح عارف إنها HLS أو غيرها، لكن المعلومة دي كانت بتضيع في الطريق والمشغّل بيخمّن. دلوقتي بتتبعت للمشغّل.
- المشغّل كان بيكتب Origin من عنده فوق Origin الأصلي. دلوقتي بيسيب الأصلي.

## ✨ جديد
- لما التشغيل يفشل بخطأ «الملف مش مفهوم»، فحص الرابط بقى بيتعمل مرتين: مرة بعميل المشغّل ومرة بـOkHttp (نفس عميل مشغّل Clint). لو واحد رجّع فيديو والتاني لأ، السبب هيبان في 📜 اللوجز.

## ⚠️ خد بالك
- لو الفيديو لسه مابيشتغلش، افتح 📜 وابعتلي سطرين «🔬 فحص الرابط» و«🔬 نفس الفحص بـOkHttp».

<details><summary>التفاصيل التقنية</summary>

- VideoPreviewActivity.startDirect: بارامتر extraHeaders ← extra «hdrs» (أزواج اسم/قيمة) من غير UA/Referer/Cookie/Range/Accept-Encoding/Host/Content-Length/Connection/If-*/هيدر البروفايل. كل المنادين (لوحة الالتقاط، الترجمة، JoyBrowserActions، التشغيل بالـid) بيبعتوا requestHeaders وhls من format.
- Player: قراءة hdrs بعد ua/ref وقبل الكوكيز (الصريح أقوى)، وOrigin المستنتج بيتحط بس لو مفيش Origin.
- Player.probeBody: فحص ثاني بـokhttp3.OkHttpClient (يسجّل البروتوكول h2/http1.1).
- مقارنة مع ClintBrowser الأصلي: MediaPreviewPlayback بيستخدم OkHttpDataSource + StreamRequestHeaders.buildMap (كل الهيدرز الملتقطة) وبيحدد HLS/DASH من format المكتشف مش من الامتداد.
</details>


## 🗂️ الملفات اللي اتغيّرت (أوتوماتيك)
```
➕ أضاف:  CHANGES_v1924.md
✏️ عدّل:   STATUS.txt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/Player.kt
✏️ عدّل:   clint/src/main/java/com/jhaiian/clint/browser/JoyBrowserActions.kt
✏️ عدّل:   clint/src/main/java/com/jhaiian/clint/mediacapture/MediaCaptureDialog.kt
✏️ عدّل:   clint/src/main/java/com/jhaiian/clint/mediacapture/VideoPreviewActivity.kt
```
🔙 نسخة احتياطية قبل التعديل: `backup-v1923-run434` (للرجوع: Actions ← Rollback)
