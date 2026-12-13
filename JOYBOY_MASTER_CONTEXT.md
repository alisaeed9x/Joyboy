# JOYBOY_MASTER_CONTEXT

> ملف سياق دائم. مكتوب من فحص الكود الفعلي في الشجرة (الكوميت `7806330`)، مش من ذاكرة محادثات.
> كل بند مكتوب جانبه **[دليل]** = مقروء من الكود/المانيفست/الملفات، أو **[استنتاج]** = تفسير منّي لسلوك مش متأكد منه من غير تجربة.
> آخر تحديث: 2026-12-11 · المصدر: `app/src/main/java/com/tttt/subtitler` (410 ملف `.kt` + 19 `.java`)، `AndroidManifest.xml`، `dev-tests/`، ملفات الجذر.

## 1. هوية المشروع

- تطبيق أندرويد أصلي (Kotlin/Java + WebView)، package: `com.tttt.subtitler`، الاسم التجاري Joyboy. [دليل: `app/build.gradle` + المانيفست]
- المالك: علي (مش مبرمج؛ بيتكلم مصري؛ عايز تنفيذ مباشر ورجوع أقل للأسئلة). [دليل: `AI_GUIDE.md`]
- الريبو: `https://github.com/alisaeed9x/Joyboy` · الفرع الرئيسي `main` · Claude على `claude/<area>`، Instinct على `main`. [دليل: `CLAUDE.md`]
- البيلد والتوزيع: GitHub Actions تبني APK لكل معمارية + universal وتنشر Release باسم `build-<run_number>` مع versionName مشتق من أعلى `CHANGES_vNNNN.md`. [دليل: `.github/workflows/build.yml` سطر 174 وما بعده]
- **قيود:** نسخة git المحلية عندي **shallow** (`git rev-parse --is-shallow-repository` = true، 7 كوميتات محلية) → **تاريخ المشروع الكامل غير متاح محليًا**، فأي كلام عن تاريخ قديم في الملفات دي مصدره `STATUS.txt` / `CHANGES_v*.md` / `docs/` مش git.

## 2. بنية الريبو

| المسار | إيه فيه | دليل |
|---|---|---|
| `app/src/main/java/com/tttt/subtitler/` | **كل** كود التطبيق (410 `.kt` + 19 `.java`) في package واحد — مفيش تقسيم موديولات | عدّ الملفات |
| `app/src/main/assets/` | أصول: `ad_hosts.txt` (5.1MB) · `irdb_*.txt` (قواعد أكواد ريموت) · `fonts/` (خطوط عربية) | `ls` |
| `app/src/main/res/` | موارد أندرويد | `ls` |
| `meetube/` | مكتبة MeeTube (محرك يوتيوب/واجهة) — ممنوع تتعدّل إلا بطلب صريح | `AI_GUIDE.md` |
| `plugin-aniyomi/`, `plugins/`, `skipii/` | بلجنات منفصلة بمشروع Gradle خاص | `settings.gradle.kts` |
| `desktop/`, `tools/` | أدوات جانبية | `ls` |
| `dev-tests/` | بوابات ثابتة + أدوات اختبار | `ls dev-tests` |
| `docs/` | توثيق المعمارية والخطط والملفات الحية | `find docs` |
| `CHANGES_vNNNN.md` (≈900 ملف) | changelog لكل نسخة | `ls CHANGES_v*.md | wc -l` |

## 3. نقاط الدخول (المكوّنات المعلنة في المانيفست)

**18 Activity** [دليل: `AndroidManifest.xml`]
`CrashAct` · `MainActivity` (الشاشة الأم) · `LaunchBrowserActivity` · `LaunchYoutubeActivity` · `BrowserActivity` · `PlayerActivity` (المشغّل العام) · `PlayerYtActivity` (مشغّل يوتيوب) · `TvActivity` + `TvHomeAlias` (واجهة التلفزيون) · `FileTransferActivity` · `TransferActivity` · `TvFilesActivity` · `FileManagerActivity` · `LiveRequestActivity` · `AbAskActivity` · `SongRequestActivity` · `LaunchRemoteActivity` · `SendToTvActivity`

