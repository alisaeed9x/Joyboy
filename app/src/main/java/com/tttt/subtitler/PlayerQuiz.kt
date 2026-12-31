@file:OptIn(UnstableApi::class)
package com.tttt.subtitler

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.view.GestureDetector
import android.view.MotionEvent
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.OpenableColumns
import android.view.Gravity
import android.view.SurfaceView
import android.view.View
import android.view.WindowManager
import android.webkit.*
import android.widget.*
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.Tracks
import androidx.media3.common.VideoSize
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.SeekParameters
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import java.io.File
import com.bumptech.glide.Glide
import android.content.pm.ActivityInfo
import android.view.ViewGroup
import android.app.PictureInPictureParams
import android.content.res.Configuration
import android.os.Build
import android.util.Rational

// (v2377) اتفصل من Player.kt من غير تغيير في السلوك: الاختبارات والتمارين

// ===== (v1635) 🔄 اختبار عكسي: المعنى ظاهر وانت تختار الكلمة =====
internal fun PlayerActivity.reverseQuizSheet() {
    val entries = WordBook.all(this)
    if (entries.size < 4) { say("🔄 محتاج ٤ كلمات على الأقل في الدفتر"); return }
    val qs = ReverseQuiz.items(entries, 10, System.currentTimeMillis())
    if (qs.isEmpty()) { say("🔄 الدفتر صغير أوي على الاختبار"); return }
    var qi = 0; var score = 0; var answered = false
    val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(ui.dp(12), ui.dp(6), ui.dp(12), ui.dp(6)) }
    val progT = ui.text("", 13f, th.muted, false)
    val qT = ui.text("", 20f, th.primary, true).apply { setPadding(0, ui.dp(8), 0, ui.dp(8)) }
    val fbT = ui.text("", 14f, th.accent, false).apply { setPadding(0, 0, 0, ui.dp(6)) }
    val chCol = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
    col.addView(progT); col.addView(qT); col.addView(fbT); col.addView(chCol)
    fun paint() {
        if (qi >= qs.size) {
            progT.text = ""; qT.text = "🏁"; fbT.text = ClozeQuiz.summary(score, qs.size)
            chCol.removeAllViews()
            chCol.addView(ui.fsBtn("🔄 العب تاني") { reverseQuizSheet() })
            return
        }
        val q = qs[qi]
        progT.text = "سؤال " + (qi + 1) + " من " + qs.size
        qT.text = "«" + q.meaning + "»"
        fbT.text = ""
        chCol.removeAllViews()
        for (ch in q.choices) chCol.addView(ui.fsBtn(ch) { v ->
            if (answered) return@fsBtn
            answered = true
            val ok = ch.equals(q.answer, ignoreCase = true)
            if (ok) score++
            v.text = (if (ok) "✅ " else "❌ ") + ch
            fbT.text = if (ok) "صح!" else "الصح: " + q.answer
            chCol.addView(ui.fsBtn("⏭ اللي بعده") { qi++; answered = false; paint() })
        })
    }
    paint()
    wordDlg = ui.sheet(this, "🔄 اختبار عكسي", listOf<View>(col))
    try { wordDlg?.show() } catch (_: Throwable) {}
}

