# JOYBOY_TEST_MATRIX

> مصفوفة اختبار لكل شاشة/زر/مسار/تكامل.
> **حقيقة لازم تتقال الأول:** في الشجرة دي **مفيش جهاز ولا إيموليتور مشغّل** ومفيش اختبار وحدة/تكامل بيتنفّذ. اللي بيتنفّذ فعليًا هو: **5 بوابات ثابتة** (`dev-tests/check_*.sh`) + **كومبايل Gradle على CI**. أي صف تحت حالته **NOT RUN** إلا لو مكتوب غير كده.
> معنى الأعمدة: `Static` = مغطّى ببوابة ثابتة (مش اختبار وظيفي) · `Runtime` = محتاج تشغيل فعلي.
> آخر تحديث: 2026-12-11 · الكوميت `7806330`.

## 1. اللي بيتنفّذ فعليًا (بدليل من الكود)

| الأداة | إيه اللي بتفحصه بالظبط | الحالة على `7806330` |
|---|---|---|
| `dev-tests/check_feature_wiring.sh` | عقود الميزات: منع أسماء محركات بالحرف في `Player/ToolBox/SimpleEngine` · مصدر واحد لمنطق عمر الفيديو · كل بنّاء كروت يعدّي `YtAge.label` · `GroqApi.translate` من جوه `EngGroq*` بس … [دليل: رأس السكربت سطور 6-25] | PASS |
| `dev-tests/check_engine_boundaries.sh` | حدود محركات الترجمة (محرك مايقعش على التاني) | PASS |
| `dev-tests/check_manifest.sh` | كل `.kt` متسجّل في `app/kt_manifest.txt` | PASS |
| `dev-tests/check_decision_owners.sh` | مفتاح واحد مالك واحد (`Cfg.put` بره المالك = فشل) · دالة مساعدة متعرّفة مرة · مفتاح جديد محدش بيقراه = فشل [دليل: رأس السكربت] | PASS |
| `dev-tests/check_deleted_features.sh` | أسماء الميزات المحذوفة ممنوع ترجع | PASS |
| `check_tv_layouts.sh` / `check_tv_skins.sh` | تخطيطات/سكينات التلفزيون | **NOT RUN في الجلسة دي** (مش من الخمسة اللي بشغّلها) |
| `dev-tests/run_tests.sh` / `run-emutest.sh` / `emutest.py` | مشغّل اختبار إيموليتور | **NOT RUN — غير متحقق إنه شغال في البيئة دي** |
| CI `build.yml` | compile + detekt + بناء APKs | **PASS** على `7806330` (run `48722756027`) |

## 2. مصفوفة الشاشات (كلها Runtime = NOT RUN)

| # | الشاشة | إيه اللي لازم يتجرّب | Static | Runtime |
|---|---|---|---|---|
| S1 | الرئيسية (تبويب 0) | فتح · فولدرات · بحث · تحديد · سكرول · حشوة تحت الكروم | جزئي (`check_manifest`) | NOT RUN |
| S2 | كل الأغاني / فولدرات الموسيقى (تبويب 1) | ▶/⏸ من الصف · تمييز النشط · الأغلفة · السكرول | لا | NOT RUN |
| S3 | مشغّل الموسيقى الكامل | تشغيل/إيقاف/تالي/سابق/تكرار/عشوائي/كلمات/كيو | لا | NOT RUN |
| S4 | الميني بلاير | ▶/⏸ · ⏭ · فتح الكامل · موضعه فوق الكروم | لا | NOT RUN |
| S5 | يوتيوب (تبويب 4 + 9/10/11) | بحث · نتيجة · تشغيل · اشتراكات · حساب | جزئي (wiring: `YtAge.label`) | NOT RUN |
| S6 | المشغّل (فيديو محلي) | تشغيل · seek · سرعة · جودة · PiP · fullscreen · رجوع | لا | NOT RUN |
| S7 | المشغّل (يوتيوب أونلاين) | استخراج الرابط · تشغيل · **بث مباشر HLS** · فشل واضح | لا | NOT RUN |
| S8 | الترجمة (استوديو/شيت) | بدء · إيقاف · تبديل محرك · حفظ | جزئي (engine boundaries) | NOT RUN |
| S9 | المتصفح | تصفح · تبويبات · متخفي + قفل · مانع إعلانات · التقاط فيديو | جزئي (wiring: `GroqApi`) | NOT RUN |
| S10 | مركز التحميل (تبويب 5) | بدء/تقدم/إيقاف/حذف/فتح | لا | NOT RUN |
| S11 | السجل (20) | فتح · حذف عنصر · استئناف | لا | NOT RUN |
| S12 | الإعدادات (7) | كل قسم: تغيير · رجوع · ثبات بعد إعادة التشغيل | جزئي (decision owners: مفاتيح ميتة) | NOT RUN |
| S13 | إعدادات الصفحة (⚙️) | الفلترة على أقسام الصفحة | لا | NOT RUN |
| S14 | التلفزيون (TvActivity) | تنقل بالريموت · تشغيل · سكينات | `check_tv_*` = NOT RUN | NOT RUN |
| S15 | الريموت (ControllerPad/PlayerPad) | كل زرار → `RemoteClient` → تلفزيون | لا | NOT RUN |
| S16 | IR (wizard/catalog/profiles) | اختيار ماركة → إرسال كود → شغال | لا | NOT RUN |
| S17 | مركز الموديل | تنزيل · تجربة · اختيار | لا | NOT RUN |
| S18 | الصيانة (Care) | فحص/تنظيف | لا | NOT RUN |
| S19 | الودجتس (6) | ظهور · تحديث · ضغطة | لا | NOT RUN |
| S20 | الصلاة | مواقيت · إشعار · ودجت | لا | NOT RUN |

## 3. مصفوفة أزرار مشغّل الموسيقى (المسار اللي اتغيّر في v1869)

| # | الزرار | المسار في الكود | المتوقع | الحالة |
|---|---|---|---|---|
| B1 | ▶ في صف أغنية (غير شغالة) | `LibraryUi.kt:1595` → `playGo` → `MusicUi.kt:1264` → `MusicService.kt:193` | تشغيل + فتح المشغّل الكامل | NOT RUN |
| B2 | ⏸ في صف الأغنية الشغالة | `LibraryUi.kt:1595` → `MusicService.kt:304` → `:314` | إيقاف مؤقت + تحديث كل الواجهات | NOT RUN |
| B3 | ▶ تاني بعد ⏸ | نفس المسار → `:305` | استكمال من نفس المكان | NOT RUN |
| B4 | ▶/⏸ في الميني بلاير | `MusicUi.kt:1517` | نفس الحالة المركزية | NOT RUN |
| B5 | ⏭ في الميني بلاير | `MusicUi.kt:1518` → `MusicService.kt:273` | الأغنية اللي بعدها | NOT RUN |
| B6 | الدوسة على الميني بلاير | `MusicUi.kt:1519` | فتح المشغّل الكامل | NOT RUN |
| B7 | ▶/⏸ في المشغّل الكامل | `MusicUi.kt:1285` (`paint`) | تزامن مع المحرك | NOT RUN |
| B8 | ⚙ صفحة الموسيقى | `Main.kt:781` → `PageSettings.kt:22` | إعدادات الموسيقى مش العامة | NOT RUN |
| B9 | أزرار الإشعار (⏮⏯⏭✕) | `MusicService.kt:385` + `BroadcastReceiver` | نفس المحرك | NOT RUN |
| B10 | أزرار السماعة/الشاشة المقفولة | `MediaSession.Callback` في `MusicService.kt` (~`:340`) | نفس المحرك | NOT RUN |

## 4. تكاملات مطلوبة (End-to-End) — كلها NOT RUN

| # | التكامل | المسار |
|---|---|---|
| I1 | يوتيوب: بحث → نتيجة → تشغيل فعلي | `YtProUi` → `MtYt.video()` → `PlayerYtActivity` |
| I2 | بث مباشر: live → HLS → تشغيل أو رسالة فشل | `MtYt.Got.live` → `Player.liveSrc`/`liveFailed` |
| I3 | موسيقى: صف → محرك → إشعار → شاشة مقفولة | `LibraryUi` → `MusicEngine` → `MusicService` |
| I4 | تلفزيون: ريموت → خدمة → تشغيل على التلفزيون | `ControllerPad` → `RemoteClient` → `RemoteService` → `TvHome` |
| I5 | تحميل: رابط → طابور → ملف → فتح | `Downloader`/`BrowserDl` → `TaskCenter` → `VideoScan` |
| I6 | ترجمة: فيديو → محرك → ملف srt → عرض | `Player` → `EngineRegistry.session` → `SubSidecar` |
| I7 | إعدادات: تغيير → حفظ → إعادة تشغيل التطبيق | `Settings` → `Cfg` → `Themes.current()` |
| I8 | IR: ماركة → كود → جهاز حقيقي | `IrWizardUi` → `IrTv` |

## 5. اللي مش ممكن اختباره هنا (UNKNOWN/NOT VERIFIED)

- أي شيء بيحتاج جهاز/إيموليتور: الصوت الفعلي، الإشعارات، الشاشة المقفولة، الشبكة الحقيقية، IR، التلفزيون، الكاميرا/الميكروفون.
- الأداء (سكرول، تسريب ذاكرة، بطارية): **NOT MEASURED**.
- سلوك RTL على شاشات مختلفة وأحجام خطوط النظام: **NOT MEASURED**.
- `dev-tests/emutest.py` و`run-emutest.sh`: موجودين، **مش متأكد إنهم بيشتغلوا هنا** — لم أشغّلهم.

---


