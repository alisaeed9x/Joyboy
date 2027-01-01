package com.tttt.subtitler

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import java.util.concurrent.atomic.AtomicBoolean

/**
 * (v1883 — طلب علي) التحميل الاستباقي لصفوف الريل.
 *
 * «اشتراكاتك» و«فيديوهات القناة» بيتجهّزوا في الخلفية من غير ما يظهروا، وبيتحدّثوا مع كل فيديو،
 * فالكبسولة بتفتح على طول بدل ما تستنى الشبكة. الكاش بيخزّن عناصر [NpItem] بس (مش صفوف ولا لامبدات)
 * عشان مايمسكش شاشة ميتة ولا يسرّب ذاكرة.
 *
 * بيحترم إعداد «واي فاي بس» (`NetGate` + مفتاح `wifi_only`): لو الإعداد شغّال والنت داتا موبايل → مفيش تحميل استباقي خالص.
 */
object RailCache {
    private const val SUBS_FRESH_MS = 90_000L        // الاشتراكات: مش بنعيد الجلب قبل 90 ثانية
    private const val CHAN_FRESH_MS = 10 * 60_000L   // فيديوهات القناة بتتغيّر أبطأ

    @Volatile private var subsItems: List<NpItem>? = null
    @Volatile private var subsAt = 0L
    @Volatile private var subsResponded = false
    private val subsBusy = AtomicBoolean(false)

    @Volatile private var chVid = ""
    @Volatile private var chItems: List<NpItem>? = null
    @Volatile private var chAt = 0L
    private val chBusy = AtomicBoolean(false)

    fun clearSubs() { subsItems = null; subsAt = 0L }

    /** جاهز من الكاش؟ null = لسه مفيش تحميل */
    fun subs(): List<NpItem>? = subsItems
    /** فيديوهات القناة للفيديو ده (null = مش متجهّزة) */
    fun channel(vid: String): List<NpItem>? = if (vid.isNotEmpty() && vid == chVid) chItems else null

    /**
     * (v1883) هل نسمح بتحميل استباقي دلوقتي؟
     * «واي فاي بس» شغّال + النت داتا موبايل = لأ (احترام إعداد موفّر النت).
     * الإعداد مقفول (الافتراضي) = التطبيق مسموح له بالداتا زي أي تحميل تاني فيه.
     */
    fun netOk(ctx: Context): Boolean = try {
        if (NetGate.blocked(ctx)) false
        else {
            val cm = ctx.applicationContext.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
            val n = cm.activeNetwork
            val caps = if (n == null) null else cm.getNetworkCapabilities(n)
            val metered = caps == null || !caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED)
            !(metered && NetGate.enabled(ctx))
        }
    } catch (_: Throwable) { false }

    /** جهّز الاشتراكات في الخلفية. force = تجاهل الحد الزمني. onDone بيتنده على خيط خلفي. */
    fun warmSubs(ctx: Context, force: Boolean = false, onDone: (() -> Unit)? = null) {
        val fresh = subsItems != null && System.currentTimeMillis() - subsAt < SUBS_FRESH_MS
        if (!force && fresh) { onDone?.invoke(); return }
        if (!subsBusy.compareAndSet(false, true)) { onDone?.invoke(); return }
        val app = ctx.applicationContext
        Thread {
            try {
                if (netOk(app)) {
                    val r = try { PlayerRail.subsItemsRaw() } catch (e: Throwable) { LogStore.err("RailCache:subs", e); null }
                    if (r != null) { subsItems = r.first; subsResponded = r.second; subsAt = System.currentTimeMillis() }
                }
            } finally { subsBusy.set(false) }
            try { onDone?.invoke() } catch (_: Throwable) {}
        }.apply { isDaemon = true }.start()
    }

    /** جهّز فيديوهات قناة الفيديو الحالي في الخلفية. */
    fun warmChannel(ctx: Context, vid: String, chUrl: String, force: Boolean = false, onDone: (() -> Unit)? = null) {
        if (vid.isEmpty() || chUrl.isBlank()) { onDone?.invoke(); return }
        val fresh = vid == chVid && chItems != null && System.currentTimeMillis() - chAt < CHAN_FRESH_MS
        if (!force && fresh) { onDone?.invoke(); return }
        if (!chBusy.compareAndSet(false, true)) { onDone?.invoke(); return }
        val app = ctx.applicationContext
        Thread {
            try {
                if (netOk(app)) {
                    val list = try { PlayerRail.channelItems(chUrl) } catch (e: Throwable) { LogStore.err("RailCache:chan", e); emptyList() }
                    if (list.isNotEmpty()) { chVid = vid; chItems = list; chAt = System.currentTimeMillis() }
                }
            } finally { chBusy.set(false) }
            try { onDone?.invoke() } catch (_: Throwable) {}
        }.apply { isDaemon = true }.start()
    }
}

// (ci v1885) إعادة بناء الـAPK بعد ما التشغيل السابق تخطّى خطوة البناء لأنه لقى إن التغيير في ملف CHANGES بس.
