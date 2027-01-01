# JOYBOY_FEATURE_REGISTRY

> جرد الميزات بحالتها. **قاعدة الحالة:** مفيش ميزة تتعلّم `VERIFIED — FUNCTIONAL` من غير مسار كامل متجرّب.
> في الشجرة دي مفيش جهاز ولا إيموليتور ولا اختبارات آلية بتحاكي المستخدم → **مفيش صف واحد هنا `VERIFIED — FUNCTIONAL`**.
> اللي بيعدّي هو الكومبايل (CI) + 5 بوابات ثابتة. أي حاجة كودها موجود ومترابط = `IMPLEMENTED — NOT VERIFIED`.
> **[دليل]** = ملف/سطر مقروء · **[استنتاج]** = تفسير مني.
> آخر تحديث: 2026-12-11 · الكوميت `7806330`.
>
> ملاحظة على التغطية: المشروع فيه **462 `object` و323 `class`** في 410 ملف؛ الجرد ده بيغطي **الميزات اللي المستخدم بيشوفها والمسارات الكبيرة**، مش كل موديول داخلي.

## الحالات

| الرمز | المعنى |
|---|---|
| `NI` | NOT IMPLEMENTED |
| `INV` | IMPLEMENTED — NOT VERIFIED |
| `VF` | VERIFIED — FUNCTIONAL |
| `PF` | PARTIALLY FUNCTIONAL |
| `BR` | BROKEN |
| `DEP` | DEPRECATED |

---

## A. التنقل والشاشة الأم

| ID | الميزة | الملفات | الاعتماديات | الحالة | ملاحظة/دليل |
|---|---|---|---|---|---|
| NAV-01 | الشريط السفلي والتبويبات (0 فيديوهات · 1 موسيقى · 4 يوتيوب · 5 مهام · 7 إعدادات · 2 متصفح · 3 ملفات · 20 سجل) | `BottomNav.kt`, `Main.kt`, `NavAnim.kt`, `NavOrigin.kt` | `LibraryUi`, `MusicUi`, `YtProUi`, `TaskCenter`, `Settings` | INV | التبويبات بتتبني مرة وتتخبّى/تظهر بـ`visibility` [دليل: `Main.kt` 825-870] |
| NAV-02 | انتقالات التبويبات + «تقليل الحركة» | `Motion.kt`, `Skin.kt`, `NavAnim.kt` | `Cfg("anim_tabs")`, `Cfg("reduce_motion")` | INV | `Motion.tabEnter` بيستخدم `Skins.dur(280)` [دليل: `Motion.kt` 121-129] |
| NAV-03 | تبويب داخل يوتيوب (رئيسية/اشتراكات/أنا = 9/10/11) | `YtProUi.kt`, `YtWatch.kt`, `YtChannel.kt`, `BottomNav.kt` | MeeTube (`MtYt`, `MtFeed`) | INV | [دليل: `BottomNav.kt` 42] |
| NAV-04 | الرجوع لآخر صفحة/تبويب | `NavOrigin.kt`, `Main.kt` (`tabBeforeSettings`, `musicReturnTab`) | — | INV | [دليل: `Main.kt` 109, 777] |
| NAV-05 | كبسولة ⚙️ العايمة (إعدادات الصفحة) | `PageSettings.kt` (`PageGear`) | `Settings`, `MtFloat` | INV | [دليل: `PageSettings.kt` 20-30] |

## B. المكتبة والفيديوهات