**17 Service** [دليل: المانيفست]
`AbSendService` · `AbRecvService` · `LiveCaptionService` · `BgService` · `SongCatchService` · `SongNotifListener` (NotificationListener) · `YtFeedJob` · `GhCiJob` · `MusicService` (foreground + MediaSession) · `CastFg` · `UpdDlService` (تنزيل التحديثات) · `TaskService` · `RemoteService` (ريموت التلفزيون) · `TvAccessService` · `LinkWatchService` · `KeepAliveService` · `ClipOverlayService`

**7 Receiver** (كلهم widgets + boot): `LiveWidget` · `SongWidget` · `PrayerWidget` · `MusicWidget` · `TasksWidget` · `ActionsWidget` · `BootReceiver`
**1 Provider**: `FmFileProvider`

## 4. المعمارية الفعلية (بالطبقات)

### 4.1 الواجهة
- **مفيش Jetpack Compose**؛ كل الواجهات Views مبنية بالكود. [دليل: `build.gradle` + شكل الملفات]
- الشاشة الأم `MainActivity` (199KB) بتبني التبويبات مرة واحدة وتخبّي/تظهر (مش إعادة إنشاء) — `lib.root`, `musicUi.root`, `ytUi.root`, `tasksUi.root`, `settingsHostRef` بـ`visibility`. [دليل: `Main.kt` ~825-870]
- التنقل: `BottomNav` + `NavAnim` + `NavOrigin` + `NavCustom` + `NavSnap` + `NavLoadBar`. أرقام التبويبات: 0 فيديوهات · 1 موسيقى · 4 يوتيوب · 5 المهام/مركز التحميل · 7 الإعدادات · 2 المتصفح · 3 الملفات · 20 السجل · ويوتيوب جوّه 9/10/11 (الرئيسية/الاشتراكات/أنا). [دليل: `BottomNav.kt` 35/42 + `Main.kt`]
- الشاشات الرئيسية: `LibraryUi` (فيديوهات وموسيقى بنفس الكلاس بفلاج `audio`) · `MusicUi` · `YtProUi`/`YtWatch`/`YtChannel` · `Browser` · `TvHome` · `ControllerPad`/`PlayerPad` (ريموت) · `ModelCenterUi` · `PageSettings`/`Settings`.

### 4.2 نظام التصميم
- `Theme`/`Themes.current()` = الثيم الوحيد؛ `MeeRes` بيقرا موارد MeeTube بالاسم. `Design` = مفتاح شكل (`CLASSIC` / `MATERIAL`) + ألوان أكسنت + `mint()/violet()`.
- **جديد v1869/v1870:** `JoyTokens.kt` (`JT`) = مصدر واحد للألوان/المسافات/الأنصاف/الشفافية/مدد الحركة + `JT.reduce()`؛ `Themes.current()` بيرجّع هوية AMOLED/كريمي في الوضع الداكن لكل الأوضاع؛ `Theme.progress` مابقاش سيان.
- الزجاج والكروم العايم: `Glass`, `MtGlass`, `MtGlassView`, `MtFloat` (`chromeBottom` = مالك واحد لارتفاع الكروم السفلي), `PageGear` (كبسولة ⚙️), `MtHeader`, `MtLook`, `MtSkin`.
- الحركة: `Motion` + `Skins.dur()` (كل المدد بتعدّي منه وبيحترم `reduce_motion`) + `NavAnim` + `CareMotion`.

