package com.tttt.subtitler

/**
 * (v1556 — بطلب علي) محركين جداد مستقلين في قايمة المحركات (بين جيميناي وجروك):
 *  👁 «جيميناي الوضع البصري» = بصري بس (من غير صوت) · 🎙+👁 «جيميناي الوضع الهجين» = صوت + بصري مع بعض.
 * ميكانيزم القراءة من الصورة هو نفسه المنقول من ملف الـHTML (شبكة فريمات + مطابقة زمنية + تخطّي «لا تغيير/لا نص»)، ومفاتيح وموديل جيميناي نفسها — من غير تكرار.
 * اللي بيميّزهم: (١) المصدر مثبّت من المحرك (forcedSource) (٢) «نطاق القراءة من الصورة» اختيار جوه المحرك:
 *     0 🌐 كل النصوص (هاردسب + لافتات) · 1 🔥 هاردسب بس · 2 🪧 نصوص من غير هاردسب
 *   وبيحل محل وضعي «هاردسب بس» و«صوت + هاردسب» اللي كانوا جوه شاشة المصدر العامة (v1550) (٣) خانة نصية «لغة الهاردسب» زي الـHTML.
 * ما اتجرّبش على جهاز.
 */
abstract class GemVariantPlug(
    override val id: String,
    override val nameAr: String,
    override val icon: String,
    override val modeWav: String,
    override val modeAac: String,
    override val modeTxOnly: String,
    override val caps: EngineCaps,
    override val color: Int,
    override val forcedSource: String?,
    private val withAudio: Boolean,
    private val defScope: Int
) : EnginePlug by GemPlug {
    override val scopeKey: String get() = "vscope"
    override val speedPresets: List<SpeedPreset> = emptyList()
    override val syncKeyFields: Map<String, String> = emptyMap()   // المفاتيح بتتزامن بأسماء جيميناي — مفيش حقول مزامنة تانية
    override val toggles: List<EngineToggle> = emptyList()         // خانة الهاردسب القديمة اتحلّ محلها نطاق القراءة
    override val choices: List<EngineChoice> = (if (withAudio) GemPlug.choices else emptyList()) + EngineChoice(
        "vscope", "👁 اللي يتقرا من الصورة", "إيه اللي يتقرا من الصورة ويتترجم",
        "🔥 الهاردسب = الترجمة المحروقة أسفل أو أعلى الفيديو · 🌐 كل النصوص = الهاردسب + اللافتات والعناوين والكتابات · 🪧 من غير هاردسب = اللافتات والكتابات بس",
        defScope,
        listOf("🌐 كل النصوص (هاردسب + لافتات)", "🔥 هاردسب بس", "🪧 نصوص من غير هاردسب"),
        listOf("🌐 الكل", "🔥 هاردسب", "🪧 من غير هاردسب"),
        listOf("👁 القراءة: كل النصوص (هاردسب + لافتات)", "👁 القراءة: هاردسب بس", "👁 القراءة: نصوص من غير هاردسب"))
    override val textSettings: List<EngineText> = listOf(
        EngineText("hlang", "🔤 لغة الهاردسب", "لغة الترجمة المحروقة في الفيديو (مثلًا: إنجليزي). سيبها فاضية للكشف التلقائي من أول سطر ظاهر", "تلقائي"))
    private fun ecfg(): EngineCfg = EngineCfg(id)
    override fun textVal(key: String): String = if (key == "hlang") ecfg().str("hlang", "") else ""
    override fun setText(key: String, v: String) { if (key == "hlang") ecfg().put("hlang", v.trim()) }
    override fun toggleOn(key: String): Boolean = false
    override fun setToggle(key: String, on: Boolean) {}
    /** قسم المفاتيح والموديل بتاع جيميناي نفسه بيتعرض في الإعدادات (المفاتيح مشتركة) — مفيش نسخة تانية منه هنا */
    override fun settingsSection(act: android.app.Activity, ui: Ui, th: Theme): EngineSettingsUi? = null
    override fun balancedRun(conf: Conf, openSource: () -> AudioSource, eng: EngineBackend, host: Host, dialect: String): BalancedRun? = null
    override fun modeId(wav: Boolean): String = if (wav) modeWav else modeAac
    override fun isOwnMode(id: String): Boolean = id == modeWav || id == modeAac
    override fun audioModeName(id: String): String = if (id == modeWav) "WAV" else "AAC"
    override fun label(): String = icon + " " + nameAr
    override fun engineLabel(c: Conf): String = icon + " " + nameAr + " · " + GemPlug.modelName().removePrefix("gemini-").removeSuffix("-latest")
    /** هجرة مرة واحدة: وضع «هاردسب بس» القديم ← جيميناي الوضع البصري بنطاق هاردسب · «صوت + هاردسب» ← جيميناي الوضع الهجين بنطاق هاردسب */
    override fun attach() {
        try {
            if (Cfg.bool("mig_gemvar_v1556", false)) return
            Cfg.put("mig_gemvar_v1556", "1")
            when (Cfg.str("tr_src", "")) {
                SourceMode.HARDSUB -> { EngineCfg("gemvis").put("vscope", "1"); Cfg.put(EngineRegistry.KEY, "gemvis") }
                SourceMode.HARDHYBRID -> { EngineCfg("gemhyb").put("vscope", "1"); Cfg.put(EngineRegistry.KEY, "gemhyb") }
                else -> {}
            }
        } catch (t: Throwable) { LogStore.err("GemVariant:attach", t) }
    }
}

/** 👁 جيميناي الوضع البصري — بصري بس، من غير صوت */
object GemVisPlug : GemVariantPlug("gemvis", "جيميناي الوضع البصري", "👁", "gv_wav", "gv_aac", "gv_only",
    EngineCaps(dialect = true, tone = true, visual = true, translates = true, imageIn = true, json = true),
    0xFF5C6BC0.toInt(), SourceMode.VISUAL, false, 0)

/** 🎙+👁 جيميناي الوضع الهجين — الصوت والبصري مع بعض (هاردسب + صوت، أو نصوص من غير هاردسب + صوت) */
object GemHybPlug : GemVariantPlug("gemhyb", "جيميناي الوضع الهجين", "🎙", "gh_wav", "gh_aac", "gh_only",
    EngineCaps(dialect = true, tone = true, visual = true, translates = true, audioIn = true, imageIn = true, json = true),
    0xFF8E63CE.toInt(), SourceMode.HYBRID, true, 1)
