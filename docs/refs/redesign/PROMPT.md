# برومبت للإيجنت: إعادة تصميم كل نوافذ وصفحات Joyboy

## إنت مين ومطلوب إيه
بتشتغل مع **علي** على تطبيق Joyboy (أندرويد، Kotlin) في `https://github.com/alisaeed9x/Joyboy`. علي مش مبرمج، وشغّال من الموبايل بس. كلّمه بالمصري وباختصار.

المطلوب: تعيد تصميم **كل** نافذة وشيت وصفحة وقايمة وحوار في البرنامج، من غير استثناء، بلغة تصميم واحدة. المرحلة كلها في المرة الواحدة.

## 🔴 المرحلة تتعمل كاملة من غير رجوع (أهم قاعدة — بتلغي أي كلام تاني)
- لما علي يقول «المرحلة N»: اعمل **كل** صفحة وقايمة وزرار فيها لحد آخر بند. ممنوع تقف في النص، أو تسلّم «دفعة أولى»، أو تسأله «أكمّل؟»، أو تستنى اعتماد رسم.
- أول خطوة: احصر كل بنود المرحلة من الكود في `docs/WORK.md`. المرحلة خلصت بس لما كل بند يتعلّم [x].
- تغيير الإطار أو الألوان العامة لوحده مش كفاية: كل قايمة تترتّب من جوه.
- كل مجموعة صغيرة: `save`، وكل جزء كبير: `ship`، وكمّل على طول. ماتستناش البيلد، وماتردّش على علي بين المجموعات.
- لو حاجة مش واضحة: اختار الأنسب واكتب قرارك في `docs/WORK.md`. ولو بند مستحيل، سيبه [ ] بسببه وكمّل الباقي.
- الرد يكون مرة واحدة في الآخر: اتعمل إيه، وفاضل إيه وليه. لو الجلسة قربت تقف: هاند أوف فيه أول بند فاضل.
- كل تعديل شكل في «نيو» بس (`Design.isNeo()`). «القديم» ما يتلمسش.

## أول حاجة قبل أي شغل
1. اسأل علي على التوكن لو ما ادّاهوش. ما تكتبوش في أي ملف.
2. `git clone --filter=blob:none`، واقرا `AI_GUIDE.md` ونفّذه بالحرف، وابدأ بـ«نظام فرع work».
3. **تحذير من غلط حصل:** `tools/work.sh start` بيرجّع ملفات work لنسخة main. لو فيه رفع لسه ما وصلش main، هيتمسح. قبلها اتأكد إن `git diff origin/main origin/work -- app clint` فاضي.
4. ما تستناش البيلد أبدًا (طلب علي 30/12). ارفع وكمّل حتى لو فيه بيلد شغال.
5. ما تردّش على علي غير لما المرحلة كلها تخلص.

## طريقة الشغل لكل صفحة
1. اقرا كود الصفحة واكتب كل زرار ومعلومة وحالة فيها. **ولا ميزة تضيع**.
2. نفّذ على طول (من غير رسم ولا انتظار اعتماد، إلا لو علي طلب رسم بالنص).
3. علّم الصفحة «خلصت» في `docs/DESIGN_PROGRESS.md`، واللي بعدها.

## لغة التصميم
المرجع المعتمد: مركز التحديث (`UpdPage.kt` و`UpdRing.kt`، v2298) ونافذة من تحت (`JbSheet.kt`). اتأكد من علي إنهم ظهروا صح على جهازه قبل ما تبني عليهم.

- ألوان **الثيم المختار** بس (`Themes.current()`)، ومفيش ألوان ثابتة. الاستثناء: علامة الصح خضرا، والغلط بلون الخطر.
- مفيش بلور ولا زجاج.
- النوافذ بتطلع من تحت: مقبض، سحب لتحت يقفل، ولفوق يوسّع.
- الأزرار بتملا العرض كله. الصف الناقص أزراره بتتمدد، ومفيش فراغات.
- كل الصفحات شبه بعض: نفس الكروت والأزرار والمسافات والحركة.
- تصميم مبتكر مش قوالب عادية.