### 4.3 التشغيل
- **فيديو:** `PlayerActivity` (المشغّل، `Player.kt` = 918KB) + `PlayerYtActivity` + `PlayTarget` (بيوجّه التشغيل) + `PlayerLogic` + `PlayerRail`/`PlayerPad`/`OrbPlayer`/`TvPlayerBar`. [دليل: أسماء الملفات + `PlayTarget` مستخدم في `Main.kt`]
- **يوتيوب:** مكتبة MeeTube عبر `MtYt` (+`MtFeed`, `MtSmooth`, `MtEnhance`) و`YtProUi`/`YtWatch`/`YtChannel`/`YtSkin`/`YtNext`؛ استخراج روابط الصوت/الفيديو في `YtAudio`/`MtYt.video()` (بيرجّع HLS للبث المباشر من v1868). [دليل: `MtYt.kt`, `MusicService.kt` استخدام `YtAudio`]
- **موسيقى:** `MusicEngine` (object: `MediaPlayer` واحد + `queue`/`idx`/`listeners`/`wantPlay`) + `MusicService` (foreground + MediaSession + إشعار بأزرار) + `MusicUi` (الميني بلاير والمشغّل الكامل) + `LibraryUi(audio=true)` (القايمة) + `TrackMeta` (جوه `Lyrics.kt`: فنان/ألبوم/غلاف) + `MusicScan` (فحص الأغاني) + `RecentSongs`. [دليل: `MusicService.kt` كامل، `MusicUi.kt`, `LibraryUi.kt`]
- **الترجمة:** `EngineRegistry`/`EngineList`/`EngineBackend`/`EngineApi`/`EngineCfg`/`EngineKeyUi` (6 عقود) + **23 ملف محرك `Eng*.kt`** (`EngGem*` ×16, `EngGroq*` ×2, `EngSenseVoice`, `EngPaddle`/`EngPaddleRun`, `EngFrameText`, `EngEcho`) + `EnginePrompts`/`GemKeys`/`KeyVault`/`KeyModes`. حدود المحركات محمية بـ`check_engine_boundaries.sh`. [دليل: الملفات + البوابة]

### 4.4 التلفزيون والريموت
- `TvActivity`/`TvHome` (257KB) + `TvLookPad` + سكينات `TvSkinGlass`/`TvSkinHomes`/`TvSkinPreview` + `TvTiles` + `TvFocus`/`TvModeFab`/`TvPlayerBar`.
- ريموت: `RemoteService`/`RemoteClient`/`RemoteRouter`/`Cmds` (شبكة) + `ControllerPad`/`PlayerPad` (واجهة الريموت) + `SendToTvActivity`/`TvDl` (إرسال/سحب) + `TvAccessService`.
- **IR:** `IrTv` (توليد أكواد NEC/بروتوكولات أخرى) + `IrRemoteView` + `IrCatalogUi`/`IrProfilesUi`/`IrWizardUi` + قواعد في `assets/irdb_*.txt`.

### 4.5 التخزين
- إعدادات: `SharedPreferences` عبر `Cfg` (+`CfgCodec` v3 بيهاجر مفاتيح `BOOLS`/`INTS` لأنواعها). [دليل: `Core.kt` 74-111]
- ملفات: `filesDir`/كاش داخلي + `VideoScan.diskCache`/`diskClear` (فهرس المكتبة) + `Recents`/`PubHistory`/`DlHistory`/`ClipHistory`/`HistBackup`.
- مفاتيح حساسة: `KeyVault`/`GemKeys`/`FtCrypto` — ممنوع أسرار في الكود أو اللوجز. [دليل: `docs/SECURITY_NOTES.md` + `AI_GUIDE.md`]

### 4.6 الشبكة والحماية
`NetGate`/`NetWait`/`NetCache`/`NetLedger`/`NetUse`/`NetLog` (بوابة شبكة مركزية + محاسبة) · `AdBlock` (+`assets/ad_hosts.txt`) · `PrivacyFilter` · `DmGate`/`MobileDataGuard` · `Hls`/`HlsPar` (تشغيل HLS متوازي).

### 4.7 البيلد
- Gradle: `app/build.gradle` + `versions.gradle` (kotlin 2.3.21 · okhttp 5.4.0 · kotlinx 1.11.0). [دليل: `versions.gradle`]
- CI: `.github/workflows/build.yml` (jobs: detekt · no-gemini compile · build+release) + `apply-patch.yml` + `rollback.yml`. ممنوع تعديل `.github/` إلا لو التعديل متعلق بـdetekt. [دليل: `AI_GUIDE.md` + `build.yml`]
- بوابة المانيفست: أي `.kt` جديد لازم يتسجّل في `app/kt_manifest.txt` وإلا `check_manifest.sh` يفشل. [دليل: البوابة + تجربة v1869 مع `JoyTokens.kt`]

