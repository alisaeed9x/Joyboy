package com.tttt.subtitler

import android.net.TrafficStats
import java.util.Locale
import java.util.concurrent.atomic.AtomicLong

/**
 * عدّاد استهلاك النت — لجلسة التشغيل الحالية بس (من أول ما البرنامج يتفتح؛ بيتصفّر لما العملية تتقفل).
 * - «فيديوهات عادية» (من الجهاز): اللي اترفع لـ المحرك/المترجم + اللي نزل منهم (الباتشات والردود).
 * - «فيديوهات الإنترنت»: نفس الحاجات دي + تحميل الصوت/الفيديو نفسه (قراءة اللينك والتحميل).
 * `online` بيتظبط لما فيديو يتفتح (أو مهمة خلفية تبدأ): true لو الفيديو من لينك.
 */
object NetUse {
    @Volatile var online = false
    private val locUp = AtomicLong(); private val locDown = AtomicLong()
    private val onUp = AtomicLong(); private val onDown = AtomicLong()
    private val mediaDl = AtomicLong()
    @Volatile private var baseRx = -1L
    @Volatile private var baseTx = -1L

    /** نقطة بداية عدّاد النظام الكلي للتطبيق (بيتنده من أول شاشة) */
    @Synchronized fun init() {
        if (baseRx >= 0) return
        val uid = android.os.Process.myUid()
        baseRx = TrafficStats.getUidRxBytes(uid).coerceAtLeast(0L)
        baseTx = TrafficStats.getUidTxBytes(uid).coerceAtLeast(0L)
    }

    /** (v1860 — بند ٢١) فتحة جديدة للبرنامج: عدّاد الجلسة اللي في الشريط السفلي يبدأ من الصفر */
    @Synchronized fun relaunch() {
        baseRx = -1L; baseTx = -1L
        locUp.set(0L); locDown.set(0L); onUp.set(0L); onDown.set(0L); mediaDl.set(0L)
        init()
    }

    /** (v1860 — بند ٢١) نص عدّاد الجلسة للشريط السفلي: «٤٨ ميجا»، ولو فوق جيجا «١٫٢ جيجا» */
    fun sessionText(): String {
        val b = appTotal().let { if (it > 0L) it else grand() }
        if (b < 1048576L) return "٠ ميجا"
        return if (b < 1073741824L) YtAge.digits(String.format(Locale.US, "%.0f", b / 1048576.0)) + " ميجا"
        else YtAge.digits(String.format(Locale.US, "%.1f", b / 1073741824.0)) + " جيجا"
    }

    /** طلب API: up = اللي اترفع، down = الرد */
    fun api(up: Long, down: Long) {
        NetLedger.explicit("طلبات الترجمة", up, down)
        bumpTr(up.coerceAtLeast(0L) + down.coerceAtLeast(0L))   // (v759)
        if (online) { onUp.addAndGet(up); onDown.addAndGet(down) } else { locUp.addAndGet(up); locDown.addAndGet(down) }
        sAdd(sApi, up.coerceAtLeast(0L) + down.coerceAtLeast(0L))   // (v1187)
    }
    fun api(up: Long, reply: String) = api(up, try { reply.toByteArray(Charsets.UTF_8).size.toLong() } catch (_: Throwable) { reply.length.toLong() })
    /** تحميل صوت/فيديو من لينك (دايمًا بيتحسب على فيديوهات الإنترنت) */
    fun media(n: Long) { if (n > 0) { mediaDl.addAndGet(n); NetLedger.explicit("تحميل", 0L, n); bumpTr(n) } }

    // (v759) عدّاد استهلاك الترجمة اللي بيظهر في الريموت: «الفيديو ده» (بيتصفّر لما فيديو يتفتح) و«النهارده» (بيتحفظ ويتصفّر مع تغيّر اليوم)
    private val vidTr = AtomicLong()
    private val dayTr = AtomicLong()
    @Volatile private var dayKey = ""
    @Volatile private var daySavedAt = 0L
    private fun todayKey(): String = java.text.SimpleDateFormat("yyyy-MM-dd", Locale.US).format(java.util.Date())
    @Synchronized private fun rollDay() {
        val t = todayKey()
        if (t == dayKey) return
        dayKey = t
        val saved = try { if (Cfg.str("netuse_day", "") == t) (Cfg.str("netuse_day_b", "0").toLongOrNull() ?: 0L) else 0L } catch (_: Throwable) { 0L }
        dayTr.set(saved)
    }
    private fun bumpTr(n: Long) {
        if (n <= 0L) return
        rollDay(); vidTr.addAndGet(n); dayTr.addAndGet(n)
        val now = System.currentTimeMillis()
        if (now - daySavedAt > 5000L) { daySavedAt = now; saveDay() }
    }
    fun saveDay() { try { Cfg.put("netuse_day", dayKey); Cfg.put("netuse_day_b", dayTr.get().toString()) } catch (_: Throwable) {} }
    fun videoReset() { vidTr.set(0L) }
    fun trVideo(): Long = vidTr.get()
    fun trToday(): Long { rollDay(); return dayTr.get() }