/** (v1639) 🎓 قسم التعلّم: القاموس والدفتر والألعاب والإحصائيات في نافذة واحدة — القايمة الرئيسية بتفضل قصيرة */
internal fun PlayerActivity.learnSheet() {
    val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
    if (NeoPlayer.on(this)) {
        val items = listOf<Pair<String, () -> Unit>>(
            ("📖 معنى كلمة من السطر الحالي") to { wordPickSheet(); Unit },
            ("📒 دفتر الكلمات (" + WordBook.size(this) + ")") to { wordBookSheet(); Unit },
            ("📚 كلمات الفيديو (الأكثر تكرارًا)") to { videoWordsSheet(); Unit },
            ("🗣 وضع الترديد: " + (if (Cfg.str("shadow", "0") == "1") "شغّال" else "مقفول")) to { shadowToggle(); Unit },
            ("🧠 بطاقات مراجعة الكلمات") to { flashcardsSheet(); Unit },
            ("🎯 اختبار الكلمة الناقصة") to { clozeSheet(); Unit },
            ("🔄 اختبار عكسي (معنى ← كلمة)") to { reverseQuizSheet(); Unit },
            ("🎧 اختبار السماع") to { listeningSheet(); Unit },
            ("📈 تقدّم تعلّمك") to { learnStatsSheet(); Unit },
            ("🏆 كارت أسبوعي") to { weeklyCardShare(); Unit },
            ("🧹 إدارة بيانات التعلّم") to { dataMgmtSheet(); Unit })
        NeoPlayer.menu(this, ui, "🎓 أدوات التعلّم والكلمات", items.map { it.first }, 2,
            listOf("الكلمات" to listOf("معنى كلمة", "دفتر", "كلمات الفيديو"), "تمارين" to listOf("الترديد", "بطاقات", "اختبار"), "تقدّمك" to listOf("تقدّم", "أسبوعي", "إدارة"))) { w -> items[w].second() }
        return
    }
    col.addView(ui.fsBtn("📖 معنى كلمة من السطر الحالي") { wordDlg?.dismiss(); wordPickSheet() })
    col.addView(ui.fsBtn("📒 دفتر الكلمات (" + WordBook.size(this) + ")") { wordDlg?.dismiss(); wordBookSheet() })
    col.addView(ui.fsBtn("📚 كلمات الفيديو (الأكثر تكرارًا)") { wordDlg?.dismiss(); videoWordsSheet() })
    col.addView(ui.fsBtn("🗣 وضع الترديد: " + (if (Cfg.str("shadow", "0") == "1") "شغّال" else "مقفول")) { wordDlg?.dismiss(); shadowToggle() })
    col.addView(ui.fsBtn("🧠 بطاقات مراجعة الكلمات") { wordDlg?.dismiss(); flashcardsSheet() })
    col.addView(ui.fsBtn("🎯 اختبار الكلمة الناقصة") { wordDlg?.dismiss(); clozeSheet() })
    col.addView(ui.fsBtn("🔄 اختبار عكسي (معنى ← كلمة)") { wordDlg?.dismiss(); reverseQuizSheet() })
    col.addView(ui.fsBtn("🎧 اختبار السماع") { wordDlg?.dismiss(); listeningSheet() })
    col.addView(ui.fsBtn("📈 تقدّم تعلّمك") { wordDlg?.dismiss(); learnStatsSheet() })
    col.addView(ui.fsBtn("🏆 كارت أسبوعي") { wordDlg?.dismiss(); weeklyCardShare() })
    col.addView(ui.fsBtn("🧹 إدارة بيانات التعلّم") { wordDlg?.dismiss(); dataMgmtSheet() })
    wordDlg = ui.sheet(this, "🎓 أدوات التعلّم والكلمات", listOf<View>(col), true)
    try { wordDlg?.show() } catch (_: Throwable) {}
}

internal fun PlayerActivity.flashcardsSheet() {
    val all = WordBook.all(this)
    if (all.isEmpty()) { say("📒 دفتر الكلمات فاضي — احفظ كلمات الأول من «📖 معنى كلمة»"); return }
    fcList = FlashDeck.order(all.size, System.currentTimeMillis()).map { all[it] }
    fcIdx = 0; fcKnown = 0
    flashCardShow()
}
/** (v1626) 📈 تقدّم تعلّمك: كلمات الدفتر (إجمالي/الأسبوع) + رسم ١٤ يوم + وقت المشاهدة — كلها في نافذة واحدة */
internal fun PlayerActivity.learnStatsSheet() {
    val entries = WordBook.all(this)
    val now = System.currentTimeMillis()
    val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
    col.addView(ui.text("📒 الكلمات: " + entries.size + " إجمالي   ·   +" + LearnStats.wordsRecent(entries, 7, now) + " الأسبوع ده", 15f, th.primary, true).apply { setPadding(0, 0, 0, ui.dp(6)) })
    if (entries.isNotEmpty()) {
        val data = LearnStats.wordsByDay(entries, VidStats.dayKey(java.util.Calendar.getInstance()), 14)
        if (data.any { it.second > 0L }) col.addView(StatsChart.view(this, data, th.primary, th.accent, th.muted), LinearLayout.LayoutParams(-1, ui.dp(120)).apply { bottomMargin = ui.dp(8) })
    } else col.addView(ui.text("لسه مفيش كلمات محفوظة — استخدم «📖 معنى كلمة من السطر الحالي» وانت بتتفرج", 13f, th.muted, false).apply { setPadding(0, 0, 0, ui.dp(8)) })
    col.addView(ui.text("🎬 المشاهدة: النهاردة " + VidStats.fmtDur(VidStats.today(this)) + "   ·   الأسبوع " + VidStats.fmtDur(VidStats.week(this)), 13f, th.muted, false))
    wordDlg = ui.sheet(this, "📈 تقدّم تعلّمك", listOf<View>(col))
    try { wordDlg?.show() } catch (_: Throwable) {}
}

