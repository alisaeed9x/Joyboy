# Joyboy v2101 — حذف محرك اليوتيوب (فوق v2100)

> **ما اتعملش compile ولا اتجرّب على جهاز.**

## 🗑️ اتشال
- **محرك اليوتيوب (▶)** اتشال بالكامل من قايمة المحركات، لأنه مش شغّال. الترجمة بالمحركات التانية (جيميناي، جروك، جي ترانس، سينس فويس، تعرّف النظام) زي ما هي.
- لو كان هو المحرك المختار عندك، التطبيق هيرجع للمحرك الأول في القايمة لوحده.

<details><summary>التفاصيل التقنية</summary>
اتمسح EngYt.kt (YtPlug) وسطره من app/kt_manifest.txt وEngineList.BASE وحقن مفاتيحه في KeysSource. EngineIsolationTest اتعدّل (القايمة من غير ytgem). أسماء المحرك اتضافت في dev-tests/deleted_features.txt. EngineRegistry.current بيرجع ALL[0] لو الـid المحفوظ مش موجود. مفيش مفاتيح Cfg اتغيّرت.
</details>


## 🗂️ الملفات اللي اتغيّرت (أوتوماتيك)
```
➕ أضاف:  CHANGES_v2101.md
✏️ عدّل:   STATUS.txt
✏️ عدّل:   app/kt_manifest.txt
🗑️ حذف:   app/src/main/java/com/tttt/subtitler/EngYt.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/EngineList.kt
✏️ عدّل:   app/src/test/java/devtests/engineisolationtest/EngineIsolationTest.kt
✏️ عدّل:   dev-tests/deleted_features.txt
```
🔙 نسخة احتياطية قبل التعديل: `backup-v2100-run542` (للرجوع: Actions ← Rollback)