> ## ⚠️ تصحيح خطأ في تقريري السابق (2026-12-11)
> في تقرير المرحلة 1/2 قلت «مفيش `app/src/test` ولا أي اختبار وحدة». **ده غلط**، والفحص الأدق لقى العكس:
> - `app/src/test/java/devtests/` فيه **69 ملف اختبار** (أدلّة: `find app/src/test -name "*.kt" | wc -l` = 69، ومجلدات زي `playerlogictest`, `engineisolationtest`, `lyricstest`, `srstest` …).
> - `app/build.gradle.kts:89-90` فيه **`testImplementation("junit:junit:4.13.2")`** و**`org.json:json:20240303`** — يعني JUnit موجود أصلًا.
> - `app/build.gradle.kts:58` فيه `testOptions { unitTests { isReturnDefaultValues = true } }`.
> - CI بيشغّل **40 كلاس اختبار بالاسم** عبر `gradle :app:testDebugUnitTest --tests '…'` (`.github/workflows/build.yml` خطوة «Engine isolation tests (v1501)»)، وبيمسح 5 مجلدات اختبار بايظة قبل التشغيل (`braincoretest`, `giftest`, `modepromptstest`, `nolossTest`, `pagescantest` — أدق: `braincoretest giftest modepromptstest nolosstest pagescantest`).
> - الأربعة اللي مطلوبين في المرحلة 3 (`Recents.keyOf`, `Sniff.kindOf`, `CfgCodec`, `JT.dur`) **مش مغطّيين** — أدلّة: `grep -rln "keyOf|kindOf|CfgCodec|JT\.dur" app/src/test` رجّع ملفين بس وهم ذكر عابر مش اختبار.
> **الأثر على تقييم بنية الاختبار:** البنية **موجودة**، والفجوة الحقيقية هي: تغطية غير كاملة + قايمة CI اليدوية (اختبار جديد ممكن يتكتب وميتشغّلش) + 5 مجلدات ميتة في الريبو.

# المرحلة 2 — تقييم بنية الاختبارات + استراتيجية واقعية

## 1. اللي موجود فعلًا (بدليل)

| النوع | موجود؟ | الدليل | ملاحظة |
|---|---|---|---|
| Unit tests | **لا** | مفيش `app/src/test/` ولا `androidTest/` (فحص الشجرة) | مفيش أي `*Test.kt` |
| Integration tests | **لا** | نفس السبب | — |
| UI/Instrumentation | **لا مؤكد** | `dev-tests/emutest.py` + `run-emutest.sh` موجودين | **مش متأكد إنهم بيشتغلوا**، ومش شغّلتهم |
| Static gates | **أيوه (5)** | `dev-tests/check_feature_wiring.sh` … `check_deleted_features.sh` | بتفشل البيلد عند كسر عقد |
| Static gates إضافية | موجودة، **مش مشغّلة في الجلسة** | `check_tv_layouts.sh`, `check_tv_skins.sh` | تخطيطات/سكينات التلفزيون |
| Fixtures | جزئي | `dev-tests/reference-ar.srt`, `reference-ja.srt`, `test-request.json`, `requests/`, `stubs/`, `logic-stubs/` | أدوات مقارنة/محاكاة لمحركات الترجمة |
| Mocks | جزئي | `dev-tests/logic-stubs`, `stubs` | غير متحقق من استخدامها |
| CI workflows | أيوه | `.github/workflows/build.yml` (detekt · no-gemini compile · build/release) · `apply-patch.yml` · `rollback.yml` | compile + detekt + بناء APK |
| Emulator | **غير متحقق** | `dev-tests/emutest.py` | محتاج SDK/جهاز وهمي — مش متأكد من توفره هنا |
| Real device | **لا** | — | كل نتايج «NOT RUN» في المصفوفة بسبب ده |

## 2. الفجوات الحقيقية
1. **مفيش أي اختبار وحدة** على المنطق النقي اللي بيسهل اختباره: `Recents.keyOf/dedupe` · `Sniff.kindOf/isSearchPage` · `PlayerLogic.clock` · `CfgCodec.bool/str` · `MtGlass.rad/radPx` · `JT.dur/reduce`.
2. **مفيش اختبار تكامل** لأي مسار بين وحدتين (موسيقى/مشغّل/ريموت/تحميل).
3. **البوابات الثابتة بتغطي عقود نصية** (grep) — مش سلوك.
4. **مفيش أي بوابة على** `Themes.current` · `Glass/MtGlass` · `Notice.show` · `TaskCenter` — ودي أعلى مخاطرة حسب خريطة الاعتماديات.
5. **مفيش سجل نتايج اختبار**: مفيش مكان بيتكتب فيه «آخر مرة اتعمل فيها تشغيل يدوي وأمتى وعلى أي جهاز».

## 3. استراتيجية واقعية (من غير اختراع قدرات)

**المستوى 1 — قبل أي تعديل (متاح الآن، بدون جهاز):**
- تشغيل الخمس بوابات + `check_tv_layouts.sh`/`check_tv_skins.sh`.
- إضافة اختبارات وحدة **للمنطق النقي بس** (بدون أندرويد): `Recents.keyOf`, `Sniff.kindOf`, `CfgCodec`, `JT.dur`, `MtGlass.rad`. دي تحتاج `app/src/test/` + JUnit — **ده تعديل Gradle/كود ومحتاج موافقة علي**، مش حاصل دلوقتي.

**المستوى 2 — تحقق ساكن آلي (متاح، بدون اعتماديات):**
- سكربتات `grep`/`python` زي البوابات الحالية: التأكد إن كل زرار في شاشة له `setOnClickListener` (تحليل نصي)، وإن كل مفتاح `Cfg` بيتقرأ، وإن كل ملف `.kt` في المانيفست.
- ده **مش** إثبات وظيفي، لكنه بيمنع نوع محدد من الأخطاء (زر ميت، مفتاح ميت).

**المستوى 3 — تحقق وظيفي (محتاج جهاز/إيموليتور):**
- مسار الموسيقى: صف → تشغيل → إيقاف → استكمال → تالي → إشعار → شاشة مقفولة (10 خطوات في `JOYBOY_TEST_MATRIX` قسم 3).
- مسار التحديث: نسخة أقدم → كشف → تنزيل → تثبيت.
- مسار الريموت: جهازين على نفس الشبكة.
- كل مسار لازم يتسجل: **الجهاز · الإصدار · التاريخ · النتيجة**، ويتضاف لملف المصفوفة ده.

**المستوى 4 — ريجريشن دائم:**
- أي باگ يتلقط يتحوّل لصف في المصفوفة + (لو منطق نقي) اختبار وحدة.
- ممنوع حذف صف عشان «الاختبار بيفشل» — قاعدة السبيك 13.

## 4. اللي مش هينفع هنا (UNKNOWN)
- أي اختبار بيحتاج صوت/كاميرا/ميكروفون/شبكة حقيقية/تلفزيون/جهاز IR.
- قياس الأداء والذاكرة والبطارية.
- RTL على أحجام خطوط النظام المختلفة.

---

# المرحلة 3 — تصميم طبقة الحماية (خطة فقط، مفيش تنفيذ)

## A) بنية الاختبار — الواقع الحالي والقرار

| العنصر | الحالة الفعلية (بدليل) |
|---|---|
| إطار الاختبار | **JUnit 4.13.2 موجود أصلًا** — `app/build.gradle.kts:89` |
| org.json للاختبارات | موجود — `app/build.gradle.kts:90` |
| Android runtime في اختبارات JVM | `isReturnDefaultValues = true` — `app/build.gradle.kts:58` |
| مجلد الاختبارات | `app/src/test/java/devtests/` — **69 ملف** |
| تشغيل في CI | `gradle :app:testDebugUnitTest --tests '…'` — `.github/workflows/build.yml` (خطوة v1501) — **40 كلاس بالاسم** |
| مجلدات ميتة بتتمسح في CI | `braincoretest giftest modepromptstest nolosstest pagescantest` (سطر `for T in … rm -rf`) |
| AGP | **9.2.1** مع كومبايلر كوتلن مدمج، مفيش بلجن `kotlin-android` — `build.gradle:11` |
| Kotlin | 2.3.21 — `versions.gradle` |
| Wrapper | **مفيش `gradlew`** في الريبو؛ CI بيستخدم `gradle` من `gradle/actions/setup-gradle` |

**القرار المقترح:** **صفر اعتماديات جديدة.** نستخدم JUnit4 اللي موجود، ونضيف 4 كلاسات اختبار في `app/src/test/java/devtests/safetytest/`، ونسجّلهم في قايمة `--tests` بتاعة CI.
**بديل مرفوض:** تشغيل `testDebugUnitTest` بالكامل — بيفشل بسبب الـ5 مجلدات الميتة (حذفها تعديل في الريبو، محتاج موافقة منفصلة).

**ثغرة لازم تتقفل في نفس الخطة:** قايمة `--tests` **يدوية** → اختبار جديد ممكن يتكتب وميتشغّلش أبدًا. الحل: بوابة ساكنة (C-7 تحت) بتتأكد إن كل ملف `*Test.kt`/`*JUnit.kt` في `app/src/test` مذكور في `build.yml`.

## B) تحليل الدوال الأربعة (سلوك حالي · حدود · قابلية اختبار)

### B1 · `Recents.keyOf(r: Recent): String` — `Recents.kt:55-60`
- **المدخل:** `Recent(id, title, url, uri, posSec, durSec, subs, coverSec, ts)` — `Recents.kt:7-10` (كل الحقول `String`/`Double`/`Int`/`Long`، مفيش nullable).
- **المخرج:** `String` ببادئة واحدة من: `yt:` · `uri:` · `url:` · `id:`.
- **المنطق:** `ytIdOf` (`:49-50`) = `id` لو بيبدأ `yt:` وطوله 11 بعد الشيلة، أو regex `YT_URL_RE` (`:51`) على `url`؛ بعدها `uri` لو مش فاضي؛ بعدها `normUrl(url)`؛ بعدها `id` خام.
- **حالات حدية:** `id="yt:short"` (طول ≠ 11) → مايتقبلش كـyt؛ `uri=""` و`url=""` → `id:`؛ `url` فيه `?v=…&t=42#frag` → `normUrl` بيشيل `#` والباراميترات غير `v/id/docid/vid/video_id` ويحوّل lowercase؛ `url` بحروف كبيرة؛ `url` فيه `&` بس من غير `?` (سلوك `substringAfter('?', "")` = "") → بيرجّع `base` (احتمال سلوك غير مقصود — **فرضية تحتاج تأكيد**).
- **null:** مفيش مدخل nullable (الحقول non-null). لو `r.url` سلسلة فاضية → مفيش استثناء.
- **إدخال غلط:** `url="not a url"` → `normUrl` بترجّع نفس النص lowercase (مفيش تحقق صحة).
- **اعتماديات:** `PlayerLogic.percent` بس في getter مش مستخدم، و`YT_URL_RE`. **مفيش أندرويد**.
- **قابلية الاختبار:** ✅ نعم، منطق نقي.
- **تحسين مطلوب:** **لا شيء**.

