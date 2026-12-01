package com.tttt.subtitler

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
    val json: Boolean = false          // رد JSON
)

/** (v1498) إعداد اختيار من قايمة (شرائح) بيعلنه المحرك والشاشات بتبنيه تلقائي. القيمة = رقم الخيار في e.<id>.<key> */
class EngineChoice(val key: String, val title: String, val hint: String, val note: String, val default: Int, val labels: List<String>, val shortLabels: List<String>, val said: List<String>)

/** بريست سرعة: اسم الأكشن (جزء من بروتوكول الموبايل/التلفزيون) ← قيم الإعدادات اللي بيضبطها */
class SpeedPreset(val action: String, val values: Map<String, String>)

/** (v1493) مفاتيح المحرك: التخزين جوه المحرك، والمشغّل بيسأل بس (R4/R5) */
interface EngineKeys {
    fun all(): List<String>                // كل المفاتيح بالترتيب
    fun count(): Int = all().size
    fun has(k: String): Boolean = k in all()
    fun add(k: String): Boolean            // false لو موجود قبل كده
    fun summary(): String                  // سطر وصف توزيع المفاتيح للمعالج
}

/** مدخلات جلسة ترجمة لفيديو واحد (المشغّل بيبنيها والمحرك بيحوّلها لجلسته) */
class EngineSessionArgs(val conf: Conf, val openSource: () -> AudioSource, val store: Store?, val host: Host, val pb: PromptBuilder)

interface EnginePlug {
    /** جلسة ترجمة جديدة لفيديو (S5): المحرك بيملك تنفيذها بالكامل */
    fun createSession(a: EngineSessionArgs): EngineBackend
    /** بيتنادى مرة مع بدء الإعدادات (Cfg.p جاهز): ربط حالة المحرك وهجراته الخاصة */
    fun attach() {}
    /** إعدادات الاختيار الخاصة بالمحرك (بتظهر في ⚙ إعدادات الترجمة على المشغّل والموبايل) */
    val choices: List<EngineChoice> get() = emptyList()
    /** سطر وصف الموديل في الإعدادات (فاضي = مفيش) */
    fun modelNote(): String = ""
    val keys: EngineKeys
    val id: String               // المعرّف الداخلي
    val nameAr: String           // الاسم المعروض
    val icon: String             // الأيقونة
    val modeWav: String          // معرّف وضع WAV
    val modeAac: String          // معرّف وضع AAC
    val modeTxOnly: String       // معرّف وضع «تفريغ بس»
    val caps: EngineCaps
    val speedPresets: List<SpeedPreset>
    val keysTitle: String get() = "مفاتيح " + nameAr          // عنوان قسم المفاتيح في الإعدادات
    val keysHintTr: String get() = ""                          // شرح توزيع المفاتيح في وضع الترجمة (اختياري)

    fun modeId(wav: Boolean): String = if (wav) modeWav else modeAac
    fun isOwnMode(id: String): Boolean = id == modeWav || id == modeAac
    fun audioModeName(id: String): String = if (id == modeWav) "WAV" else "AAC"
    fun label(): String = icon + " " + nameAr
}
