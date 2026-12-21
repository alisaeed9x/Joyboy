# Joyboy v2129 — مشغّل Lite الجديد (Nosved Player Lite) بقى الافتراضي (فوق v2128)

> **ما اتعملش compile ولا اتجرّب على جهاز.**

## ✨ جديد
- مشغّل فيديو جديد (Nosved Player Lite — مرخّص MIT): شاشة التشغيل والإيماءات والكنترولز والإعدادات الجانبية وقايمة «التالي» والترجمة على الشاشة.
- بقى هو الافتراضي: أي فيديو بيتفتح من أي مكان (المتصفح، يوتيوب، الملفات، التحميلات) بيفتح فيه.
- التبديل بينه وبين المشغّل الأساسي من **المزيد ← 🎬 المشغّلات**.
- فيديوهات يوتيوب بتتشغّل فيه بالرابط المباشر.

## ⚠️ خد بالك
- الفتح اللي طالب ترجمة تلقائية، أو فيديو يوتيوب صوته منفصل، بيتحوّل لوحده للمشغّل الأساسي (الترجمة جوه Lite لسه ما اتوصلتش).
- Lite بيفك الترميز بالموبايل بس (من غير FFmpeg)، زي المشغّل الأساسي.
- لو البيلد وقع ابعت سطور الخطأ.

<details><summary>التفاصيل التقنية</summary>

- موديول جديد `:nvplayer` (namespace `com.devson.nvplayerlite`) — كود Lite زي ما هو (حوالي 45 ملف)، `LICENSE-NosvedPlayerLite` جواه.
- بديل `NosvedMedia` (غير منشورة على Maven): حزمة `com.nosved.nosvedmedia` بنفس الأسماء من غير FFmpeg/dav1d.
- بديل Room: `data/NosvedDatabase.kt` بتخزين JSON في `filesDir/nvplayer` بنفس أسماء الـDAO.
- الموارد: `nv_strings.xml` (كل الأسماء بسابقة `nv_`) + ثيم `NvPlayerTheme`.
- `NvLiteActivity` بتقرا نفس extras المشغّل الأساسي (`url`/`ytid`/`ref`/`ua`/`cookie`/`hdrs`/`startms`/`title`)؛ `NvHttp` بيحط الهيدرز عبر `ResolvingDataSource`.
- `PlyNvPlug.kt`: `NvLitePlug` (id=`nvlite`) + `NvLiteControl` + `NvLiteBridge` (يوتيوب عبر `MtYt.video` والرجوع للأساسي).
- `PlayerList.DEFAULT_ID = "nvlite"`، و`PlayerRegistry.chosen()` بيستخدمه لما `player_id` فاضي.
- تعديلات صغيرة: `JoyApp` (تسجيل الجسر) · `MtSkin`/`NavSnap`/`NetLedger` (اسم الـActivity) · `settings.gradle.kts` · `app/build.gradle.kts` · `kt_manifest.txt`.
</details>


