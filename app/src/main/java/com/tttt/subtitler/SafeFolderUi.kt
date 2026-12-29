package com.tttt.subtitler

import android.app.Activity
import android.app.Dialog
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.ScrollView

/**
 * (v2119 — طلب علي) شاشة الفولدر الآمن — بتتفتح بعد الرقم السري بس (VaultHold ← VaultPin ← afterPin).
 * جواها: (1) الفيديوهات المحلية المنقولة (تشغيل · رجّعه مكانه · مسح) (2) المحمي من آخر المشاهدات والسجل (افتح · مش محمي)
 * (3) «احمِ فيديو» يدوي من آخر المشاهدات. مفيش بلور ولا طلب رقم تاني جوه المشغّل (قرار علي).
 */
object SafeFolderUi {
    /** بعد الرقم الصح: لو فيه جلسة محفوظة للأحمر نسأل (فولدر آمن / استرجاع)، وإلا الفولدر الآمن على طول */
    fun afterPin(act: Activity, sessionAvail: Boolean, restore: () -> Unit) {
        if (!Design.isNeo()) return afterPinClassic(act, sessionAvail, restore)
        if (!sessionAvail) { open(act); return }
        try {
            val th = Themes.current(); val ui = Ui(act, th)
            val d = Dialog(act); Glass.unify(d); d.requestWindowFeature(android.view.Window.FEATURE_NO_TITLE)
            JoyFx.hook(d.window)
            val box = LinearLayout(act).apply {
                orientation = LinearLayout.VERTICAL; layoutDirection = com.tttt.subtitler.I18n.pageDir
                setPadding(ui.dp(16), ui.dp(16), ui.dp(16), ui.dp(16))
                background = JbUi.sheetBg(th, act.resources.displayMetrics.density)
            }
            box.addView(JbUi.handle(act, th, box, true) { d.dismiss() }, LinearLayout.LayoutParams(-1, ui.dp(24)))
            box.addView(ui.text("🔒 اختار", 20f, th.text, true), LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = ui.dp(10) })
            box.addView(ui.button("📂 الفولدر الآمن (${try { SafeFolder.list(act).size } catch (_: Throwable) { 0 }})", true) { d.dismiss(); open(act) }, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = ui.dp(8) })
            box.addView(ui.button("↩ استرجاع آخر جلسة قبل الأحمر", false) { d.dismiss(); restore() }, LinearLayout.LayoutParams(-1, -2))
            Glass.restyle(box); d.setContentView(box)
            d.window?.apply {
                setBackgroundDrawable(ColorDrawable(0))
                setLayout(-1, -2)
                setGravity(Gravity.BOTTOM)
                try { setFlags(WindowManager.LayoutParams.FLAG_SECURE, WindowManager.LayoutParams.FLAG_SECURE) } catch (_: Throwable) {}
            }
            d.show()
        } catch (e: Throwable) { LogStore.err("SafeUi:after", e); open(act) }
    }

    fun open(act: Activity) {
        if (!Design.isNeo()) return openClassic(act)
        try {
            val th = Themes.current(); val ui = Ui(act, th)
            val d = Dialog(act); Glass.unify(d); d.requestWindowFeature(android.view.Window.FEATURE_NO_TITLE)
            JoyFx.hook(d.window)
            val box = LinearLayout(act).apply {
                orientation = LinearLayout.VERTICAL; layoutDirection = com.tttt.subtitler.I18n.pageDir
                setPadding(ui.dp(14), ui.dp(12), ui.dp(14), ui.dp(14))
                background = JbUi.sheetBg(th, act.resources.displayMetrics.density)
            }
            val head = LinearLayout(act).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; layoutDirection = com.tttt.subtitler.I18n.pageDir }
            head.addView(ui.text("📂 الفولدر الآمن", 16f, th.text, true), LinearLayout.LayoutParams(0, -2, 1f))
            val x = ui.text("✕", 18f, th.muted, true).apply { setPadding(ui.dp(12), ui.dp(4), ui.dp(4), ui.dp(4)); isClickable = true }
            Glass.pressable(x); x.setOnClickListener { d.dismiss() }
            head.addView(x, LinearLayout.LayoutParams(-2, -2))
            box.addView(JbUi.handle(act, th, box, true) { d.dismiss() }, LinearLayout.LayoutParams(-1, ui.dp(24)))
            box.addView(head, LinearLayout.LayoutParams(-1, -2))
            val body = LinearLayout(act).apply { orientation = LinearLayout.VERTICAL; layoutDirection = com.tttt.subtitler.I18n.pageDir }
            val sv = ScrollView(act).apply { addView(body) }
            box.addView(sv, LinearLayout.LayoutParams(-1, 0, 1f))
            var picker = false

            fun lp() = LinearLayout.LayoutParams(-1, -2).apply { topMargin = ui.dp(6) }
            fun section(t: String) { body.addView(ui.text(t, 13f, th.muted, true).apply { setPadding(0, ui.dp(14), 0, 0) }, lp()) }
            fun empty(t: String) { body.addView(ui.text(t, 12f, th.muted, false), lp()) }
            fun row(title: String, meta: String, btns: List<Pair<String, () -> Unit>>) {
                val c = LinearLayout(act).apply {
                    orientation = LinearLayout.VERTICAL; layoutDirection = com.tttt.subtitler.I18n.pageDir
                    setPadding(ui.dp(12), ui.dp(10), ui.dp(12), ui.dp(10)); background = JbUi.surface(th, ui.dp(17).toFloat(), act.resources.displayMetrics.density)
                }
                c.addView(ui.text(title.ifBlank { "—" }, 13f, th.text, true).apply { maxLines = 2; ellipsize = android.text.TextUtils.TruncateAt.END })
                if (meta.isNotEmpty()) c.addView(ui.text(meta, 11f, th.muted, false))
                // الأساسي بعرض الكارت، والباقي تحته بالتساوي
                btns.firstOrNull()?.let { (t, f) -> c.addView(JbUi.action(act, ui, th, t, true) { f() }, lp()) }
                if (btns.size > 1) c.addView(JbUi.cols(act, ui, btns.drop(1).map { (t, f) -> JbUi.action(act, ui, th, t, false) { f() } }), lp())
                body.addView(c, lp())
            }

            lateinit var render: () -> Unit
            render = {
                body.removeAllViews()
                body.addView(ui.text(try { ProtLists.info() } catch (_: Throwable) { "" }, 11f, th.muted, false))

                section("🎬 فيديوهات محلية منقولة")
                val items = try { SafeFolder.list(act) } catch (_: Throwable) { emptyList() }
                if (items.isEmpty()) empty(if (SafeFolder.canMove()) "مفيش فيديوهات منقولة" else "النقل التلقائي محتاج إذن «كل الملفات» (إعدادات التطبيق) — من غيره المخالف بيتخبّى من المكتبة بس")
                for (it in items) row(it.name, VideoLib.fmtSize(it.size), listOf(
                    "▶ تشغيل" to {
                        try { d.dismiss(); Links.open(act, Uri.fromFile(SafeFolder.fileOf(act, it)).toString(), Links.VIDEO, "🔒") } catch (e: Throwable) { LogStore.err("SafeUi:play", e) }
                    },
                    "↩ رجّعه" to {
                        Thread {
                            val ok = SafeFolder.restore(act, it)
                            act.runOnUiThread { try { Notice.show(act, if (ok) "✓ اتحط في مكانه" else "ما قدرتش أرجّعه", 2200L) } catch (_: Throwable) {}; render() }
                        }.start()
                    },
                    "🗑 امسح" to { SafeFolder.delete(act, it); render() }))

                section("🕘 محمي من آخر المشاهدات والسجل")
                val rec = try { (Recents.load(act) ?: emptyList()).filter { Protected.check(it.title.ifBlank { Recents.titleOf(it.id) }, it.url, it.uri, it.id) }.sortedByDescending { it.ts }.take(50) } catch (_: Throwable) { emptyList<Recent>() }
                if (rec.isEmpty()) empty("مفيش")
                for (r in rec) row(r.title.ifBlank { Recents.titleOf(r.id) }, "", listOf(
                    "▶ افتح" to {
                        try {
                            d.dismiss()
                            val yid = Recents.ytIdOf(r)
                            val target = if (yid != null) "https://www.youtube.com/watch?v=$yid" else if (r.uri.isNotEmpty()) r.uri else r.url
                            Links.open(act, target, Links.VIDEO, "🔒")
                        } catch (e: Throwable) { LogStore.err("SafeUi:open", e) }
                    },
                    "✅ مش محمي" to { Protected.setManualFor(r.id, r.url, r.uri, false); render() }))

                section("➕ احمِ فيديو يدويًا")
                body.addView(ui.button(if (picker) "▲ اقفل القايمة" else "▼ اختار من آخر المشاهدات", false) { picker = !picker; render() }, lp())
                if (picker) {
                    val vis = try { Recents.merged(act, 40) } catch (_: Throwable) { emptyList<Recent>() }
                    if (vis.isEmpty()) empty("مفيش فيديوهات ظاهرة")
                    for (r in vis) row(r.title.ifBlank { Recents.titleOf(r.id) }, "", listOf("🔒 احميه" to { Protected.setManualFor(r.id, r.url, r.uri, true); try { Notice.show(act, "✓ اتحمى وهيتخبّى", 1800L) } catch (_: Throwable) {}; render() }))
                }
            }

            Glass.restyle(box); d.setContentView(box)
            d.window?.apply {
                setBackgroundDrawable(ColorDrawable(0))
                setLayout(-1, (act.resources.displayMetrics.heightPixels * 0.86f).toInt())
                setGravity(Gravity.BOTTOM)
                try { setFlags(WindowManager.LayoutParams.FLAG_SECURE, WindowManager.LayoutParams.FLAG_SECURE) } catch (_: Throwable) {}
            }
            render()
            d.show()
        } catch (e: Throwable) { LogStore.err("SafeUi:open", e) }
    }

    // ── الشكل القديم (قبل v2299) — ممنوع يتعدّل ──
    private fun openClassic(act: Activity) {
        try {
            val th = Themes.current(); val ui = Ui(act, th)
            val d = Dialog(act); Glass.unify(d); d.requestWindowFeature(android.view.Window.FEATURE_NO_TITLE)
            val box = LinearLayout(act).apply {
                orientation = LinearLayout.VERTICAL; layoutDirection = com.tttt.subtitler.I18n.pageDir
                setPadding(ui.dp(14), ui.dp(12), ui.dp(14), ui.dp(14))
                background = GradientDrawable().apply { setColor(th.surface); cornerRadius = ui.dp(24).toFloat(); setStroke(ui.dp(1), th.border) }
            }
            val head = LinearLayout(act).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; layoutDirection = com.tttt.subtitler.I18n.pageDir }
            head.addView(ui.text("📂 الفولدر الآمن", 16f, th.text, true), LinearLayout.LayoutParams(0, -2, 1f))
            val x = ui.text("✕", 18f, th.muted, true).apply { setPadding(ui.dp(12), ui.dp(4), ui.dp(4), ui.dp(4)); isClickable = true }
            Glass.pressable(x); x.setOnClickListener { d.dismiss() }
            head.addView(x, LinearLayout.LayoutParams(-2, -2))
            box.addView(head, LinearLayout.LayoutParams(-1, -2))
            val body = LinearLayout(act).apply { orientation = LinearLayout.VERTICAL; layoutDirection = com.tttt.subtitler.I18n.pageDir }
            val sv = ScrollView(act).apply { addView(body) }
            box.addView(sv, LinearLayout.LayoutParams(-1, 0, 1f))
            var picker = false

            fun lp() = LinearLayout.LayoutParams(-1, -2).apply { topMargin = ui.dp(6) }
            fun section(t: String) { body.addView(ui.text(t, 13.5f, th.primary, true).apply { setPadding(0, ui.dp(12), 0, ui.dp(2)) }, lp()) }
            fun empty(t: String) { body.addView(ui.text(t, 12f, th.muted, false), lp()) }
            fun row(title: String, meta: String, btns: List<Pair<String, () -> Unit>>) {
                val c = LinearLayout(act).apply {
                    orientation = LinearLayout.VERTICAL; layoutDirection = com.tttt.subtitler.I18n.pageDir
                    setPadding(ui.dp(10), ui.dp(8), ui.dp(10), ui.dp(8)); background = ui.box(th.card, th.border, 14)
                }
                c.addView(ui.text(title.ifBlank { "—" }, 13f, th.text, true).apply { maxLines = 2; ellipsize = android.text.TextUtils.TruncateAt.END })
                if (meta.isNotEmpty()) c.addView(ui.text(meta, 11f, th.muted, false))
                val br = LinearLayout(act).apply { orientation = LinearLayout.HORIZONTAL; layoutDirection = com.tttt.subtitler.I18n.pageDir }
                for ((t, f) in btns) br.addView(ui.button(t, false) { f() }, LinearLayout.LayoutParams(0, -2, 1f).apply { setMargins(ui.dp(2), ui.dp(6), ui.dp(2), 0) })
                c.addView(br, LinearLayout.LayoutParams(-1, -2))
                body.addView(c, lp())
            }

            lateinit var render: () -> Unit
            render = {
                body.removeAllViews()
                body.addView(ui.text(try { ProtLists.info() } catch (_: Throwable) { "" }, 11f, th.muted, false))

                section("🎬 فيديوهات محلية منقولة")
                val items = try { SafeFolder.list(act) } catch (_: Throwable) { emptyList() }
                if (items.isEmpty()) empty(if (SafeFolder.canMove()) "مفيش فيديوهات منقولة" else "النقل التلقائي محتاج إذن «كل الملفات» (إعدادات التطبيق) — من غيره المخالف بيتخبّى من المكتبة بس")
                for (it in items) row(it.name, VideoLib.fmtSize(it.size), listOf(
                    "▶ تشغيل" to {
                        try { d.dismiss(); Links.open(act, Uri.fromFile(SafeFolder.fileOf(act, it)).toString(), Links.VIDEO, "🔒") } catch (e: Throwable) { LogStore.err("SafeUi:play", e) }
                    },
                    "↩ رجّعه" to {
                        Thread {
                            val ok = SafeFolder.restore(act, it)
                            act.runOnUiThread { try { Notice.show(act, if (ok) "✓ اتحط في مكانه" else "ما قدرتش أرجّعه", 2200L) } catch (_: Throwable) {}; render() }
                        }.start()
                    },
                    "🗑 امسح" to { SafeFolder.delete(act, it); render() }))

                section("🕘 محمي من آخر المشاهدات والسجل")
                val rec = try { (Recents.load(act) ?: emptyList()).filter { Protected.check(it.title.ifBlank { Recents.titleOf(it.id) }, it.url, it.uri, it.id) }.sortedByDescending { it.ts }.take(50) } catch (_: Throwable) { emptyList<Recent>() }
                if (rec.isEmpty()) empty("مفيش")
                for (r in rec) row(r.title.ifBlank { Recents.titleOf(r.id) }, "", listOf(
                    "▶ افتح" to {
                        try {
                            d.dismiss()
                            val yid = Recents.ytIdOf(r)
                            val target = if (yid != null) "https://www.youtube.com/watch?v=$yid" else if (r.uri.isNotEmpty()) r.uri else r.url
                            Links.open(act, target, Links.VIDEO, "🔒")
                        } catch (e: Throwable) { LogStore.err("SafeUi:open", e) }
                    },
                    "✅ مش محمي" to { Protected.setManualFor(r.id, r.url, r.uri, false); render() }))

                section("➕ احمِ فيديو يدويًا")
                body.addView(ui.button(if (picker) "▲ اقفل القايمة" else "▼ اختار من آخر المشاهدات", false) { picker = !picker; render() }, lp())
                if (picker) {
                    val vis = try { Recents.merged(act, 40) } catch (_: Throwable) { emptyList<Recent>() }
                    if (vis.isEmpty()) empty("مفيش فيديوهات ظاهرة")
                    for (r in vis) row(r.title.ifBlank { Recents.titleOf(r.id) }, "", listOf("🔒 احميه" to { Protected.setManualFor(r.id, r.url, r.uri, true); try { Notice.show(act, "✓ اتحمى وهيتخبّى", 1800L) } catch (_: Throwable) {}; render() }))
                }
            }

            Glass.restyle(box); d.setContentView(box)
            d.window?.apply {
                setBackgroundDrawable(ColorDrawable(0))
                setLayout(minOf(act.resources.displayMetrics.widthPixels - ui.dp(24), ui.dp(380)), (act.resources.displayMetrics.heightPixels * 0.82f).toInt())
                setGravity(Gravity.CENTER)
                try { setFlags(WindowManager.LayoutParams.FLAG_SECURE, WindowManager.LayoutParams.FLAG_SECURE) } catch (_: Throwable) {}
            }
            render()
            d.show()
        } catch (e: Throwable) { LogStore.err("SafeUi:open", e) }
    }

    private fun afterPinClassic(act: Activity, sessionAvail: Boolean, restore: () -> Unit) {
        if (!sessionAvail) { openClassic(act); return }
        try {
            val th = Themes.current(); val ui = Ui(act, th)
            val d = Dialog(act); Glass.unify(d); d.requestWindowFeature(android.view.Window.FEATURE_NO_TITLE)
            val box = LinearLayout(act).apply {
                orientation = LinearLayout.VERTICAL; layoutDirection = com.tttt.subtitler.I18n.pageDir
                setPadding(ui.dp(16), ui.dp(16), ui.dp(16), ui.dp(16))
                background = GradientDrawable().apply { setColor(th.surface); cornerRadius = ui.dp(24).toFloat(); setStroke(ui.dp(1), th.border) }
            }
            box.addView(ui.text("🔒 اختار", 16f, th.text, true), LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = ui.dp(10) })
            box.addView(ui.button("📂 الفولدر الآمن (${try { SafeFolder.list(act).size } catch (_: Throwable) { 0 }})", true) { d.dismiss(); openClassic(act) }, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = ui.dp(8) })
            box.addView(ui.button("↩ استرجاع آخر جلسة قبل الأحمر", false) { d.dismiss(); restore() }, LinearLayout.LayoutParams(-1, -2))
            Glass.restyle(box); d.setContentView(box)
            d.window?.apply {
                setBackgroundDrawable(ColorDrawable(0))
                setLayout(minOf(act.resources.displayMetrics.widthPixels - ui.dp(32), ui.dp(340)), -2)
                setGravity(Gravity.CENTER)
                try { setFlags(WindowManager.LayoutParams.FLAG_SECURE, WindowManager.LayoutParams.FLAG_SECURE) } catch (_: Throwable) {}
            }
            d.show()
        } catch (e: Throwable) { LogStore.err("SafeUi:after", e); openClassic(act) }
    }
}