### B2 · `Sniff.kindOf(u: String): String` — `Sniffer.kt:106-115`
- **المدخل/المخرج:** `String` → واحد من `HLS|DASH|WEBM|MKV|YT|MP4`.
- **المنطق:** بيقص عند `?` ويحوّل lowercase؛ `.m3u8`→HLS · `.mpd`→DASH · `.webm`→WEBM · `.mkv`→MKV · لو فيه `videoplayback`→YT · غير كده MP4 (افتراضي).
- **حالات حدية:** رابط `#` بس من غير `?` (الامتداد بعد `#` مايتشالش) · حروف كبيرة · `?x=.m3u8` (بيقص قبل `?` فمش بيتأثر) · نص فاضي → MP4 · `null` مستحيل (المعامل non-null).
- **اعتماديات:** `String` بس. **مفيش أندرويد**.
- **قابلية الاختبار:** ✅ نعم.
- **ملاحظة مهمة:** `Sniff.isSearchPage` (`:72-76`) بيستخدم `android.net.Uri.parse` → **مش قابل للاختبار** على JVM من غير Robolectric (مع `isReturnDefaultValues` بيرجّع `null` فالاختبار هيعدّي غلط). **مش مطلوب في المرحلة دي**، ومسجّل كقيد.
- **تحسين مطلوب:** لا شيء للـ`kindOf`.

### B3 · `CfgCodec.bool(v: Any?, d: Boolean)` و`str(v: Any?, d: String)` — `Core.kt:80-100`
- **المدخل:** `Any?` + افتراضي.
- **bool:** `null→d` · `Boolean→v` · `String→ v=="1" || equals("true", true)` · `Number→ toInt()!=0` · غير كده `d`.
- **str:** `null→d` · `String→v` · `Boolean→ "1"/"0"` · غير كده `v.toString()`.
- **حالات حدية:** `"true"`/`"TRUE"`/`"1"`/`"0"`/`"yes"` (→false) · `2`/`-1` (→true) · `0.0` (→false) · `Any()` (→d للـbool، و`toString()` للـstr) · `Long` في bool.
- **null:** معالج صريح.
- **اعتماديات:** **صفر** (object نقي) — قابل للاختبار مباشرة.
- **قابلية الاختبار:** ✅ نعم.
- **ملاحظة:** `Cfg.str/bool` نفسهم **مش** قابلين للاختبار (بيعتمدوا على `Cfg.p` الـ`lateinit` + `TrNorm.fix` + `I18n`). الاختبار على `CfgCodec` بس.
- **تحسين مطلوب:** لا شيء.

### B4 · `JT.dur(ms: Int): Long` — `JoyTokens.kt:49`
- **السلوك الحالي:** `if (reduce()) 0L else ms.toLong()`، و`reduce()` = `Cfg.bool("reduce_motion", false)` (`:46`).
- **اعتماديات:** `Cfg` → `SharedPreferences` (`Cfg.p` lateinit) → **أندرويد**. الاختبار المباشر هيرمي `UninitializedPropertyAccessException` (أو بيرجّع قيمة غلط مع `isReturnDefaultValues`).
- **قابلية الاختبار:** ❌ **مش قابلة للاختبار مستقلة** حاليًا.
- **أصغر تحسين آمن للقابلية (بيحتاج موافقة — تعديل كود إنتاج):**
  ```kotlin
  // JoyTokens.kt — نفس السلوك بالحرف، بس الدالة النقية اتفصلت
  fun durOf(ms: Int, reduce: Boolean): Long = if (reduce) 0L else ms.toLong()
  fun dur(ms: Int): Long = durOf(ms, reduce())
  ```
  - **السلوك قبل/بعد:** متطابق (دالة نقية + wrapper بيقرا الإعداد).
  - **المخاطرة:** منخفضة (نداء واحد داخلي)، لكن أي تغيير في كود الإنتاج **ممنوع** لحد موافقة Ali.
- **بديل بدون أي تعديل إنتاج:** اختبار `JT.dur` عن طريق تهيئة `Cfg.tvOv` (خريطة في الذاكرة) — بس ده بيتطلب `BrainRpc.allowed(k)` ترجّع true للمفتاح، ومش موثق إنه مقصود للاختبار → **مرفوض** (اختبار بيعتمد على تفصيلة داخلية).

## C) البوابات الساكنة السبع (تصميم)

> كل بوابة = فحص نصي/بنيوي في `dev-tests/`، بتفشل البيلد لو الثابت اتكسر. القاعدة: **تحمي ثابت معماري**، مش «الدالة موجودة».

### C-1 · `check_logstore.sh` — ثابت: «كل خطأ بيتسجل، ومفيش كتابة لوج من غير قفل»
- **الثابت:** `LogStore` هو المسار الوحيد لتسجيل الأخطاء؛ ممنوع `printStackTrace`/`System.err`/`android.util.Log` في كود التطبيق.
- **الأنماط:** `grep -rnE 'printStackTrace|System\.err|android\.util\.Log\.' app/src/main/java` = لازم صفر.
- **استثناءات مشروعة:** ملف `LogStore.kt` نفسه · مكتبة `meetube/` خارج النطاق.
- **رسالة الفشل:** «تسجيل خطأ بره LogStore: <file:line>».
- **إيجاب كاذب:** مكتبات مضمّنة في `app/src/main` (مفيش حاليًا) · تعليقات فيها النص.
- **صيانة:** قايمة أنماط قصيرة، تتحدث بس لو أضفنا مسار لوج جديد.

### C-2 · `check_notice_owner.sh` — ثابت: «رسائل المستخدم من `Notice` مش من Toast مباشر»
- **الثابت:** كل رسالة قصيرة للمستخدم بتعدّي `Notice.show`.
- **الأنماط:** `grep -rn 'Toast.makeText' app/src/main/java` = لازم صفر (أو قايمة استثناءات معتمدة).
- **استثناءات مشروعة:** `Notice.kt` نفسه (لو بيستخدم Toast داخليًا).
- **إيجاب كاذب:** Toast جوه مكتبة · تعليق.
- **⚠️ خطر:** لو فيه استخدامات Toast شرعية كثيرة، القاعدة هتكسر شغل → **لازم إحصاء أول** (خطوة تنفيذ: `grep -c` وقرار). **مش هتتنفذ قبل الإحصاء.**

### C-3 · `check_remote_owner.sh` — ثابت: «كل أمر للتلفزيون من `RemoteClient`/`RemoteRouter`»
- **الثابت:** مفيش بناء Intent/JSON خام لأوامر التلفزيون بره الطبقة.
- **الأنماط:** ممنوع تكرار قايمة الأوامر: `grep -rn '"power"\|"home_tv"\|"ok_long"' app/src/main/java` بره `IrCore.kt` (اللي فيه `Cmds`) و`RemoteRouter.kt`.
- **استثناءات:** `IrCore.kt` (تعريف `Cmds`)، `RemoteRouter.kt`، وأي ملف بيستخدم `Cmds.X` (ده مسموح).
- **رسالة الفشل:** «أمر ريموت مكتوب بالحرف بره Cmds: <file:line>».
- **إيجاب كاذب:** نصوص واجهة فيها نفس الكلمة.
- **صيانة:** تتحدث لما نضيف أمر جديد في `Cmds`.

### C-4 · `check_glass_owner.sh` — ثابت: «مفيش ألوان/أنصاف أقطار زجاج مكتوبة بالإيد في الشاشات»
- **الثابت:** الزجاج من `MtGlass`/`Glass`، والهوية من `JT`.
- **الأنماط:** في `app/src/main/java` (ما عدا `MtGlass.kt`, `Glass.kt`, `JoyTokens.kt`, `Theme.kt`): ممنوع hex 8 خانات بيدخل في `GradientDrawable`/`setColor`/`setStroke` — نطاق ضيق: `grep -rnE '(setColor|setStroke|ColorDrawable)\(0x' `.
- **استثناءات:** `SubStyle.kt` (ألوان اختيار المستخدم) · `YtSkin.kt` (بالِت يوتيوب) · `IconPackCore.kt` · `IrCatalogUi.kt` (ماركات) · سكينات التلفزيون.
- **إيجاب كاذب:** ألوان دلالية (أحمر/أخضر/أصفر) شرعية.
- **صيانة:** قايمة استثناءات مكتوبة ومحدودة.
- **ملاحظة:** v1869 كنس 24 ملف يدويًا؛ البوابة دي بتمنع رجوع العادة.

### C-5 · `check_theme_owner.sh` — ثابت: «الثيم من `Themes.current()` بس»
- **الأنماط:** ممنوع `Theme(` (بناء ثيم) بره `Theme.kt`؛ ممنوع قراءة ألوان من `MeeRes.color(` بره `Theme.kt`/`MtGlass.kt`.
- **استثناءات:** `Theme.kt`, `MtGlass.kt`, `Glass.kt` (بيقرا `Themes.current()`).
- **رسالة الفشل:** «ثيم مبني/لون مقروء بره المالك: <file:line>».
- **إيجاب كاذب:** منخفض.
- **صيانة:** قايمة صغيرة.

### C-6 · `check_task_owner.sh` — ثابت: «مفيش خيوط/طوابير تحميل بره `TaskCenter`»
- **الأنماط:** ممنوع `Thread {` جديد جوه ملفات التحميل (`BrowserDl.kt`, `Downloader.kt`, `TvDl.kt`) — لازم `TaskCenter.add(...)`.
- **استثناءات:** `Tasks.kt` نفسه · `UpdDlService.kt` (خدمة تنزيل مستقلة مقصودة) · `BgJobs`.
- **إيجاب كاذب:** خيوط قصيرة لعمليات غير تحميل.
- **⚠️ خطر:** قاعدة ممكن تكسر شغل موجود → **لازم إحصاء قبل التنفيذ**.

### C-7 · `check_test_registration.sh` — ثابت: «كل اختبار في الريبو بيتشغّل في CI»
- **الأنماط:** كل ملف `app/src/test/**/*Test.kt` أو `*JUnit.kt` لازم يكون اسمه موجود في `.github/workflows/build.yml` (داخل قايمة `--tests`).
- **استثناءات:** المجلدات الخمسة الميتة (لحد ما تتشال بموافقة).
- **رسالة الفشل:** «اختبار مش مسجّل في CI: <path>».
- **إيجاب كاذب:** منخفض.
- **صيانة:** صفر (تلقائي).

## D) معمارية الريجريشن