| ID | الميزة | الملفات | الاعتماديات | الحالة | ملاحظة |
|---|---|---|---|---|---|
| LIB-01 | فحص مكتبة الفيديوهات المحلية (MediaStore) + فهرس على الديسك | `VideoScan.kt` (`object Thumbs` جواه), `LocalLibrary` | صلاحية `READ_MEDIA_*` | INV | `LocalLibrary.cached()` بيرجّع آخر فهرس ثم فحص في الخلفية [دليل: `LibraryBackend.kt`] |
| LIB-02 | قايمة/شبكة + فولدرات + بحث | `LibraryUi.kt` (146KB) | `VideoLib`, `VideoScan` | INV | — |
| LIB-03 | مصغّرات الفيديو + أغلفة الأغاني (embedded art) | `VideoScan.kt` (`Thumbs.load(audio)` → `MediaMetadataRetriever.embeddedPicture`) | — | INV | [دليل: `VideoScan.kt` ~139-160] |
| LIB-04 | تحديد متعدد + عمليات (تسمية/نقل/حذف/مشاركة/تفاصيل) | `LibraryUi.kt`, `ops` في `Main.kt` | `FmUtil`, `FileCatalog` | INV | — |
| LIB-05 | إخفاء فيديو بقفل (نمط/بصمة) | `LockCore`, `lk.gate` | `LockCore` | INV | [دليل: `Main.kt` 782 `music.lib.gate`] |
| LIB-06 | مفضلة/تقييم/جديد | `LibraryUi.kt` (`favs`, `rates`, `newKeys`) | `Cfg` | INV | — |
| LIB-07 | آخر المشغّلة + استئناف من مكان التوقف | `Recents.kt` (`keyOf/dedupe/loadAll`), `PlayerLogic` | `Cfg("lastpos")` | PF | إصلاح التكرار بمفتاح ثابت (v1868) مبني على id/uri؛ **صفّين من مصدرين مختلفين (ملف محلي + لينك) لسه ممكن يتكرروا** [استنتاج من `Recents.keyOf`] |
| LIB-08 | مجلد «الفيديوهات المصطادة» + مجلد الترجمة بالخلفية كصفوف | `LibraryUi.kt` (`webFolder`, `bgFolder`), `BgJobs` | `WebVideos`, `BgJobs` | INV | — |

## C. المشغّل

| ID | الميزة | الملفات | الاعتماديات | الحالة | ملاحظة |
|---|---|---|---|---|---|
| PLY-01 | تشغيل فيديو محلي (Media3/ExoPlayer حسب الكود) | `Player.kt` (918KB), `PlayerActivity`, `PlayerLogic` | `PlayTarget` | INV | مفيش تشغيل متجرّب |
| PLY-02 | تشغيل يوتيوب أونلاين + استخراج الروابط | `PlayerYtActivity`, `MtYt.kt` (`video()`), `YtAudio` | MeeTube | INV | — |
| PLY-03 | **بث مباشر (live):** HLS manifest + رسالة فشل واضحة | `MtYt.kt` (`Got.live`), `Player.kt` (`liveSrc`, `liveFailed`) | — | INV | جديد v1868؛ الحالة بتفرّق بين live وعادي [دليل: `MtYt.kt`/`Player.kt` بعد v1868] |
| PLY-04 | الترجمة أثناء التشغيل (عرض/تأخير/حجم/خط) | `Player.kt`, `SubStyle.kt`, `EngineRegistry` | محركات الترجمة | INV | — |
| PLY-05 | أزرار المشغّل (تشغيل/seek/سرعة/جودة/حجم/PiP/fullscreen) | `Player.kt`, `PlayerRail.kt`, `PlayerPad.kt`, `OrbPlayer.kt` | — | INV | — |
| PLY-06 | تحويل فيديو ← صوت (`MusicEngine.play(startMs=)`) | `MusicService.kt`, `Main.kt` | `MusicEngine` | INV | [دليل: تعليق v343] |
| PLY-07 | وضع التلفزيون/الإرسال للتلفزيون | `PlayTarget`, `TvDl`, `SendToTvActivity`, `CastFg` | `RemoteService` | INV | — |

## D. الموسيقى

