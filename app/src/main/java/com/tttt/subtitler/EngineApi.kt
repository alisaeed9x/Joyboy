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

/** بريست سرعة: اسم الأكشن (جزء من بروتوكول الموبايل/التلفزيون) ← قيم الإعدادات اللي بيضبطها */
class SpeedPreset(val action: String, val values: Map<String, String>)

interface EnginePlug {
    val id: String               // المعرّف الداخلي
    val nameAr: String           // الاسم المعروض
    val icon: String             // الأيقونة
    val cfgEngineTag: String     // القيمة اللي المحرك بيكتبها في tr_engine (لحد ما تنتقل لمساحة أسماءه)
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
