# v1492

> **ما اتجرّبش على جهاز.** S2 من خطة فصل المحرك عن المشغّل: شيل "gem" و"txg" و"ai_only" من المشغّل. السلوك مطابق للقديم مع محرك جيميناي.

1. [تحسين] مفاتيح وضع الإعدادات بقت عامة: `tr` (ترجمة) و`tx` (تفريغ بس) بدل `gem`/`txg`. القيم القديمة (`gem` · `fgem` · `free` · `txg`) alias دايم في `EngineRegistry.normMk`.
2. [تحسين] إمكانيات الوضع (لهجة · أسلوب · بصري · ترجمة) بتتقرا من `caps` المحرك الحالي بدل ما تكون مكتوبة لجيميناي.
3. [تحسين] أسماء المحرك ونصوص المفاتيح («مفاتيح جيميناي» · «ضيف مفتاح» · البديل التلقائي · عنوان الوضع) بتيجي من الـplug (`nameAr` و`keysTitle` و`keysHintTr`) والموبايل بياخدها من حالة التلفزيون (`ms_eng` · `ms_keys_t`).
4. [تحسين] وضع «تفريغ بس» بيتعرف من `modeTxOnly` للمحرك (`EngineRegistry.isTxOnlyId`) في المشغّل وفي ويزارد الترجمة بدل نص `ai_only`.
5. [حذف] مدخل `entry == "gem"` في الويزارد بقى `direct` (ما كانش حد بيستعمله).


## 🗂️ الملفات اللي اتغيّرت (أوتوماتيك)
```
➕ أضاف:  CHANGES_v1492.md
✏️ عدّل:   STATUS.txt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/EngGemPlug.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/EngineApi.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/EngineRegistry.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/Player.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/PlayerPad.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/TrWizard.kt
```
🔙 نسخة احتياطية قبل التعديل: `backup-v1491-run301` (للرجوع: Actions ← Rollback)
