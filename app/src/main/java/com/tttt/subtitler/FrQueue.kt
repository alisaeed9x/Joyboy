package com.tttt.subtitler

import android.app.Activity
import android.app.Application
import android.content.Context
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import java.lang.ref.WeakReference
import java.util.Locale
import java.util.WeakHashMap

/**
 * (v2077 — طلب علي) المالك الوحيد لتنزيل المكتبات والملفات الكبيرة والخطوط: طابور واحد بالتتابع (واحد ورا واحد، مش بالتوازي).
 * اللي بيفشل بيتعدّى ويكمّل اللي بعده، وفي آخره بيظهر «فشل» وزرار تحميل تاني (ولو فشل تاني بيظهر ✕ صغير لإخفائه).
 * شريط واحد فوق كل الشاشات: اسم اللي بيتنزّل + حجمه + فاضل كام % + «تم N من M» + بروجرس بار عام واحد.
 * مكتبة يوتيوب (J2V8) دايمًا الأول. ما اتجرّب على جهاز.
 */
object FrQueue {
    private const val WAIT = 0
    private const val RUN = 1
    private const val DONE = 2
    private const val FAIL = 3

    class St(val key: String, val nameAr: String, val estMb: Int, val prio: Int) {
        @Volatile var state = WAIT
        @Volatile var done = 0L
        @Volatile var total = 0L
        @Volatile var tries = 0
        @Volatile var hidden = false
        fun totalBytes(): Long = if (total > 0L) total else estMb * 1024L * 1024L
        fun doneBytes(): Long = if (state == DONE) totalBytes() else minOf(done, totalBytes())
    }

    private val lock = Object()
    private val items = ArrayList<St>()
    private var worker: Thread? = null
    private val main = Handler(Looper.getMainLooper())
    private var app: Application? = null
    private val strips = WeakHashMap<Activity, Strip>()
    @Volatile private var ticking = false

    private fun ar() = try { I18n.code() == "ar" } catch (_: Throwable) { true }
    private fun t(a: String, e: String) = if (ar()) a else e
    private fun mb(b: Long): String = String.format(Locale.US, "%.1f", b / 1048576.0)

    // ───────── التعريف ─────────
    private fun libPrio(id: String) = when (id) { "j2v8" -> 0; "adblockrust" -> 1; "ass" -> 2; "mlkit_translate" -> 3; else -> 4 }

    private fun makeSt(key: String): St? {
        if (key == "fonts") return St(key, "الخطوط الإضافية", 6, 20)
        if (key.startsWith("lib:")) { val l = NativeLibs.byId(key.substring(4)) ?: return null; return St(key, l.nameAr, l.mb, libPrio(l.id)) }
        if (key.startsWith("asset:")) {
            val i = BigAssets.ALL.indexOfFirst { it.name == key.substring(6) }
            if (i < 0) return null
            val a = BigAssets.ALL[i]; return St(key, a.nameAr, a.mb, 10 + i)
        }
        return null
    }

    private fun isReady(c: Context, key: String): Boolean = try {
        if (key == "fonts") FontStore.missing(c) == 0
        else if (key.startsWith("lib:")) NativeLibs.byId(key.substring(4))?.let { NativeLibs.present(c, it) } ?: true
        else if (key.startsWith("asset:")) BigAssets.ALL.firstOrNull { it.name == key.substring(6) }?.let { BigAssets.present(c, it) } ?: true
        else true
    } catch (_: Throwable) { true }

    private fun allKeys(): List<String> =
        NativeLibs.wanted().map { "lib:" + it.id } + BigAssets.wanted().map { "asset:" + it.name } + listOf("fonts")

    // ───────── API ─────────
    fun install(a: Application) {
        if (app != null) return
        app = a
        a.registerActivityLifecycleCallbacks(object : Application.ActivityLifecycleCallbacks {
            override fun onActivityResumed(x: Activity) { try { attach(x) } catch (_: Throwable) {} }
            override fun onActivityPaused(x: Activity) { try { detach(x) } catch (_: Throwable) {} }
            override fun onActivityDestroyed(x: Activity) { try { detach(x) } catch (_: Throwable) {} }
            override fun onActivityCreated(x: Activity, b: Bundle?) {}
            override fun onActivityStarted(x: Activity) {}
            override fun onActivityStopped(x: Activity) {}
            override fun onActivitySaveInstanceState(x: Activity, b: Bundle) {}
        })
    }

    /** كل الناقص (مكتبات + ملفات كبيرة + خطوط). unmeteredOnly = ماينزّلش على الداتا */
    fun start(c: Context, unmeteredOnly: Boolean = false) {
        val ctx = c.applicationContext
        if (unmeteredOnly && metered(ctx)) return
        for (k in allKeys()) add(ctx, k, false)
        kick(ctx)
    }

