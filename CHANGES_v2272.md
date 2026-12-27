# Joyboy v2272 — وضع «تكبير» يملا شاشة التلفزيون (فوق v2271)

> **ما اتعملش compile ولا اتجرّب على جهاز.**

## ✨ جديد
- زرار حجم الشاشة ⛶ بقى بيلف على 3 أوضاع: احتواء ← تكبير ← ملء الشاشة.
- «تكبير»: بيملا الشاشة من فوق لتحت من غير ما يمط الصورة، وبيقص حتة من اليمين والشمال. وبيشتغل كمان لو السواد محفور جوه الفيديو نفسه (ممكن ياخد كام ثانية على ما يقيسه).

## ⚠️ خد بالك
- لو الفيلم فيه ترجمة محروقة على الأطراف أو في السواد تحت، «تكبير» ممكن يقص منها.

<details><summary>التفاصيل التقنية</summary>
Player.kt (curFit/nextFit/applyFit) · BarZoom.kt جديد (PixelCopy).
</details>


## 🗂️ الملفات اللي اتغيّرت (أوتوماتيك)
```
➕ أضاف:  CHANGES_v2272.md
✏️ عدّل:   STATUS.txt
✏️ عدّل:   app/kt_manifest.txt
➕ أضاف:  app/src/main/java/com/tttt/subtitler/BarZoom.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/Player.kt
✏️ عدّل:   docs/PLAYER_FEATURE_MATRIX.md
```
🔙 نسخة احتياطية قبل التعديل: `backup-v2271-run715` (للرجوع: Actions ← Rollback)
