package com.tttt.subtitler

import java.io.File

/** جسر JNI لمحرك تليجرام (tabridge.cpp) — الاسم مرتبط بأسماء دوال C++ */
object TaLib {
    @Volatile private var loaded = false
    @Synchronized fun ensure(): Boolean { if (!loaded) try { System.loadLibrary("tabridge"); loaded = true } catch (_: Throwable) {}; return loaded }
    @JvmStatic external fun nLoad(lib: String, model: String, vad: String, threads: Int): Long
    @JvmStatic external fun nFree(h: Long)
    @JvmStatic external fun nRun(h: Long, lang: String, pcm: FloatArray): ByteArray?
    @JvmStatic external fun nDetect(lib: String, lid: String, vad: String, pcm: FloatArray): String
    @JvmStatic external fun nLidFree()
    @JvmStatic external fun nBigCores(): Int
    @JvmStatic external fun nLastErr(): String
}

/**
 * (v2288) نسخة معدّلة من موديل .tzf: بتتكتب إعدادات نصية في الهيدر (عتبة كاشف الكلام، وحدات الياباني) من غير ما الأوزان تتغير.
 * الموديلات اللي مفيهاش vad_on عتبتها 0.5 فبتفوّت كلام فوق الموسيقى؛ العربي جاي بـ0.10 وبنسيبه زي ما هو.
 * الزيادة لازم تبقى مضاعف 4 (الأوزان متحاذية من أول الملف).
 */
private object TzfTune {
    private const val TAG = "t1"

    fun tuned(src: File, pack: String): File {
        val out = File(src.parentFile, "$pack.$TAG.tzf")
        if (out.isFile && out.length() >= src.length()) return out
        val tmp = File(src.parentFile, "$pack.$TAG.tmp")
        java.io.DataInputStream(src.inputStream().buffered(65536)).use { i ->
            val head = java.io.ByteArrayOutputStream()
            fun bytes(n: Int): ByteArray { val b = ByteArray(n); i.readFully(b); return b }
            fun le32(b: ByteArray): Int = (b[0].toInt() and 255) or ((b[1].toInt() and 255) shl 8) or ((b[2].toInt() and 255) shl 16) or ((b[3].toInt() and 255) shl 24)
            fun int32(v: Int) = byteArrayOf(v.toByte(), (v ushr 8).toByte(), (v ushr 16).toByte(), (v ushr 24).toByte())
            fun str(): ByteArray { val l = bytes(2); return l + bytes((l[0].toInt() and 255) or ((l[1].toInt() and 255) shl 8)) }
            fun entry(t: String): ByteArray { val b = t.toByteArray(Charsets.UTF_8); return byteArrayOf(b.size.toByte(), (b.size ushr 8).toByte()) + b }
            val magic = bytes(4)
            val m = String(magic, Charsets.US_ASCII)
            if (m !in listOf("TZF3", "TZF4", "TZF5", "TZF6", "TZF7")) return src
            head.write(magic)
            val nc = bytes(4); head.write(nc)
            repeat(le32(nc)) { head.write(str()); head.write(bytes(4)) }
            val nt = le32(bytes(4))
            val old = java.io.ByteArrayOutputStream()
            val keys = HashSet<String>()
            repeat(nt) { val k = str(); keys.add(String(k, 2, k.size - 2, Charsets.UTF_8)); old.write(k); old.write(str()) }
            val want = ArrayList<Pair<String, String>>()
            if ("vad_on" !in keys) { want.add("vad_on" to "0.05"); want.add("vad_off" to "0.03") }
            if (pack == "ja") {   // توقيت حقيقي لكل حرف بدل ما الدفعة كلها تبقى «كلمة»
                if ("lang.0.units" !in keys) want.add("lang.0.units" to "char")
                if ("lang.0.ends" !in keys) want.add("lang.0.ends" to "。？！")
                if ("lang.0.full_stop" !in keys) want.add("lang.0.full_stop" to "。")
            }
            if (want.isEmpty()) return src
            val add = java.io.ByteArrayOutputStream()
            for ((k, v) in want) { add.write(entry(k)); add.write(entry(v)) }
            val base = entry("x.pad").size + 2
            val pad = (4 - (add.size() + base) % 4) % 4
            add.write(entry("x.pad")); add.write(entry("0".repeat(pad)))
            head.write(int32(nt + want.size + 1)); old.writeTo(head); add.writeTo(head)
            tmp.outputStream().use { o -> head.writeTo(o); i.copyTo(o, 65536) }
        }
        if (!tmp.renameTo(out)) throw java.io.IOException("فشل تجهيز موديل $pack")
        return out
    }
}

