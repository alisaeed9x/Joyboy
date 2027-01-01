# v14.50 — إصلاح ترجمة جروك (404)

1. [إصلاح] ترجمة جروك كانت بتفشل دايمًا بـ HTTP 404 لأن الموديل llama-3.3-70b-versatile اتشال من Groq. الموديل الافتراضي بقى openai/gpt-oss-120b (البديل الرسمي في console.groq.com/docs/deprecations) بتفكير خفيف عشان السرعة، ولو اتشال برضه بيجرّب openai/gpt-oss-20b تلقائيًا ويسجّل ده في اللوج. الإعداد groq_chat_model بيغلب الافتراضي، وأسماء الموديلات المشالة المتخزنة بتتجاهل.
2. [إصلاح] قايمة الموديلات المجانية (FreeLLM) كان فيها نفس الموديلين المشالين لـ Groq؛ اتبدلوا لـ gpt-oss-20b / gpt-oss-120b.
3. [إصلاح] رسالة «مفتاح جروك ناقص» كانت بتظهر والمفتاح موجود فعلًا (لما ترجمة جروك تفشل). دلوقتي بتظهر بس لو المفتاح فعلًا فاضي، وغير كده «ترجمة جروك لسه ماكملتش — إعادة».
4. [تحسين] سطر «مشكلة اتصال» بقى بيتسجل مرة كل 30 ثانية لنفس الرسالة بدل التكرار.


## 🗂️ الملفات اللي اتغيّرت (أوتوماتيك)
```
➕ أضاف:  CHANGES_v1450.md
✏️ عدّل:   STATUS.txt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/Engine.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/ExtTranslate.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/FreeLlm.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/GroqPipe.kt
```
🔙 نسخة احتياطية قبل التعديل: `backup-v1449-run259` (للرجوع: Actions ← Rollback)
