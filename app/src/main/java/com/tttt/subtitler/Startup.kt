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
                    try { Cfg.put("wn_seen", a.packageManager.getPackageInfo(a.packageName, 0).versionName ?: "") } catch (_: Throwable) {}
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

    private fun ready(a: Activity) = BigAssets.missing(a).isEmpty() && NativeLibs.ALL.all { NativeLibs.present(a, it) } && FontStore.missing(a) == 0

    /** كارت «تحميلات أول تشغيل» في مركز الموديلات */
    fun card(a: Activity, ui: Ui, th: Theme): View {
        val col = LinearLayout(a).apply { orientation = LinearLayout.VERTICAL; background = ui.box(th.card, th.border, 16); setPadding(ui.dp(12), ui.dp(10), ui.dp(12), ui.dp(10)) }
        fun paint() {
            col.removeAllViews()
            col.addView(ui.text(t("📥 تحميلات أول تشغيل", "📥 First-run downloads"), 14f, th.text, true))
            fun row(name: String, state: String, again: () -> Unit) {
                col.addView(ui.text(name + " — " + state, 12f, th.text))
                col.addView(ui.button(t("🔄 إعادة تحميل", "🔄 Re-download"), false) { again(); paint() })
            }
            val ok = t("جاهز ✓", "Ready ✓"); val run = t("بيتنزّل…", "Downloading…"); val no = t("ناقص", "Missing")
            val redo = ArrayList<() -> Unit>()
            for (x in BigAssets.ALL) {
                val f = { BigAssets.file(a, x.name).delete(); BigAssets.downloadMissing(a.applicationContext) }
                redo.add(f)
                val st = BigAssets.status(a, x)
                row(t(x.nameAr, x.name), if (st == 0) ok else if (st == 1) run else no, f)
            }
            for (l in NativeLibs.ALL) {
                val f = { NativeLibs.delete(a, l); if (!NativeLibs.present(a, l)) NativeLibs.download(a, l) }
                redo.add(f)
                val st = NativeLibs.status(a, l)
                row(t(l.nameAr, l.id), if (st == 0) ok else if (st == 1) run else no, f)
            }
            val fonts = { FontStore.reset(a); FontStore.sync(a.applicationContext) }
            redo.add(fonts)
            val fm = FontStore.missing(a)
            row(t("الخطوط الإضافية", "Extra fonts"), if (fm == 0) ok else no + " " + fm, fonts)
            if (I18n.code() != "ar") {
                val (done, all) = I18n.packProgress(a)
                val f = { I18n.prefetch(a.applicationContext) }
                redo.add(f)
                row("English interface pack", "$done / $all", f)
            }
            col.addView(ui.button(t("🔄 إعادة تحميل الكل", "🔄 Re-download all"), true) { for (f in redo) f(); paint() })
        }
        paint()
        col.postDelayed(object : Runnable { override fun run() { if (col.isAttachedToWindow) { paint(); col.postDelayed(this, 3000L) } } }, 3000L)
        return col
    }
}