| ID | الميزة | الملفات | الاعتماديات | الحالة | ملاحظة |
|---|---|---|---|---|---|
| MUS-01 | محرك مركزي واحد (queue/idx/isPlaying/listeners) | `MusicService.kt` (`object MusicEngine`) | `MediaPlayer` | INV | [دليل: `MusicService.kt`] |
| MUS-02 | خدمة خلفية + إشعار + MediaSession | `MusicService.kt` | `TrackMeta.coverBitmap` | INV | [دليل: `MusicService.build()`] |
| MUS-03 | **زرار تشغيل/إيقاف في صف الأغنية** | `LibraryUi.kt` (`VH.play`, `GlyphBtn`) | `MusicEngine` | INV | جديد v1869 — الكود مترابط، **مش متجرّب على جهاز** |
| MUS-04 | تمييز الأغنية النشطة من الحالة المركزية | `LibraryUi.kt` (`nowPlaying` من `MusicEngine.current`) | `MusicEngine.listeners` → `refreshRows()` | INV | جديد v1869 |
| MUS-05 | الميني بلاير (غلاف/اسم/فنان/▶⏸/⏭/فتح المشغّل) | `MusicUi.kt` (`miniBar`, `liftMini`) | `MtFloat.chromeBottom` | INV | موجود من قبل v1869 [دليل: `MusicUi.kt` 1507-1524] |
| MUS-06 | المشغّل الكامل (دايرة/كلمات/إيكولايزر/طابور/بلاي ليست) | `MusicUi.kt`, `OrbPlayer.kt`, `EqView`, `Lyrics` | `LyricsApi`, `TrackMeta` | INV | — |
| MUS-07 | أغلفة من metadata (embedded/ملف/TrackMeta) | `MusicUi.kt` (`artCache`, `ensureArt`), `TrackMeta`, `VideoScan.Thumbs` | — | INV | — |
| MUS-08 | ⚙ صفحة الموسيقى = إعدادات الموسيقى | `Main.kt` (`music.lib.onSettings`), `PageSettings.MUSIC` | `Settings` | INV | اتصلح v1869 (كان بيفتح الإعدادات العامة) |
| MUS-09 | تشغيل صوت يوتيوب (بحث/مقترحات) | `MusicUi.kt` (`playYtAudio`), `YtAudio` | MeeTube | INV | — |
| MUS-10 | كلمات + ترجمة الكلمات | `Lyrics.kt`, `LyricsApi`, `Karaoke`, `KaraokeTool` | محركات الترجمة | INV | — |
| MUS-11 | قوايم تشغيل محلية | `MusicUi.kt` (`loadPls/savePls`, `mus_playlists`) | `Cfg` | INV | — |

## E. يوتيوب

| ID | الميزة | الملفات | الحالة | ملاحظة |
|---|---|---|---|---|
| YT-01 | تصفح/بحث/مشاهدة داخل التطبيق | `YtProUi.kt` (225KB), `YtWatch.kt`, `MtYt`, `MtFeed` | INV | — |
| YT-02 | اشتراكات/قنوات/حساب | `YtChannel.kt`, `YtSkin.kt`, `YtCodeLogin` | INV | — |
| YT-03 | تحميل فيديو/صوت | `Downloader.kt`, `InPlaceDl`, `DlQuality`, `DlHistory` | INV | — |
| YT-04 | لوحة «التالي» (شاهد أيضاً/اشتراكاتك/أكمل) | `YtNext`, `Player.kt` | INV | اتصلحت في v1867 (حسب `STATUS.txt`) |

## F. المتصفح

| ID | الميزة | الملفات | الحالة | ملاحظة |
|---|---|---|---|---|
| BR-01 | متصفح WebView بتبويبات + بحث | `Browser.kt` (280KB), `BrSet`, `BrowserStore` | INV | — |
| BR-02 | تصفح متخفي (خصوصية) بقفل | `Browser.kt` (`privLook`, `privLocked`), `LockCore` | INV | لونه بقى من هوية البرنامج v1869 |
| BR-03 | مانع إعلانات | `AdBlock` + `assets/ad_hosts.txt` | INV | — |
| BR-04 | التقاط فيديو من الصفحة + كشف صفحات فيديو | `PageScan`, `LinkWatch`, `LinkWatchService` | INV | — |

## G. التحميل والمهام والتحديث

