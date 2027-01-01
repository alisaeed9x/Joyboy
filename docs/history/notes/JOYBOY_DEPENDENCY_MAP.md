# JOYBOY_DEPENDENCY_MAP

> خريطة الاعتماديات **الحقيقية** زي ما هي في الكود: عدد الإشارات لكل رمز وعدد الملفات اللي بتستخدمه (عدّ آلي على 410 ملف `.kt` في `app/src/main/java/com/tttt/subtitler`)، + المسارات اللي بتتجمّع حولها.
> منهجية العدّ: `grep`/عدّ نصي لكل اسم رمز. **حدود الدليل:** العدّ النصي مش تحليل رموز (ممكن يعدّ ذكر في تعليق أو سلسلة). الأرقام للترتيب النسبي، مش رقم نهائي.
> آخر تحديث: 2026-12-11 · الكوميت `7806330`.

## 1. أكثر الرموز استخدامًا (hubs) — دليل من العدّ

| الرمز | إشارات | ملفات | معناها |
|---|---|---|---|
| `LogStore` | 1284 | **188** | تسجيل الأخطاء — أي تعديل فيه بيلمس نص التطبيق |
| `Cfg.` | 1260 | **135** | SharedPreferences — قلب الحالة المحفوظة |
| `Notice.show` | 777 | 83 | إشعارات للمستخدم |
| `EngineRegistry` | 458 | 47 | محركات الترجمة |
| `Glass.` | 329 | 41 | نظام الزجاج الأول |
| `RemoteClient` | 319 | 44 | قناة الريموت/التلفزيون |
| `MtGlass` | 222 | 28 | نظام الزجاج التاني |
| `MusicEngine` | 173 | 11 | مشغّل الموسيقى |
| `JT.` | 150 | 27 | توكنز الهوية (جديد v1869) |
| `Recents` | 145 | 23 | آخر المشغّلة |
| `TaskCenter` | 126 | 28 | مركز المهام/التحميل |
| `PlayTarget` | 100 | 21 | توجيه التشغيل (موبايل/تلفزيون) |
| `Design.` | 99 | 12 | مفتاح الشكل |
| `BgJobs` | 90 | 13 | مهام الخلفية |
| `MtYt` | 88 | 24 | يوتيوب (MeeTube) |
| `Downloader` | 87 | 13 | التحميل |
| `Models` | 65 | 12 | مركز الموديلات |
| `Themes.current` | 60 | 32 | الثيم |
| `VideoScan` | 59 | 13 | فحص المكتبة |
| `Skins.dur` | 50 | 13 | كل مدد الحركة |
| `YtAudio` | 41 | 9 | صوت يوتيوب |
| `MtFloat` | 38 | 13 | الكروم السفلي العايم |
| `IrTv` | 38 | 9 | أكواد IR |
| `Thumbs` | 31 | 12 | المصغّرات/الأغلفة |
| `LibraryUi` | 11 | 5 | قايمة المكتبة (فيديو + موسيقى) |
| `PageSettings` | 10 | 4 | إعدادات الصفحة |
| `PageGear` | 8 | 5 | كبسولة ⚙️ |
| `RemoteService` | 8 | 2 | خدمة الريموت |
| `TrackMeta` | 9 | 3 | ميتاداتا الأغنية |
| `MusicUi` | 4 | 2 | واجهة الموسيقى |

## 2. المسارات (edges) اللي بتشكّل المعمارية

### 2.1 مشغّل الموسيقى (أكتر مسار متشابك)
```
LibraryUi(صف الأغنية)  ──▶ MusicEngine.toggle()/play()   [LibraryUi.kt:1595]
MusicUi(ميني بلاير)     ──▶ MusicEngine.toggle()/step()   [MusicUi.kt:1517-1518]
MusicUi(مشغّل كامل)     ──▶ MusicEngine.*                  [MusicUi.kt:1285 paint]
MusicUi(المستمع)        ──▶ MusicEngine.listeners         [MusicUi.kt:1545]
MiniDock / TvLink       ──▶ MusicEngine (11 ملف مستخدم)
MusicService            ──▶ MusicEngine + إشعار + MediaSession [MusicService.kt:328/385]
MusicEngine             ──▶ YtAudio (روابط يوتيوب) · Recents/RecentSongs · PubHistory · Cfg
MusicEngine             ──▶ TrackMeta (غلاف الإشعار) · MusicScan (Track) · SysVol (الفوليوم)
```
**اعتماد دائري محتمل:** `MusicEngine.changed()` → `MusicService.refresh()` → `MusicService.build()` → `MusicEngine.current/isPlaying` — آمن لأنه قراءة فقط، لكنه يعني إن أي تغيير في `build()` بيتنفّذ مع كل تغيير حالة. [دليل: `MusicService.kt:168`, `:385`]

