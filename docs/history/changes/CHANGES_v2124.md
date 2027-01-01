# Joyboy v2124 — باب واحد لفتح المشغّل (أساس إضافة مشغّلات تانية) (فوق v2123)

> **ما اتعملش compile ولا اتجرّب على جهاز.**

## ✨ جديد
- كل الأماكن اللي بتفتح فيديو (الملفات، يوتيوب، المتصفح، المكتبة، التلفزيون، الإشعار...) بقت بتعدّي على باب واحد بدل ما كل مكان يفتح المشغّل لوحده.
- المشغّل الحالي متسجّل كأول مشغّل باسم «المشغّل الأساسي»، وشكله وزراره زي ما هم بالظبط.
- بقى فيه قايمة مشغّلات (زي قايمة المحركات): إضافة مشغّل جديد بعد كده = ملف جديد + سطر واحد في القايمة.

## ⚠️ خد بالك
- مفيش أي تغيير في شكل أو سلوك المشغّل دلوقتي. الغرض تمهيد للمرحلة الجاية (الأزرار المشتركة للترجمة والمشغّل التاني).
- جرّب تفتح فيديو من: ملف محلي، يوتيوب، المتصفح، مكتبة الترجمات، إشعار التشغيل، والتلفزيون، وتتأكد إن المشغّل بيفتح زي الأول.

<details><summary>التفاصيل التقنية</summary>

المالك الجديد لقرار «أي مشغّل يفتح»: `PlayerRegistry` (الاختيار بإعداد `player_id` والرجوع للأساسي) و`PlayerLauncher.intent(ctx)` (الباب الوحيد). العقد: `PlayerPlug`. التسجيل: `PlayerList`. المشغّل الحالي: `ClassicPlayerPlug` في `PlyClassicPlug.kt`.
اتحذفت 23 نقطة فتح مباشرة لـ`PlayerActivity::class.java` في 12 ملف (Main · TvLink · FileManager · TransferUi · TrLibUi · KeepAliveService · NetStatsUi · TvDirect · TvHome · TvWatchNext · PlayQueue · LogArchiveUi) واتبدلت بـ`PlayerLauncher.intent(...)`. نسخة صفحة يوتيوب `PlayerYtActivity` فاضلة زي ما هي. بوابة جديدة `dev-tests/check_player_door.sh` بتتنادى من `check_feature_wiring.sh`. الملفات الخمسة الجديدة اتضافت في `app/kt_manifest.txt`.
لسه: عقد القدرات والأزرار المشتركة (المرحلة 2) — `PlayerActivity` عنده دوال static (brain/remote*/panicClose/hasLive) بيستخدمها التلفزيون وBrainRpc، فالمشغّل التاني محتاج واجهة حالة حيّة بدلها.
</details>


## 🗂️ الملفات اللي اتغيّرت (أوتوماتيك)
```
➕ أضاف:  CHANGES_v2124.md
✏️ عدّل:   STATUS.txt
✏️ عدّل:   app/kt_manifest.txt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/FileManager.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/KeepAliveService.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/LogArchiveUi.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/Main.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/NetStatsUi.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/PlayQueue.kt
➕ أضاف:  app/src/main/java/com/tttt/subtitler/PlayerLauncher.kt
➕ أضاف:  app/src/main/java/com/tttt/subtitler/PlayerList.kt
➕ أضاف:  app/src/main/java/com/tttt/subtitler/PlayerPlug.kt
➕ أضاف:  app/src/main/java/com/tttt/subtitler/PlayerRegistry.kt
➕ أضاف:  app/src/main/java/com/tttt/subtitler/PlyClassicPlug.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/TrLibUi.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/TransferUi.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/TvDirect.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/TvHome.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/TvLink.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/TvWatchNext.kt
✏️ عدّل:   dev-tests/check_feature_wiring.sh
➕ أضاف:  dev-tests/check_player_door.sh
```
🔙 نسخة احتياطية قبل التعديل: `backup-v2123-run566` (للرجوع: Actions ← Rollback)
