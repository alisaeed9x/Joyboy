# v15.55

## بوابة البدء الموحدة (بند ١ من خطة الفحص)
1. **startEngine بقت محروسة**: أي بدء للمحرك (يدوي · تلقائي · تبديل وضع · استئناف) بيعدّي على فحص واحد في مكان واحد: مفتاح موجود (لو المحرك محتاج) + موديل محلي منزّل (لمحركات الجهاز) + «واي فاي بس» مش حاجب. قبل كده الفحص كان في beginTranslate بس، وبدء من ٣ أماكن تانية كان بيشتغل من غير مفتاح.
2. البدء الممنوع بيفتح شاشة إدخال المفتاح / مركز الموديلات (لو الضغطة يدوية) أو إشعار واضح (لو تلقائي) — مفيش بدء صامت يفشل.
3. قرار المنع بقى من نقطة واحدة (startBlockReason) — beginTranslate بتعرضه بس.

## اختبارات عقود جديدة في CI (بند ٣)
4. «مفيش مفتاح = مفيش بدء» لكل محرك مسجّل، وبالمفتاح سبب المنع بيزول.
5. حقول مزامنة كل محرك في مساحة اسمه (e.<id>.*).
6. إعداد بيتحفظ وبيتراجع من مساحة المحرك نفسها.
7. عنوان المفاتيح وتلميح الخانة موجودين لكل محرك.
8. حارس جديد في بوابة الفصل (د): ممنوع override مكرر لعضو من عقد المحرك في نفس الملف (نوع الغلطة اللي كسرت بناء v1549).


## 🗂️ الملفات اللي اتغيّرت (أوتوماتيك)
```
➕ أضاف:  CHANGES_v1555.md
✏️ عدّل:   STATUS.txt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/EngMoon.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/EngWhisper.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/EngineApi.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/EngineRegistry.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/NetGate.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/Player.kt
✏️ عدّل:   app/src/test/java/devtests/engineisolationtest/EngineIsolationTest.kt
✏️ عدّل:   dev-tests/check_engine_boundaries.sh
```
🔙 نسخة احتياطية قبل التعديل: `backup-v1554-run363` (للرجوع: Actions ← Rollback)