/** حزمة لغات واحدة: الاسم = أكواد اللغات مفصولة بشرطة */
class TaPack(val name: String, val bytes: Long, val sha: String) {
    val id: String get() = "tgasr-p-$name"
    val langs: List<String> get() = name.split("-")
    val file: String get() = "$name.tzf.gz"
}

/**
 * ✈️ محرك تفريغ تليجرام (TinyASR — GPL-3) على الجهاز: تفريغ بس، والترجمة عن طريق TrRouter.
 * المكتبة والموديلات بتتنزّل من مركز الموديلات وقت الحاجة. مفاتيحه e.tgasr.*. ما اتجرّبش على جهاز.
 */
object TelegramPlug : EnginePlug {
    override val id = "tgasr"
    override val nameAr = "تليجرام"
    override val icon = "✈️"
    override val color: Int get() = 0xFF2A9DF4.toInt()
    override val modeWav = "tg_wav"
    override val modeAac = "tg_aac"
    override val modeTxOnly = "tg_only"
    override val caps = EngineCaps(translates = true, transcribeOnly = true, onDevice = true, usesRouter = true)
    override val speedPresets = emptyList<SpeedPreset>()
    val cfg: EngineCfg = EngineCfg("tgasr")
    override val keys: EngineKeys = object : EngineKeys {
        override fun all(): List<String> = emptyList()
        override fun add(k: String): Boolean = false
        override fun summary(): String = "من غير مفاتيح — على الجهاز"
    }
    override val needsKey: Boolean get() = false
    override val tvOk: Boolean get() = available()   // (v2357 — بطلب علي) تليجرام متاح على التلفزيون، وملفاته بتتنزّل لوحدها
    private fun tvFetch(id: String) { try { ModelDl.byId(id)?.let { ModelDl.start(it) } } catch (t: Throwable) { LogStore.err("Telegram:tvFetch", t) } }
    override fun keysReady(): Boolean = true

    private const val COMMIT = "39021c5372df3d311c9968583c60331e03ab097b"
    private const val MODELS_URL = "https://raw.githubusercontent.com/dkaraush/tinyasr/$COMMIT/models/"
    private const val LIBS_URL = "https://github.com/alisaeed9x/Joyboy/releases/download/plugins-v1/"
    const val LIB_ID = "tgasr-lib"
    const val CORE_ID = "tgasr-core"

