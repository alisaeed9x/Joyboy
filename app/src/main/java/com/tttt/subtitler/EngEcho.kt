package com.tttt.subtitler

/**
 * (v1500) S9: محرك تجريبي «إيكو». مخفي: بيظهر في قايمة المحركات بس لما الإعداد المخفي dev_engines = 1 (للمطوّر).
 * مابيلمسش أي حاجة من أي محرك تاني (مفاتيحه/إعداداته/كوتته/قنواته): مفاتيحه وإعداداته في e.echo.* بس.
 * الجلسة فاضية (مابتترجمش ولا بتبعت نت)، وغرضها اختبار إن الفصل شغّال. ما اتجرّبش على جهاز.
 */
object EchoPlug : EnginePlug {
    override val id = "echo"
    override val nameAr = "إيكو (تجريبي)"
    override val icon = "🧪"
    override val modeWav = "e_wav"
    override val modeAac = "e_aac"
    override val modeTxOnly = "e_tx"
    override val caps = EngineCaps(translates = true, transcribeOnly = true)
    override val speedPresets: List<SpeedPreset> = emptyList()
    private const val KEYS = "e.echo.keys"
    override val syncKeyFields = mapOf("keys" to KEYS)   // (v1519) W1: سلك «keys» بيوصل لمساحة إيكو لما تكون الحمولة محددة المحرك
    override val keys = object : EngineKeys {
        override fun all(): List<String> = Cfg.str(KEYS, "").lines().map { it.trim() }.filter { it.length > 10 }
        override fun add(k: String): Boolean {
            if (has(k)) return false
            Cfg.put(KEYS, (all() + k).joinToString("\n")); return true
        }
        override fun summary(): String = "مفاتيح إيكو: " + all().size
    }
    override fun createSession(a: EngineSessionArgs): EngineBackend = EchoSession()
}

/** جلسة إيكو: كل العمليات بلا أثر (لا نت ولا مفاتيح ولا ملفات) */
class EchoSession : EngineBackend {
    override val subs: List<Sub> = emptyList()
    override var paused = false
    override var userPaused = false
    override var keepGoing = false
    override var convDialect = ""
    override var transOnly = false
    override var toneStyle = ""
    override var toneStrength = ""
    override var titleHint = ""
    override var skipIfBaseLang = false
    override var baseSkipped = false
    override var baseLangCode = ""
    override val refiningSegs: List<DoubleArray> = emptyList()
    override val versions: List<TrVersion> = emptyList()
    override fun coveredSec(): Double = 0.0
    override fun pendingCount(): Int = 0
    override fun coverageSegs(): List<DoubleArray> = emptyList()
    override fun pendingSegs(): List<DoubleArray> = emptyList()
    override fun batches(): List<BatchInfo> = emptyList()
    override fun batchRows(): List<Pair<String, Boolean>> = emptyList()
    override fun problems(): List<BatchInfo> = emptyList()
    override fun failedCount(): Int = 0
    override fun fullyDone(): Boolean = true
    override fun chunkOfSec(sec: Double): Int = 0
    override fun chunkStartSec(i: Int): Double = 0.0
    override fun charactersNow(): List<Chr> = emptyList()
    override fun analyzeCharsNow(report: (String) -> Unit, done: (List<Chr>) -> Unit) { done(emptyList()) }
    override fun translateFrom(sec: Double) {}
    override fun translateFromStart() {}
    override fun redoAll(keep: Boolean) {}
    override fun redoFrom(i: Int, keep: Boolean) {}
    override fun redoOnly(i: Int, keep: Boolean) {}
    override fun setDialect(d: String) {}
    override fun adoptDialect(d: String) {}
    override fun applyConf(c: Conf) {}
    override fun saveNow() {}
    override fun stop() {}
    override fun awaitStopped(ms: Long) {}
    override fun reopen(): Boolean = false
    override fun importSubs(l: List<Sub>) {}
    override fun markAllDone(lastEnd: Double) {}
    override fun retryProblems(): Int = 0
    override fun retryFailed() {}
    override fun removeDuplicates(): Int = 0
    override fun saveVersion(name: String, dialect: String) {}
    override fun applyVersion(i: Int): Int = 0
    override fun recap(upToSec: Double, report: (String) -> Unit, done: (String) -> Unit) { done("") }
    override fun rewriteAll(label: String, instruction: String, fromSec: Double, report: (String) -> Unit, done: (Int) -> Unit) { done(0) }
    override fun refineWholeNow(report: (String) -> Unit, done: (Int) -> Unit) { done(0) }
    override fun correctPronounsNow(report: (String) -> Unit, done: (Int) -> Unit) { done(0) }
}