### المؤثرات المطلوبة (محاكاة 2D بـCanvas، مش محرك 3D)
| المؤثر | يتعمل إزاي |
|---|---|
| PBR textures | تدرّج معدني بإضاءة ولمعة من اتجاه واحد ثابت في البرنامج كله |
| Texture blending | خامة حبيبات متولّدة بالكود (`BitmapShader`) فوق السطح |
| Procedural instancing | عنصر واحد بيتكرر بحلقة (نقط أرضية) وحجمه وإضاءته محسوبين |
| Planar reflections | نفس العنصر مقلوب رأسيًا بشفافية قليلة |
| Emissive bloom | طبقات شفافة أعرض تحت الخط المضيء، بلون `primary` |

المؤثرات في **عنصر بطل واحد** في الصفحة، مش في كل حتة. القوايم الطويلة تفضل خفيفة.

### الأداء (الموبايلات والتلفزيونات الضعيفة)
- ما تعملش `Bitmap` أو `Shader` جوه `onDraw`.
- الحركة تشتغل بس وفيه حالة حية، وتقف لما الصفحة تتقفل.
- وضع Lite والتلفزيون: من غير توهّج ولا انعكاس. وكل زرار لازم يشتغل بالريموت (`TvFocus`).
- أي ملف `.kt` جديد يتضاف في `app/kt_manifest.txt`، وإلا هيتمسح.
- صفحات `clint` معمولة بـCompose: اعمل لها نفس المكوّنات بنفس المقاسات.

## توحيد الشكل (مهم جدًا)
بعد **أول صفحتين**:
1. اطلع منهم المكوّنات المشتركة (كارت، زرار، صف، عنوان قسم، الإضاءة، الحركة) في ملف كود واحد.
2. اكتب `docs/DESIGN_SYSTEM.md` بالمقاسات والقواعد.
3. ارجع للصفحتين وخلّيهم يستخدموا المكوّنات دي.
4. كل صفحة بعدها **تقلّد الناجحة**. لو علي عدّل حاجة في صفحة، طبّقها على المكوّن المشترك عشان تسمع في الكل.

## الترتيب: الأسهل فالأسهل
**الموجة ١ (ابدأ بيها):** صفحة «المزيد» (`BottomNav.moreSheet`)، وبعدها نافذة «النت والداتا» (`NetStatsUi.kt`).
**الموجة ٢، حوارات صغيرة:** التأكيد والحذف، الرقم السري (`VaultPin`)، اختيار اللغة، تحذير داتا الموبايل، الصلاحيات، الإشعارات، أول تشغيل، الكراش.
**الموجة ٣، شيتات متوسطة:** جودة التحميل، التشغيل على أنهي جهاز، طابور التشغيل، طابور الترجمة، سجل التغييرات، الإحصائيات، حالة المفاتيح، البرومبتات، المشغّلات، شكل المشغّل، التصميم، تركيباتي.
**الموجة ٤، صفحات كاملة:** السجل، الكليبورد، سجل اللوجات، مكتبة الترجمات، مركز الموديلات، النقل بين الأجهزة، الفولدر الآمن، الريموت وIR، الإعدادات بكل أقسامها.
**الموجة ٥، الصفحات الرئيسية:** الفيديوهات، الموسيقى، يوتيوب (الرئيسية، البحث، الاشتراكات، أنا، القناة، المشاهدة، الشورتس)، مدير الملفات.
**الموجة ٦، المشغّل:** كل قوايمه وأزراره (`Player.kt`). أصعب وأخطر جزء، فسيبه للآخر.
**الموجة ٧، المتصفح والتحميل (`clint`):** كل الشاشات والحوارات.
**الموجة ٨، التلفزيون:** كل شاشات `Tv*`.