    val PACKS: List<TaPack> = listOf(
        TaPack("am", 36730123L, "51a75b6df8bdc1b1d220015c5a9849499dfe63b8e1c59b7e9d4fa5777f6bb827"),
        TaPack("ar", 31288207L, "5fe1ead077de58c3ad899b9ca8f25bf64797872ca8f8a380d41a8ed927e8cbb4"),
        TaPack("be", 36771925L, "550c75a2e67f7d9a8f9a294a30d174ea3d4e6823035ce7905581f034c406f744"),
        TaPack("bg-sr-hr-bs-sl-mk", 36792926L, "633afa5ce0d5f8395bf340c40d74135e8c688e9039d7a29b2f3793ceb1fe55a9"),
        TaPack("bn", 35834382L, "acf676cdf33b97072f83224a5af7af105f1a4d86d7e448b6a4afc5d387cba791"),
        TaPack("el", 35845004L, "d3f8672c1908d2bcc34c92ee33b32ea89deea0c0e94559b923d5b4a7f3cc2361"),
        TaPack("en-es-it-pt", 32201841L, "7f2dcfcf16abd076769291aff538afa48ae08697c1ec69b90c7b9896f28b2e20"),
        TaPack("en-fa", 30111631L, "026ec5da9f9eede7619f2c18e1fe2766a389dd6368f998572d2edc7cb9e36411"),
        TaPack("en-km", 30127841L, "3c967ecf85208ef859f8610084df306b844f01a82f072aeda1413f960774d590"),
        TaPack("en-ru-uk", 33400935L, "5215d4e6c90b9c119f1267862d83833ba5b6ea9c28c5df4ebefe4265e26f2f53"),
        TaPack("fa", 35815700L, "aaec798b1752cac92070a21f76ade1eb5773d118990345006f92891978a81514"),
        TaPack("fr-de", 32274593L, "bad824503ae2250abab9004e36e863746e540209e01200a2294314e185a6b226"),
        TaPack("gu-bn-pa-si-or-as", 38290793L, "5199fb8981ed019731d7baa1b078043607814b9c10ee76f0ef741a4583d9c83d"),
        TaPack("he", 37799563L, "dcda824d137c690816796803af6dfccaab82beb3a1d9387e446803b12aa2d365"),
        TaPack("hi-mr-ur", 31845599L, "5f537351717b1770462a9d5b5c073e02a8f861b7610afcf517f7b7127cff3840"),
        TaPack("hu-fi-et", 37774766L, "1a9748a89206e1dd0d34111d36e9c26e6ce81118da9258287601adcaaebca353"),
        TaPack("id-ms", 31307751L, "6182c427226c7ac59e92690fb86cde8414eba8ecb41af1d048bfb19d0e552756"),
        TaPack("ja", 38764152L, "a45ae9ceefd835f445129186d305162ee40a2c7603b2c8bd762e4a51cbb303d7"),
        TaPack("ka-hy", 36813389L, "28977ea8f4dae34968e1bc8f717dc8c34773fdbad97e5991c4fa369e22e5d73b"),
        TaPack("kk-ky", 37766871L, "8cebf29c2f128fbbeed46a93681f47303dc80d0418a723671ba56fe2c2da1f06"),
        TaPack("ko", 37771646L, "90628502ceb88b0d06f7d47a0d01f2a2c5be7ff5df940050c8a58837396a24f0"),
        TaPack("ku", 36787172L, "9036cad19914bbdef6e57e75632c397bfea8a38fa2c247ac07098deb73e4b04a"),
        TaPack("lt-lv", 36807639L, "908d833e27a77289c20ff114b9567e45836d33eb7b79af037df649906b7d6991"),
        TaPack("mn", 36715471L, "4ad0c074a4996f2e7de27a96504b5967fb53dc218b1c701c7c7b34d87f50f295"),
        TaPack("my", 35838550L, "d0deec7b8c745e5f66424c3b98e745d300b0c5f881372a040216dfcbdffda7ce"),
        TaPack("nl-sv-no-da-is-af", 38278216L, "f3953e13b986071c11fc333ae6d9ca973fc0a67e9364fb5203e4ac7082e8d234"),
        TaPack("pl-cs-sk", 31813790L, "571550b959e5214de3d8426db75cf108eda63bb532795200c32f0838fbb91849"),
        TaPack("ro-sq", 36809390L, "3ded1e7a2330cf38ebabbf1521d90f91ab6f3c32fbf01be009910fc190546d91"),
        TaPack("ta-te-kn-ml", 38749394L, "650a602c38c3472f0edc7aed79419fa059dc1b8887dc2e49e2333503add04853"),
        TaPack("tg", 36742404L, "33eaf337b15c98673606e8865be06aa5847c329aed16fd623ac80cdf46592785"),
        TaPack("th-lo", 36804890L, "eb8454822468b5d6b84846cd51ad92b1714278d435cefb818f8b43de68916e5c"),
        TaPack("tk", 36778359L, "17c8a03f92f6a80f3d20536fea81b685b8fe801f7b2226c767cf0f27fb27c967"),
        TaPack("tr-az", 31313514L, "84120b4649fa4d0d44888ef149d03cac9e4cdfd895d3dd17739f07cc63c85f67"),
        TaPack("tt-ba", 37754690L, "ef115fb5378a2dfed47504c39383fb64a57561fdc417044e1732a2959b7feb7c"),
        TaPack("uz", 34192850L, "525696fb30a35ca5adb5615faec55553f451b9c2aa5401b33fa15bec2ae833b6"),
        TaPack("vi", 36794081L, "3181dd5e2382c447fb09e204b90dd43f5cf93d44dab32ee20bb2b162cee139bb"),
        TaPack("yue", 39728127L, "8e7cce5aed5c546930259bb7f0eb5073b72194c2a403775b5b30e00c32fec29e"),
        TaPack("zh", 37248441L, "5c381dab6ed388ac485c957835e3fe0d67edaebf00c98163b0666dabab478eea")
    )

