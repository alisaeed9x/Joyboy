package com.tttt.subtitler

import android.content.Context
import android.graphics.*
import android.media.MediaMetadataRetriever
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.view.View
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.Locale

/** نص ظاهر على الشاشة (لافتة/عنوان/هاردسب) بموضعه ونسبه (0..1) وستايله */
class VisBox(
    val x: Float, val y: Float, val w: Float, val h: Float, val angle: Float,
    val original: String, val translated: String, val bg: Int, val fg: Int, val opacity: Int, val hasBox: Boolean,
    /** (v185) شفافية الظهور/الاختفاء (fade) — 1 = كامل */
    val alpha: Float = 1f
)
class VisFrame(val t: Double, val boxes: List<VisBox>, val dur: Double = VisualMode.SNAP_DUR)

/**
 * الوضع البصري (v206): خوارزمية دمج النصوص منقولة من نسخة الـ HTML.
 * فريم كل ثانية (أو نص ثانية في الالتقاط الحي) ← تخطّي لو مفيش تغيير بصري ← تخطّي لو مفيش نص ← طابور 30 فريم ←
 * مجموعات 6 فريمات في صورة شبكة واحدة (أرقام + مسطرة مواضع) ← المحرك بالتوازي ← خريطة زمنية بمفتاح ربع ثانية
 * (دمج + حد أدنى للعرض + فلتر شعارات + إزالة تكرار الحدود) ← لوج وأحداث ظهور/اختفاء. المنطق الصرف في HybridVis.kt.
 */
