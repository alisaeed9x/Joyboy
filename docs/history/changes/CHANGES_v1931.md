# Joyboy v1931 — شيل لسان 🎮 من المشغّل + إصلاح HLS بصوت منفصل + لوج بدء التشغيل (فوق v1930)

> **ما اتعملش compile ولا اتجرّب على جهاز.**

## 🐞 اتصلح
- فيديو HLS ليه صوت منفصل (زي سيرفرات cdn-video) كان بيتفتح بطريقة غلط فيفضل أسود ومابيشتغلش. دلوقتي بيتفتح صح.
- لما الفيديو يتعلّق من غير ما يطلع خطأ، اللوج بقى فيه سطر «بدء التشغيل»، وبعد 25 ثانية سطر تاني وفحص للرابط، عشان نعرف السبب.

## 🗑️ اتشال
- لسان 🎮 (الريموت) اللي كان ثابت على يمين المشغّل. الريموت لسه في الشريط السفلي.

## ⚠️ خد بالك
- اللوج بقى من ☰ قايمة المشغّل («📜 اللوج») بعد ما شلنا الزرار العايم.

<details><summary>التفاصيل التقنية</summary>

- TvModeFab.attachPhoneCtl: بيرجع بدري لأي PlayerActivity (مش remote بس).
- Player: الدمج بـMergingMediaSource بيستخدم HlsMediaSource لو الفيديو أو الصوت m3u8؛ سطر لوج في آخر startPlayback + postDelayed 25ث بينادي probeBody.
</details>


## 🗂️ الملفات اللي اتغيّرت (أوتوماتيك)
```
➕ أضاف:  CHANGES_v1931.md
✏️ عدّل:   STATUS.txt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/Player.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/TvModeFab.kt
```
🔙 نسخة احتياطية قبل التعديل: `backup-v1930-run441` (للرجوع: Actions ← Rollback)