    fun fetchCore() { if (libFile() == null) tvFetch(LIB_ID); if (coreDir() == null) tvFetch(CORE_ID) }
    fun fetchPack(lang: String) { PACKS.firstOrNull { lang in it.langs }?.let { tvFetch(it.id) } }

    fun langName(code: String): String = when (code) {
        "yue" -> "كانتوني"
        else -> java.util.Locale(code).getDisplayLanguage(java.util.Locale("ar")).ifBlank { code }
    }

    /** اللغة تلقائي دايمًا (من غير قايمة): كل مقطع بيتعرّف على لغته */
    fun chosenLang(): String = ""

    fun deviceAbi(): String? = try { android.os.Build.SUPPORTED_ABIS?.firstOrNull { it == "arm64-v8a" || it == "armeabi-v7a" } } catch (_: Throwable) { null }
    fun available(): Boolean = deviceAbi() != null

    fun libFile(): File? = ModelDl.byId(LIB_ID)?.let { ModelDl.ready(it) }?.let { File(it, "libtinyasr.so") }
    fun coreDir(): File? = ModelDl.byId(CORE_ID)?.let { ModelDl.ready(it) }
    /** أول حزمة متنزّلة فيها اللغة */
    fun packFor(lang: String): TaPack? = PACKS.firstOrNull { lang in it.langs && ModelDl.isReady(it.id) }
    fun anyPack(): Boolean = PACKS.any { ModelDl.isReady(it.id) }
    private fun wantedPack(): TaPack = PACKS.first { (chosenLang().ifEmpty { "ar" }) in it.langs }
    private fun missing(): List<String> {
        val out = ArrayList<String>()
        if (libFile() == null) out.add(LIB_ID)
        if (coreDir() == null) out.add(CORE_ID)
        val l = chosenLang()
        if (!DeviceUi.tvNow() && (if (l.isEmpty()) !anyPack() else packFor(l) == null)) out.add(wantedPack().id)   // التلفزيون: حزمة اللغة بتتنزّل بعد ما تتكشف
        return out
    }

    override fun modelMissing(): Boolean = available() && missing().isNotEmpty()
    override fun modelName(): String = "محرك تليجرام + حزمة " + wantedPack().langs.joinToString("، ") { langName(it) }
    override fun localModelItems(): List<Pair<String, Boolean>> = listOf(
        "✈️ مكتبة المحرك" to (libFile() != null),
        "🔇 كاشف الكلام واللغة (~6MB)" to (coreDir() != null),
        "🌍 حزمة لغة (~30-40MB)" to anyPack())
    override fun needModel(act: android.app.Activity): Boolean {
        if (!modelMissing()) return false
        return KitModelAsk.ask(act, "محرك تليجرام", missing())
    }

