package com.tttt.subtitler

import android.app.Activity
import android.view.View

/**
 * (v1491) عقد المحرك: كل محرك (جيميناي وأي محرك يتركّب بعده) بيطبّق EnginePlug، والمشغّل بيكلّم EngineRegistry بس ومابيعرفش اسم أي محرك.
 * القواعد: R1 كل محرك ليه ملفاته (Eng<ID>*.kt) ومفاتيحه · R2 المشغّل أعمى · R3 مفاتيح الإعدادات الخاصة بالمحرك بمساحة أسماء · R6 مفيش بديل صامت. ما اتجرّبش على جهاز.
 */
class EngineCaps(
    val dialect: Boolean = false,      // بيدعم لهجة محددة
    val tone: Boolean = false,         // بيدعم أسلوب/نبرة
    val visual: Boolean = false,       // بيترجم من الصورة (الوضع البصري)
    val translates: Boolean = true,    // بيترجم
    val transcribeOnly: Boolean = false, // تفريغ بس
    val balanced: Boolean = false,     // وضع متوازن
    val fileTranslate: Boolean = false, // ترجمة ملف ترجمة (نص)
    val audioIn: Boolean = false,      // بياخد صوت
    val imageIn: Boolean = false,      // بياخد صورة
    val search: Boolean = false,       // بحث على النت
    val json: Boolean = false,         // رد JSON
    val audioTools: Boolean = false,   // (v1691) بيستخدم أدوات الصوت المحلية من المركز (تنقية) قبل الإرسال
    val onDevice: Boolean = false,     // (v1694) تفريغ على الجهاز — أدوات VAD/المتكلمين/فلتر الهلوسة بتنطبق عليه (بدل ذكر الأسماء في ToolBox)
    val cloudAsr: Boolean = false,     // (v1694) تفريغ سحابي من غير ترقيم — الترقيم من المركز ينطبق عليه
    val usesRouter: Boolean = false    // (v1763) بيترجم عبر TrRouter: ليه صف «مترجم التفريغ» الخاص بيه في إعداداته
)

/** (v1498) إعداد اختيار من قايمة (شرائح) بيعلنه المحرك والشاشات بتبنيه تلقائي. القيمة = رقم الخيار في e.<id>.<key> */
class EngineChoice(val key: String, val title: String, val hint: String, val note: String, val default: Int, val labels: List<String>, val shortLabels: List<String>, val said: List<String>, val needsTranslate: Boolean = false)   // needsTranslate (v1694 — بطلب علي): اختيار بيخص الترجمة — بيتخبّى في وضع «تفريغ بس» ويظهر في «تفريغ + ترجمة» (عام لأي محرك)

/** (v1518) إعداد مفتاح/قفل (☑/☐) بيعلنه المحرك وبيترسم في شيت الترجمة جنب «تفريغ بس» من غير ما المشغّل يعرف دلالته (R2) */
class EngineToggle(val key: String, val title: String, val hint: String)
/** (v1518) إعداد نصي بيعلنه المحرك (زي لغة الهاردسب) — المشغّل بيعرض القيمة ويفتح خانة إدخال بس */
class EngineText(val key: String, val title: String, val hint: String, val placeholder: String)

/** بريست سرعة: اسم الأكشن (جزء من بروتوكول الموبايل/التلفزيون) ← قيم الإعدادات اللي بيضبطها */
class SpeedPreset(val action: String, val values: Map<String, String>)

/** (v1493) مفاتيح المحرك: التخزين جوه المحرك، والمشغّل بيسأل بس (R4/R5) */
interface EngineKeys {
    fun all(): List<String>                // كل المفاتيح بالترتيب
    fun count(): Int = all().size
    fun has(k: String): Boolean = k in all()
    fun add(k: String): Boolean            // false لو موجود قبل كده
    fun summary(): String                  // سطر وصف توزيع المفاتيح للمعالج
    /** (v1504) توزيع الأدوار (ترجمة، تنقيح، احتياطي) بنفس ترتيب المفاتيح. الافتراضي: كلها ترجمة */
    fun roles(): Triple<List<String>, List<String>, List<String>> = Triple(all(), emptyList(), emptyList())
}

class ModelRow(val id: String, val display: String)

