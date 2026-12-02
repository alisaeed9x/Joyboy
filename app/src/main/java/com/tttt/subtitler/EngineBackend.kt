package com.tttt.subtitler

/**
 * (v541) م0-أ — الواجهة اللي المشغّل (PlayerActivity) بيكلّم بيها «المحرك».
 *
 * النهارده المنفّذ الوحيد هو LocalEngine (بيفوّض كل شيء للمحرك الحقيقي من غير أي منطق).
 * في مرحلة تانية هيتضاف منفّذ بعيد (RemoteEngine) بيقرا من نسخة محلية ويبعت الأوامر للتلفزيون.
 *
 * القائمة اتبنت من الاستخدام الفعلي لـ engine. في Player.kt (grep)، مش من التخمين.
 * (v1495) كل ما المشغّل بيحتاجه من الجلسة (تشغيل · علامات التغيير · عرض الأصل · تنزيل الباتشات) بقى هنا؛ مفيش وصول للمحرك الحقيقي من برّه.
 */
interface EngineBackend {
    val subs: List<Sub>
    var paused: Boolean
    var userPaused: Boolean
    var keepGoing: Boolean
    var convDialect: String
    var transOnly: Boolean
    var toneStyle: String
    var toneStrength: String
    var titleHint: String
    var skipIfBaseLang: Boolean
    var baseSkipped: Boolean
    var baseLangCode: String
    val refiningSegs: List<DoubleArray>
    val versions: List<TrVersion>
    /** (v1573 — بند ١) سبب توقف المحرك المفاجئ (null = مفيش خطأ) — المشغّل بيحوّله لعلامة ⚠ على زرار الترجمة بدل «⏳» الأبدية الصامتة */
    val fatal: String? get() = null

    fun coveredSec(): Double
    fun pendingCount(): Int
    fun coverageSegs(): List<DoubleArray>
    fun pendingSegs(): List<DoubleArray>
    /** (v1081) باتشات اتبعتت ولسه ما رجعتش (خط/نقط زرقا) */
    fun inflightSegs(): List<DoubleArray> = emptyList()
    // (v1115) نقاط حالة المفاتيح جنب عدّاد الجمل — الافتراضي فاضي (الجلسات البعيدة مفيهاش نقط)
    fun keyDots(): String = ""
    /** (v1420) فك صوت أي باتش لسه شغّال على الجهاز؟ (الواجهة بتفرّق بيها بين «النت واقف» و«الفك لسه بيخلص») — الافتراضي false للمحركات اللي مابتفكش صوت محلي */
    fun prepActive(): Boolean = false
    fun batches(): List<BatchInfo>
    fun batchRows(): List<Pair<String, Boolean>>
    fun problems(): List<BatchInfo>
    fun failedCount(): Int
    fun fullyDone(): Boolean
    fun chunkOfSec(sec: Double): Int
    fun chunkStartSec(i: Int): Double
    fun charactersNow(): List<Chr>
    fun analyzeCharsNow(report: (String) -> Unit, done: (List<Chr>) -> Unit)

    fun translateFrom(sec: Double)
    fun translateFromStart()
    fun redoAll(keep: Boolean = true)
    fun redoFrom(i: Int, keep: Boolean = true)
    fun redoOnly(i: Int, keep: Boolean = true)
    fun setDialect(d: String)
    fun adoptDialect(d: String)
    fun applyConf(c: Conf)
    fun saveNow()
    fun stop()
    fun awaitStopped(ms: Long)
    fun reopen(): Boolean
    fun importSubs(l: List<Sub>)
    fun markAllDone(lastEnd: Double)   // (v686)
    fun retryProblems(): Int
    fun retryFailed()
    fun removeDuplicates(): Int

    /**
     * dialect فاضي = نفس الافتراضي القديم (اللهجة الحالية أو «فصحى»).
     */
    fun saveVersion(name: String, dialect: String = "")
    fun applyVersion(i: Int): Int

    fun recap(upToSec: Double, report: (String) -> Unit, done: (String) -> Unit)
    fun rewriteAll(label: String, instruction: String, fromSec: Double, report: (String) -> Unit, done: (Int) -> Unit)
    fun refineWholeNow(report: (String) -> Unit, done: (Int) -> Unit)
    fun correctPronounsNow(report: (String) -> Unit, done: (Int) -> Unit)

    // (v1495) S5: كل اللي المشغّل كان بيطلبه من المحرك الحقيقي بقى هنا — افتراضيات للجلسات البعيدة
    var persistBlocked: Boolean get() = false; set(_) {}
    var onFreshRun: (() -> Unit)? get() = null; set(_) {}
    var origView: Boolean get() = false; set(_) {}
    var imported: Boolean get() = false; set(_) {}
    var markRetro: Boolean get() = false; set(_) {}
    fun markAllApplied() {}
    fun peekSaved(): SavedPeek? = null
    fun durationSec(): Double = 0.0
    fun load(): Double = 0.0
    /** (R2) تشغيل خلفي من غير واجهة + نداء النهاية + سبب الفشل النهائي (BgTranslate) */
    var headless: Boolean get() = false; set(_) {}
    var onFinished: ((Boolean) -> Unit)? get() = null; set(_) {}
    var fatal: String? get() = null; set(_) {}
    fun loadSnapshot(list: List<Sub>) {}
    fun appliedCount(): Int = 0
    fun clearMarks() {}
    fun isApplied(s: Sub): Boolean = false
    fun run() {}
    fun restoreBackup(): Int = 0
    fun toolState(): Pair<String, Float> = Pair("", 0f)
    /** تنزيل صوت الباتشات متاح (جلسة محلية بس) */
    val canExportAudio: Boolean get() = false
    val batchOverlapSec: Double get() = 0.0
    fun exportBatchAudio(onFail: (Int, String) -> Unit, onEach: (Int, Int, Double, Double, ByteArray, String) -> Unit): Int = 0
}