### 2.2 المكتبة
```
Main ──▶ LibraryUi (lib) ──▶ LibraryBackend(LocalLibrary/TvLibrary) ──▶ VideoScan + Thumbs
LibraryUi ──▶ MtFloat(حشوة سفلية) · PageGear(⚙️) · BgJobs(صفوف الخلفية) · Recents · VideoLib
MusicUi ──▶ LibraryUi(audio=true) ──▶ MusicScan (Track)
```
[دليل: `MusicUi.kt:110`, `LibraryUi.kt:122`, `LibraryBackend.kt`]

### 2.3 التشغيل
```
Main/LibraryUi/Browser/PlayQueueUi ──▶ PlayTarget ──▶ PlayerActivity | PlayerYtActivity | CastServer/TvDl
PlayerYtActivity ──▶ MtYt.video() ──▶ YtAudio ──▶ Player (طبقة العرض)
Player ──▶ EngineRegistry.session() ──▶ EnginePlug(createSession) ──▶ محركات
```
[دليل: `PlayTarget.kt:26`, `EngineRegistry.kt:16/19`]

### 2.4 التلفزيون/الريموت/IR
```
ControllerPad/PlayerPad/TvModeFab/TransferUi ──▶ RemoteClient ──▶ RemoteService ──▶ (شبكة) ──▶ TvActivity/TvHome
IrWizardUi/IrProfiles/IrCatalogUi ──▶ IrTv (توليد الأكواد) ──▶ RemoteRouter
SendToTvActivity ──▶ TvDl / TvAccessService
```
[دليل: عدّ `RemoteClient` = 44 ملف، `IrTv` = 9 ملفات]

### 2.5 الثيم والواجهة
```
Themes.current() ──▶ Theme (bg/surface/card/border/primary/accent/text/muted)  [Theme.kt:166]
        ▲
        └── JT.* (توكنز الهوية) + Design.cur()/accIdx() + MeeRes (موارد MeeTube)
كل شاشة تقريبًا ──▶ th.*  (32 ملف بيستخدم Themes.current)
الحركة: Motion/Glass/MtGlass/NavAnim ──▶ Skins.dur() ──▶ JT.reduce()
```

## 3. حدود المعمارية (boundaries) — القواعد المحمية ببوابات

| الحد | البوابة | إيه اللي بتمنعه |
|---|---|---|
| محركات الترجمة | `check_engine_boundaries.sh` | إن محرك يقع على التاني أو منطق محرك يتسرّب لملف مش بتاعه |
| تسجيل الملفات | `check_manifest.sh` + `app/kt_manifest.txt` | ملف `.kt` جديد من غير تسجيل |
| الميزات المحذوفة | `check_deleted_features.sh` + `dev-tests/deleted_features.txt` | رجوع اسم/دالة/مفتاح اتشال |
| ملكية القرارات | `check_decision_owners.sh` | ازدواجية مالك قرار (مين بيكتب إيه) |
| ربط الميزات | `check_feature_wiring.sh` | ميزة متعرّفة ومش مربوطة (`feature_contracts.md`) |
| شكل التلفزيون | `check_tv_layouts.sh`, `check_tv_skins.sh` | كسر تخطيطات/سكينات التلفزيون |

**كل البوابات دي عدّت على `7806330`.** [دليل: تشغيل محلي في 2026-12-11]

## 4. نقاط الخطر من الخريطة