1. **المعرّف:** كل باگ ياخد `KI-nn` في `JOYBOY_KNOWN_ISSUES.md` (الموجود: KI-01..KI-17) + `RG-nn` في `JOYBOY_TEST_MATRIX.md`.
2. **الحد الأدنى لأي بند إصلاح (5 حقول إلزامية):** الفشل الأصلي · سيناريو إعادة الإنتاج · السلوك المتوقع · اختبار آلي (أو سبب استحالته) · المكوّنات المحمية.
3. **قاعدة الإغلاق:** مفيش `CLOSED` من غير صف في المصفوفة + نتيجة اختبار مكتوبة (أمر التشغيل + النتيجة).
4. **قاعدة البوابات:** كل باگ بيلمس ثابت محمي ببوابة → البوابة دي بتتقوّى (نمط جديد) في نفس الإصلاح.
5. **قاعدة الاختبار الآلي:** لو المنطق نقي → اختبار JUnit في `devtests/safetytest/` + تسجيله في CI. لو محتاج أندرويد → صف يدوي في المصفوفة بحالة `NOT RUN` لحد ما يتجرّب على جهاز، و**ممنوع** يتحول لـ`VERIFIED` بدونه.

## E) حدود التنفيذ — الملفات والاعتماديات بالظبط (للموافقة)

**ملفات جديدة (9):**
| # | الملف | نوع |
|---|---|---|
| 1 | `app/src/test/java/devtests/safetytest/RecentsKeyTest.kt` | اختبار JUnit (منطق نقي) |
| 2 | `app/src/test/java/devtests/safetytest/SniffKindTest.kt` | اختبار JUnit |
| 3 | `app/src/test/java/devtests/safetytest/CfgCodecTest.kt` | اختبار JUnit |
| 4 | `app/src/test/java/devtests/safetytest/JtDurTest.kt` | اختبار JUnit — **بس بعد موافقة على `durOf`** |
| 5-11 | `dev-tests/check_logstore.sh` · `check_notice_owner.sh` · `check_remote_owner.sh` · `check_glass_owner.sh` · `check_theme_owner.sh` · `check_task_owner.sh` · `check_test_registration.sh` | بوابات ساكنة |

**ملفات تتعدّل (2):**
| # | الملف | التعديل بالظبط |
|---|---|---|
| A | `.github/workflows/build.yml` | إضافة `--tests 'devtests.safetytest.RecentsKeyTest' …` لقايمة الاختبارات الموجودة (سطر واحد طويل) |
| B | `app/src/main/java/com/tttt/subtitler/JoyTokens.kt` | **اختياري ومحتاج موافقة منفصلة:** إضافة `fun durOf(ms: Int, reduce: Boolean): Long` و`dur` بيستخدمها (سلوك متطابق) |

**اعتماديات:** **صفر** (JUnit 4.13.2 و org.json موجودين).
**أثر CI:** خطوة الاختبارات هتشغّل 4 كلاسات زيادة (~ثواني). مفيش تغيير في الـjobs.
**مخاطر الريجريشن:** البوابات C-2/C-4/C-6 ممكن تفشل على كود موجود شرعي → **لازم إحصاء أول** (تشغيل كل نمط كـ`grep -c` وعرض الأرقام قبل ما تبقى بوابة blocking).
**مثال اختبار فعلي (B1):**
```kotlin
@Test fun ytLinkAndFileHaveDifferentKeys() {
    val a = Recent("x1", "t", "https://www.youtube.com/watch?v=dQw4w9WgXcQ&t=10", "", 0.0, 0.0, 0, 0.0, 1L)
    val b = Recent("x2", "t", "", "content://media/external/audio/media/42", 0.0, 0.0, 0, 0.0, 2L)
    assertEquals("yt:dQw4w9WgXcQ", Recents.keyOf(a))
    assertEquals("uri:content://media/external/audio/media/42", Recents.keyOf(b))
}
```

---

# المرحلة 3 (تكملة) — الرد على الشروط الستة

## شرط 1 · توافق JUnit مع الستاك الحالي (بدليل تشغيل فعلي)

| العنصر | القيمة الفعلية | الدليل |
|---|---|---|
| Gradle | **9.6.1** | `.github/workflows/build.yml:28` و`:74` (`gradle-version: '9.6.1'`) |
| JDK | **21 (temurin)** | `build.yml:25` و`:71` |
| AGP | **9.2.1** (كوتلن مدمج، مفيش بلجن `kotlin-android`) | `build.gradle:11` + تعليق `app/build.gradle.kts:1` |
| Kotlin | **2.3.21** | `versions.gradle` |
| JUnit | **4.13.2** (موجود، مش مقترح) | `app/build.gradle.kts:89` |
| org.json | `20240303` (للاختبارات) | `app/build.gradle.kts:90` |
| Wrapper | **مفيش `gradlew`** | `ls` — CI بيجيب Gradle بنفسه |

**الدليل الحاسم:** CI run `48722756027` (الكوميت `7806330`) — خطوة **14 «Engine isolation tests (v1501)» = success** (خطوة 13 «Engine boundaries gate» = success كمان). يعني **JUnit4 شغّال أخضر على نفس الستاك ده النهاردة**، ومفيش أي داعي لترقية Gradle/AGP/Kotlin/JUnit.
**قيد:** الاختبارات بتتشغّل في **job `build`** (مش job منفصل) وبشرط `if: steps.chg.outputs.app == 'true'` — يعني لو التعديل مش لامس `app/` الاختبارات مابتشتغلش.

**تصحيح إضافي لازم يتسجل:** كنت قلت «مفيش اختبارات آلية غير البوابات الخمسة». غلط كمان — فيه **5 اختبارات shell end-to-end** بتتشغّل في CI وبتنجح (خطوات 8–12): `ocr_download_test.sh` · `i18n_pipeline_test.sh` · `karaoke_test.sh` · `audio_extract_test.sh` · `dl_assets_test.sh`.

## شرط 2 · الاختبارات تختبر السلوك الحالي كما هو

- كل اختبار في الخطة بيوصف **اللي الكود بيعمله دلوقتي**، مش اللي المفروض.
- أي سلوك مشكوك فيه بيتسجل كـ`KI-xx` ومش بيتغيّر. أمثلة لقيتها وأنا بقرا الكود للاختبار:
  - **KI-18 (جديد):** `Recents.normUrl` — لينك فيه `&` من غير `?` (مثال: `http://h/a.mp4&x=1`) بيرجّع `base` كامل بالـ`&`، لأن `substringAfter('?', "")` بيرجّع فاضي. **الاختبار هيثبّت السلوك الحالي**، ومش هنصلحه.
  - **KI-19 (جديد):** `CfgCodec.typed` — مفتاح من نوع `INTS` بقيمة مش رقم (`"abc"`) بيرجّع **String** مش الافتراضي (`v.trim().toIntOrNull() ?: v`). الاختبار هيثبّت ده.
  - **KI-20 (جديد):** `Sniff.kindOf` — الامتداد بعد `#` (مثال `http://h/a.mp4#t=10`) بيتشال مع الـfragment فيطلع `MP4` صح، لكن `http://h/a.m3u8#x` → `HLS` (لأن القص عند `?` بس). السلوك الحالي هيتثبت زي ما هو.
- **قاعدة مكتوبة:** أي اختبار بيكشف باگ = تعليق `// KI-nn` فوقه + سطر في `JOYBOY_KNOWN_ISSUES.md`. ممنوع إصلاح في نفس الـcommit.

## شرط 3 · بوابات معمارية مش grep سطحي

كل بوابة لازم تعدّي الاختبارات الخمسة دي قبل ما تبقى blocking:
1. **تحمي ثابت حقيقي** (مش اسم دالة).
2. **قايمة استثناءات مكتوبة** في أول السكربت.
3. **رسالة فشل بتقول الملف والسطر والثابت اللي اتكسر.**
4. **إحصاء أول:** تتشغّل كـ`grep -c` على الشجرة الحالية قبل ما تبقى بوابة — لو فيه إيجابيات على كود موجود، البوابة تتحوّل لـ`warning` مش `fail` (شوف شرط 6).
5. **اختبار للبوابة نفسها:** ملف فيه حالة مخالفة معروفة (fixture) بيتأكد إن البوابة بتفشل عليه، وحالة سليمة بتتأكد إنها بتعدّي.

خريطة الإيجاب الكاذب لكل بوابة (تقدير أولي من الشجرة الحالية):
| البوابة | الثابت | إيجاب كاذب متوقع | الحكم |
|---|---|---|---|
| C-1 LogStore | كل خطأ بيتسجل عبر `LogStore` | تعليقات/نصوص فيها `System.err` · كود داخل مكتبة | إحصاء: `grep -rnE 'printStackTrace\|System\.err\|android\.util\.Log\.' app/src/main/java \| wc -l` — **لسه ماتقاسش** |
| C-2 Notice | رسائل المستخدم من `Notice` | `Toast.makeText` شرعي في شاشات معينة | **خطر عالي** — يتقاس الأول؛ لو الاستخدامات شرعية كتير، البوابة تتلغي |
| C-3 Remote | أوامر التلفزيون من `Cmds` | نصوص واجهة فيها `"power"` | متوسط — القاعدة تتحدد بـ`Cmds.` prefix بس |
| C-4 Glass | ألوان الزجاج من `MtGlass`/`JT` | ألوان دلالية (أحمر/أخضر) + `SubStyle`/`YtSkin`/`IrCatalogUi`/سكينات التلفزيون | متوسط — استثناءات مكتوبة |
| C-5 Theme | الثيم من `Themes.current()` | `MeeRes.color(` داخل `MtGlass` | منخفض |
| C-6 TaskCenter | مفيش خيوط تحميل بره `TaskCenter` | `UpdDlService`, `BgJobs` | **خطر عالي** — يتقاس الأول |
| C-7 Test registration | كل اختبار مسجّل في CI | المجلدات الخمسة الميتة | منخفض |

## شرط 4 · تصنيف موثوقية كل اختبار/بوابة