    override fun settingsSection(act: android.app.Activity, ui: Ui, th: Theme): EngineSettingsUi =
        KitLocalSettings(act, ui, th, this, "✈️ تليجرام", "تفريغ على الجهاز من غير مفاتيح. نزّل حزم اللغات اللي محتاجها من مركز الموديلات. المحرك بيفرّغ بس، والترجمة بالمترجم اللي تختاره.")

    override fun attach() {
        val abi = deviceAbi() ?: return
        try {
            val g = "✈️ تليجرام (على الجهاز)"
            val sec = "✈️ تليجرام"
            val secD = "تفريغ على الجهاز بموديلات تليجرام (TinyASR)"
            val lic = "GPL-3.0 — TelegramMessenger/TinyASR"
            val list = ArrayList<ModelDl.Entry>()
            list.add(ModelDl.Entry(LIB_ID, g, "⚙ مكتبة المحرك ($abi)", 1, "بتتنزّل مرة واحدة", lic, "tgasr/lib",
                listOf(ModelDl.Part(LIBS_URL + "libtinyasr." + abi + ".so", "libtinyasr.so", 150_000L)),
                42, color, "", false, sec, secD, stage = "runtime"))
            list.add(ModelDl.Entry(CORE_ID, g, "🔇 كاشف الكلام واللغة", 6, "مطلوب مع أي حزمة", lic, "tgasr/core",
                listOf(ModelDl.Part(MODELS_URL + "silero_vad.onnx.gz", "silero_vad.onnx.gz", 1_936_861L, sha256 = "4f4fd094f7d05a852d037c5c190c91fd2c0b87047f4f788da63ad7322e7fbc13"),
                    ModelDl.Part(MODELS_URL + "tinylid.bin.gz", "tinylid.bin.gz", 3_878_012L, sha256 = "3c5a84e8ef21c8245f07a9fe1f3ea2c0bf1366b2a2db7ecc26668d491ecf8e79")),
                42, color, "", false, sec, secD, stage = "vad"))
            for (p in PACKS.sortedBy { if (it.name == "ar") 0 else 1 }) {
                val names = if (p.name == "en-es-it-pt") "الإنجليزية (ومعاها الإسبانية والإيطالية والبرتغالية)" else p.langs.joinToString("، ") { langName(it) }
                list.add(ModelDl.Entry(p.id, g, names, (p.bytes / 1_000_000L).toInt(), "حزمة تفريغ: $names", lic, "tgasr/" + p.name,
                    listOf(ModelDl.Part(MODELS_URL + p.file, p.file, p.bytes, sha256 = p.sha)),
                    42, color, "اللغات", p.name == "ar", sec, secD, langs = p.langs.joinToString(","), stage = "asr"))
            }
            ModelDl.register(list)
        } catch (t: Throwable) { LogStore.err("Telegram:attach", t) }
    }

    override fun createSession(a: EngineSessionArgs): EngineBackend {
        // المترجم الافتراضي للمحرك: أول محرك ترجمة بمفتاح، لو المستخدم ما اختارش بنفسه. اختيار معلن ومتسجّل في اللوج
        try { if (cfg.int("tr_init", 0) == 0 && !TrRouter.hasOwn(id)) TrRouter.options().firstOrNull { it != "google" && it != "mlkit" }?.let { TrRouter.set(it, id); cfg.put("tr_init", "1") } } catch (_: Throwable) {}
        return TelegramEngine(a.conf, a.openSource, a.store, a.host)
    }
}