| ID | الميزة | الملفات | الحالة | ملاحظة |
|---|---|---|---|---|
| DL-01 | مركز التحميل (طابور/تقدم/إيقاف) | `TaskCenter`, `TaskService`, `BgJobs`, `TasksWidget` | INV | — |
| DL-02 | ترجمة في الخلفية | `BgService`, `BgJobs`, `Player.kt` (طابور) | INV | — |
| DL-03 | تحديث التطبيق | `UpdDlService`, `Changelog`, `ApkServe` | INV | التلفزيون مالوش تحديث تلقائي [قاعدة علي] |
| DL-04 | نقل ملفات بين الأجهزة | `FileTransferActivity`, `Ft*` (20+ object), `TransferActivity` | INV | — |

## H. التلفزيون والريموت و IR

| ID | الميزة | الملفات | الحالة | ملاحظة |
|---|---|---|---|---|
| TV-01 | واجهة التلفزيون الرئيسية | `TvActivity`, `TvHome.kt` (257KB), `TvTiles`, `TvFocus` | INV | — |
| TV-02 | سكينات/أشكال التلفزيون | `TvSkin*`, `TvLookPad`, `TvModeFab` | INV | ألوانها اتسابت زي ما هي v1869 (نظام شكل منفصل) |
| TV-03 | ريموت عبر الشبكة | `RemoteService`, `RemoteClient`, `RemoteRouter`, `Cmds`, `ControllerPad` | INV | — |
| TV-04 | ريموت IR (توليد أكواد + كتالوج ماركات) | `IrTv`, `IrRemoteView`, `IrCatalogUi`, `IrWizardUi`, `IrProfilesUi`, `assets/irdb_*.txt` | INV | ألوان ماركات/أزرار الريموت الملوّنة اتسابت (دلالة) |
| TV-05 | إرسال/سحب ملفات للتلفزيون | `SendToTvActivity`, `TvDl`, `TvFilesActivity`, `TvAccessService` | INV | — |

## I. الإعدادات والنظام

| ID | الميزة | الملفات | الحالة | ملاحظة |
|---|---|---|---|---|
| SET-01 | إعدادات شاملة (أقسام: ترجمة/مفاتيح/يوتيوب/مشغّل/شكل/موسيقى/متصفح/التقاط/تلفزيون/مظهر/عام) | `Settings.kt`, `SettingsTabs`, `PageSettings` | INV | [دليل: `Settings.kt` 24-35] |
| SET-02 | إعدادات صفحة مفلترة (⚙️) | `PageSettings` | INV | — |
| SET-03 | المظهر: الثيم/التصميم/اللون/تقليل الحركة | `Theme.kt`, `Design`, `JT` | INV | v1869: هوية واحدة + `reduce_motion` بقى يحكم كل الحركة |
| SET-04 | مركز الموديل (تنزيل/تجربة موديلات) | `ModelCenterUi.kt`, `ModelDl`, `ModelTry`, `Models` | INV | — |
| SET-05 | صيانة/فحص التطبيقات (Care*) | `CareKit.kt`, `Care*` (12 object) | INV | — |
| SET-06 | نسخ احتياطي/استرجاع | `Backup`, `BackupCodec`, `HistBackup`, `LearnBackup` | INV | — |
| SET-07 | سجل اللوجات | `LogStore`, `LogArchive`, `LogZip`, `NoticeLog` | INV | — |

## J. الصلاة والودجتس

| ID | الميزة | الملفات | الحالة | ملاحظة |
|---|---|---|---|---|
| PR-01 | مواقيت الصلاة + إشعارات | `PrayerTimes`, `PrayerCard`, `PrayerWidget` | INV | ألوان الودجت بقت من الهوية v1869 |
| PR-02 | 6 ودجتس (Live/Song/Prayer/Music/Tasks/Actions) | `*Widget.kt` | INV | — |

## K. المحذوف (DEP)

| ID | الميزة | الحالة | دليل |
|---|---|---|---|
| DEP-01 | الدبلجة/Piper/الهجين | DEP | `deleted_features.txt` (v1710) |
| DEP-02 | OCR بكل أنواعه | DEP | `deleted_features.txt` (v1759) |
| DEP-03 | تبويب فيسبوك | DEP | `deleted_features.txt` (v1857) |
| DEP-04 | أشكال تصميم فانيلا/مودرن | DEP | `Design` = CLASSIC/MATERIAL بس |
| DEP-05 | دالة VAD الميتة | DEP | `deleted_features.txt` (v1694) |