internal fun PlayerActivity.dataMgmtSheet() {
    val u = uri
    val key = u?.toString() ?: ""
    val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
    fun clearRow(label: String, count: Int, onClear: () -> Unit) {
        if (count <= 0) { col.addView(ui.text(label + ": فاضي", 13f, th.muted, false).apply { setPadding(0, ui.dp(4), 0, ui.dp(4)) }); return }
        var armed = false
        col.addView(ui.fsBtn("🗑 مسح " + label + " (" + count + ")") { v ->
            if (!armed) { armed = true; v.text = "⚠ متأكد؟ دوس تاني للمسح النهائي"; return@fsBtn }
            try { onClear() } catch (e: Throwable) { LogStore.err("Player:datamgmt", e) }
            wordDlg?.dismiss(); dataMgmtSheet()
        })
    }
    clearRow("دفتر الكلمات", WordBook.size(this)) { WordBook.clear(this); say("🗑 دفتر الكلمات اتمسح") }
    clearRow("علامات الفيديو ده", VidMarks.count(this, key)) { VidMarks.clear(this, key); say("🗑 علامات الفيديو اتمسحت") }
    clearRow("حلقات الفيديو ده", VidLoops.count(this, key)) { VidLoops.clear(this, key); say("🗑 الحلقات المحفوظة اتمسحت") }
    val statsN = if (VidStats.total(this) > 0L) 1 else 0
    clearRow("إحصائيات المشاهدة", statsN) { VidStats.clear(this); say("🗑 إحصائيات المشاهدة اتمسحت") }
    clearRow("جدول التكرار المتباعد", try { SrsDeck.size(this) } catch (_: Throwable) { 0 }) { SrsDeck.clear(this); say("🗑 جدول التكرار المتباعد اتمسح") }
    col.addView(ui.text("💾 نسخة احتياطية لكل اللي فوق في ملف واحد (التنزيلات/Subtitler)", 13.5f, th.primary, false).apply {
        setPadding(0, ui.dp(10), 0, ui.dp(4)); isFocusable = true; isClickable = true
        setOnClickListener { learnBackupExport() }
    })
    wordDlg = ui.sheet(this, "🧹 إدارة بيانات التعلّم", listOf<View>(col))
    try { wordDlg?.show() } catch (_: Throwable) {}
}

/** (v469) B9: استخراج الفصول من نص وصف — سطور تبدأ بطابع زمني (0:00 / 12:34 / 1:02:03) وبعدها عنوان */
internal fun PlayerActivity.parseChapters(desc: String): List<PlayerActivity.Chap> {
    val out = ArrayList<PlayerActivity.Chap>()
    val rx = Regex("^\\s*(?:(\\d{1,2}):)?([0-5]?\\d):([0-5]\\d)\\s+(.+)$")
    for (line in desc.lines()) {
        val m = rx.matchEntire(line.trim()) ?: continue
        val hh = m.groupValues[1].toLongOrNull() ?: 0L
        val mm = m.groupValues[2].toLongOrNull() ?: continue
        val ss = m.groupValues[3].toLongOrNull() ?: continue
        val t = m.groupValues[4].trim().trim('-', '–', '—', ' ').take(60)
        if (t.isNotEmpty()) out.add(PlayerActivity.Chap(((hh * 60 + mm) * 60 + ss) * 1000, t))
    }
    return out.distinctBy { it.ms }.sortedBy { it.ms }
}

