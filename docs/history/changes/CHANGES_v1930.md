# Joyboy v1930 — التقاط لينكات HLS اللي الموقع بيرفض قراءتها (فوق v1929)

> **ما اتعملش compile ولا اتجرّب على جهاز.**

## 🐞 اتصلح
- لينكات الفيديو (m3u8) اللي السيرفر بتاعها بيرفض يقرا قايمتها (زي سيرفرات cdn-video بالتوكن) كانت مابتظهرش في لوحة الفيديو الملتقط. دلوقتي بتظهر دايمًا، وتقدر تشغّلها وتنزّلها زي أي لينك. الجودة والمدة ممكن تفضل مجهولة لو القايمة ماتقرتش.

<details><summary>التفاصيل التقنية</summary>

- MediaCaptureDetector.fetchAndParseManifest: لو requestManifestBody رجّع null أو parseHls رجّع فاضي، بيتسجّل DetectedMedia (VIDEO/HLS، groupUrl = اللينك) بدل ما الدالة تخرج من غير تسجيل. DASH زي ما هو.
</details>


## 🗂️ الملفات اللي اتغيّرت (أوتوماتيك)
```
➕ أضاف:  CHANGES_v1930.md
✏️ عدّل:   STATUS.txt
✏️ عدّل:   clint/src/main/java/com/jhaiian/clint/mediacapture/MediaCaptureDetector.kt
```
🔙 نسخة احتياطية قبل التعديل: `backup-v1929-run440` (للرجوع: Actions ← Rollback)
