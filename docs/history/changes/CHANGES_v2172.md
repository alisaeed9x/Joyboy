# Joyboy v2172 — كل شخص بصوته الحقيقي، وترجمة Grok للدبلجة (فوق v2171)

> **ما اتعملش compile ولا اتجرّب على جهاز.**

## ✨ جديد
- الدبلجة بقت تعرف المتكلمين من صوتهم، وكل شخص بياخد صوت ثابت طول الفيديو. راجل أو ست بتتحدد بأغلبية جمله.
- لو «فصل الصوت الحقيقي» مفعّل ونفع، التعرّف بيتم على الكلام بعد عزل الموسيقى.
- من إعدادات الدبلجة: قسم «تحديد المتكلمين»، ومنه تنزّل الموديل.
- من محرك ترجمة الدبلجة تقدر تختار Grok (xAI) وتحط مفتاحه.

## 🐞 اتصلح
- الزرار الأحمر بقى يمسح صوت الدبلجة بتاع الجلسة.

## ⚠️ خد بالك
- محتاج «مكتبات التشغيل» وموديل «تقسيم المتكلمين». من غيرهم الدبلجة بتشتغل بالطريقة القديمة.
- أول صوت هيتأخر، لأن أول دقيقة ونص من الفيديو لازم تتحلل الأول. ومع فصل الصوت بيستنى الفصل يخلص.
- الموسيقى العالية أو الكلام الواطي المتداخل ممكن يغلّطه. استخدم «دمج» و«فصل» من قايمة الشخصيات.
- «جروك» اللي في محركات التطبيق خدمة تانية (Groq)، ومفتاحها غير مفتاح Grok.

<details><summary>التفاصيل التقنية</summary>

- DubDiar.kt: دفعات ٩٠ث بعيّنة صوت لكل متكلم لتثبيت الهوية، والنتيجة في diar.json.
- DubGrok.kt (XaiDubTrans، api.x.ai، الافتراضي grok-4.7).
- Dubber.resolveSpeaker · ToolBox.diaRun/diaWhyNot · DubDiar.wipeSince من JoyApp.onPanic.
</details>


## 🗂️ الملفات اللي اتغيّرت (أوتوماتيك)
```
➕ أضاف:  CHANGES_v2172.md
✏️ عدّل:   STATUS.txt
✏️ عدّل:   app/kt_manifest.txt
➕ أضاف:  app/src/main/java/com/tttt/subtitler/DubDiar.kt
➕ أضاف:  app/src/main/java/com/tttt/subtitler/DubGrok.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/DubSet.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/DubUi.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/Dubber.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/JoyApp.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/Player.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/ToolBox.kt
✏️ عدّل:   dev-tests/panic_registry.txt
```
🔙 نسخة احتياطية قبل التعديل: `backup-v2171-run614` (للرجوع: Actions ← Rollback)