## 5. قيود صارمة (من وثائق المشروع + الملفات)

1. مفيش Compose. 2. مفيش Gradle dependency جديدة بدون إذن علي. 3. ممنوع باتش على بيلد أحمر — البوابات الخضرا قبل البوش. 4. مفيش fallback صامت ولا Empty Catch — الأخطاء تتسجّل (`LogStore.err`) وتظهر. 5. ممنوع تعديل `meetube/` إلا بطلب. 6. ممنوع تعديل `.github/` إلا لـdetekt. 7. ممنوع حذف وظيفة موجودة. 8. العربي RTL والأرقام/التواريخ بالعربي. 9. التلفزيون: سيب 32-bit libs والخطوط العربية زي ما هي، ومفيش تحديث تلقائي للتلفزيون. 10. ممنوع أسرار في الكود/اللوجز. 11. `docs/live/claude-ui-redesign.md` محجوز لكلود. [دليل: `AI_GUIDE.md`, `CLAUDE.md`, ذاكرة المشروع, رسائل علي]

## 6. المهجور/المحذوف (شواهد حقيقية، مش ذاكرة)

`dev-tests/deleted_features.txt` فيه أسماء اتشالت فعليًا والباوابة `check_deleted_features.sh` بتفشل لو رجعت:
- **الدبلجة/Piper والهجين** (v1710): `TtsLib`, `ttsAvail`, `readAloud`, `dubStart`, `SourceMode.HYBRID` …
- **OCR بالكامل** (v1759): `MlOcr`, `HardOcr`, `OcrProbe`, `ocr_*` …
- **تبويب فيسبوك** (v1857): الزرار والصفحة وكل كوده.
- **دالة VAD ميتة** (v1694): `vadPathOrEmpty`.
- أشكال التصميم القديمة: `Design` بقى `CLASSIC`/`MATERIAL` بس (فانيلا/مودرن اتشالوا). [دليل: تعليق `Design.cur()` في `Theme.kt`]

## 7. مطابقة التوثيق للكود (نتائج أولية)

- `AI_GUIDE.md` بيقول «حوالي 370 ملف» — العدد الفعلي **410 `.kt` + 19 `.java`**. [دليل: عدّ]
- `AI_GUIDE.md` بيقول «`STATUS.txt` 340 ألف حرف» — الملف فعلاً ضخم (≈0.7MB). [دليل: `ls -l`]
- `docs/architecture-audit/*` فيها خرائط معمارية قديمة (v8xx-v9xx) — **مش متأكد إنها محدّثة**؛ أي اعتماد عليها لازم يتقاطع مع الكود. [استنتاج]
- `docs/HANDOFF.md` + `docs/goals/*` + `docs/live/*` هي الوثائق الحية الفعلية. [دليل: المحتوى]

---

## 8. مسارات متتبَّعة سطر بسطر (كل بند بـ`file:line`)

### مسار 1 — ضغطة ▶/⏸ في صف أغنية (أهم مسار في مشغّل الموسيقى)
1. الصف بيتولد في `LibraryUi.newVideoRow()` — `LibraryUi.kt:1426`، والزرار `GlyphBtn` بيتعمل في `LibraryUi.kt:1453` وبيتضاف للكارت في `:1463`.
2. عند ربط الصف: `LibraryUi.bindVideo()` — `LibraryUi.kt:1581`؛ الحالة بتتقرا من المحرك: `val curTrack = MusicEngine.current` و`nowPlaying` في `:1590`، والزرار بيظهر في `:1593`.
3. الـhandler: `LibraryUi.kt:1595` — لو نفس الأغنية → `MusicEngine.toggle()`، غير كده → `markPlayed(vi)` + `playGo(vi)`.
4. `toggle()` = `MusicService.kt:304` → بيقرا `isPlaying` (`MusicService.kt:152`) → `pause()` (`:314`) أو `resume()` (`:305`).
5. كل تغيير بينادي `changed()` (`MusicService.kt:168`) اللي بينفّذ listeners + `MusicService.refresh()`.
6. المستمع في `MusicUi.kt:1545` (`MusicEngine.listeners.add(onEngine)`) → `paint()` (`MusicUi.kt:1285`) + `lib.refreshRows()` (`LibraryUi.kt:122`) + `paintMini()` (`MusicUi.kt:1291`).
7. الإشعار بيتبني في `MusicService.build()` — `MusicService.kt:385` (بياخد `isPlaying`/`current`/`durMs` من نفس المحرك).
**الخلاصة:** القايمة والميني بلاير والمشغّل الكامل والإشعار بيقروا من `MusicEngine` واحد. **غير متحقق على جهاز.**

