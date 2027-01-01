# Joyboy v2053 — إنجليزي مدمج + اتجاه الصفحات + «ما الجديد» (فوق v2052)

> **ما اتعملش compile ولا اتجرّب على جهاز.**

## 🐞 اتصلح
- مع الإنجليزي الصفحات بقت من الشمال لليمين.
- «ما الجديد» بقت تظهر بعد التحديث.

## ✨ جديد
- أول دفعة ترجمة إنجليزي جوه البرنامج: المفتاح، الأذونات، التحميلات، وجزء من «المزيد» ومركز الموديلات.

## ⚠️ خد بالك
- باقي النصوص لسه بتتترجم من النت مؤقتًا لحد ما تتضاف.

<details><summary>التفاصيل التقنية</summary>
assets/i18n_en.json، I18n (bundled + pageDir)، شيل prefetch.
</details>


## 🗂️ الملفات اللي اتغيّرت (أوتوماتيك)
```
➕ أضاف:  CHANGES_v2053.md
✏️ عدّل:   STATUS.txt
➕ أضاف:  app/src/main/assets/i18n_en.json
🗑️ حذف:   app/src/main/assets/i18n_src.json
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/AllRail.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/AudioBridge.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/BottomNav.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/CareCleanUi.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/CareKit.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/CarePrivacyUi.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/Changelog.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/ClipHistory.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/ControllerPad.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/CrashAct.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/DlQuality.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/EndOverlay.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/EngGemKeyBrowser.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/EngGemKeyDialog.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/EngGemSettings.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/FileManager.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/FtPicker.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/FtUi.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/FtWeb.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/GhCiUi.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/Glass.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/HistRails.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/HtmlUi.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/I18n.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/InPlaceDl.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/IrCatalogUi.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/IrProfilesUi.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/IrWizardUi.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/JoyboyBrowserBar.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/KeyStatus.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/LaneKeys.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/LibraryUi.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/Links.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/LiveCaption.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/Lock.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/LogArchiveUi.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/Main.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/MediaOps.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/MediaSwitch.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/MiniDock.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/MobileDataGuard.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/ModelCenterUi.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/MtHeader.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/MusicUi.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/NavCustom.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/NetLog.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/NetStatsUi.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/NextPanel.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/Notes.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/Notice.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/PlayQueueUi.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/Player.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/PlayerPad.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/PlayerRail.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/PromptsUi.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/QueueUi.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/ResumeAsk.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/Settings.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/SongCatch.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/Startup.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/StatsUi.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/StatusStrip.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/SubTools.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/TasksUi.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/Theme.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/TrLibUi.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/TrSheetUi.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/TrWizard.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/TransferUi.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/TvFiles.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/TvFolderCard.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/TvHome.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/TvLookPad.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/TvModeFab.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/TvPresets.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/TvShell.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/TvSkinBrand.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/TvSkinGlass.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/TvSkinHomes.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/TvSkinHub.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/TvUpNext.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/TvUpdate.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/TvWifi.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/Ui.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/UniSearch.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/Upd.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/UpdateSheet.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/VideoPicker.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/YtChannel.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/YtCodeLogin.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/YtFallback.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/YtNext.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/YtProUi.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/YtWatch.kt
```
🔙 نسخة احتياطية قبل التعديل: `backup-v2052-run493` (للرجوع: Actions ← Rollback)