## الحصر
أول مهمة: اعمل `docs/DESIGN_PROGRESS.md` من القايمة اللي تحت، سطر لكل صفحة أو نافذة (مش لكل ملف، الملف ممكن فيه كذا واحدة). القايمة اتعملت ببحث آلي، فراجعها على الكود وزوّد أي حاجة ناقصة (`PopupMenu`، صفحات من غير `Dialog`، إلخ). الشغل ما يخلصش غير لما كل سطر يتعلّم.

### التطبيق: الموبايل (الرقم = عدد أماكن فتح النوافذ في الملف)
- [ ] `AllRail.kt` (2): 🗑 مسح السجل، 🗑 شيل من السجل؟
- [ ] `AppearanceUi.kt` (1)
- [ ] `AudioBridge.kt` (2): 🔊 مصدر الصوت، ⏱ زمن التأخير
- [ ] `BottomNav.kt` (3): 📺 التلفزيون، 🎞 جودة يوتيوب العامة
- [ ] `Changelog.kt` (1): 📜 سجل التغييرات
- [ ] `ClipHistory.kt` (3): 🗑 مسح السجل
- [ ] `ControllerPad.kt` (7): 📡 ريموت IR احتياطي
- [ ] `CrashAct.kt` (1)
- [ ] `CrashLog.kt` (1): ⚠ التطبيق قفل المرة اللي فاتت
- [ ] `DlQuality.kt` (1)
- [ ] `DubUi.kt` (9): محرك ترجمة الدبلجة، صوت «، دمج «، افصل من هنا لآخر الفيديو
- [ ] `Dubber.kt` (2): تبديل صوت الدبلجة → ، 🎙 الجمل المدبلجة (
- [ ] `EndOverlay.kt` (2)
- [ ] `EngGemKeyBrowser.kt` (2)
- [ ] `EngGemKeyDialog.kt` (4)
- [ ] `EngGemSettings.kt` (1)
- [ ] `EngSysAsr.kt` (3): 🎙 الكلام في الفيديو بأي لغة؟، اللغة مش مدعومة، موديل اللغة مش منزّل
- [ ] `FileManager.kt` (13): إغلاق التبويب، إلى: ، ترتيب حسب، الفايل مانجر
- [ ] `FtPicker.kt` (2): ترتيب حسب، 📁 إرسال فولدر
- [ ] `FtUi.kt` (9): 🔗 اقتران مع ، ✏ اسم الجهاز، مسح السجل؟
- [ ] `FtWeb.kt` (1): 🍎 آيفون / أي جهاز بمتصفح
- [ ] `GhAudio.kt` (1): 🎧 باتش الصوت جاهز
- [ ] `GhCi.kt` (1): 📥 اللوج جاهز
- [ ] `Glass.kt` (9): تأكيد
- [ ] `HistRails.kt` (3)
- [ ] `HtmlUi.kt` (2)
- [ ] `IconPackUi.kt` (7): 📦 باك الأيقونات، ➕ استيراد باك أيقونات، ✅ اتستورد: ، ❌ الباك اترفض
- [ ] `InPlaceDl.kt` (2)
- [ ] `IrCatalogUi.kt` (3): اختار ريموت
- [ ] `IrProfilesUi.kt` (11): ⚙ إعدادات IR، ✏ تعديل، ربط الأزرار، زرار بديل
- [ ] `IrTv.kt` (5): 📡 ريموت IR، الماركة، الريموت
- [ ] `IrWizardUi.kt` (3): اختار الماركة
- [ ] `JbSheet.kt` (2)
- [ ] `JoyLayout.kt` (5): إضافة زرار — اختار القسم، الصق الشكل هنا، هل تريد الاسترجاع؟
- [ ] `KeyStatus.kt` (1)
- [ ] `LaneKeys.kt` (2)
- [ ] `LangPicker.kt` (2)
- [ ] `LibraryUi.kt` (13): 📊 إحصائيات المكتبة، 📈 إحصائيات المشاهدة، 🧹 فيديوهات مكررة، 🗑 مسح من المصطادة
- [ ] `LinkPhone.kt` (2): اختار لينك الفيديو للتلفزيون (، ⚠ مالقيتش لينك الفيديو
- [ ] `Links.kt` (1)
- [ ] `Lock.kt` (3): 👆 البصمة
- [ ] `LogArchiveUi.kt` (5): 🗑 حذف اللوج ده؟، 🗑 مسح كل السجل؟
- [ ] `Main.kt` (13): 🌙 ترجمة الفولدر في الخلفية، فيه طابور شغّال، آخر فيديو مش موجود، 📺 تشغّله على التلفزيون؟
- [ ] `MediaOps.kt` (6): 🗑 مسح الفولدر، 🗑 حذف الملف، ℹ تفاصيل الملف
- [ ] `MenuFx.kt` (1)
- [ ] `MobileDataGuard.kt` (2)
- [ ] `ModelCenterUi.kt` (10): 🔁 إعادة تحميل، ▶ جرّب: ، 🔁 من الأول، ⬆ تحديث
- [ ] `Mp3.kt` (1): 🎧 تحميل الصوت
- [ ] `MtFeed.kt` (1): 🔐 تسجيل دخول يوتيوب
- [ ] `MtYt.kt` (1): 📺 تثبيت الجودة للتلفزيون؟
- [ ] `MusicUi.kt` (15): ▲ الأخطاء (من الأحدث للأقدم)، ✏️ اسم الأغنية والفنان، 🔤 خط وحجم الكلمات، 🔎 مش عارف اسم الأغنية دي
- [ ] `MySetups.kt` (3): احفظ تركيبتي
- [ ] `NativeLibs.kt` (1)
- [ ] `NetLog.kt` (2): مسح لوج النت؟
- [ ] `NetStatsUi.kt` (5)
- [ ] `NvTrActions.kt` (5): 🎯 روح لوقت معيّن، 🔍 ابحث في الترجمة، 📖 وضع القراءة
- [ ] `Onboarding.kt` (1)
- [ ] `PermAsk.kt` (1)
- [ ] `PlayQueueUi.kt` (4): ➕ ضيفه لأنهي ليستة؟، 🗑 مسح الليستة كلها؟
- [ ] `PlayTarget.kt` (2): تشغّله فين؟، ⚠ ما اتبعتش للتلفزيون
- [ ] `Player.kt` (82): ⏩ سرعة التشغيل، 😴 مؤقت النوم، 🌐 مصادر الترجمة، 🌐 اختار الموقع
- [ ] `PlayerPad.kt` (7)
- [ ] `PlayersUi.kt` (1)
- [ ] `PlugKit.kt` (1)
- [ ] `PlyNvTr.kt` (2): 💬 الجمل (، 📜 اللوج
- [ ] `PromptsUi.kt` (4)
- [ ] `QueueUi.kt` (1)
- [ ] `SafeFolderUi.kt` (4)
- [ ] `Settings.kt` (4): ↩ رجّع الافتراضي
- [ ] `StatsUi.kt` (1)
- [ ] `SysAsr.kt` (1): تجربة التفريغ بخدمة النظام
- [ ] `Theme.kt` (1): 🎨 تصميم التطبيق
- [ ] `TrLaneUi.kt` (4)
- [ ] `TrLibUi.kt` (7): ↻ إعادة الترجمة، 🗑 حذف الترجمة، ✎ تعديل السطر — 
- [ ] `TrSheetUi.kt` (2)
- [ ] `TrWizard.kt` (2)
- [ ] `TransferUi.kt` (4): 📺 كود الاقتران، 🗑 حذف 
- [ ] `Upd.kt` (5): ⚠ في نسخة قديمة من التطبيق على الجهاز، ⬆ تحديث، ⬆ ثبّت التحديث، ⬆ التحديث نزل — تثبيت؟
- [ ] `UpdPage.kt` (1)
- [ ] `UpdateSheet.kt` (1)
- [ ] `VaultPin.kt` (2)
- [ ] `VideoPicker.kt` (2)
- [ ] `Xfer.kt` (3): 📥 اختار فولدر، 📥 اختار فيديو للتحميل
- [ ] `YtChannel.kt` (2)
- [ ] `YtCodeLogin.kt` (2)
- [ ] `YtNext.kt` (1)
- [ ] `YtProUi.kt` (21): 🚪 تسجيل الخروج، ⬇ اختار جودة التحميل، ⚙ إعدادات يوتيوب، 🎞 الجودة الافتراضية
- [ ] `YtWatch.kt` (8): ⏰ مؤقت النوم — التشغيل يقف لوحده

### التطبيق: التلفزيون
- [ ] `TvCrash.kt` (1): 📺 ده لوج التلفزيون
- [ ] `TvDl.kt` (1)
- [ ] `TvFiles.kt` (3)
- [ ] `TvFocus.kt` (2)
- [ ] `TvFolderCard.kt` (1)
- [ ] `TvHome.kt` (44): 🗑 مسح سجل المشاهدة، ✏️ إعادة تسمية، ➕ تابات القايمة الجانبية، 📲 اختار التطبيق
- [ ] `TvLink.kt` (1): ⬆ تحديث التلفزيون
- [ ] `TvLookPad.kt` (3): رجوع للافتراضي
- [ ] `TvModeFab.kt` (5): 📺 التلفزيون، 📺 وضع التلفزيون، 📺 كود الاقتران
- [ ] `TvPanic.kt` (1): 🚨 قفل طوارئ
- [ ] `TvPresets.kt` (3): 📤 اتصدّرت ، 📥 استيراد التركيبات، ❌ الملف مش تركيبات Joyboy
- [ ] `TvScrub.kt` (1)
- [ ] `TvSkinBrand.kt` (1)
- [ ] `TvSkinGlass.kt` (5): 🔔 الإشعار
- [ ] `TvSkinHub.kt` (3): 🔔 الإشعار
- [ ] `TvUpdate.kt` (5): ⬆ تحديث من الموبايل، ✅ التحديث موجود كامل، ⬇ تنزيل التحديث، 📱 ريموت الموبايل
- [ ] `TvWifi.kt` (2): 📶 الواي فاي

### المتصفح والتحميل (clint)
- [ ] `base/`: ClintActivity
- [ ] `blocker/`: WebsiteBlockerActivity، WebsiteBlockerScreen، WebsiteBlockerStatusDialogs
- [ ] `blocker/additional/`: AdditionalWebsitesActivity، AdditionalWebsitesScreen
- [ ] `bookmarks/`: BookmarksActivity، BookmarksFolderDialogs، BookmarksScreen
- [ ] `browser/`: MainActivity، MainScreen، WebAppActivity
- [ ] `browser/dialogs/`: ColorPickerDialog، CookiesControlDialog، CreateShortcutDialog، DateTimePickerDialog، HttpAuthDialog، HttpsOnlyDialog، JsDialog، PopupAlertDialog، RefreshLinkDialog، SelectPickerDialog، SslWarningDialog
- [ ] `browser/home/`: HomeTileDialogs
- [ ] `browser/sheets/`: ContentPreviewSheet، ImageLongPressSheet، LinkLongPressSheet، PreviewLinkLongPressSheet
- [ ] `browser/siteinfo/`: SiteInfoSheet
- [ ] `browser/webview/`: OpenInAppDialog
- [ ] `crash/`: CrashReportScreen
- [ ] `customtab/`: CustomTabActivity، CustomTabLauncherActivity
- [ ] `customtheme/`: CustomThemeEditorScreen، CustomThemesActivity، CustomThemesScreen
- [ ] `downloads/`: DownloadChangeSettingsDialog، DownloadConflictDialog، DownloadFolderActivity، DownloadItemSheet، DownloadManualDialog، DownloadPropertiesDialog، DownloadReceiverActivity، DownloadRenameDialog، DownloadRequestDialog، DownloadUpdateLinkDialog، DownloadsActivity، DownloadsScreen، StreamUpdateLinkDialog
- [ ] `downloads/mega/`: MegaDownloadDialog
- [ ] `grabber/`: GrabberActivity، GrabberItemSheet، GrabberScreen
- [ ] `history/`: HistoryActivity، HistoryScreen
- [ ] `lucky/`: LuckyPromptActivity
- [ ] `mediacapture/`: AudioPreviewDialog، MediaActionSheet، MediaCaptureDialog، SubtitlePreviewDialog، VideoPreviewActivity
- [ ] `parental/`: ParentalPasswordDialogs
- [ ] `privacy/`: AppLockActivity، DeleteBrowsingDataActivity، DeleteBrowsingDataScreen
- [ ] `profiles/`: ProfilePickerDialog، ProfilesActivity، ProfilesScreen
- [ ] `quiver/`: ManualFilterActivity، ManualFilterScreen، QuiverGuardActivity، QuiverGuardAddDialogs، QuiverGuardScreen، QuiverGuardStatusDialogs
- [ ] `settings/`: SettingsActivity
- [ ] `settings/about/`: AboutScreen
- [ ] `settings/accessibility/`: AccessibilityDialogs، AccessibilityScreen
- [ ] `settings/backuprestore/`: BackupRestoreScreen
- [ ] `settings/browser/`: BrowserSettingsDialogs، BrowserSettingsScreen، CustomEngineDialogs، HomepageLayoutDialogs، HomepageSettingsScreen، SuggestionsSettingsScreen، VideoPlayerSettingsScreen
- [ ] `settings/datasaver/`: DataSaverExceptionActivity، DataSaverScreen
- [ ] `settings/desktopmode/`: DesktopModeActivity
- [ ] `settings/downloads/`: DownloadAppearanceScreen، DownloadSettingsDialogs، DownloadSettingsScreen
- [ ] `settings/find/`: FindSettingsScreen
- [ ] `settings/lookandfeel/`: AppIconDialog، LookAndFeelDialogs، LookAndFeelScreen
- [ ] `settings/main/`: MainSettingsScreen
- [ ] `settings/menucustomization/`: MenuCustomizationActivity، MenuCustomizationScreen
- [ ] `settings/misc/`: MiscScreen
- [ ] `settings/parental/`: ParentalControlsScreen
- [ ] `settings/privacy/`: PrivacyProtectionDialogs، PrivacySettingsScreen
- [ ] `settings/quiverguardexception/`: QuiverGuardExceptionActivity
- [ ] `settings/shortcutmanager/`: ShortcutFolderDialogs، ShortcutIconEditorDialog، ShortcutManagerActivity، ShortcutManagerScreen، ShortcutSettingsActivity، ShortcutSettingsScreen
- [ ] `settings/site/`: SiteListDialogs، SiteListScreen، SiteSettingsScreen
- [ ] `settings/sitepermissions/`: SitePermissionActivity
- [ ] `settings/supportclint/`: SupportClintActivity، SupportClintScreen
- [ ] `settings/toolbarcustomization/`: ToolbarCustomizationActivity، ToolbarCustomizationScreen
- [ ] `settings/translations/`: TranslationsSettingsScreen
- [ ] `settings/update/`: UpdateSettingsScreen
- [ ] `settings/webtheme/`: WebThemeActivity
- [ ] `setup/`: SetupActivity، SetupScreen
- [ ] `shortcuts/`: ShareToWebAppActivity، ShortcutLaunchActivity
- [ ] `tabs/`: RecentlyClosedSheet، TabMenuScreen
- [ ] `ui/`: ClintDialog، ConfirmDialogHostActivity، CustomSearchEngineDialog، OverlayHostActivity، WebPermissionDialog
- [ ] `ui/listscreen/`: ConfirmDialog
- [ ] `ui/status/`: StatusDialogs
- [ ] `update/`: UpdateFlowDialogs
- [ ] `userscripts/`: UserScriptAddDialogs، UserScriptEditorActivity، UserScriptEditorScreen، UserScriptInstallPromptDialog، UserScriptsActivity، UserScriptsScreen
