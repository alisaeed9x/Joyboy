# Joyboy v2233 — الدبلجة فصحى بس (فوق v2232)

> **ما اتعملش compile ولا اتجرّب على جهاز.**

## 🐞 اتصلح
- الترجمة كانت ممكن تطلع مصري فالدبلجة تقرا غلط → وقت الدبلجة الترجمة بقت فصحى بس، ولو كانت على لهجة بترجع فصحى لوحدها.

## 🗑️ اتشال
- اختيار «فصحى / مصري» من إعدادات الدبلجة ومن تركيباتي.

## ⚠️ خد بالك
- صف اللهجة بيختفي من الترجمة والدبلجة شغّالة، ويرجع لما توقفها. الترجمة العادية فيها اللهجات زي ما هي.
- فيديو اتترجم مصري قبل كده ولسه باين مصري: ترجمه من الأول.

<details><summary>التفاصيل التقنية</summary>
DubSet (اتشال style/setStyle) · TrState.writeDialect بيجبر فصحى وDubSet.live · Player.dubForceMsa وdialectPick · TrLaneUi.dialectRow · DubUi, MySetups, DubTrans, DubGrok, DubLive.
</details>


## 🗂️ الملفات اللي اتغيّرت (أوتوماتيك)
```
➕ أضاف:  CHANGES_v2233.md
✏️ عدّل:   STATUS.txt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/DubGrok.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/DubLive.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/DubSet.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/DubTrans.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/DubUi.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/MySetups.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/Player.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/TrLaneUi.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/TrState.kt
✏️ عدّل:   docs/OPEN.md
✏️ عدّل:   docs/PLAYER_FEATURE_MATRIX.md
```
🔙 نسخة احتياطية قبل التعديل: `backup-v2232-run676` (للرجوع: Actions ← Rollback)
