package com.tttt.subtitler

import android.app.Activity
import android.view.View
import android.widget.LinearLayout

/** (v2052) ترتيب بدء التشغيل: اللغة ← الأذونات ← المفتاح ← صفحة التحميلات الأولى، وبعدها باقي النوافذ. */
object Startup {
    @Volatile var pending = false

    private fun t(ar: String, en: String) = if (I18n.code() == "ar") ar else en
    fun langChosen() = Cfg.str("lang_chosen", "") == "1"

    fun finish(a: Activity, after: () -> Unit) {
        val v = a.window.decorView
        v.postDelayed(object : Runnable {
            override fun run() {
                if (a.isFinishing || a.isDestroyed) return
                if (!a.hasWindowFocus()) { v.postDelayed(this, 500L); return }   // فيه نافذة لسه مفتوحة
                if (Cfg.str("fr_page", "") != "1") {
                    Cfg.put("fr_page", "1")
                    try { val pi = a.packageManager.getPackageInfo(a.packageName, 0); if (pi.firstInstallTime == pi.lastUpdateTime) Cfg.put("wn_seen", pi.versionName ?: "") } catch (_: Throwable) {}
                    if (!DeviceUi.isTv(a) && !ready(a)) {
                        try { val th = Themes.current(); ModelCenterUi(a, Ui(a, th), th).show() } catch (e: Throwable) { LogStore.err("Startup:page", e) }
                        v.postDelayed(this, 700L); return
                    }
                }
                pending = false
                after()
            }
        }, 600L)
    }

    private fun ready(a: Activity) = BigAssets.missing(a).isEmpty() && NativeLibs.wanted().all { NativeLibs.present(a, it) } && FontStore.missing(a) == 0

    /** كارت «تحميلات أول تشغيل» في مركز الموديلات — (v2077) الحالة من طابور FrQueue والتنزيل بالتتابع */
    fun card(a: Activity, ui: Ui, th: Theme): View {
        val col = LinearLayout(a).apply { orientation = LinearLayout.VERTICAL; background = ui.box(th.card, th.border, 16); setPadding(ui.dp(12), ui.dp(10), ui.dp(12), ui.dp(10)) }
        fun paint() {
            col.removeAllViews()
            col.addView(ui.text(t("📥 تحميلات أول تشغيل", "📥 First-run downloads"), 14f, th.text, true))
            val ok = t("جاهز ✓", "Ready ✓"); val no = t("ناقص", "Missing"); val bad = t("فشل", "Failed"); val wait = t("مستني دوره", "Queued")
            val keys = ArrayList<String>()
            fun row(key: String, name: String, ready: Boolean) {
                keys.add(key)
                val pct = FrQueue.percentOf(key)
                val st = if (ready) ok else if (FrQueue.isFailed(key)) bad else if (pct >= 0) (if (pct > 0) pct.toString() + "%" else wait) else no
                col.addView(ui.text(name + " — " + st, 12f, th.text))
                col.addView(ui.button(t("🔄 إعادة تحميل", "🔄 Re-download"), false) { FrQueue.redo(a.applicationContext, key); paint() })
            }
            for (x in BigAssets.wanted()) row("asset:" + x.name, t(x.nameAr, x.name), BigAssets.present(a, x))
            for (l in NativeLibs.wanted()) row("lib:" + l.id, t(l.nameAr, l.id), NativeLibs.present(a, l))
            row("fonts", t("الخطوط الإضافية", "Extra fonts"), FontStore.missing(a) == 0)
            col.addView(ui.button(t("🔄 إعادة تحميل الكل", "🔄 Re-download all"), true) { for (k in keys) FrQueue.redo(a.applicationContext, k); paint() })
        }
        paint()
        col.postDelayed(object : Runnable { override fun run() { if (col.isAttachedToWindow) { paint(); col.postDelayed(this, 1500L) } } }, 1500L)
        return col
    }
}
