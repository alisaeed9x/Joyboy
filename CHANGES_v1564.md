# Joyboy v1564 — فحص المفاتيح بمصدر واحد (فوق v1563)

> **ما اتعملش compile على جهاز؛ بيلد CI بس.**

## 🔧 اتغيّر
- **`keysReady()` هو المرجع الوحيد لسؤال «المحرك ده عنده مفاتيح؟»:**
  - `GemPlug.keysReady()` بقت بتقرا مفاتيح جيميناي من مساحتها (`GemKeys.all()`) — كانت بتمرّ على `TrWizard.hasKeys()` اللي بيقرا المحرك الحالي، فلو الحالي محرك محلي (ويشبر/مونشاين) كانت بترجّع «جاهز» لجيميناي حتى من غير مفاتيح.
  - `TrWizard.hasKeys()` بقت بتسأل `EngineRegistry.current().keysReady()` (والمحرك اللي مابيحتاجش مفتاح = جاهز) بدل ما تعدّ المفاتيح بنفسها. مفيش دور بينها وبين `GemPlug` دلوقتي.
- اتحذفت `SubFileTr.realKeys` (ما حدش بيستخدمها).

## ⚠️ خد بالك
- سيبت `SubFileTr.hasKeys(eng)` (ترجمة ملف/لحظي: بيفحص مفاتيح LLM للمحرك المختار بفلتر الطول) و`RemoteClient.hasKeys()` (فيه حاجة تتبعت للتلفزيون؟) زي ما هم — سؤالهم مختلف عن «جاهز؟».
- محتاج تجربة: فتح نافذة المفاتيح أول مرة على جيميناي من غير مفاتيح، وترتيب بريستات الويزارد (جيميناي بمفاتيح وبدونها).

<details><summary>التفاصيل التقنية</summary>

- `EngGemPlug.kt` · `TrWizard.kt` (hasKeys) · `SubFileTr.kt` (حذف realKeys).
</details>


## 🗂️ الملفات اللي اتغيّرت (أوتوماتيك)
```
➕ أضاف:  CHANGES_v1564.md
✏️ عدّل:   STATUS.txt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/EngGemPlug.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/SubFileTr.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/TrWizard.kt
```
🔙 نسخة احتياطية قبل التعديل: `backup-v1563-run372` (للرجوع: Actions ← Rollback)