    fun localTotal() = locUp.get() + locDown.get()
    fun onlineTotal() = onUp.get() + onDown.get() + mediaDl.get()
    fun grand() = localTotal() + onlineTotal()
    fun localUp() = locUp.get(); fun localDown() = locDown.get()
    fun onlineUp() = onUp.get(); fun onlineDown() = onDown.get(); fun mediaDown() = mediaDl.get()

    /** إجمالي التطبيق كله من النظام (بيشمل تشغيل الفيديو الأونلاين نفسه) من وقت فتح البرنامج */
    fun appTotal(): Long {
        if (baseRx < 0) return -1L
        val uid = android.os.Process.myUid()
        val rx = TrafficStats.getUidRxBytes(uid); val tx = TrafficStats.getUidTxBytes(uid)
        if (rx < 0 || tx < 0) return -1L
        return (rx - baseRx).coerceAtLeast(0L) + (tx - baseTx).coerceAtLeast(0L)
    }

    // (v1187) عدّاد جلسة الفيديو (جوه المشغّل): النت اللي الفيديو ده نفسه بيسحبه بس — مالوش علاقة بالعدّاد الكلي ولا بأي مهمة تانية (ترجمة خلفية / تحميل).
    //  ١) الستريمنج: TransferListener على مصادر بيانات المشغّل (streamed). ٢) طلبات الترجمة + تحميل صوت الفيديو (api/mediaV) — بس من الخيوط اللي اتولدت من خيوط المشغّل:
    //  الخيط بيشيل «رقم جلسة» بيورّثه لأي خيط بيعمله (InheritableThreadLocal)؛ BgTranslate بيشيله (unbindThread) فمهامه ما بتتحسبش.
    private val sStream = AtomicLong(); private val sApi = AtomicLong(); private val sAudio = AtomicLong()
    @Volatile private var sId = 0L
    private val sTag = InheritableThreadLocal<Long>()
    @Synchronized fun sessionReset() { sId++; sStream.set(0L); sApi.set(0L); sAudio.set(0L); sTag.set(sId) }
    fun bindThread() { if (sId > 0L) sTag.set(sId) }
    fun unbindThread() { try { sTag.remove() } catch (_: Throwable) {} }
    private fun mine(): Boolean = sId > 0L && sTag.get() == sId
    private fun sAdd(c: AtomicLong, n: Long) { if (n > 0L && mine()) c.addAndGet(n) }
    /** بايتات الستريمنج من شبكة مصادر المشغّل (من الـTransferListener) */
    fun streamed(n: Long) { if (n > 0L && sId > 0L) sStream.addAndGet(n) }
    /** تحميل صوت/فيديو الفيديو ده للترجمة (AudioIO) — زي media بس بيتحسب على الجلسة */
    fun mediaV(n: Long) { media(n); sAdd(sAudio, n) }
    fun sessStream(): Long = sStream.get()
    fun sessApi(): Long = sApi.get()
    fun sessAudio(): Long = sAudio.get()
    fun sessTotal(): Long = sStream.get() + sApi.get() + sAudio.get()
    fun sessionLine(): String = "📶 " + fmt(sessTotal())
    fun sessionReport(): String {
        val sb = StringBuilder("📶 استهلاك النت — الفيديو ده بس\n(بيبدأ من الصفر مع كل فيديو يتفتح في المشغّل، ومابيحسبش أي مهمة تانية في الخلفية)\n\n")
        sb.append("الإجمالي: ").append(fmt(sessTotal())).append("\n\n")
        sb.append("▶ تشغيل الفيديو (ستريمنج): ").append(fmt(sessStream())).append('\n')
        sb.append("🌐 طلبات الترجمة: ").append(fmt(sessApi())).append('\n')
        sb.append("🔗 تحميل الصوت للترجمة: ").append(fmt(sessAudio()))
        return sb.toString()
    }

    fun fmt(b: Long): String = when {
        b < 1024L -> "$b ب"
        b < 1024L * 1024 -> String.format(Locale.US, "%.0f ك.ب", b / 1024.0)
        b < 1024L * 1024 * 1024 -> String.format(Locale.US, "%.1f م.ب", b / 1048576.0)
        else -> String.format(Locale.US, "%.2f ج.ب", b / 1073741824.0)
    }
    fun report(): String {
        val sb = StringBuilder("📶 استهلاك النت (من ساعة ما فتحت البرنامج)\n\n")
        sb.append("📁 فيديوهات عادية (من الجهاز): ").append(fmt(localTotal())).append('\n')
        sb.append("   رفع: ").append(fmt(localUp())).append("  ·  نزول: ").append(fmt(localDown())).append("\n\n")
        sb.append("🔗 فيديوهات الإنترنت: ").append(fmt(onlineTotal())).append('\n')
        sb.append("   رفع: ").append(fmt(onlineUp())).append("  ·  نزول: ").append(fmt(onlineDown())).append('\n')
        sb.append("   تحميل الفيديو/الصوت: ").append(fmt(mediaDown())).append("\n\n")
        sb.append("المجموع المحسوب: ").append(fmt(grand())).append('\n')
        val app = appTotal()
        if (app >= 0) sb.append("إجمالي التطبيق كله (من النظام، بيشمل مشاهدة الأونلاين): ").append(fmt(app))
        return sb.toString()
    }
}