| العنصر | التصنيف |
|---|---|
| `RecentsKeyTest` (keyOf/normUrl/dedupe) | **Deterministic** (منطق نقي، بدون وقت/شبكة/أندرويد) |
| `CfgCodecTest` (bool/str/int/typed) | **Deterministic** |
| `SniffKindTest` (kindOf) | **Deterministic** |
| `JtDurTest` (durOf) | **Deterministic** — بشرط موافقة على `durOf`؛ لو لأ: **Requires Android Runtime** (ومش هيتكتب) |
| `Sniff.isSearchPage` | **Requires Android Runtime** (بيستخدم `android.net.Uri`) → **مش في الخطة** |
| `Cfg.str/bool` (الغلاف) | **Requires Android Runtime** (`Cfg.p` lateinit + `TrNorm`/`I18n`) → **مش في الخطة** |
| `JT.dur` (الغلاف اللي بيقرا الإعداد) | **Requires Android Runtime** |
| البوابات C-1…C-7 | **Deterministic** (نصية) — بس معرّضة للإيجاب الكاذب (شرط 3) |
| أي اختبار لمسارات الموسيقى/المشغّل/الريموت | **Requires Physical Device** — مش في الخطة، مسجّل في مصفوفة الاختبار اليدوي |

## شرط 5 · منع النجاح الزائف + كشف الاختبارات غير الفعّالة

**أسباب النجاح الزائف في الستاك ده تحديدًا:**
1. `isReturnDefaultValues = true` (`app/build.gradle.kts:58`) → أي نداء `android.*` بيرجّع قيمة افتراضية بدل ما يرمي. **النتيجة:** اختبار بيمس `Uri.parse` بيعدّي «بنفسجاح» وهو مش بيختبر حاجة.
2. `org.json` الحقيقي (`:90`) بس مش كل `android.*` — فرق في السلوك بين الاختبار والجهاز.
3. اختبار مش مسجّل في قايمة CI → بيتكتب وبيتقري «أخضر» وهو مش بيتشغّل.
4. اختبار `assertTrue(true)` / بدون assertion فعلي.

**الإجراءات (كلها قابلة للتنفيذ لاحقًا):**
- **قاعدة assertion:** كل `@Test` لازم فيه assertion واحد على الأقل — بوابة ساكنة C-8 مقترحة: `grep -c 'assert' file >= عدد @Test` في ملفات `devtests/safetytest/`.
- **قاعدة عدم-الأندرويد:** ملفات `safetytest/` ممنوع فيها `android.` (بوابة نصية) → بيمنع «نجاح زائف بسبب `isReturnDefaultValues`».
- **كشف الاختبارات غير الفعّالة (mutation بسيط):** قبل أي إصلاح، جرّب «طفّي» السطر اللي الاختبار بيحميه (مثلاً غيّر `"yt:"` لـ`"ytx:"` محليًا) وتأكد إن الاختبار **يفشل**. لو عدّى، الاختبار مش بيختبر حاجة. (إجراء يدوي موثّق، مش سكربت.)
- **قاعدة التسجيل:** C-7 بتمنع «اختبار مش بيتشغّل».
- **الحد الصريح:** مفيش أي اختبار في الخطة يثبت سلوك UI أو صوت أو شبكة. أي «أخضر» هنا = منطق نقي بس، ومش دليل على إن Joyboy شغّال.

## شرط 6 · تدرّج CI (إيه اللي يمنع فورًا وإيه اللي يبدأ تحذير)

| المرحلة | العنصر | الحكم في CI | شرط الترقية لـblocking |
|---|---|---|---|
| **1 (فورًا)** | 4 اختبارات `safetytest` (Deterministic) | **blocking** | — (منطق نقي، مفيش إيجاب كاذب متوقع) |
| **1 (فورًا)** | C-7 `check_test_registration.sh` | **blocking** | — |
| **1 (فورًا)** | C-1 `check_logstore.sh` + C-5 `check_theme_owner.sh` | **warning** أول أسبوعين | صفر إيجاب كاذب في 3 تشغيلات CI |
| **2** | C-3 `check_remote_owner.sh` + C-4 `check_glass_owner.sh` | **warning** | نفس الشرط + مراجعة الاستثناءات |
| **3 (مش قبل إحصاء)** | C-2 `check_notice_owner.sh` + C-6 `check_task_owner.sh` | **warning فقط، وممكن تتلغي** | إحصاء يثبت إن مفيش استخدام شرعي هيتكسر |
| **4** | C-8 (assertion ratio) | **warning** | بعد ما الاختبارات تثبت استقرار |

**آلية التحذير:** نفس نمط الموجود في `build.yml` (خطوة «Engine boundaries gate» بتطبع `::warning title=…` وبتفشل بس لو `GATE_BLOCKING=true`) — يعني النمط موجود في المشروع ومش هنخترع حاجة.

---

# المرحلة 3 — النسخة النهائية للمراجعة (بعد ملاحظات علي الأربعة)

> **النسخة دي بتلغي وتستبدل** قسم «المرحلة 3» الأصلي و«الرد على الشروط الستة» في نقطة `JtDurTest` بس (الباقي زي ما هو).

## 1) استبعاد `JtDurTest` من خطة الاختبارات → طلب موافقة منفصل

**مش في خطة التنفيذ.** السبب: `JT.dur` بيقرا `Cfg.bool("reduce_motion")` → `Cfg.p` (SharedPreferences) → **Requires Android Runtime**، ومش قابل للاختبار من غير تعديل كود إنتاج.

**طلب موافقة منفصل (مش مدموج):**
| البند | التفاصيل |
|---|---|
| الملف | `app/src/main/java/com/tttt/subtitler/JoyTokens.kt` |
| التغيير | إضافة `fun durOf(ms: Int, reduce: Boolean): Long = if (reduce) 0L else ms.toLong()` + `fun dur(ms: Int): Long = durOf(ms, reduce())` |
| السلوك قبل/بعد | متطابق (الدالة النقية + غلاف بيقرا الإعداد) |
| المخاطرة | منخفضة (نداء داخلي واحد)، لكنه **تعديل كود إنتاج** |
| لو اترفض | `JtDurTest` مش هيتكتب، و`JT.dur` يفضل **Requires Android Runtime** ومسجّل كذا |

## 2) آلية كشف الاختبارات اللي بتعدّي من غير ما تختبر (Mutation Plan)

**القاعدة:** لكل اختبار، تغيير مقصود في **السطر المحمي** في كود الإنتاج (مؤقت، مش متكومت) → الاختبار **لازم يفشل**. لو عدّى، الاختبار مش بيختبر السلوك. النتيجة تتسجل في جدول تحت في نفس الملف.

| # | الاختبار | الطفرة المقصودة (في كود الإنتاج) | لازم يحصل |
|---|---|---|---|
| M1 | `RecentsKeyTest` | `Recents.kt:56` — غيّر `"yt:"` لـ`"ytx:"` | اختبار `assertEquals("yt:dQw4w9WgXcQ", …)` يفشل |
| M2 | `RecentsKeyTest` | `Recents.kt:67` — شيل `"v"` من قايمة `keep` | اختبار الـ`normUrl` (بقاء `?v=`) يفشل |
| M3 | `RecentsKeyTest` | `Recents.kt:57` — غيّر `"uri:"` لـ`"file:"` | اختبار الملف المحلي يفشل |
| M4 | `SniffKindTest` | `Sniffer.kt:109` — غيّر `".m3u8" -> "HLS"` لـ`"M3U8"` | اختبار HLS يفشل |
| M5 | `SniffKindTest` | `Sniffer.kt:113` — شيل شرط `videoplayback` | اختبار YT يفشل (هيرجع MP4) |
| M6 | `CfgCodecTest` | `Core.kt` — `v == "1"` → `v == "1" && false` | اختبار `bool("1")` يفشل |
| M7 | `CfgCodecTest` | `Core.kt` — `is Boolean -> if (v) "1" else "0"` → `"true"/"false"` | اختبار `str(true)` يفشل |
| M8 | `CfgCodecTest` | `Core.kt` — `is Number -> v.toInt() != 0` → `v.toInt() > 0` | اختبار `bool(-1)` يفشل |

**إجراء التنفيذ (يدوي وموثّق، مش سكربت):** لكل صف — طبّق الطفرة → `gradle :app:testDebugUnitTest --tests '<الكلاس>'` → سجّل «فشل زي المتوقع» → ارجع الملف (`git checkout -- <file>`).
**قاعدة الإغلاق:** أي اختبار مش بيفشل على طفرته = **مرفوض** (يتكتب من جديد أو يتشال).
**الجدول الناتج بيتسجل هنا** (عمود: الطفرة · الأمر · النتيجة · التاريخ · مين نفّذ).

## 3) بوابة تسجيل الاختبارات — كشف آلي مش ذاكرة

**الفكرة:** مقارنة **ملفات `*Test.kt`/`*JUnit.kt` على القرص** بـ**قايمة `--tests` في `.github/workflows/build.yml`**.

**الأرقام الحقيقية النهاردة (اللي البوابة هتلاقيه):**

| المقياس | القيمة |
|---|---|
| ملفات اختبار على القرص | **69** |
| مدخلات `--tests` في CI | **38** |
| على القرص ومش في CI | **32** (منهم الخمسة اللي CI بيمسحهم: `BrainCoreTest`, `GifTest`, `ModePromptsTest`, `NoLossTest`, `PageScanTest`) |
| في CI ومش على القرص | **1** (`devtests.pairtest.MinimalPairsJUnit` — الملف مش موجود؛ الـstep بيعدّي لأن Gradle بيفشل بس لو **مفيش أي** فلتر طابق) |

**النتيجة المهمة:** لو البوابة اشتغلت blocking من أول يوم، هتفشل بـ32 مخالفة على كود موجود. عشان كده:

1. **`dev-tests/ci-test-baseline.txt`** = الـ32 اسم الحاليين (لقطة مسجّلة، مش استثناء أبدي).
2. **القاعدة:** أي ملف اختبار **مش في الـbaseline** ومش في قايمة `--tests` = **فشل فوري**.
3. **تنبيه مستمر:** الـ32 اللي في الـbaseline بيتطبعوا كـ`::warning` كل تشغيل — لحد ما يتشالوا واحد واحد (قرار منفصل لكل واحد: يتسجّل في CI أو يتشال).
4. **كشف الميت:** المدخلات في CI اللي مالهاش ملف = `::warning` (مثال حالي: `MinimalPairsJUnit`).

