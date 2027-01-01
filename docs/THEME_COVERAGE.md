# حصر تغطية الثيم

متولّد من `python3 tools/theme_audit.py report`. فحص نصّي ثابت: **الحالة مش دليل إن المكوّن بيتحدّث وقت التشغيل**، ولا في أي مكوّن اتجرّب.

## ملخّص الموديولات

| الموديول | ملفات شكل | رموز ثيم | مختلط | ثابت | ألوان ثابتة | نوافذ | حركة | خط/حواف |
|---|--|--|--|--|--|--|--|--|
| app | 324 | 63 | 100 | 97 | 1329 | 1281 | 399 | 782 |
| clint | 289 | 18 | 4 | 65 | 1251 | 431 | 294 | 1375 |
| desktop | 1 | 0 | 0 | 1 | 2 | 0 | 0 | 0 |
| meetube | 10 | 5 | 0 | 1 | 1 | 16 | 0 | 0 |
| nvplayer | 31 | 7 | 16 | 5 | 645 | 30 | 155 | 279 |
| skipii | 36 | 8 | 15 | 5 | 186 | 27 | 279 | 346 |

## مصادر الثيم (عدد الملفات)

- Themes (المركزي): 128
- Glass: 66
- XML theme/res: 61
- MaterialTheme: 50
- MtSkin/YtSkin: 12
- MeeRes: 5
- TvSkins: 5

## كل ملف

