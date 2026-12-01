package devtests.engineisolationtest

import android.content.SharedPreferences
import com.tttt.subtitler.*

/**
 * (v1500) S9: اختبار عزل سلوكي للمحركات (بره الـAPK، زي باقي devtests). بيشغّل الكود الحقيقي (EngineRegistry · EngineCfg · EchoPlug · GemPlug)
 * على SharedPreferences مزيّفة ويتأكد إن: الهجرة بتنقل الإعدادات القديمة، إعدادات ومفاتيح وجلسات كل محرك معزولة عن التاني، وإيكو مخفي بدون dev_engines.
 * ما اتشغّلش لحد دلوقتي (مفيش kotlinc في بيئة البناء الحالية) — شغّله بنفس طريقة باقي devtests.
 */
var okN = 0; var bad = 0
fun chk(n: String, c: Boolean) { if (c) { okN++; println("PASS $n") } else { bad++; println("FAIL $n") } }

class FakePrefs : SharedPreferences {
    val m = LinkedHashMap<String, Any?>()
    override fun getAll(): MutableMap<String, *> = LinkedHashMap(m)
    override fun getString(k: String?, d: String?): String? = (m[k] as? String) ?: d
    override fun getStringSet(k: String?, d: MutableSet<String>?): MutableSet<String>? = d
    override fun getInt(k: String?, d: Int): Int = (m[k] as? Int) ?: d
    override fun getLong(k: String?, d: Long): Long = (m[k] as? Long) ?: d
    override fun getFloat(k: String?, d: Float): Float = (m[k] as? Float) ?: d
    override fun getBoolean(k: String?, d: Boolean): Boolean = (m[k] as? Boolean) ?: d
    override fun contains(k: String?): Boolean = m.containsKey(k)
    override fun registerOnSharedPreferenceChangeListener(l: SharedPreferences.OnSharedPreferenceChangeListener?) {}
    override fun unregisterOnSharedPreferenceChangeListener(l: SharedPreferences.OnSharedPreferenceChangeListener?) {}
    override fun edit(): SharedPreferences.Editor = object : SharedPreferences.Editor {
        val pend = LinkedHashMap<String, Any?>(); val rem = HashSet<String>(); var clr = false
        override fun putString(k: String?, v: String?) = apply { pend[k!!] = v }
        override fun putStringSet(k: String?, v: MutableSet<String>?) = apply { }
        override fun putInt(k: String?, v: Int) = apply { pend[k!!] = v }
        override fun putLong(k: String?, v: Long) = apply { pend[k!!] = v }
        override fun putFloat(k: String?, v: Float) = apply { pend[k!!] = v }
        override fun putBoolean(k: String?, v: Boolean) = apply { pend[k!!] = v }
        override fun remove(k: String?) = apply { rem.add(k!!) }
        override fun clear() = apply { clr = true }
        override fun commit(): Boolean { apply(); return true }
        override fun apply() { if (clr) m.clear(); rem.forEach { m.remove(it) }; m.putAll(pend) }
    }
}