---

## خلاصة الحالات

- `VF`: **0** — مفيش أي ميزة اتعمل عليها تجربة مسار كامل في الشجرة دي.
- `INV`: كل ما فوق تقريبًا.
- `PF`: `LIB-07` (تكرار «آخر المشغّلة» بين مصادر مختلفة).
- `DEP`: 5 بنود.
- `BR`: **0 مؤكد** — أي باگ معروف مسجّل في `JOYBOY_KNOWN_ISSUES.md` مش هنا.

---

## L. دليل `file:line` للبنود الحرجة

| ID | المسار الحقيقي في الكود |
|---|---|
| MUS-01/02 | `MusicService.kt:29` (`object MusicEngine`) · `:150` (`current`) · `:152` (`isPlaying`) · `:168` (`changed`) · `:193` (`play`) · `:273` (`step`) · `:304` (`toggle`) · `:314` (`pause`) · `:328` (`class MusicService`) · `:385` (`build()` الإشعار) |
| MUS-03 | `LibraryUi.kt:1424` (`VH.play`) · `:1453` (إنشاء `GlyphBtn`) · `:1463` (إضافته للكارت) · `:1590` (حساب `nowPlaying`) · `:1593` (إظهار) · `:1595` (الـhandler) |
| MUS-04 | `LibraryUi.kt:1590` + `LibraryUi.kt:122` (`refreshRows`) + `MusicUi.kt:1545` (تسجيل المستمع) |
| MUS-05 | `MusicUi.kt:163` (miniBar) · `:1517-1519` (الأزرار) · `:1291` (`paintMini`) · `:1294` (`liftMini`) |
| MUS-07 | `MusicUi.kt:1264` (`playFrom`) · `MusicUi.kt:1285` (`paint`) · أغلفة: `VideoScan.kt` (`object Thumbs`, `Thumbs.load(audio)`) |
| MUS-08 | `Main.kt:781` · `PageSettings.kt:22` |
| SET-03 | `Theme.kt:13/17/81/95/147/166` · `JoyTokens.kt:11-49` · `Skin.kt:17` |
| NAV-01/02 | `Main.kt:85` (`curTab`) · `:825` (`showTabFn`) · `:869` (`navPickFn`) · `Motion.kt:121` |
| LIB-07 | `Recents.kt` (`keyOf`/`dedupe`/`loadAll`) |
| ENG | `EngineRegistry.kt:16/19` |

> أي بند في الجداول فوق من غير `file:line` هنا: اتقال من اسم الملف/الوظيفة بس — يتعامل كـ«مصدره ملف مش سطر»، وده أقل درجة من الدليل.

---

# المرحلة 2 — خريطة التحقق الوظيفي (7 مستويات)

> التعريفات المستخدمة حرفيًا: `UI ONLY` = الواجهة بترسم بس · `LOGIC IMPLEMENTED` = المسار المنطقي موجود ومتسق في القراءة · `INTEGRATION IMPLEMENTED` = سلسلة النداء بين وحدتين+ متتبعة بـ`file:line` · `AUTOMATED TESTED` = مغطّى باختبار آلي بينفّذ · `END-TO-END VERIFIED` = مسار كامل متجرّب · `REAL DEVICE VERIFIED` = على جهاز · `NOT VERIFIED` = مش معروف.
> **مفيش صف في المستويات التلاتة الأخيرة.** أي «تحقق» هنا = قراءة كود + بوابات ثابتة، مش تشغيل.