## 🗂️ الملفات اللي اتغيّرت (أوتوماتيك)
```
➕ أضاف:  CHANGES_v2129.md
✏️ عدّل:   STATUS.txt
✏️ عدّل:   app/build.gradle.kts
✏️ عدّل:   app/kt_manifest.txt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/JoyApp.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/MtSkin.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/NavSnap.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/NetLedger.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/PlayerList.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/PlayerRegistry.kt
➕ أضاف:  app/src/main/java/com/tttt/subtitler/PlyNvPlug.kt
➕ أضاف:  nvplayer/LICENSE-NosvedPlayerLite
➕ أضاف:  nvplayer/build.gradle.kts
➕ أضاف:  nvplayer/src/main/AndroidManifest.xml
➕ أضاف:  nvplayer/src/main/java/com/devson/nvplayerlite/NvHttp.kt
➕ أضاف:  nvplayer/src/main/java/com/devson/nvplayerlite/NvLiteActivity.kt
➕ أضاف:  nvplayer/src/main/java/com/devson/nvplayerlite/data/NosvedDatabase.kt
➕ أضاف:  nvplayer/src/main/java/com/devson/nvplayerlite/model/AspectMode.kt
➕ أضاف:  nvplayer/src/main/java/com/devson/nvplayerlite/model/ChapterInfo.kt
➕ أضاف:  nvplayer/src/main/java/com/devson/nvplayerlite/model/ControlRegion.kt
➕ أضاف:  nvplayer/src/main/java/com/devson/nvplayerlite/model/HdrType.kt
➕ أضاف:  nvplayer/src/main/java/com/devson/nvplayerlite/model/LanguageEntry.kt
➕ أضاف:  nvplayer/src/main/java/com/devson/nvplayerlite/model/PlayerButton.kt
➕ أضاف:  nvplayer/src/main/java/com/devson/nvplayerlite/model/PlayerSettingsActions.kt
➕ أضاف:  nvplayer/src/main/java/com/devson/nvplayerlite/model/TrackInfo.kt
➕ أضاف:  nvplayer/src/main/java/com/devson/nvplayerlite/model/Video.kt
➕ أضاف:  nvplayer/src/main/java/com/devson/nvplayerlite/model/VideoFolder.kt
➕ أضاف:  nvplayer/src/main/java/com/devson/nvplayerlite/model/ViewSettings.kt
➕ أضاف:  nvplayer/src/main/java/com/devson/nvplayerlite/model/WatchHistory.kt
➕ أضاف:  nvplayer/src/main/java/com/devson/nvplayerlite/player/PlayerManager.kt
➕ أضاف:  nvplayer/src/main/java/com/devson/nvplayerlite/repository/PlaybackSettingsRepository.kt
➕ أضاف:  nvplayer/src/main/java/com/devson/nvplayerlite/repository/WatchHistoryRepository.kt
➕ أضاف:  nvplayer/src/main/java/com/devson/nvplayerlite/ui/components/AspectIcons.kt
➕ أضاف:  nvplayer/src/main/java/com/devson/nvplayerlite/ui/components/CapsulePlayerControls.kt
➕ أضاف:  nvplayer/src/main/java/com/devson/nvplayerlite/ui/components/ComposeSubtitleOverlay.kt
➕ أضاف:  nvplayer/src/main/java/com/devson/nvplayerlite/ui/components/CustomSeekbar.kt
➕ أضاف:  nvplayer/src/main/java/com/devson/nvplayerlite/ui/components/DecoderSelectorDialog.kt
➕ أضاف:  nvplayer/src/main/java/com/devson/nvplayerlite/ui/components/DeviceStatsOverlay.kt
➕ أضاف:  nvplayer/src/main/java/com/devson/nvplayerlite/ui/components/GestureOverlay.kt
➕ أضاف:  nvplayer/src/main/java/com/devson/nvplayerlite/ui/components/InformationBottomSheet.kt
➕ أضاف:  nvplayer/src/main/java/com/devson/nvplayerlite/ui/components/MediaTracksBottomSheet.kt
➕ أضاف:  nvplayer/src/main/java/com/devson/nvplayerlite/ui/components/ModernStylePlayerControls.kt
➕ أضاف:  nvplayer/src/main/java/com/devson/nvplayerlite/ui/components/PlaybackSettingsSheet.kt
➕ أضاف:  nvplayer/src/main/java/com/devson/nvplayerlite/ui/components/PlayerControls.kt
➕ أضاف:  nvplayer/src/main/java/com/devson/nvplayerlite/ui/components/PlayingIndicator.kt
➕ أضاف:  nvplayer/src/main/java/com/devson/nvplayerlite/ui/components/SideSheet.kt
➕ أضاف:  nvplayer/src/main/java/com/devson/nvplayerlite/ui/components/sheets/AudioSettingsSideSheet.kt
➕ أضاف:  nvplayer/src/main/java/com/devson/nvplayerlite/ui/components/sheets/ChaptersSideSheet.kt
➕ أضاف:  nvplayer/src/main/java/com/devson/nvplayerlite/ui/components/sheets/DecoderSideSheet.kt
➕ أضاف:  nvplayer/src/main/java/com/devson/nvplayerlite/ui/components/sheets/PlayerSettingsSideSheet.kt
➕ أضاف:  nvplayer/src/main/java/com/devson/nvplayerlite/ui/components/sheets/PlayerUpNextQueuePanel.kt
➕ أضاف:  nvplayer/src/main/java/com/devson/nvplayerlite/ui/components/sheets/SectionHeader.kt
➕ أضاف:  nvplayer/src/main/java/com/devson/nvplayerlite/ui/components/sheets/SubtitleSettingsSideSheet.kt
➕ أضاف:  nvplayer/src/main/java/com/devson/nvplayerlite/ui/icons/AspectIcons.kt
➕ أضاف:  nvplayer/src/main/java/com/devson/nvplayerlite/ui/screens/InformationBottomSheet.kt
➕ أضاف:  nvplayer/src/main/java/com/devson/nvplayerlite/ui/screens/VideoScreen.kt
➕ أضاف:  nvplayer/src/main/java/com/devson/nvplayerlite/ui/screens/videolist/components/list/VideoThumbnail.kt
➕ أضاف:  nvplayer/src/main/java/com/devson/nvplayerlite/ui/theme/AppThemePalette.kt
➕ أضاف:  nvplayer/src/main/java/com/devson/nvplayerlite/ui/theme/Color.kt
➕ أضاف:  nvplayer/src/main/java/com/devson/nvplayerlite/ui/theme/Theme.kt
➕ أضاف:  nvplayer/src/main/java/com/devson/nvplayerlite/ui/theme/Type.kt
➕ أضاف:  nvplayer/src/main/java/com/devson/nvplayerlite/util/AppLogger.kt
➕ أضاف:  nvplayer/src/main/java/com/devson/nvplayerlite/util/Formatters.kt
➕ أضاف:  nvplayer/src/main/java/com/devson/nvplayerlite/util/MediaMetadataUtility.kt
➕ أضاف:  nvplayer/src/main/java/com/devson/nvplayerlite/util/ModifierExtensions.kt
➕ أضاف:  nvplayer/src/main/java/com/devson/nvplayerlite/viewmodel/SettingsViewModel.kt
➕ أضاف:  nvplayer/src/main/java/com/devson/nvplayerlite/viewmodel/VideoViewModel.kt
➕ أضاف:  nvplayer/src/main/java/com/nosved/nosvedmedia/NosvedMedia.kt
➕ أضاف:  nvplayer/src/main/java/com/nosved/nosvedmedia/media3/Stub.kt
➕ أضاف:  nvplayer/src/main/res/values/nv_strings.xml
➕ أضاف:  nvplayer/src/main/res/values/nv_theme.xml
✏️ عدّل:   settings.gradle.kts
```
🔙 نسخة احتياطية قبل التعديل: `backup-v2128-run571` (للرجوع: Actions ← Rollback)