class VisualMode(
    /** (v322) كان بيمسك نسخة الإعدادات اللي اتعملت وقت فتح المشغّل (مفاتيح قديمة/فاضية) — دلوقتي بيقرا الإعدادات الحالية كل مرة */
    private val confP: () -> Conf,
    private val position: () -> Double,
    private val retriever: () -> MediaMetadataRetriever?,
    private val say: (String) -> Unit,
    private val changed: () -> Unit,
    /** (v182) لقط فريم من شاشة المشغّل نفسها (PixelCopy) — للمصادر اللي MediaMetadataRetriever مابيقراهاش (m3u8) */
    private val grab: (() -> Bitmap?)? = null,
    /** (v206) لوج تفصيلي (كل SKIP/queue/دفعة/حدث) — من غير إشعارات على الشاشة. لو null بيروح لـ say */
    private val log: ((String) -> Unit)? = null
) {
    private val conf: Conf get() = confP()

    companion object {
        private val active = java.util.concurrent.atomic.AtomicInteger(0)
        /** (v154) true لو الوضع البصري شغّال دلوقتي */
        fun anyActive(): Boolean = active.get() > 0
        /** (v1518 — مراجعة الرئيسي ١٠:٤٠) سياسة تصنيف قفزات التشغيل: قفز المستخدم (DISCONTINUITY_REASON_SEEK=1) وتعديله (SEEK_ADJUSTMENT=2) بس اللي بيبطّلوا دفعة هاردسب جارية — الانتقال التلقائي (0) والتخطي/الإزالة/الداخلي (3،4،5) = تشغيل طبيعي مابيبطّلش */
        fun seekInvalidates(reason: Int): Boolean = reason == 1 || reason == 2
        const val STEP = 1.0            // خطوة مسح الفريمات من الملف (زي مسح الـ HTML) — المتوازن
        const val LIVE_STEP = 0.5       // خطوة الالتقاط الحي من الشاشة (m3u8) — المتوازن
        const val CELL_MAX = 480        // أكبر ضلع لخلية الفريم جوه الشبكة (480×270 للأفقي)
        const val DEADLINE = 15.0       // لو مكان التشغيل قرّب من أقدم فريم في الطابور بأقل من كده نبعت من غير ما نستنى 30
        const val SNAP_DUR = 6.0        // ثواني عرض نتيجة اللقطة
        const val REST_MIN = 2_500L     // أقل راحة لنفس المفتاح بين طلبين
        const val REST_MAX = 20_000L
        // (v1720 — ملف مهمة علي) هاردسب بس: عينات أوسع ومجموعات أكبر وتوازي أقل عشان حرق المفاتيح (٣٠× طلبات عن الـHTML)
        const val HARD_STEP = 3.0       // خطوة المسح في هاردسب بس (زي الـHTML: كل ٣ ثواني)
        const val HARD_LIVE_STEP = 2.0  // خطوة الالتقاط الحي في هاردسب بس
        // (v1775 — بطلب علي) الوضع الجديد (شبكات): صورة كل ثانيتين · ٩ صور في شبكة (= ١٨ث) · ٣ شبكات لكل مفتاح (= ٥٤ث) · أقصى ٣ مفاتيح
        const val GRID_STEP = 2.0
        const val GRID_N = 10          // (v1878 — سبيك علي) 10 فريم في الشبكة
        const val GRID_CHUNK = 30      // (v1878 — سبيك علي) 30 فريم لكل مفتاح = دقيقة كاملة بخطوة 2ث
        const val GRID_MAX_KEYS = 3
        const val GRID_CELL_MAX = 600   // (v1777) الوضع الجديد: خلية أكبر (كانت 480) عشان الموديل يقيس المكان بدقة
        const val MINUTE_MAX = 120      // (v1747) أقصى فريمات دقيقة واحدة في طابور واحد (خطوة 0.5ث في الالتقاط الحي)
        const val HARD_BATCH = 12       // فريمات المجموعة الواحدة في هاردسب بس — (v1721) كانت ٢٠ بس شبكة ٢٠ فريم (~٢٩٠٠px) ممكن النص الصغير ما يتقراش فيها؛ ١٢ توازن بين عدد الطلبات ووضوح القراءة
        // (v1720) شريط الهاردسب الافتراضي: أسفل (مركز y ≥ 0.60) أو أعلى (y ≤ 0.20) — وبعد أول ٣ نتايج مقبولة الشريط بيتقفل على الوسيط ±0.08 (الهاردسب ثابت المكان)
        const val HARD_Y_BOT = 0.60f
        const val HARD_Y_TOP = 0.20f
        const val HARD_LOCK_AFTER = 6
        const val HARD_BAND_LOCK = 0.08f
        /** (v249) تشغيل تلقائي مع فتح أي فيديو — الافتراضي **مقفول**: الوضع البصري ما بيشتغلش لوحده إلا من البريسيتس (أو زرار 👁 / الإعدادات). مفتاح مستقل `vis_open_auto` عشان بريست بيكتب `tr_src=visual` ما يفتحش التشغيل التلقائي عند فتح الفيديو */
        fun auto(): Boolean = try { Cfg.bool("vis_open_auto", false) } catch (_: Throwable) { false }
        /** (v1530) خانة «📝 ترجمة الهاردسب كمان» من عقد المحرك الحالي (افتراضيها ON): ON = الوضع البصري بيترجم الهاردسب المحروق كمان · OFF = بيترجم كل نص على الشاشة عدا الهاردسب */
        fun hardOn(): Boolean = try {
            val vp = EngineRegistry.vision()?.plug
            if (vp == null || vp.toggles.none { it.key == "hardsub" }) true else vp.toggleOn("hardsub")
        } catch (_: Throwable) { true }   // (v1550) إصلاح ربط: الخانة بتتقري من المحرك البصري الشغّال مش من المحرك الحالي — لو مالهاش الخانة: الافتراضي مفعّلة
        const val NO_HARD_EXTRA = "\n\n🚫🚫🚫 تعليمات نهائية تغلب أي شيء قبلها: الترجمة المحروقة (hardsub) بأي لغة (إنجليزي/ياباني/كوري/صيني/عربي/غيره) — يعني سطر أو سطرين الحوار المكتوبين أسفل أو أعلى الفيديو — ممنوع تسجّلها أو تترجمها نهائيًا، تجاهلها تمامًا. سجّل بس النصوص التانية (لافتات، عناوين، كروت، كتابات في المشهد…)."
        const val HARD_EXTRA = "\n\n✅✅✅ وضع ترجمة الهارد سب (يغلب أي شيء قبله): الترجمة المحروقة (hardsub) المكتوبة أسفل أو أعلى الفيديو بأي لغة غير العربية هي المطلوب الأساسي — سجّل كل جملة منها كـ entry منفصلة بتوقيت ظهورها واختفائها (frames) ومكانها الفعلي (x/y/w/h) وترجمها كاملة بدقة. سجّل كمان أي نصوص تانية مكتوبة في الصورة (لافتات، عناوين، كروت، كتابات). الاستثناء الوحيد: هارد سب عربي جاهز — تجاهله."
        const val HARD_ONLY_EXTRA = "\n\n🔥🔥🔥 وضع الهاردسب فقط (يغلب أي شيء قبله): المطلوب الوحيد هو الترجمة المحروقة (hardsub) — سطور الحوار المكتوبة أسفل أو أعلى الفيديو بأي لغة غير العربية. سجّل كل جملة منها كـ entry منفصلة بتوقيت ظهورها واختفائها (frames) ومكانها الفعلي (x/y/w/h) وترجمها كاملة بدقة. ممنوع منعًا باتًا تسجيل أي نص تاني في الصورة (لافتات، عناوين، كروت، كتابات، أسماء) — تجاهلها كلها تمامًا. الاستثناء الوحيد: هارد سب عربي جاهز — تجاهله."
        /** (v1550) التعليمة الزيادة على برومبت البصري من نقطة واحدة: وضع هاردسب بس ← الهاردسب فقط · الخانة مفعّلة ← هاردسب + باقي النصوص · مقفولة ← من غير الهاردسب */
        fun hardExtra(det: String = ""): String = when {   // (v1711) اختيارين: 0 عادية (من غير هاردسب) · 1 هاردسب بس — الكومبو اتشال · (v1720) det = اللغة المكتشفة المحفوظة
            SourceMode.hardsubOnly() -> HARD_ONLY_EXTRA + HARD_ONLY_RULES + hardLangLine(det)   // (v1711 — مراجع علي ٥) وضع «هاردسب بس» القديم (من نسخة احتياطية) بيغلّب النطاق — كان نطاق «عادية» بيتجاهله
            EngineRegistry.visionScope() == 1 -> HARD_ONLY_EXTRA + HARD_ONLY_RULES + hardLangLine(det)
            EngineRegistry.visionScope() == 0 -> NO_HARD_EXTRA
            else -> if (hardOn()) HARD_EXTRA + hardLangLine(det) else NO_HARD_EXTRA
        }

        /** (v1720 — ملف مهمة علي، مشكلة ١) برومبت مخصص لهاردسب بس: مش تعليمة ملزوقة على برومبت البصري العادي (كان فيه تعليمات متناقضة بتخلي الموديل يقرا أي نص) */
        const val VIS_HARD_SYSTEM = "أنت نظام OCR وترجمة متخصص في قراءة الترجمة المحروقة (hardsub) فقط. أمامك شبكة فريمات من فيديو. كبّر (zoom in) على كل خلية بمفردها بأقصى دقة ممكنة واقرأ سطر الترجمة المحروقة فقط — النصوص صغيرة ويسهل تفويتها. ممنوع رصد أي نص عربي هو أصلاً ترجمة حرقة (hardsub) أسفل/أعلى الفيديو — تجاهله تمامًا. أخرج JSON فقط."

        const val VIS_HARD_PROMPT = """أنت نظام OCR وترجمة متخصص في قراءة الترجمة المحروقة (hardsub) فقط من الفيديو. أمامك صورة واحدة كبيرة فيها §N§ فريماً مرتبة في شبكة §ROWS§×§COLS§. كل خلية لها رقم (#1-#§N§) ووقتها بالثانية/مللي ثانية في الشريط السفلي (مثال: "4.350s" = 4.35 ثانية).

الفريمات ومواضعها:
§LIST§

🔍 كبّر (zoom in) ذهنياً على كل خلية بمفردها وافحصها بأقصى دقة كأنها صورة منفصلة — النصوص صغيرة ويسهل تفويتها.
⚠️ افحص كل خلية (#1-#§N§) بالترتيب، خلية خلية — لا تتجاوز أي خلية. فيها سطر محروق؟ أضفه. مفيهاش؟ تجاوزها بصمت.
⏱️ لاحظ أول وآخر فريم ظهرت/اختفت فيه كل جملة بدقة (مش افتراض إنها ظاهرة طول الدفعة).

🔥🔥 المطلوب الوحيد: الترجمة المحروقة (hardsub) — سطور الحوار المكتوبة أسفل الفيديو (أو أعلاه أحيانًا) بأي لغة غير العربية. سجّل كل جملة منها كـ entry منفصلة بتوقيت ظهورها واختفائها (frames) ومكانها الفعلي (x/y/w/h) وترجمها كاملة بدقة.
🚫🚫 ممنوع منعاً باتاً تسجيل أي نص آخر في الصورة مهما كان نوعه: لافتات، عناوين، كروت معلومات، أسماء شخصيات، شعارات قنوات، نصوص على ملابس/مباني/شاشات داخل المشهد — تجاهلها كلها تمامًا حتى لو كانت بنفس لغة الهاردسب بالظبط. النص الوحيد المقبول هو سطر الترجمة نفسه (سطر أو سطرين متراصين في نفس المكان والستايل).
🚫 الترجمة المحروقة العربية الجاهزة — تجاهلها تمامًا (موجودة أصلًا، مش مطلوب ترجمتها).
🚫 لو مفيش هاردسب ظاهر في فريم (مشهد من غير ترجمة أو فجوة بين الجمل) سيبه بره تمامًا — ممنوع entry بـ original فاضي.
✅ لو نفس الجملة فضلت على فريمات متتالية سجّلها مرة واحدة بأرقام كل الفريمات.

═ قواعد الموضع ═
كل خلية فيها علامات قياس: خطوط صفراء كل 10% (وسماوي عند 50%) مع أرقام (0.1, 0.5, 0.9) — استخدمها كمسطرة بدل التخمين:
x=مركز النص أفقياً (0=يسار→1=يمين) | y=مركز النص رأسياً (0=أعلى→1=أسفل) | w=عرض النص÷عرض الخلية | h=ارتفاع النص÷ارتفاع الخلية | angle=زاوية الميل (موجب=عكس عقارب الساعة)
مثال: بين علامتي 0.8-0.9 أفقيًا → x≈0.85. العلامات نسبية، تشتغل مهما كانت دقة الفيديو الأصلي. قياس الموضع مهم جدًا — ممنوع التخمين.

═ قواعد أرقام الفريمات (مهم جداً) ═
frames: مصفوفة أرقام صحيحة بسيطة لكل الفريمات اللي ظهر فيها نفس النص بالظبط — استخدم رقم الفريم زي ما هو مكتوب بالضبط (مثال: [1,2,3])، بدون أي رموز أو نصوص إضافية. نفس النص في خلايا متتالية → entry واحدة بكل أرقامها. اختفى وعاد لاحقاً → entry منفصلة.

═ قواعد الستايل ═
bg_hex: لون خلفية النص hex (لو النص على شريط/بوكس اكتب لونه، لو نص مباشر على المشهد اكتب "#000000" مع opacity_pct=0)
text_hex: لون النص hex | opacity_pct: شفافية الخلفية 0-100 | has_box: true لو جوه إطار/شريط

═ الترجمة ═
عربية فصحى مبسطة. الأرقام والتواريخ كما هي.
🌉 لو اللغة الأصلية للنص (original) مش إنجليزي ولا عربي (زي ياباني/كوري/صيني/فرنسي... إلخ): سجّل ترجمة إنجليزية حرفية-صريحة تماماً للنص الأصلي في حقل en_pivot. لو original أصلاً إنجليزي أو عربي، سيب en_pivot فارغة "". وسجّل اللغة في حقل lang (مهم — التطبيق بيحفظها للفيديو كله).

═ الإخراج JSON فقط ═
{"texts":[
  {"frames":[1,2,3],"x":0.5,"y":0.9,"w":0.6,"h":0.06,"angle":0,"original":"I will not lose.","translated":"لن أخسر.","en_pivot":"","lang":"en","bg_hex":"#000000","text_hex":"#FFFFFF","opacity_pct":0,"has_box":false}
]}
لو مفيش هاردسب في أي فريم: {"texts":[]}. لا شرح ولا مقدمة — JSON فقط."""

        /** (v1720) نفس التخصيص للقطة اليدوية (فريم واحد) في وضع هاردسب بس */
        const val PROMPT_HARD_SCENE = "أنت نظام OCR وترجمة متخصص في قراءة الترجمة المحروقة (hardsub) فقط. أمامك فريم واحد من فيديو.\n" +
            "🔍 افحص الصورة بأقصى دقة ممكنة — النصوص أحياناً صغيرة ويسهل تفويتها.\n" +
            "🔥 المطلوب الوحيد: سطر الترجمة المحروقة (hardsub) — سطور الحوار المكتوبة أسفل الفيديو (أو أعلاه أحيانًا) بأي لغة غير العربية.\n" +
            "🚫 ممنوع منعاً باتاً أي نص آخر: لافتات، عناوين، كروت، شعارات، نصوص داخل المشهد — تجاهلها كلها حتى لو بنفس لغة الهاردسب.\n" +
            "🚫 الترجمة المحروقة العربية الجاهزة — تجاهلها تمامًا.\n" +
            "═ قواعد الموضع (نسبة من 0 إلى 1) ═\n" +
            "x=مركز النص أفقياً (0=يسار→1=يمين) | y=مركز النص رأسياً (0=أعلى→1=أسفل) | w=عرض النص÷عرض الصورة | h=ارتفاع النص÷ارتفاع الصورة | angle=زاوية الميل (موجب=عكس عقارب الساعة)\n" +
            "═ قواعد الستايل ═\n" +
            "bg_hex: لون خلفية النص hex (لو النص على شريط اكتب لونه، لو نص مباشر اكتب \"#000000\" مع opacity_pct=0)\n" +
            "text_hex: لون النص hex | opacity_pct: شفافية الخلفية 0-100 | has_box: true لو جوه إطار/شريط\n" +
            "═ الترجمة ═\nعربية فصحى مبسطة. الأرقام والتواريخ كما هي. وسجّل اللغة في حقل lang.\n" +
            "═ الإخراج JSON فقط ═\n" +
            "{\"texts\":[{\"x\":0.5,\"y\":0.9,\"w\":0.6,\"h\":0.06,\"angle\":0,\"original\":\"I will not lose.\",\"translated\":\"لن أخسر.\",\"lang\":\"en\",\"bg_hex\":\"#000000\",\"text_hex\":\"#FFFFFF\",\"opacity_pct\":0,\"has_box\":false}]}\n" +
            "لو مفيش هاردسب ظاهر: {\"texts\":[]}. لا شرح ولا مقدمة — JSON فقط."
        /** (v1556) من خط الهاردسب في الـHTML: قيد اللغة — لغة محددة من المستخدم، وإلا اللغة المكتشفة المحفوظة (v1720)، وإلا كشف من أول فريم فيه نص */
        private fun hardLangLine(det: String = ""): String { val l = EngineRegistry.visionHardLang().ifBlank { det }; return if (l.isNotBlank()) "\n📝 لغة الترجمة المحروقة في هذا الفيديو هي: «" + l + "» — اقرأ فقط السطور المكتوبة بهذه اللغة تحديدًا." else "\n📝 لغة الترجمة المحروقة لسه مش محددة: حدّدها من أول فريم فيه سطر محروق ثابت المكان (أسفل أو أعلى)، واقرأ بعد كده نفس اللغة ونفس المكان والستايل بس." }
        /** (v1556) قواعد الهاردسب بس من الـHTML: نص تاني بنفس لغة الهاردسب بالظبط يتقري، وفريم من غير هاردسب يتسيب، والجملة الثابتة على فريمات كتير = سطر واحد */
        const val HARD_ONLY_RULES = "\n🚫 استثناء واحد: لو فيه نص تاني على الشاشة مكتوب بنفس لغة الهاردسب بالظبط اعتبره من نفس الحالة واقرأه، غير كده تجاهله. 🚫 لو مفيش هاردسب ظاهر في فريم (مشهد من غير ترجمة أو فجوة بين الجمل) سيبه بره تمامًا — ممنوع entry بـ original فاضي. ✅ لو نفس الجملة فضلت على فريمات متتالية سجّلها مرة واحدة بوقت أول ظهور وآخر اختفاء."
        /** أقصى مسافة مسح قدّام مكان التشغيل (ثواني) — بتوفّر الكوتة لو الفيديو طويل */
        fun ahead(): Double = try { Cfg.int("vis_ahead", 180).coerceIn(30, 3600).toDouble() } catch (_: Throwable) { 180.0 }

        const val VIS_SYSTEM = "أنت نظام OCR وترجمة بصري. أمامك شبكة فريمات. كبّر (zoom in) على كل خلية بمفردها بأقصى دقة ممكنة قبل قراءتها — النصوص صغيرة ويسهل تفويتها. افحص كل خلية بالترتيب من #1 حتى #§N§ واحدة واحدة. ممنوع رصد أي نص عربي هو أصلاً ترجمة حرقة (hardsub) أسفل/أعلى الفيديو — تجاهله تمامًا. أخرج JSON فقط."

        const val VIS_PROMPT = """أنت نظام OCR وترجمة بصري متخصص للفيديو. أمامك صورة واحدة كبيرة فيها §N§ فريماً مرتبة في شبكة §ROWS§×§COLS§. كل خلية لها رقم (#1-#§N§) ووقتها بالثانية/مللي ثانية في الشريط السفلي (مثال: "4.350s" = 4.35 ثانية).

الفريمات ومواضعها:
§LIST§

🔍 كبّر (zoom in) ذهنياً على كل خلية بمفردها وافحصها بأقصى دقة كأنها صورة منفصلة — النصوص صغيرة ويسهل تفويتها.
⚠️ افحص كل خلية (#1-#§N§) بالترتيب، خلية خلية — لا تتجاوز أي خلية. فيها نص؟ أضفه. فارغة؟ تجاوزها بصمت.
⏱️ لاحظ أول وآخر فريم ظهرت/اختفت فيه كل جملة بدقة (مش افتراض إنها ظاهرة طول الدفعة).

🚫🚫 ممنوع منعاً باتاً: أي نص عربي مكتوب كترجمة أسفل أو أعلى الفيديو (الترجمة الجاهزة/الحرقة/hardsub) — سواء كانت الترجمة بالعربي الفصحى أو العامية. هذا النص موجود بالفعل كترجمة ولا يجب اكتشافه أو "ترجمته" مرة أخرى. لو شفت سطر عربي في نفس مكان الترجمة المعتاد (عادة أسفل الشاشة) — تجاهله فورًا ولا تضعه في الإخراج نهائيًا، حتى لو كان واضحًا وسهل القراءة.

✅ ابحث عن أي نص مكتوب في الصورة غير عربي أياً كان نوعه ولغته (إنجليزي، ياباني، كوري، صيني، فرنسي... إلخ): لافتات، محلات، أسماء شوارع/مبانٍ، نصوص شاشات/تلفزيونات داخل المشهد، كتابات على ملابس/أغراض/سيارات/أبواب، لافتات إعلانية/مطاعم/فنادق، وكذلك أي عناوين/كروت نصية/ترجمة أو كابشن مكتوب على الفيديو نفسه (حتى لو مش جزء من "مشهد" — زي نص عنوان حلقة، كارت معلومات، ترجمة إنجليزية/يابانية أسفل الشاشة). القاعدة الوحيدة: أي نص مش عربي = افحصه ورصده، مهما كان شكله أو مكانه.
❌ تجاهل فقط: النص العربي المحجوب/الحرقة (هارد سب) كما ذُكر أعلاه، شعار القناة/الواترمارك، واجهة المشغّل، أرقام شريط الفريم السفلي، خطوط وأرقام النسبة الصفراء/السماوية على حواف الخلية (دي علامات قياس موضع بس — استخدمها للمرجع، لا تدرجها كنص).

═ قواعد الموضع ═
كل خلية فيها علامات قياس: خطوط صفراء كل 10% (وسماوي عند 50%) مع أرقام (0.1, 0.5, 0.9) — استخدمها كمسطرة بدل التخمين:
x=مركز النص أفقياً (0=يسار→1=يمين) | y=مركز النص رأسياً (0=أعلى→1=أسفل) | w=عرض النص÷عرض الخلية | h=ارتفاع النص÷ارتفاع الخلية | angle=زاوية الميل (موجب=عكس عقارب الساعة)
مثال: بين علامتي 0.8-0.9 أفقيًا → x≈0.85. العلامات نسبية، تشتغل مهما كانت دقة الفيديو الأصلي.

═ قواعد أرقام الفريمات (مهم جداً) ═
frames: مصفوفة أرقام صحيحة بسيطة لكل الفريمات اللي ظهر فيها نفس النص بالظبط — استخدم رقم الفريم زي ما هو مكتوب بالضبط (مثال: [1,2,3])، بدون أي رموز أو نصوص إضافية. نفس النص في خلايا متتالية → entry واحدة بكل أرقامها. اختفى وعاد لاحقاً → entry منفصلة.

🚫🚫 ممنوع منعاً باتاً دمج أكتر من نص منفصل (له مكانه الخاص على الشاشة) في entry واحدة. لو في نفس الفريم فيه كذا نص/فقاعة/تعليق/كومنت متفرقين في أماكن مختلفة (حتى لو نفس النوع أو الستايل، زي حائط تعليقات/دردشة فوق فيديو فيه كذا فقاعة كل واحدة جنب شخص مختلف) — كل واحد منهم entry منفصلة تماماً بإحداثيات x/y الخاصة بيه (مكان الفقاعة نفسها، مش مكان تجميعي واحد). ممنوع تجميع نصوص متعددة بفواصل أسطر (\n) جوه original/translated واحدة إلا لو كانت فعلياً سطور متتالية داخل نفس اللافتة/البوكس الواحد بعينه (زي كريدت فيه كذا سطر تحت بعض في نفس المكان).

═ قواعد الستايل ═
bg_hex: لون خلفية النص hex (لو بوكس/لافتة اكتب لونها، لو نص مباشر على المشهد اكتب "#000000" مع opacity_pct=0)
text_hex: لون النص hex | opacity_pct: شفافية الخلفية 0-100 | has_box: true لو جوه إطار/بوكس

═ الترجمة ═
عربية فصحى مبسطة. العلامات التجارية: كما هي + الترجمة بين قوسين (مثال: "SALE 50% OFF"→"تخفيض ٥٠٪"). الأرقام والتواريخ كما هي.
🌉 لو اللغة الأصلية للنص (original) مش إنجليزي ولا عربي (زي ياباني/كوري/صيني/فرنسي/إسباني... إلخ): سجّل ترجمة إنجليزية حرفية-صريحة تماماً للنص الأصلي في حقل en_pivot (نقل مباشر للمعنى زي ما هو مكتوب بالضبط، من غير تجميل أو حذف). لو original أصلاً إنجليزي أو عربي، سيب en_pivot فارغة "".

═ الإخراج JSON فقط ═
{"texts":[
  {"frames":[1,2],"x":0.75,"y":0.35,"w":0.22,"h":0.06,"angle":0,"original":"OPEN 24H","translated":"مفتوح ٢٤ ساعة","en_pivot":"","lang":"en","bg_hex":"#CC0000","text_hex":"#FFFFFF","opacity_pct":90,"has_box":true},
  {"frames":[3],"x":0.4,"y":0.78,"w":0.18,"h":0.04,"angle":-8,"original":"TAXI","translated":"تاكسي","en_pivot":"","lang":"en","bg_hex":"#000000","text_hex":"#FFFF00","opacity_pct":0,"has_box":false}
]}
لو مفيش نصوص: {"texts":[]}. لا شرح ولا مقدمة — JSON فقط."""

        const val PROMPT_SCENE = "أنت نظام OCR وترجمة بصري متخصص للفيديو. أمامك فريم واحد من فيديو.\n" +
            "🔍 افحص الصورة بأقصى دقة ممكنة — النصوص أحياناً صغيرة ويسهل تفويتها.\n" +
            "🚫🚫 ممنوع منعاً باتاً: أي نص عربي مكتوب كترجمة أسفل أو أعلى الفيديو (الترجمة الجاهزة/الحرقة/hardsub) — تجاهله تمامًا.\n" +
            "✅ ابحث عن أي نص غير عربي أياً كان نوعه ولغته (إنجليزي، ياباني، كوري، صيني، فرنسي...): لافتات، محلات، أسماء شوارع/مبانٍ، نصوص شاشات/تلفزيونات، كتابات على ملابس/أغراض/سيارات، عناوين/كروت نصية/كابشن على الفيديو نفسه.\n" +
            "❌ تجاهل: النص العربي الحرقة، شعار القناة/الواترمارك، واجهة المشغّل.\n" +
            "═ قواعد الموضع (نسبة من 0 إلى 1) ═\n" +
            "x=مركز النص أفقياً (0=يسار→1=يمين) | y=مركز النص رأسياً (0=أعلى→1=أسفل) | w=عرض النص÷عرض الصورة | h=ارتفاع النص÷ارتفاع الصورة | angle=زاوية الميل (موجب=عكس عقارب الساعة)\n" +
            "═ قواعد الستايل ═\n" +
            "bg_hex: لون خلفية النص hex (لو بوكس/لافتة اكتب لونها، لو نص مباشر على المشهد اكتب \"#000000\" مع opacity_pct=0)\n" +
            "text_hex: لون النص hex | opacity_pct: شفافية الخلفية 0-100 | has_box: true لو جوه إطار/بوكس\n" +
            "═ الترجمة ═\nعربية فصحى مبسطة. العلامات التجارية: كما هي + الترجمة بين قوسين. الأرقام والتواريخ كما هي.\n" +
            "═ الإخراج JSON فقط ═\n" +
            "{\"texts\":[{\"x\":0.75,\"y\":0.35,\"w\":0.22,\"h\":0.06,\"angle\":0,\"original\":\"OPEN 24H\",\"translated\":\"مفتوح ٢٤ ساعة\",\"lang\":\"en\",\"bg_hex\":\"#CC0000\",\"text_hex\":\"#FFFFFF\",\"opacity_pct\":90,\"has_box\":true}]}\n" +
            "لو مفيش نصوص: {\"texts\":[]}. لا شرح ولا مقدمة — JSON فقط."

    }

    @Volatile var running = false
        private set
    /** (v1780 — قرار علي) إيقاف مؤقت للمسار البصري: الحلقة بتنام ومفيش طلبات جديدة، والنتايج بتفضل. stop() بيصفّره */
    @Volatile var paused = false
    /** (v1775) الوضع الجديد شغّال في الجلسة دي (بيتثبت عند start) */
    @Volatile private var gridRun = false
    private fun gridOn(): Boolean = try { EngineRegistry.vision()?.plug?.visualMode() == 1 } catch (_: Throwable) { false }
    @Volatile var status = ""
        private set
    private val frames = java.util.concurrent.CopyOnWriteArrayList<VisFrame>()   // نتايج اللقطات اليدوية
    private var th: Thread? = null
    @Volatile private var gen = 0
    var sent = 0; private set
    /** عدد جمل الوضع البصري (نصوص الخريطة + نتايج اللقطات اليدوية) — للعدّاد فوق الفيديو */
    val count: Int get() = map.boxCount() + frames.sumOf { it.boxes.size }

    private val map = HMap()
    /** المدد اللي اتفحصت فعلًا (a,b) — بتتحفظ مع الفيديو عشان مانعيدش فحصها لما نرجع للفيديو */
    private val done = ArrayList<DoubleArray>()
    private var file: File? = null
    private var cacheKey = ""
    private var cacheList: List<VisBox> = emptyList()

    // ── حالة المسح (خيط المسح بس) ──
    private class QF(val t: Double, val span: Double, val qk: Int, val bmp: Bitmap, val vw: Int, val vh: Int) {
        @Volatile var hold: Double = t
        var tries = 0
        @Volatile var requeued = false
    }
    private class Cell(val bmp: Bitmap, val vw: Int, val vh: Int)
    private class Grid(val jpeg: ByteArray, val cols: Int, val rows: Int, val tw: Int = 0, val th: Int = 0, val cw: Int = 0, val ch: Int = 0)   // (v1779) أبعاد الشبكة والخلية لتحويل box_2d
    private class HParsed(val frames: List<Int>, val box: HBox, val pos: Map<Int, HBox> = emptyMap())

    private val queue = ArrayList<QF>()
    private val inflight = java.util.concurrent.atomic.AtomicInteger(0)
    private val flying = ArrayList<QF>()   // (v1771) الفريمات المتبعوتة دلوقتي (للشريط الأزرق)
    /** (v1771) أزرق شريط التقدم في البصري: الفريمات في الطابور + اللي في الطلب دلوقتي، متجمّعة في مقاطع متصلة (ثواني) */
    fun inflightSegs(): List<DoubleArray> {
        val xs = ArrayList<DoubleArray>()
        synchronized(queue) { for (f in queue) xs.add(doubleArrayOf(f.t, f.t + Math.max(f.span, 1.0))) }
        synchronized(flying) { for (f in flying) xs.add(doubleArrayOf(f.t, f.t + Math.max(f.span, 1.0))) }
        if (xs.isEmpty()) return xs
        xs.sortBy { it[0] }
        val out = ArrayList<DoubleArray>()
        var cur = xs[0]
        for (i in 1 until xs.size) { val n = xs[i]; if (n[0] <= cur[1] + 1.5) { if (n[1] > cur[1]) cur = doubleArrayOf(cur[0], n[1]) } else { out.add(cur); cur = n } }
        out.add(cur)
        return out
    }
    @Volatile private var flushN = 1
    private var flushEx: java.util.concurrent.ExecutorService? = null
    private var lastSig: FloatArray? = null
    private var lastQ: QF? = null
    private var grabFails = 0
    @Volatile private var restMs = REST_MIN
    @Volatile private var lastAddAt = 0L
    @Volatile private var pool = KeyPool(emptyList())   // (v1720) @Volatile — اللقطة اليدوية بتعدّي عليه من خيط تاني
    @Volatile private var visSel: EngineRegistry.Vision? = null
    /** (v1720 — ملف مهمة علي، مشكلة ٢) مؤقّت مشترك: أول 429 من أي مجموعة بيوقف كل المجموعات لحد ما الراحة تخلص (كان المفتاح ده بس اللي بياخد راحة والباقي يفضل طاير) */
    @Volatile private var pauseUntil = 0L
    /** (v1720 — مراجعة كلود ٢) لغة الهاردسب المكتشفة: بتتحفظ من أول نتيجة وبتتمرر في البرومبت — كانت كل مجموعة بتكتشف لوحدها */
    @Volatile private var detLang = ""
    /** (v1720 — ملف مهمة علي، مشكلة ١) قفل شريط الهاردسب: مواضع y المقبولة الأولانية، وبعد HARD_LOCK_AFTER نتيجة الشريط بيتقفل على الوسيط ±HARD_BAND_LOCK */
    private val bandYs = ArrayList<Float>()
    @Volatile private var bandLock: Float? = null
    /** (v1725) مكان تاني ثابت للترجمة (فيديو بترجمتين في أماكن مختلفة): بيتضاف لو ٤ نصوص مرفوضة اتجمعوا في نفس المكان (±٠٫٠٦) — اللافتات المتفرقة لسه بتترفض */
    @Volatile private var bandLock2: Float? = null
    private val rejYs = ArrayList<Float>()
    /** (v1721 — تحقق كلود نقطة ٢) عدادات ما بعد القفل: لو الرفض عالي والقبول قليل يبقى القفل اتعمل على نص مش ترجمة (أو الترجمة اتنقلت) ← الشريط بيتفك ويتجمّع من الأول بدل ما كل النتايج تترفض لحد إعادة فتح الفيديو */
    @Volatile private var bandAcc = 0
    @Volatile private var bandRej = 0

    /** (v1720) هل الوضع الحالي «هاردسب بس»: القيمة القديمة (من نسخة احتياطية) أو اختيار النطاق ١ — نقطة واحدة لكل الفروع الجديدة */
    private fun hardOnly(): Boolean = try { SourceMode.hardsubOnly() || EngineRegistry.visionScope() == 1 } catch (_: Throwable) { false }
    /** حجم الباتش/المجموعة حسب الوضع: هاردسب بس = مجموعات أكبر (٢٠ فريم في طلب واحد) عشان الطلبات تقل */
    private fun batchSize(): Int = if (gridRun) GRID_CHUNK else if (hardOnly()) HARD_BATCH else MINUTE_MAX   // (v1747) عادي: دقيقة كاملة بالكتير
    /** (v1720) فلتر موضع الهاردسب: مقبول لو جوه الشريط (المقفول أو الافتراضي) */
    private fun bandOk(y: Float): Boolean { val lk = bandLock; val l2 = bandLock2; return if (lk != null) (Math.abs(y - lk) <= HARD_BAND_LOCK || (l2 != null && Math.abs(y - l2) <= HARD_BAND_LOCK)) else y >= HARD_Y_BOT || y <= HARD_Y_TOP }
    /** نتيجة مقبولة بتقفل الشريط على الوسيط بعد أول HARD_LOCK_AFTER نتيجة */
    private fun bandFeed(y: Float) {
        if (bandLock != null) { synchronized(bandYs) { bandAcc++; if (bandAcc >= 40) { bandAcc = 0; bandRej = 0 } }; return }   // (v1723 — تقرير كلود أ١+أ٢) العد جوه القفل (سباق التوازي) + نافذة منزلقة: تصفير كل ٤٠ قبول عشان قفل صحيح قديم ما يمنعش فك القفل لو الترجمة اتنقلت
        synchronized(bandYs) {
            bandYs.add(y)
            if (bandYs.size > 40) bandYs.removeAt(0)
            if (bandYs.size >= HARD_LOCK_AFTER) {
                // (v1767) القفل على أكبر تجمّع (±٠٫٠٥) مش الوسيط: مزيج أغنية وكريدتس كان بيجيب وسيط في مكان فاضي
                val s = bandYs.sorted()
                var bestC = 0; var bestMed = s[s.size / 2]
                for (a in s) { val grp = s.filter { Math.abs(it - a) <= 0.05f }; if (grp.size > bestC) { bestC = grp.size; bestMed = grp[grp.size / 2] } }
                if (bestC < 4) return
                bandLock = bestMed
                lg("📏 شريط الهاردسب اتقفل على y=" + fx((bandLock ?: 0f).toDouble(), 2) + " ±" + HARD_BAND_LOCK)
            }
        }
    }
    /** (v1721) نتيجة مرفوضة بعد القفل: رفض عالي مع قبول قليل = القفل غلط ← فك وإعادة تجميع */
    private fun bandReject(y: Float) {
        if (bandLock == null) return
        synchronized(bandYs) {
            rejYs.add(y); if (rejYs.size > 30) rejYs.removeAt(0)
            if (bandLock2 == null) {
                val near = rejYs.filter { Math.abs(it - y) <= 0.06f }
                if (near.size >= 4) { val sn = near.sorted(); bandLock2 = sn[sn.size / 2]; lg("📏 مكان تاني ثابت للترجمة اتضاف على y=" + fx((bandLock2 ?: 0f).toDouble(), 2)); rejYs.clear(); return }
            }   // (v1723 — تقرير كلود أ٢) العد وفك القفل بقوا جوه القفل (سباق التوازي)
            bandRej++
            if (bandRej >= 12 && bandRej > bandAcc * 2) {
                bandLock = null; bandLock2 = null; bandAcc = 0; bandRej = 0
                bandYs.clear(); rejYs.clear()
                lg("📏 شريط الهاردسب اتفك (رفض متكرر بعد القفل — القفل كان غلط غالبًا) وبيتجمّع من الأول")
            }
        }
    }

    /** مفاتيح الوضع البصري: كل طلب بياخد مفتاح فاضي مش في راحة (429) — التوازي = عدد المفاتيح.
     * (v1588 — فويس علي ٢:٤١م) نفس خصائص حوض الصوتي مش منطق أضعف: تدوير بوعي بالزمن (الأسرع أولًا والتدوير بين المتقاربين)، كولداون 429 باحترام Retry-After (في doSub)، وحظر المفتاح المرفوض ساعة زي الصوتي */
    private class KeyPool(val keys: List<String>) {
        private val cool = HashMap<String, Long>()
        private val busy = HashSet<String>()
        private val lat = HashMap<String, Double>()
        private val lastOk = HashMap<String, Boolean>()
        @Volatile private var rr = 0
        /** (v1688) نقط حالة مفاتيح البصري: 🔵 لسه ما اشتغلش · 🟢 شغّال/آخر رد صالح · 🔴 آخر رد فاشل · 🟡 في راحة (429) */
        fun dots(): String = synchronized(this) {
            val now = System.currentTimeMillis()
            keys.mapIndexed { i, k ->
                val d = if (lastOk[k] == false && (cool[k] ?: 0L) > now) (if ((cool[k] ?: 0L) - now > 3_000_000L) "🔴" else "🟡")
                    else if (busy.contains(k) || lastOk[k] == true) "🟢" else if (lastOk[k] == false) "🔴" else "🔵"
                d + (i + 1)
            }.joinToString(" ")
        }
        fun acquire(alive: () -> Boolean): String? {
            while (alive()) {
                val now = System.currentTimeMillis()
                synchronized(this) {
                    val free = keys.filter { !busy.contains(it) && (cool[it] ?: 0L) <= now }
                    if (free.isNotEmpty()) {
                        val avg = if (lat.isEmpty()) 0.0 else lat.values.average()
                        val minLat = free.minOf { lat[it] ?: avg }
                        val near = free.filter { (lat[it] ?: avg) <= minLat * 1.25 + 500.0 }
                        val k = near[Math.floorMod(rr, near.size)]
                        rr++; busy.add(k); return k
                    }
                }
                Thread.sleep(250)
            }
            return null
        }
        /** (v1747) نجاح طلب على مفتاح ماسكه دقيقة: زمن الرد بس من غير تحرير */
        fun touch(k: String, ms: Long) { synchronized(this) { lastOk[k] = true; if (ms > 0) { val v = ms.toDouble(); lat[k] = lat[k]?.let { it * 0.6 + v * 0.4 } ?: v } } }
        fun release(k: String, coolMs: Long) {
            synchronized(this) { busy.remove(k); cool[k] = System.currentTimeMillis() + coolMs }
        }
        /** (v1588) release مع تسجيل زمن الرد: النجاح بيقرّب المفتاح في الترتيب والفشل/التايم أوت بيبعّده (نفس منطق حوض الصوتي) */
        fun release(k: String, coolMs: Long, ms: Long, ok: Boolean) {
            synchronized(this) {
                busy.remove(k); cool[k] = System.currentTimeMillis() + coolMs
                lastOk[k] = ok
                if (ms > 0) {
                    val v = if (ok) ms.toDouble() else 45_000.0
                    lat[k] = lat[k]?.let { it * 0.6 + v * 0.4 } ?: v
                }
            }
        }
    }

    /** (v1688) نقط حالة مفاتيح البصري للكبسولة — قبل كده كانت بتقرا حوض الصوتي (مش بيتحرك في بصري بس) فتفضل 🔵 */
    fun keyDots(): String = try { pool.dots() } catch (_: Throwable) { "" }

    private fun lg(m: String) { try { (log ?: say)(m) } catch (_: Throwable) {} }
    private fun clk(sec: Double): String { val t = sec.toLong().coerceAtLeast(0L); return if (t >= 3600L) String.format(Locale.US, "%d:%02d:%02d", t / 3600, t / 60 % 60, t % 60) else String.format(Locale.US, "%02d:%02d", t / 60, t % 60) }   // (v1781) وقت مقروء في اللوج
    private fun fx(d: Double, n: Int): String = String.format(Locale.US, "%." + n + "f", d)
    private fun alive(g: Int): Boolean = running && gen == g

    // ───────────────────────── الحفظ والتحميل ─────────────────────────

    /** مسح كل النتائج (في الذاكرة وعلى الديسك) */
    fun clear() {
        map.clear(); frames.clear(); synchronized(done) { done.clear() }; sent = 0; cacheKey = ""; cacheList = emptyList()
        synchronized(bandYs) { bandYs.clear(); rejYs.clear() }; bandLock = null; bandLock2 = null; bandAcc = 0; bandRej = 0; detLang = ""   // (v1720) حالة شريط/لغة الهاردسب بتتمسح مع النتايج
        try { EngineRegistry.vision()?.llm?.newVideo() } catch (_: Throwable) {}   // (v1767) قفل خط القراءة بيتصفّر مع كل مسح
        try { file?.delete() } catch (_: Throwable) {}
    }

    /** (v185) مسح من الثانية دي وقدّام بس (إعادة تحليل من مكان التشغيل) — اللي قبلها يفضل زي ما هو */
    fun clearFrom(sec: Double) {
        map.removeFrom(sec)
        frames.removeIf { it.t >= sec }
        synchronized(done) {
            val it2 = done.iterator()
            while (it2.hasNext()) { val r = it2.next(); if (r[0] >= sec) it2.remove() else if (r[1] > sec) r[1] = sec }
        }
        cacheKey = ""; cacheList = emptyList()
        save()
    }

    /** (v185) ربط الوضع البصري بملف الفيديو: بيحمّل النتايج المحفوظة (لو فيه) وكل نتيجة جديدة بتتحفظ فيه */
    @Volatile private var saveErrAt = 0L
    fun bind(f: File) {
        file = f
        synchronized(bandYs) { bandYs.clear(); rejYs.clear() }; bandLock = null; bandLock2 = null; bandAcc = 0; bandRej = 0; detLang = ""   // (v1720) فيديو جديد = شريط ولغة جديدة
        try { EngineRegistry.vision()?.llm?.newVideo() } catch (_: Throwable) {}   // (v1767) فيديو جديد = خط قراءة جديد
        try { load() } catch (e: Throwable) { lg("⚠ نتايج الوضع البصري المحفوظة ماقدرتش اتقرا (" + (e.message ?: e.javaClass.simpleName).take(80) + ")") }   // (v287)
    }

    private fun boxJson(b: VisBox): JSONObject = JSONObject().put("x", b.x.toDouble()).put("y", b.y.toDouble()).put("w", b.w.toDouble()).put("h", b.h.toDouble())
        .put("a", b.angle.toDouble()).put("o", b.original).put("t", b.translated).put("bg", b.bg).put("fg", b.fg).put("op", b.opacity).put("hb", b.hasBox)
    private fun boxFrom(o: JSONObject): VisBox = VisBox(o.optDouble("x", 0.5).toFloat(), o.optDouble("y", 0.5).toFloat(), o.optDouble("w", 0.15).toFloat(), o.optDouble("h", 0.04).toFloat(),
        o.optDouble("a", 0.0).toFloat(), o.optString("o"), o.optString("t"), o.optInt("bg", Color.BLACK), o.optInt("fg", Color.WHITE), o.optInt("op", 80), o.optBoolean("hb"))

    private fun hboxJson(b: HBox): JSONObject {
        val o = JSONObject().put("x", b.x.toDouble()).put("y", b.y.toDouble()).put("w", b.w.toDouble()).put("h", b.h.toDouble()).put("a", b.angle.toDouble())
            .put("o", b.original).put("t", b.translated).put("l", b.lang).put("bg", b.bgHex).put("fg", b.fgHex).put("op", b.opacity).put("hb", b.hasBox)
        val sb = b.sampledBg
        if (sb != null) o.put("sb", sb)
        return o
    }
    private fun hboxFrom(o: JSONObject): HBox = HBox(o.optDouble("x", 0.5).toFloat(), o.optDouble("y", 0.5).toFloat(), o.optDouble("w", 0.15).toFloat(), o.optDouble("h", 0.04).toFloat(),
        o.optDouble("a", 0.0).toFloat(), o.optString("o"), o.optString("t"), o.optString("l"), o.optString("bg"), o.optString("fg"), o.optInt("op", 80), o.optBoolean("hb"),
        if (o.has("sb")) o.optInt("sb") else null)

    @Synchronized fun save() {
        val f = file ?: return
        try {
            val root = JSONObject().put("v", 2).put("vs", try { EngineRegistry.visionScope() } catch (_: Throwable) { -1 })   // (v1720) النطاق بيتحفظ مع النتايج — لو اتغيّر النتايج القديمة بتتمسح
            val da = org.json.JSONArray(); synchronized(done) { for (r in done) da.put(org.json.JSONArray().put(r[0]).put(r[1])) }
            root.put("done", da)
            val sa = org.json.JSONArray()
            for (s in map.copySegs()) {
                val bs = org.json.JSONArray(); for (b in s.boxes) bs.put(hboxJson(b))
                sa.put(JSONObject().put("s", s.sq).put("e", s.eq).put("fw", s.fw).put("fh", s.fh).put("b", bs))
            }
            root.put("segs", sa)
            val fa = org.json.JSONArray()
            for (fr in frames) { val bs = org.json.JSONArray(); for (b in fr.boxes) bs.put(boxJson(b)); fa.put(JSONObject().put("t", fr.t).put("d", fr.dur).put("b", bs)) }
            root.put("snaps", fa)
            if (map.isEmpty() && frames.isEmpty() && done.isEmpty()) { f.delete(); return }
            f.parentFile?.mkdirs()
            val tmp = File(f.path + ".tmp"); tmp.writeText(root.toString(), Charsets.UTF_8)
            if (!tmp.renameTo(f)) { f.writeText(root.toString(), Charsets.UTF_8); tmp.delete() }
        } catch (e: Throwable) {
            val n = System.currentTimeMillis()
            if (n - saveErrAt > 30000L) { saveErrAt = n; lg("⚠ حفظ نتايج الوضع البصري فشل (" + (e.message ?: e.javaClass.simpleName).take(80) + ") — مش هتتحفظ مع الفيديو") }   // (v287) كان صامت
        }
    }

    private fun load() {
        val f = file ?: return
        if (!f.exists()) return
        val root = JSONObject(f.readText(Charsets.UTF_8))
        // (v1720 — مراجعة كلود ٣) النتايج المحفوظة بنطاق تاني (عادية ↔ هاردسب بس ↔ الاتنين) مالهاش لازمة وبتلبك: بتتمسح والمسح بيبدأ من الأول
        val vsSaved = root.optInt("vs", -1)
        val vsNow = try { EngineRegistry.visionScope() } catch (_: Throwable) { -1 }
        if (vsSaved >= 0 && vsNow >= 0 && vsSaved != vsNow) { lg("🧹 نتايج البصري المحفوظة كانت بنطاق تاني (" + vsSaved + " ≠ " + vsNow + ") — اتمسحت والمسح هيبدأ من الأول"); f.delete(); return }
        frames.clear(); synchronized(done) { done.clear() }
        // ملفات الإصدارات القديمة (v<2) كان فيها نوافذ بنظام تاني: بنحتفظ بس باللقطات اليدوية ونعيد المسح
        if (root.optInt("v", 1) >= 2) {
            root.optJSONArray("done")?.let { a -> synchronized(done) { for (i in 0 until a.length()) { val r = a.optJSONArray(i) ?: continue; done.add(doubleArrayOf(r.optDouble(0), r.optDouble(1))) } } }
            val segs = ArrayList<HSeg>()
            root.optJSONArray("segs")?.let { a -> for (i in 0 until a.length()) {
                val o = a.optJSONObject(i) ?: continue
                val s = HSeg(o.optInt("s"), o.optInt("e"), o.optInt("fw", 0), o.optInt("fh", 0))
                val bs = o.optJSONArray("b")
                if (bs != null) for (j in 0 until bs.length()) { val bo = bs.optJSONObject(j) ?: continue; s.boxes.add(hboxFrom(bo)) }
                segs.add(s)
            } }
            map.load(segs)
        } else map.clear()
        root.optJSONArray("snaps")?.let { a -> for (i in 0 until a.length()) {
            val o = a.optJSONObject(i) ?: continue
            val bs = o.optJSONArray("b") ?: continue
            frames.add(VisFrame(o.optDouble("t"), (0 until bs.length()).mapNotNull { j -> bs.optJSONObject(j)?.let { boxFrom(it) } }, o.optDouble("d", SNAP_DUR)))
        } }
    }

    /** ضم مدة جديدة للمدد اللي اتفحصت (بيدمج المتلامس) */
    private fun markDone(a: Double, b: Double) {
        if (b <= a) return
        synchronized(done) {
            var na = a; var nb = b
            val it2 = done.iterator()
            while (it2.hasNext()) { val r = it2.next(); if (r[1] >= na - 0.05 && r[0] <= nb + 0.05) { na = minOf(na, r[0]); nb = maxOf(nb, r[1]); it2.remove() } }
            done.add(doubleArrayOf(na, nb))
        }
    }
    /** لو w داخل مدة اتفحصت نقفز لآخرها (من غير ما نعيد فحصها) */
    private fun skipDone(w: Double): Double {
        var x = w
        synchronized(done) { var moved = true; var n = 0; while (moved && n++ < 50) { moved = false; for (r in done) if (r[0] <= x + 0.05 && r[1] > x + 0.5) { x = r[1]; moved = true } } }
        return x
    }
    private fun isDone(t: Double): Boolean {
        synchronized(done) { for (r in done) if (r[0] <= t && t < r[1]) return true }
        return false
    }

    // ───────────────────────── لقطة واحدة (يدوي / هاردسب) ─────────────────────────

    private fun keyList(): List<String> = (EngineRegistry.vision()?.llm?.visionKeys() ?: emptyList()).filter { it.length > 10 }.distinct().let { if (gridRun) it.take(GRID_MAX_KEYS) else it }   // (v1775) الوضع الجديد: أقصى ٣ مفاتيح
    /** (v676) اللقطة اليدوية (زرار 👁 في الريموت): من غير مفتاح مخصوص — أي مفتاح المحرك موجود (مفاتيح البصري الأول وبعدها الأساسي/الاحتياطي/الإضافي) */
    private fun snapKeyList(): List<String> { val l = EngineRegistry.vision()?.llm ?: return emptyList(); return (l.visionKeys() + l.keys()).filter { it.length > 10 }.distinct() }

    /** لقطة واحدة: بتتبعت لـ المحرك والنصوص المترجمة بتتعرض على الفيديو في مكانها */
    fun snap(bmp: Bitmap, nowSec: () -> Double, onDone: () -> Unit = {}) {
        Thread {
            try { snapWork(bmp, nowSec) } catch (e: Exception) { say("⚠ " + (e.message ?: "").take(80)) }
            finally { try { onDone() } catch (_: Exception) {} }
        }.also { it.isDaemon = true; it.start() }
    }
    private fun snapWork(bmp: Bitmap, nowSec: () -> Double) {
        val vis = EngineRegistry.vision()
        if (vis == null) { say(EngineRegistry.visionErr()); return }
        val keys = snapKeyList()
        if (keys.isEmpty()) { say("ضيف أي مفتاح للمحرك (الإعدادات ← 🔑 المفاتيح)"); return }
        if (pool.keys.isEmpty()) pool = KeyPool(keys)   // (v1720 — مراجعة كلود ٤) اللقطة اليدوية بتعدّي على حوض المفاتيح زي المسح بالظبط — كانت بتلف على القايمة مباشرة وتضرب مفتاح في راحة 429
        val hard = hardOnly()
        val jpeg = toJpeg(bmp); bmp.recycle()
        val prompt = if (hard) PROMPT_HARD_SCENE + hardLangLine(detLang) else PROMPT_SCENE + hardExtra(detLang)   // (v1720) هاردسب بس: برومبت مخصص مش تعليمة زيادة
        var last = ""
        var attempts = 0; var emptyTries = 0
        val tStart = System.currentTimeMillis()
        loop@ while (attempts < 6) {
            while (System.currentTimeMillis() < pauseUntil && System.currentTimeMillis() - tStart < 30_000L) Thread.sleep(400)   // (v1720) احترام الراحة المشتركة بعد 429
            val key = pool.acquire { System.currentTimeMillis() - tStart < 30_000L } ?: break@loop
            attempts++
            var coolMs = 0L; var ok = false
            try {
                val res = EngineRegistry.visionCall(vis, key, LlmReq(prompt, null, 6000, 0.0, image = jpeg, model = conf.model, owner = callOwner))
                var boxes = parseOrNull(res.text)
                if (boxes == null) { last = "رد المحرك مش مفهوم"; say("👁 الرد مش واضح — بحاول تاني"); pool.release(key, 0L, 0L, false); Thread.sleep(400); continue }
                if (hard) boxes = boxes.filter { val okB = bandOk(it.y); if (!okB) bandReject(it.y); okB }   // (v1720) نفس فلتر شريط الموضع على اللقطة اليدوية
                // رد فاضي مرة واحدة ممكن يكون عشوائية من الموديل — نعيد مرة قبل ما نقول «مفيش نصوص»
                if (boxes.isEmpty() && emptyTries++ < 1) { say("👁 مفيش نصوص — محاولة تانية للتأكد"); pool.release(key, 0L, 0L, true); Thread.sleep(300); continue }
                ok = true
                pool.release(key, 0L, 0L, true)
                val t = nowSec()   // الفيديو واقف: النتيجة بتتعرض من لحظة اللقطة
                frames.removeIf { Math.abs(it.t - t) < 0.5 }   // (v185) اللقطات بتتحفظ مع الفيديو: بنشيل بس اللي في نفس اللحظة
                frames.add(VisFrame(t, boxes, SNAP_DUR)); sent++; save()
                say(if (boxes.isEmpty()) "👁 مفيش نصوص واضحة في اللقطة" else "👁 اتترجم ${boxes.size} نص — اتعرض على الفيديو")
                changed(); return
            } catch (e: LlmErr) { last = e.message ?: ""; say("👁 خطأ ${e.code} على …${key.takeLast(4)}"); if (e.code == 429) { coolMs = 15_000L; pauseUntil = maxOf(pauseUntil, System.currentTimeMillis() + coolMs); Thread.sleep(1500) } }   // (v1720) 429 اللقطة بيوقف الكل زي المسح
            catch (e: java.io.IOException) { last = e.message ?: "مشكلة اتصال"; say("👁 مشكلة اتصال — بحاول تاني"); Thread.sleep(800) }
            pool.release(key, coolMs, 0L, ok)
        }
        say("👁 فشل: " + last.take(110))
    }

    // ───────────────────────── التشغيل والإيقاف ─────────────────────────

    fun start() {
        stop(); running = true
        gridRun = gridOn()
        status = "👁 بدأ…"
        val myGen = ++gen
        // (v1689) باتشات متوازية: كل باتش (30 فريم = 5 شبكات) بيشتغل على مفاتيح مختلفة، والباتش اللي بعده ما بيستناش اللي قبله (كان خيط واحد = باتش واحد في المرة)
        flushN = keyList().size.coerceIn(1, if (gridRun) GRID_MAX_KEYS else if (hardOnly()) 2 else 8)   // (v1747) عادي: دقيقة لكل مفتاح — الحد = عدد المفاتيح   // (v1720 — ملف مهمة علي، مشكلة ٢) توازي أقل في هاردسب بس (حد أقصى ٢) عشان حرق المفاتيح
        flushEx = java.util.concurrent.Executors.newFixedThreadPool(flushN) { r -> Thread(r).also { it.isDaemon = true } }
        val t = Thread {
            active.incrementAndGet()
            try { loop(myGen); if (alive(myGen)) lg("👁 الحلقة خلصت") }   // (v1530) حلقة واحدة — الهاردسب بقى خانة جوه البرومبت مش مسار لوحده
            catch (e: Throwable) { status = "⚠ " + e.javaClass.simpleName + ": " + (e.message ?: "").take(80); lg(status) }   // (v182) السبب بيتسجّل في اللوج دايمًا
            finally {
                if (th === Thread.currentThread()) {
                    running = false
                    // (v322) الحلقة خلصت من نفسها (مش بإيدك) = وقفت بسبب: نقول للمستخدم بدل ما الحالة تفضل «واقف» من غير تفسير
                    if (status.isBlank() || status.startsWith("👁")) { status = "⚠ الوضع البصري وقف من نفسه — شوف اللوج"; try { say(status) } catch (_: Throwable) {} }
                }
                active.decrementAndGet()
            }
        }
        t.isDaemon = true; th = t; t.start()
    }
    /** (v1518) مالك طلبات الجلسة دي: بيتلقط مع إنشاء الوضع البصري وبيستبدل بعد كل إلغاء — الإلغاء بيقطع طلبات الجلسة دي بس */
    private var callOwner = CallOwner()

    /** (v1518) قطع طلبات الشبكة الجارية للجلسة دي فورًا (stop/seek) — طلبات أي جلسة/مالك تاني وخط الصوت مش بتتأثر */
    fun cancelCalls() { try { callOwner.cancel() } catch (_: Throwable) {} ; callOwner = CallOwner() }

    fun stop() {
        running = false; paused = false; th?.interrupt(); th = null
        cancelCalls()   // (v1518) قطع أي طلب صور جايّ فورًا — مش بس تجاهل نتيجته
        try { flushEx?.shutdownNow() } catch (_: Throwable) {}
        flushEx = null
        synchronized(queue) { for (q in queue) try { q.bmp.recycle() } catch (_: Throwable) {}; queue.clear() }
        save()
    }

    // ───────────────────────── حلقة المسح ─────────────────────────

    private fun loop(g: Int) {
        val r = retriever()
        val live = r == null   // (v182) m3u8 / مصدر مش مقروء: بنلقط الفريمات من الشاشة وقت التشغيل
        if (live && grab == null) { status = "المصدر ده مش مدعوم للوضع البصري"; lg("⚠ " + status); say(status); return }
        val keys = keyList()
        if (keys.isEmpty()) { status = "ضيف مفتاح الأول"; lg("⚠ مفيش مفاتيح — حلقة البصري وقفت"); say("ضيف مفتاح الأول (الإعدادات ← 🔑 المفاتيح)"); try { r?.release() } catch (_: Exception) {}; return }   // (v1530) المفاتيح موحدة — مفيش مفتاح بصري منفصل
        pool = KeyPool(keys)
        visSel = EngineRegistry.vision()
        if (visSel == null) { status = EngineRegistry.visionErr(); lg("⚠ " + status); say(status); try { r?.release() } catch (_: Exception) {}; return }
        val durSec = if (r == null) 0.0 else try { (r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L) / 1000.0 } catch (_: Exception) { 0.0 }
        lastSig = null; lastQ = null; grabFails = 0
        lg("الوضع البصري بدأ (probe + skip + batch) — " + (if (live) "التقاط حي من الشاشة (m3u8) كل نص ثانية" else "مسح فريم كل ثانية من الفيديو"))
        if (live) lg("👁 المصدر m3u8 — بلقط الفريمات من الشاشة وقت التشغيل (النتيجة بتتأخر شوية عن التشغيل)")
        var cursor = skipDone(Math.floor(position()))
        var runStart = Math.floor(position())   // (v1705) أساس الرجوع = مكان التشغيل نفسه مش بداية أول منطقة لسه ما اتمسحتش (skipDone بيقفز قدّام فيبقى pos < runStart دايمًا ← لوب إعادة مسح)
        lg("▶ 🖥 البصري بدأ المسح · مكان التشغيل " + clk(position()) + " (" + fx(Math.floor(position()), 0) + "ث) · أول فريم هيتقرا من " + clk(cursor) + " (" + fx(cursor, 0) + "ث)" + (if (cursor > Math.floor(position()) + 0.5) " — اتخطّى جزء اتقرا قبل كده" else ""))   // (v1781) كان مش واضح هو بدأ منين
        var phase = 0            // 0 = لسه ما بدأش، 1 = مسح أول دقيقة، 2 = مسح الخلفية
        var firstMinEnd = cursor + 60.0
        var finished = false
        var liveLast = -1.0
        val stepSec = if (gridRun) GRID_STEP else if (hardOnly()) HARD_STEP else STEP; val liveStepSec = if (gridRun) GRID_STEP else if (hardOnly()) HARD_LIVE_STEP else LIVE_STEP   // (v1561) البصري من غير سرعة (قرار علي) · (v1720) هاردسب بس: عينات أوسع (٣ث/٢ث) زي الـHTML
        if (gridRun) lg("🧩 الوضع الجديد: صورة كل " + fx(GRID_STEP, 0) + "ث · " + GRID_N + " صور في شبكة (" + fx(GRID_STEP * GRID_N, 0) + "ث) · " + (GRID_CHUNK / GRID_N) + " شبكات لكل مفتاح (" + fx(GRID_STEP * GRID_CHUNK, 0) + "ث) · مفاتيح " + flushN)
        if (hardOnly() && !gridRun) lg("🔥 هاردسب بس: عينة كل " + fx(stepSec, 0) + "ث · مجموعات " + HARD_BATCH + " فريم · توازي " + flushN + " · شريط الموضع مفعّل")   // (v1720)
        try {
            while (alive(g)) {
                if (paused) { Thread.sleep(300); continue }   // (v1780) إيقاف مؤقت
                val pos = position()
                deadlineFlush(pos, live)
                if (live) {
                    // قفز/رجوع: الفريمات القديمة مالهاش لازمة
                    if (liveLast >= 0 && (pos < liveLast - 0.5 || pos > liveLast + 5.0)) { flushNow(); lastSig = null; lastQ = null }
                    if (liveLast >= 0 && pos < liveLast + liveStepSec - 0.05) { Thread.sleep(100); continue }
                    while (alive(g) && pendingFrames() > batchSize() * (flushN + 2)) Thread.sleep(250)
                    val bmp = try { grab?.invoke() } catch (_: Throwable) { null }
                    if (bmp == null) {
                        if (++grabFails >= 8) { status = "⚠ مش قادر ألقط فريمات من الشاشة (الفيديو محمي أو السطح مش جاهز)"; lg(status); return }
                        Thread.sleep(300); continue
                    }
                    grabFails = 0
                    liveLast = pos
                    if (isDone(pos)) { try { bmp.recycle() } catch (_: Throwable) {}; continue }
                    val cell = makeCell(bmp)
                    if (cell == null) { lg("SKIP @" + fx(pos, 2) + "s — فيديو مش جاهز بعد"); continue }
                    handleFrame(cell, pos, liveStepSec)
                    continue
                }
                // ── مسح من الملف ──
                // اليوزر قفز (قدّام أو ورا) أو إحنا متأخرين عن التشغيل: نبدأ من مكان التشغيل
                if (pos > cursor + 2.0 || pos < runStart - 1.0) {
                    flushNow()
                    cursor = skipDone(Math.floor(pos)); runStart = Math.floor(pos)
                    lastSig = null; lastQ = null; phase = 0; firstMinEnd = cursor + 60.0; finished = false
                    lg("▶ مكان التشغيل اتغيّر — مسح من " + fx(cursor, 0) + "ث")
                    Thread.sleep(250)   // (v1705) حاجز: مفيش إعادة مسح أكتر من ٤ مرات في الثانية
                }
                if (durSec > 0 && cursor >= durSec - 0.3) {
                    flushNow()
                    if (!finished) { finished = true; lg("✅ مسح الخلفية اكتمل"); status = "👁 المسح خلص | " + map.boxCount() + " نص" }
                    Thread.sleep(600); continue
                }
                if (cursor > pos + ahead()) { flushNow(); Thread.sleep(500); continue }
                val c0 = skipDone(cursor)
                if (c0 != cursor) { cursor = c0; continue }
                while (alive(g) && pendingFrames() > batchSize() * (flushN + 2)) Thread.sleep(250)
                if (!alive(g)) break
                if (phase == 0) {
                    phase = 1
                    lg("بدأ مسح أول دقيقة (" + fx(cursor, 0) + "s → " + fx(if (durSec > 0) Math.min(firstMinEnd, durSec) else firstMinEnd, 0) + "s)")
                } else if (phase == 1 && cursor >= firstMinEnd) {
                    phase = 2; flushNow()
                    lg("✅ مسح أول دقيقة اكتمل")
                    if (durSec > firstMinEnd) lg("▶ مسح الخلفية: " + fx(firstMinEnd, 0) + "s → " + fx(durSec, 0) + "s")
                }
                val t = cursor
                cursor += stepSec
                var raw: Bitmap? = null
                try { raw = r!!.getFrameAtTime((t * 1_000_000).toLong(), MediaMetadataRetriever.OPTION_CLOSEST) } catch (_: Exception) { raw = null }
                val cell = if (raw != null) makeCell(raw) else null
                if (cell == null) { lg("SKIP @" + fx(t, 2) + "s — فيديو مش جاهز بعد"); continue }
                handleFrame(cell, t, stepSec)
            }
        } catch (_: InterruptedException) {
        } finally { try { r?.release() } catch (_: Exception) {} }
    }

    private fun queueSize(): Int { synchronized(queue) { return queue.size } }
    private fun pendingFrames(): Int = queueSize() + inflight.get()

    /** طابور مستني ومكان التشغيل قرّب منه (أو الطابور قديم في الالتقاط الحي): نبعته من غير ما نستنى 30 فريم */
    private fun deadlineFlush(pos: Double, live: Boolean) {
        var due = false
        synchronized(queue) {
            if (queue.isNotEmpty()) {
                val first = queue[0].t
                due = if (live) pos - first >= 10.0 else first <= pos + DEADLINE
                if (gridRun && due && queue.size < GRID_N && System.currentTimeMillis() - lastAddAt <= 6000L) due = false   // (v1775) الشبكة ما بتتبعتش ناقصة طول ما المسح شغّال
                if (due && !live && queue.size < 6 && first > pos) due = false   // (v1723 — تقرير كلود ب٤) الفريمات لسه قدام مكان التشغيل والطابور صغير: استنى يتجمّع (أول الفيديو كان بيبعت طلب فريم-فريم)
                if (!due && System.currentTimeMillis() - lastAddAt > 6000L) due = true   // مفيش فريمات جديدة بقالها فترة (إيقاف مؤقت)
            }
        }
        if (due) flushNow()
    }

    /** تحليل فريم واحد: تخطّي «لا تغيير» ← تخطّي «لا نص» ← طابور */
    private fun handleFrame(c: Cell, t: Double, span: Double) {
        if (gridRun) {   // (v1775) الوضع الجديد: كل صورة بتدخل الطابور من غير فلاتر تخطّي — الشبكة بتتبعت بتوقيتاتها
            val q0 = QF(t, span, Math.round(t * 4).toInt(), c.bmp, c.vw, c.vh)
            q0.hold = t + span
            synchronized(queue) { queue.add(q0) }
            lastAddAt = System.currentTimeMillis()
            val n0 = queueSize()
            lg("قيد @" + fx(t, 2) + "s (شبكة) — queue: " + n0)
            status = "👁 مسح @" + fx(t, 0) + "ث | queue " + n0 + " | " + map.boxCount() + " نص"
            if (n0 >= GRID_CHUNK) flush()
            return
        }
        val qk = Math.round(t * 4).toInt()
        val sigBmp = if (hardOnly()) Bitmap.createBitmap(c.bmp, 0, c.bmp.height / 2, c.bmp.width, c.bmp.height - c.bmp.height / 2) else c.bmp   // (v1723 — تقرير كلود ب١) ثبات الهاردسب بيتقاس على النص السفلي (شريط الترجمة) مش الصورة كلها — حركة الخلفية في الأنمي كانت بتمنع تمديد العرض دايمًا
        val sig = HybridVis.lumGrid(pixelsOf(sigBmp, HybridVis.DIFF_GRID))
        if (sigBmp !== c.bmp) try { sigBmp.recycle() } catch (_: Throwable) {}
        val diff = HybridVis.sigDiff(lastSig, sig)
        if (lastSig != null && diff < HybridVis.DIFF_THRESHOLD) {
            lg("SKIP @" + fx(t, 2) + "s — لا تغيير (" + fx(diff * 100, 1) + "%)")
            // الشاشة لسه زي ما هي: أي نص اتكشف في آخر فريم اتبعت لسه ظاهر لحد دلوقتي
            val lq = lastQ
            if (lq != null && t > lq.hold) lq.hold = t
            markDone(t, t + span)
            try { c.bmp.recycle() } catch (_: Throwable) {}
            return
        }
        lastSig = sig
        val score = HybridVis.textScore(HybridVis.lumGrid(pixelsOf(c.bmp, HybridVis.TEXT_GRID)), HybridVis.TEXT_GRID)
        if (!hardOnly() && score < HybridVis.TEXT_THRESHOLD) {   // (v1720 — ملف مهمة علي) هاردسب بس: فلتر «لا نص» العام مالوش لازمة — الشريط ثابت والدرجة معمولة للنصوص العامة
            lg("SKIP @" + fx(t, 2) + "s — لا نص (score " + fx(score * 100, 1) + "%)")
            lastQ = null
            markDone(t, t + span)
            try { c.bmp.recycle() } catch (_: Throwable) {}
            return
        }
        val q = QF(t, span, qk, c.bmp, c.vw, c.vh)
        lastQ = q
        synchronized(queue) { queue.add(q) }
        lastAddAt = System.currentTimeMillis()
        val n = queueSize()
        lg("قيد @" + fx(t, 2) + "s (q" + qk + ") — queue: " + n)
        status = "👁 مسح @" + fx(t, 0) + "ث | queue " + n + " | " + map.boxCount() + " نص"
        if (hardOnly()) { if (n >= batchSize()) flush() } else if (minuteComplete()) flush()   // (v1747) عادي: الباتش بيتبعت لما دقيقته تكتمل (أول فريم في دقيقة أقدم من آخر فريم)
    }
    private fun minuteOf(t: Double): Int = Math.floor(t / 60.0).toInt()
    private fun minuteComplete(): Boolean { synchronized(queue) { return queue.size > 1 && minuteOf(queue[0].t) != minuteOf(queue[queue.size - 1].t) } }

    private fun pixelsOf(b: Bitmap, n: Int): IntArray {
        val s = Bitmap.createScaledBitmap(b, n, n, true)
        val px = IntArray(n * n)
        s.getPixels(px, 0, n, 0, 0, n, n)
        if (s !== b) s.recycle()
        return px
    }

    // ───────────────────────── الالتقاط ─────────────────────────

    /**
     * فريم خام ← خلية بحجم أقصاه 480 (زي خلية الشبكة): حجب شريط الواترمارك العلوي (6%) وتفتيح الفريمات الغامقة.
     * الفريم الخام بيتعمله recycle هنا.
     */
    private fun makeCell(raw: Bitmap): Cell? {
        try {
            val vw = raw.width; val vh = raw.height
            if (vw < 2 || vh < 2) { raw.recycle(); return null }
            val m = Math.max(vw, vh)
            val cellMax = if (gridRun) GRID_CELL_MAX else CELL_MAX
            val sc = if (m > cellMax) cellMax.toFloat() / m else 1f
            val cw = Math.max(2, Math.round(vw * sc)); val ch = Math.max(2, Math.round(vh * sc))
            var dst = Bitmap.createBitmap(cw, ch, Bitmap.Config.ARGB_8888)
            val cv = Canvas(dst)
            cv.drawBitmap(raw, Rect(0, 0, vw, vh), Rect(0, 0, cw, ch), Paint(Paint.FILTER_BITMAP_FLAG))
            raw.recycle()
            val blk = Paint(); blk.color = Color.BLACK
            cv.drawRect(0f, 0f, cw.toFloat(), Math.round(ch * 0.06f).toFloat(), blk)
            // تحسين تلقائي للفريمات الغامقة (مش بيأثر على الفيديو المعروض)
            val s16 = Bitmap.createScaledBitmap(dst, 16, 16, true)
            val px = IntArray(256); s16.getPixels(px, 0, 16, 0, 0, 16, 16)
            if (s16 !== dst) s16.recycle()
            var sum = 0.0; for (p in px) sum += HybridVis.lum(p)
            val avg = sum / 256.0
            if (avg < 60.0) {
                val strength = Math.min(1.0, (60.0 - avg) / 60.0)
                val bright = 1.0 + strength * 0.35
                val contr = 1.0 + strength * 0.25
                val scale = (bright * contr).toFloat()
                val trans = (128.0 - 128.0 * contr).toFloat()
                val cm = ColorMatrix(floatArrayOf(scale, 0f, 0f, 0f, trans, 0f, scale, 0f, 0f, trans, 0f, 0f, scale, 0f, trans, 0f, 0f, 0f, 1f, 0f))
                val out = Bitmap.createBitmap(cw, ch, Bitmap.Config.ARGB_8888)
                val p2 = Paint(); p2.colorFilter = ColorMatrixColorFilter(cm)
                Canvas(out).drawBitmap(dst, 0f, 0f, p2)
                dst.recycle(); dst = out
            }
            return Cell(dst, vw, vh)
        } catch (_: Throwable) { return null }
    }

    /** لون الخلفية الفعلي حوالين النص: متوسط شريحة رفيعة من أعلى وأسفل منطقة النص (احتمال أكبر إنها خلفية مش حروف) */
    /**
     * (v1777) لون الخلفية (وسيط بكسلات الحلقة حوالين النص) ولون حروف النص (أبعد بكسلات جوه النص عن الخلفية).
     * بيرجّع [bg] أو [bg, fg] (fg=0 لو التباين ضعيف) — null لو المنطقة صغيرة جدًا.
     */
    private fun sampleStyle(b: Bitmap, nx: Float, ny: Float, nw: Float, nh: Float): IntArray? {
        try {
            val cw = b.width; val ch = b.height
            val bw0 = Math.max(4, Math.round(nw * cw)); val bh0 = Math.max(4, Math.round(nh * ch))
            val x0 = Math.round((nx - nw / 2f) * cw); val y0 = Math.round((ny - nh / 2f) * ch)
            val padX = Math.max(3, Math.round(bw0 * 0.10f)); val padY = Math.max(3, Math.round(bh0 * 0.30f))
            val ex = Math.max(0, x0 - padX); val ey = Math.max(0, y0 - padY)
            val ex2 = Math.min(cw, x0 + bw0 + padX); val ey2 = Math.min(ch, y0 + bh0 + padY)
            val ew = ex2 - ex; val eh = ey2 - ey
            if (ew < 8 || eh < 6) return null
            val px = IntArray(ew * eh); b.getPixels(px, 0, ew, ex, ey, ew, eh)
            val ix0 = Math.max(0, x0 - ex); val iy0 = Math.max(0, y0 - ey)
            val ix1 = Math.min(ew, ix0 + bw0); val iy1 = Math.min(eh, iy0 + bh0)
            val rr = ArrayList<Int>(); val gg = ArrayList<Int>(); val bb = ArrayList<Int>()
            for (yy in 0 until eh) for (xx in 0 until ew) {
                if (xx >= ix0 && xx < ix1 && yy >= iy0 && yy < iy1) continue
                val c = px[yy * ew + xx]; rr.add((c shr 16) and 255); gg.add((c shr 8) and 255); bb.add(c and 255)
            }
            if (rr.size < 24) return null
            rr.sort(); gg.sort(); bb.sort()
            val bgR = rr[rr.size / 2]; val bgG = gg[gg.size / 2]; val bgB = bb[bb.size / 2]
            val bg = Color.rgb(bgR, bgG, bgB)
            val ds = ArrayList<IntArray>()   // [المسافة، اللون]
            for (yy in iy0 until iy1) for (xx in ix0 until ix1) {
                val c = px[yy * ew + xx]
                val dr = ((c shr 16) and 255) - bgR; val dg = ((c shr 8) and 255) - bgG; val db = (c and 255) - bgB
                val d = dr * dr + dg * dg + db * db
                if (d > 5000) ds.add(intArrayOf(d, c))
            }
            if (ds.size < 6) return intArrayOf(bg)
            ds.sortByDescending { it[0] }
            val take = Math.max(4, ds.size / 5)
            var sr = 0L; var sg = 0L; var sbl = 0L
            for (i in 0 until take) { val c = ds[i][1]; sr += (c shr 16) and 255; sg += (c shr 8) and 255; sbl += c and 255 }
            val fg = Color.rgb((sr / take).toInt(), (sg / take).toInt(), (sbl / take).toInt())
            val lb = HybridVis.lum(bg); val lf = HybridVis.lum(fg)
            return if (Math.abs(lb - lf) >= 60.0) intArrayOf(bg, fg) else intArrayOf(bg)
        } catch (_: Throwable) { return null }
    }

    private fun sampleBg(b: Bitmap, nx: Float, ny: Float, nw: Float, nh: Float): Int? {
        try {
            val cw = b.width; val ch = b.height
            val bx = Math.max(0, Math.round((nx - nw / 2f) * cw))
            val by = Math.max(0, Math.round((ny - nh / 2f) * ch))
            if (bx >= cw || by >= ch) return null
            val bw = Math.max(1, Math.min(cw - bx, Math.round(nw * cw)))
            val bh = Math.max(1, Math.min(ch - by, Math.round(nh * ch)))
            val strip = Math.max(1, Math.round(bh * 0.18f))
            var r = 0L; var gg = 0L; var bl = 0L; var n = 0L
            val h1 = Math.min(strip, ch - by)
            val p1 = IntArray(bw * h1); b.getPixels(p1, 0, bw, bx, by, bw, h1)
            for (p in p1) { r += (p shr 16) and 255; gg += (p shr 8) and 255; bl += p and 255; n++ }
            val botY = Math.max(by, by + bh - strip)
            val h2 = Math.min(strip, ch - botY)
            if (h2 > 0) {
                val p2 = IntArray(bw * h2); b.getPixels(p2, 0, bw, bx, botY, bw, h2)
                for (p in p2) { r += (p shr 16) and 255; gg += (p shr 8) and 255; bl += p and 255; n++ }
            }
            if (n == 0L) return null
            return Color.rgb((r / n).toInt(), (gg / n).toInt(), (bl / n).toInt())
        } catch (_: Throwable) { return null }
    }

    // ───────────────────────── الإرسال (باتش ← مجموعات ← المحرك) ─────────────────────────

    /** (v1878 — سبيك علي) تتبّع الوضع البصري في لوج المشغّل تحت نفس إعداد «open_trace» — خطوات: تجميع · حجم الباتش · الطلب · الرد · مكان الترجمة */
    private fun trace(step: String, detail: String) {
        try {
            if (!PlayerActivity.OpenTrace.on) PlayerActivity.OpenTrace.on = Cfg.bool("open_trace", false)
            PlayerActivity.OpenTrace.mark("بصري/" + step + " " + detail)
        } catch (_: Throwable) {}
    }

    private fun flushNow() { while (queueSize() > 0) flush() }

    /** ياخد لحد 30 فريم من الطابور ويبعتهم في سلسلة متسلسلة (الباتش التالي بيستنى اللي قبله) */
    private fun flush() {
        val ex = flushEx ?: return
        val batch = ArrayList<QF>()
        synchronized(queue) {
            if (gridRun) {
                val n = Math.min(GRID_CHUNK, queue.size)
                for (i in 0 until n) batch.add(queue.removeAt(0))
            } else if (hardOnly()) {
                val n = Math.min(batchSize(), queue.size)
                for (i in 0 until n) batch.add(queue.removeAt(0))
            } else if (queue.isNotEmpty()) {   // (v1747) كل الفريمات اللي في دقيقة أول فريم في الطابور
                val m = minuteOf(queue[0].t)
                while (queue.isNotEmpty() && batch.size < MINUTE_MAX && minuteOf(queue[0].t) == m) batch.add(queue.removeAt(0))
            }
        }
        if (batch.isEmpty()) return
        val g = gen
        inflight.addAndGet(batch.size)
        synchronized(flying) { flying.addAll(batch) }
        try {
            ex.execute {
                try { doFlush(batch, g) }
                catch (_: InterruptedException) {}
                catch (e: Throwable) { lg("خطأ: " + e.javaClass.simpleName + " " + (e.message ?: "").take(80)) }
                finally { inflight.addAndGet(-batch.size); synchronized(flying) { flying.removeAll(batch.toSet()) } }
            }
        } catch (_: Throwable) {
            inflight.addAndGet(-batch.size); synchronized(flying) { flying.removeAll(batch.toSet()) }
            for (f in batch) try { f.bmp.recycle() } catch (_: Throwable) {}
        }
    }

    /** (v1747 — بطلب علي 1:01ص) عادي: دقيقة كاملة = مفتاح واحد. المفتاح بيمسك الدقيقة، يبعت مجموعاتها (٦ فريمات للطلب) ورا بعض، وبعدين يخلص ويمسك اللي بعدها. التوازي بين الدقايق = عدد المفاتيح */
    private fun doMinute(batch: List<QF>, g: Int) {
        val subs = ArrayList<List<QF>>()
        var i = 0
        val subN = if (gridRun) GRID_N else HybridVis.SUBBATCH_SIZE
        while (i < batch.size) { subs.add(batch.subList(i, Math.min(i + subN, batch.size))); i += subN }
        val m = minuteOf(batch[0].t)
        status = "👁 دقيقة " + m + " (" + batch.size + " فريم · " + subs.size + " طلب)…"
        if (gridRun) lg("🧩 مقطع " + fx(batch[0].t, 0) + "ث → " + fx(batch[batch.size - 1].t + batch[batch.size - 1].span, 0) + "ث: " + batch.size + " صورة في " + subs.size + " شبكة بمفتاح واحد")
        if (gridRun) trace("تجميع", batch.size.toString() + " فريم · مدى " + fx(batch[0].t, 0) + "→" + fx(batch[batch.size - 1].t + batch[batch.size - 1].span, 0) + "ث")
        if (gridRun) trace("الباتش", subs.size.toString() + " شبكة × " + GRID_N + " فريم · مفتاح واحد")
        else lg("🗝 دقيقة " + m + ": " + batch.size + " فريم في " + subs.size + " طلب بمفتاح واحد")
        var held: String? = null
        try {
            for (sb in subs) {
                if (!alive(g)) break
                trace("الطلب", fx(sb[0].t, 0) + "→" + fx(sb[sb.size - 1].t + sb[sb.size - 1].span, 0) + "ث · " + sb.size + " فريم")
                held = doSub(sb, g, true, held)
            }
        } catch (_: InterruptedException) {
        } catch (e: Throwable) { lg("⚠ دقيقة " + m + " فشلت: " + (e.message ?: e.javaClass.simpleName).take(100)) }
        finally { held?.let { pool.release(it, restMs) } }
        if (alive(g)) synchronized(map) {
            map.dedupe()
            map.rebuildEvents(Math.round(position() * 4).toInt()) { lg(it) }
            status = "👁 " + sent + " طلب | " + map.boxCount() + " نص"
            trace("الرد+المكان", map.boxCount().toString() + " نص في الخريطة")
            save(); changed()
        }
        for (f in batch) if (!f.requeued) try { f.bmp.recycle() } catch (_: Throwable) {}
    }

    private fun doFlush(batch: List<QF>, g: Int) {
        if (!hardOnly() || gridRun) { doMinute(batch, g); return }   // (v1747)
        val subs = ArrayList<List<QF>>()
        var i = 0
        val sbSize = if (hardOnly()) HARD_BATCH else HybridVis.SUBBATCH_SIZE   // (v1720) هاردسب بس: المجموعة = ١٢ فريم في شبكة واحدة (v1721: كانت ٢٠) — مفيش تقسيم ولا توازي جوه الباتش
        while (i < batch.size) { subs.add(batch.subList(i, Math.min(i + sbSize, batch.size))); i += sbSize }
        status = "👁 تحليل " + batch.size + " فريم (" + subs.size + " مجموعات)…"
        lg("🧠 تحليل " + batch.size + " فريم (" + subs.size + " مجموعات متوازية)…")
        val ths = ArrayList<Thread>()
        for (sb in subs) {
            val t = Thread { try { doSub(sb, g) } catch (_: InterruptedException) {} catch (e: Throwable) { lg("⚠ مجموعة فريمات فشلت: " + (e.message ?: e.javaClass.simpleName).take(100)) } }   // (v287) · (v1723 — تقرير كلود ج) المقاطعة = إيقاف عادي (بدء OCR مثلًا) مش فشل مجموعة
            t.isDaemon = true; ths.add(t); t.start()
        }
        try { for (t in ths) t.join() } catch (e: InterruptedException) { for (x in ths) x.interrupt(); throw e }
        if (alive(g)) synchronized(map) {   // (v1689) باتشات متوازية: دمج النتايج واحد واحد
            map.dedupe()
            map.rebuildEvents(Math.round(position() * 4).toInt()) { lg(it) }
            status = "👁 " + sent + " طلب | " + map.boxCount() + " نص"
            trace("الرد+المكان", map.boxCount().toString() + " نص في الخريطة")
            save(); changed()
        }
        for (f in batch) if (!f.requeued) try { f.bmp.recycle() } catch (_: Throwable) {}
    }

    /** مجموعة فريمات (≤6 · هاردسب بس ≤20) ← شبكة واحدة ← المحرك ← الخريطة. فشل نهائي: الفريمات بترجع للطابور (محاولة واحدة بس — v1720) */
    private fun doSub(sb: List<QF>, g: Int, pinMode: Boolean = false, pinIn: String? = null): String? {   // (v1747) pinMode: لو نجح الطلب المفتاح بيفضل ماسكه (مفتاح = دقيقة) وبيترجع للمستدعي؛ غير كده بيترجع null
        var pin = pinIn
        val n = sb.size
        val hard = hardOnly()
        val grid = buildGrid(sb)
        val prompt = (if (gridRun) gridNote(sb) else "") + (if (hard) buildHardPrompt(sb, grid.cols, grid.rows) else buildPrompt(sb, grid.cols, grid.rows))   // (v1720) هاردسب بس: برومبت مخصص · (v1775) الوضع الجديد: توقيت الشبكة في أول البرومبت
        val system = if (hard) VIS_HARD_SYSTEM.replace("§N§", n.toString()) + hardLangLine(detLang) else VIS_SYSTEM.replace("§N§", n.toString()) + hardExtra(detLang)   // (v1720)
        val vis = visSel ?: EngineRegistry.vision() ?: run { lg("⚠ مفيش محرك بصري متاح — الشبكة اتخطت"); pinIn?.let { pool.release(it, 0L) }; return null }
        var last = ""
        var attempt = 0
        var badParse = false
        var cancelFree = 0
        var noCount = false
        if (hard) try { Thread.sleep(java.util.concurrent.ThreadLocalRandom.current().nextLong(0L, 450L)) } catch (_: InterruptedException) { return pinIn }   // (v1720) تشتيت بدايات الطلبات — مفيش طلبين بيطيروا في نفس اللحظة
        while (attempt < 2 && alive(g)) {   // (v1720 — ملف مهمة علي، مشكلة ٢) محاولتين بس لكل مجموعة (كان ٤ — بتحرق المفاتيح)
            while (alive(g) && System.currentTimeMillis() < pauseUntil) Thread.sleep(400)   // (v1720) أول 429 بيوقف كل المجموعات مش المفتاح ده بس
            if (!alive(g)) return pin
            val key = pin ?: (pool.acquire { alive(g) } ?: break)
            pin = null
            var coolMs = restMs
            var ok = false
            var noRetry = false
            val t0 = System.currentTimeMillis()   // (v1588) قياس زمن الرد لترتيب المفاتيح بالسرعة
            try {
                val res = EngineRegistry.visionCall(vis, key, LlmReq(prompt, null, if (gridRun) 4000 else 3000, 0.0, image = grid.jpeg, system = system, model = conf.model, owner = callOwner))
                val parsed = parseVis(res.text, sb, if (gridRun) grid else null)
                if (parsed == null) { last = "رد المحرك مش مفهوم"; lg("⚠ الرد مش واضح — بحاول تاني"); if (badParse) noRetry = true else badParse = true }   // (v1720) «رد مش مفهوم» بيتعاد مرة واحدة بس
                else { applyResult(sb, parsed); ok = true; restMs = Math.max(REST_MIN, restMs * 8 / 10); coolMs = restMs }
            } catch (e: LlmErr) {
                last = e.message ?: ""
                if (e.code == 429) {
                    val sec = Regex("(\\d+(?:\\.\\d+)?)\\s*s").find(e.message ?: "")?.groupValues?.get(1)?.toDoubleOrNull()
                    coolMs = ((sec ?: 60.0) * 1000).toLong().coerceIn(15_000L, 120_000L)
                    restMs = Math.min(REST_MAX, restMs * 2)
                    pauseUntil = maxOf(pauseUntil, System.currentTimeMillis() + coolMs)   // (v1720) الراحة مشتركة لكل المجموعات
                    lg("⏸ 429 على …" + key.takeLast(4) + " — راحة " + (coolMs / 1000) + "ث لكل المجموعات")
                } else if (e.code == 400 || e.code == 401 || e.code == 403) {
                    coolMs = 3_600_000L   // (v1588) ساعة زي حوض الصوتي (كانت ١٠ دقايق بس — منطق أضعف)
                    lg("⚠ المفتاح …" + key.takeLast(4) + " مرفوض (" + e.code + "): " + (e.message ?: "").take(90))
                } else { coolMs = if (e.code == 503) 8_000L else 3_000L; lg("⚠ خطأ " + e.code + ": " + (e.message ?: "").take(90)) }
            } catch (e: java.io.IOException) {
                if (!alive(g)) { pool.release(key, 0L); return null }   // (v1723 — تقرير كلود ج) المسح اتوقف (بدء OCR/إيقاف): القطع ده مش «مشكلة اتصال» والرسالة كانت مضللة
                last = e.message ?: "مشكلة اتصال"; coolMs = 1_500L; lg(if (last.contains("جوجل") || last.contains("المترجم")) "⚠ " + last.take(110) else "⚠ مشكلة اتصال — بحاول تاني")
            } catch (e: InterruptedException) {
                pool.release(key, 0L); throw e
            } catch (e: Exception) {
                last = e.javaClass.simpleName + " " + (e.message ?: ""); lg("⚠ خطأ " + e.javaClass.simpleName + ": " + (e.message ?: "").take(80))
            }
            if (ok && pinMode) {   // (v1747) المفتاح فاضل ماسكه للدقيقة دي: نسجّل زمنه ونستنى الراحة ونكمّل بنفس المفتاح
                pool.touch(key, System.currentTimeMillis() - t0); sent++
                val until = System.currentTimeMillis() + coolMs
                while (alive(g) && System.currentTimeMillis() < until) Thread.sleep(200)
                return key
            }
            pool.release(key, coolMs, System.currentTimeMillis() - t0, ok)   // (v1588) تسجيل الزمن للترتيب بالسرعة
            if (ok) { sent++; return null }
            if (!ok && cancelFree < 2 && Regex("(?i)cancel|socket closed").containsMatchIn(last)) { cancelFree++; noCount = true }   // (v1725) قطع بسبب seek/تحويل مش عطل حقيقي: المحاولة ما بتتحسبش (مرتين بالكتير)
            if (noRetry) break
            if (noCount) noCount = false else attempt++
        }
        if (!alive(g)) return null
        lg("❌ فشل تحليل " + n + " فريم: " + last.take(100))
        for (f in sb) {
            if (!Regex("(?i)cancel|socket closed").containsMatchIn(last)) f.tries++
            if (f.tries < 2) { f.requeued = true; synchronized(queue) { queue.add(0, f) } }   // (v1720) الفريمات بترجع للطابور مرة واحدة (كانت ٣)
        }
            return null
    }

    /** بيحط نتيجة مجموعة في الخريطة ويسجّل في اللوج */
    private fun applyResult(sb: List<QF>, parsedIn: List<HParsed>) {
        if (paused) { lg("⏸ تجاهل نتيجة وصلت والمسح متوقف مؤقتًا"); return }   // (v1784 — تدقيق 8) نتايج راحة وهي متوقفة كانت بتطبق
        var parsed = parsedIn
        if (hardOnly()) {   // (v1720 — ملف مهمة علي، مشكلة ١) فلتر الموضع في الكود: المقبول بس نصوص شريط الترجمة — اللافتات والعناوين بتتجاهل وتتسجّل
            val kept = ArrayList<HParsed>(parsed.size)
            for (p in parsed) {
                if (bandOk(p.box.y)) { kept.add(p); bandFeed(p.box.y) }
                else { bandReject(p.box.y); lg("🚫 تجاهل نص برّه شريط الهاردسب (y=" + fx(p.box.y.toDouble(), 2) + "): \"" + p.box.original.take(40) + "\"") }
            }
            if (detLang.isBlank()) { val l = kept.firstOrNull { it.box.lang.isNotBlank() }?.box?.lang?.trim() ?: ""; if (l.isNotBlank()) { detLang = l; lg("🔤 لغة الهاردسب المكتشفة: " + l + " — هتتثبت للفيديو ده") } }   // (v1720 — مراجعة كلود ٢) حفظ اللغة المكتشفة
            parsed = kept
        }
        val frs = ArrayList<HFrame>()
        for (f in sb) frs.add(HFrame(f.qk, Math.round(f.hold * 4).toInt(), f.vw, f.vh))
        val places = ArrayList<HPlace>()
        for (p in parsed) for (fi in p.frames) {
            val f = sb[fi - 1]
            val bx = p.pos[fi] ?: p.box   // (v1777) مكان خاص بالفريم ده لو الموديل ذكره
            val st = if (gridRun && !hardOnly()) sampleStyle(f.bmp, bx.x, bx.y, bx.w, bx.h) else null   // (v1777) لون الخلفية والنص من بكسلات الفريم نفسه
            if (st != null) {
                val fg = if (st.size > 1 && st[1] != 0) String.format(java.util.Locale.US, "#%06X", st[1] and 0xFFFFFF) else bx.fgHex
                places.add(HPlace(f.qk, bx.withStyle(String.format(java.util.Locale.US, "#%06X", st[0] and 0xFFFFFF), fg, Math.max(bx.opacity, 88), st[0])))
            } else places.add(HPlace(f.qk, bx.withBg(sampleBg(f.bmp, bx.x, bx.y, bx.w, bx.h))))
        }
        val noise = ArrayList<String>()
        map.minDisplayQ = if (hardOnly()) (HARD_STEP * 4).toInt() else HybridVis.MIN_DISPLAY_Q   // (v1723 — تقرير كلود ب١) في هاردسب بس أقل مدة عرض ≥ خطوة المسح (٣ث): الترجمة كانت بتظهر ١٫٧٥ث من كل ٣ث
        map.apply(frs, places, noise)
        for (m in noise) lg(m)
        for (f in sb) markDone(f.t, f.t + f.span)
        if (parsed.isEmpty()) lg("لا نصوص — دفعة " + sb.size + " فريم")
        else {
            lg(parsed.size.toString() + " نص — دفعة " + sb.size + " فريم")
            for (p in parsed) {
                val f0 = sb[p.frames[0] - 1]
                val fl = sb[p.frames[p.frames.size - 1] - 1]
                lg("  🖥 [" + clk(f0.t) + "–" + clk(fl.t + fl.span) + "] (ف" + p.frames[0] + "@" + fx(f0.t, 2) + "s) أصل: \"" + p.box.original.replace("\n", " / ") + "\" ← ترجمة: \"" + p.box.translated.replace("\n", " / ") + "\"")   // (v1781) الأصل والترجمة والتوقيت في اللوج
                try { CheckLog.visAdd(f0.t, p.box.original, p.box.translated) } catch (_: Throwable) {}   // (v1574) تشيك لوج: لوج البصري الفرعي (الأصلي + الترجمة)
                try { CheckLog.trAdd(try { EngineRegistry.current().id } catch (_: Throwable) { "" }, "بصري", f0.t, p.box.original, p.box.translated) } catch (_: Throwable) {}   // (v1719) لوج الترجمة اللايف
            }
        }
        changed()
    }

    /** (v1775 — بطلب علي) الوضع الجديد: توقيت الشبكة (من ثانية كذا لثانية كذا) عشان كل ترجمة ترجع في مكانها الزمني الصح */
    private fun gridNote(sb: List<QF>): String {
        val a = sb[0].t; val z = sb[sb.size - 1].t + sb[sb.size - 1].span
        return "🕒 توقيت الشبكة: الشبكة دي من الثانية " + fx(a, 0) + " للثانية " + fx(z, 0) + " من الفيديو — " + sb.size + " صور بالتتابع (فريم كل " + fx(sb[0].span, 0) + " ثانية): من اليسار لليمين ومن أعلى لأسفل. كل خلية = لحظة واحدة ووقتها مكتوب في شريطها وفي القايمة تحت. سجّل كل نص بأرقام الفريمات اللي ظهر فيها بالظبط عشان الترجمة ترجع في مكانها الزمني الصح.\n" +
            "📍 المكان: لكل نص أضف box_2d = [ymin,xmin,ymax,xmax] بإحداثيات من ٠ لـ١٠٠٠ على الصورة الكبيرة كلها (زي ما بتحدد الأجسام عادةً) حوالين حروف النص بالظبط، وكمان x,y,w,h نسبة جوه الخلية كاحتياطي. التطبيق هو اللي بيحوّل box_2d لمكان الخلية، فمتحاولش تحسب مكان الخلية بنفسك.\n" +
            "↔️ لو مكان النص اختلف (أكتر من ٣٪) من فريم لفريم، سجّل المكان الأساسي في x,y,w,h وأضف الحقل pos: [{\"f\":رقم_الفريم,\"x\":0.0,\"y\":0.0,\"w\":0.0,\"h\":0.0,\"angle\":0}] لكل فريم مكانه مختلف (ولو تقدر ضيف box_2d جوه كل عنصر pos).\n" +
            "🎨 اللون: bg_hex = لون الخلفية الفعلي حوالين حروف النص بالظبط (مش لون مفترض)، text_hex = لون حروف النص الأصلي بالظبط، وحافظ على has_box وopacity_pct زي الأصل.\n\n"
    }
    private fun buildPrompt(sb: List<QF>, cols: Int, rows: Int): String {
        val list = StringBuilder()
        for ((i, f) in sb.withIndex()) {
            if (i > 0) list.append('\n')
            list.append("فريم #").append(i + 1).append(" عند ").append(fx(f.t, 3)).append("s — موضعه في الصورة: العمود ").append((i % cols) + 1).append(" الصف ").append((i / cols) + 1)
        }
        return VIS_PROMPT.replace("§N§", sb.size.toString()).replace("§ROWS§", rows.toString()).replace("§COLS§", cols.toString()).replace("§LIST§", list.toString()) + hardExtra(detLang)
    }

    /** (v1720) نفس بناء البرومبت بس بالبرومبت المخصص لهاردسب بس */
    private fun buildHardPrompt(sb: List<QF>, cols: Int, rows: Int): String {
        val list = StringBuilder()
        for ((i, f) in sb.withIndex()) {
            if (i > 0) list.append('\n')
            list.append("فريم #").append(i + 1).append(" عند ").append(fx(f.t, 3)).append("s — موضعه في الصورة: العمود ").append((i % cols) + 1).append(" الصف ").append((i / cols) + 1)
        }
        return VIS_HARD_PROMPT.replace("§N§", sb.size.toString()).replace("§ROWS§", rows.toString()).replace("§COLS§", cols.toString()).replace("§LIST§", list.toString())
    }

    /** شبكة صورة واحدة من الفريمات: إطار أبيض + علامات مواضع كل 10% (سماوي عند 50%) + شريط سفلي «#رقم  وقت بالمللي» */
    private fun buildGrid(fr: List<QF>): Grid {
        val n = fr.size
        val cols = if (gridRun) Math.max(1, Math.ceil(Math.sqrt(n.toDouble())).toInt()) else Math.max(1, Math.ceil(Math.sqrt(n * (16.0 / 9.0))).toInt())   // (v1777) الجديد: ٣×٣ بدل ٤×٣ — خلايا أكبر
        val rows = Math.ceil(n.toDouble() / cols).toInt()
        val cw = fr[0].bmp.width; val ch = fr[0].bmp.height
        val label = 28; val border = 3; val pad = 6
        val totalW = cols * (cw + border * 2 + pad) + pad
        val totalH = rows * (ch + label + border * 2 + pad) + pad
        val bmp = Bitmap.createBitmap(totalW, totalH, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.rgb(17, 17, 17))
        val stroke = Paint(); stroke.style = Paint.Style.STROKE; stroke.color = Color.WHITE; stroke.strokeWidth = border.toFloat()
        val tick = Paint(Paint.ANTI_ALIAS_FLAG)
        val small = Paint(Paint.ANTI_ALIAS_FLAG); small.textSize = 9f; small.typeface = Typeface.MONOSPACE
        val txt = Paint(Paint.ANTI_ALIAS_FLAG); txt.color = Color.WHITE; txt.textSize = 14f; txt.textAlign = Paint.Align.CENTER; txt.typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        val bar = Paint(); bar.color = Color.argb(209, 0, 0, 0)
        for ((i, f) in fr.withIndex()) {
            val col = i % cols; val row = i / cols
            val x = (pad + col * (cw + border * 2 + pad) + border).toFloat()
            val y = (pad + row * (ch + label + border * 2 + pad) + border).toFloat()
            val hb = border / 2f
            c.drawRect(x - hb, y - hb, x - hb + cw + border, y - hb + ch + label + border, stroke)
            c.drawBitmap(f.bmp, x, y, null)
            if (gridRun) {   // (v1777) مسطرة أوضح: علامات أطول وأتخن + أرقام على كل ١٠٪ + علامات + عند الأرباع
                val tl = Math.max(12f, ch / 14f)
                val lab = Paint(Paint.ANTI_ALIAS_FLAG); lab.textSize = Math.max(11f, ch / 22f); lab.typeface = Typeface.MONOSPACE
                val pill = Paint(); pill.color = Color.argb(170, 0, 0, 0)
                for (p in 1..9) {
                    val pf = p / 10f; val mid = p == 5
                    tick.color = if (mid) Color.argb(235, 0, 255, 255) else Color.argb(205, 255, 255, 0)
                    tick.strokeWidth = if (mid) 2.2f else 1.4f
                    val lx = x + pf * cw; val ly = y + pf * ch
                    c.drawLine(lx, y, lx, y + tl, tick); c.drawLine(lx, y + ch - tl, lx, y + ch, tick)
                    c.drawLine(x, ly, x + tl, ly, tick); c.drawLine(x + cw - tl, ly, x + cw, ly, tick)
                    lab.color = tick.color
                    val sl = String.format(Locale.US, "%.1f", pf)
                    lab.textAlign = Paint.Align.CENTER
                    c.drawRect(lx - lab.textSize, y + tl, lx + lab.textSize, y + tl + lab.textSize + 3f, pill)
                    c.drawText(sl, lx, y + tl + lab.textSize, lab)
                    lab.textAlign = Paint.Align.LEFT
                    c.drawRect(x + tl, ly - lab.textSize / 2f - 1f, x + tl + lab.textSize * 2.2f, ly + lab.textSize / 2f + 2f, pill)
                    c.drawText(sl, x + tl + 2f, ly + lab.textSize / 3f, lab)
                }
                for (qx in intArrayOf(25, 50, 75)) for (qy in intArrayOf(25, 50, 75)) {
                    val mid2 = qx == 50 && qy == 50
                    tick.color = if (mid2) Color.argb(235, 0, 255, 255) else Color.argb(170, 255, 255, 0); tick.strokeWidth = 1.2f
                    val cx = x + qx / 100f * cw; val cy = y + qy / 100f * ch
                    c.drawLine(cx - 5f, cy, cx + 5f, cy, tick); c.drawLine(cx, cy - 5f, cx, cy + 5f, tick)
                }
            } else for (p in 1..9) {
                val pf = p / 10f
                val mid = p == 5
                tick.color = if (mid) Color.argb(217, 0, 255, 255) else Color.argb(140, 255, 255, 0)
                tick.strokeWidth = if (mid) 1.4f else 0.8f
                val lx = x + pf * cw
                c.drawLine(lx, y, lx, y + 7f, tick); c.drawLine(lx, y + ch - 7f, lx, y + ch, tick)
                val ly = y + pf * ch
                c.drawLine(x, ly, x + 7f, ly, tick); c.drawLine(x + cw - 7f, ly, x + cw, ly, tick)
                if (p == 1 || p == 5 || p == 9) {
                    small.color = if (mid) Color.argb(230, 0, 255, 255) else Color.argb(180, 255, 255, 0)
                    c.drawText(String.format(Locale.US, "%.1f", pf), lx + 1f, y + 10f, small)
                }
            }
            c.drawRect(x, y + ch, x + cw, y + ch + label, bar)
            c.drawText("#" + (i + 1) + "  " + fx(f.t, 3) + "s", x + cw / 2f, y + ch + label / 2f + 5f, txt)
        }
        val o = ByteArrayOutputStream()
        bmp.compress(Bitmap.CompressFormat.JPEG, if (gridRun) 92 else 88, o)
        bmp.recycle()
        return Grid(o.toByteArray(), cols, rows, totalW, totalH, cw, ch)
    }

    /** رد المحرك: كل نص معاه frames:[أرقام] — بنتجاهل أي نص من غير أرقام صالحة. null = الرد مش JSON مفهوم (يتعاد) */
    /**
     * (v1779) box_2d = [ymin,xmin,ymax,xmax] من ٠ لـ١٠٠٠ على الشبكة كلها (الصيغة اللي الموديل بيتقنها).
     * بنحدد الخلية اللي مركز النص فيها ونرجّع [x,y,w,h] نسبة جوه الخلية دي. null لو مفيش box_2d صالح أو برّه كل الخلايا.
     */
    private fun box2dToCell(a: org.json.JSONArray?, g: Grid?): FloatArray? {
        if (a == null || g == null || a.length() < 4 || g.tw <= 0 || g.cw <= 0) return null
        val ymin = a.optDouble(0, Double.NaN); val xmin = a.optDouble(1, Double.NaN); val ymax = a.optDouble(2, Double.NaN); val xmax = a.optDouble(3, Double.NaN)
        if (ymin.isNaN() || xmin.isNaN() || ymax.isNaN() || xmax.isNaN() || ymax <= ymin || xmax <= xmin) return null
        if (ymax > 1000.0 || xmax > 1000.0 || ymin < 0.0 || xmin < 0.0) return null
        val pcx = (xmin + xmax) / 2000.0 * g.tw; val pcy = (ymin + ymax) / 2000.0 * g.th
        val border = 3; val label = 28; val pad = 6
        val col = ((pcx - pad) / (g.cw + border * 2 + pad)).toInt().coerceIn(0, g.cols - 1)
        val row = ((pcy - pad) / (g.ch + label + border * 2 + pad)).toInt().coerceIn(0, g.rows - 1)
        val ox = pad + col * (g.cw + border * 2 + pad) + border; val oy = pad + row * (g.ch + label + border * 2 + pad) + border
        val rx = (pcx - ox) / g.cw; val ry = (pcy - oy) / g.ch
        if (rx < -0.05 || rx > 1.05 || ry < -0.05 || ry > 1.05) return null   // وقع في الإطار/الشريط مش جوه صورة
        val w = (xmax - xmin) / 1000.0 * g.tw / g.cw; val h = (ymax - ymin) / 1000.0 * g.th / g.ch
        return floatArrayOf(rx.coerceIn(0.0, 1.0).toFloat(), ry.coerceIn(0.0, 1.0).toFloat(), w.coerceIn(0.0, 1.0).toFloat(), h.coerceIn(0.0, 1.0).toFloat())
    }

    private fun parseVis(txt: String, sb: List<QF>, g: Grid? = null): List<HParsed>? {
        val j = Parse.json(txt) ?: return null
        val a = j.optJSONArray("texts") ?: return if (j.has("texts")) emptyList() else null
        val out = ArrayList<HParsed>()
        for (i in 0 until a.length()) {
            val o = a.optJSONObject(i) ?: continue
            val og = o.optString("original").trim(); val tr = o.optString("translated").trim()
            val idx = java.util.TreeSet<Int>()
            val fa = o.optJSONArray("frames")
            if (fa != null) {
                for (k in 0 until fa.length()) {
                    val d = fa.optDouble(k, Double.NaN)
                    if (d.isNaN()) continue
                    val nn = Math.round(d).toInt()
                    if (nn >= 1 && nn <= sb.size) idx.add(nn)
                }
            } else {
                val d = o.optDouble("frame", Double.NaN)
                if (!d.isNaN()) { val nn = Math.round(d).toInt(); if (nn >= 1 && nn <= sb.size) idx.add(nn) }
            }
            if (idx.isEmpty()) { lg("⚠️ تجاهل نص \"" + og + "\" — مفيش frames صالحة في الرد"); continue }
            if (og.isEmpty() || tr.isEmpty()) continue
            var bxv = frac(o.optDouble("x", 0.5), 0.5); var byv = frac(o.optDouble("y", 0.5), 0.5)
            var bwv = frac(o.optDouble("w", 0.15), 0.15).coerceIn(0.03f, 1f); var bhv = frac(o.optDouble("h", 0.04), 0.04).coerceIn(0.02f, 0.5f)
            val cvt = box2dToCell(o.optJSONArray("box_2d"), g)   // (v1779) إحداثيات الصورة الكبيرة ← مكان جوه الخلية (حساب في الكود)
            if (cvt != null) { bxv = cvt[0]; byv = cvt[1]; bwv = cvt[2].coerceIn(0.03f, 1f); bhv = cvt[3].coerceIn(0.02f, 0.5f) }
            lg("  📍 " + og.take(14).replace("\n", " ") + " ← " + (if (cvt != null) "box_2d" else "x,y") + " x=" + fx(bxv.toDouble(), 2) + " y=" + fx(byv.toDouble(), 2) + " (الموديل قال x=" + fx(o.optDouble("x", -1.0), 2) + " y=" + fx(o.optDouble("y", -1.0), 2) + ")")
            val box = HBox(bxv, byv, bwv, bhv,
                o.optDouble("angle", 0.0).toFloat().coerceIn(-45f, 45f), og, tr, o.optString("lang"),
                o.optString("bg_hex"), o.optString("text_hex"), o.optInt("opacity_pct", 80).coerceIn(0, 100), o.optBoolean("has_box"))
            val pm = HashMap<Int, HBox>()
            val pa = o.optJSONArray("pos")
            if (pa != null) for (k in 0 until pa.length()) {   // (v1777) مكان مختلف لكل فريم (اختياري)
                val po = pa.optJSONObject(k) ?: continue
                val pf = Math.round(po.optDouble("f", Double.NaN)).toInt()
                if (pf < 1 || pf > sb.size || !idx.contains(pf)) continue
                val pc = box2dToCell(po.optJSONArray("box_2d"), g)
                pm[pf] = if (pc != null) box.withPos(pc[0], pc[1], pc[2].coerceIn(0.03f, 1f), pc[3].coerceIn(0.02f, 0.5f), po.optDouble("angle", box.angle.toDouble()).toFloat().coerceIn(-45f, 45f))
                else box.withPos(frac(po.optDouble("x", box.x.toDouble()), box.x.toDouble()), frac(po.optDouble("y", box.y.toDouble()), box.y.toDouble()),
                    frac(po.optDouble("w", box.w.toDouble()), box.w.toDouble()).coerceIn(0.03f, 1f), frac(po.optDouble("h", box.h.toDouble()), box.h.toDouble()).coerceIn(0.02f, 0.5f),
                    po.optDouble("angle", box.angle.toDouble()).toFloat().coerceIn(-45f, 45f))
            }
            out.add(HParsed(idx.toList(), box, pm))
        }
        return out
    }

    // ───────────────────────── السجل (للعرض) ─────────────────────────

    /** جدول الترجمات البصرية (من → إلى + الأصل والترجمة) */
    /** (v226) مجالات النصوص البصرية (ثواني) — علامات زرقاء على شريط التقدم */
    fun spans(): List<DoubleArray> = try { map.spansSec() + frames.filter { it.boxes.isNotEmpty() }.map { doubleArrayOf(it.t, it.t + it.dur) } } catch (_: Throwable) { emptyList() }
    /** (v226) النصوص البصرية بأوقاتها — لقايمة 📝 الجمل */
    fun entries(): List<VisEntry> = try { map.entries() + frames.flatMap { f -> f.boxes.map { VisEntry(f.t, f.t + f.dur, it.original, it.translated) } } } catch (_: Throwable) { emptyList() }
    fun tableText(): String = map.tableText()
    /** أحداث الظهور/التمديد/الرجوع/الاختفاء */
    fun eventsText(): String = map.eventsText()

    // ───────────────────────── أدوات ─────────────────────────

    private fun toJpeg(b: Bitmap, maxSide: Int = 1024, q: Int = 82): ByteArray {
        val m = maxOf(b.width, b.height); val sc = if (m > maxSide) maxSide.toFloat() / m else 1f
        val s = if (sc < 1f) Bitmap.createScaledBitmap(b, (b.width * sc).toInt().coerceAtLeast(1), (b.height * sc).toInt().coerceAtLeast(1), true) else b
        val o = ByteArrayOutputStream(); s.compress(Bitmap.CompressFormat.JPEG, q, o)
        if (s !== b) s.recycle()
        return o.toByteArray()
    }

    private fun col(h: String?, def: Int): Int = try { Color.parseColor((h ?: "").trim()) } catch (_: Exception) { def }

    /** المحرك ساعات بيرجّع الإحداثيات 0-100 أو 0-1000 بدل 0-1 — بنرجّعها لنسبة صحيحة عشان النص مايطلعش بره الفيديو */
    private fun frac(v: Double, def: Double): Float {
        if (v.isNaN()) return def.toFloat()
        val n = when { v > 1.5 && v <= 100.0 -> v / 100.0; v > 100.0 -> v / 1000.0; else -> v }
        return n.coerceIn(0.0, 1.0).toFloat()
    }

    private fun boxOf(o: JSONObject): VisBox? {
        val tr = o.optString("translated").trim(); val og = o.optString("original").trim()
        if (tr.isEmpty() || og.isEmpty()) return null
        return VisBox(frac(o.optDouble("x", 0.5), 0.5), frac(o.optDouble("y", 0.5), 0.5),
            frac(o.optDouble("w", 0.15), 0.15).coerceIn(0.03f, 1f), frac(o.optDouble("h", 0.04), 0.04).coerceIn(0.02f, 0.5f),
            o.optDouble("angle", 0.0).toFloat().coerceIn(-45f, 45f), og, tr, col(o.optString("bg_hex"), Color.BLACK), col(o.optString("text_hex"), Color.WHITE), o.optInt("opacity_pct", 80).coerceIn(0, 100), o.optBoolean("has_box"))
    }

    /** null = الرد مش JSON مفهوم (يتعاد)، قائمة فاضية = JSON سليم من غير نصوص */
    private fun parseOrNull(txt: String): List<VisBox>? {
        val j = Parse.json(txt) ?: return null
        val out = ArrayList<VisBox>()
        j.optJSONArray("texts")?.let { a -> for (i in 0 until a.length()) { a.optJSONObject(i)?.let { o -> boxOf(o)?.let { out.add(it) } } } }
        j.optJSONArray("lines")?.let { a -> for (i in 0 until a.length()) {
            val o = a.optJSONObject(i) ?: continue
            val tr = o.optString("translated").trim(); val og = o.optString("original").trim()
            if (tr.isEmpty() || og.isEmpty()) continue
            val y = frac(o.optDouble("y", 0.88), 0.88).coerceIn(0.05f, 0.97f); val h = frac(o.optDouble("h", 0.09), 0.09).coerceIn(0.05f, 0.3f)
            out.add(VisBox(0.5f, y, 0.9f, h, 0f, og, tr, Color.BLACK, Color.WHITE, 90, true))
        } }
        return out
    }

    /** نتايج اللقطات اليدوية (فريم + مدة) */
    private fun frameBoxes(sec: Double): List<VisBox> {
        var f: VisFrame? = null
        for (x in frames) if (x.t <= sec + 0.3 && (f == null || x.t > f.t)) f = x
        return if (f != null && sec <= f.t + f.dur) f.boxes else emptyList()
    }

    /** HBox ← VisBox: لون الخلفية = bg_hex من المحرك، وإلا المسحوب من الفريم، وإلا أسود */
    private fun toVis(b: HBox, alpha: Float): VisBox =
        VisBox(b.x, b.y, b.w, b.h, b.angle, b.original, b.translated, col(b.bgHex, b.sampledBg ?: Color.BLACK), col(b.fgHex, Color.WHITE), b.opacity, b.hasBox, alpha)

    /**
     * اللي يتعرض عند الثانية دي. sec = وقت اللقطات اليدوية (بعد تزامن الترجمة)، media = وقت الفيديو الفعلي:
     * المقطع النشط (الأضيق مدى) بيظهر قبل توقيته بنص ثانية وبيفضل بعده نص ثانية بظهور/اختفاء تدريجي.
     */
    fun boxesAt(sec: Double, media: Double = sec): List<VisBox> {
        val base = frameBoxes(sec)
        val v = map.activeAt(Math.round(media * 4).toInt()) ?: return base
        val s = v.sq / 4.0 - HybridVis.LEAD_Q / 4.0
        val e = v.eq / 4.0 + HybridVis.LAG_Q / 4.0
        if (media < s || media > e) return base   // (v1560) خارج نافذة الظهور: القاعدة بس — الـfade بقى جوه الـoverlay بأنيميشن حقيقي مستقل عن نبض الـtick
        val key = v.sq.toString() + ":" + v.ver
        if (key != cacheKey) { cacheKey = key; cacheList = v.boxes.map { toVis(it, 1f) } }
        return cacheList.ifEmpty { base }   // (v1544) ممنوع دمج المسارين: كان بيرسم النص مرتين فوق بعض
    }
}