/** (v1506) تشغيلة الوضع المتوازن للمحرك (كل مفتاح باتش): المشغّل بيتحكم فيها من غير ما يعرف مين نفّذها (R2) */
interface BalancedRun {
    val running: Boolean
    var paused: Boolean
    var transOnly: Boolean
    val total: Int
    val pct: Int
    var onState: (() -> Unit)?
    var oneKey: Boolean
    fun inflightSegs(): List<DoubleArray>
    fun batchRows(cur: Int, ahead: Int = 8): List<Pair<String, Boolean>>
    fun keyDots(): String
    fun start()
    fun stop()
    fun awaitDone(ms: Long)
    fun applyConf(c: Conf) {}   // (v1715 — مراجع علي ١.٣) رجوع من الإعدادات: مفاتيح/موديل/لغة جديدة للمتوازن الشغّال
    fun applyDialect(d: String) {}   // (v1712 — #27) تغيير اللهجة أثناء التشغيل (الافتراضي: مفيش)
}

/** مدخلات جلسة ترجمة لفيديو واحد (المشغّل بيبنيها والمحرك بيحوّلها لجلسته) */
class EngineSessionArgs(val conf: Conf, val openSource: () -> AudioSource, val store: Store?, val host: Host, val readAsset: (String) -> String)   // (v1517) R1: قارئ assets بس — كل محرك بيبني برومبتاته بنفسه

/** (v1503) طلب نص/صوت واحد للميزات الجانبية (تعرّف أغاني، كلمات، محاذاة، كابشن حي…). light = موديل خفيف للمهام القصيرة · timeoutMs = مهلة القراءة */
/** (v1518 — طلب علي/مراجعة الرئيسي) مقبض إلغاء مملوك لمالك طلبات/جلسة واحدة: cancel() بيقطع اتصالات المالك ده بس —
 *  مش طلبات جلسة تانية ولا خط الصوت. بيتلقط عند بدء الجلسة (مش سؤال current وقت الـstop) وبيتمرر في LlmReq.owner */
class CallOwner {
    private val live = java.util.concurrent.ConcurrentHashMap.newKeySet<java.net.HttpURLConnection>()
    @Volatile private var dead = false
    fun track(c: java.net.HttpURLConnection) { if (dead) try { c.disconnect() } catch (_: Throwable) {} else live.add(c) }   // اتتتبّع بعد الإلغاء = بيتقطع فورًا
    fun untrack(c: java.net.HttpURLConnection) { live.remove(c) }
    fun cancel() { dead = true; for (c in live) try { c.disconnect() } catch (_: Throwable) {}; live.clear() }
}

class LlmReq(val prompt: String, val audio: ByteArray? = null, val maxTokens: Int = 1024, val temp: Double = 0.0,
             val json: Boolean = false, val search: Boolean = false, val light: Boolean = false, val timeoutMs: Int? = null,
             /** طلب صورة (الوضع البصري): jpeg + تعليمات نظام + موديل بعينه (null = موديل المحرك) */
             val image: ByteArray? = null, val system: String? = null, val model: String? = null,
             /** مالك الطلب: إلغاؤه بيقطع اتصال الطلب ده فورًا (null = من غير إلغاء) */
             val owner: CallOwner? = null)
class LlmRes(val text: String)
/** خطأ طلب عام (code = كود HTTP لو فيه، 401 = مفيش مفتاح، 0 = غير معروف) */
class LlmErr(val code: Int, msg: String) : Exception(msg)

/** (v1503) مكالمة LLM للميزات الجانبية: كل محرك بيطبّقها بمفاتيحه وموديلاته (R1/R4)، وبترمي LlmErr بس */
interface EngineLlm {
    /** مفاتيح المحرك لمكالمات الميزات الجانبية. wide = مع مفاتيح الصور/الإضافية لو المحرك عنده */
    fun keys(wide: Boolean = false): List<String>
    /** مفاتيح مخصوصة لطلبات الصور (الوضع البصري المستمر بيستخدمها لوحدها عشان ما يزاحمش الترجمة) */
    fun visionKeys(): List<String> = emptyList()
    /** (v1767) فيديو جديد أو مسح النتايج: المحرك يصفّر أي حالة جلسة اتثبتت من الفيديو اللي قبله */
    fun newVideo() {}
    fun call(key: String, r: LlmReq): LlmRes
}

/** (v1505) قسم الإعدادات الخاص بالمحرك في شاشة إعدادات الموبايل (المفاتيح والموديل): كل محرك يبنيه من عنده */
interface EngineSettingsUi {
    val modelSection: View                 // قسم «الموديل والسرعة»
    val keyTabViews: List<View>            // محتوى تبويب المفاتيح
    fun save(e: android.content.SharedPreferences.Editor)
    fun refresh()                          // تحديث الشيبس بعد الحفظ
    fun reload()                           // إعادة تحميل الخانات من Cfg (مفاتيح وصلت من بره)
}