    /** عنصر واحد (لو ناقص). ماينزّلش تاني لو فشل قبل كده — ده بالزرار بس */
    fun ensure(c: Context, key: String) {
        val ctx = c.applicationContext
        add(ctx, key, false)
        kick(ctx)
    }

    /** إعادة تحميل (زرار المستخدم): بيرجّع الفاشل لدوره ويكمّل */
    fun retry(c: Context, key: String) {
        val ctx = c.applicationContext
        add(ctx, key, true)
        kick(ctx)
    }

    /** مسح ملف عنصر وتنزيله من جديد */
    fun redo(c: Context, key: String) {
        val ctx = c.applicationContext
        try {
            if (key == "fonts") FontStore.reset(ctx)
            else if (key.startsWith("lib:")) NativeLibs.byId(key.substring(4))?.let { NativeLibs.delete(ctx, it) }
            else if (key.startsWith("asset:")) BigAssets.file(ctx, key.substring(6)).delete()
        } catch (_: Throwable) {}
        retry(ctx, key)
    }

    fun isActive(key: String): Boolean = synchronized(lock) { items.any { it.key == key && (it.state == WAIT || it.state == RUN) } }

    /** نسبة اللي نزل من عنصر شغّال أو مستني (0..100) أو -1 لو مش في الطابور */
    fun percentOf(key: String): Int = synchronized(lock) {
        val s = items.firstOrNull { it.key == key && (it.state == WAIT || it.state == RUN) } ?: return@synchronized -1
        val tb = s.totalBytes(); if (tb <= 0L) 0 else (s.doneBytes() * 100L / tb).toInt().coerceIn(0, 100)
    }

    fun isFailed(key: String): Boolean = synchronized(lock) { items.any { it.key == key && it.state == FAIL } }

    /** الفاضل بالميجا لمكتبة/ملف (للرسايل) */
    fun leftMb(key: String): Double = synchronized(lock) {
        val s = items.firstOrNull { it.key == key && it.state != DONE } ?: return@synchronized 0.0
        (s.totalBytes() - s.doneBytes()).coerceAtLeast(0L) / 1048576.0
    }

    /** رسالة جاهزة لصفحة يوتيوب لو المكتبة لسه ما نزلتش: «مكتبة يوتيوب لسه ما نزلتش — فاضل كذا ميجا (كذا%)» */
    fun ytLibMessage(): String {
        val s = synchronized(lock) { items.firstOrNull { it.key == "lib:j2v8" } }
        val tb = s?.totalBytes() ?: (NativeLibs.byId("j2v8")?.mb ?: 7) * 1048576L
        val db = if (s == null) 0L else s.doneBytes()
        val left = (tb - db).coerceAtLeast(0L)
        val pct = if (tb <= 0L) 0 else (db * 100L / tb).toInt()
        return when {
            s != null && s.state == FAIL -> t("⚠ مكتبة يوتيوب فشل تنزيلها. دوس «إعادة المحاولة» تحت أو من الشريط اللي فوق.", "⚠ The YouTube library failed to download. Tap retry below or in the top strip.")
            else -> t("⏳ مكتبة يوتيوب لسه ما نزلتش — فاضل ", "⏳ The YouTube library isn't downloaded yet — ") + mb(left) + t(" ميجا (نزل ", " MB left (") + pct + t("%).\nالصفحة هتشتغل لوحدها أول ما تخلص.", "% done). The page loads by itself when it finishes.")
        }
    }

    private fun metered(c: Context): Boolean = try { (c.getSystemService(Context.CONNECTIVITY_SERVICE) as android.net.ConnectivityManager).isActiveNetworkMetered } catch (_: Throwable) { true }

    private fun add(c: Context, key: String, force: Boolean) {
        synchronized(lock) {
            val ex = items.firstOrNull { it.key == key }
            if (isReady(c, key)) { if (ex != null && ex.state != RUN) items.remove(ex); return }
            if (ex == null) { makeSt(key)?.let { items.add(it) } }
            else if (ex.state == DONE) { ex.state = WAIT; ex.done = 0L; ex.hidden = false }
            else if (ex.state == FAIL && force) { ex.state = WAIT; ex.done = 0L; ex.hidden = false }
        }
    }

    private fun kick(c: Context) {
        synchronized(lock) {
            if (worker?.isAlive == true) return
            worker = Thread { loop(c) }.also { it.isDaemon = true; it.start() }
        }
        ui()
    }