### مسار 2 — تشغيل أغنية جديدة من القايمة
`playGo` (`LibraryUi.kt:50`) → `onPlay(v)` (نفس الملف، البارامتر في `MusicUi.kt:110`) → `playFrom` (`MusicUi.kt:1264`) → `MusicEngine.play(...)` (`MusicService.kt:193`) → `MusicService.start` + `openPlayer(...)` (داخل `play`) → `changed()` (`:168`).

### مسار 3 — الميني بلاير
الكبسولة `MusicUi.kt:163` · ▶/⏸ `MusicUi.kt:1517` (`toggle()`) · ⏭ `:1518` (`step(1)` → `MusicService.kt:273`) · فتح المشغّل الكامل `:1519` (`showFull()`) · رفع الكبسولة فوق الكروم `liftMini()` `MusicUi.kt:1294` (بيقرا `MtFloat.chromeBottom`).

### مسار 4 — ⚙ صفحة الموسيقى
زرار الهيدر في `LibraryUi.kt` (`val setBtn = hbtn("⚙️") { onSettings(setRef) }` ~`:504`) → الربط في `Main.kt:781` → `pageSettingsShow(PageSettings.MUSIC)` → أقسام `PageSettings.SECTIONS` (`PageSettings.kt:22`).

### مسار 5 — التنقل بين التبويبات
`BottomNav` → `navPickFn` (`Main.kt:869`) → `showTabFn` (`Main.kt:825`) → إظهار/إخفاء الجذور بـ`visibility` + `Motion.tabEnter` (`Motion.kt:121`) بمدة `Skins.dur(280)` (`Skin.kt:17`).

### مسار 6 — الثيم والهوية
`Themes.current()` (`Theme.kt:166`) بيبني `Theme` (`Theme.kt:13`) من `JT.*` (`JoyTokens.kt:11+`)؛ `Design.cur()` (`Theme.kt:81`) بيختار CLASSIC/MATERIAL؛ `Theme.progress` (`Theme.kt:17`).

### مسار 7 — الحركة
أي `.setDuration(Skins.dur(x))` → `Skins.dur` (`Skin.kt:17`) → `JT.reduce()` (`JoyTokens.kt:46`) اللي بيقرا `Cfg.bool("reduce_motion")`.

### مسار 8 — محرك الترجمة
`EngineRegistry.current()` (`EngineRegistry.kt:16`) → `session(...)` (`EngineRegistry.kt:19`) → `EnginePlug.createSession` (المحركات في `EngineList.kt`).

---

## 9. مسارات إضافية اتتبعت (Services / بيانات / JS)

### 9.1 الريموت والتلفزيون (شبكة)
- `RemoteClient.cmd(c, done)` = `RemoteClient.kt:510` · `RemoteClient.sendKeys()` = `:533` · الكائن كله `RemoteClient.kt:30`.
- الواجهات بتنادي `RemoteClient` (44 ملف، أعلاها `TransferUi.kt`, `TvModeFab.kt`, `PlayerPad.kt`).
- الخدمة الطرف التاني: `RemoteService.kt` (خدمة foreground) + `Cmds` (أسماء الأوامر) + `RemoteRouter` (توجيه على التلفزيون).
- **غير متحقق:** إن الأمر بيوصل ويُنفَّذ فعلًا على جهاز تلفزيون — محتاج جهازين.