fun runAll(): Int {
    okN = 0; bad = 0
    val p = FakePrefs(); Cfg.p = p
    // --- هجرة: مفاتيح قديمة ← e.gemini.* بنفس النوع، والقديم يتمسح
    p.m["fastmode"] = true; p.m["tr_bal"] = "1"; p.m["dual_listen"] = 2; p.m["tr_mode_id"] = "g_aac"; p.m["tr_engine"] = "gem"
    EngineCfg.migrate(p)
    // Cfg.init بياخد snap بعد الهجرة؛ FakePrefs مفيهاش مستمع تغيير فبنعمل نفس الخطوة بإيدنا (snap خاص)
    run { val sf = Cfg::class.java.getDeclaredField("snap"); sf.isAccessible = true; sf.set(Cfg, p.all) }
    chk("هجرة: fastmode اتنقل بنوعه", p.m["e.gemini.fastmode"] == true)
    chk("هجرة: tr_bal", p.m["e.gemini.tr_bal"] == "1")
    chk("هجرة: dual_listen", p.m["e.gemini.dual_listen"] == 2)
    chk("هجرة: tr_mode_id", p.m["e.gemini.tr_mode_id"] == "g_aac")
    chk("هجرة: القديم اتمسح", listOf("fastmode", "tr_bal", "dual_listen", "tr_mode_id", "tr_engine").none { p.m.containsKey(it) })
    chk("هجرة: tr_engine=gem بقى engine_id=gemini", p.m["engine_id"] == "gemini")
    EngineCfg.migrate(p)
    chk("هجرة: تكرارها آمن", p.m["e.gemini.dual_listen"] == 2 && p.m["engine_id"] == "gemini")

    // --- إيكو مخفي بدون dev_engines
    chk("إيكو مخفي افتراضيًا", EngineRegistry.ALL.map { it.id } == listOf("gemini") && EngineRegistry.byId("echo") == null)
    chk("اختيار إيكو وهو مخفي مابيغيّرش المحرك", EngineRegistry.select("echo").id == "gemini")
    Cfg.put("dev_engines", "1")
    chk("إيكو ظاهر مع dev_engines", EngineRegistry.ALL.map { it.id } == listOf("gemini", "echo"))

    // --- عزل الإعدادات
    val gemBefore = p.m.filterKeys { it.startsWith("e.gemini.") }.toMap()
    chk("اختيار إيكو", EngineRegistry.select("echo").id == "echo" && EngineRegistry.current().id == "echo")
    EngineRegistry.cfg().put("fastmode", "1"); EngineRegistry.cfg().put("tr_mode_id", "e_wav")
    chk("إعدادات إيكو في e.echo.* بس", p.m.containsKey("e.echo.fastmode") && p.m.containsKey("e.echo.tr_mode_id"))
    chk("إعدادات جيميناي ما اتلمستش", p.m.filterKeys { it.startsWith("e.gemini.") } == gemBefore)
    chk("مفيش مفاتيح قديمة اتكتبت", listOf("fastmode", "tr_mode_id", "tr_bal", "dual_listen").none { p.m.containsKey(it) })

    // --- عزل المفاتيح
    val gemKeys = GemPlug.keys.count()
    chk("إضافة مفتاح إيكو", EchoPlug.keys.add("echo-key-1234567890") && !EchoPlug.keys.add("echo-key-1234567890"))
    chk("مفاتيح جيميناي ما اتغيرتش", GemPlug.keys.count() == gemKeys && !GemPlug.keys.has("echo-key-1234567890"))
    chk("مفتاح إيكو متخزن في e.echo.keys بس", p.m.containsKey("e.echo.keys") && !p.m.containsKey("keys"))
    chk("إضافة مفتاح جيميناي مابتظهرش في إيكو", GemPlug.keys.add("gem-key-abcdefghij") && !EchoPlug.keys.has("gem-key-abcdefghij"))

    // --- عزل الجلسات والكوتة
    val q0 = try { Quota.used("gemini-flash-lite-latest") } catch (_: Throwable) { -1 }
    val s = EchoSession()   // createSession بياخد Conf/Host كاملين؛ الجلسة نفسها هي اللي بتتختبر هنا
    s.run(); s.stop()
    chk("جلسة إيكو ماقرتش حاجة من جيميناي (الكوتة)", (try { Quota.used("gemini-flash-lite-latest") } catch (_: Throwable) { -1 }) == q0)

    // --- (v1506) توجيه الميزات الجانبية والوضع البصري وأسماء البروتوكول القديمة (إيكو مختار)
    chk("إيكو: llm() فاضي (R6: مفيش رجوع صامت لمحرك تاني)", EngineRegistry.llm() == null && EngineRegistry.llm(audio = true) == null && EngineRegistry.llm(search = true) == null)
    chk("إيكو: رسالة noLlmMsg بتسمّي المحرك", EngineRegistry.noLlmMsg().contains(EchoPlug.nameAr))
    chk("إيكو: الاسم العام nm = اسم المحرك المختار", EngineRegistry.nm == EchoPlug.nameAr)
    chk("إيكو: مفيش وضع متوازن ولا اختيار موديل", !EchoPlug.caps.balanced && !EchoPlug.hasModelChoice && EchoPlug.modelIds().isEmpty() && EchoPlug.keyModeIndex() == 0)
    val vz = EngineRegistry.vision()
    chk("بصري: إيكو مابيقراش صور ← جيميناي مع رسالة ظاهرة", vz != null && vz.fallback && vz.llm === GemPlug.llm && !vz.note.isNullOrBlank() && vz.note!!.contains(EchoPlug.nameAr))
    // Cfg بيحدّث snap من مستمع تغيير الإعدادات؛ FakePrefs مفيهاش مستمع فبنعمل نفس التحديث بإيدنا قبل ما نقرا مفاتيح جيميناي المضافة فوق
    run { val sf = Cfg::class.java.getDeclaredField("snap"); sf.isAccessible = true; sf.set(Cfg, p.all) }
    // R7: وسم [id] على لوج المحرك، من غير تكرار
    val got = ArrayList<String>()
    val th = EngineRegistry.tag(object : Host { override fun log(s: String) { got.add(s) }; override fun status(s: String) {}; override fun changed() {}; override fun position() = 0.0; override fun playerDuration() = 0.0 })
    th.log("x"); th.log("[echo] y"); TaggedHost(th, "gemini").log("z")
    chk("R7: لوج المحرك بيبدأ بـ [id] من غير تكرار", got[0] == "[echo] x" && got[1] == "[echo] y" && got[2] == "[echo] [gemini] z")
    chk("R7: الوسم حسب المحرك المختار (جيميناي)", run { val g2 = ArrayList<String>(); TaggedHost(object : Host { override fun log(s: String) { g2.add(s) }; override fun status(s: String) {}; override fun changed() {}; override fun position() = 0.0; override fun playerDuration() = 0.0 }, GemPlug.id).log("a"); g2[0] == "[gemini] a" })
    chk("إيكو: مفيش حالة ضغط مشتركة من جيميناي", !EchoPlug.overloaded())
    var told = ""
    class BadLlm : EngineLlm { override fun keys(wide: Boolean) = listOf("k"); override fun call(key: String, r: LlmReq): LlmRes = throw LlmErr(503, "down") }
    try { EngineRegistry.visionCall(EngineRegistry.Vision(BadLlm(), null, false), "k", LlmReq("x", image = ByteArray(1)), { told = it }) } catch (_: Throwable) {}
    chk("بصري: فشل المحرك المختار بيبلّغ برسالة قبل تجربة جيميناي", told.contains("503") && told.contains(GemPlug.nameAr))
    chk("أسماء البروتوكول القديمة: tr", listOf("gem", "fgem", "free", "tr").all { EngineRegistry.normMk(it) == "tr" })
    chk("أسماء البروتوكول القديمة: tx", listOf("txg", "tx").all { EngineRegistry.normMk(it) == "tx" })
    chk("أسماء البروتوكول القديمة: غير معروف يفضل زي ما هو", EngineRegistry.normMk("zzz") == "zzz")

    // --- رجوع لجيميناي: إعداداته زي ما كانت
    EngineRegistry.select("gemini")
    chk("جيميناي: llm() موجود والبصري من غير fallback", EngineRegistry.llm() != null && EngineRegistry.vision()?.let { !it.fallback && it.note == null } == true)
    chk("جيميناي: اختيار موديل ووضع متوازن عبر المحرك نفسه", GemPlug.hasModelChoice && GemPlug.modelIds().isNotEmpty() && GemPlug.applyKeyMode(1).isNotEmpty() && GemPlug.keyModeIndex() in 1..4)
    chk("رجوع لجيميناي: إعداداته كما هي", EngineRegistry.cfg().int("dual_listen", 1) == 2 && EngineRegistry.cfg().str("tr_mode_id", "") == "g_aac")
    // (v1515) R5: سياق المحاولة لكل جلسة — تعلّم جلسة (سقف توكنز/تفكير/تعطيل موديل) مايأثرش في جلسة تانية
    run {
        val s1 = GemTuning(); val s2 = GemTuning()
        s1.tokenCap["m1"] = 8192; s1.thinkVar["m1"] = 2
        Models.markDead(s1.deadModels, "gemini-flash-latest")
        chk("R5: تعلّم سقف التوكنز في جلسة مايظهرش في جلسة تانية", s1.tokenCap["m1"] == 8192 && s2.tokenCap.isEmpty())
        chk("R5: تعلّم التفكير في جلسة مايظهرش في جلسة تانية", s1.thinkVar["m1"] == 2 && s2.thinkVar.isEmpty())
        chk("R5: تعطيل موديل في جلسة مايظهرش في جلسة تانية", s1.deadModels.contains("gemini-flash-latest") && s2.deadModels.isEmpty())
        chk("R5: تعطيل موديل بيغيّر البديل جوه نفس الجلسة بس", Models.alt("m0", "", s1.deadModels) == "gemini-2.5-flash" && Models.alt("m0", "", s2.deadModels) == "gemini-flash-latest")
        chk("R5: Api مفيهوش سياق محاولة عام (thinkVar/tokenCap/gemSeq)", Api::class.java.declaredFields.none { it.name == "thinkVar" || it.name == "tokenCap" || it.name == "gemSeq" })
        chk("R5: Models مفيهاش قايمة تعطيل عامة", Models::class.java.declaredFields.none { it.name == "dead" })
        chk("R5: الضغط وترقيم الطلبات سياق محرك مملوك لجيميناي", GemPlug::class.java.declaredFields.any { it.name == "overload" } && GemPlug::class.java.declaredFields.any { it.name == "reqSeq" })
    }
    println("PASS=$okN FAIL=$bad")
    return bad
}

fun main() { if (runAll() > 0) System.exit(1) }