/** طبقة رسم فوق الفيديو: بترسم نصوص الوضع البصري في مواضعها (نسب من حدود الفيديو الفعلية) */
class VisualOverlay(ctx: Context) : View(ctx) {
    private companion object { const val FADE_MS = 160L }
    var boxes: List<VisBox> = emptyList()
    /** (v1766 — بطلب علي) هجين: شريط تحت محجوز لسطر الترجمة الصوتية — صناديق البصري ماتتراسمش عليه (بتطلع فوقه بلون مختلف) */
    var reserveBottom: Boolean = false
    /** (v1804 — قرار علي ١٠:٠٩ص) هارد سب مستقل بـlibass: في وضع «هاردسب بس» الترجمة بتترسم بسطور ASS جاهزة من libass بدل الصناديق اليدوية */
    var libassHard: Boolean = false
    var area: () -> RectF = { RectF(0f, 0f, width.toFloat(), height.toFloat()) }
    private val bgP = Paint(Paint.ANTI_ALIAS_FLAG)
    private val assP = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private var assW = 0; private var assH = 0
    private var assImgs: List<io.github.peerless2012.ass.AssTex>? = null   // (v1808) صورة الهارد سب متخزّنة لحد ما النصوص/المقاس يتغيّروا (مفيش بناء مفتاح كل فريم)
    private var assBoxes: List<VisBox> = emptyList()
    private var diagAt = 0L   // (v1812) تشخيص: حالة الرسم في اللوج كل ٦ ثواني
    private val assDst = RectF()   // (v1811) مستطيل الرسم لما نحتاج نكبّر صورة الهارد سب
    private val tp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { typeface = Typeface.DEFAULT_BOLD }
    /** (v1560 — طلب علي) فيدينج نضيف وسريع: كل صندوق ليه أنيميشن ظهور/اختفاء بتوقيت الساعة (مش بنبض الـtick اللي كان بيدّي خطوة أو اتنين) — النص والخلفية بيتلاشوا مع بعض بـ ١٦٠ مللي */
    private class Anim(var box: VisBox, var from: Float, var to: Float, var t0: Long)
    private val anims = LinkedHashMap<String, Anim>()
    private fun keyOf(b: VisBox) = b.original + "|" + Math.round(b.x * 50) + "," + Math.round(b.y * 50)
    /** (v1723 — تقرير كلود ب٣) مفتاح ثابت للصندوق: قراءة جديدة قريبة (نفس النص تقريبًا في نفس المكان) بتاخد مفتاح الصندوق الظاهر ويتحدّث نصه من غير fade-out/fade-in (وميض) */
    private fun stableKey(x: VisBox, taken: HashSet<String>): String {
        val k = keyOf(x)
        if (anims.containsKey(k)) return k
        var hit: String? = null
        for ((ek, a) in anims) {
            if (taken.contains(ek)) continue
            val b = a.box
            if (Math.abs(b.x - x.x) <= 0.06f && Math.abs(b.y - x.y) <= 0.06f && HybridVis.sameText(b.original, x.original)) { hit = ek; break }
        }
        if (hit != null) { val a = anims.remove(hit); if (a != null) anims[k] = a }
        return k
    }
    private fun curA(a: Anim, now: Long): Float { val k = ((now - a.t0).toFloat() / FADE_MS).coerceIn(0f, 1f); return a.from + (a.to - a.from) * (k * k * (3f - 2f * k)) }
    fun showBoxes(b: List<VisBox>) {
        if (b === boxes) return
        if (b.isEmpty() && boxes.isEmpty() && anims.isEmpty()) return
        boxes = b
        val now = android.os.SystemClock.uptimeMillis()
        val keep = HashSet<String>()
        for (x in b) {
            val k = stableKey(x, keep); keep.add(k)
            val a = anims[k]
            if (a == null) anims[k] = Anim(x, 0f, 1f, now)
            else { a.box = x; if (a.to < 1f) { a.from = curA(a, now); a.to = 1f; a.t0 = now } }
        }
        for ((k, a) in anims) if (k !in keep && a.to > 0f) { a.from = curA(a, now); a.to = 0f; a.t0 = now }
        invalidate()
    }
    private fun lum(c: Int) = (0.299f * Color.red(c) + 0.587f * Color.green(c) + 0.114f * Color.blue(c)) / 255f

