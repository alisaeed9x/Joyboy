# Joyboy v2264 — شيل مركز العناية، وزرار تبديل المشغّل (فوق v2263)

> **ما اتعملش compile ولا اتجرّب على جهاز.**

## ✨ جديد
- زرار «المشغّل» في «المزيد» بقى بيبدّل بين المشغّل الأساسي وLite بدوسة واحدة.

## 🗑️ اتشال
- مركز العناية بالكامل. لو كان زرار «العناية» في شريطك المخصص هيختفي لوحده.

## ⚠️ خد بالك
- جرّب زرار التبديل وافتح فيديو بعده.

<details><summary>التفاصيل التقنية</summary>
اتمسح Care*.kt و 4 اختباراتها. BottomNav.moreGroups. موديول nvplayer زي ما هو.
</details>


## 🗂️ الملفات اللي اتغيّرت (أوتوماتيك)
```
➕ أضاف:  CHANGES_v2264.md
✏️ عدّل:   STATUS.txt
✏️ عدّل:   app/kt_manifest.txt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/BottomNav.kt
🗑️ حذف:   app/src/main/java/com/tttt/subtitler/CareApps.kt
🗑️ حذف:   app/src/main/java/com/tttt/subtitler/CareAppsUi.kt
🗑️ حذف:   app/src/main/java/com/tttt/subtitler/CareBatteryUi.kt
🗑️ حذف:   app/src/main/java/com/tttt/subtitler/CareClean.kt
🗑️ حذف:   app/src/main/java/com/tttt/subtitler/CareCleanUi.kt
🗑️ حذف:   app/src/main/java/com/tttt/subtitler/CareDeviceUi.kt
🗑️ حذف:   app/src/main/java/com/tttt/subtitler/CareKit.kt
🗑️ حذف:   app/src/main/java/com/tttt/subtitler/CareMetrics.kt
🗑️ حذف:   app/src/main/java/com/tttt/subtitler/CarePrivacyUi.kt
🗑️ حذف:   app/src/main/java/com/tttt/subtitler/CareRings.kt
🗑️ حذف:   app/src/main/java/com/tttt/subtitler/CareScanExtra.kt
🗑️ حذف:   app/src/main/java/com/tttt/subtitler/CareSecurity.kt
🗑️ حذف:   app/src/main/java/com/tttt/subtitler/CareSecurityUi.kt
🗑️ حذف:   app/src/main/java/com/tttt/subtitler/CareSpeedUi.kt
🗑️ حذف:   app/src/main/java/com/tttt/subtitler/CareUi.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/NavCustom.kt
🗑️ حذف:   app/src/test/java/devtests/appstest/CareAppsTest.kt
🗑️ حذف:   app/src/test/java/devtests/caretest/CareTest.kt
🗑️ حذف:   app/src/test/java/devtests/cleantest/CareCleanTest.kt
🗑️ حذف:   app/src/test/java/devtests/securitytest/CareSecurityTest.kt
✏️ عدّل:   dev-tests/ci-test-baseline.txt
```
🔙 نسخة احتياطية قبل التعديل: `backup-v2263-run707` (للرجوع: Actions ← Rollback)