/** (v1504) سطر كوتة لموديل: المستخدم · الحد لكل مفتاح */
class QuotaRow(val model: String, val used: Int, val perKey: Int)

interface EnginePlug {
    /** (v1739 — بطلب علي) متاح على التلفزيون/الريموت؟ أي محرك أونلاين (جيميناي، جروك…) — المحركات اللي بتنزّل موديل على الجهاز لأ. القاعدة في TrPure.tvAllowed */
    val tvOk: Boolean get() = TrPure.tvAllowed(caps.onDevice)
    /** (v1518) إعدادات ☑/☐ المعلنة من المحرك (بتترسم جنب «تفريغ بس» في شيت الترجمة) */
    val toggles: List<EngineToggle> get() = emptyList()
    /** (v2238) خانات بتظهر في كارت الصوت حتى لو المحرك له اختيارات قراءة من الصورة */
    val audioToggles: List<EngineToggle> get() = emptyList()
    /** (v2239) المحرك بيعرف يعمل «دبلجة دقيقة» (ترجمة بمراجعة) */
    val accurateDub: Boolean get() = false
    /** (v1518) إعدادات نصية معلنة من المحرك */
    val textSettings: List<EngineText> get() = emptyList()
    fun toggleOn(key: String): Boolean = false
    fun setToggle(key: String, on: Boolean) {}
    fun textVal(key: String): String = ""
    fun setText(key: String, v: String) {}
    /** (v1506) اختيار موديل من قايمة المحرك: listModels بتتنده على خيط خلفي وبترمي خطأ لو فشلت. محرك من غير اختيار موديل: hasModelChoice=false والشاشات تخبّي المجموعة */
    val hasModelChoice: Boolean get() = false
    /** أسماء الموديلات المعروفة للمحرك (شرائح التخصيص) */
    fun modelIds(): List<String> = emptyList()
    fun listModels(key: String): List<ModelRow> = emptyList()
    fun currentModel(): String = ""
    fun setModel(id: String) {}
    /** سطر كوتة الموديل للعدادات (فاضي = مفيش) */
    fun quotaText(model: String): String = ""
    /** وضع توزيع المفاتيح: يتطبّق ويرجّع اسمه للّوج · رقمه الحالي للّافتات (محرك من غير أوضاع: فاضي/0) */
    fun applyKeyMode(n: Int): String = ""
    fun keyModeIndex(): Int = 0
    /** (v1506) تشغيلة المتوازن (null = المحرك ماعندوش وضع متوازن) */
    fun balancedRun(conf: Conf, openSource: () -> AudioSource, eng: EngineBackend, host: Host, dialect: String): BalancedRun? = null
    /** (v1505) نوافذ المفاتيح: دليل جلب مفتاح · استعادة هادية أول فتح · نافذة طلب مفتاح · مفتاح كافي للتشغيل؟ */
    fun keyGuide(act: Activity, onKey: (String) -> Unit) {}
    fun ensureKeysSoft(act: Activity, onDone: () -> Unit) { onDone() }
    fun ensureKeys(act: Activity, onDone: () -> Unit) { onDone() }
    fun needKey(act: Activity, onSaved: () -> Unit): Boolean = false
    /** (v1548) بدء ترجمة والموديل المحلي مش منزّل: سؤال واضح بيفتح مركز الموديلات. true = الموديل ناقص والسؤال اتعرض */
    fun needModel(act: Activity): Boolean = false
    /** (v1555) فحص نقي من غير واجهة: الموديل المحلي المطلوب مش منزّل؟ (محركات الجهاز بس — السحابية false دايمًا) — لبوابة البدء الموحدة واختبارات العقود */
    fun modelMissing(): Boolean = false
    /** (v1566) موديلات المحرك المحلي للاختيار من شيت المشغّل: (الليبل، منزّل؟) — فاضية = المحرك مالوش موديل محلي. الاختيار بيتكتب بـ setChoice("model", i) */
    fun localModelItems(): List<Pair<String, Boolean>> = emptyList()
    /** المحرك تحت ضغط/تحميل زيادة دلوقتي (المشغّل بيعرض تنبيه توقف) */
    fun overloaded(): Boolean = false
    fun keysReady(): Boolean = keys.count() > 0
    /** (v1505) قسم المفاتيح والموديل في إعدادات الموبايل (null = المحرك مالوش قسم) */
    fun settingsSection(act: Activity, ui: Ui, th: Theme): EngineSettingsUi? = null
    /** (v1504) اسم الموديل الشغّال (فاضي = المحرك مالوش موديل) والموديل الافتراضي للبريستس */
    fun modelName(): String = ""
    val modelDefault: String get() = ""
    /** صفوف الكوتة للإحصائيات (extra = موديلات اتستخدمت في الإحصائيات). فاضي = المحرك مالوش كوتة */
    fun quotaRows(extra: Collection<String>): List<QuotaRow> = emptyList()
    /** عنوان السيرفر لفحص الاتصال (فاضي = المحرك مالوش نت) */
    val netHost: String get() = ""
    /** اسم المحرك زي ما بيظهر في كارت الفيديو */
    fun engineLabel(c: Conf): String = nameAr
    /** وضع توزيع المفاتيح الافتراضي في Conf */
    val defaultKeyMode: Int get() = 0
    /** مكالمات الميزات الجانبية (null = المحرك مالوش دعم نصي → الميزة بتقول كده بدل ما تروح لمحرك تاني، R6) */
    val llm: EngineLlm? get() = null
    /** (v2173) مفاتيح صوت الدبلجة السحابي — المحرك اللي بيقدّم الصوت بس هو اللي بيرجّعها */
    fun dubSpeechKeys(): List<String> = emptyList()
    /** (v1519) W2: كتالوج برومبتات المحرك لشاشة البرومبتات (فاضي = المحرك مالوش برومبتات قابلة للتعديل) */
    fun promptLangs(): List<String> = emptyList()
    fun promptStyles(): List<String> = emptyList()
    fun promptTemplates(readAsset: (String) -> String, lang: String, style: String): List<PEntry> = emptyList()
    fun promptGroups(readAsset: (String) -> String): List<PGroup> = emptyList()
    /** جلسة ترجمة جديدة لفيديو (S5): المحرك بيملك تنفيذها بالكامل */
    fun createSession(a: EngineSessionArgs): EngineBackend
    /** بيتنادى مرة مع بدء الإعدادات (Cfg.p جاهز): ربط حالة المحرك وهجراته الخاصة */
    fun attach() {}
    /** إعدادات الاختيار الخاصة بالمحرك (بتظهر في ⚙ إعدادات الترجمة على المشغّل والموبايل) */
    val choices: List<EngineChoice> get() = emptyList()
    /** سطر وصف الموديل في الإعدادات (فاضي = مفيش) */
    fun modelNote(): String = ""
    val keys: EngineKeys
    /** (v1517) R4: حقول مزامنة/خزنة المفاتيح المملوكة للمحرك: اسم السلك الثابت (توافق النسخ القديمة والتلفزيون) ← مفتاح الإعداد الفعلي e.<id>.* */
    val syncKeyFields: Map<String, String> get() = emptyMap()
    val id: String               // المعرّف الداخلي
    val nameAr: String           // الاسم المعروض
    val icon: String             // الأيقونة
    /** (v1532) المحرك محتاج مفتاح؟ (false = شغّال على الجهاز من غير مفاتيح) */
    val needsKey: Boolean get() = true
    /** (v1561) اختيارات القراءة من الصورة لو المحرك بيدعم البصري (عناوينها بالترتيب) — فاضي = المحرك مالوش بصري (صوتي بس دايمًا) */
    val visualScopes: List<String> get() = emptyList()
    /** (v1561) الاختيار الحالي (index في visualScopes) */
    fun visualScope(): Int = 0
    /** (v1775 — بطلب علي) اسم المحرك على زرار تاب البصري (الافتراضي = nameAr) */
    val visualLabel: String get() = nameAr
    /** (v1775 — بطلب علي) طرق القراءة البصرية للمحرك (فاضي = طريقة واحدة): 0 = الكلاسيكي · 1 = الشبكات الجديدة */
    val visualModes: List<String> get() = emptyList()
    fun visualMode(): Int = 0
    fun setVisualMode(i: Int) {}
    fun setVisualScope(i: Int) {}
    // ===== (v1780 — قرار علي) مسار بصري مستقل: مفاتيح منفصلة + موديل منفصل لكل محرك بيدعمها. الافتراضي: مفيش مسار بصري بمفاتيح (المحركات الأوفلاين مش محتاجة مفاتيح) =====
    /** مفاتيح المسار البصري (قايمة منفصلة عن مفاتيح الصوتي) */
    fun vkeys(): List<String> = emptyList()
    /** false = المسار البصري محتاج مفتاح ومفيش — بوابة البدء بتعرض خانة الإضافة */
    fun vkeysReady(): Boolean = true
    fun vkeysSummary(): String = ""
    /** مكان مفتاح: 0 مش موجود · 1 في مفاتيح الصوتي · 2 في مفاتيح البصري (لسؤال «المفتاح محطوط في الوضع التاني») */
    fun keyLane(k: String): Int = 0
    /** نقل مفتاح بين المسارين (من سؤال التكرار: «يتمسح من هناك؟» نعم) */
    fun moveKey(k: String, toVisual: Boolean): Boolean = false
    /** موديل المسار البصري المنفصل (فاضي = نفس موديل الصوتي) */
    fun visualModel(): String = ""
    fun setVisualModel(id: String) {}
    /** خانة إضافة مفتاح للمسار البصري: true = اتعرضت والمتصل يوقف (زي needKey) */
    fun needVKey(act: Activity, onSaved: () -> Unit): Boolean = false
    /** إضافة مفتاح للمسار البصري (بيفتح الخانة دايمًا، حتى لو فيه مفاتيح) */
    fun addVKey(act: Activity, onSaved: () -> Unit) {}
    /** (v1561) خانة نصية تظهر في الإعدادات حسب المصدر الشغّال؛ الافتراضي: ظاهرة دايمًا */
    fun textVisible(key: String): Boolean = true
    /** (v1532) لون زرار «ترجم» الخاص بالمحرك */
    val color: Int get() = 0xFFE53935.toInt()
    val modeWav: String          // معرّف وضع WAV
    val modeAac: String          // معرّف وضع AAC
    val modeTxOnly: String       // معرّف وضع «تفريغ بس»
    val caps: EngineCaps
    val speedPresets: List<SpeedPreset>
    /** تلميح خانة إدخال المفتاح (الإعداد الأول) */
    val keyHint: String get() = "مفتاح " + nameAr
    val keysTitle: String get() = "مفاتيح " + nameAr          // عنوان قسم المفاتيح في الإعدادات
    val keysHintTr: String get() = ""                          // شرح توزيع المفاتيح في وضع الترجمة (اختياري)