### 9.2 المهام والتحميل (بيانات + خدمة)
- `TaskCenter` = `Tasks.kt:52` · الإضافة `add(...)` = `:80` · الإلغاء `:172` · الاستعادة `:187` · الإيقاف/الاستكمال `:231`/`:239` · الكل `:254/255`.
- `Downloader` = `Downloader.kt:24` (المحرك)، ومستهلكينه: `Player.kt`, `Browser.kt`, `TvDl.kt`, `BrowserDl.kt`.
- `TaskService` (خدمة foreground) بتحمل الطابور في الخلفية. [دليل: المانيفست + `Tasks.kt`]
- **غير متحقق:** إن التحميل بيكمّل بعد قتل التطبيق (فيه `addRestored` بس مش متجرّب).

### 9.3 التخزين (كل الحالة)
- `Cfg` = `Core.kt:111` · القراءة `str(k,d)` = `:162` · `bool(k,d)` = `:166` · الكتابة `put(k,v)` = `:172` · الهجرة `CfgCodec` = `:74` (v3، `BOOLS`/`INTS`).
- **دليل على الأثر:** `Cfg.` مستخدم في 135 ملف → أي تغيير في دلالة مفتاح بيمشي على نص التطبيق.

### 9.4 الجسور مع JavaScript (WebView)
- **مفيش `@JavascriptInterface` في `app/src/main/java`** — كل التواصل مع الصفحات عبر `evaluateJavascript` (44 استخدام في 6+ ملفات: `Browser.kt`, `BrowserSaver.kt`, `ClipWatch.kt`, `CoSurf.kt`, `LinkRefresh.kt`, `PopupGuard.kt`). [دليل: عدّ `grep`]
- الجسر الوحيد بـ`@JavascriptInterface` في الريبو كله جوه مكتبة MeeTube: `meetube/.../potokennp2/generators/PoTokenWebView2.kt:57` (`addJavascriptInterface`) و`:122/172/182/215/265/276` — ده خاص بتوليد توكن يوتيوب، **مش كود Joyboy**.
- **النتيجة:** أي «JS bridge» في Joyboy = حقن سكربت + قراءة نتيجة، مش واجهة Kotlin مكشوفة للصفحة. [دليل: العدّ + الملفات]

---

## 10. المرحلة 2 — مسارات إضافية اتتبعت (Browser · TvHome · التحديث · Glass/MtGlass · MusicScan)

### 10.1 المتصفح `Browser.kt` (3619 سطر)
- **بنية الملف:** بيانات (`BrowserStore`-like object في `:54-225`: history/privacy/bookmarks/tabs + تشفير التابات المتخفية `privEnc/privDec` `:173-207`) → `class BTab` `:227` → `class BrowserActivity` `:252` → بقية الملف واجهة + WebView.
- **إعدادات WebView:** `Browser.kt:835-836` — `javaScriptEnabled=true`, `domStorageEnabled=true`, **`mixedContentMode = MIXED_CONTENT_ALWAYS_ALLOW`**؛ الوضع المتخفي بيزوّد `LOAD_NO_CACHE` + `saveFormData=false` (`:845`).
- **اعتراض الطلبات (قلب الالتقاط):** `shouldInterceptRequest` `:888` → فلترة `Sniff` (`Sniffer.kt:58-62`: امتدادات ميديا + قايمة JUNK للإعلانات) → `addFound(...)` `:900` مع `net=true`, `ref`, و`origin` من هيدر الطلب.
- **التنزيل:** `setDownloadListener` `:1026` → لو ملف ترجمة → `huntCapture` (`:1027`)، غير كده مسار التحميل.
- **الأمان:** `onReceivedSslError` `:991` بيـ`hd.cancel()` + رسالة للمستخدم = **سلوك آمن**.
- **حقن JS:** مفيش `@JavascriptInterface`؛ `evaluateJavascript` مع `CountDownLatch` لقراءة نتيجة (`:263-272`) و`runJs` (`:287`)، وحقن مانع إعلانات (`adJs()`) في `:942/948/963/977`.
- **الريموت على المتصفح (تلفزيون):** `remoteState()` `:258` → `rState()` `:273` → `rcJs()` `:263`؛ `remoteAct()` `:259` → `rAct()` `:285` (`:287` runJs).