1. **`Cfg` و`LogStore`** في 135/188 ملف: أي تغيير في توقيعهما = مسح شامل.
2. **`MusicEngine`** في 11 ملف مع دورة حياة `MusicService` — أي تعديل في `changed()` بيمشي على كل واجهة.
3. **`Glass` + `MtGlass`** (41 و28 ملف): نظامان متوازيان لنفس الوظيفة.
4. **`PlayTarget`** (21 ملف): بوابة كل تشغيل — تغيير فيه بيلمس فيديو + تلفزيون + كاست.
5. **`EngineRegistry`** (47 ملف **بيشير** للرمز — وده مش عدد ملفات المحركات؛ المحركات 29): تغيير في `current()/session()` بيلمس كل مسارات الترجمة.

---

# المرحلة 2 — خريطة البوابات الثمانية (Own / Called by / Calls / State / Failure / Screens / Tests)

> الأعداد من العدّ الآلي (المرحلة 1) كنقطة بداية، والتفاصيل من قراءة الكود بـ`file:line`.
> **حد الدليل:** «لو فشلت يحصل إيه» مبني على قراءة الكود، **مش على تجربة فشل حقيقية** — متعلّم [غير متحقق] حيث يلزم.

## 1. `LogStore` — 1284 إشارة · 188 ملف
- **بتملك:** ملف اللوج (`session_log.txt` + `prev_log.txt`) في `filesDir`، سقف 400KB (`LogStore.kt:16-28`)، تسلسل كتابة بـ`synchronized`.
- **مين بيناديها:** 188 ملف (أعلاها `Player.kt`, `Main.kt`, `TvHome.kt`, `Browser.kt`, `YtProUi.kt`).
- **بتنادي مين:** I/O ملفات + `SimpleDateFormat` (لا شيء من طبقات التطبيق).
- **بتغيّر أي حالة:** ملف اللوج على القرص + `size`.
- **لو فشلت:** كل نداء ملفوف في `try/catch` عند المستدعي (نمط `try { … } catch (_: Throwable) {}` أو `LogStore.err`)، فالفشل = ضياع سطر لوج، **مش انهيار**. [دليل: نمط النداء في 188 ملف]
- **شاشات/ميزات معتمدة:** سجل اللوجات (`LogArchive`/`LogZip`) + تشخيص كل شاشة.
- **اختبارات بتحميها:** **مفيش** بوابة بتمنع حذف/كسر `LogStore` (مش في `deleted_features.txt`).

## 2. `Cfg` — 1260 إشارة · 135 ملف
- **بتملك:** كل الإعدادات (`Core.kt:111`)، قراءة `str/bool` (`:162/:166`)، كتابة `put` (`:172`)، هجرة الأنواع `CfgCodec` v3 (`:74-86`).
- **مين بيناديها:** 135 ملف (أعلاها `Player.kt`, `Main.kt`, `TvHome.kt`, `TrWizard.kt`).
- **بتنادي مين:** `SharedPreferences` (اسم `p` حسب `Browser.prefs()` = `"p"` في المتصفح).
- **بتغيّر أي حالة:** كل تفضيلات المستخدم (شكل/محرك/حجم/ألوان…).
- **لو فشلت:** قراءة بمفتاح غلط بترجّع الافتراضي (سلوك صامت) — `str(k,d)`/`bool(k,d)` بياخدوا default. **ملاحظة:** ده يتعارض مع قاعدة «مفيش fallback صامت» لكنه مقصود للإعدادات.
- **بوابة بتحميها:** `check_decision_owners.sh` — بتمنع كتابة مفاتيح مملوكة بره مالكها (`tr_src|tr_kind|…` — `OWNED` في السكربت) وبتوقّع على مفتاح جديد محدش بيقراه (`cfg_key_allow.txt`).
- **مخاطر:** تغيير دلالة مفتاح موجود = تأثير على نص التطبيق من غير أي خطأ كومبايل.