**السكربت (تصميم):**
```bash
# dev-tests/check_test_registration.sh
LISTED=$(grep -oE -- "--tests '[^']+'" .github/workflows/build.yml | sed "s/--tests '//;s/'//" | sort -u)
DISK=$(find app/src/test -name '*Test.kt' -o -name '*JUnit.kt' | sed 's|.*/||;s|\.kt$||' | sort -u)
BASE=$(sort -u dev-tests/ci-test-baseline.txt)
NEW=$(comm -23 <(echo "$DISK") <(echo "$LISTED" | sed 's/.*\.//') | comm -23 - <(echo "$BASE"))
[ -z "$NEW" ] || { echo "اختبار مش مسجّل في CI:"; echo "$NEW"; exit 1; }
```
**حدودها:** بتقارن **أسماء الملفات/الكلاسات**؛ لو كلاس واحد فيه أكتر من `@Test` ومسجّل باسمه، البوابة مش بتشوف الفرق (مقبول: Gradle بيشغّل الكلاس كله).

## 4) إثبات إن تعديل `build.yml` مش بيستبعد أي اختبار موجود

**شكل التعديل:** سطر `gradle :app:testDebugUnitTest` الموجود بياخد **3 وسائط `--tests` زيادة في آخره**. مفيش حذف، مفيش إعادة ترتيب، مفيش تغيير في أي وسيط موجود.

| العنصر | قبل | بعد | الفرق |
|---|---|---|---|
| وسائط `--tests` | **38** | **41** | +3 (`safetytest.RecentsKeyTest`, `safetytest.SniffKindTest`, `safetytest.CfgCodecTest`) |
| اختبارات shell في job `build` | **5** (خطوات 8–12) | **5** | 0 |
| بوابات ثابتة في CI | `check_engine_boundaries` (خطوة 13) | نفسها + الجديدة (warning) | 0 محذوف |
| ملفات اختبار على القرص | 69 | 72 | +3 |
| jobs | 3 (`no-gemini` · `build` · `detekt`) | 3 | 0 |

**إثبات آلي مطلوب وقت التنفيذ (يُرفق في الـcommit):**
```bash
# قبل التعديل
git show HEAD:.github/workflows/build.yml | grep -oE -- "--tests '[^']+'" | sort > /tmp/before.txt
# بعد التعديل
grep -oE -- "--tests '[^']+'" .github/workflows/build.yml | sort > /tmp/after.txt
comm -23 /tmp/before.txt /tmp/after.txt   # لازم يكون فاضي = مفيش اختبار اتشال
wc -l /tmp/before.txt /tmp/after.txt      # 38 ثم 41
```
**الشرط:** `comm -23` فاضي + `wc -l` = 38/41. أي انحراف = التعديل مرفوض.

## 5) فصل سجل تدقيق Player.kt والمحركات

- نتايج التدقيق **معزولة** في قسم «المرحلة 4» في `JOYBOY_KNOWN_ISSUES.md` (KI-21…KI-29) و`JOYBOY_FEATURE_REGISTRY.md`، **مش** في ملف الخطة.
- ملف الخطة التنفيذية = `JOYBOY_TEST_MATRIX.md` بس (القسم ده + قسم المرحلة 3).
- **لو علي عايز ملف منفصل باسم** (مثلاً `JOYBOY_PLAYER_ENGINES_AUDIT_LOG.md`): ده **ملف سابع** خارج المصرّح بيه — محتاج موافقته الصريحة، وأنا جاهز أعمله في ثانية.

## 6) النسخة النهائية — قايمة الملفات الدقيقة والتغيير في كل ملف

| # | الملف (مسار دقيق) | نوع | التغيير المقترح بالظبط | أثر CI |
|---|---|---|---|---|
| 1 | `app/src/test/java/devtests/safetytest/RecentsKeyTest.kt` | جديد | 5 اختبارات JUnit4 على `Recents.keyOf`/`normUrl`/`dedupe` (سلوك حالي) | +1 `--tests` |
| 2 | `app/src/test/java/devtests/safetytest/SniffKindTest.kt` | جديد | 6 اختبارات على `Sniff.kindOf` | +1 `--tests` |
| 3 | `app/src/test/java/devtests/safetytest/CfgCodecTest.kt` | جديد | 8 اختبارات على `CfgCodec.bool/str/int/typed` | +1 `--tests` |
| 4 | `dev-tests/check_test_registration.sh` | جديد | بوابة مقارنة القرص/CI + baseline | خطوة جديدة (**blocking**) |
| 5 | `dev-tests/ci-test-baseline.txt` | جديد | الـ32 اسم الحاليين (لقطة) | — |
| 6 | `dev-tests/check_logstore.sh` | جديد | ممنوع `printStackTrace`/`System.err`/`android.util.Log` بره `LogStore` | خطوة جديدة (**warning** أول) |
| 7 | `dev-tests/check_theme_owner.sh` | جديد | ممنوع بناء `Theme(` بره `Theme.kt` · ممنوع `MeeRes.color(` بره `Theme.kt`/`MtGlass.kt` | خطوة جديدة (**warning** أول) |
| 8 | `dev-tests/check_remote_owner.sh` | جديد | ممنوع تكرار قايمة `Cmds` بالحرف بره `IrCore.kt`/`RemoteRouter.kt` | خطوة جديدة (**warning**) |
| 9 | `dev-tests/check_glass_owner.sh` | جديد | ممنوع ألوان زجاج مكتوبة بالإيد بره `Glass.kt`/`MtGlass.kt`/`JoyTokens.kt` (بقايمة استثناءات) | خطوة جديدة (**warning**) |
| 10 | `dev-tests/check_notice_owner.sh` | جديد | ممنوع `Toast.makeText` بره `Notice.kt` — **مش هتتنفذ قبل إحصاء** | (**warning** / ممكن تتلغي) |
| 11 | `dev-tests/check_task_owner.sh` | جديد | ممنوع خيوط تحميل بره `TaskCenter` — **مش هتتنفذ قبل إحصاء** | (**warning** / ممكن تتلغي) |
| 12 | `.github/workflows/build.yml` | **تعديل** | 3 وسائط `--tests` في آخر السطر الموجود + خطوة تشغيل البوابات الجديدة (blocking/warning حسب الجدول) | +3 اختبارات، +خطوات بوابات |
| — | `JoyTokens.kt` | **مؤجل** | `durOf` — **طلب موافقة منفصل** (مش في الخطة) | — |

**اعتماديات جديدة: صفر.** **ملفات إنتاج تتغيّر في الخطة: صفر.**
**أعلى المخاطر:** البوابتان 10 و11 (إيجاب كاذب) — لسه ماتقاسوش على الشجرة.

---

# المرحلة 3 — النسخة النهائية 2 (بعد حسم النقاط الخمس)

> النسخة دي **تحل محل** قسم «النسخة النهائية» في البنود 2 و3 و4 و5. الباقي زي ما هو.

## 1) بوابة التسجيل — ثنائي الاتجاه (Three-way)

البوابة بتقارن **تلات مصادر** وبتفشل/تحذّر لكل اتجاه على حدة:

| الاتجاه | القاعدة | الحكم |
|---|---|---|
| **A** ملف `*Test.kt` على القرص → مسجّل في `--tests` أو في `ci-test-baseline.txt` | أي ملف جديد مش في الاتنين | **FAIL** |
| **A′** ملف في `ci-test-baseline.txt` | بيطلع `::warning` كل تشغيل + لازم يكون له صف في جدول الخروج | **WARN** |
| **B** مدخل `--tests` → ملفه موجود فعلًا | أي مدخل بلا ملف | **FAIL** لو مش في `ci-dead-entries.txt` · **WARN** لو فيه |
| **C** مدخل في `ci-dead-entries.txt` | كل تشغيل بيتطبع + تاريخ | **WARN** (مؤقت) |

**الوضع الحقيقي النهاردة (بدليل من الشجرة):**
- الاتجاه A: 69 ملف على القرص · 38 مدخل في CI · منهم **37** ليهم ملف فعلًا · **32** ملف على القرص مش مسجّل (69 − 37 = 32).
- الاتجاه B: 38 مدخل · 37 ليهم ملف · **1 ميت** = `devtests.pairtest.MinimalPairsJUnit` (مفيش `MinimalPairsJUnit` على القرص خالص — `find app/src/test -iname '*minimal*'` فاضي).
- الاتجاه C: ملف `ci-dead-entries.txt` فيه سطر واحد بالمدخل الميت + سبب + تاريخ رصده.

**الحساب الصح:** 69 ملف · 38 مدخل · مدخل واحد ميت (`MinimalPairsJUnit` مالهوش ملف) → **37** مدخل ليهم ملف · الملفات المش مسجّلة = 69 − 37 = **32**. (الطرح المباشر 69 − 38 = 31 بيطلع غلط لأن المدخل الميت بيخصم ملف مش موجود أصلًا.)

## 2) الـbaseline — مفيش تحديث تلقائي، ومفيش استثناء دائم

- **`dev-tests/ci-test-baseline.txt`** = ملف مسطّح بصيغة `اسم-الكلاس<TAB>الحالة<TAB>تاريخ-الرصد`. **ممنوع أي سكربت يكتب فيه.** الإضافة بس بمراجعة صريحة (تعديل يدوي في PR + سبب مكتوب).
- **`dev-tests/ci-baseline-plan.md`** = جدول لكل واحد من الـ32: الحالة الحالية · ليه مش في CI · خطة الخروج (3 خيارات: يتسجّل في CI · يتشال من الريبو · يتحوّل لاختبار مسجّل بعد إصلاح تجميعه) · تاريخ مستهدف.
- **سقف زمني:** البوابة بتحذّر لو عدد سطور الـbaseline **ما قلّش** خلال 30 يوم (يُقاس من تاريخ الرصد) — يعني الاستثناء مؤقت بحكم البناء، مش بحكم النية.
- **الخمسة الميتة** (`BrainCoreTest` · `GifTest` · `ModePromptsTest` · `NoLossTest` · `PageScanTest`) ليهم صف في الخطة بحالة «حذف مرشّح — CI بيمسحهم أصلًا» وقرار منفصل مطلوب.

## 3) Mutation Testing — آلية قابلة لإعادة التشغيل (مش تجربة يدوية)

**الملفات:**
- `dev-tests/mutation-plan.tsv` — جدول الطفرات: `id<TAB>file<TAB>search<TAB>replace<TAB>test-class<TAB>expected`.
- `dev-tests/mutation_check.sh` — مشغّل بياخد `id` أو `all` وبيعمل الخطوات دي بالترتيب:

```
لكل طفرة:
 1. تطبيق: python3 - <<  استبدال واحد فقط (search → replace) في الملف
 2. إثبات التطبيق: [ عدد المطابقات قبل == 1 ] و [ sha256 بعد != sha256 قبل ]  ← لو لا: فشل فوري «الطفرة ماتطبقتش»
 3. تشغيل: gradle :app:testDebugUnitTest --tests '<test-class>'
 4. إثبات الفشل بسبب الطفرة: لازم exit != 0، ولازم اسم الاختبار الفاشل يطابق اللي في الخطة
 5. استرجاع: git checkout -- <file>
 6. إثبات النظافة: git status --porcelain للملف ده = فاضي + sha256 == sha256 الأصلي
 7. تسجيل: صف في dev-tests/mutation-log.tsv (الطفرة · الأمر · exit code · الاختبار الفاشل · التاريخ · SHA قبل/بعد)
```

**فين بتشتغل:** **عملية قبول أولية (acceptance) — مش في CI.** السبب: بتعدّل ملفات إنتاج مؤقتًا؛ تشغيلها في CI معناه كتابة في الشجرة أثناء البناء وخطر سباق مع بقية الخطوات.
**مسار الترقية (اختياري لاحقًا):** job منفصل بـ`workflow_dispatch` على نسخة معزولة (checkout في مجلد تاني) — بيتفعّل بقرار منفصل بعد ما يثبت استقراره.
**شرط القبول:** 8/8 طفرات = «فشل زي المتوقع» + «git نظيف بعدها». أي طفرة عدّت = الاختبار مرفوض.

## 4) CI Preservation — إثبات كامل مش `comm` لوحده

**`dev-tests/ci_snapshot.sh`** (جديد) بيلتقط لقطة JSON قبل وبعد التعديل:
```json
{
  "tests_on_disk": ["...31/69 أسماء..."],
  "ci_tests_args": ["...38 مدخل..."],
  "ci_shell_tests": ["ocr_download_test.sh","i18n_pipeline_test.sh","karaoke_test.sh","audio_extract_test.sh","dl_assets_test.sh"],
  "ci_gate_steps": ["Engine boundaries gate (v1519)"],
  "ci_jobs": ["detekt","no-gemini","build"],
  "executed_tests": ["...من app/build/test-results/testDebugUnitTest/*.xml..."],
  "executed_count": 0
}
```
**قواعد المقارنة (كلها لازم تعدّي):**
| القاعدة | الاختبار |
|---|---|
| مفيش ملف اختبار قائم اختفى | `tests_on_disk_before - after` = ∅ |
| مفيش مدخل `--tests` قائم اختفى | `ci_tests_args_before - after` = ∅ |
| الزيادة المتوقعة بالظبط | `after - before` = 3 أسماء `safetytest.*` |
| السكربتات الخمسة زي ما هي | المجموعة **متساوية** قبل/بعد |
| الـjobs التلاتة زي ما هم | المجموعة **متساوية** قبل/بعد |
| الاختبارات المنفَّذة فعليًا | `executed_count_after >= executed_count_before` (من XML)، وكل اسم في `before` موجود في `after` |
| البوابات | `ci_gate_steps_after ⊇ ci_gate_steps_before` |

**دليل التنفيذ وقت التنفيذ:** اللقطتين + نتيجة كل قاعدة تتسجل في `dev-tests/ci-preservation-report.md` وتترفق في التقرير.

## 5) Notice و TaskCenter — warning دائم لحد إثبات البراءة

- الاتنين **warning** في الـCI، ومينفعش يتحوّلوا blocking غير بعد: (أ) إحصاء كامل على الشجرة (`grep -c` لكل نمط + قايمة كل الملفات المطابقة)، (ب) صفر إيجاب كاذب في 3 تشغيلات، (ج) مراجعة بشرية لقايمة الاستثناءات.
- **إمكانية الإلغاء موثقة:** لو الإحصاء ورّى إن النمط مش بيعبّر عن ثابت معماري حقيقي (مثلاً `Toast` مستخدم بشكل شرعي في 20 مكان)، البوابة **بتتلغي** — والسبب بيتكتب في `dev-tests/README-gates.md`.
- البوابة **مش هتتحول blocking تلقائيًا**؛ القرار مكتوب ومؤرخ.

## 6) قايمة الملفات النهائية 2

| # | الملف | نوع | التغيير | أثر CI |
|---|---|---|---|---|
| 1 | `app/src/test/java/devtests/safetytest/RecentsKeyTest.kt` | جديد | 5 اختبارات (سلوك حالي) | +1 `--tests` |
| 2 | `app/src/test/java/devtests/safetytest/SniffKindTest.kt` | جديد | 6 اختبارات | +1 `--tests` |
| 3 | `app/src/test/java/devtests/safetytest/CfgCodecTest.kt` | جديد | 8 اختبارات | +1 `--tests` |
| 4 | `dev-tests/check_test_registration.sh` | جديد | بوابة ثنائية الاتجاه (A/A′/B/C) | خطوة **blocking** |
| 5 | `dev-tests/ci-test-baseline.txt` | جديد | **32** صف (ملف · حالة · تاريخ) — **يدوي فقط** | — |
| 6 | `dev-tests/ci-baseline-plan.md` | جديد | خطة خروج لكل صف + سقف 30 يوم | — |
| 7 | `dev-tests/ci-dead-entries.txt` | جديد | المدخل الميت (`MinimalPairsJUnit`) + سبب + تاريخ | — |
| 8 | `dev-tests/mutation-plan.tsv` | جديد | 8 طفرات (file/search/replace/test/expected) | — |
| 9 | `dev-tests/mutation_check.sh` | جديد | مشغّل الطفرات (تطبيق/إثبات/تشغيل/استرجاع/تسجيل) | **مش في CI** (قبول أولي) |
| 10 | `dev-tests/mutation-log.tsv` | جديد | سجل النتايج (بيتولّد من التشغيل) | — |
| 11 | `dev-tests/ci_snapshot.sh` | جديد | لقطة JSON للحفظ قبل/بعد | — |
| 12 | `dev-tests/ci-preservation-report.md` | جديد | نتيجة المقارنة وقت التنفيذ | — |
| 13 | `dev-tests/check_logstore.sh` | جديد | ممنوع لوج بره `LogStore` | **warning** أول |
| 14 | `dev-tests/check_theme_owner.sh` | جديد | الثيم من `Themes.current()` | **warning** أول |
| 15 | `dev-tests/check_remote_owner.sh` | جديد | أوامر الريموت من `Cmds` | **warning** |
| 16 | `dev-tests/check_glass_owner.sh` | جديد | ألوان الزجاج من `Glass`/`MtGlass`/`JT` | **warning** |
| 17 | `dev-tests/check_notice_owner.sh` | جديد | Toast من `Notice` | **warning دائم** (تحويل بقرار) |
| 18 | `dev-tests/check_task_owner.sh` | جديد | خيوط التحميل من `TaskCenter` | **warning دائم** (تحويل بقرار) |
| 19 | `dev-tests/README-gates.md` | جديد | شرح كل بوابة + سبب وجودها + إمكانية إلغائها | — |
| 20 | `.github/workflows/build.yml` | **تعديل** | 3 وسائط `--tests` + خطوات البوابات (blocking/warning حسب الجدول) | +3 اختبارات +خطوات |

**ممنوع في الخطة دي:** تعديل `JoyTokens.kt` · أي dependency · أي Compose · أي حذف/إعادة هيكلة · أي commit/push.

---

# المرحلة 3 — النسخة النهائية 3 (شروط القبول الأربعة)

> النسخة دي **تحل محل** البنود 1 و3 و4 من «النسخة النهائية 2». لسه: مفيش تنفيذ.

## 1) Mutation Testing — آلية مشدّدة (قبل / أثناء / بعد)

**قبل كل طفرة (Pre-flight — أي شرط يفشل = السكربت بيقف ومش بينفّذ):**
```
1. git status --porcelain  → لازم فاضي تمامًا (ممنوع أي تعديل غير محفوظ في أي مكان في الشجرة)
2. نسخ الملف الأصلي إلى /tmp/mutation-backup/<id>-<file>  + تسجيل sha256 قبل
3. تسجيل اسم الكلاس المستهدف + اسم الـtest method المتوقع فشله (من mutation-plan.tsv)
```

**أثناء التشغيل:**
```
4. تطبيق استبدال واحد (search→replace)  →  إثبات: عدد المطابقات قبل = 1 و sha256 بعد ≠ قبل
5. gradle :app:testDebugUnitTest --tests '<الكلاس>' --rerun-tasks --no-build-cache
   (--rerun-tasks = مفيش UP-TO-DATE، و--no-build-cache = مفيش نتيجة كاش قديمة)
6. تشغيل الكلاس المستهدف **منفردًا** (فلتر واحد بس) عشان نسبة الفشل تبقى قاطعة
7. تحليل نتيجة الفشل (مش مجرد exit code):
   - لو اللوج فيه 'e: ' أو 'Compilation error' أو 'Could not resolve' → **الطفرة غير صالحة (INVALID)**: مفيش اختبار اتعمل، والخطأ في تصميم الطفرة
   - لازم ملف XML الخاص بالكلاس: tests >= 1 و failures == 1 واسم الـtest الفاشل == المتوقع في الخطة
   - أي حالة تانية (fails بسبب اختبار تاني / أكثر من فشل / 0 tests) → **مرفوض**
```

**بعد الطفرة:**
```
8. استرجاع الملف من النسخة المحفوظة (/tmp/mutation-backup/…) — مش git checkout (عشان الحالة الأصلية بالبايت)
9. إثبات: sha256 بعد الاسترجاع == sha256 قبل  +  git status --porcelain فاضي
10. تسجيل صف في mutation-log.tsv: id · file · sha256 قبل/بعد · الأمر · exit · اسم الـtest الفاشل · الحكم (PASS/INVALID/REJECT) · التاريخ
```
**القبول:** 8/8 بحكم `PASS`. أي `INVALID` = تعديل خطة الطفرة وإعادة. **مش في CI** (بتعدّل ملفات إنتاج) — قبول أولي، والترقية بـ`workflow_dispatch` على checkout معزول بقرار منفصل.

## 2) CI Snapshot — إثبات بالاسم مش بالعدد

- الاختبارات التلاتة الجديدة لازم تظهر **بالاسم الكامل** في `app/build/test-results/testDebugUnitTest/*.xml`:
  - `devtests.safetytest.RecentsKeyTest` — `tests>=5` · `failures=0` · `skipped=0`
  - `devtests.safetytest.SniffKindTest` — `tests>=6` · `failures=0` · `skipped=0`
  - `devtests.safetytest.CfgCodecTest` — `tests>=8` · `failures=0` · `skipped=0`