/** (v469) B9: تحميل الفصول — وصف في الـ intent (لو أي مستدعٍ مرّره) أو ملف جانبي جنب الفيديو المحلي بنفس الاسم (.txt/.desc) */
internal fun PlayerActivity.loadChapters() {
    chapters = emptyList(); chapCur = -2
    intent.getStringExtra("desc")?.takeIf { it.isNotBlank() }?.let { chapters = parseChapters(it) }
    if (chapters.isNotEmpty()) { onChaptersReady(); return }
    val u = uri ?: return
    Thread {
        val found = try {
            val f = SrtWriter.pathOf(this, u.toString())
            val base = f?.nameWithoutExtension ?: ""
            val dir = f?.parentFile
            var txt: String? = null
            if (dir != null && base.isNotEmpty()) for (cand in listOf("$base.desc.txt", "$base.txt", "$base.desc")) { val cf = File(dir, cand); if (cf.isFile) { txt = cf.readText(); break } }
            txt
        } catch (_: Throwable) { null }
        if (!found.isNullOrBlank()) runOnUiThread { if (!isFinishing && !isDestroyed) { chapters = parseChapters(found); onChaptersReady() } }
    }.apply { isDaemon = true }.start()
}
internal fun PlayerActivity.onChaptersReady() {
    chapTicksRef?.invalidate()
    if (chapters.isNotEmpty()) LogStore.add("📑 فصول: اتلقى ${chapters.size} فصل من الوصف")
}
internal fun PlayerActivity.chaptersSheet() {
    if (chapters.isEmpty()) { say("📑 مفيش فصول للفيديو ده — الفصول بتتقرا من وصف فيه سطور زي «12:34 عنوان الفصل» (للمحلي: ملف .txt بنفس اسم الفيديو جنبه)"); return }
    if (RcCapture.active) {   // (v1051) من ريموت الموبايل: الفصول بتتعرض على الموبايل
        rcPmList("📑 فصول الفيديو (${chapters.size})", chapters.map { c -> ("⏱ " + PlayerLogic.clock(c.ms) + "  ·  " + c.title) to { try { player.seekTo(c.ms); player.play() } catch (_: Throwable) {}; Unit } })
        return
    }
    val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; layoutDirection = com.tttt.subtitler.I18n.pageDir; setPadding(ui.dp(8), ui.dp(6), ui.dp(8), ui.dp(6)) }
    var dlg: android.app.Dialog? = null
    for (c in chapters) {
        col.addView(ui.fsBtn("⏱ " + PlayerLogic.clock(c.ms) + "  ·  " + c.title) { _ -> dlg?.dismiss(); try { player.seekTo(c.ms); player.play() } catch (_: Throwable) {} }.apply { minimumWidth = ui.dp(220) })
    }
    val svw = ScrollView(this).apply { addView(col) }
    dlg = ui.sheet(this, "📑 فصول الفيديو (${chapters.size})", listOf<View>(svw)); dlg?.show()
}

/** (v469) B6: رفع الترجمة الإضافي (dp) من استوديو الترجمة — بيتركّب على هامش الأساس جوه applyChromeFn */
internal fun PlayerActivity.subPosExtra(): Int = ui.dp(Cfg.int("sub_posy", 0).coerceIn(-60, 240))   // (v759) سالب = ينزل تحت

/** (v469) نداء واحد من حلقة العرض (كل 200ms): حلقة A-B + عدّاد بطاقة التالي + تمييز الفصل الحالي */
internal fun PlayerActivity.v469Tick() {
    tvUpTick(); abTick(); nextUpTick(); silSkipTick(); songSkipTick(); shadowTick(); statTick(); loopLnTick()
    if (chapters.isNotEmpty() && durMs > 0) {
        val ci = chapters.indexOfLast { it.ms <= cur }
        if (ci != chapCur) { chapCur = ci; chapTicksRef?.invalidate() }
    }
}
