package com.tttt.subtitler

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import com.devson.nvplayerlite.NvLive

/** (v2146) أزرار مشغّل Lite اللي تخزينها ومنطقها برّه Player.kt. بترجّع false لو الزرار مش بتاعها */
object NvTrActions {
    private fun say(a: Activity, m: String) { Notice.show(a, m, 2200L) }
    private fun pos(): Long = try { NvLive.act?.posNow() ?: 0L } catch (_: Throwable) { 0L }
    private fun seek(ms: Long) { try { NvLive.act?.seekNow(ms) } catch (_: Throwable) {} }
    private fun lineAt(subs: List<Sub>, ms: Long): Sub? = subs.firstOrNull { ms / 1000.0 >= it.start - 0.2 && ms / 1000.0 <= it.end + 0.5 }
    private fun text(s: Sub): String = s.translated.ifBlank { s.original }

    private fun pick(a: Activity, head: String, rows: List<String>, on: (Int) -> Unit) {
        AlertDialog.Builder(a).setTitle(head).setItems(rows.toTypedArray()) { _, i -> on(i) }.setNegativeButton("إغلاق", null).show()
    }

    private fun send(a: Activity, txt: String) {
        val i = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, txt)
        a.startActivity(Intent.createChooser(i, "📤 مشاركة"))
    }

    private fun clip(a: Activity, txt: String) {
        try {
            val cm = a.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
            cm.setPrimaryClip(android.content.ClipData.newPlainText("Joyboy", txt))
            say(a, "📋 اتنسخ")
        } catch (e: Throwable) { LogStore.err("NvTr:clip", e); say(a, "⚠ النسخ فشل — النص كبير") }
    }

    private fun open(a: Activity, uri: String, title: String) {
        a.startActivity(Intent(a, a.javaClass).putExtra("url", uri).putExtra("title", title).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP))
    }

    private fun gotoTime(a: Activity) {
        val et = android.widget.EditText(a).apply { hint = "مثال 1:25:30 أو 12:05" }
        AlertDialog.Builder(a).setTitle("🎯 روح لوقت معيّن").setView(et)
            .setPositiveButton("روح") { _, _ ->
                val p = et.text.toString().trim().split(':').map { it.trim().toLongOrNull() }
                if (p.size in 1..3 && p.all { it != null && it >= 0 }) seek(p.fold(0L) { t, v -> t * 60 + (v ?: 0L) } * 1000L)
                else say(a, "⚠ الوقت مش مفهوم")
            }.setNegativeButton("إلغاء", null).show()
    }

    private fun search(a: Activity, subs: List<Sub>) {
        val et = android.widget.EditText(a).apply { hint = "اكتب كلمة من الترجمة" }
        AlertDialog.Builder(a).setTitle("🔍 ابحث في الترجمة").setView(et)
            .setPositiveButton("دوّر") { _, _ ->
                val q = et.text.toString().trim()
                if (q.isEmpty()) return@setPositiveButton
                val hit = subs.filter { it.translated.contains(q, true) || it.original.contains(q, true) }
                if (hit.isEmpty()) say(a, "مفيش نتايج")
                else pick(a, "🔍 " + hit.size + " نتيجة", hit.map { PlayerLogic.clock((it.start * 1000).toLong()) + "  " + text(it) }) { i -> seek((hit[i].start * 1000).toLong()) }
            }.setNegativeButton("إلغاء", null).show()
    }

    // (v2147) التكرار: حلقة A-B أو الجملة الحالية. بتقف لوحدها لو الفيديو اتغيّر أو المشغّل اتقفل
    private val h = android.os.Handler(android.os.Looper.getMainLooper())
    private var loopSrc = ""; private var abA = -1L; private var abB = -1L
    private var lnA = -1L; private var lnB = -1L; private var lnLeft = 0
    private val tick = object : Runnable {
        override fun run() {
            if (NvLive.act == null || com.devson.nvplayerlite.NvTr.src != loopSrc) { reset(); return }
            val p = pos()
            if (lnLeft > 0) {
                if (p >= lnB) { val (left, back) = LoopLine.onCross(lnLeft); lnLeft = left; if (back) seek(lnA) }
            } else if (abA >= 0 && abB > abA) { if (p >= abB) seek(abA) }
            else return
            h.postDelayed(this, 200L)
        }
    }
    private fun reset() { h.removeCallbacks(tick); abA = -1L; abB = -1L; lnLeft = 0 }
    private fun watch() { h.removeCallbacks(tick); h.post(tick) }
    private fun bind(src: String) { if (loopSrc != src) { reset(); loopSrc = src } }

    private var sleeper: Runnable? = null
    private fun sleep(a: Activity) {
        val mins = listOf(0, 10, 20, 30, 45, 60, 90)
        pick(a, "😴 مؤقت النوم", mins.map { if (it == 0) "إلغاء المؤقت" else "بعد $it دقيقة" }) { i ->
            sleeper?.let { h.removeCallbacks(it) }; sleeper = null
            if (mins[i] == 0) say(a, "المؤقت اتلغى")
            else { val r = Runnable { sleeper = null; try { NvLive.act?.pauseNow() } catch (_: Throwable) {} }; sleeper = r; h.postDelayed(r, mins[i] * 60_000L); say(a, "😴 هيقف بعد " + mins[i] + " دقيقة") }
        }
    }

    private var slowBack: Runnable? = null
    private var slowPrev = 1f
    private fun slow(a: Activity, s: Sub, off: Long) {
        val act = NvLive.act ?: return
        slowBack?.let { h.removeCallbacks(it); act.setSpeedNow(slowPrev) }
        slowPrev = act.speedNow()
        val sp = (slowPrev * 0.65f).coerceIn(0.5f, 1.0f)
        seek((s.start * 1000).toLong() + off); act.setSpeedNow(sp); act.resumeNow()
        val r = Runnable { slowBack = null; NvLive.act?.setSpeedNow(slowPrev) }
        slowBack = r; h.postDelayed(r, ((s.end - s.start) * 1000 / sp).toLong().coerceIn(800L, 20_000L))
    }

    fun offset(vid: String): Long = (Cfg.str("sub_offset_ms:$vid", "0").toLongOrNull() ?: 0L).coerceIn(-10000L, 10000L)

    private fun sync(a: Activity, vid: String) {
        val steps = listOf(-1000L, -250L, 250L, 1000L)
        val now = offset(vid)
        val rows = steps.map { String.format(java.util.Locale.US, "%+.2f ث", it / 1000.0) } + "صفّر"
        pick(a, "⏱ التزامن: " + String.format(java.util.Locale.US, "%+.2f ث", now / 1000.0), rows) { i ->
            val v = if (i < steps.size) (now + steps[i]).coerceIn(-10000L, 10000L) else 0L
            Cfg.put("sub_offset_ms:$vid", v.toString())
            sync(a, vid)
        }
    }

    private fun reader(a: Activity, subs: List<Sub>) {
        val tv = android.widget.TextView(a).apply {
            text = subs.joinToString("\n\n") { PlayerLogic.clock((it.start * 1000).toLong()) + "\n" + text(it) }
            textSize = 17f; setTextIsSelectable(true); setPadding(32, 16, 32, 16)
        }
        AlertDialog.Builder(a).setTitle("📖 وضع القراءة").setView(android.widget.ScrollView(a).apply { addView(tv) }).setNegativeButton("إغلاق", null).show()
    }

    private fun continueList(a: Activity) {
        val l = Recents.loadAll(a.applicationContext)
            .map { it to it.uri.ifBlank { it.url } }
            .filter { (_, ref) -> ref.isNotBlank() && !ref.contains("youtube.com") && !ref.contains("youtu.be") }
            .take(30)
        if (l.isEmpty()) { say(a, "مفيش فيديوهات تتكمّل"); return }
        pick(a, "🕘 أكمل المشاهدة", l.map { (r, _) -> r.title.ifBlank { Recents.titleOf(r.id) } + "\n" + PlayerLogic.clock((r.posSec * 1000).toLong()) }) { i ->
            val (r, ref) = l[i]
            a.startActivity(Intent(a, a.javaClass).putExtra("url", ref).putExtra("title", r.title).putExtra("startms", (r.posSec * 1000).toLong())
                .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP))
        }
    }

    // (v2149) أزرار المحرك: شغّالة على محرك الخلفية بتاع الفيديو
    private val ENGINE_IDS = setOf("batches", "gaps", "save_ver", "compare")

    private fun batches(a: Activity, e: EngineBackend) {
        val l = e.batches()
        if (l.isEmpty()) { say(a, "الباتشات لسه ما اتحسبتش"); return }
        pick(a, "🧱 الباتشات — دوس على واحد تعيد ترجمته", l.map { it.mark + "  " + (it.idx + 1) + " · " + PlayerLogic.clock((it.start * 1000).toLong()) + " ← " + PlayerLogic.clock((it.end * 1000).toLong()) + " · " + it.count + " جملة" }) { i ->
            AlertDialog.Builder(a).setMessage("تعيد ترجمة الباتش " + (l[i].idx + 1) + "؟")
                .setPositiveButton("أعد") { _, _ -> e.redoOnly(l[i].idx, true); say(a, "🔁 الباتش هيتعاد") }.setNegativeButton("إلغاء", null).show()
        }
    }

    private fun compare(a: Activity, e: EngineBackend) {
        val vs = e.versions.toList()
        if (vs.isEmpty()) { say(a, "احفظ نسخة الأول من «💾»"); return }
        val names = listOf("الحالية") + vs.map { "🗂 " + it.name }
        val all = listOf(e.subs.toList()) + vs.map { it.subs }
        pick(a, "⚖️ النسخة الأولى", names) { x ->
            pick(a, "⚖️ النسخة التانية", names) { y ->
                val other = all[y]
                // نفس قاعدة المشغّل الأساسي: الجملة اللي بدايتها في حدود ثانية هي نفسها
                val diff = all[x].mapNotNull { s -> val o = other.firstOrNull { Math.abs(it.start - s.start) <= 1.0 }; if (o == null || o.translated.trim() != s.translated.trim()) s to (o?.translated ?: "—") else null }
                if (diff.isEmpty()) say(a, "مفيش فروق في جمل النسخة الأولى")
                else pick(a, "⚖️ " + diff.size + " فرق", diff.map { (s, o) -> PlayerLogic.clock((s.start * 1000).toLong()) + "  " + s.translated + "\n→ " + o }) { i -> seek((diff[i].first.start * 1000).toLong()) }
            }
        }
    }

    private fun preset(a: Activity) {
        val l = TrPresets.all.filter { it.id != TrPresets.HARD_ID }
        val last = Cfg.str("preset_last", "")
        pick(a, "🧰 بريست الترجمة", l.map { (if (it.id == last) "✓ " else "") + it.icon + " " + it.name }) { i ->
            TrPresets.apply(l[i]); say(a, l[i].name + " — هيتطبّق مع بداية الترجمة الجاية")
        }
    }

    fun run(id: String, a: Activity, src: String, title: String, vid: () -> String, eng: () -> EngineBackend?, subs: () -> List<Sub>): Boolean {
        val app = a.applicationContext
        val off = if (id in setOf("mark_here", "copy_sent", "share_sent", "save_sent", "loop_sent", "slow_sent", "ab_save")) offset(vid()) else 0L
        fun now(): Sub? = lineAt(subs(), pos() - off)
        if (id in ENGINE_IDS) {
            val e = eng()
            if (e == null) { say(a, "دوس «ترجم» الأول — الزرار ده بيشتغل مع المحرك"); return true }
            when (id) {
                "batches" -> batches(a, e)
                "gaps" -> {
                    val n = e.failedCount()
                    if (n == 0 && !e.paused) say(a, "🕳 مفيش مقاطع فاشلة دلوقتي")
                    else { e.retryFailed(); e.paused = false; say(a, "🕳 بحاول في المقاطع الفاشلة (" + n + ")") }
                }
                "save_ver" -> {
                    if (e.subs.isEmpty()) say(a, "مفيش جمل تتحفظ")
                    else { e.saveVersion("يدوي " + java.text.SimpleDateFormat("HH:mm", java.util.Locale.US).format(java.util.Date())); e.saveNow(); say(a, "💾 النسخة اتحفظت") }
                }
                "compare" -> compare(a, e)
            }
            return true
        }
        when (id) {
            "mark_here" -> {
                val ms = pos()
                val label = lineAt(subs(), ms - off)?.let { text(it) }?.take(80)
                VidMarks.add(app, src, VidMarks.Mark(ms, if (label.isNullOrBlank()) "علامة" else label, System.currentTimeMillis()))
                say(a, "🔖 علامة اتحفظت عند " + PlayerLogic.clock(ms))
            }
            "marks" -> {
                val l = VidMarks.all(app, src)
                if (l.isEmpty()) say(a, "مفيش علامات على الفيديو ده")
                else pick(a, "🏷 علامات الفيديو", l.map { PlayerLogic.clock(it.ms) + "  " + it.label }) { i -> seek(l[i].ms) }
            }
            "save_sent" -> {
                val s = now()
                if (s == null || s.original.isBlank()) say(a, "قف على جملة الأول")
                else { SavedLines.add(app, src, title, (s.start * 1000).toLong(), s.original.trim(), s.translated.trim()); say(a, "📌 الجملة اتحفظت") }
            }
            "saved_sents" -> {
                val l = SavedLines.all(app).filter { !Protected.hide(it.title, it.uri, it.uri) }.take(50)
                if (l.isEmpty()) say(a, "مفيش جمل محفوظة")
                else pick(a, "📑 الجمل المحفوظة", l.map { PlayerLogic.clock(it.startMs) + "  " + it.translated.ifBlank { it.original } + "\n" + it.title }) { i ->
                    if (l[i].uri == src) seek(l[i].startMs) else open(a, l[i].uri, l[i].title)
                }
            }
            "watch_later" -> { VidQueue.add(app, src, title); say(a, "🛋 اتحفظ في «شوفها بعدين»") }
            "watchlist" -> {
                val l = VidQueue.all(app).filter { !Protected.hide(it.title, it.uri, it.uri) }
                if (l.isEmpty()) say(a, "القايمة فاضية")
                else pick(a, "🗒 قايمة المشاهدة", l.map { it.title }) { i -> open(a, l[i].uri, l[i].title) }
            }
            "add_list" -> PlayQueueUi.add(a, src, title)
            "list" -> PlayQueueUi.show(a)
            "goto_time" -> gotoTime(a)
            "skip_intro" -> {
                val first = subs().minByOrNull { it.start }
                if (first == null) say(a, "مفيش ترجمة على الفيديو ده")
                else if (pos() >= (first.start * 1000).toLong() - 1500L) say(a, "انت عديت أول جملة خلاص")
                else seek((first.start * 1000).toLong())
            }
            "copy_sent", "share_sent" -> {
                val ms = pos()
                val s = lineAt(subs(), ms - off)
                if (s == null) say(a, "مفيش جملة ظاهرة دلوقتي")
                else { val t = ClipText.build(s.translated, s.original, title, ms); if (id == "share_sent") send(a, t) else clip(a, t) }
            }
            "copy_video" -> {
                val l = subs()
                if (l.isEmpty()) say(a, "مفيش ترجمة على الفيديو ده") else clip(a, l.joinToString("\n") { text(it) })
            }
            "search_tr" -> { val l = subs(); if (l.isEmpty()) say(a, "مفيش ترجمة على الفيديو ده") else search(a, l) }
            "ab_a" -> {
                bind(src); lnLeft = 0
                if (abA >= 0 && abB > abA) { reset(); say(a, "✖ الحلقة اتلغت") }
                else { abA = pos(); abB = -1L; say(a, "🅰 " + PlayerLogic.clock(abA)) }
            }
            "ab_b" -> {
                bind(src); val p = pos()
                if (abA < 0 || p <= abA) say(a, "عيّن نقطة أ الأول")
                else { lnLeft = 0; abB = p; say(a, "🔁 " + PlayerLogic.clock(abA) + " ← " + PlayerLogic.clock(abB) + " · دوس 🅰 تاني للإلغاء"); watch() }
            }
            "ab_save" -> {
                bind(src)
                if (abA < 0 || abB <= abA) say(a, "عيّن أ و ب الأول")
                else {
                    val label = lineAt(subs(), abA - off)?.let { text(it) }?.take(60) ?: "حلقة"
                    VidLoops.add(app, src, VidLoops.Loop(abA, abB, label, System.currentTimeMillis())); say(a, "🧷 الحلقة اتحفظت")
                }
            }
            "ab_saved" -> {
                val l = VidLoops.all(app, src)
                if (l.isEmpty()) say(a, "مفيش حلقات محفوظة للفيديو ده")
                else pick(a, "🎒 حلقاتي المحفوظة", l.map { PlayerLogic.clock(it.a) + " ← " + PlayerLogic.clock(it.b) + "  " + it.label }) { i ->
                    bind(src); lnLeft = 0; abA = l[i].a; abB = l[i].b; seek(abA); watch()
                }
            }
            "loop_sent" -> {
                bind(src)
                if (lnLeft > 0) { lnLeft = 0; say(a, "✖ تكرار الجملة اتلغى") }
                else {
                    val s = now()
                    if (s == null) say(a, "مفيش جملة ظاهرة دلوقتي")
                    else { lnA = (s.start * 1000).toLong() + off; lnB = (s.end * 1000).toLong() + off; lnLeft = LoopLine.REPS; seek(lnA); say(a, "🔁 الجملة هتتكرر " + LoopLine.REPS + " مرات"); watch() }
                }
            }
            "slow_sent" -> { val s = now(); if (s == null) say(a, "قف على جملة الأول") else slow(a, s, off) }
            "sleep" -> sleep(a)
            "rate" -> {
                val key = vid()
                val cur = LibRate.get(app, key)
                pick(a, "⭐ قيّم الفيديو", (0..5).map { (if (it == cur) "✓ " else "") + if (it == 0) "من غير تقييم" else "★".repeat(it) }) { i -> LibRate.set(app, key, i); say(a, "⭐ اتحفظ") }
            }
            "sync" -> sync(a, vid())
            "read_mode" -> { val l = subs(); if (l.isEmpty()) say(a, "مفيش ترجمة على الفيديو ده") else reader(a, l) }
            "cont" -> continueList(a)
            "skip_songs" -> {
                val on = Cfg.str("songskip", "0") != "1"
                Cfg.put("songskip", if (on) "1" else "0")
                say(a, if (on) "🎶 تخطّي الأغاني شغّال (للترجمة المعلّمة الأغاني)" else "🎶 تخطّي الأغاني متوقف")
            }
            "preset" -> preset(a)
            "chars" -> {
                val l = eng()?.charactersNow() ?: ProgressDirs.find(app, vid())?.let { f -> Store(f.parentFile ?: java.io.File(app.filesDir, "progress"), Store.keyFor(vid())).load()?.chars } ?: emptyList()
                if (l.isEmpty()) say(a, "لسه مفيش شخصيات متحددة للفيديو ده")
                else pick(a, "🎭 الشخصيات", l.map { it.name + " — " + it.gender + " · " + it.role }) { }
            }
            "orig_srt" -> {
                val l = subs()
                if (l.none { it.original.isNotBlank() }) say(a, "مفيش نص أصلي محفوظ")
                else clip(a, PlayerLogic.toSrtOriginal(l, offset(vid())))
            }
            else -> return false
        }
        return true
    }
}
