# Joyboy v2230 — يوتيوب: تجربة مصدر تاني لما اللينك يترفض (فوق v2229)

> **ما اتعملش compile ولا اتجرّب على جهاز.**

## 🐞 اتصلح
- لما يوتيوب يرفض الفيديو، المشغّل بقى يجرّب مصادر تانية واحد ورا التاني، ويفحص اللينك قبل ما يشغّله. من غير إعلانات.
- المصدر اللي ينجح بيتحفظ 12 ساعة، فالفيديوهات الجاية تفتح بيه على طول.

## ⚠️ خد بالك
- أول فيديو ممكن ياخد ثواني زيادة وهو بيدوّر على مصدر شغال.
- جرّب فيديو طويل وقدّم لنصه، وابعت اللوج.
- المشغّل الصغير لسه مابيعيدش المحاولة لوحده.

<details><summary>التفاصيل التقنية</summary>
MtYt: recover + deepOk + force (VideoInfoService.setDebugForcedClient) · uaFor من userAgent العميل · لوج «عميل» و«🔀 (v2230)». Player: refRetryOnce بيتخطّى يوتيوب، وytSilentRetryOnce بينادي recover. meetube ما اتعدلش.
</details>


## 🗂️ الملفات اللي اتغيّرت (أوتوماتيك)
```
➕ أضاف:  CHANGES_v2230.md
✏️ عدّل:   STATUS.txt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/MtYt.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/Player.kt
✏️ عدّل:   docs/OPEN.md
```
🔙 نسخة احتياطية قبل التعديل: `backup-v2229-run673` (للرجوع: Actions ← Rollback)