class TelegramEngine(conf: Conf, openSource: () -> AudioSource, store: Store?, host: Host) : SimpleEngine(conf, openSource, store, host, "tgasr") {
    private var h = 0L
    private var hPack = ""
    private var lastGood = ""
    private val langScore = HashMap<String, Float>()   // (v2288) لغة الفيديو الغالبة من الكشف الواثق
    private val waiting = java.util.concurrent.ConcurrentHashMap<Int, String>()   // مقطع ← لغة حزمتها ناقصة
    override fun unblocked(i: Int): Boolean = waiting[i]?.let { TelegramPlug.packFor(it) != null } ?: false
    override fun chunkSec(): Int = 30
    // «تلقائي» = من غير تثبيت لغة: كل مقطع بيتعرّف على لغته (الأفلام اللي فيها كذا لغة)
    override fun langLock(): Boolean = TelegramPlug.chosenLang().isNotEmpty()
    override fun notReady(): String? {
        if (!TelegramPlug.available()) return "محرك تليجرام محتاج معالج ARM"
        if (DeviceUi.tvNow()) {
            if (TelegramPlug.libFile() != null && TelegramPlug.coreDir() != null) return null
            TelegramPlug.fetchCore()
            return "⬇ محرك تليجرام بينزّل على التلفزيون — دوس ابدأ تاني لما يخلص"
        }
        if (TelegramPlug.libFile() == null || TelegramPlug.coreDir() == null) return "محرك تليجرام لسه منزّلش — نزّله من «المزيد ← مركز الموديلات»"
        val l = TelegramPlug.chosenLang()
        if (if (l.isEmpty()) !TelegramPlug.anyPack() else TelegramPlug.packFor(l) == null) return "حزمة اللغة لسه منزّلتش — نزّلها من «المزيد ← مركز الموديلات»"
        return null
    }

    /** بيفك ملف gz مرة واحدة جنبه */
    private fun unpack(dir: File, name: String): File {
        val out = File(dir, name)
        if (out.isFile && out.length() > 0) return out
        val tmp = File(dir, "$name.tmp")
        java.util.zip.GZIPInputStream(File(dir, "$name.gz").inputStream()).use { i -> tmp.outputStream().use { o -> i.copyTo(o, 65536) } }
        if (!tmp.renameTo(out)) throw java.io.IOException("فشل فك $name")
        return out
    }

    override fun transcribe(wav: ByteArray, durSec: Double, lang: String, log: (String) -> Unit): Pair<String, List<Seg>> {
        waiting.remove(curChunk)
        if (!TaLib.ensure()) throw FatalEngineErr("محرك تليجرام: الجسر مش متاح على جهازك")
        val lib = TelegramPlug.libFile() ?: throw FatalEngineErr("مكتبة تليجرام مش منزّلة")
        val core = TelegramPlug.coreDir() ?: throw FatalEngineErr("ملفات تليجرام الأساسية مش منزّلة")
        val pcm = AsrClean.pcm(wav) ?: throw java.io.IOException("صيغة الصوت مش مدعومة")
        val vad = unpack(core, "silero_vad.onnx")
        val t0 = System.currentTimeMillis()
        var l = TelegramPlug.chosenLang()   // «تلقائي» بيتجاهل أي لغة متثبّتة من قبل
        if (l.isEmpty()) {
            l = detectLang(lib, core, vad, pcm, log)
            if (l.isEmpty()) return "" to emptyList()   // مفيش كلام
        }
        val t1 = System.currentTimeMillis()
        var segs = recognize(l, pcm, lib, vad)
        // التعرّف بيغلط أحيانًا على الموسيقى: لو طلع فاضي بلغة غير اللي شغالة، جرّب آخر لغة نجحت
        val prev = lastGood
        if (segs.isEmpty() && prev.isNotEmpty() && prev != l && TelegramPlug.packFor(prev) != null) {
            val again = recognize(prev, pcm, lib, vad)
            if (again.isNotEmpty()) { segs = again; l = prev; log("✈️ اتجرّبت بلغة " + TelegramPlug.langName(prev) + " تاني") }
        }
        if (segs.isNotEmpty()) lastGood = l
        log("✈️ " + "%.0f".format(durSec) + "ث صوت ← كشف اللغة " + "%.1f".format((t1 - t0) / 1000.0) + "ث + تفريغ " + "%.1f".format((System.currentTimeMillis() - t1) / 1000.0) + "ث · أنوية كبيرة " + TaLib.nBigCores() + " · " + segs.size + " جملة")
        return l to segs
    }