- **ممنوع** الاعتماد على `executed_count` الإجمالي لوحده — العدد ممكن يزيد واختبار منهم يكون skipped.
- كل اسم في `executed_tests` **قبل** لازم يكون موجود **بعد** (مجموعة جزئية)، + التلاتة الجديدة موجودة.
- الفشل في أي اسم = **FAIL** حتى لو الإجمالي زاد.

## 3) Baseline و Dead Entries — حماية من التحديث التلقائي

| الحماية | التفاصيل |
|---|---|
| بصمة الملفات | `dev-tests/ci-baseline.sha256` فيه هاش `ci-test-baseline.txt` و`ci-dead-entries.txt` |
| فحص البصمة | البوابة بتقارن الهاش الحالي بالمسجّل → اختلاف = **FAIL** («الـbaseline اتغيّر من غير مراجعة») |
| ممنوع الكتابة من السكربتات | فحص نصي: أي سكربت في `dev-tests/` بيكتب في الملفين (`>` أو `>>` أو `sed -i`) = **FAIL** |
| الإضافة/الإزالة | تتطلب تعديل **الملف + الهاش + سطر في `ci-baseline-plan.md`** (السبب · التاريخ · مين راجع) في نفس التغيير المراجع |
| التحذيرات | ممنوع تتحول استثناء دائم — سقف 30 يوم بيتحسب من `تاريخ-الرصد`، والبوابة بتحذّر لو العدد ما قلّش |

## 4) شكل التقرير النهائي (5 خانات إلزامية)

| الخانة | إيه اللي يدخل فيها |
|---|---|
| **المنفذ** | كل ملف/سكربت/اختبار اتعمل، بالأمر اللي اتعمل بيه |
| **المختبر بنجاح** | الاختبارات اللي عدّت + الدليل (اسم الكلاس · عدد tests · failures=0) + الطفرات اللي فشلت زي المتوقع |
| **الفاشل** | أي اختبار/بوابة/طفرة فشلت + السبب + الملف والسطر |
| **غير المختبر** | اللي لسه محتاج جهاز/إيموليتور أو مفيش تغطية ليه (بما فيهم كل مسارات UI/الصوت/الشبكة) |
| **التحذيرات المتبقية** | كل `::warning` في الـCI + الـ32 في الـbaseline + المدخل الميت + بوابات Notice/TaskCenter |

## 5) قايمة الملفات — تحديث (+1)

تتضاف للقايمة السابقة (20 بند): **`dev-tests/ci-baseline.sha256`** (بصمة الملفين المحميين) → الإجمالي **21 بند** (19 جديد + 1 تعديل `build.yml` + 1 بصمة).
**الحدود سارية:** مفيش ملفات إنتاج · مفيش `JoyTokens.kt` · مفيش Dependencies · مفيش Compose · مفيش حذف/إعادة هيكلة · مفيش commit/push.

---

# المرحلة 3 — آلية التنفيذ النهائية (worktree معزول + سلامة المستودع)

## 1) فحص البيئة الفعلي (تم النهاردة، 2026-12-11)

| العنصر | النتيجة | الدليل |
|---|---|---|
| `gradle` | **مش موجود** | `which gradle` → `gradle: NOT FOUND` |
| `java` | **11.0.30** (OpenJDK 11) | `java -version` |
| JDK المطلوب | **21** (CI: `temurin 21`) + `compileOptions 17` + AGP 9.2.1 | `build.yml:25/71` · `app/build.gradle.kts` |
| `git` | **2.34.1** — بيدعم `git worktree` | `git --version` |
| حالة الريبو دلوقتي | branch `main` · HEAD `7806330` · `git status` = **6 ملفات `??`** (ملفات التوثيق دي بس) | `git status --porcelain` |
| `gradlew` في الريبو | **مفيش** (CI بيجيب Gradle بنفسه) | `ls` |

### الحكم: **Mutation Testing متوقف — مفيش بيئة تشغيل آمنة**
- مفيش Gradle، و JDK 11 مش كافي لـAGP 9.2.1 (اللي محتاج 17+ والـCI بيستخدم 21).
- يعني **حتى الاختبارات التلاتة نفسها مش هتتشغّل هنا**. أي «أخضر» لازم يجي من CI.
- **ممنوع أي التفاف:** مش هنشغّل `kotlinc` يدوي ولا نعمل stub — الطفرة لازم تتشغّل بـGradle الحقيقي على نفس الستاك (9.6.1 + JDK 21) وإلا مش دليل.

### البديلان (كل واحد يحتاج موافقة منفصلة)
| الخيار | إيه اللي بيحصل | شرطه |
|---|---|---|
| **1) بيئة آمنة محليًا** | تتوفر صورة/كونتينر فيه JDK 21 + Gradle 9.6.1 + نفس `~/.gradle` caches | موافقة على تجهيز البيئة |
| **2) CI معزول** | job جديد `workflow_dispatch` بيعمل checkout في مجلد تاني، يطبّق الطفرة، يشغّل الكلاس، يسترجع، ويطلّع اللوج — من غير ما يلمس main | موافقة على تعديل `build.yml` + push (والبوش موقوف حاليًا بقرار علي) |

## 2) آلية الـworktree المعزول (مصممة وجاهزة، ومش هتشتغل لحد ما البيئة تتوفر)

```
# 0) بوابة بيئة: لو gradle مش موجود أو java < 17 → خروج فوري برسالة، مفيش تنفيذ
dev-tests/mutation-preflight.sh

# 1) تحقق من نظافة المستودع الأصلي قبل أي حاجة
git -C <REPO> status --porcelain   → لازم فاضي (أو الـ6 ملفات توثيق معروفة بس، ومش بنلمسها)
BRANCH_BEFORE=$(git -C <REPO> branch --show-current)
HEAD_BEFORE=$(git -C <REPO> rev-parse HEAD)

# 2) worktree معزول (مش clone، ومش checkout في المستودع الأصلي)
git -C <REPO> worktree add --detach /tmp/joyboy-mut-<id> $HEAD_BEFORE

# 3) كل الطفرات جوه /tmp/joyboy-mut-<id> فقط
#    (backup بالبايت · sha256 قبل/بعد · تطبيق واحد · rerun-tasks + no-build-cache · تحقق من الفشل المتوقع · استعادة · تسجيل)

# 4) تنظيف
git -C <REPO> worktree remove --force /tmp/joyboy-mut-<id>
git -C <REPO> worktree prune

# 5) تحقق نهائي من المستودع الأصلي (مستقل تمامًا عن نجاح الـworktree)
BRANCH_AFTER == BRANCH_BEFORE · HEAD_AFTER == HEAD_BEFORE · git status --porcelain متطابق حرفيًا
+ مفيش worktree مسجّل: git -C <REPO> worktree list | wc -l == 1
```
**ممنوع في كل المسار:** `git commit` · `git push` · `git reset` · `git checkout -- <file>` (الاستعادة بمنسوخ بايت + مطابقة `sha256`).
**قاعدة صريحة:** نجاح الـworktree **مش** دليل على نظافة المستودع الأصلي — الفحصين مستقلين (قسم 3).

## 3) خطوات التحقق من سلامة المستودع الأصلي (قبل/بعد، مستقلة)

| # | الفحص | أداة | معيار النجاح |
|---|---|---|---|
| V1 | نفس الفرع | `git branch --show-current` | متطابق |
| V2 | نفس HEAD | `git rev-parse HEAD` | متطابق |
| V3 | نفس `git status` | `git status --porcelain` | متطابق **حرفيًا** (سطر بسطر، بنفس الترتيب) |
| V4 | مفيش worktree متسيّب | `git worktree list` | سطر واحد بس (المستودع الأصلي) |
| V5 | مفيش تعديل في ملفات الإنتاج | `git diff --stat` | فاضي |
| V6 | الملفات المتتبعة سليمة | `git diff --stat HEAD` + `git ls-files -m` | فاضي |
| V7 | بصمة الملفات اللي اتلمست في الطفرات | `sha256sum` قبل/بعد | متطابقة |
| V8 | مفيش ملفات جديدة في الريبو | `git status --porcelain | grep '^??'` | بس الـ6 ملفات توثيق المعروفة |

## 4) القيد اللي لازم علي يعرفه (مهم)
**مفيش طريقة نطلّع دليل تنفيذ حقيقي من غير CI.** الاختبارات والطفرات محتاجة Gradle 9.6.1 + JDK 21، والاتنين مش موجودين هنا، والبوش على main موقوف بقرار علي.
يعني: **تنفيذ الخطة = كتابة الملفات فقط**، وأي «أخضر» لازم يجي من تشغيل CI — واللي بدوره محتاج إما (أ) بوش لفرع، أو (ب) تشغيل يدوي من علي على GitHub Actions.
**مفيش دليل تنفيذ قبل ده، ومش هدّعي غيره.**

## 5) القايمة النهائية (22 بند)

| النوع | العدد | التفاصيل |
|---|---|---|
| ملفات اختبار جديدة | 3 | `app/src/test/java/devtests/safetytest/{RecentsKeyTest,SniffKindTest,CfgCodecTest}.kt` |
| سكربتات/بيانات بوابات | 15 | `check_test_registration.sh` · `ci-test-baseline.txt` · `ci-baseline-plan.md` · `ci-baseline.sha256` · `ci-dead-entries.txt` · `mutation-plan.tsv` · `mutation_check.sh` · `mutation-log.tsv` · `mutation-preflight.sh` · `ci_snapshot.sh` · `ci-preservation-report.md` · `check_logstore.sh` · `check_theme_owner.sh` · `check_remote_owner.sh` · `check_glass_owner.sh` |
| سكربتات بوابات (تكملة) | 3 | `check_notice_owner.sh` · `check_task_owner.sh` · `README-gates.md` |
| تعديل | 1 | `.github/workflows/build.yml` (3 وسائط `--tests` + خطوات البوابات) |
| **مؤجل** | — | `JoyTokens.kt` (`durOf`) — موافقة منفصلة |

**الحدود سارية:** مفيش ملفات إنتاج · مفيش `JoyTokens.kt` · مفيش Dependencies · مفيش Compose · مفيش حذف/إعادة هيكلة · مفيش commit/push/reset/checkout للاستعادة.