    private fun loop(c: Context) {
        while (true) {
            val st: St? = synchronized(lock) {
                val n = items.filter { it.state == WAIT }.minByOrNull { it.prio }
                if (n == null) worker = null else { n.state = RUN; n.done = 0L }
                n
            }
            if (st == null) return
            ui()
            val ok = try { runOne(c, st) } catch (e: Throwable) { LogStore.err("FrQueue:" + st.key, e); false }
            synchronized(lock) {
                if (ok || isReady(c, st.key)) { st.state = DONE; st.done = st.totalBytes() } else { st.state = FAIL; st.tries++ }
            }
            if (!ok) LogStore.add("⚠ تنزيل " + st.nameAr + " فشل — الطابور كمّل على اللي بعده")
            ui()
        }
    }

    private fun runOne(c: Context, s: St): Boolean {
        if (isReady(c, s.key)) return true
        val prog: (Long, Long) -> Unit = { d, tot -> s.done = d; if (tot > 0L) s.total = tot }
        if (s.key.startsWith("lib:")) { val l = NativeLibs.byId(s.key.substring(4)) ?: return true; return NativeLibs.fetchDirect(c, l, prog) }
        if (s.key.startsWith("asset:")) { val a = BigAssets.ALL.firstOrNull { it.name == s.key.substring(6) } ?: return true; return BigAssets.fetchOne(c, a, prog) }
        if (s.key == "fonts") return FontStore.fetchAll(c) { d, tot -> s.done = d; s.total = tot }
        return true
    }

    // ───────── الشريط ─────────
    private fun sessionAll(): List<St> = synchronized(lock) { ArrayList(items) }

    private fun ui() {
        try { main.post { renderAll() } } catch (_: Throwable) {}
        startTick()
    }

    private fun startTick() {
        if (ticking) return
        ticking = true
        main.postDelayed(object : Runnable {
            override fun run() {
                try { renderAll() } catch (_: Throwable) {}
                val live = synchronized(lock) { items.any { it.state == WAIT || it.state == RUN } }
                if (live || strips.values.any { it.shown }) main.postDelayed(this, 500L) else ticking = false
            }
        }, 500L)
    }

    private fun renderAll() { for (s in ArrayList(strips.values)) try { s.render() } catch (_: Throwable) {} }

    private fun attach(a: Activity) {
        val cn = a.javaClass.name
        if (cn.contains("Player") || strips.containsKey(a)) return
        if (try { DeviceUi.isTv(a) } catch (_: Throwable) { false }) return
        val dv = a.window?.decorView as? ViewGroup ?: return
        val s = Strip(a)
        strips[a] = s
        dv.addView(s.root)   // الـlayoutParams (تحت شريط الحالة) متظبطة جوه Strip
        s.render()
        startTick()
    }

    private fun detach(a: Activity) {
        val s = strips.remove(a) ?: return
        try { (s.root.parent as? ViewGroup)?.removeView(s.root) } catch (_: Throwable) {}
    }

    private class Strip(val a: Activity) {
        val root = LinearLayout(a)
        private val title = TextView(a)
        private val sub = TextView(a)
        private val bar = ProgressBar(a, null, android.R.attr.progressBarStyleHorizontal)
        private val tot = TextView(a)
        private val fails = LinearLayout(a)
        var shown = false

        private fun dp(v: Int) = (v * a.resources.displayMetrics.density).toInt()

        init {
            root.orientation = LinearLayout.VERTICAL
            root.layoutDirection = View.LAYOUT_DIRECTION_RTL
            root.visibility = View.GONE
            root.isClickable = false
            root.elevation = dp(12).toFloat()
            val g = GradientDrawable(); g.setColor(Color.parseColor("#F2161616")); g.setStroke(dp(1), Color.parseColor("#2A2A2A")); g.cornerRadius = dp(14).toFloat()
            root.background = g
            root.setPadding(dp(12), dp(8), dp(12), dp(8))
            val sb = try { val id = a.resources.getIdentifier("status_bar_height", "dimen", "android"); if (id > 0) a.resources.getDimensionPixelSize(id) else 0 } catch (_: Throwable) { 0 }
            val lp = LinearLayout.LayoutParams(-1, -2)
            title.setTextColor(Color.parseColor("#F5F0E7")); title.textSize = 12.5f; title.setTypeface(title.typeface, android.graphics.Typeface.BOLD)
            title.maxLines = 1; title.ellipsize = android.text.TextUtils.TruncateAt.END
            sub.setTextColor(Color.parseColor("#E6D8C5")); sub.textSize = 11.5f
            tot.setTextColor(Color.parseColor("#B8AC9C")); tot.textSize = 11f
            bar.isIndeterminate = false; bar.max = 1000
            bar.progressTintList = android.content.res.ColorStateList.valueOf(Color.parseColor("#E6D8C5"))
            bar.progressBackgroundTintList = android.content.res.ColorStateList.valueOf(Color.parseColor("#2A2A2A"))
            fails.orientation = LinearLayout.VERTICAL
            root.addView(title, lp)
            root.addView(sub, LinearLayout.LayoutParams(-1, -2))
            root.addView(bar, LinearLayout.LayoutParams(-1, dp(6)).apply { topMargin = dp(4); bottomMargin = dp(2) })
            root.addView(tot, LinearLayout.LayoutParams(-1, -2))
            root.addView(fails, LinearLayout.LayoutParams(-1, -2))
            // تحت شريط الحالة + هامش جانبي صغير
            val parentLp = FrameLayout.LayoutParams(-1, -2, Gravity.TOP)
            parentLp.topMargin = sb + dp(2); parentLp.leftMargin = dp(6); parentLp.rightMargin = dp(6)
            root.layoutParams = parentLp
        }