### 10.2 التلفزيون `TvHome.kt` (3600 سطر / 329 دالة)
- **المدخل:** `TvActivity` (المانيفست) + `TvHomeAlias`؛ الملف فيه `override fun open(page: TvPage)` `:141`, `openFolder` `:123`.
- **التنقل الداخلي:** `handleShow(intent)` `:533` · `openSideTab` `:841` · `openFolderView` `:3226` · `openYt(id,title)` `:2970` · `openPlay()` `:1802` · `openSystemSettings/Apps/AppInfo` `:1322/1327/2324` · `openLiveTv` `:2528` · `openReceiver` `:2540`.
- **الأوامر الجاية من الموبايل:** بتوصل عبر `RemoteService` → `RemoteRouter` (اختيار النقل: شبكة/IR — `RemoteRouter.kt:20-30`) → التنفيذ؛ `TvActivity.onRemoteCleared()` `TvHome.kt:110` بيعيد الرسم.
- **الأزرار المنطقية الموحّدة:** `Cmds` (`IrCore.kt:33-39`) = 13 زرار منطقي + `OK_LONG`.
- **غير مفحوص:** تدفق الفوكس/الريموت التفصيلي جوه 3600 سطر — **فحص ناقص** (مسجّل).

### 10.3 التحديث والتثبيت
- **المصدر:** `Upd.kt:65` — `API = https://api.github.com/repos/alisaeed9x/Joyboy/releases?per_page=15`؛ `AppInfo(name, tag, url, size, notes, page)` `:67`.
- **التنزيل في الخلفية:** `UpdDlService` (foreground، `ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC`) بيقرا `Upd.svcState()` (`Upd.kt:476`) و`Upd.svcPhase()` (`:482`) ويعرض مراحل «بينزّل/بيتجمّع/بيتحقق».
- **التثبيت (موبايل):** `Upd.kt:265` `installPrompt(a, ap, f)` → حفظ APK في `MediaStore.Downloads` (`:251`).
- **التثبيت (تلفزيون):** `TvUpdate.kt:300` `doInstall` → `FileProvider.getUriForFile` + `ACTION_VIEW` بـ`application/vnd.android.package-archive`.
- **خدمة APK للتلفزيون:** `RemoteClient.kt:671` بيرجّع الملف بـmime الـAPK (ده `ApkServe`).
- **غير متحقق:** أي تنزيل/تثبيت فعلي.

### 10.4 `Glass` مقابل `MtGlass` (تفصيل الملكية)
| الطبقة | بتملك | أمثلة `file:line` |
|---|---|---|
| `MtGlass` | مادة الزجاج + الاستدارة + الحدود + بوابة الجهاز | `on()` `MtGlass.kt:33` · `fill/stroke/rim/sheen` `:42-45` · `glassCard` `:56` · `glassWell` `:78` · `floatPill` `:87` · `rad/radPx` `:99-100` · `hair` `:101` · `shapePx/shape` `:105/110` |
| `Glass` | الحوارات + الانتقالات + الضغط + أدوات لون | `theme()` `Glass.kt:27` · `blend` `:31` · `drawable` `:37` · `styleWindow` `:61` · `frostSheet` `:85` · `enter/exit` `:94/110` · `pressable` `:122` |
| الاعتماد المتبادل | `MtGlass.barSolid` → `Glass.blend` (`MtGlass.kt:52`) · `Glass.pressable` → `MtGlass.press` (`Glass.kt:123`) | دائري |

### 10.5 `MusicScan` (داخل `MusicUi.kt`)
- `object MusicScan` `MusicUi.kt:41`: `cache` `:42`, `items` `:43`, `byId` `:44`, `trackFor` `:45`, `permission()` `:46`, `hasPermission` `:47`, `invalidate()` `:48` (بيفضّي `cache`/`items` **بس**), `scan(ctx)` `:51`.
- **النتيجة المؤكدة:** `byId` مش بيتفضّى في `invalidate()` → `trackFor` ممكن يرجّع `null` لملف موجود بعد إعادة فحص. ده أساس المشكلة **B**.