| الميزة | المستوى | السلسلة المتتبعة | الدليل الناقص بالظبط |
|---|---|---|---|
| تشغيل/إيقاف من صف الأغنية | INTEGRATION IMPLEMENTED | `LibraryUi.kt:1595` → `MusicService.kt:304` → `:314/:305` → `:168` → `MusicUi.kt:1545` → `:1285/:1291` | تشغيل فعلي على جهاز: الصوت، تبديل الأيقونة، تحديث الصف |
| تمييز الأغنية النشطة | INTEGRATION IMPLEMENTED | `LibraryUi.kt:1590` + `:122` | نفس اللي فوق + سكرول طويل (إعادة استخدام الصفوف) |
| الميني بلاير | INTEGRATION IMPLEMENTED | `MusicUi.kt:163/1517/1518/1519/1294` | موضعه فوق الكروم على أجهزة مختلفة |
| ⚙ إعدادات الموسيقى | INTEGRATION IMPLEMENTED | `Main.kt:781` → `PageSettings.kt:22` | فتح الشيت فعليًا والرجوع |
| أغلفة الأغاني | LOGIC IMPLEMENTED | `VideoScan.kt` (`Thumbs.load(audio)` → `embeddedPicture`) + `MusicUi` `artCache` | صورة حقيقية لملف فيه embedded art |
| الهوية (ألوان/توكنز) | LOGIC IMPLEMENTED | `Theme.kt:166` + `JT.*` + 32 ملف بيقرا `th.*` | أي معاينة بصرية (مفيش screenshot ولا جهاز) |
| الحركة | INTEGRATION IMPLEMENTED | كل `.setDuration(Skins.dur())` → `Skin.kt:17` → `JoyTokens.kt:46` | إحساس الحركة على جهاز + `reduce_motion` شغال |
| التقاط الميديا من المتصفح | LOGIC IMPLEMENTED | `Browser.kt:888/900` → `addFound` → `:2259/3053` | نتيجة حقيقية من موقع حقيقي |
| تحديث التطبيق | INTEGRATION IMPLEMENTED | `Upd.kt:65` (API) → `UpdDlService.kt` (foreground + `Upd.svcState()`) → `Upd.kt:265` `installPrompt` | تنزيل + تثبيت فعلي (محتاج جهاز) |
| تحديث التلفزيون | LOGIC IMPLEMENTED | `TvUpdate.kt:300` `doInstall` (FileProvider + ACTION_VIEW) + `RemoteClient.kt:671` (خدمة APK) | تلفزيون حقيقي |
| ريموت/تلفزيون | LOGIC IMPLEMENTED | `RemoteClient.kt:510/533` → `RemoteService` | جهازين على نفس الشبكة |
| IR | LOGIC IMPLEMENTED | `IrWizardUi` → `IrTv` (توليد) | جهاز حقيقي يستقبل الكود |
| محركات الترجمة | INTEGRATION IMPLEMENTED (على مستوى التسجيل) | `EngineRegistry.kt:16/19` → `EnginePlug.createSession` | تنفيذ محرك فعلي (وكيل تاني بيغطي الـ47 ملف) |
| فحص المكتبة | LOGIC IMPLEMENTED | `LocalLibrary.load` → `VideoScan.scan` → `Thumbs` | مكتبة حقيقية + صلاحيات |
| محرك الموسيقى المركزي | INTEGRATION IMPLEMENTED | `MusicService.kt:29/150/152/168/193/273/304` | صوت فعلي + شاشة مقفولة + سماعة |
| البوابات الثابتة (5) | **AUTOMATED TESTED (ساكن)** | `dev-tests/check_*.sh` | مفيش — دي الوحيدة اللي بتتنفّذ فعلًا |

## قاعدة الاستخدام
أي حد يقرا الجدول ده لازم يعرف: **INTEGRATION IMPLEMENTED ≠ شغّال**. معناها إن السلسلة مقروءة ومتسقة، والخطوة الجاية الوحيدة اللي تحوّلها لـ`END-TO-END VERIFIED` هي تشغيل على جهاز.

---

# المرحلة 4 — محركات الترجمة و`Player.kt` (تدقيق وكيل مستقل + تحقق موضعي)