    /** (v1809) الطبقة اتشالت من الشاشة (قفل اللاعب): بنفرّغ صورة الهارد سب المتخزّنة ونفك مشغّل libass — مفيش ذاكرة ماسكة بعد القفل */
    override fun onDetachedFromWindow() {
        try {
            assImgs = null
            assBoxes = emptyList()
            AssSub.trim()
        } catch (_: Throwable) {}
        try { super.onDetachedFromWindow() } catch (_: Throwable) {}
    }

    private var drawErrLogged = false   // (v1810) حارس الرسم: أول استثناء بيتسجّل مرة واحدة وبنكمّل من غيره

    /** (v1810) أي استثناء في الرسم (بما فيه صور libass الأصلية) بيتخطّى الفريم بدل ما يقفل اللاعب — والسبب بيتسجّل مرة واحدة */
    override fun onDraw(c: Canvas) {
        try {
            drawFrame(c)
        } catch (t: Throwable) {
            if (!drawErrLogged) {
                drawErrLogged = true
                try { LogStore.add("⚠️ رسم الطبقة البصرية وقع — الفريم اتخطّى: " + (t.message ?: t.javaClass.simpleName)) } catch (_: Throwable) {}
            }
        }
    }

    private fun drawFrame(c: Canvas) {
        if (anims.isEmpty()) return
        val r = area(); val d = resources.displayMetrics.density
        if (r.width() < 20f || r.height() < 20f) return
        val now = android.os.SystemClock.uptimeMillis()
        if (now - diagAt > 6000L) { diagAt = now; try { LogStore.add("🖥 رسم البصري: " + anims.size + " صندوق · libass=" + libassHard + (if (AssSub.failed) " (فشل: " + AssSub.reason + ")" else "") + " · المنطقة " + r.width().toInt() + "×" + r.height().toInt() + " · أول نص: " + (anims.values.firstOrNull()?.box?.translated ?: "").take(30)) } catch (_: Throwable) {} }
        if (libassHard && drawLibass(c, r, now)) return   // (v1804) هارد سب بـlibass — لو فشل بنكمل بالرسم القديم
        val occupied = ArrayList<RectF>(anims.size)   // (v1544) منع تكدس الصناديق فوق بعض
        if (reserveBottom) occupied.add(RectF(r.left, r.bottom - r.height() * 0.2f, r.right, r.bottom))   // (v1766) مكان سطر الصوتي
        var animating = false
        val it = anims.entries.iterator()
        while (it.hasNext()) {
            val a = it.next().value
            val al = curA(a, now)
            if (a.to <= 0f && al <= 0.01f) { it.remove(); continue }
            if (now - a.t0 < FADE_MS) animating = true
            drawBox(c, r, d, a.box, occupied, al)
        }
        if (animating) postInvalidateOnAnimation()
    }

