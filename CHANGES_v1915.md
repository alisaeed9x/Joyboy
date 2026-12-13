# Joyboy v1915 — فيديوهات HLS من غير امتداد بتشتغل

> **ما اتعملش compile ولا اتجرّب على جهاز.**

## 🐞 اتصلح
- لينكات البث (HLS) اللي من غير «.m3u8» في آخرها (زي لينكات مواقع المباريات) كانت بتفشل بـ«خطأ في تشغيل الفيديو». دلوقتي المتصفح بيقول للمشغّل إن اللينك بث، ولو مقالش المشغّل بيجرّبه كبث لوحده من غير ما تعمل حاجة.

## ⚠️ خد بالك
- جرّب نفس الصفحة اللي فشلت (مباراة هوفنهايم وبايرن) من لوحة «الوسائل المكتشفة».
- مشكلة «تحديث اللينك: لقيت 0 رابط» (الصفحة المحمية) لسه زي ما هي، ما اتلمستش.

<details><summary>التفاصيل التقنية</summary>

- Player.kt: forceHls + hlsAwareItem (MimeTypes.APPLICATION_M3U8) + hlsSniffRetryOnce في onPlayerError (ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED/MALFORMED، محاولة واحدة)؛ isHlsUrl بيعتبر الـextra «hls».
- VideoPreviewActivity.start/startDirect: extra «hls» من format=HLS أو .m3u8.
</details>


## 🗂️ الملفات اللي اتغيّرت (أوتوماتيك)
```
➕ أضاف:  CHANGES_v1915.md
✏️ عدّل:   STATUS.txt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/Player.kt
✏️ عدّل:   clint/src/main/java/com/jhaiian/clint/mediacapture/VideoPreviewActivity.kt
```
🔙 نسخة احتياطية قبل التعديل: `backup-v1914-run426` (للرجوع: Actions ← Rollback)