| الملف | الحالة | المصدر | ألوان ثابتة | نوافذ | حركة |
|---|---|---|--|--|--|
| clint/src/main/java/com/jhaiian/clint/ui/theme/AccentPalettes.kt | ثابت | — | 956 | 0 | 0 |
| nvplayer/src/main/java/com/devson/nvplayerlite/ui/theme/AppThemePalette.kt | ثابت | — | 420 | 0 | 0 |
| skipii/src/main/java/com/decio/skipii/Theme.kt | تعريف ألوان | — | 278 | 0 | 0 |
| app/src/main/java/com/tttt/subtitler/Player.kt | مختلط | Themes (المركزي)، Glass | 142 | 176 | 24 |
| app/src/main/java/com/tttt/subtitler/TvHome.kt | مختلط | Themes (المركزي)، TvSkins | 61 | 103 | 17 |
| app/src/main/java/com/tttt/subtitler/PlayerPad.kt | مختلط | Themes (المركزي)، Glass | 54 | 8 | 0 |
| skipii/src/main/java/com/decio/skipii/VideoView.kt | مختلط | MaterialTheme | 49 | 6 | 47 |
| nvplayer/src/main/java/com/devson/nvplayerlite/ui/theme/Color.kt | تعريف ألوان | — | 46 | 0 | 0 |
| app/src/main/java/com/tttt/subtitler/HtmlUi.kt | مختلط | Themes (المركزي)، Glass، XML theme/res | 43 | 1 | 4 |
| nvplayer/src/main/java/com/devson/nvplayerlite/ui/components/CapsulePlayerControls.kt | مختلط | MaterialTheme | 43 | 0 | 23 |
| nvplayer/src/main/java/com/devson/nvplayerlite/ui/components/ModernStylePlayerControls.kt | مختلط | MaterialTheme | 38 | 0 | 3 |
| skipii/src/main/java/com/decio/skipii/Tv.kt | مختلط | MaterialTheme | 34 | 0 | 18 |
| nvplayer/src/main/java/com/devson/nvplayerlite/ui/components/GestureOverlay.kt | ثابت | — | 32 | 0 | 43 |
| app/src/main/java/com/tttt/subtitler/MusicUi.kt | مختلط | Themes (المركزي)، Glass | 31 | 17 | 32 |
| app/src/main/java/com/tttt/subtitler/VisualMode.kt | ثابت | — | 30 | 0 | 0 |
| app/src/main/java/com/tttt/subtitler/TrSheetUi.kt | مختلط | Themes (المركزي)، Glass | 29 | 1 | 0 |
| nvplayer/src/main/java/com/devson/nvplayerlite/ui/components/PlayerControls.kt | مختلط | MaterialTheme | 29 | 2 | 2 |
| app/src/main/java/com/tttt/subtitler/YtWatch.kt | مختلط | MeeRes، MtSkin/YtSkin، Glass | 26 | 41 | 9 |
| skipii/src/main/java/com/decio/skipii/Shorts.kt | مختلط | MaterialTheme | 26 | 0 | 13 |
| app/src/main/java/com/tttt/subtitler/ControllerPad.kt | مختلط | Themes (المركزي)، Glass | 25 | 9 | 0 |
| app/src/main/java/com/tttt/subtitler/MtGlass.kt | مختلط | Themes (المركزي)، MeeRes، Glass | 24 | 0 | 6 |
| app/src/main/java/com/tttt/subtitler/YtProUi.kt | مختلط | Themes (المركزي)، MtSkin/YtSkin، Glass | 24 | 93 | 19 |
| app/src/main/java/com/tttt/subtitler/FrQueue.kt | مختلط | XML theme/res | 22 | 0 | 0 |
| app/src/main/java/com/tttt/subtitler/YtSkin.kt | مختلط | Themes (المركزي)، MtSkin/YtSkin | 22 | 0 | 0 |
| app/src/main/java/com/tttt/subtitler/ClipWatch.kt | مختلط | Themes (المركزي) | 21 | 1 | 4 |
| app/src/main/java/com/tttt/subtitler/TvSkinHomes.kt | ثابت | — | 21 | 0 | 2 |
| app/src/main/java/com/tttt/subtitler/SubStyle.kt | ثابت | — | 19 | 0 | 0 |
| app/src/main/java/com/tttt/subtitler/Theme.kt | تعريف ألوان | Themes (المركزي)، MeeRes | 19 | 1 | 0 |
| nvplayer/src/main/java/com/devson/nvplayerlite/ui/components/DeviceStatsOverlay.kt | مختلط | MaterialTheme | 19 | 0 | 2 |
| app/src/main/java/com/tttt/subtitler/AppearanceUi.kt | مختلط | Themes (المركزي) | 16 | 4 | 0 |
| app/src/main/java/com/tttt/subtitler/DubUi.kt | مختلط | Glass | 16 | 15 | 0 |
| app/src/main/java/com/tttt/subtitler/IconPackCore.kt | ثابت | — | 16 | 0 | 0 |
| app/src/main/java/com/tttt/subtitler/IrCatalogUi.kt | ثابت | — | 16 | 6 | 0 |
| app/src/main/java/com/tttt/subtitler/PrayerWidget.kt | ثابت | — | 16 | 0 | 0 |
| clint/src/main/res/drawable/ic_clint_logo.xml | ثابت | — | 16 | 0 | 0 |
| app/src/main/java/com/tttt/subtitler/IrRemoteView.kt | ثابت | — | 15 | 0 | 0 |
| app/src/main/java/com/tttt/subtitler/LinkBubble.kt | ثابت | — | 15 | 0 | 5 |
| app/src/main/java/com/tttt/subtitler/PlayQueueUi.kt | مختلط | Themes (المركزي) | 15 | 13 | 0 |
| clint/src/main/res/drawable/ic_launcher_foreground.xml | ثابت | — | 15 | 0 | 0 |
| clint/src/main/res/drawable/ic_launcher_foreground_cyan.xml | ثابت | — | 15 | 0 | 0 |
| clint/src/main/res/drawable/ic_launcher_foreground_doom.xml | ثابت | — | 15 | 0 | 0 |
| clint/src/main/res/drawable/ic_launcher_foreground_white.xml | ثابت | — | 15 | 0 | 0 |
| skipii/src/main/java/com/decio/skipii/CaptionsUi.kt | مختلط | MaterialTheme | 15 | 4 | 4 |
| app/src/main/java/com/tttt/subtitler/Notice.kt | مختلط | Themes (المركزي) | 14 | 1 | 6 |
| clint/src/main/java/com/jhaiian/clint/browser/video/VideoPlayerOverlay.kt | ثابت | — | 14 | 0 | 3 |
| clint/src/main/java/com/jhaiian/clint/ui/theme/ClintThemeResolver.kt | ثابت | — | 14 | 0 | 0 |
| app/src/main/java/com/tttt/subtitler/ModelCenterUi.kt | مختلط | Themes (المركزي) | 13 | 15 | 10 |
| app/src/main/java/com/tttt/subtitler/TvLookPad.kt | ثابت | — | 13 | 2 | 0 |
| app/src/main/res/values/mt_res_v1074.xml | مختلط | XML theme/res | 13 | 19 | 0 |
| nvplayer/src/main/java/com/devson/nvplayerlite/ui/components/AspectIcons.kt | ثابت | — | 13 | 0 | 0 |
| app/src/main/java/com/tttt/subtitler/NextPanel.kt | ثابت | — | 12 | 0 | 6 |
| app/src/main/java/com/tttt/subtitler/SubSelect.kt | ثابت | — | 12 | 0 | 0 |
| app/src/main/java/com/tttt/subtitler/IrTv.kt | ثابت | — | 11 | 11 | 0 |
| app/src/main/java/com/tttt/subtitler/JoyTokens.kt | ثابت | — | 11 | 0 | 0 |
| app/src/main/java/com/tttt/subtitler/LibraryUi.kt | مختلط | Themes (المركزي)، Glass، XML theme/res | 11 | 13 | 12 |
| app/src/main/res/layout/widget_actions.xml | ثابت | — | 11 | 0 | 0 |
| clint/src/main/java/com/jhaiian/clint/blocker/WebsiteBlockerScreen.kt | ثابت | — | 11 | 0 | 0 |
| clint/src/main/java/com/jhaiian/clint/grabber/GrabberPreview.kt | ثابت | — | 11 | 0 | 2 |
| clint/src/main/res/values/ic_launcher_bg.xml | ثابت | — | 11 | 0 | 0 |
| app/src/main/java/com/tttt/subtitler/FtWeb.kt | مختلط | Themes (المركزي) | 10 | 1 | 0 |
| app/src/main/java/com/tttt/subtitler/IrWizardUi.kt | ثابت | — | 10 | 15 | 0 |
| app/src/main/java/com/tttt/subtitler/TvSkinPreview.kt | مختلط | Themes (المركزي) | 10 | 0 | 0 |
| app/src/main/java/com/tttt/subtitler/YtChannel.kt | مختلط | MtSkin/YtSkin | 10 | 11 | 0 |
| clint/src/main/java/com/jhaiian/clint/tabs/TabMenuComponents.kt | ثابت | — | 10 | 2 | 23 |
| nvplayer/src/main/java/com/devson/nvplayerlite/ui/theme/Theme.kt | تعريف ألوان | — | 10 | 0 | 0 |
| app/src/main/java/com/tttt/subtitler/QuoteCard.kt | ثابت | — | 9 | 0 | 0 |
| app/src/main/res/layout/widget_music.xml | مختلط | XML theme/res | 9 | 0 | 0 |
| clint/src/main/java/com/jhaiian/clint/mediacapture/MediaVideoCards.kt | ثابت | — | 9 | 2 | 0 |
| clint/src/main/java/com/jhaiian/clint/profiles/BrowserProfile.kt | ثابت | — | 9 | 0 | 0 |
| clint/src/main/java/com/jhaiian/clint/tabs/TabGroup.kt | ثابت | — | 9 | 0 | 0 |
| clint/src/main/java/com/jhaiian/clint/ui/ClintColorSwatchGrid.kt | ثابت | — | 9 | 0 | 0 |
| app/src/main/java/com/tttt/subtitler/GlassPanel.kt | مختلط | Themes (المركزي)، Glass | 8 | 0 | 0 |
| app/src/main/java/com/tttt/subtitler/Notes.kt | مختلط | Themes (المركزي) | 8 | 0 | 0 |
| clint/src/main/java/com/jhaiian/clint/browser/menu/MainMenuDelegate.kt | ثابت | — | 8 | 0 | 0 |
| nvplayer/src/main/java/com/devson/nvplayerlite/ui/components/ComposeSubtitleOverlay.kt | ثابت | — | 8 | 0 | 9 |
| nvplayer/src/main/java/com/devson/nvplayerlite/ui/components/sheets/PlayerUpNextQueuePanel.kt | مختلط | MaterialTheme | 8 | 0 | 8 |
| skipii/src/main/java/com/decio/skipii/SponsorBlock.kt | ثابت | — | 8 | 0 | 0 |
| skipii/src/main/java/com/decio/skipii/UiKit.kt | مختلط | MaterialTheme | 8 | 0 | 3 |
| app/src/main/java/com/tttt/subtitler/BottomNav.kt | مختلط | Themes (المركزي)، Glass | 7 | 6 | 24 |
| app/src/main/java/com/tttt/subtitler/CrashAct.kt | مختلط | Themes (المركزي)، XML theme/res | 7 | 0 | 0 |
| app/src/main/java/com/tttt/subtitler/IrProfilesUi.kt | ثابت | — | 7 | 16 | 0 |
| app/src/main/java/com/tttt/subtitler/JoyLayout.kt | مختلط | Themes (المركزي) | 7 | 13 | 0 |
| app/src/main/java/com/tttt/subtitler/TransferUi.kt | مختلط | Themes (المركزي)، XML theme/res | 7 | 27 | 4 |
| app/src/main/java/com/tttt/subtitler/TvPlayerBar.kt | مختلط | Themes (المركزي)، Glass | 7 | 0 | 0 |
| app/src/main/java/com/tttt/subtitler/TvShell.kt | مختلط | Themes (المركزي) | 7 | 0 | 2 |
| app/src/main/java/com/tttt/subtitler/Ui.kt | مختلط | Themes (المركزي)، MtSkin/YtSkin، Glass، XML theme/res | 7 | 0 | 0 |
| app/src/main/java/com/tttt/subtitler/YtShortsNeo.kt | ثابت | — | 7 | 8 | 4 |
| app/src/main/res/layout/widget_tasks.xml | مختلط | XML theme/res | 7 | 0 | 0 |
| app/src/main/res/values/mtui_res.xml | مختلط | XML theme/res | 7 | 0 | 0 |
| clint/src/main/res/drawable/ic_notification_24.xml | ثابت | — | 7 | 0 | 0 |
| clint/src/main/res/drawable/theme_swatch_system.xml | ثابت | — | 7 | 0 | 0 |
| meetube/SharedModules/sharedutils/src/main/res/values/colors.xml | تعريف ألوان | — | 7 | 0 | 0 |
| nvplayer/src/main/java/com/devson/nvplayerlite/ui/screens/VideoScreen.kt | مختلط | MaterialTheme | 7 | 7 | 5 |
| app/src/main/java/com/tttt/subtitler/Glass.kt | مختلط | Themes (المركزي)، MtSkin/YtSkin، Glass | 6 | 5 | 8 |
| app/src/main/java/com/tttt/subtitler/TaskRing.kt | مختلط | Glass | 6 | 0 | 0 |
| app/src/main/java/com/tttt/subtitler/TvModeFab.kt | مختلط | Glass | 6 | 23 | 3 |
| app/src/main/java/com/tttt/subtitler/TvScrub.kt | ثابت | — | 6 | 3 | 0 |
| app/src/main/java/com/tttt/subtitler/UpdNeo.kt | مختلط | Themes (المركزي)، Glass | 6 | 2 | 12 |
| app/src/main/java/com/tttt/subtitler/WeeklyCard.kt | ثابت | — | 6 | 0 | 0 |
| app/src/main/res/drawable/ic_remote_fg.xml | ثابت | — | 6 | 0 | 0 |
| app/src/main/res/drawable/jb_br_settings.xml | ثابت | — | 6 | 0 | 0 |
| app/src/main/res/drawable/joy_ring_loader.xml | مختلط | XML theme/res | 6 | 0 | 0 |
| clint/src/main/java/com/jhaiian/clint/setup/SetupPages.kt | مختلط | MaterialTheme | 6 | 0 | 27 |
| skipii/src/main/java/com/decio/skipii/Channel.kt | مختلط | MaterialTheme | 6 | 0 | 9 |
| skipii/src/main/java/com/decio/skipii/PlayerUi.kt | مختلط | MaterialTheme | 6 | 0 | 18 |
| app/src/main/java/com/tttt/subtitler/FtPicker.kt | مختلط | Themes (المركزي)، XML theme/res | 5 | 8 | 0 |
| app/src/main/java/com/tttt/subtitler/FtUi.kt | مختلط | Themes (المركزي)، Glass، XML theme/res | 5 | 33 | 3 |
| app/src/main/java/com/tttt/subtitler/JoyboyBrowserBar.kt | مختلط | Themes (المركزي)، Glass | 5 | 2 | 0 |
| app/src/main/java/com/tttt/subtitler/NetStatsUiClassic.kt | مختلط | Themes (المركزي)، Glass | 5 | 11 | 7 |
| app/src/main/java/com/tttt/subtitler/OrbPlayer.kt | مختلط | Themes (المركزي) | 5 | 0 | 6 |
| app/src/main/java/com/tttt/subtitler/SongCatch.kt | مختلط | Themes (المركزي)، Glass | 5 | 4 | 0 |
| app/src/main/res/values-night/mt_res_v1074.xml | ثابت | — | 5 | 0 | 0 |
| app/src/main/res/values-night/mtui_res.xml | مختلط | XML theme/res | 5 | 0 | 0 |
| clint/src/main/java/com/jhaiian/clint/shortcuts/ShortcutIconRenderer.kt | ثابت | — | 5 | 0 | 0 |
| nvplayer/src/main/java/com/devson/nvplayerlite/ui/components/sheets/SubtitleSettingsSideSheet.kt | مختلط | MaterialTheme | 5 | 0 | 9 |
| nvplayer/src/main/java/com/devson/nvplayerlite/ui/screens/videolist/components/list/VideoThumbnail.kt | مختلط | MaterialTheme | 5 | 0 | 5 |
| skipii/src/main/java/com/decio/skipii/Tabletop.kt | مختلط | MaterialTheme | 5 | 0 | 2 |
| app/src/main/java/com/tttt/subtitler/FtViews.kt | مختلط | Themes (المركزي) | 4 | 0 | 9 |
| app/src/main/java/com/tttt/subtitler/TrWizard.kt | مختلط | Themes (المركزي)، Glass | 4 | 4 | 0 |
| app/src/main/java/com/tttt/subtitler/TvTiles.kt | ثابت | — | 4 | 0 | 0 |
| app/src/main/java/com/tttt/subtitler/TvTokens.kt | مختلط | Themes (المركزي) | 4 | 0 | 0 |
| app/src/main/java/com/tttt/subtitler/TvUpNext.kt | ثابت | — | 4 | 0 | 0 |
| app/src/main/res/drawable/jb_br_reorder.xml | ثابت | — | 4 | 0 | 0 |
| app/src/main/res/drawable/jb_yt_subs.xml | ثابت | — | 4 | 0 | 0 |
| clint/src/main/java/com/jhaiian/clint/browser/PageSkeleton.kt | ثابت | — | 4 | 0 | 0 |
| clint/src/main/java/com/jhaiian/clint/userscripts/JsCodeEditor.kt | ثابت | — | 4 | 0 | 3 |
| clint/src/main/res/drawable/theme_swatch_light.xml | ثابت | — | 4 | 0 | 0 |
| nvplayer/src/main/java/com/devson/nvplayerlite/ui/components/CustomSeekbar.kt | مختلط | MaterialTheme | 4 | 0 | 11 |
| nvplayer/src/main/java/com/devson/nvplayerlite/ui/components/DecoderSelectorDialog.kt | مختلط | MaterialTheme | 4 | 2 | 0 |
| skipii/src/main/java/com/decio/skipii/FullscreenSliders.kt | ثابت | — | 4 | 0 | 4 |
| skipii/src/main/java/com/decio/skipii/NavBar.kt | مختلط | MaterialTheme | 4 | 0 | 22 |
| skipii/src/main/java/com/decio/skipii/PlayerBar.kt | مختلط | MaterialTheme | 4 | 0 | 9 |
| skipii/src/main/java/com/decio/skipii/Screens.kt | مختلط | MaterialTheme | 4 | 0 | 4 |
| skipii/src/main/java/com/decio/skipii/SpeedPanel.kt | مختلط | MaterialTheme | 4 | 0 | 16 |
| app/src/main/java/com/tttt/subtitler/IosKit.kt | مختلط | Themes (المركزي)، Glass، XML theme/res | 3 | 0 | 0 |
| app/src/main/java/com/tttt/subtitler/JbUi.kt | مختلط | Themes (المركزي) | 3 | 0 | 1 |
| app/src/main/java/com/tttt/subtitler/MobileDataGuard.kt | مختلط | Themes (المركزي) | 3 | 2 | 5 |
| app/src/main/java/com/tttt/subtitler/PipSubBar.kt | ثابت | — | 3 | 0 | 0 |
| app/src/main/java/com/tttt/subtitler/SeekFilmstrip.kt | ثابت | — | 3 | 0 | 0 |
| app/src/main/java/com/tttt/subtitler/Spinner.kt | ثابت | — | 3 | 0 | 6 |
| app/src/main/java/com/tttt/subtitler/SubtitleView.kt | ثابت | — | 3 | 0 | 4 |
| app/src/main/java/com/tttt/subtitler/TrLaneUi.kt | مختلط | Themes (المركزي) | 3 | 8 | 0 |
| app/src/main/java/com/tttt/subtitler/TrLibUi.kt | مختلط | Themes (المركزي)، Glass | 3 | 27 | 3 |
| app/src/main/java/com/tttt/subtitler/TvMiniCard.kt | مختلط | Themes (المركزي)، Glass | 3 | 1 | 13 |
| app/src/main/java/com/tttt/subtitler/TvSkinHub.kt | مختلط | TvSkins، Glass | 3 | 2 | 6 |
| app/src/main/java/com/tttt/subtitler/TypeServer.kt | ثابت | — | 3 | 0 | 0 |
| app/src/main/java/com/tttt/subtitler/UniSearch.kt | مختلط | Themes (المركزي)، Glass | 3 | 3 | 0 |
| app/src/main/java/com/tttt/subtitler/YtFallback.kt | مختلط | Themes (المركزي) | 3 | 0 | 0 |
| app/src/main/java/com/tttt/subtitler/mtui/GlassSwitch.java | ثابت | — | 3 | 0 | 10 |
| app/src/main/res/drawable/jb_br_desktop.xml | ثابت | — | 3 | 0 | 0 |
| app/src/main/res/drawable/jb_br_incog.xml | ثابت | — | 3 | 0 | 0 |
| app/src/main/res/drawable/jb_br_panic.xml | ثابت | — | 3 | 0 | 0 |
| app/src/main/res/drawable/widget_bg_live.xml | ثابت | — | 3 | 0 | 0 |
| app/src/main/res/drawable/widget_bg_music.xml | ثابت | — | 3 | 0 | 0 |
| app/src/main/res/drawable/widget_bg_on.xml | ثابت | — | 3 | 0 | 0 |
| app/src/main/res/drawable/widget_bg_prayer.xml | ثابت | — | 3 | 0 | 0 |
| app/src/main/res/drawable/widget_bg_song.xml | ثابت | — | 3 | 0 | 0 |
| app/src/main/res/drawable/widget_bg_tasks.xml | ثابت | — | 3 | 0 | 0 |
| app/src/main/res/layout/widget_prayer_card.xml | ثابت | — | 3 | 0 | 0 |
| app/src/main/res/values/skipii_theme.xml | مختلط | XML theme/res | 3 | 0 | 0 |
| clint/src/main/java/com/jhaiian/clint/app/JoyHost.kt | ثابت | — | 3 | 0 | 0 |
| clint/src/main/java/com/jhaiian/clint/customtheme/CustomThemePreview.kt | ثابت | — | 3 | 0 | 0 |
| clint/src/main/java/com/jhaiian/clint/downloads/DownloadLibraryTile.kt | مختلط | MaterialTheme | 3 | 0 | 0 |
| clint/src/main/java/com/jhaiian/clint/mediacapture/VideoPreviewActivity.kt | ثابت | — | 3 | 0 | 0 |
| clint/src/main/java/com/jhaiian/clint/userscripts/UserScriptEngine.kt | ثابت | — | 3 | 0 | 0 |
| clint/src/main/res/drawable/theme_swatch_dark.xml | ثابت | — | 3 | 0 | 0 |
| nvplayer/src/main/java/com/devson/nvplayerlite/NvTr.kt | ثابت | — | 3 | 0 | 0 |
| skipii/src/main/res/drawable/ic_launcher_foreground.xml | ثابت | — | 3 | 0 | 0 |
| skipii/src/main/res/values/colors.xml | تعريف ألوان | — | 3 | 0 | 0 |
| app/src/main/java/com/tttt/subtitler/Changelog.kt | مختلط | Themes (المركزي) | 2 | 1 | 0 |
| app/src/main/java/com/tttt/subtitler/DubTts.kt | ثابت | — | 2 | 0 | 0 |
| app/src/main/java/com/tttt/subtitler/EngGemKeyBrowser.kt | مختلط | Themes (المركزي) | 2 | 2 | 0 |
| app/src/main/java/com/tttt/subtitler/EngGemKeyDialog.kt | مختلط | Themes (المركزي) | 2 | 7 | 0 |
| app/src/main/java/com/tttt/subtitler/GlassNavPainter.kt | ثابت | — | 2 | 0 | 0 |
| app/src/main/java/com/tttt/subtitler/KemeTone.kt | ثابت | — | 2 | 0 | 0 |
| app/src/main/java/com/tttt/subtitler/KeyStatus.kt | مختلط | Themes (المركزي) | 2 | 3 | 0 |
| app/src/main/java/com/tttt/subtitler/LangPicker.kt | مختلط | Themes (المركزي)، Glass | 2 | 1 | 0 |
| app/src/main/java/com/tttt/subtitler/LiveCaption.kt | ثابت | — | 2 | 2 | 0 |
| app/src/main/java/com/tttt/subtitler/Main.kt | مختلط | Themes (المركزي)، MtSkin/YtSkin، Glass | 2 | 44 | 0 |
| app/src/main/java/com/tttt/subtitler/MediaSwitch.kt | مختلط | Themes (المركزي) | 2 | 0 | 0 |
| app/src/main/java/com/tttt/subtitler/NeoLinkBubble.kt | مختلط | Themes (المركزي) | 2 | 0 | 7 |
| app/src/main/java/com/tttt/subtitler/PlayerRail.kt | ثابت | — | 2 | 0 | 0 |
| app/src/main/java/com/tttt/subtitler/QrCode.kt | ثابت | — | 2 | 0 | 0 |
| app/src/main/java/com/tttt/subtitler/Settings.kt | مختلط | Themes (المركزي)، Glass | 2 | 7 | 2 |
| app/src/main/java/com/tttt/subtitler/Skeleton.kt | ثابت | — | 2 | 0 | 0 |
| app/src/main/java/com/tttt/subtitler/SplashArt.kt | ثابت | — | 2 | 0 | 3 |
| app/src/main/java/com/tttt/subtitler/TvFiles.kt | مختلط | Themes (المركزي)، XML theme/res | 2 | 7 | 0 |
| app/src/main/java/com/tttt/subtitler/TvPresets.kt | مختلط | Themes (المركزي)، TvSkins | 2 | 16 | 0 |
| app/src/main/java/com/tttt/subtitler/TvSkinGlass.kt | مختلط | Themes (المركزي)، TvSkins، Glass | 2 | 3 | 8 |
| app/src/main/java/com/tttt/subtitler/mtui/GlassDrawable.java | مختلط | Glass، XML theme/res | 2 | 0 | 0 |
| app/src/main/java/com/tttt/subtitler/mtui/GlassView.java | مختلط | Glass | 2 | 0 | 0 |
| app/src/main/res/drawable-land-television/splash_joy_start.xml | ثابت | — | 2 | 0 | 0 |
| app/src/main/res/drawable-land/splash_joy_start.xml | ثابت | — | 2 | 0 | 0 |
| app/src/main/res/drawable-television/splash_joy_start.xml | ثابت | — | 2 | 0 | 0 |
| app/src/main/res/drawable/ic_rc_play_pause.xml | ثابت | — | 2 | 0 | 0 |
| app/src/main/res/drawable/ic_rc_power.xml | ثابت | — | 2 | 0 | 0 |
| app/src/main/res/drawable/ic_rc_vol_down.xml | ثابت | — | 2 | 0 | 0 |
| app/src/main/res/drawable/ic_rc_vol_up.xml | ثابت | — | 2 | 0 | 0 |
| app/src/main/res/drawable/jb_br_adblock.xml | ثابت | — | 2 | 0 | 0 |
| app/src/main/res/drawable/jb_br_capture.xml | ثابت | — | 2 | 0 | 0 |
| app/src/main/res/drawable/jb_br_exit.xml | ثابت | — | 2 | 0 | 0 |
| app/src/main/res/drawable/jb_br_find.xml | ثابت | — | 2 | 0 | 0 |
| app/src/main/res/drawable/jb_br_newtab.xml | ثابت | — | 2 | 0 | 0 |
| app/src/main/res/drawable/jb_br_popup.xml | ثابت | — | 2 | 0 | 0 |
| app/src/main/res/drawable/jb_br_reload.xml | ثابت | — | 2 | 0 | 0 |
| app/src/main/res/drawable/jb_br_tv.xml | ثابت | — | 2 | 0 | 0 |
| app/src/main/res/drawable/jb_yt_me.xml | ثابت | — | 2 | 0 | 0 |
| app/src/main/res/drawable/jb_yt_shorts.xml | ثابت | — | 2 | 0 | 0 |
| app/src/main/res/drawable/splash_joy_start.xml | ثابت | — | 2 | 0 | 0 |
| app/src/main/res/drawable/widget_age_bg.xml | ثابت | — | 2 | 0 | 0 |
| app/src/main/res/drawable/widget_bg.xml | ثابت | — | 2 | 0 | 0 |
| app/src/main/res/layout/widget_live.xml | ثابت | — | 2 | 0 | 0 |
| app/src/main/res/layout/widget_song.xml | ثابت | — | 2 | 0 | 0 |
| app/src/main/res/values/colors_launcher.xml | تعريف ألوان | — | 2 | 0 | 0 |
| clint/src/main/assets/JavaScript/video_takeover.js | مختلط | XML theme/res | 2 | 0 | 0 |
| clint/src/main/java/com/jhaiian/clint/browser/ShortcutSplash.kt | ثابت | — | 2 | 0 | 4 |
| clint/src/main/java/com/jhaiian/clint/downloads/DownloadItemSheet.kt | ثابت | — | 2 | 6 | 0 |
| clint/src/main/java/com/jhaiian/clint/downloads/DownloadVisuals.kt | ثابت | — | 2 | 0 | 3 |
| clint/src/main/java/com/jhaiian/clint/grabber/GrabberLibrary.kt | ثابت | — | 2 | 0 | 0 |
| clint/src/main/java/com/jhaiian/clint/settings/shortcutmanager/ShortcutIconEditorDialog.kt | ثابت | — | 2 | 0 | 0 |
| clint/src/main/java/com/jhaiian/clint/shortcuts/WebAppManifest.kt | ثابت | — | 2 | 0 | 0 |
| clint/src/main/java/com/jhaiian/clint/tabs/TabStrip.kt | ثابت | — | 2 | 2 | 0 |
| clint/src/main/res/drawable/ic_shortcut_incognito.xml | ثابت | — | 2 | 0 | 0 |
| clint/src/main/res/drawable/ic_shortcut_new_tab.xml | ثابت | — | 2 | 0 | 0 |
| desktop/src/main/kotlin/com/tttt/joyboy/desk/Main.kt | ثابت | — | 2 | 0 | 0 |
| nvplayer/src/main/java/com/devson/nvplayerlite/ui/components/sheets/PlayerSettingsSideSheet.kt | مختلط | MaterialTheme | 2 | 1 | 9 |
| skipii/src/main/java/com/decio/skipii/Comments.kt | مختلط | MaterialTheme | 2 | 2 | 5 |
| app/src/main/java/com/tttt/subtitler/AllRail.kt | مختلط | Themes (المركزي)، MtSkin/YtSkin | 1 | 3 | 0 |
| app/src/main/java/com/tttt/subtitler/Anim.kt | ثابت | — | 1 | 0 | 2 |
| app/src/main/java/com/tttt/subtitler/AppWall.kt | مختلط | Themes (المركزي) | 1 | 2 | 1 |
| app/src/main/java/com/tttt/subtitler/DragTrash.kt | مختلط | Glass | 1 | 0 | 2 |
| app/src/main/java/com/tttt/subtitler/DubGender.kt | ثابت | — | 1 | 0 | 0 |
| app/src/main/java/com/tttt/subtitler/DubMorph.kt | ثابت | — | 1 | 0 | 0 |
| app/src/main/java/com/tttt/subtitler/DubOffline.kt | ثابت | — | 1 | 0 | 0 |
| app/src/main/java/com/tttt/subtitler/DubVoices.kt | ثابت | — | 1 | 0 | 0 |
| app/src/main/java/com/tttt/subtitler/EndOverlay.kt | مختلط | Themes (المركزي)، Glass | 1 | 1 | 0 |
| app/src/main/java/com/tttt/subtitler/EngArasr.kt | ثابت | — | 1 | 0 | 0 |
| app/src/main/java/com/tttt/subtitler/EngFrameText.kt | مختلط | Themes (المركزي) | 1 | 1 | 0 |
| app/src/main/java/com/tttt/subtitler/EngGemSettings.kt | مختلط | Themes (المركزي) | 1 | 9 | 0 |
| app/src/main/java/com/tttt/subtitler/EngGroqPlug.kt | مختلط | Themes (المركزي) | 1 | 0 | 0 |
| app/src/main/java/com/tttt/subtitler/EngGtransPlug.kt | مختلط | Themes (المركزي) | 1 | 0 | 0 |
| app/src/main/java/com/tttt/subtitler/EngSenseVoice.kt | ثابت | — | 1 | 0 | 0 |
| app/src/main/java/com/tttt/subtitler/EngSysAsr.kt | ثابت | — | 1 | 10 | 0 |
| app/src/main/java/com/tttt/subtitler/EngTelegram.kt | ثابت | — | 1 | 0 | 0 |
| app/src/main/java/com/tttt/subtitler/EngineApi.kt | ثابت | — | 1 | 0 | 0 |
| app/src/main/java/com/tttt/subtitler/EqView.kt | مختلط | Themes (المركزي) | 1 | 0 | 0 |
| app/src/main/java/com/tttt/subtitler/FileManager.kt | مختلط | Themes (المركزي)، Glass | 1 | 13 | 0 |
| app/src/main/java/com/tttt/subtitler/HistRails.kt | مختلط | Themes (المركزي)، MtSkin/YtSkin | 1 | 4 | 2 |
| app/src/main/java/com/tttt/subtitler/Icons.kt | ثابت | — | 1 | 0 | 0 |
| app/src/main/java/com/tttt/subtitler/InPlaceDl.kt | مختلط | Themes (المركزي) | 1 | 0 | 0 |
| app/src/main/java/com/tttt/subtitler/LaneKeys.kt | مختلط | Themes (المركزي) | 1 | 0 | 0 |
| app/src/main/java/com/tttt/subtitler/LogArchiveUi.kt | مختلط | Themes (المركزي) | 1 | 10 | 0 |
| app/src/main/java/com/tttt/subtitler/MlKitTr.kt | ثابت | — | 1 | 0 | 0 |
| app/src/main/java/com/tttt/subtitler/MtSkin.kt | مختلط | Themes (المركزي)، Glass | 1 | 0 | 0 |
| app/src/main/java/com/tttt/subtitler/NavPop.kt | مختلط | Themes (المركزي)، Glass | 1 | 0 | 0 |
| app/src/main/java/com/tttt/subtitler/ResumeAsk.kt | مختلط | Themes (المركزي) | 1 | 0 | 0 |
| app/src/main/java/com/tttt/subtitler/StatsUi.kt | مختلط | Themes (المركزي) | 1 | 3 | 0 |
| app/src/main/java/com/tttt/subtitler/StatusStrip.kt | مختلط | MeeRes، Glass | 1 | 1 | 4 |
| app/src/main/java/com/tttt/subtitler/TvBright.kt | ثابت | — | 1 | 0 | 0 |
| app/src/main/java/com/tttt/subtitler/TvFocus.kt | مختلط | Glass | 1 | 3 | 7 |
| app/src/main/java/com/tttt/subtitler/TvHomeStorage.kt | مختلط | Themes (المركزي)، TvSkins | 1 | 8 | 1 |
| app/src/main/java/com/tttt/subtitler/TvMiniBar.kt | ثابت | — | 1 | 1 | 0 |
| app/src/main/java/com/tttt/subtitler/TvPointer.kt | ثابت | — | 1 | 0 | 0 |
| app/src/main/java/com/tttt/subtitler/TvUpdate.kt | مختلط | Themes (المركزي)، Glass، XML theme/res | 1 | 9 | 0 |
| app/src/main/java/com/tttt/subtitler/UpdPage.kt | مختلط | Themes (المركزي)، Glass | 1 | 0 | 0 |
| app/src/main/java/com/tttt/subtitler/VideoPicker.kt | مختلط | Themes (المركزي)، Glass | 1 | 1 | 0 |
| app/src/main/java/com/tttt/subtitler/YtNext.kt | مختلط | Themes (المركزي) | 1 | 1 | 0 |
| app/src/main/java/com/tttt/subtitler/mtui/GlassSlider.java | مختلط | XML theme/res | 1 | 0 | 4 |
| app/src/main/res/drawable/ic_stat_sub.xml | ثابت | — | 1 | 0 | 0 |
| app/src/main/res/drawable/jb_br_back.xml | ثابت | — | 1 | 0 | 0 |
| app/src/main/res/drawable/jb_br_forward.xml | ثابت | — | 1 | 0 | 0 |
| app/src/main/res/drawable/jb_yt_home.xml | ثابت | — | 1 | 0 | 0 |
| app/src/main/res/drawable/joy_spin_vec.xml | ثابت | — | 1 | 0 | 0 |
| app/src/main/res/drawable/meetube_switch_thumb.xml | ثابت | — | 1 | 0 | 0 |
| app/src/main/res/drawable/splash_empty.xml | ثابت | — | 1 | 0 | 0 |
| app/src/main/res/drawable/splash_play_still.xml | ثابت | — | 1 | 0 | 0 |
| app/src/main/res/values-night/colors_splash.xml | تعريف ألوان | — | 1 | 0 | 0 |
| app/src/main/res/values-v27/mt_res_v1074.xml | ثابت | — | 1 | 0 | 0 |
| app/src/main/res/values/colors_joy.xml | تعريف ألوان | — | 1 | 0 | 0 |
| app/src/main/res/values/colors_splash.xml | تعريف ألوان | — | 1 | 0 | 0 |
| app/src/main/res/values/themes_splash.xml | تعريف ألوان | — | 1 | 0 | 0 |
| clint/src/main/assets/JavaScript/color_picker.js | ثابت | — | 1 | 0 | 0 |
| clint/src/main/assets/JavaScript/dark_mode.js | ثابت | — | 1 | 0 | 0 |
| clint/src/main/java/com/jhaiian/clint/browser/MainScreen.kt | ثابت | — | 1 | 2 | 21 |
| clint/src/main/java/com/jhaiian/clint/browser/PanicCover.kt | ثابت | — | 1 | 0 | 0 |
| clint/src/main/java/com/jhaiian/clint/browser/dialogs/ColorPickerDialog.kt | تعريف ألوان | — | 1 | 0 | 0 |
| clint/src/main/java/com/jhaiian/clint/browser/menu/CookieIcon.kt | ثابت | — | 1 | 0 | 0 |
| clint/src/main/java/com/jhaiian/clint/browser/sheets/ContentPreviewSheet.kt | ثابت | — | 1 | 2 | 0 |
| clint/src/main/java/com/jhaiian/clint/browser/video/CanvasSeekBar.kt | ثابت | — | 1 | 0 | 1 |
| clint/src/main/java/com/jhaiian/clint/browser/webview/WebAccessibility.kt | ثابت | — | 1 | 0 | 0 |
| clint/src/main/java/com/jhaiian/clint/customtab/CustomTabActivity.kt | ثابت | — | 1 | 8 | 0 |
| clint/src/main/java/com/jhaiian/clint/customtheme/CustomThemeModels.kt | ثابت | — | 1 | 0 | 0 |
| clint/src/main/java/com/jhaiian/clint/downloads/DownloadThumbnails.kt | ثابت | — | 1 | 0 | 0 |
| clint/src/main/java/com/jhaiian/clint/grabber/GrabberSvg.kt | ثابت | — | 1 | 0 | 0 |
| clint/src/main/java/com/jhaiian/clint/profiles/ProfilesScreen.kt | ثابت | — | 1 | 2 | 0 |
| clint/src/main/java/com/jhaiian/clint/settings/browser/HomepageSettingsScreen.kt | ثابت | — | 1 | 1 | 0 |
| clint/src/main/java/com/jhaiian/clint/settings/common/SettingsListComponents.kt | ثابت | — | 1 | 0 | 1 |
| clint/src/main/java/com/jhaiian/clint/settings/menucustomization/MenuCustomizationScreen.kt | ثابت | — | 1 | 4 | 7 |
| clint/src/main/java/com/jhaiian/clint/setup/SetupPreviewHeroes.kt | مختلط | MaterialTheme | 1 | 0 | 11 |
| clint/src/main/java/com/jhaiian/clint/ui/ClintColorPicker.kt | ثابت | — | 1 | 0 | 0 |
| clint/src/main/res/drawable/ic_lucky.xml | ثابت | — | 1 | 0 | 0 |
| clint/src/main/res/drawable/ic_widget_add.xml | ثابت | — | 1 | 0 | 0 |
| clint/src/main/res/drawable/ic_widget_bookmark.xml | ثابت | — | 1 | 0 | 0 |
| clint/src/main/res/drawable/ic_widget_download.xml | ثابت | — | 1 | 0 | 0 |
| clint/src/main/res/drawable/ic_widget_folder.xml | ثابت | — | 1 | 0 | 0 |
| clint/src/main/res/drawable/ic_widget_history.xml | ثابت | — | 1 | 0 | 0 |
| clint/src/main/res/drawable/ic_widget_incognito.xml | ثابت | — | 1 | 0 | 0 |
| clint/src/main/res/drawable/ic_widget_mic.xml | ثابت | — | 1 | 0 | 0 |
| clint/src/main/res/drawable/ic_widget_pause.xml | ثابت | — | 1 | 0 | 0 |
| clint/src/main/res/drawable/ic_widget_play.xml | ثابت | — | 1 | 0 | 0 |
| clint/src/main/res/drawable/ic_widget_search.xml | ثابت | — | 1 | 0 | 0 |
| meetube/MediaServiceCore/youtubeapi/src/main/java/com/liskovsoft/youtubeapi/comments/gen/CommentsItems.kt | ثابت | — | 1 | 0 | 0 |
| nvplayer/src/main/java/com/devson/nvplayerlite/NvLiteActivity.kt | مختلط | MaterialTheme | 1 | 0 | 0 |
| nvplayer/src/main/java/com/devson/nvplayerlite/ui/components/SideSheet.kt | مختلط | MaterialTheme | 1 | 0 | 3 |
| nvplayer/src/main/java/com/devson/nvplayerlite/ui/components/sheets/AudioSettingsSideSheet.kt | مختلط | MaterialTheme | 1 | 0 | 7 |
| nvplayer/src/main/java/com/devson/nvplayerlite/ui/components/sheets/ChaptersSideSheet.kt | مختلط | MaterialTheme | 1 | 0 | 6 |
| nvplayer/src/main/java/com/devson/nvplayerlite/ui/components/sheets/DecoderSideSheet.kt | مختلط | MaterialTheme | 1 | 0 | 6 |
| skipii/src/main/java/com/decio/skipii/MainActivity.kt | مختلط | MaterialTheme | 1 | 0 | 29 |
| skipii/src/main/java/com/decio/skipii/Settings.kt | مختلط | MaterialTheme | 1 | 0 | 23 |
| skipii/src/main/res/drawable/ic_launcher_monochrome.xml | ثابت | — | 1 | 0 | 0 |
| skipii/src/main/res/drawable/ic_stat_skipii.xml | ثابت | — | 1 | 0 | 0 |
| app/src/main/java/com/tttt/subtitler/AssSub.kt | من غير ألوان | — | 0 | 1 | 0 |
| app/src/main/java/com/tttt/subtitler/AudioBridge.kt | من غير ألوان | — | 0 | 4 | 0 |
| app/src/main/java/com/tttt/subtitler/Backup.kt | من غير ألوان | — | 0 | 1 | 0 |
| app/src/main/java/com/tttt/subtitler/BatchExport.kt | من غير ألوان | — | 0 | 5 | 0 |
| app/src/main/java/com/tttt/subtitler/BrSet.kt | رموز ثيم | Themes (المركزي) | 0 | 3 | 0 |
| app/src/main/java/com/tttt/subtitler/BrowserStore.kt | من غير ألوان | — | 0 | 1 | 0 |
| app/src/main/java/com/tttt/subtitler/CheckLog.kt | من غير ألوان | — | 0 | 8 | 0 |
| app/src/main/java/com/tttt/subtitler/ClipHistory.kt | رموز ثيم | Themes (المركزي) | 0 | 8 | 0 |
| app/src/main/java/com/tttt/subtitler/CoSurf.kt | من غير ألوان | — | 0 | 1 | 0 |
| app/src/main/java/com/tttt/subtitler/CrashLog.kt | رموز ثيم | Themes (المركزي) | 0 | 3 | 0 |
| app/src/main/java/com/tttt/subtitler/DataCapsule.kt | من غير ألوان | — | 0 | 0 | 3 |
| app/src/main/java/com/tttt/subtitler/DlQuality.kt | رموز ثيم | Themes (المركزي)، Glass | 0 | 2 | 0 |
| app/src/main/java/com/tttt/subtitler/DownloadsInside.kt | رموز ثيم | Themes (المركزي) | 0 | 0 | 1 |
| app/src/main/java/com/tttt/subtitler/Dubber.kt | من غير ألوان | — | 0 | 11 | 0 |
| app/src/main/java/com/tttt/subtitler/FtPeers.kt | من غير ألوان | — | 0 | 1 | 0 |
| app/src/main/java/com/tttt/subtitler/FtXfer.kt | من غير ألوان | — | 0 | 1 | 0 |
| app/src/main/java/com/tttt/subtitler/GhAudio.kt | من غير ألوان | — | 0 | 5 | 0 |
| app/src/main/java/com/tttt/subtitler/GhCi.kt | من غير ألوان | — | 0 | 4 | 0 |
| app/src/main/java/com/tttt/subtitler/GlassRail.kt | رموز ثيم | Themes (المركزي)، Glass | 0 | 0 | 0 |
| app/src/main/java/com/tttt/subtitler/HistActivity.kt | رموز ثيم | Themes (المركزي) | 0 | 0 | 0 |
| app/src/main/java/com/tttt/subtitler/HotspotLink.kt | من غير ألوان | — | 0 | 2 | 0 |
| app/src/main/java/com/tttt/subtitler/I18n.kt | من غير ألوان | — | 0 | 1 | 0 |
| app/src/main/java/com/tttt/subtitler/IconPackUi.kt | من غير ألوان | — | 0 | 13 | 0 |
| app/src/main/java/com/tttt/subtitler/JbSheet.kt | رموز ثيم | Themes (المركزي) | 0 | 1 | 2 |
| app/src/main/java/com/tttt/subtitler/JoyApp.kt | رموز ثيم | Themes (المركزي)، MtSkin/YtSkin | 0 | 2 | 0 |
| app/src/main/java/com/tttt/subtitler/JoyFx.kt | من غير ألوان | — | 0 | 0 | 8 |
| app/src/main/java/com/tttt/subtitler/LinkPhone.kt | من غير ألوان | — | 0 | 4 | 0 |
| app/src/main/java/com/tttt/subtitler/LinkWatch.kt | من غير ألوان | — | 0 | 1 | 0 |
| app/src/main/java/com/tttt/subtitler/Links.kt | رموز ثيم | Themes (المركزي) | 0 | 6 | 0 |
| app/src/main/java/com/tttt/subtitler/Lock.kt | رموز ثيم | Themes (المركزي) | 0 | 2 | 1 |
| app/src/main/java/com/tttt/subtitler/LockCore.kt | من غير ألوان | — | 0 | 0 | 1 |
| app/src/main/java/com/tttt/subtitler/Lyrics.kt | من غير ألوان | — | 0 | 0 | 0 |
| app/src/main/java/com/tttt/subtitler/MainBackup.kt | رموز ثيم | Themes (المركزي) | 0 | 22 | 0 |
| app/src/main/java/com/tttt/subtitler/MediaOps.kt | رموز ثيم | Themes (المركزي) | 0 | 9 | 0 |
| app/src/main/java/com/tttt/subtitler/MenuFx.kt | رموز ثيم | Themes (المركزي)، Glass | 0 | 4 | 0 |
| app/src/main/java/com/tttt/subtitler/Motion.kt | رموز ثيم | Glass | 0 | 0 | 32 |
| app/src/main/java/com/tttt/subtitler/Mp3.kt | من غير ألوان | — | 0 | 2 | 0 |
| app/src/main/java/com/tttt/subtitler/MtFeed.kt | رموز ثيم | Themes (المركزي) | 0 | 1 | 0 |
| app/src/main/java/com/tttt/subtitler/MtGlassView.kt | رموز ثيم | Themes (المركزي)، MtSkin/YtSkin، Glass | 0 | 0 | 0 |
| app/src/main/java/com/tttt/subtitler/MtHeader.kt | رموز ثيم | Themes (المركزي)، MeeRes، Glass | 0 | 0 | 0 |
| app/src/main/java/com/tttt/subtitler/MtPlayerLook.kt | رموز ثيم | Themes (المركزي)، Glass | 0 | 0 | 0 |
| app/src/main/java/com/tttt/subtitler/MtSmooth.kt | من غير ألوان | — | 0 | 1 | 0 |
| app/src/main/java/com/tttt/subtitler/MtYt.kt | من غير ألوان | — | 0 | 2 | 0 |
| app/src/main/java/com/tttt/subtitler/MusicService.kt | من غير ألوان | — | 0 | 1 | 0 |
| app/src/main/java/com/tttt/subtitler/MusicWidget.kt | رموز ثيم | Themes (المركزي) | 0 | 0 | 0 |
| app/src/main/java/com/tttt/subtitler/MySetups.kt | رموز ثيم | Themes (المركزي) | 0 | 4 | 0 |
| app/src/main/java/com/tttt/subtitler/NativeLibs.kt | من غير ألوان | — | 0 | 4 | 0 |
| app/src/main/java/com/tttt/subtitler/NavCustom.kt | رموز ثيم | Themes (المركزي) | 0 | 1 | 0 |
| app/src/main/java/com/tttt/subtitler/NavSnap.kt | رموز ثيم | Glass | 0 | 0 | 3 |
| app/src/main/java/com/tttt/subtitler/NeoMenu.kt | رموز ثيم | Themes (المركزي)، Glass | 0 | 0 | 0 |
| app/src/main/java/com/tttt/subtitler/NeoPlayer.kt | رموز ثيم | Themes (المركزي)، Glass | 0 | 1 | 1 |
| app/src/main/java/com/tttt/subtitler/NetLog.kt | رموز ثيم | Themes (المركزي) | 0 | 3 | 0 |
| app/src/main/java/com/tttt/subtitler/NetStatsUi.kt | رموز ثيم | Themes (المركزي)، Glass | 0 | 8 | 1 |
| app/src/main/java/com/tttt/subtitler/NvTrActions.kt | من غير ألوان | — | 0 | 7 | 0 |
| app/src/main/java/com/tttt/subtitler/Onboarding.kt | رموز ثيم | Themes (المركزي) | 0 | 12 | 0 |
| app/src/main/java/com/tttt/subtitler/PanicVault.kt | من غير ألوان | — | 0 | 1 | 0 |
| app/src/main/java/com/tttt/subtitler/PermAsk.kt | رموز ثيم | Themes (المركزي) | 0 | 1 | 0 |
| app/src/main/java/com/tttt/subtitler/PlayTarget.kt | رموز ثيم | Themes (المركزي)، Glass | 0 | 5 | 0 |
| app/src/main/java/com/tttt/subtitler/PlayerQuiz.kt | رموز ثيم | Themes (المركزي) | 0 | 4 | 0 |
| app/src/main/java/com/tttt/subtitler/PlayersUi.kt | رموز ثيم | Themes (المركزي) | 0 | 1 | 0 |
| app/src/main/java/com/tttt/subtitler/PlugKit.kt | رموز ثيم | Themes (المركزي) | 0 | 3 | 0 |
| app/src/main/java/com/tttt/subtitler/PlyNvLane.kt | رموز ثيم | Themes (المركزي) | 0 | 1 | 0 |
| app/src/main/java/com/tttt/subtitler/PlyNvPlug.kt | رموز ثيم | Themes (المركزي) | 0 | 0 | 0 |
| app/src/main/java/com/tttt/subtitler/PlyNvTr.kt | من غير ألوان | — | 0 | 7 | 0 |
| app/src/main/java/com/tttt/subtitler/Prewarm.kt | من غير ألوان | — | 0 | 0 | 0 |
| app/src/main/java/com/tttt/subtitler/PromptsUi.kt | رموز ثيم | Themes (المركزي)، Glass | 0 | 15 | 0 |
| app/src/main/java/com/tttt/subtitler/QueueUi.kt | رموز ثيم | Themes (المركزي) | 0 | 5 | 0 |
| app/src/main/java/com/tttt/subtitler/RemoteClient.kt | من غير ألوان | — | 0 | 5 | 0 |
| app/src/main/java/com/tttt/subtitler/SafeFolder.kt | من غير ألوان | — | 0 | 1 | 0 |
| app/src/main/java/com/tttt/subtitler/SafeFolderUi.kt | رموز ثيم | Themes (المركزي)، Glass | 0 | 8 | 0 |
| app/src/main/java/com/tttt/subtitler/SendToTv.kt | من غير ألوان | — | 0 | 4 | 0 |
| app/src/main/java/com/tttt/subtitler/Skin.kt | رموز ثيم | Glass | 0 | 0 | 0 |
| app/src/main/java/com/tttt/subtitler/Startup.kt | رموز ثيم | Themes (المركزي) | 0 | 0 | 0 |
| app/src/main/java/com/tttt/subtitler/StatsChart.kt | من غير ألوان | — | 0 | 0 | 0 |
| app/src/main/java/com/tttt/subtitler/SysAsr.kt | من غير ألوان | — | 0 | 7 | 0 |
| app/src/main/java/com/tttt/subtitler/Tasks.kt | من غير ألوان | — | 0 | 1 | 0 |
| app/src/main/java/com/tttt/subtitler/TasksFab.kt | رموز ثيم | Themes (المركزي) | 0 | 0 | 0 |
| app/src/main/java/com/tttt/subtitler/TasksUi.kt | رموز ثيم | Themes (المركزي)، XML theme/res | 0 | 1 | 0 |
| app/src/main/java/com/tttt/subtitler/ThemeEngine.kt | تعريف ألوان | Themes (المركزي) | 0 | 0 | 0 |
| app/src/main/java/com/tttt/subtitler/TrRing.kt | من غير ألوان | — | 0 | 0 | 0 |
| app/src/main/java/com/tttt/subtitler/Transfer.kt | من غير ألوان | — | 0 | 1 | 0 |
| app/src/main/java/com/tttt/subtitler/TvBlur.kt | من غير ألوان | — | 0 | 0 | 0 |
| app/src/main/java/com/tttt/subtitler/TvBrowserGate.kt | من غير ألوان | — | 0 | 2 | 0 |
| app/src/main/java/com/tttt/subtitler/TvCrash.kt | من غير ألوان | — | 0 | 2 | 0 |
| app/src/main/java/com/tttt/subtitler/TvDl.kt | من غير ألوان | — | 0 | 7 | 0 |
| app/src/main/java/com/tttt/subtitler/TvEdit.kt | من غير ألوان | — | 0 | 4 | 0 |
| app/src/main/java/com/tttt/subtitler/TvFolderCard.kt | من غير ألوان | — | 0 | 1 | 0 |
| app/src/main/java/com/tttt/subtitler/TvInput.kt | من غير ألوان | — | 0 | 3 | 0 |
| app/src/main/java/com/tttt/subtitler/TvKill.kt | من غير ألوان | — | 0 | 2 | 0 |
| app/src/main/java/com/tttt/subtitler/TvLink.kt | من غير ألوان | — | 0 | 2 | 0 |
| app/src/main/java/com/tttt/subtitler/TvLogPull.kt | من غير ألوان | — | 0 | 3 | 0 |
| app/src/main/java/com/tttt/subtitler/TvMiniPlay.kt | رموز ثيم | Themes (المركزي)، Glass | 0 | 1 | 0 |
| app/src/main/java/com/tttt/subtitler/TvPanic.kt | من غير ألوان | — | 0 | 1 | 0 |
| app/src/main/java/com/tttt/subtitler/TvSetup.kt | من غير ألوان | — | 0 | 4 | 0 |
| app/src/main/java/com/tttt/subtitler/TvSkinBrand.kt | من غير ألوان | — | 0 | 1 | 0 |
| app/src/main/java/com/tttt/subtitler/TvWifi.kt | رموز ثيم | Themes (المركزي) | 0 | 10 | 0 |
| app/src/main/java/com/tttt/subtitler/Upd.kt | رموز ثيم | Themes (المركزي)، XML theme/res | 0 | 11 | 0 |
| app/src/main/java/com/tttt/subtitler/UpdRing.kt | رموز ثيم | Themes (المركزي) | 0 | 0 | 0 |
| app/src/main/java/com/tttt/subtitler/UpdateSheet.kt | رموز ثيم | Themes (المركزي) | 0 | 1 | 0 |
| app/src/main/java/com/tttt/subtitler/VaultPin.kt | رموز ثيم | Themes (المركزي)، Glass | 0 | 3 | 0 |
| app/src/main/java/com/tttt/subtitler/VideoStallWatch.kt | من غير ألوان | — | 0 | 2 | 0 |
| app/src/main/java/com/tttt/subtitler/Xfer.kt | رموز ثيم | XML theme/res | 0 | 8 | 0 |
| app/src/main/java/com/tttt/subtitler/YoutubeUi.kt | من غير ألوان | — | 0 | 1 | 0 |
| app/src/main/java/com/tttt/subtitler/YtCodeLogin.kt | رموز ثيم | Themes (المركزي)، Glass | 0 | 4 | 0 |
| app/src/main/java/com/tttt/subtitler/YtTopBar.kt | رموز ثيم | MtSkin/YtSkin | 0 | 0 | 4 |
| app/src/main/java/com/tttt/subtitler/mtui/Motion.java | من غير ألوان | — | 0 | 0 | 6 |
| app/src/main/java/com/tttt/subtitler/mtui/NavLens.java | رموز ثيم | Glass | 0 | 0 | 6 |
| app/src/main/java/com/tttt/subtitler/mtui/PlayerTrace.java | رموز ثيم | XML theme/res | 0 | 2 | 1 |
| app/src/main/java/com/tttt/subtitler/mtui/SeekThumb.java | من غير ألوان | — | 0 | 2 | 0 |
| app/src/main/java/com/tttt/subtitler/mtui/SheetGlass.java | رموز ثيم | Glass، XML theme/res | 0 | 0 | 0 |
| app/src/main/res/drawable-land-television/splash_window_joy.xml | رموز ثيم | XML theme/res | 0 | 0 | 0 |
| app/src/main/res/drawable-land/splash_window_joy.xml | رموز ثيم | XML theme/res | 0 | 0 | 0 |
| app/src/main/res/drawable-television/splash_window_joy.xml | رموز ثيم | XML theme/res | 0 | 0 | 0 |
| app/src/main/res/drawable/meetube_switch_track.xml | رموز ثيم | XML theme/res | 0 | 0 | 0 |
| app/src/main/res/drawable/splash_window.xml | رموز ثيم | XML theme/res | 0 | 0 | 0 |
| app/src/main/res/drawable/splash_window_joy.xml | رموز ثيم | XML theme/res | 0 | 0 | 0 |
| app/src/main/res/layout/joy_nav_glass.xml | رموز ثيم | Glass، XML theme/res | 0 | 0 | 0 |
| app/src/main/res/mipmap-anydpi-v26/ic_remote.xml | رموز ثيم | XML theme/res | 0 | 0 | 0 |
| app/src/main/res/values-night/skipii_theme.xml | رموز ثيم | XML theme/res | 0 | 0 | 0 |
| app/src/main/res/values-v31/themes_splash.xml | تعريف ألوان | XML theme/res | 0 | 0 | 0 |
| app/src/main/res/values/joy_popup.xml | من غير ألوان | — | 0 | 2 | 0 |
| clint/src/main/java/com/jhaiian/clint/appicon/AppIcon.kt | رموز ثيم | XML theme/res | 0 | 0 | 0 |
| clint/src/main/java/com/jhaiian/clint/base/ClintActivity.kt | من غير ألوان | — | 0 | 0 | 2 |
| clint/src/main/java/com/jhaiian/clint/blocker/WebsiteBlockerGuard.kt | من غير ألوان | — | 0 | 0 | 0 |
| clint/src/main/java/com/jhaiian/clint/blocker/WebsiteBlockerMenus.kt | من غير ألوان | — | 0 | 2 | 0 |
| clint/src/main/java/com/jhaiian/clint/blocker/WebsiteBlockerStatusDialogs.kt | من غير ألوان | — | 0 | 0 | 0 |
| clint/src/main/java/com/jhaiian/clint/blocker/WebsiteBlockerUpdateHelper.kt | من غير ألوان | — | 0 | 2 | 0 |
| clint/src/main/java/com/jhaiian/clint/blocker/additional/AdditionalWebsitesScreen.kt | من غير ألوان | — | 0 | 0 | 0 |
| clint/src/main/java/com/jhaiian/clint/blocker/blockedpage/WebsiteBlockedOverlay.kt | من غير ألوان | — | 0 | 0 | 0 |
| clint/src/main/java/com/jhaiian/clint/bookmarks/BookmarksActivity.kt | من غير ألوان | — | 0 | 5 | 0 |
| clint/src/main/java/com/jhaiian/clint/bookmarks/BookmarksFolderDialogs.kt | من غير ألوان | — | 0 | 0 | 0 |
| clint/src/main/java/com/jhaiian/clint/bookmarks/BookmarksMenus.kt | من غير ألوان | — | 0 | 5 | 0 |
| clint/src/main/java/com/jhaiian/clint/bookmarks/BookmarksScreen.kt | من غير ألوان | — | 0 | 0 | 4 |
| clint/src/main/java/com/jhaiian/clint/browser/AddressBarComposables.kt | من غير ألوان | — | 0 | 0 | 11 |
| clint/src/main/java/com/jhaiian/clint/browser/MainActivity.kt | من غير ألوان | — | 0 | 10 | 2 |
| clint/src/main/java/com/jhaiian/clint/browser/SearchOverlay.kt | من غير ألوان | — | 0 | 5 | 0 |
| clint/src/main/java/com/jhaiian/clint/browser/delegates/MainCookiesControlDelegate.kt | من غير ألوان | — | 0 | 8 | 0 |
| clint/src/main/java/com/jhaiian/clint/browser/delegates/MainDownloadDialogDelegate.kt | من غير ألوان | — | 0 | 15 | 0 |
| clint/src/main/java/com/jhaiian/clint/browser/delegates/MainDownloadPermissionDelegate.kt | من غير ألوان | — | 0 | 2 | 0 |
| clint/src/main/java/com/jhaiian/clint/browser/delegates/MainFavoriteDelegate.kt | من غير ألوان | — | 0 | 2 | 0 |
| clint/src/main/java/com/jhaiian/clint/browser/delegates/MainImageDelegate.kt | من غير ألوان | — | 0 | 2 | 0 |
| clint/src/main/java/com/jhaiian/clint/browser/delegates/MainJoyShieldDelegate.kt | من غير ألوان | — | 0 | 1 | 0 |
| clint/src/main/java/com/jhaiian/clint/browser/delegates/MainMediaCaptureDelegate.kt | من غير ألوان | — | 0 | 8 | 0 |
| clint/src/main/java/com/jhaiian/clint/browser/delegates/MainMegaDelegate.kt | من غير ألوان | — | 0 | 5 | 0 |
| clint/src/main/java/com/jhaiian/clint/browser/delegates/MainNetworkDelegate.kt | من غير ألوان | — | 0 | 2 | 0 |
| clint/src/main/java/com/jhaiian/clint/browser/delegates/MainPopupAlertDelegate.kt | من غير ألوان | — | 0 | 3 | 0 |
| clint/src/main/java/com/jhaiian/clint/browser/delegates/MainScrollDelegate.kt | من غير ألوان | — | 0 | 0 | 2 |
| clint/src/main/java/com/jhaiian/clint/browser/delegates/MainSiteInfoDelegate.kt | من غير ألوان | — | 0 | 2 | 0 |
| clint/src/main/java/com/jhaiian/clint/browser/delegates/MainTabDelegate.kt | من غير ألوان | — | 0 | 1 | 0 |
| clint/src/main/java/com/jhaiian/clint/browser/delegates/MainTabGroupDelegate.kt | من غير ألوان | — | 0 | 2 | 0 |
| clint/src/main/java/com/jhaiian/clint/browser/delegates/MainTranslationDelegate.kt | من غير ألوان | — | 0 | 3 | 0 |
| clint/src/main/java/com/jhaiian/clint/browser/delegates/MainUiDelegate.kt | من غير ألوان | — | 0 | 1 | 0 |
| clint/src/main/java/com/jhaiian/clint/browser/delegates/MainVideoDelegate.kt | من غير ألوان | — | 0 | 1 | 0 |
| clint/src/main/java/com/jhaiian/clint/browser/delegates/RefreshLinkDelegate.kt | من غير ألوان | — | 0 | 1 | 0 |
| clint/src/main/java/com/jhaiian/clint/browser/dialogs/CookiesControlDialog.kt | من غير ألوان | — | 0 | 0 | 0 |
| clint/src/main/java/com/jhaiian/clint/browser/dialogs/CreateShortcutDialog.kt | من غير ألوان | — | 0 | 0 | 2 |
| clint/src/main/java/com/jhaiian/clint/browser/dialogs/HttpAuthDialog.kt | من غير ألوان | — | 0 | 0 | 0 |
| clint/src/main/java/com/jhaiian/clint/browser/dialogs/HttpsOnlyDialog.kt | من غير ألوان | — | 0 | 0 | 0 |
| clint/src/main/java/com/jhaiian/clint/browser/dialogs/JsDialog.kt | من غير ألوان | — | 0 | 0 | 0 |
| clint/src/main/java/com/jhaiian/clint/browser/dialogs/PopupAlertDialog.kt | من غير ألوان | — | 0 | 1 | 0 |
| clint/src/main/java/com/jhaiian/clint/browser/dialogs/RefreshLinkDialog.kt | من غير ألوان | — | 0 | 0 | 0 |
| clint/src/main/java/com/jhaiian/clint/browser/dialogs/SelectPickerDialog.kt | من غير ألوان | — | 0 | 0 | 0 |
| clint/src/main/java/com/jhaiian/clint/browser/dialogs/SslWarningDialog.kt | من غير ألوان | — | 0 | 0 | 0 |
| clint/src/main/java/com/jhaiian/clint/browser/find/FindBar.kt | من غير ألوان | — | 0 | 0 | 21 |
| clint/src/main/java/com/jhaiian/clint/browser/home/ClintHome.kt | من غير ألوان | — | 0 | 0 | 5 |
| clint/src/main/java/com/jhaiian/clint/browser/home/HomeSections.kt | من غير ألوان | — | 0 | 0 | 0 |
| clint/src/main/java/com/jhaiian/clint/browser/home/HomeTileDialogs.kt | من غير ألوان | — | 0 | 2 | 0 |
| clint/src/main/java/com/jhaiian/clint/browser/home/HomeTileGrid.kt | من غير ألوان | — | 0 | 0 | 3 |
| clint/src/main/java/com/jhaiian/clint/browser/home/HomeWidgets.kt | من غير ألوان | — | 0 | 0 | 0 |
| clint/src/main/java/com/jhaiian/clint/browser/home/HomepagePreview.kt | من غير ألوان | — | 0 | 0 | 0 |
| clint/src/main/java/com/jhaiian/clint/browser/menu/MenuComposables.kt | من غير ألوان | — | 0 | 13 | 0 |
| clint/src/main/java/com/jhaiian/clint/browser/sheets/ActionSheetComponents.kt | من غير ألوان | — | 0 | 0 | 0 |
| clint/src/main/java/com/jhaiian/clint/browser/sheets/ImageLongPressSheet.kt | من غير ألوان | — | 0 | 4 | 0 |
| clint/src/main/java/com/jhaiian/clint/browser/sheets/LinkLongPressSheet.kt | من غير ألوان | — | 0 | 4 | 0 |
| clint/src/main/java/com/jhaiian/clint/browser/sheets/LongPressSheetComponents.kt | من غير ألوان | — | 0 | 0 | 0 |
| clint/src/main/java/com/jhaiian/clint/browser/sheets/PreviewLinkLongPressSheet.kt | من غير ألوان | — | 0 | 2 | 0 |
| clint/src/main/java/com/jhaiian/clint/browser/siteinfo/SiteInfoSheet.kt | من غير ألوان | — | 0 | 6 | 4 |
| clint/src/main/java/com/jhaiian/clint/browser/toolbar/SquigglyProgress.kt | من غير ألوان | — | 0 | 0 | 1 |
| clint/src/main/java/com/jhaiian/clint/browser/toolbar/ToolbarCustomization.kt | من غير ألوان | — | 0 | 0 | 0 |
| clint/src/main/java/com/jhaiian/clint/browser/webview/OpenInAppDialog.kt | من غير ألوان | — | 0 | 0 | 0 |
| clint/src/main/java/com/jhaiian/clint/crash/CrashReportScreen.kt | من غير ألوان | — | 0 | 0 | 0 |
| clint/src/main/java/com/jhaiian/clint/customtab/CustomTabDownloads.kt | من غير ألوان | — | 0 | 5 | 0 |
| clint/src/main/java/com/jhaiian/clint/customtheme/CustomThemeEditorScreen.kt | من غير ألوان | — | 0 | 0 | 0 |
| clint/src/main/java/com/jhaiian/clint/customtheme/CustomThemesScreen.kt | من غير ألوان | — | 0 | 2 | 0 |
| clint/src/main/java/com/jhaiian/clint/downloads/DownloadChangeSettingsDialog.kt | من غير ألوان | — | 0 | 3 | 0 |
| clint/src/main/java/com/jhaiian/clint/downloads/DownloadDestinationGate.kt | من غير ألوان | — | 0 | 1 | 0 |
| clint/src/main/java/com/jhaiian/clint/downloads/DownloadFolderActivity.kt | من غير ألوان | — | 0 | 1 | 0 |
| clint/src/main/java/com/jhaiian/clint/downloads/DownloadLogViewer.kt | من غير ألوان | — | 0 | 1 | 0 |
| clint/src/main/java/com/jhaiian/clint/downloads/DownloadManualDialog.kt | من غير ألوان | — | 0 | 3 | 0 |
| clint/src/main/java/com/jhaiian/clint/downloads/DownloadManualDialogCompact.kt | من غير ألوان | — | 0 | 0 | 0 |
| clint/src/main/java/com/jhaiian/clint/downloads/DownloadPropertiesDialog.kt | من غير ألوان | — | 0 | 0 | 0 |
| clint/src/main/java/com/jhaiian/clint/downloads/DownloadRenameDialog.kt | من غير ألوان | — | 0 | 1 | 0 |
| clint/src/main/java/com/jhaiian/clint/downloads/DownloadRequestDialog.kt | من غير ألوان | — | 0 | 3 | 0 |
| clint/src/main/java/com/jhaiian/clint/downloads/DownloadRequestDialogCompact.kt | من غير ألوان | — | 0 | 8 | 0 |
| clint/src/main/java/com/jhaiian/clint/downloads/DownloadSavedLocations.kt | من غير ألوان | — | 0 | 5 | 0 |
| clint/src/main/java/com/jhaiian/clint/downloads/DownloadTileStyle.kt | من غير ألوان | — | 0 | 0 | 0 |
| clint/src/main/java/com/jhaiian/clint/downloads/DownloadsLibrary.kt | من غير ألوان | — | 0 | 0 | 0 |
| clint/src/main/java/com/jhaiian/clint/downloads/DownloadsMenus.kt | من غير ألوان | — | 0 | 5 | 0 |
| clint/src/main/java/com/jhaiian/clint/downloads/DownloadsPage.kt | من غير ألوان | — | 0 | 14 | 0 |
| clint/src/main/java/com/jhaiian/clint/downloads/DownloadsQueue.kt | من غير ألوان | — | 0 | 0 | 3 |
| clint/src/main/java/com/jhaiian/clint/downloads/DownloadsRedownloadHelper.kt | من غير ألوان | — | 0 | 2 | 0 |
| clint/src/main/java/com/jhaiian/clint/downloads/DownloadsScreen.kt | من غير ألوان | — | 0 | 0 | 0 |
| clint/src/main/java/com/jhaiian/clint/downloads/DownloadsViewMode.kt | من غير ألوان | — | 0 | 0 | 0 |
| clint/src/main/java/com/jhaiian/clint/downloads/DownloadsViewModeMorph.kt | من غير ألوان | — | 0 | 0 | 2 |
| clint/src/main/java/com/jhaiian/clint/downloads/mega/MegaDownloadDialog.kt | من غير ألوان | — | 0 | 3 | 0 |
| clint/src/main/java/com/jhaiian/clint/downloads/mega/MegaDownloadFab.kt | من غير ألوان | — | 0 | 0 | 2 |
| clint/src/main/java/com/jhaiian/clint/grabber/GrabberActivity.kt | من غير ألوان | — | 0 | 9 | 0 |
| clint/src/main/java/com/jhaiian/clint/grabber/GrabberComponents.kt | من غير ألوان | — | 0 | 2 | 2 |
| clint/src/main/java/com/jhaiian/clint/grabber/GrabberItemSheet.kt | من غير ألوان | — | 0 | 4 | 0 |
| clint/src/main/java/com/jhaiian/clint/grabber/GrabberScreen.kt | من غير ألوان | — | 0 | 3 | 0 |
| clint/src/main/java/com/jhaiian/clint/history/HistoryActivity.kt | من غير ألوان | — | 0 | 10 | 0 |
| clint/src/main/java/com/jhaiian/clint/history/HistoryScreen.kt | من غير ألوان | — | 0 | 2 | 3 |
| clint/src/main/java/com/jhaiian/clint/lucky/LuckyPromptActivity.kt | من غير ألوان | — | 0 | 0 | 0 |
| clint/src/main/java/com/jhaiian/clint/mediacapture/AudioPreviewDialog.kt | من غير ألوان | — | 0 | 0 | 0 |
| clint/src/main/java/com/jhaiian/clint/mediacapture/MediaActionSheet.kt | من غير ألوان | — | 0 | 2 | 0 |
| clint/src/main/java/com/jhaiian/clint/mediacapture/MediaCaptureDialog.kt | من غير ألوان | — | 0 | 4 | 2 |
| clint/src/main/java/com/jhaiian/clint/mediacapture/MediaCapturePanels.kt | من غير ألوان | — | 0 | 2 | 0 |
| clint/src/main/java/com/jhaiian/clint/mediacapture/MediaCaptureRow.kt | من غير ألوان | — | 0 | 2 | 0 |
| clint/src/main/java/com/jhaiian/clint/mediacapture/MediaExternalActions.kt | من غير ألوان | — | 0 | 1 | 0 |
| clint/src/main/java/com/jhaiian/clint/mediacapture/SubtitlePreviewDialog.kt | من غير ألوان | — | 0 | 0 | 0 |
| clint/src/main/java/com/jhaiian/clint/parental/ParentalPasswordDialogs.kt | من غير ألوان | — | 0 | 0 | 0 |
| clint/src/main/java/com/jhaiian/clint/privacy/AppLockActivity.kt | من غير ألوان | — | 0 | 0 | 0 |
| clint/src/main/java/com/jhaiian/clint/privacy/DeleteBrowsingDataActivity.kt | من غير ألوان | — | 0 | 1 | 0 |
| clint/src/main/java/com/jhaiian/clint/privacy/DeleteBrowsingDataScreen.kt | من غير ألوان | — | 0 | 2 | 2 |
| clint/src/main/java/com/jhaiian/clint/profiles/ProfilePickerDialog.kt | من غير ألوان | — | 0 | 0 | 0 |
| clint/src/main/java/com/jhaiian/clint/profiles/ProfilesActivity.kt | من غير ألوان | — | 0 | 2 | 0 |
| clint/src/main/java/com/jhaiian/clint/profiles/ShortcutProfileField.kt | من غير ألوان | — | 0 | 0 | 0 |
| clint/src/main/java/com/jhaiian/clint/quiver/CustomFilterListDialogHelper.kt | من غير ألوان | — | 0 | 1 | 0 |
| clint/src/main/java/com/jhaiian/clint/quiver/CustomFilterListFileDialogHelper.kt | من غير ألوان | — | 0 | 2 | 0 |
| clint/src/main/java/com/jhaiian/clint/quiver/ManualFilterScreen.kt | من غير ألوان | — | 0 | 0 | 0 |
| clint/src/main/java/com/jhaiian/clint/quiver/QuiverGuardAddDialogs.kt | من غير ألوان | — | 0 | 0 | 0 |
| clint/src/main/java/com/jhaiian/clint/quiver/QuiverGuardBlockedOverlay.kt | من غير ألوان | — | 0 | 0 | 0 |
| clint/src/main/java/com/jhaiian/clint/quiver/QuiverGuardDownloadHelper.kt | من غير ألوان | — | 0 | 4 | 0 |
| clint/src/main/java/com/jhaiian/clint/quiver/QuiverGuardItemMenuHelper.kt | من غير ألوان | — | 0 | 9 | 0 |
| clint/src/main/java/com/jhaiian/clint/quiver/QuiverGuardMenus.kt | من غير ألوان | — | 0 | 2 | 0 |
| clint/src/main/java/com/jhaiian/clint/quiver/QuiverGuardScreen.kt | من غير ألوان | — | 0 | 0 | 9 |
| clint/src/main/java/com/jhaiian/clint/quiver/QuiverGuardStatusDialogs.kt | من غير ألوان | — | 0 | 0 | 0 |
| clint/src/main/java/com/jhaiian/clint/quiver/QuiverGuardUpdateHelper.kt | من غير ألوان | — | 0 | 5 | 0 |
| clint/src/main/java/com/jhaiian/clint/settings/PrivacySettingsPane.kt | من غير ألوان | — | 0 | 2 | 0 |
| clint/src/main/java/com/jhaiian/clint/settings/SettingsActivity.kt | من غير ألوان | — | 0 | 0 | 0 |
| clint/src/main/java/com/jhaiian/clint/settings/about/AboutScreen.kt | من غير ألوان | — | 0 | 0 | 0 |
| clint/src/main/java/com/jhaiian/clint/settings/accessibility/AccessibilityDialogs.kt | من غير ألوان | — | 0 | 0 | 0 |
| clint/src/main/java/com/jhaiian/clint/settings/accessibility/AccessibilityScreen.kt | من غير ألوان | — | 0 | 0 | 0 |
| clint/src/main/java/com/jhaiian/clint/settings/backuprestore/BackupRestoreScreen.kt | من غير ألوان | — | 0 | 0 | 0 |
| clint/src/main/java/com/jhaiian/clint/settings/browser/BrowserSettingsDialogs.kt | من غير ألوان | — | 0 | 0 | 0 |
| clint/src/main/java/com/jhaiian/clint/settings/browser/CustomEngineDialogs.kt | من غير ألوان | — | 0 | 0 | 0 |
| clint/src/main/java/com/jhaiian/clint/settings/browser/HomepageLayoutDialogs.kt | من غير ألوان | — | 0 | 0 | 0 |
| clint/src/main/java/com/jhaiian/clint/settings/browser/SuggestionSettings.kt | من غير ألوان | — | 0 | 0 | 0 |
| clint/src/main/java/com/jhaiian/clint/settings/datasaver/DataSaverExceptionActivity.kt | من غير ألوان | — | 0 | 1 | 0 |
| clint/src/main/java/com/jhaiian/clint/settings/desktopmode/DesktopModeActivity.kt | من غير ألوان | — | 0 | 1 | 0 |
| clint/src/main/java/com/jhaiian/clint/settings/downloads/DownloadAppearanceScreen.kt | من غير ألوان | — | 0 | 0 | 0 |
| clint/src/main/java/com/jhaiian/clint/settings/downloads/DownloadSettingsDialogs.kt | من غير ألوان | — | 0 | 2 | 0 |
| clint/src/main/java/com/jhaiian/clint/settings/downloads/DownloadSettingsScreen.kt | من غير ألوان | — | 0 | 2 | 0 |
| clint/src/main/java/com/jhaiian/clint/settings/find/FindSettingsScreen.kt | من غير ألوان | — | 0 | 1 | 0 |
| clint/src/main/java/com/jhaiian/clint/settings/lookandfeel/AppIconDialog.kt | رموز ثيم | XML theme/res | 0 | 0 | 0 |
| clint/src/main/java/com/jhaiian/clint/settings/lookandfeel/LookAndFeelDialogs.kt | من غير ألوان | — | 0 | 0 | 0 |
| clint/src/main/java/com/jhaiian/clint/settings/main/MainSettingsScreen.kt | من غير ألوان | — | 0 | 0 | 0 |
| clint/src/main/java/com/jhaiian/clint/settings/misc/MiscScreen.kt | من غير ألوان | — | 0 | 0 | 0 |
| clint/src/main/java/com/jhaiian/clint/settings/parental/ParentalControlsScreen.kt | من غير ألوان | — | 0 | 0 | 0 |
| clint/src/main/java/com/jhaiian/clint/settings/privacy/PrivacyProtectionDialogs.kt | من غير ألوان | — | 0 | 0 | 0 |
| clint/src/main/java/com/jhaiian/clint/settings/quiverguardexception/QuiverGuardExceptionActivity.kt | من غير ألوان | — | 0 | 1 | 0 |
| clint/src/main/java/com/jhaiian/clint/settings/search/SettingsSearch.kt | من غير ألوان | — | 0 | 0 | 0 |
| clint/src/main/java/com/jhaiian/clint/settings/shortcutmanager/ShortcutFolderDialogs.kt | من غير ألوان | — | 0 | 0 | 0 |
| clint/src/main/java/com/jhaiian/clint/settings/shortcutmanager/ShortcutManagerActivity.kt | من غير ألوان | — | 0 | 5 | 0 |
| clint/src/main/java/com/jhaiian/clint/settings/shortcutmanager/ShortcutManagerScreen.kt | من غير ألوان | — | 0 | 4 | 0 |
| clint/src/main/java/com/jhaiian/clint/settings/shortcutmanager/ShortcutOverridesSection.kt | من غير ألوان | — | 0 | 0 | 0 |
| clint/src/main/java/com/jhaiian/clint/settings/shortcutmanager/ShortcutSettingsScreen.kt | من غير ألوان | — | 0 | 0 | 2 |
| clint/src/main/java/com/jhaiian/clint/settings/site/SiteListDialogs.kt | من غير ألوان | — | 0 | 0 | 0 |
| clint/src/main/java/com/jhaiian/clint/settings/site/SiteListScreen.kt | من غير ألوان | — | 0 | 0 | 0 |
| clint/src/main/java/com/jhaiian/clint/settings/sitepermissions/SitePermissionActivity.kt | من غير ألوان | — | 0 | 1 | 0 |
| clint/src/main/java/com/jhaiian/clint/settings/supportclint/SupportClintScreen.kt | من غير ألوان | — | 0 | 0 | 0 |
| clint/src/main/java/com/jhaiian/clint/settings/toolbarcustomization/ToolbarCustomizationScreen.kt | من غير ألوان | — | 0 | 7 | 0 |
| clint/src/main/java/com/jhaiian/clint/settings/translations/TranslationsSettingsScreen.kt | من غير ألوان | — | 0 | 1 | 0 |
| clint/src/main/java/com/jhaiian/clint/settings/update/UpdateSettingsScreen.kt | من غير ألوان | — | 0 | 0 | 0 |
| clint/src/main/java/com/jhaiian/clint/settings/webtheme/WebThemeActivity.kt | من غير ألوان | — | 0 | 1 | 0 |
| clint/src/main/java/com/jhaiian/clint/setup/SetupMarkHeroes.kt | من غير ألوان | — | 0 | 0 | 9 |
| clint/src/main/java/com/jhaiian/clint/setup/SetupPermissionHeroes.kt | رموز ثيم | MaterialTheme | 0 | 0 | 9 |
| clint/src/main/java/com/jhaiian/clint/setup/SetupScreen.kt | رموز ثيم | MaterialTheme | 0 | 0 | 31 |
| clint/src/main/java/com/jhaiian/clint/setup/SetupSwatches.kt | من غير ألوان | — | 0 | 0 | 2 |
| clint/src/main/java/com/jhaiian/clint/setup/SetupVisuals.kt | من غير ألوان | — | 0 | 0 | 1 |
| clint/src/main/java/com/jhaiian/clint/shortcuts/ShareToWebAppActivity.kt | من غير ألوان | — | 0 | 1 | 0 |
| clint/src/main/java/com/jhaiian/clint/shortcuts/ShortcutCreator.kt | من غير ألوان | — | 0 | 1 | 0 |
| clint/src/main/java/com/jhaiian/clint/tabs/RecentlyClosedSheet.kt | من غير ألوان | — | 0 | 4 | 0 |
| clint/src/main/java/com/jhaiian/clint/tabs/TabGroupComponents.kt | من غير ألوان | — | 0 | 2 | 5 |
| clint/src/main/java/com/jhaiian/clint/tabs/TabMenuScreen.kt | من غير ألوان | — | 0 | 6 | 21 |
| clint/src/main/java/com/jhaiian/clint/tabs/TabMenuTopBar.kt | من غير ألوان | — | 0 | 0 | 6 |
| clint/src/main/java/com/jhaiian/clint/translation/TranslateBar.kt | من غير ألوان | — | 0 | 5 | 7 |
| clint/src/main/java/com/jhaiian/clint/ui/ClintChoiceComponents.kt | من غير ألوان | — | 0 | 0 | 0 |
| clint/src/main/java/com/jhaiian/clint/ui/ClintCompactTextField.kt | من غير ألوان | — | 0 | 0 | 0 |
| clint/src/main/java/com/jhaiian/clint/ui/ClintCustomPickers.kt | من غير ألوان | — | 0 | 1 | 0 |
| clint/src/main/java/com/jhaiian/clint/ui/ClintDialog.kt | من غير ألوان | — | 0 | 2 | 0 |
| clint/src/main/java/com/jhaiian/clint/ui/ClintDropdownMenu.kt | من غير ألوان | — | 0 | 5 | 0 |
| clint/src/main/java/com/jhaiian/clint/ui/ClintPickers.kt | من غير ألوان | — | 0 | 2 | 0 |
| clint/src/main/java/com/jhaiian/clint/ui/ClintSheetState.kt | من غير ألوان | — | 0 | 2 | 0 |
| clint/src/main/java/com/jhaiian/clint/ui/ClintSnackbar.kt | من غير ألوان | — | 0 | 51 | 2 |
| clint/src/main/java/com/jhaiian/clint/ui/CustomSearchEngineDialog.kt | من غير ألوان | — | 0 | 0 | 0 |
| clint/src/main/java/com/jhaiian/clint/ui/JoyIcon.kt | من غير ألوان | — | 0 | 0 | 1 |
| clint/src/main/java/com/jhaiian/clint/ui/JoyLazy.kt | من غير ألوان | — | 0 | 0 | 6 |
| clint/src/main/java/com/jhaiian/clint/ui/TabMenuOverflowMenu.kt | من غير ألوان | — | 0 | 2 | 0 |
| clint/src/main/java/com/jhaiian/clint/ui/ThemeSwatchUtils.kt | تعريف ألوان | — | 0 | 0 | 0 |
| clint/src/main/java/com/jhaiian/clint/ui/WebPermissionDialog.kt | من غير ألوان | — | 0 | 0 | 0 |
| clint/src/main/java/com/jhaiian/clint/ui/listscreen/ClintSearchField.kt | من غير ألوان | — | 0 | 0 | 0 |
| clint/src/main/java/com/jhaiian/clint/ui/listscreen/ConfirmDialog.kt | من غير ألوان | — | 0 | 0 | 0 |
| clint/src/main/java/com/jhaiian/clint/ui/listscreen/ListFastScroller.kt | من غير ألوان | — | 0 | 0 | 0 |
| clint/src/main/java/com/jhaiian/clint/ui/listscreen/ListMenus.kt | من غير ألوان | — | 0 | 5 | 0 |
| clint/src/main/java/com/jhaiian/clint/ui/status/StatusDialogs.kt | من غير ألوان | — | 0 | 2 | 0 |
| clint/src/main/java/com/jhaiian/clint/ui/status/UpdateRun.kt | من غير ألوان | — | 0 | 2 | 0 |
| clint/src/main/java/com/jhaiian/clint/update/UpdateFlowDialogs.kt | من غير ألوان | — | 0 | 0 | 0 |
| clint/src/main/java/com/jhaiian/clint/userscripts/UserScriptAddDialogs.kt | من غير ألوان | — | 0 | 0 | 0 |
| clint/src/main/java/com/jhaiian/clint/userscripts/UserScriptEditorScreen.kt | من غير ألوان | — | 0 | 6 | 0 |
| clint/src/main/java/com/jhaiian/clint/userscripts/UserScriptInstallPromptDialog.kt | من غير ألوان | — | 0 | 0 | 0 |
| clint/src/main/java/com/jhaiian/clint/userscripts/UserScriptInstallPromptHelper.kt | من غير ألوان | — | 0 | 2 | 0 |
| clint/src/main/java/com/jhaiian/clint/userscripts/UserScriptItemMenuHelper.kt | من غير ألوان | — | 0 | 7 | 0 |
| clint/src/main/java/com/jhaiian/clint/userscripts/UserScriptLinkDialogHelper.kt | من غير ألوان | — | 0 | 1 | 0 |
| clint/src/main/java/com/jhaiian/clint/userscripts/UserScriptMenus.kt | من غير ألوان | — | 0 | 3 | 0 |
| clint/src/main/java/com/jhaiian/clint/userscripts/UserScriptUpdateHelper.kt | من غير ألوان | — | 0 | 4 | 0 |
| clint/src/main/java/com/jhaiian/clint/userscripts/UserScriptsScreen.kt | من غير ألوان | — | 0 | 0 | 4 |
| clint/src/main/java/com/jhaiian/clint/util/Clipboard.kt | من غير ألوان | — | 0 | 1 | 0 |
| clint/src/main/res/drawable/chip_background.xml | رموز ثيم | XML theme/res | 0 | 0 | 0 |
| clint/src/main/res/drawable/ic_file_other_24.xml | رموز ثيم | XML theme/res | 0 | 0 | 0 |
| clint/src/main/res/mipmap-anydpi-v26/ic_launcher.xml | رموز ثيم | XML theme/res | 0 | 0 | 0 |
| clint/src/main/res/mipmap-anydpi-v26/ic_launcher_christmas.xml | رموز ثيم | XML theme/res | 0 | 0 | 0 |
| clint/src/main/res/mipmap-anydpi-v26/ic_launcher_daylight.xml | رموز ثيم | XML theme/res | 0 | 0 | 0 |
| clint/src/main/res/mipmap-anydpi-v26/ic_launcher_doomsday.xml | رموز ثيم | XML theme/res | 0 | 0 | 0 |
| clint/src/main/res/mipmap-anydpi-v26/ic_launcher_forest.xml | رموز ثيم | XML theme/res | 0 | 0 | 0 |
| clint/src/main/res/mipmap-anydpi-v26/ic_launcher_midnight.xml | رموز ثيم | XML theme/res | 0 | 0 | 0 |
| clint/src/main/res/mipmap-anydpi-v26/ic_launcher_noir.xml | رموز ثيم | XML theme/res | 0 | 0 | 0 |
| clint/src/main/res/mipmap-anydpi-v26/ic_launcher_ocean.xml | رموز ثيم | XML theme/res | 0 | 0 | 0 |
| clint/src/main/res/mipmap-anydpi-v26/ic_launcher_rose.xml | رموز ثيم | XML theme/res | 0 | 0 | 0 |
| clint/src/main/res/mipmap-anydpi-v26/ic_launcher_round.xml | رموز ثيم | XML theme/res | 0 | 0 | 0 |
| clint/src/main/res/mipmap-anydpi-v26/ic_launcher_sunset.xml | رموز ثيم | XML theme/res | 0 | 0 | 0 |
| clint/src/main/res/mipmap-anydpi-v26/ic_launcher_violet.xml | رموز ثيم | XML theme/res | 0 | 0 | 0 |
| clint/src/main/res/values-ar/strings.xml | من غير ألوان | — | 0 | 1 | 0 |
| clint/src/main/res/values-de/strings.xml | من غير ألوان | — | 0 | 1 | 0 |
| clint/src/main/res/values-fil/strings.xml | من غير ألوان | — | 0 | 1 | 0 |
| clint/src/main/res/values-fr/strings.xml | من غير ألوان | — | 0 | 1 | 0 |
| clint/src/main/res/values-in/strings.xml | من غير ألوان | — | 0 | 1 | 0 |
| clint/src/main/res/values-pt-rBR/strings.xml | من غير ألوان | — | 0 | 1 | 0 |
| clint/src/main/res/values-vi/strings.xml | من غير ألوان | — | 0 | 1 | 0 |
| clint/src/main/res/values/strings.xml | من غير ألوان | — | 0 | 1 | 0 |
| meetube/SharedModules/sharedutils/src/main/java/com/liskovsoft/sharedutils/dialogs/GenericSelectorDialog.java | رموز ثيم | XML theme/res | 0 | 10 | 0 |
| meetube/SharedModules/sharedutils/src/main/java/com/liskovsoft/sharedutils/dialogs/YesNoDialog.java | من غير ألوان | — | 0 | 5 | 0 |
| meetube/SharedModules/sharedutils/src/main/java/com/liskovsoft/sharedutils/helpers/MessageHelpers.java | من غير ألوان | — | 0 | 1 | 0 |
| meetube/SharedModules/sharedutils/src/main/res/layout/dialog_check_item_multi.xml | رموز ثيم | XML theme/res | 0 | 0 | 0 |
| meetube/SharedModules/sharedutils/src/main/res/layout/dialog_check_item_single.xml | رموز ثيم | XML theme/res | 0 | 0 | 0 |
| meetube/SharedModules/sharedutils/src/main/res/layout/dialog_custom_title.xml | رموز ثيم | XML theme/res | 0 | 0 | 0 |
| meetube/SharedModules/sharedutils/src/main/res/layout/dialog_edit_text.xml | رموز ثيم | XML theme/res | 0 | 0 | 0 |
| meetube/SharedModules/sharedutils/src/main/res/values/styles.xml | تعريف ألوان | XML theme/res | 0 | 0 | 0 |
| nvplayer/src/main/java/com/devson/nvplayerlite/ui/components/InformationBottomSheet.kt | رموز ثيم | MaterialTheme | 0 | 4 | 0 |
| nvplayer/src/main/java/com/devson/nvplayerlite/ui/components/MediaTracksBottomSheet.kt | رموز ثيم | MaterialTheme | 0 | 7 | 0 |
| nvplayer/src/main/java/com/devson/nvplayerlite/ui/components/PlaybackSettingsSheet.kt | رموز ثيم | MaterialTheme | 0 | 2 | 1 |
| nvplayer/src/main/java/com/devson/nvplayerlite/ui/components/PlayingIndicator.kt | رموز ثيم | MaterialTheme | 0 | 0 | 3 |
| nvplayer/src/main/java/com/devson/nvplayerlite/ui/components/sheets/SectionHeader.kt | رموز ثيم | MaterialTheme | 0 | 0 | 0 |
| nvplayer/src/main/java/com/devson/nvplayerlite/ui/screens/InformationBottomSheet.kt | رموز ثيم | MaterialTheme | 0 | 4 | 0 |
| nvplayer/src/main/java/com/devson/nvplayerlite/ui/theme/Type.kt | من غير ألوان | — | 0 | 0 | 0 |
| nvplayer/src/main/java/com/devson/nvplayerlite/util/Formatters.kt | رموز ثيم | MaterialTheme | 0 | 1 | 0 |
| skipii/src/main/java/com/decio/skipii/Bell.kt | رموز ثيم | MaterialTheme | 0 | 0 | 13 |
| skipii/src/main/java/com/decio/skipii/Feeds.kt | رموز ثيم | MaterialTheme | 0 | 0 | 0 |
| skipii/src/main/java/com/decio/skipii/Header.kt | رموز ثيم | MaterialTheme | 0 | 0 | 0 |
| skipii/src/main/java/com/decio/skipii/LiveActivity.kt | رموز ثيم | XML theme/res | 0 | 0 | 0 |
| skipii/src/main/java/com/decio/skipii/Motion.kt | من غير ألوان | — | 0 | 0 | 5 |
| skipii/src/main/java/com/decio/skipii/PlayerMorph.kt | من غير ألوان | — | 0 | 0 | 4 |
| skipii/src/main/java/com/decio/skipii/Playful.kt | من غير ألوان | — | 0 | 0 | 9 |
| skipii/src/main/java/com/decio/skipii/Rail.kt | رموز ثيم | MaterialTheme | 0 | 0 | 7 |
| skipii/src/main/java/com/decio/skipii/Sheets.kt | رموز ثيم | MaterialTheme | 0 | 9 | 13 |
| skipii/src/main/java/com/decio/skipii/SignIn.kt | رموز ثيم | MaterialTheme | 0 | 2 | 0 |
| skipii/src/main/java/com/decio/skipii/Updater.kt | رموز ثيم | MaterialTheme | 0 | 4 | 1 |
| skipii/src/main/java/com/decio/skipii/YouTube.kt | من غير ألوان | — | 0 | 0 | 1 |
| skipii/src/main/res/values-night/themes.xml | تعريف ألوان | XML theme/res | 0 | 0 | 0 |
| skipii/src/main/res/values/themes.xml | تعريف ألوان | XML theme/res | 0 | 0 | 0 |
