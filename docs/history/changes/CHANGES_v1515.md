# v1515

1. [تحسين] R5: عزل حالة المحاولة المتغيّرة. thinkVar/tokenCap/تعطيل الموديلات اتنقلوا من Api العام لكلاس GemTuning بتتبنى نسخة منه لكل جلسة (Engine/GemFastTr) — تعلّم جلسة لسقف التوكنز أو تعطيل موديل مابيأثرش في جلسة تانية. ترقيم الطلبات gemSeq وحالة الضغط Overload بقوا سياق محرك مملوك لجيميناي (GemPlug) بدل سنجلتون عام، وتعلّم الميزات الجانبية ليه سياق مستوى المحرك (llmTuning). الكوتا اليومية زي ما هي خدمة مملوكة للمحرك. اختبار CI جديد: جلستين بقيم مختلفة وتأكيد عدم التسريب + فحص structural إن Api/Models مفيهمش حالة عامة.
2. [تحسين] R2/R8: توكنز بروتوكول الريموت القديمة tr_gem* اتنقل تعريفها وفكها وإنشاؤها من Player/PlayerPad لـ EngineRegistry (REMOTE_TR/REMOTE_TR_FREE/REMOTE_TR_AUDIO + isRemoteTrCmd/isRemotePreset) — نفس التوكنز الخارجية زي ما هي للعملاء القدامى، والمشغّل والباد مافيهمش أي نص tr_gem تاني.

> **ما اتجرّبش على جهاز.**


## 🗂️ الملفات اللي اتغيّرت (أوتوماتيك)
```
➕ أضاف:  CHANGES_v1515.md
✏️ عدّل:   STATUS.txt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/EngGemApi.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/EngGemEngine.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/EngGemFast.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/EngGemLlm.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/EngGemModels.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/EngGemPipe.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/EngGemPlug.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/EngGemSettings.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/EngineRegistry.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/Player.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/PlayerPad.kt
✏️ عدّل:   app/src/test/java/devtests/engineisolationtest/EngineIsolationTest.kt
```
🔙 نسخة احتياطية قبل التعديل: `backup-v1514-run324` (للرجوع: Actions ← Rollback)