    /** (v1808) نفس الصناديق بالظبط؟ (نص/مكان/لون/خلفية) — مقارنة رخيصة بدل بناء مفتاح نصي كل فريم */
    private fun sameBoxes(a: List<VisBox>, b: List<VisBox>): Boolean {
        if (a.size != b.size) return false
        for (i in a.indices) {
            val x = a[i]; val y = b[i]
            if (x.translated != y.translated || x.x != y.x || x.y != y.y || x.hasBox != y.hasBox || x.bg != y.bg || x.fg != y.fg || x.opacity != y.opacity || x.h != y.h || x.angle != y.angle) return false   // (v1821) الحجم والميل كمان
        }
        return true
    }

    /** (v1804) هارد سب مستقل بـlibass: صورة جاهزة (خط وتشكيل عربي وظل من libass) بدل الصناديق. false = الرسم القديم */
    private fun drawLibass(c: Canvas, r: RectF, now: Long): Boolean {
        var maxA = 0f
        var animating = false   // (v1813) فيه فيدينج شغّال؟ لازم نطلب فريم تاني وإلا الظهور/الاختفاء يبان متقطّع
        val list = ArrayList<VisBox>(anims.size)
        for (a in anims.values) {
            val al = curA(a, now)
            if (now - a.t0 < FADE_MS) animating = true
            if (al > maxA) maxA = al
            if (a.to <= 0f && al <= 0.01f) continue
            if (a.box.translated.isNotBlank()) list.add(a.box)
        }
        if (list.isEmpty() || maxA <= 0.01f) return false
        // (v1811) سقف ١٩٢٠ بكسل لعرض صورة الهارد سب: فيديو 4K كان بيطلب صورة ٣٨٤٠×٢١٦٠ (٣٣ ميجا) مع كل تغيير نص — خطر على التلفزيون ٣٢-بت والموبايل
        val capW = if (width > 1920) 1920 else width
        val capH = if (capW == width) height else (capW.toFloat() * height / width).toInt().coerceAtLeast(1)
        if (assImgs == null || assW != capW || assH != capH || !sameBoxes(list, assBoxes)) {   // (v1808) بنعيد الرسم لما النصوص/المقاس يتغيّروا بس
            val got = try { AssSub.images(list, capW, capH) } catch (t: Throwable) { null }
            if (got == null) { AssSub.warnOnce(context); return false }   // (v1805) مفيش رجوع صامت: لوج + رسالة مرة واحدة
            assImgs = got; assW = capW; assH = capH; assBoxes = list
        }
        val imgs = assImgs ?: return false
        assP.alpha = (maxA * 255f).toInt().coerceIn(0, 255)
        val sx = if (capW > 0) r.width() / capW else 1f
        val sy = if (capH > 0) r.height() / capH else 1f
        var drawn = false
        for (im in imgs) {
            val bm = im.bitmap ?: continue
            try {
                if (sx == 1f && sy == 1f) { c.drawBitmap(bm, r.left + im.x, r.top + im.y, assP); drawn = true }
                else {
                    assDst.set(r.left + im.x * sx, r.top + im.y * sy, r.left + (im.x + im.w) * sx, r.top + (im.y + im.h) * sy)
                    c.drawBitmap(bm, null, assDst, assP); drawn = true
                }
            } catch (_: Throwable) {}
        }
        assP.alpha = 255
        if (animating) postInvalidateOnAnimation()   // (v1813) نكمّل الفيدينج بسلاسة
        if (!drawn) { AssSub.warnOnce(context); return false }
        return true
    }