    /**
     * (v2288) كشف اللغة: لغة الفيديو الغالبة بتكسب أي كشف مش واثق (ده كان بيخلي مقطع ياباني يتفرّغ إنجليزي = كلام ملخبط).
     * ولو كاشف الكلام ماسمعش حاجة (غنا) بنكشف من غيره.
     */
    private fun detectLang(lib: File, core: File, vad: File, pcm: FloatArray, log: (String) -> Unit): String {
        val lid = unpack(core, "tinylid.bin").path
        val main = langScore.maxByOrNull { it.value }?.takeIf { it.value >= 1.2f }?.key
        var r = TaLib.nDetect(lib.path, lid, vad.path, pcm)
        if (r.isEmpty()) {
            val song = main ?: lastGood.ifEmpty { TaLib.nDetect(lib.path, lid, "", pcm).substringBefore("|").substringBefore("-") }
            return if (song.isNotEmpty() && (TelegramPlug.packFor(song) != null || DeviceUi.tvNow())) song else ""
        }
        val l = r.substringBefore("|").substringBefore("-")
        val p = r.substringAfter("|", "0").toFloatOrNull() ?: 0f
        if (p >= 0.6f) langScore[l] = (langScore[l] ?: 0f) + p
        if (main != null && l != main && p < 0.85f) {
            log("✈️ كشف " + TelegramPlug.langName(l) + " مش واثق — كمّلت بلغة الفيديو " + TelegramPlug.langName(main))
            return main
        }
        log("✈️ اللغة المكتشفة: " + TelegramPlug.langName(l) + " (" + (p * 100).toInt() + "٪)")
        return l
    }

    private fun recognize(l: String, pcm: FloatArray, lib: File, vad: File): List<Seg> {
        val pack = TelegramPlug.packFor(l) ?: run {
            waiting[curChunk] = l
            if (DeviceUi.tvNow()) { TelegramPlug.fetchPack(l); throw NoticeSegErr("⬇ بتنزّل حزمة " + TelegramPlug.langName(l) + " — المقطع هيتفرّغ لما تخلص") }
            throw NoticeSegErr("هذا المقطع باللغة " + TelegramPlug.langName(l) + " — قم بتحميل اللغة أولًا")
        }
        if (h == 0L || hPack != pack.name) {
            free()
            val dir = ModelDl.byId(pack.id)?.let { ModelDl.ready(it) } ?: throw FatalEngineErr("حزمة اللغة ناقصة")
            val threads = (Runtime.getRuntime().availableProcessors() / 2).coerceIn(1, 4)
            val plain = unpack(dir, pack.name + ".tzf")
            val model = try { TzfTune.tuned(plain, pack.name) } catch (t: Throwable) { LogStore.err("Telegram:tune", t); plain }
            h = TaLib.nLoad(lib.path, model.path, vad.path, threads); hPack = pack.name
            if (h == 0L && model != plain) { model.delete(); h = TaLib.nLoad(lib.path, plain.path, vad.path, threads) }
            if (h == 0L) throw FatalEngineErr("فشل تحميل محرك تليجرام: " + TaLib.nLastErr())
        }
        val raw = TaLib.nRun(h, l, pcm) ?: throw java.io.IOException("تفريغ تليجرام فشل: " + TaLib.nLastErr())
        return group(String(raw, Charsets.UTF_8))
    }

    private class Part(val text: String, val start: Double, val end: Double, val cut: Boolean)

