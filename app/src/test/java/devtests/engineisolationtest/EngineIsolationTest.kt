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
    chk("v1532: كل محرك ليه مفاتيحه الخاصة بمساحة اسمه (e.<id>.keys) ومفيش تقاطع", listOf("gemini", "groq", "frametext", "paddle").map { "e.$it.keys" }.toSet().size == 3)
    chk("v1532: ويسبر مخفي لو المكتبة الأصلية مش محمّلة (JVM)", EngineRegistry.byId("whisper") == null)
    chk("v1532: جروق مش محتاج جيميناي والمحركات اللي من غير مفاتيح معلّمة", GroqPlug.needsKey && !FrameTextPlug.needsKey)
    chk("إيكو مخفي افتراضيًا", EngineRegistry.ALL.map { it.id } == listOf("gemini", "groq", "frametext", "paddle") && EngineRegistry.byId("echo") == null)
    chk("اختيار إيكو وهو مخفي مابيغيّرش المحرك", EngineRegistry.select("echo").id == "gemini")
    Cfg.put("dev_engines", "1")
    chk("إيكو ظاهر مع dev_engines", EngineRegistry.ALL.map { it.id } == listOf("gemini", "groq", "frametext", "paddle", "echo"))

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
    chk("بصري (W3): إيكو مابيقراش صور ← مفيش محرك بصري خالص (ممنوع الرجوع الصامت)", EngineRegistry.vision() == null)
    Cfg.put("visual_engine_id", "gemini")
    chk("بصري (W3): اختيار صريح visual_engine_id=gemini بيشتغل حتى والحالي إيكو", EngineRegistry.vision()?.plug == GemPlug)
    Cfg.put("visual_engine_id", "echo")
    chk("بصري (W3): اختيار صريح لمحرك مابيدعمش الصور ← مفيش بصري وخطأ بيسمّي المحرك المختار", EngineRegistry.vision() == null && EngineRegistry.visionErr().contains(EchoPlug.nameAr))
    Cfg.put("visual_engine_id", "ghost")
    chk("بصري (W3): اختيار صريح لمحرك محذوف/غير معروف ← مفيش بصري وخطأ بيسمّي الاختيار من غير سقوط للحالي", EngineRegistry.vision() == null && EngineRegistry.visionErr().contains("ghost"))
    Cfg.put("visual_engine_id", "")
    chk("بصري (W3): من غير اختيار صريح مفيش سقوط لمحرك تاني — إيكو الحالي ومابيدعمش ← مفيش بصري", EngineRegistry.vision() == null)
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
    try { EngineRegistry.visionCall(EngineRegistry.Vision(EchoPlug, BadLlm()), "k", LlmReq("x", image = ByteArray(1))) } catch (e: LlmErr) { told = e.code.toString() }
    chk("بصري (W3): فشل المحرك المختار بيطلع زي ما هو (مفيش تجربة محرك تاني)", told == "503")
    chk("أسماء البروتوكول القديمة: tr", listOf("gem", "fgem", "free", "tr").all { EngineRegistry.normMk(it) == "tr" })
    chk("أسماء البروتوكول القديمة: tx", listOf("txg", "tx").all { EngineRegistry.normMk(it) == "tx" })
    chk("أسماء البروتوكول القديمة: غير معروف يفضل زي ما هو", EngineRegistry.normMk("zzz") == "zzz")
    chk("W5: التسجيل كله في EngineList", EngineRegistry.ALL == EngineList.ALL && EngineList.BASE.contains(GemPlug))
    chk("W1: مخطط إيكو بيوجّه keys لمساحته", EchoPlug.syncKeyFields["keys"] == "e.echo.keys")
    chk("W1: أسماء السلك المشتركة تفضل للمالك القديم", EngineRegistry.syncFieldMap()["keys"] == "e.gemini.keys" && EngineRegistry.syncFieldMap()["hard_mode"] == "e.gemini.hardsub")
    chk("v1530: أسلاك vis_auto/viskeys اتلغت من المزامنة", !EngineRegistry.syncFieldMap().containsKey("vis_auto") && !EngineRegistry.syncFieldMap().containsKey("viskeys"))
    chk("v1715: خانة الهاردسب من عقد المحرك (افتراضي OFF = نطاق عادية)", GemPlug.toggles.any { it.key == "hardsub" } && !GemPlug.toggleOn("hardsub"))
    chk("W2: كتالوج البرومبتات من عقد المحرك", GemPlug.promptLangs().isNotEmpty() && GemPlug.promptGroups { "" }.isNotEmpty() && EchoPlug.promptGroups { "" }.isEmpty())

    // --- رجوع لجيميناي: إعداداته زي ما كانت
    EngineRegistry.select("gemini")
    chk("جيميناي: llm() موجود والبصري من المحرك نفسه", EngineRegistry.llm() != null && EngineRegistry.vision()?.plug == GemPlug)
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
    // (v1517) R4: مفاتيح جيميناي وحقول توزيعها في مساحة e.gemini.* + هجرة الحقول العامة القديمة (كود حقيقي على FakePrefs)
    run {
        val snapF = Cfg::class.java.getDeclaredField("snap"); snapF.isAccessible = true
        p.m.clear()
        p.m["keys"] = "KEYMAIN000001\nKEYMAIN000002"; p.m["extra"] = "KEYEXTRA00001"; p.m["backup"] = "KEYBACKUP0001"
        p.m["keymodes"] = "[\"backup\"]"; p.m["nmain"] = 3; p.m["nback"] = 1
        EngineCfg.migrate(p); snapF.set(Cfg, p.all)
        chk("مفاتيح R4: الهجرة نقلت أماكن المفاتيح لمساحة جيميناي", p.m["e.gemini.keys"] == "KEYMAIN000001\nKEYMAIN000002" && p.m["e.gemini.extra"] == "KEYEXTRA00001" && p.m["e.gemini.backup"] == "KEYBACKUP0001")
        chk("مفاتيح R4: الهجرة نقلت keymodes/nmain/nback بنوعهم", p.m["e.gemini.keymodes"] == "[\"backup\"]" && p.m["e.gemini.nmain"] == 3 && p.m["e.gemini.nback"] == 1)   // (v1530) viskeys بقى بيتطوّى في القايمة الموحدة — مختبر في بلوك v1530
        chk("مفاتيح R4: الحقول العامة اتمسحت بعد الهجرة", listOf("keys", "extra", "backup", "keymodes", "nmain", "nback").none { p.m.containsKey(it) })
        chk("مفاتيح R4: GemKeys.all بتقري من مساحة جيميناي بالترتيب", GemKeys.all() == listOf("KEYMAIN000001", "KEYMAIN000002", "KEYEXTRA00001", "KEYBACKUP0001"))
        chk("مفاتيح R4: توزيع الأدوار بيحترم nmain/nback المهاجرين", GemKeys.roles().let { it.first == listOf("KEYMAIN000001", "KEYMAIN000002", "KEYEXTRA00001") && it.third == listOf("KEYBACKUP0001") })
        chk("مفاتيح R4: syncKeyFields بتوصّل أسماء السلك بمساحة جيميناي (٩ حقول — vis_auto/viskeys اتلغوا في v1530)", GemPlug.syncKeyFields.size == 9 && GemPlug.syncKeyFields["hard_mode"] == "e.gemini.hardsub" && GemPlug.syncKeyFields["keys"] == "e.gemini.keys" && GemPlug.syncKeyFields["nback"] == "e.gemini.nback" && GemPlug.syncKeyFields["model"] == "e.gemini.model" && GemPlug.syncKeyFields["kmode"] == "e.gemini.kmode" && !GemPlug.syncKeyFields.containsKey("vis_auto") && !GemPlug.syncKeyFields.containsKey("viskeys"))
        chk("مفاتيح R4: syncFieldMap من الريجستري بتجمع المحركات", EngineRegistry.syncFieldMap()["backup"] == "e.gemini.backup")
        chk("مفاتيح R4: keys.add بتكتب في مساحة المحرك مش العام", EngineRegistry.current().keys.add("KEYNEW0000001") && p.m["e.gemini.keys"] == "KEYMAIN000001\nKEYMAIN000002\nKEYNEW0000001" && !p.m.containsKey("keys"))
        snapF.set(Cfg, p.all)
        chk("مفاتيح R4: keys.add بترفض المكرر", !EngineRegistry.current().keys.add("KEYNEW0000001"))
        chk("مفاتيح R4: legacyTarget بيترجم نسخ قديمة ويسيب غير المفاتيح", EngineCfg.legacyTarget("keys") == "e.gemini.keys" && EngineCfg.legacyTarget("tr_bal") == "e.gemini.tr_bal" && EngineCfg.legacyTarget("model") == "e.gemini.model" && EngineCfg.legacyTarget("kmode") == "e.gemini.kmode" && EngineCfg.legacyTarget("chunk") == null)
        snapF.set(Cfg, p.all)
    }
    // (v1517) R4: الموديل ووضع المفاتيح مملوكين لجيميناي (e.gemini.model / e.gemini.kmode) — هجرة + قراءة/كتابة من المساحة + توجيه putOwned
    run {
        val snapF = Cfg::class.java.getDeclaredField("snap"); snapF.isAccessible = true
        p.m.clear()
        p.m["model"] = "gemini-2.5-pro"; p.m["kmode"] = 1
        EngineCfg.migrate(p); snapF.set(Cfg, p.all)
        chk("موديل R4: الهجرة نقلت model/kmode لمساحة جيميناي ومسحت العام", p.m["e.gemini.model"] == "gemini-2.5-pro" && p.m["e.gemini.kmode"] == 1 && !p.m.containsKey("model") && !p.m.containsKey("kmode"))
        chk("موديل R4: GemPlug بتقري الموديل من مساحته", GemPlug.modelName() == "gemini-2.5-pro")   // (v1558) الجزء الخاص بـcurrentModel اتشال — النصف المدموج كسر البناء (التفاصيل في التقرير)
        chk("موديل R4: keyModeIndex بتقري kmode من مساحته", GemPlug.keyModeIndex() == KeyMode.clamp(1))
        chk("موديل R4: setModel/applyKeyMode بيكتبوا في المساحة مش العام", run { GemPlug.setModel("gemini-9"); GemPlug.applyKeyMode(0); p.m["e.gemini.model"] == "gemini-9" && p.m.containsKey("e.gemini.kmode") && !p.m.containsKey("model") && !p.m.containsKey("kmode") })
        chk("موديل R4: putOwned بيوجّه المملوك ويسيب العام (chunk يفضل عام)", run { EngineRegistry.putOwned("model", "gemini-8"); EngineRegistry.putOwned("nmain", "4"); EngineRegistry.putOwned("chunk", "90"); p.m["e.gemini.model"] == "gemini-8" && p.m["e.gemini.nmain"] == 4 && p.m["chunk"] == 90 })
        snapF.set(Cfg, p.all)
    }
    // (v1517) R1: ملكية البرومبتات — إيكو مابيقراش أي حاجة من assets ولا بيستلم قالب جيميناي، وباني برومبتات جيميناي شغّال على القوالب الحقيقية
    run {
        var reads = 0
        val stubHost = object : Host {
            override fun log(s: String) {}; override fun status(s: String) {}; override fun changed() {}
            override fun position(): Double = 0.0; override fun playerDuration(): Double = 0.0
        }
        val conf = Conf(listOf("k"), emptyList(), "m", "مصري", "تلقائي", 60, 3, 1, emptyList(), "", true, true, true, keyMode = 2)
        val sess = EchoPlug.createSession(EngineSessionArgs(conf, { throw IllegalStateException("مصدر مش مسموح") }, null, stubHost, { reads++; "" }))
        chk("R1: جلسة إيكو مابتقراش أي برومبت من assets", reads == 0 && sess is EchoSession)
        chk("R1: إيكو مفيهوش أي مرجع لباني البرومبتات", EchoSession::class.java.declaredFields.none { it.type.name.contains("Prompt") })
        val assetsRoot = listOfNotNull(System.getenv("SUBTITLER_ASSETS"), "app/src/main/assets", "src/main/assets").firstOrNull { java.io.File(it, GemPlug.ASSETS + "prompts").isDirectory }   // CI بيشتغل من موديول app ومحلي من جذر الريبو
        chk("R1: قوالب جيميناي في جذر المحرك assets/engines/gemini", assetsRoot != null && GemPlug.ASSETS == "engines/gemini/")
        if (assetsRoot != null) {
            val pb = PromptBuilder { p -> java.io.File(assetsRoot, GemPlug.ASSETS + p).readText(Charsets.UTF_8) }
            val pr = ModePrompts.english(pb, conf, 61.5, "", emptyList(), emptyList(), false, false, false)
            chk("R1: باني البرومبتات بيشتغل على قوالب assets الحقيقية", pr.contains("\"translated\":\"...\"") && pr.contains("61.5") && !pr.contains("§") && !pr.contains("{{"))
            val tpls = PromptCatalog.templates({ q -> java.io.File(assetsRoot, GemPlug.ASSETS + q).readText(Charsets.UTF_8) }, "مصري", "حرفي")
            chk("R1: مفاتيح المحرر فضلت منطقية (prompts/…) فتعديلات المستخدم المحفوظة شغالة", tpls.size == 4 && tpls.all { it.key.matches(Regex("prompts/[0-9a-f]{10}\\.txt")) } && tpls.all { it.default().isNotEmpty() })
        }
    }
    // (v1518) سياسة تصنيف قفزات التشغيل (قفز المستخدم فقط يبطّل الهاردسب) + عقد إلغاء الطلب الجاري
    run {
        chk("v1518: قفز المستخدم (DISCONTINUITY_REASON_SEEK=1) بيبطّل الهاردسب", VisualMode.seekInvalidates(1))
        chk("v1518: تعديل القفز (SEEK_ADJUSTMENT=2) بيبطّل", VisualMode.seekInvalidates(2))
        chk("v1518: الانتقال التلقائي/التخطي/الإزالة/الداخلي (0،3،4،5) = تشغيل طبيعي مابيبطّلش", listOf(0, 3, 4, 5).none { VisualMode.seekInvalidates(it) })
        run {
            class FakeConn : java.net.HttpURLConnection(java.net.URL("http://localhost/")) { var disc = false; override fun disconnect() { disc = true }; override fun usingProxy() = false; override fun connect() {} }
            val oA = CallOwner(); val oB = CallOwner(); val cA = FakeConn(); val cB = FakeConn(); val cC = FakeConn()
            oA.track(cA); oB.track(cB); oA.cancel()
            chk("v1518: إلغاء مالك بيقطع طلباته هو بس — مالك تاني مش بيتأثر", cA.disc && !cB.disc)
            oA.track(cC)   // تتبّع بعد الإلغاء = قطع فوري
            chk("v1518: طلب جديد على مالك ملغي بيتقطع فورًا", cC.disc)
            oB.cancel(); chk("v1518: إلغاء المالك التاني بيقطع طلبه", cB.disc)
        }
    }
    // (v1530) توحيد المصدر والمفاتيح: الهجرة الدلالية الجديدة + خانة الهاردسب + idempotency الكاش
    run {
        val snapF = Cfg::class.java.getDeclaredField("snap"); snapF.isAccessible = true
        p.m.clear()
        p.m["tr_vkind"] = "hard"; p.m["tr_src"] = "hybrid"; p.m["vis_auto"] = "0"
        EngineCfg.migrate(p); snapF.set(Cfg, p.all)
        chk("v1550 هجرة (v1730): tr_vkind=hard ← بصري + نطاق هاردسب بس (hardsub ما بيتكتبش) + الخانة مفعّلة", p.m["tr_src"] == "visual" && p.m["e.gemini.vscope"] == "1" && p.m["e.gemini.hardsub"] == "1" && !p.m.containsKey("tr_vkind") && !p.m.containsKey("vis_auto"))
        val before = LinkedHashMap(p.m); EngineCfg.migrate(p)
        chk("v1530 هجرة: idempotent — التشغيل التاني مابيغيّرش حاجة", p.m == before)
        p.m.clear(); p.m["e.gemini.hardsub"] = "1"
        EngineCfg.migrate(p); snapF.set(Cfg, p.all)
        chk("v1530 هجرة: خانة الهاردسب لوحدها القديمة ← بصري بس", p.m["tr_src"] == "visual")
        p.m.clear(); p.m["e.gemini.visual_on"] = "1"
        EngineCfg.migrate(p); snapF.set(Cfg, p.all)
        chk("v1711 هجرة: البصري التلقائي القديم ← بصري بس والمفتاح القديم اتمسح", p.m["tr_src"] == "visual" && !p.m.containsKey("e.gemini.visual_on"))
        p.m.clear(); p.m["vis_auto"] = "1"
        EngineCfg.migrate(p); snapF.set(Cfg, p.all)
        chk("v1711 هجرة: vis_auto=1 ← بصري بس", p.m["tr_src"] == "visual" && !p.m.containsKey("vis_auto"))
        p.m.clear(); p.m["e.gemini.keys"] = "KEYMAIN000001"; p.m["e.gemini.viskeys"] = "KEYVISUAL0001"
        EngineCfg.migrate(p); snapF.set(Cfg, p.all)
        chk("v1530 هجرة: مفاتيح البصري المنفصلة اتطوّت في القايمة الموحدة واتمسحت", p.m["e.gemini.keys"] == "KEYMAIN000001\nKEYVISUAL0001" && !p.m.containsKey("e.gemini.viskeys"))
        val beforeFold = LinkedHashMap(p.m); EngineCfg.migrate(p)
        chk("v1530 هجرة: طيّ المفاتيح idempotent", p.m == beforeFold)
        p.m.clear(); snapF.set(Cfg, p.all)
        chk("v1715 خانة الهاردسب: الافتراضي OFF (نطاق عادية من v1710)", !GemPlug.toggleOn("hardsub"))
        GemPlug.setToggle("hardsub", false); snapF.set(Cfg, p.all)
        chk("v1530 خانة الهاردسب: بتتقفل وتتفتح من غير ما تمسح حاجة تانية", !GemPlug.toggleOn("hardsub") && run { GemPlug.setToggle("hardsub", true); snapF.set(Cfg, p.all); GemPlug.toggleOn("hardsub") })
        val hm = HMap(); val noise = ArrayList<String>()
        val bx = HBox(0.5f, 0.92f, 0.85f, 0.08f, 0f, "Hello", "أهلا", "en", "", "", 0, false)
        val fr = listOf(HFrame(8, 40, 1920, 1080), HFrame(12, 40, 1920, 1080))
        val pl = listOf(HPlace(8, bx), HPlace(12, bx))
        hm.apply(fr, pl, noise); val n1 = hm.boxCount(); val s1 = hm.copySegs().size
        hm.apply(fr, pl, noise)
        chk("v1518 كاش: إعادة نفس الدفعة بالترتيب والتوقيتات مابتكررش النتايج", hm.boxCount() == n1 && hm.copySegs().size == s1)
        p.m.clear(); snapF.set(Cfg, p.all)
    }
    // (v1530) الأولوية القصوى (من طلب علي المسجّل): رابط زرار «ترجم» بالمحرك — قرار البدء لكل وضع بيوصّل لمحرك الوضع بالظبط ولا غيره
    run {
        val snapF = Cfg::class.java.getDeclaredField("snap"); snapF.isAccessible = true
        p.m.clear(); snapF.set(Cfg, p.all)
        chk("v1530 زرار ترجم: الافتراضي صوتي بس (صوت بس، من غير بصري)", SourceMode.get() == SourceMode.AUDIO && SourceMode.startPlan().let { it.audio && !it.visual })
        Cfg.put("tr_src", "visual"); snapF.set(Cfg, p.all)
        chk("v1530 زرار ترجم: بصري بس ← البصري بس (الصوت مابيشتغلش معاه)", SourceMode.get() == SourceMode.VISUAL && SourceMode.startPlan().let { !it.audio && it.visual })
        Cfg.put("tr_src", "hardsub"); snapF.set(Cfg, p.all)
        chk("v1730 زرار ترجم: hardsub القديم المخزّن ← بيتطبّع بصري (النطاق من vscope)", SourceMode.get() == SourceMode.VISUAL && SourceMode.startPlan().let { !it.audio && it.visual && !it.hardsubOnly })
        Cfg.put("tr_src", "zzz"); snapF.set(Cfg, p.all)
        chk("v1530 زرار ترجم: قيمة غلط ← صوتي بس (آمن)", SourceMode.get() == SourceMode.AUDIO)
        // المفاتيح الموحدة: صوتي/بصري = الكل · هجين = ٧٥٪ صوت / ٢٥٪ بصري (البصري آخر القايمة) · مفتاح واحد بيخدم الاتنين
        p.m["e.gemini.keys"] = (1..8).joinToString("\n") { "KEYTEST%09d".format(it) }
        Cfg.put("tr_src", "audio"); snapF.set(Cfg, p.all)
        chk("v1530 مفاتيح: صوتي بس = كل المفاتيح للصوت والبصري", GemKeys.audioShare().size == 8 && GemKeys.visualShare().size == 8)
        Cfg.put("tr_src", "visual"); snapF.set(Cfg, p.all)
        chk("v1530 مفاتيح: بصري بس = كل المفاتيح", GemKeys.audioShare().size == 8 && GemKeys.visualShare().size == 8)
        Cfg.put("tr_src", "hardsub"); snapF.set(Cfg, p.all)
        chk("v1711 مفاتيح: هاردسب بس = كل المفاتيح زي البصري", GemKeys.audioShare().size == 8 && GemKeys.visualShare().size == 8)
        Cfg.put("tr_src", "hybrid"); snapF.set(Cfg, p.all)
        chk("v1711 مفاتيح: القيمة المشطوبة (هجين) ← صوتي وكل المفاتيح للصوت والبصري", SourceMode.get() == SourceMode.AUDIO && GemKeys.audioShare().size == 8 && GemKeys.visualShare().size == 8)
        p.m["e.gemini.keys"] = "KEYTEST000000001"; snapF.set(Cfg, p.all)
        chk("v1711 مفاتيح: مفتاح واحد بيخدم الصوت والبصري", GemKeys.audioShare().size == 1 && GemKeys.visualShare().size == 1)
        p.m["e.gemini.keys"] = (1..3).joinToString("\n") { "KEYTEST%09d".format(it) }; snapF.set(Cfg, p.all)
        chk("v1711 مفاتيح: ٣ مفاتيح — الكل للصوت والبصري من غير تقسيم", GemKeys.visualShare().size == 3 && GemKeys.audioShare().size == 3)
        p.m.clear(); snapF.set(Cfg, p.all)
    }
    // (v1555) عقود بدء المحرك (خطة علي/الرئيسي بند ٣): «مفيش مفتاح = مفيش بدء» لكل محرك · إعداد بيتحفظ وبيتراجع من مساحة المحرك · الإعدادات بتعرض مفاتيح وموديل
    run {
        val snapF = Cfg::class.java.getDeclaredField("snap"); snapF.isAccessible = true
        for (pl in EngineRegistry.ALL) {
            p.m.clear(); snapF.set(Cfg, p.all)
            val why = EngineRegistry.startBlockReason(pl)
            chk("عقد v1555: «" + pl.id + "» من غير مفتاح " + (if (pl.needsKey) "ممنوع يبدأ" else "مابيتمنعش بسبب مفتاح (مابيحتاجوش)"), if (pl.needsKey) why == "key" else why != "key")
        }
        for (pl in EngineRegistry.ALL) {
            if (!pl.needsKey) continue
            p.m.clear(); snapF.set(Cfg, p.all)
            try { pl.keys.add("sk-contract-1234567890123456789012345") } catch (_: Throwable) {}
            snapF.set(Cfg, p.all)
            chk("عقد v1555: «" + pl.id + "» بمفتاح — سبب المنع مابيبقاش «مفتاح»", EngineRegistry.startBlockReason(pl) != "key")
        }
        for (pl in EngineRegistry.ALL) {
            chk("عقد v1555: «" + pl.id + "» عنوان المفاتيح وتلميح الخانة موجودين", pl.keysTitle.isNotBlank() && (!pl.needsKey || pl.keyHint.isNotBlank()))
            chk("عقد v1555: «" + pl.id + "» حقول المزامنة كلها في مساحته", pl.syncKeyFields.values.all { it.startsWith("e." + pl.id + ".") })
            p.m.clear(); snapF.set(Cfg, p.all)
            EngineCfg(pl.id).put("model", "contract-model-x")
            chk("عقد v1555: «" + pl.id + "» إعداد بيتحفظ وبيتراجع من مساحته", EngineCfg(pl.id).str("model", "") == "contract-model-x" && p.m["e." + pl.id + ".model"] == "contract-model-x")
        }
    }
    bad += devtests.trpuretest.TrPureTable.run()   // (v1728) جدول توصيف قرارات الترجمة (TrPure) بيتشغّل مع بوابة العزل الموجودة في CI من غير تعديل build.yml
    bad += devtests.trpuretest.TrPureExtras.run()   // (v1729) إضافات J: البدء التلقائي + الاستئناف + القسم الصوتي + مصفوفة الأبواب
    println("PASS=$okN FAIL=$bad")
    return bad
}

fun main() { if (runAll() > 0) System.exit(1) }
