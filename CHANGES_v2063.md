# Joyboy v2063 — شاشة «الوسائط المكتشفة» بشكل جديد موحّد (فوق v2062)

> **ما اتعملش compile ولا اتجرّب على جهاز.**

## ✨ جديد
- كل فيديو بقى له كارت لوحده: صورة (لو الصفحة فيها فيديو واحد وليه صورة)، العنوان، المدة، وعدد الجودات.
- علامة M بتفتح وتقفل الجودات. كل جودة باسمها (Full HD / HD / 480p…) وحجمها ومدتها.
- على كل جودة: «مشاهدة» و«تنزيل» على طول، وثلاث نقط فيها المشاهدة والترجمة والتنزيل والرابط.
- تشغيل بمشغّل خارجي، وتنزيل من متصفح خارجي أو مدير تنزيل متثبّت (بيظهروا لو موجودين).
- «معلومات الفيديو» فيها الأبعاد والترميز ومعدل البت وباقي التفاصيل.
- «خيارات تانية» تحت: رابط الصفحة، رابط الفيديو المختار، وطيّ كل الفيديوهات.
- ألوان الشاشة: كحلي غامق وفانيلا ولمسة دهبي.

## ⚠️ خد بالك
- الدوسة على صف الجودة بقت بتختارها بس. التشغيل والتنزيل من الزراير.
- روابط DASH مالهاش رابط منفصل لكل جودة: المشاهدة بتفتح كل الجودات، والنسخ بينسخ الرابط الرئيسي. وده كمان بيحصل في HLS لو الفيديو من غير صوت ومالقيناش مسار صوت.
- المشغّل الخارجي مابياخدش الكوكيز، فممكن روابط محمية ماتشتغلش فيه.
- الحجم اللي قدامه ≈ تقديري.

<details><summary>التفاصيل التقنية</summary>
جديد: MediaVideoCards.kt، MediaExternalActions.kt. اتغيّر: MediaCaptureDialog، MediaActionSheet، MediaCaptureRow (بقى للصوت بس)، MainMediaCaptureDelegate، strings (عربي وإنجليزي). محرك الالتقاط والتشغيل والتنزيل ما اتلمسوش.
</details>


## 🗂️ الملفات اللي اتغيّرت (أوتوماتيك)
```
➕ أضاف:  CHANGES_v2063.md
✏️ عدّل:   STATUS.txt
✏️ عدّل:   clint/src/main/java/com/jhaiian/clint/browser/delegates/MainMediaCaptureDelegate.kt
✏️ عدّل:   clint/src/main/java/com/jhaiian/clint/mediacapture/MediaActionSheet.kt
✏️ عدّل:   clint/src/main/java/com/jhaiian/clint/mediacapture/MediaCaptureDialog.kt
✏️ عدّل:   clint/src/main/java/com/jhaiian/clint/mediacapture/MediaCaptureRow.kt
➕ أضاف:  clint/src/main/java/com/jhaiian/clint/mediacapture/MediaExternalActions.kt
➕ أضاف:  clint/src/main/java/com/jhaiian/clint/mediacapture/MediaVideoCards.kt
✏️ عدّل:   clint/src/main/res/values-ar/strings.xml
✏️ عدّل:   clint/src/main/res/values/strings.xml
```
🔙 نسخة احتياطية قبل التعديل: `backup-v2062-run503` (للرجوع: Actions ← Rollback)
