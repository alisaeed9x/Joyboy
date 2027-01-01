# v15.48 — تنزيل الموديلات بيكمّل بعد القطع + سؤال واضح للمفتاح/الموديل الناقص

## تنزيل الموديلات (مونشاين/ويشبر) كان بيفشل بـ SocketException
- السبب: كل جزء كان بيتحاول مرة واحدة بس — أي قطع في القراءة (شبكة ضعيفة) كان بيفشل التنزيل كله
- دلوقتي كل جزء بيتحاول لحد 5 مرات بفاصل متزايد، وكل محاولة بتكمّل من مكان ما وقفت (Range) مش من الصفر

## ضغطة «ترجم» من غير مفتاح أو موديل
- قبل كده: إشعار سريع بيفوت ومابيفتحش حاجة
- دلوقتي: سؤال واضح — محرك ناقصه مفتاح ← بتتفتح شاشة إدخال المفتاح على طول · موديل مش منزّل ← سؤال «⬇ موديل ناقص» بيفتح مركز الموديلات بزرار واحد

## جروك على الموسيقى: صفر جمل صامت
- لما فلتر الهلوسة يشيل كل مقاطع مقطع صوتي، اللوج بقى يقول صراحة «🔇 مفيش كلام واضح في المقطع ده (غالبًا موسيقى أو صمت)» بدل «0 جملة» من غير تفسير


## 🗂️ الملفات اللي اتغيّرت (أوتوماتيك)
```
➕ أضاف:  CHANGES_v1548.md
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/EngGroqPlug.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/EngMoon.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/EngWhisper.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/EngineApi.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/ModelDl.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/Player.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/PlugKit.kt
```
🔙 نسخة احتياطية قبل التعديل: `backup-v1547-run356` (للرجوع: Actions ← Rollback)