## 3. `Notice.show` — 777 إشارة · 83 ملف
- **بتملك:** الإشعار العايم (Handler على الـmain، إلغاء الحالي قبل الجديد) — `Notice.kt:29-37`.
- **مين بيناديها:** 83 ملف (أعلاها `Player.kt`, `YtProUi.kt`, `Browser.kt`, `TvHome.kt`).
- **بتنادي مين:** `activityOf(context)` (تفكيك ContextWrapper للوصول لـActivity — `:34-37`).
- **بتغيّر أي حالة:** عرض مؤقت على الشاشة + `NoticeLog` (`:238`).
- **لو فشلت:** لو مفيش Activity (context تطبيقي) الإشعار مش هيظهر — الرسالة بتضيع من غير أثر. [غير متحقق عمليًا]
- **اختبارات:** لا شيء.

## 4. `EngineRegistry` — 458 إشارة · 47 ملف بيشير للرمز (المحركات نفسها = 29 ملف)
- **بتملك:** المحرك الحالي (`Cfg("engine_id")`)، قايمة المحركات (`EngineList.ALL`)، بناء جلسة (`session()`).
- **مين بيناديها:** 47 ملف (أعلاها `Player.kt`, `TrWizard.kt`, `VisualMode.kt`, `PlayerPad.kt`) — ده عدّ ملفات بتشير للرمز، مش عدّ محركات.
- **بتنادي مين:** `EnginePlug.createSession` + `TaggedHost` + `LogStore.err`.
- **بتغيّر أي حالة:** `Cfg("engine_id")` عند الفشل (بتنقل لأول محرك تاني — `EngineRegistry.kt:22-25`).
- **لو فشلت:** fallback صريح لمحرك تاني + تسجيل الخطأ (**مش صامت**).
- **اختبارات بتحميها:** `check_engine_boundaries.sh` (حدود المحركات) + قاعدة 1 في `check_feature_wiring.sh` (ممنوع أسماء محركات بالحرف في `Player/ToolBox/SimpleEngine`).

## 5. `RemoteClient` — 319 إشارة · 44 ملف
- **بتملك:** قناة الأوامر للتلفزيون (`cmd()` `RemoteClient.kt:510`، `sendKeys()` `:533`)، وسيرفر الملفات/الـAPK للتلفزيون (`ApkServe` جوه نفس الملف، `:671` بيرجّع `application/vnd.android.package-archive`).
- **مين بيناديها:** 44 ملف (أعلاها `TransferUi.kt`, `TvModeFab.kt`, `PlayerPad.kt`).
- **بتنادي مين:** `RemoteService` (الطرف التاني) عبر الشبكة + `Cmds`.
- **بتغيّر أي حالة:** حالة التلفزيون البعيد (تشغيل/إيقاف/إعدادات).
- **لو فشلت:** أوامر مش بتوصل؛ بعض المسارات بترجّع boolean (`cmd(c, done)` فيه callback) — الشاشة لازم تتعامل. [غير متحقق]
- **اختبارات:** لا شيء.

## 6. `Glass` — 329 إشارة · 41 ملف (ومعاه `MtGlass` 222/28)
- **بتملك:** `Glass` = أدوات لون/شكل + حوارات (`styleWindow`, `frostSheet`, `enter/exit`) + `pressable` (`Glass.kt:122-131`). `MtGlass` = مادة الزجاج (`fill/stroke/rim/sheen/glassCard/glassWell/floatPill`), استدارة (`rad/radPx`), حدود (`hair`), وبوابة الجهاز (`on()` = `DeviceUi.phoneLike()`, `MtGlass.kt:33`).
- **مين بيناديها:** 41 و28 ملف.
- **بتنادي مين:** `MtGlass.barSolid` → `Glass.blend` (`MtGlass.kt:52`) · `Glass.pressable` → `MtGlass.press` (`Glass.kt:123`) = **اعتماد دائري**.
- **بتغيّر أي حالة:** لا حالة — رسم فقط.
- **لو فشلت:** رسم/ضغط غلط أو استثناء في `animate()`؛ مش محمي بـtry في كل مكان.
- **اختبارات:** **لا شيء** — مفيش بوابة بتمنع كسر شكل.