    fun modeId(wav: Boolean): String = if (wav) modeWav else modeAac
    fun isOwnMode(id: String): Boolean = id == modeWav || id == modeAac
    fun audioModeName(id: String): String = if (id == modeWav) "WAV" else "AAC"
    fun label(): String = icon + " " + nameAr
    /** (v2069) يظهر في اختيار المحرك؟ (الافتراضي دايمًا — محرك اليوتيوب بيظهر لما فيديو يوتيوب يكون مفتوح بس) */
    fun pickable(): Boolean = true
}

/** (R7) مضيف الجلسة بيوسم كل سطر لوج بـ [id] المحرك المختار (من غير تكرار لو الوسم موجود) */
class TaggedHost(private val inner: Host, private val id: String) : Host {
    override fun log(s: String) { inner.log(if (s.startsWith("[$id]")) s else "[$id] $s") }
    override fun status(s: String) = inner.status(s)
    override fun changed() = inner.changed()
    override fun position(): Double = inner.position()
    override fun playerDuration(): Double = inner.playerDuration()
    override fun notice(s: String) = inner.notice(s)
}

/** (R2) أنواع عقد الجلسة: عامة، مش جزء من كلاس محرك بعينه */
class BatchInfo(val idx: Int, val start: Double, val end: Double, val mark: String, val count: Int = 0)
class TrVersion(val name: String, val subs: List<Sub>, val dialect: String = "")
class SavedPeek(val subs: Int, val coveredSec: Double, val lastEnd: Double)

/** مضيف الجلسة: المحرك بيبلّغ المشغّل بالسجل والحالة والتغيير */
interface Host {
    fun log(s: String)
    fun status(s: String)
    /** القائمة اتغيرت (الواجهة تحدّث الترجمة المعروضة) */
    fun changed()
    /** مكان التشغيل الحالي بالثواني */
    fun position(): Double
    /** مدة الفيديو من المشغّل (0 لو لسه مش معروفة) */
    fun playerDuration(): Double
    /** إشعار صغير للمستخدم (فشل/نجاح باتش) — الافتراضي مفيش */
    fun notice(s: String) {}
}