    /** الياباني/الصيني من غير مسافات فالمحرك بيرجّع الدفعة كلها «كلمة» واحدة: نقسمها على الترقيم، والتوقيت بنسبة طول كل جزء (تقريبي) */
    private fun cjkParts(full: String, ws: Double, we: Double): List<Part> {
        if (' ' in full || full.none { it in '\u3040'..'\u9FFF' }) return listOf(Part(full, ws, we, false))
        val clean = full.replace(Regex("([。？！])\\."), "$1")
        val out = ArrayList<String>()
        for (m in Regex("[^。？！?!]+[。？！?!」』）]*|[。？！?!」』）]+").findAll(clean)) {
            var cur = ""
            for (c in m.value.split(Regex("(?<=、)"))) {
                if (cur.isNotEmpty() && cur.length + c.length > 30) { out.add(cur); cur = "" }
                cur += c
            }
            if (cur.isNotEmpty()) out.add(cur)
        }
        if (out.isEmpty()) return listOf(Part(clean, ws, we, false))
        val total = out.sumOf { it.length }.toDouble()
        var done = 0
        return out.mapIndexed { i, t ->
            val from = ws + (we - ws) * (done / total)
            done += t.length
            Part(t, from, ws + (we - ws) * (done / total), i < out.size - 1)
        }
    }

    /** كلمات بتوقيتها ← جمل ترجمة: نهاية جملة، أو سكتة، أو طول زيادة */
    private fun group(raw: String): List<Seg> {
        val out = ArrayList<Seg>()
        val text = StringBuilder()
        var start = 0.0
        var end = 0.0
        var words = 0
        fun cjk(c: Char) = c in '\u3000'..'\u9FFF' || c in '\uFF00'..'\uFFEF'
        fun flush() {
            val t = text.toString().trim()
            if (t.isNotEmpty() && !AsrClean.isHallucination(t)) out.add(Seg(start, end, t))
            text.setLength(0); words = 0
        }
        for (line in raw.split("\n")) {
            if (line.isBlank()) continue
            val a = org.json.JSONArray(line)
            for (i in 0 until a.length()) {
                val w = a.optJSONObject(i) ?: continue
                val full = w.optString("text").replace("\n", " ").trim()
                if (full.isEmpty()) continue
                val fs = w.optDouble("start", end)
                for (p in cjkParts(full, fs, w.optDouble("end", fs))) {
                    val s = p.text
                    val asian = cjk(s.first())
                    val long = if (asian) text.length >= 34 else words >= 14
                    if (words > 0 && (p.start - end > 0.7 || p.end - start > 7.0 || long)) flush()
                    if (words == 0) start = p.start
                    else if (!w.optBoolean("join") && !(asian && text.isNotEmpty() && cjk(text.last()))) text.append(' ')
                    text.append(s); words++; end = p.end
                    if (p.cut || s.last() in ".?!؟。？！") flush()
                }
            }
        }
        flush()
        return out
    }

    private val noteHost = host
    private var trWarned = false
    override fun translate(texts: List<String>, srcLang: String, dialect: String, log: (String) -> Unit): List<String?> {
        val r = TrRouter.translate(texts, srcLang.ifBlank { "auto" }, log, "tgasr")
        val id = TrRouter.chosen("tgasr")
        if (!trWarned && texts.isNotEmpty() && id != "google" && r.all { it.isNullOrBlank() }) {   // (v2359) رسالة واضحة بدل سطر في اللوج بس
            trWarned = true
            noteHost.notice("⚠ " + TrRouter.label(id) + " ما ترجمش (المفتاح أو الحصة أو النت) — غيّر المترجم من إعدادات الترجمة")
        }
        return r
    }

    private fun free() { if (h != 0L) { try { TaLib.nFree(h) } catch (_: Throwable) {}; h = 0L; hPack = "" } }
    override fun onClose() { free(); try { TaLib.nLidFree() } catch (_: Throwable) {} }
}