> **مصدر الأرقام:** تدقيق وكيل مستقل على نفس الكوميت `7806330` (ملف `player-engines-audit-60104ed5.md`)، وعيّنة تحقق موضعي عملتها بنفسي (معلّمة **[تحققت]**).
> **تصحيح للجرد السابق:** المحركات **23 ملف `Eng*.kt`** + **6 عقود `Engine*.kt`** = **29**، مش 47. (47 كانت عدد **ملفات بتشير** لرمز `EngineRegistry`، مش عدد ملفات المحركات.) **[تحققت]**: `ls Eng*.kt | wc -l` = 29 (23 محرك + 6 عقود).

## جرد المحركات

| المحرك | id | الملفات (أسطر) | المدخل | المخرج | حالة الجرد |
|---|---|---|---|---|---|
| جيميناي | `gemini` | EngGemEngine(3328) · Api(367) · Prompts(791) · Fast(698) · Settings(273) · Plug(162) · KeyDialog(154) · Pipe(143) · Local(127) · Pool(124) · KeyBrowser(91) · Models(53) · KeyModes(52) · Keys(41) · Quota(29) · Llm(26) | صوت + صورة + نص | `EngineBackend` + `BalancedRun` + `EngineLlm` | INV |
| جروك | `groq` | EngGroqPlug(182) · EngGroqApi(182) | WAV | `SimpleEngine` | INV |
| سينس فويس | `sense` | EngSenseVoice(192) | WAV | `SimpleEngine` + `TrRouter` | INV |
| قراءة الهاردسب | `frametext` | EngFrameText(265) | صورة | `EngineLlm` | INV |
| PP-OCR | `paddle` | EngPaddle(120) · EngPaddleRun(372) | صورة | `EngineLlm` | INV |
| إيكو (تجريبي) | `echo` | EngEcho(82) | — | `EchoSession` فاضية | INV (مخفي إلا `dev_engines=1`) |

**عقود:** `EngineApi.kt` · `EngineBackend.kt` · `EngineCfg.kt` · `EngineKeyUi.kt` · `EngineList.kt` (نقطة التسجيل الوحيدة، `:9-19`) · `EngineRegistry.kt`.
**حماية موجودة:** `check_engine_boundaries.sh` (بوابة) + job `no-gemini` في CI (بيمسح `EngGem*.kt` ويبني — والبيلد بيعتمد عليه) + `EngineIsolationJUnit` (بيشتغل في CI: هجرة إعدادات، عزل مفاتيح، منع الرجوع الصامت، وسم `[id]`) — **لكن** الاختبار بيستخدم `EchoSession` مش جلسات حقيقية.

## جرد `Player.kt`

| البند | القيمة | الدليل |
|---|---|---|
| الأسطر | **11,083** | `wc -l` |
| الحجم | 940,071 بايت | `ls -l` |
| دوال | **852** تعريف `fun` | عدّ |
| حقول على مستوى الكلاس | **404** | عدّ |
| مسؤوليات | **12** (تشغيل، تلفزيون، ريموت، شيتات ترجمة، أدوات تعلّم، PiP، تحميل، نهاية الفيديو، مفاتيح، وضع بصري، سحب تصغير، اختيار محرك) | تدقيق الوكيل |
| `onSaveInstanceState` | **مفيش خالص** — الاعتماد على `lastpos` + `recent.json` + ملف المحرك | تدقيق الوكيل |
| الدوران | مش بيعيد الإنشاء (`android:configChanges` في المانيفست) | تدقيق الوكيل |

## مقاطع `Player.kt` اللي اتقرأت فعليًا
**≈2,210 سطر (≈20%)** قراءة كاملة: الرأس/companion 1–220 · شاشة الترجمة 2766–3050 · بوابة البدء 3040–3250 · سوفت صب 1514–1560 · إشعار/ريموت 2594–2680 · onNewIntent/onCreate 6530–6800 · نهاية onCreate 7900–7935 و8055–8100 · buildPlayer/startYtPend/startEngine/initEngine 8100–8720 · step/seek/swap/toggle 8980–9100 · PiP 9460–9532 · onActivityResult 9600–9706 · دورة الحياة 10940–11083.
**الباقي (≈8,870 سطر) اتفحص بالجريب المستهدف بس** — مسجّل كـ**فحص ناقص**، مش «مقروء».