    /** بيرسم النص جوه حدود الفيديو دايمًا: الخط بيصغر والمربع بيتزحف لحد ما المستطيل (بعد الميل) يبقى كله جوه الفيديو */
    private fun drawBox(c: Canvas, r: RectF, d: Float, b: VisBox, occupied: MutableList<RectF>, fa: Float) {
        val rad = Math.toRadians(b.angle.toDouble())
        val ca = Math.abs(Math.cos(rad)).toFloat(); val sa = Math.abs(Math.sin(rad)).toFloat()
        val margin = 4f * d; val pad = 4f * d
        val maxW = r.width() - 2 * margin; val maxH = r.height() - 2 * margin
        var bw = minOf(maxOf(b.w * r.width() * 1.25f, 70f * d), maxW * 0.95f)   // (v1544) تغطية أوسع: امتدادات الحروف الكوفية كانت بتطلع بره الصندوق
        val bhT = maxOf(b.h * r.height() * 1.15f, 14f * d)
        var ts = minOf(bhT * 0.8f, r.height() * 0.075f).coerceAtLeast(9f * d)   // (v1560) سقف الخط ٧٫٥٪ من ارتفاع الفيديو (كان ١٢٪ — الترجمة كانت بتكبر لما الموديل يدّي h كبير)
        tp.color = b.fg
        var lay: StaticLayout
        var boxH: Float; var bbW: Float; var bbH: Float
        while (true) {
            tp.textSize = ts
            lay = StaticLayout.Builder.obtain(b.translated, 0, b.translated.length, tp, bw.toInt().coerceAtLeast(1)).setAlignment(Layout.Alignment.ALIGN_CENTER).build()
            boxH = maxOf(bhT, lay.height.toFloat())
            val rw = bw + 2 * pad; val rh = boxH + 2 * pad
            bbW = rw * ca + rh * sa; bbH = rw * sa + rh * ca
            val fits = bbW <= maxW && bbH <= maxH && lay.height <= bhT * 1.25f
            if (fits || ts <= 9f * d) break
            ts *= 0.9f
        }
        // آخر حارس: لو لسه أكبر من الفيديو بعد أصغر خط، نصغّر الرسمة كلها
        val sc = minOf(1f, maxW / bbW, maxH / bbH)
        val sW = bbW * sc; val sH = bbH * sc
        val cx = (r.left + b.x * r.width()).coerceIn(r.left + margin + sW / 2, r.right - margin - sW / 2)
        var cy = (r.top + b.y * r.height()).coerceIn(r.top + margin + sH / 2, r.bottom - margin - sH / 2)
        var moved = false
        run {   // (v1544) لو الصندوق بيصطدم بصندوق اترسمله قبل كده: تحته شوية، ولو مفيش مكان فوقه
            var me = RectF(cx - sW / 2, cy - sH / 2, cx + sW / 2, cy + sH / 2)
            var guard = 0
            val rsv = reserveBottom
            while (guard++ < (if (rsv) 60 else 24) && occupied.any { RectF.intersects(it, me) }) {
                val st = if (rsv) 6f * d else 4f * d
                val down = cy + st; val up = cy - st
                if (rsv) { if (up - sH / 2 >= r.top + margin) { cy = up; moved = true } else break }   // (v1766) هجين: لفوق بس (تحت = سطر الصوتي)
                else if (down + sH / 2 <= r.bottom - margin) cy = down else if (up - sH / 2 >= r.top + margin) cy = up else break
                me = RectF(cx - sW / 2, cy - sH / 2, cx + sW / 2, cy + sH / 2)
            }
            occupied.add(me)
        }
        // ألوان: خلفية تغطي الأصلي + تباين كافي للنص
        val hasFill = b.opacity > 0
        val bg = if (hasFill) b.bg else Color.BLACK
        val alpha = if (hasFill) maxOf(b.opacity * 255 / 100, 240) else 255   // (v1544) عتم كامل: الأصلي كان بيسرب من تحت الصندوق (175/255)
        var fg = if (moved) 0xFFFFD180.toInt() else b.fg   // (v1766) هجين: سطر البصري اللي اتزاح فوق الصوتي بلون كهرماني مختلف
        if (Math.abs(lum(fg) - lum(bg)) < 0.4f) fg = if (lum(bg) > 0.5f) Color.BLACK else Color.WHITE
        tp.color = fg; bgP.color = bg; bgP.alpha = (alpha * fa).toInt().coerceIn(0, 255); tp.alpha = (255 * fa).toInt().coerceIn(0, 255)
        // لازم نعيد بناء الـ layout بعد تغيير اللون مش مطلوب (اللون بيتقري وقت draw)
        c.save(); c.translate(cx, cy); c.rotate(-b.angle); c.scale(sc, sc)
        val rect = RectF(-bw / 2 - pad, -boxH / 2 - pad, bw / 2 + pad, boxH / 2 + pad)
        c.drawRoundRect(rect, 6f * d, 6f * d, bgP)
        c.translate(-bw / 2, -lay.height / 2f); lay.draw(c)
        c.restore()
    }
}