## 7. `Themes.current` — 60 إشارة · 32 ملف
- **بتملك:** الثيم الوحيد (`Theme.kt:166`)، كاش (`cached/cachedNight/cachedNew` `:151-153`).
- **مين بيناديها:** 32 ملف + `Glass.theme()` (`Glass.kt:27`).
- **بتنادي مين:** `MeeRes.night()`/`MeeRes.color` + `Design.cur()/accIdx()` + `JT.*`.
- **بتغيّر أي حالة:** كاش الثيم؛ أي تغيير في `Cfg("ui_design")`/`acc_*` بيغيّر مخرجها.
- **لو فشلت:** الكاش بيخلي التغيير متأخر لحد ما `cachedNew` يتغيّر (بيتحسب من `dsg + accIdx`). لو `MeeRes` رجّع قيم غلط، ألوان الشاشة كلها تتغيّر مع بعض.
- **اختبارات:** لا شيء (v1869 اتغيّر من غير بوابة).

## 8. `TaskCenter` — 126 إشارة · 28 ملف
- **بتملك:** طابور المهام (`Tasks.kt:52`), `add` `:80`, `cancel` `:172`, `addRestored` `:187`, `pause` `:231/239`, `pauseAll/resumeAll` `:254/255`؛ خيوط: نوع `dm`/`ghup` في خيط لوحده، `download` في `runDownload`، والباقي طابور + `ensureWorker`.
- **مين بيناديها:** 28 ملف (أعلاها `BrowserDl.kt`, `TasksUi.kt`, `Downloader.kt`).
- **بتنادي مين:** `TaskService` (foreground) + `Downloader` + `BgJobs` (مستهلك تاني).
- **بتغيّر أي حالة:** حالة كل مهمة (state/paused/progress) + إشعار + ودجت.
- **لو فشلت:** `runDownload`/`runOne` على خيوط منفصلة؛ فشل مهمة = حالة `failed` للعنصر (محتاج تحقق).
- **اختبارات:** لا شيء.

## خلاصة الخريطة
- **محمي ببوابة:** `Cfg` (جزئيًا: ملكية مفاتيح + مفتاح ميت) · `EngineRegistry` (حدود المحركات).
- **غير محمي:** `LogStore` · `Notice.show` · `RemoteClient` · `Glass/MtGlass` · `Themes.current` · `TaskCenter`.
- **أعلى مخاطرة:** `Themes.current` (32 ملف) و`Glass/MtGlass` (41+28) — بلا أي اختبار، وأي تغيير فيهم بيبان في كل الشاشات.

## 4ب · تحديث `EngineRegistry` بعد تدقيق المحركات (المرحلة 4)

- **`current()` (`:16`):** `byId(Cfg.str("engine_id","")) ?: ALL[0]` → **رجوع صامت** لأول محرك لو الـid مجهول/فاضي. [تحققت]
- **`session()` (`:19-28`):** `try { current().createSession(...) } catch { LogStore.err(...); q = ALL.firstOrNull { it.id != p.id }; Cfg.put("engine_id", q.id); q.createSession(...) }` → **تغيير محرك محفوظ بدون قرار المستخدم**. [تحققت]
- **`tag(h)` (`:30`):** بيوسم الهوست بالمحرك الحالي — الوسم هو اللي بيحمي الفصل في الكتابة.
- **`cfg()`:** بيقرا مساحة المحرك المختار حاليًا — **بيتقرأ من جوه محرك جيميناي** (`EngGemEngine.kt:60` + 4 مواضع) → عزل ناقص في القراءة.
- **`vision()` (`:69-92`):** `hy_v` صريح → المحرك الحالي لو بيدعم الصور → `null` + رسالة. سليم.
- **`startBlockReason` (`:141-143`):** بوابة البدء الموحّدة عبر `TrPure.blockReason`.
- **الاختبار اللي بيحميها:** `EngineIsolationJUnit` (بيشتغل في CI — خطوة 14 في run `48722756027` = success) + `check_engine_boundaries.sh` + job `no-gemini`.
- **الثغرة في الحماية:** الاختبار بيستخدم `EchoSession` (جلسة وهمية) مش جلسات محركات حقيقية → بيثبت العزل في الإعدادات/الريجستري، **مش** في التنفيذ.