        fun render() {
            val all = sessionAll()
            val live = all.filter { it.state == WAIT || it.state == RUN }
            val failed = all.filter { it.state == FAIL && !it.hidden }
            if (live.isEmpty() && failed.isEmpty()) {
                if (root.visibility != View.GONE) root.visibility = View.GONE
                shown = false
                // الطابور فضي: نشيل المخلّص بس (الفاشل المخفي بيفضل عشان مايتعاد تلقائي) والعدّاد يبدأ من جديد المرة الجاية
                synchronized(lock) { items.removeAll { it.state == DONE } }
                return
            }
            shown = true
            root.visibility = View.VISIBLE
            val session = all.filter { !(it.state == FAIL && it.hidden) }
            val n = session.size
            val doneN = session.count { it.state == DONE }
            val sumTot = session.sumOf { it.totalBytes() }.coerceAtLeast(1L)
            val sumDone = session.sumOf { it.doneBytes() }
            val leftPct = (100L - sumDone * 100L / sumTot).toInt().coerceIn(0, 100)
            val cur = live.firstOrNull { it.state == RUN } ?: live.firstOrNull()
            if (cur != null) {
                val tb = cur.totalBytes()
                val curLeft = (100L - (if (tb <= 0L) 0L else cur.doneBytes() * 100L / tb)).toInt().coerceIn(0, 100)
                title.text = (if (cur.state == RUN) t("⬇ جاري تحميل: ", "⬇ Downloading: ") else t("⏳ مستني دوره: ", "⏳ Waiting: ")) + cur.nameAr
                sub.text = mb(cur.doneBytes()) + t(" من ", " of ") + mb(tb) + t(" ميجا · فاضل ", " MB · ") + curLeft + (if (ar()) "%" else "% left")
                sub.visibility = View.VISIBLE
            } else {
                title.text = t("⚠ في تحميل فشل", "⚠ A download failed")
                sub.visibility = View.GONE
            }
            bar.progress = (1000L - leftPct * 10L).toInt().coerceIn(0, 1000)
            tot.text = t("تم ", "Done ") + doneN + t(" من ", " of ") + n + t(" · الإجمالي فاضل ", " · overall ") + leftPct + (if (ar()) "%" else "% left")
            // الفاشل: رسالة + تحميل تاني + (لو فشل تاني) ✕ صغير
            fails.removeAllViews()
            for (f in failed) {
                val row = LinearLayout(a); row.orientation = LinearLayout.HORIZONTAL; row.gravity = Gravity.CENTER_VERTICAL
                row.setPadding(0, dp(4), 0, 0)
                val msg = TextView(a); msg.setTextColor(Color.parseColor("#E8A07A")); msg.textSize = 11.5f
                msg.text = "⚠ " + f.nameAr + t(" — فشل، تحمّله تاني؟", " — failed, retry?")
                row.addView(msg, LinearLayout.LayoutParams(0, -2, 1f))
                val b = TextView(a); b.text = t("تحميل", "Retry"); b.setTextColor(Color.parseColor("#161616")); b.textSize = 11.5f
                b.setPadding(dp(12), dp(5), dp(12), dp(5))
                val bg = GradientDrawable(); bg.setColor(Color.parseColor("#E6D8C5")); bg.cornerRadius = dp(10).toFloat(); b.background = bg
                b.setOnClickListener { retry(a.applicationContext, f.key) }
                row.addView(b, LinearLayout.LayoutParams(-2, -2).apply { marginStart = dp(8) })
                if (f.tries >= 2) {
                    val x = TextView(a); x.text = "✕"; x.setTextColor(Color.parseColor("#B8AC9C")); x.textSize = 12f
                    x.setPadding(dp(10), dp(4), dp(4), dp(4))
                    x.setOnClickListener { f.hidden = true; renderAll() }
                    row.addView(x, LinearLayout.LayoutParams(-2, -2))
                }
                fails.addView(row, LinearLayout.LayoutParams(-1, -2))
            }
            fails.visibility = if (failed.isEmpty()) View.GONE else View.VISIBLE
        }
    }
}
