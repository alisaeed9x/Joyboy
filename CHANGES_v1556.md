# v15.56

## توحيد getter الموديل (بند ٢ من خطة الفحص)
1. **modelName() هي الطريقة الوحيدة** لقراءة الموديل الحالي لأي محرك — currentModel() اتلغت من العقد ومن جيميناي وجروك (كانت بتقري نفس القيمة بطريقة تانية)، ومنتقي الموديلات 🔄 في شيت المشغّل بقى بيستخدم modelName().
2. conf.model كان ويفضل بيتملى من modelName() في اللقطة — يعني كل قراءة للموديل في البرنامج مصدرها واحد.
3. **parity للمحركات المحلية**: مونشاين وويسبر بقوا بيطبّقوا modelName() — بيردّوا الموديل المختار فعلًا (من اختيار «موديل مونشاين/ويشبر») بدل النص الفاضي، فسجل المكتبة والإحصائيات بقى فيها اسم موديلهم زي أي محرك.

## حراسة
4. اختباران عقد جديدان في CI: getter الموحّد بيرد من غير ما يقع لكل محرك · الموديل معروف (غير فاضي) لأي محرك محلي أو محرك ليه اختيار موديل.
5. حارس في بوابة الفصل: currentModel ممنوع ترجع برّه ملفات المحركات.


## 🗂️ الملفات اللي اتغيّرت (أوتوماتيك)
```
➕ أضاف:  CHANGES_v1556.md
✏️ عدّل:   STATUS.txt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/EngGemPlug.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/EngGroqPlug.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/EngMoon.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/EngWhisper.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/EngineApi.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/Player.kt
✏️ عدّل:   app/src/test/java/devtests/engineisolationtest/EngineIsolationTest.kt
✏️ عدّل:   dev-tests/check_engine_boundaries.sh
```
🔙 نسخة احتياطية قبل التعديل: `backup-v1555-run364` (للرجوع: Actions ← Rollback)
