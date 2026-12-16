package com.tttt.subtitler

import android.app.Activity
import android.app.Dialog
import android.graphics.Color
import android.net.Uri
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import android.provider.OpenableColumns
import android.view.Gravity
import android.view.View
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView

/** (v1605) 📝 أدوات ملفات الترجمة: ترجمة ملف SRT للعربي (جوجل المجاني — من غير مفاتيح) · إزاحة توقيت · تنضيف وسوم · دمج ملفين · إصلاح ترميز عربي.
 *  المنطق النقي في object SubTools من غير أي اعتماد على أندرويد (بيختبره subtoolstest على JVM). ما اتجرّبش على جهاز. */
object SubTools {
    data class Line(val start: Double, val end: Double, val text: String)

    private val TS = Regex("(\\d+):(\\d+):(\\d+)[,.](\\d+)\\s*-->\\s*(\\d+):(\\d+):(\\d+)[,.](\\d+)")
    private fun sec(h: String, m: String, s: String, ms: String) = h.toInt() * 3600.0 + m.toInt() * 60.0 + s.toInt() + ms.padEnd(3, '0').take(3).toInt() / 1000.0

    private val ASS_TAG = Regex("\\{[^}]*}")

    /** WebVTT ← SRT: رؤوس وملاحظات وإعدادات السطر بتتشال */
    private fun parseVtt(text: String): List<Line> {
        val cleaned = StringBuilder(); var skip = false
        for (ln in text.replace("\r", "").lines()) {
            if (ln.startsWith("NOTE") || ln == "STYLE" || ln.startsWith("STYLE ") || ln == "REGION" || ln.startsWith("REGION ")) { skip = true; continue }
            if (skip && ln.isBlank()) { skip = false; continue }
            if (!skip) cleaned.append(ln).append('\n')
        }
        val rx = Regex("(\\d+):(\\d\\d):(\\d\\d)\\.(\\d{1,3})\\s*-->\\s*(\\d+):(\\d\\d):(\\d\\d)\\.(\\d{1,3})[^\\n]*")
        val out = ArrayList<Line>()
        for (blk in cleaned.toString().split(Regex("\n\\s*\n"))) {
            val lines = blk.trim().lines(); val i = lines.indexOfFirst { rx.containsMatchIn(it) }
            if (i < 0) continue
            val g = rx.find(lines[i])!!.groupValues
            val txt = lines.drop(i + 1).joinToString("\n").trim()
            if (txt.isNotEmpty()) out.add(Line(sec(g[1], g[2], g[3], g[4]), sec(g[5], g[6], g[7], g[8]), txt))
        }
        return out
    }

    /** ASS/SSA ← SRT: سطور Dialogue بس، وسوم التحكم {\\...} بتتشال، و\\N بيبقى سطر جديد */
    private fun parseAss(text: String): List<Line> {
        val out = ArrayList<Line>()
        fun ts(t: String): Double { val p = t.trim().split(":", "."); if (p.size < 4) return 0.0; return p[0].toInt() * 3600.0 + p[1].toInt() * 60.0 + p[2].toInt() + p[3].padEnd(2, '0').take(2).toInt() / 100.0 }
        for (ln in text.replace("\r", "").lines()) {
            if (!ln.startsWith("Dialogue:")) continue
            val parts = ln.substringAfter("Dialogue:").trim().split(",", limit = 10)
            if (parts.size < 10) continue
            val txt = parts[9].replace(ASS_TAG, "").replace("\\N", "\n").replace("\\h", " ").trim()
            if (txt.isEmpty()) continue
            out.add(Line(ts(parts[1]), ts(parts[2]), txt))
        }
        return out.sortedBy { it.start }
    }

    fun parse(text: String): List<Line> {
        val head = text.take(400)
        if (head.contains("WEBVTT")) return parseVtt(text)
        if (head.contains("[Script Info]")) return parseAss(text)
        val out = ArrayList<Line>()
        for (blk in text.replace("\r", "").trim('﻿', ' ', '\n').split(Regex("\n\\s*\n"))) {
            val lines = blk.trim().lines(); val i = lines.indexOfFirst { TS.containsMatchIn(it) }
            if (i < 0) continue
            val g = TS.find(lines[i])!!.groupValues
            val body = lines.drop(i + 1).joinToString("\n").trim()
            if (body.isNotEmpty()) out.add(Line(sec(g[1], g[2], g[3], g[4]), sec(g[5], g[6], g[7], g[8]), body))
        }
        return out
    }

    private fun stamp(t: Double): String {
        val ms = (t * 1000.0 + 0.5).toLong().coerceAtLeast(0L)
        return String.format(java.util.Locale.US, "%02d:%02d:%02d,%03d", ms / 3600000, (ms / 60000) % 60, (ms / 1000) % 60, ms % 1000)
    }
    fun toSrt(lines: List<Line>): String {
        val sb = StringBuilder()
        lines.forEachIndexed { i, l -> sb.append(i + 1).append('\n').append(stamp(l.start)).append(" --> ").append(stamp(l.end)).append('\n').append(l.text).append("\n\n") }
        return sb.toString()
    }

    /** قراءة ذكية: UTF-8 أولًا؛ لو الحروف العربية شكلها متكسر بنحاول Windows-1256. بيرجّع (النص، هل اتصلّح الترميز) */
    fun decodeSmart(bytes: ByteArray): Pair<String, Boolean> {
        fun arabCount(s: String) = s.count { it in '؀'..'ۿ' }
        fun badCount(s: String) = s.count { it == '�' }
        val utf = String(bytes, Charsets.UTF_8)
        if (badCount(utf) == 0 && (arabCount(utf) > 0 || utf.none { it.code > 127 && it.code < 0x100 && !it.isLetterOrDigit() })) return utf to false
        val cp = try { String(bytes, charset("windows-1256")) } catch (_: Throwable) { "" }
        if (cp.isNotEmpty() && arabCount(cp) > arabCount(utf)) return cp to true
        return utf to (badCount(utf) > 0)
    }

    /** إزاحة كل التوقيتات (ثواني، سالب مسموح) — الجمل اللي مدتها بتبقى صفر أو أقل بتتشال */
    fun shift(lines: List<Line>, deltaSec: Double): List<Line> = lines.mapNotNull { l ->
        val s = (l.start + deltaSec).coerceAtLeast(0.0); val e = l.end + deltaSec
        if (e - s < 0.05) null else Line(s, e, l.text)
    }

    private val TAG = Regex("<[^>]+>")
    private val HI = Regex("\\[[^\\]]{0,60}]")
    private val MUSIC = Regex("[♪♫]+")
    /** تنضيف سطر: وسوم HTML · أقواس وصف الصوت [APPLAUSE] · رموز الموسيقى · مسافات زيادة */
    /** (v1647) 🔍 بحث واستبدال: حساس لحالة الحروف الإنجليزية، بيعد كل الضربات. بيرجع (النتيجة، عدد الجمل اللي اتغيرت) */
    fun replaceText(lines: List<Line>, find: String, repl: String): Pair<List<Line>, Int> {
        if (find.isEmpty() || find == repl) return lines to 0
        var hits = 0
        val out = lines.map { l ->
            if (l.text.contains(find)) { hits++; Line(l.start, l.end, l.text.replace(find, repl)) } else l
        }
        return out to hits
    }

    /** (v1646) ✂ تقسيم الجمل الطويلة: أطول من 60 حرف أو 6 ثواني بتتقسم عند أقرب علامة ترقيم لنص الجملة (أو مسافة)، والزمن بيتوزع بنسبة طول النص. بيرجع (النتيجة، عدد التقسيمات) */
    fun splitLong(lines: List<Line>, maxChars: Int = 60, maxDur: Double = 6.0): Pair<List<Line>, Int> {
        val out = ArrayList<Line>()
        var splits = 0
        for (l in lines) {
            val txt = l.text.replace("\n", " ").trim()
            val dur = l.end - l.start
            if (txt.length <= maxChars && dur <= maxDur) { out.add(l); continue }
            var cut = -1
            val mid = txt.length / 2
            for (d in 0..mid) {
                val a = mid - d; val b = mid + d
                if (a > 5 && (txt[a] == '.' || txt[a] == '،' || txt[a] == '!' || txt[a] == '؟' || txt[a] == ';' || txt[a] == ',')) { cut = a + 1; break }
                if (b < txt.length - 5 && (txt[b] == '.' || txt[b] == '،' || txt[b] == '!' || txt[b] == '؟' || txt[b] == ';' || txt[b] == ',')) { cut = b + 1; break }
            }
            if (cut < 0) {   // مفيش ترقيم → أقرب مسافة
                for (d in 0..mid) {
                    val a = mid - d; val b = mid + d
                    if (a > 5 && txt[a] == ' ') { cut = a + 1; break }
                    if (b < txt.length - 5 && txt[b] == ' ') { cut = b + 1; break }
                }
            }
            if (cut < 0 || cut >= txt.length) { out.add(l); continue }   // مفيش مكان مناسب → سيبها
            val t1 = txt.substring(0, cut).trim(); val t2 = txt.substring(cut).trim()
            if (t1.isEmpty() || t2.isEmpty()) { out.add(l); continue }
            val ratio = t1.length.toDouble() / txt.length
            val tEnd = l.start + dur * ratio
            out.add(Line(l.start, tEnd, t1))
            out.add(Line(tEnd, l.end, t2))
            splits++
        }
        return out to splits
    }

    /** (v1645) 📄 تصدير نص مقروء: الجمل بالترتيب من غير توقيتات، والمتكرر حرفيًا ورا بعض بيتاخد مرة واحدة */
    fun toText(lines: List<Line>): String {
        val sb = StringBuilder()
        var prev = ""
        for (l in lines.sortedBy { it.start }) {
            val t = l.text.replace("\n", " ").trim()
            if (t.isEmpty() || t == prev) continue
            if (sb.isNotEmpty()) sb.append(' ')
            sb.append(t)
            prev = t
        }
        return sb.toString()
    }

    /** (v1644) ⚡ دمج الجمل القصيرة اللاصقة: جملتين ورا بعض بفجوة أقل من 0.3ث، مجموعهم أقل من 60 حرف وعرضهم أقل من 6ث — بيتدمجوا بمسافة. بيرجع (النتيجة، عدد الدمجات) */
    fun mergeShort(lines: List<Line>, maxChars: Int = 60, maxGap: Double = 0.3, maxDur: Double = 6.0): Pair<List<Line>, Int> {
        val out = ArrayList<Line>()
        var merged = 0
        for (l in lines.sortedBy { it.start }) {
            val last = out.lastOrNull()
            if (last != null) {
                val gap = l.start - last.end
                val span = l.end - last.start
                val total = last.text.length + 1 + l.text.length
                if (gap in 0.0..maxGap && total <= maxChars && span <= maxDur) {
                    out[out.size - 1] = Line(last.start, l.end, last.text + " " + l.text)
                    merged++
                    continue
                }
            }
            out.add(l)
        }
        return out to merged
    }

    /** (v1643) 📊 تقرير جودة ملف الترجمة: عدد الجمل/مدة العرض/أقصى سرعة حروف/أطول وأقصر جملة/أكبر فجوة — أسطر (عنوان، قيمة) */
    fun report(lines: List<Line>): List<Pair<String, String>> {
        if (lines.isEmpty()) return listOf("الملف" to "فاضي")
        val out = ArrayList<Pair<String, String>>()
        out.add("عدد الجمل" to lines.size.toString())
        val span = (lines.maxOf { it.end } - lines.minOf { it.start })
        out.add("بيمتد على" to PlayerLogic.clock((span * 1000).toLong()))
        var maxCps = 0.0; var maxCpsTxt = ""; var longest: Line? = null; var shortest: Line? = null
        for (l in lines) {
            val d = l.end - l.start
            if (d > 0) { val cps = l.text.length / d; if (cps > maxCps) { maxCps = cps; maxCpsTxt = l.text.take(40) } }
            if (longest == null || d > longest!!.end - longest!!.start) longest = l
            if (shortest == null || d < shortest!!.end - shortest!!.start) shortest = l
        }
        out.add("أسرع جملة (حرف/ثانية)" to String.format(java.util.Locale.US, "%.1f", maxCps) + (if (maxCps > 25) " ⚠ سريعة أوي" else "") + " — «" + maxCpsTxt + "»")
        if (longest != null) out.add("أطول عرض لجملة" to String.format(java.util.Locale.US, "%.1f", longest.end - longest.start) + " ث — «" + longest.text.take(40) + "»")
        if (shortest != null) out.add("أقصر عرض لجملة" to String.format(java.util.Locale.US, "%.1f", shortest.end - shortest.start) + " ث — «" + shortest.text.take(40) + "»")
        var gap = 0.0; var gapAt = 0.0
        val sorted = lines.sortedBy { it.start }
        for (i in 1 until sorted.size) { val g = sorted[i].start - sorted[i - 1].end; if (g > gap) { gap = g; gapAt = sorted[i].start } }
        if (gap > 1.0) out.add("أكبر فجوة بلا كلام" to String.format(java.util.Locale.US, "%.1f", gap) + " ث عند " + PlayerLogic.clock((gapAt * 1000).toLong()))
        val overlap = (1 until sorted.size).count { sorted[it].start < sorted[it - 1].end - 0.05 }
        if (overlap > 0) out.add("جمل متداخلة زمنيًا" to overlap.toString() + " ⚠")
        return out
    }

    /** (v1642) مطّ زمني بنسبة ثابتة (تحويل 23.976↔25 إطار): كل الأزمنة × factor — الجمل اللي بقت صفرية/سالبة بتتشال */
    fun stretch(lines: List<Line>, factor: Double): List<Line> {
        if (factor < 0.5 || factor > 2.0) return lines
        return lines.mapNotNull { l ->
            val st = l.start * factor; val en = l.end * factor
            if (en <= 0.0 || en <= st) null else Line(st, en, l.text)
        }
    }

    fun cleanLine(t: String): String = t.replace(TAG, "").replace(MUSIC, "")
        .lines().joinToString("\n") { ln ->
            val c = HI.replace(ln, "").trim().replace(Regex("\\s{2,}"), " ")
            if (c == "-" || c == "—") "" else c
        }.trim()
    /** بيرجّع (الجمل بعد التنضيف، عدد الجمل اللي اتشالت لفراغها) */
    fun clean(lines: List<Line>): Pair<List<Line>, Int> {
        var removed = 0; val out = ArrayList<Line>()
        for (l in lines) { val c = cleanLine(l.text); if (c.isEmpty()) removed++ else out.add(Line(l.start, l.end, c)) }
        return out to removed
    }

    /** دمج ملفين: ترتيب بالبداية، والجملة المتكررة (نفس البداية ±0.2ث ونفس النص) بتتاخد مرة واحدة */
    fun merge(a: List<Line>, b: List<Line>): List<Line> {
        val all = (a + b).sortedBy { it.start }; val out = ArrayList<Line>()
        for (l in all) {
            val dup = out.any { Math.abs(it.start - l.start) < 0.2 && it.text.trim() == l.text.trim() }
            if (!dup) out.add(l)
        }
        return out
    }

    fun baseName(fileName: String): String = fileName.substringAfterLast('/').substringBeforeLast('.', fileName.substringAfterLast('/'))
}

/** شاشة الأدوات (من «المزيد ← الترجمة») — نفس ستايل البرنامج */
class SubToolsUi(private val act: Activity, private val ui: Ui, private val th: Theme) {
    private val h = Handler(Looper.getMainLooper())
    private var dlg: Dialog? = null
    private var fileUri: Uri? = null
    private var fileName = ""
    private var lines = listOf<SubTools.Line>()
    private var encFixed = false
    @Volatile private var stopTr = false

    companion object {
        const val REQ_MAIN = 67
        const val REQ_MERGE = 68
        /** بيتنده من MainActivity.onActivityResult */
        var pendingUi: java.lang.ref.WeakReference<SubToolsUi>? = null
        fun onPick(req: Int, act: Activity, u: Uri) { pendingUi?.get()?.let { it.h.post { it.load(u, req == REQ_MERGE) } } }
    }

    private fun dp(n: Int) = ui.dp(n)
    private fun lp(w: Int, h2: Int, top: Int = 0) = LinearLayout.LayoutParams(w, h2).apply { topMargin = dp(top) }
    private lateinit var info: TextView
    private lateinit var prog: TextView

    fun show() {
        pendingUi = java.lang.ref.WeakReference(this)
        val col = LinearLayout(act).apply { orientation = LinearLayout.VERTICAL; layoutDirection = com.tttt.subtitler.I18n.pageDir }
        info = ui.text("اختار ملف SRT من جهازك", 13f, th.muted).apply { setPadding(0, dp(8), 0, dp(2)) }
        col.addView(info)
        prog = ui.text("", 12.5f, th.primary, true)
        col.addView(prog)
        fun action(emoji: String, title: String, hint: String, needsFile: Boolean = true, f: () -> Unit) {
            col.addView(ui.text("$emoji  $title", 14.5f, th.text, true).apply {
                gravity = Gravity.CENTER_VERTICAL; background = ui.box(th.card, th.border, 14)
                setPadding(dp(12), dp(10), dp(12), dp(10)); setOnClickListener { v -> Haptic.tap(v); if (needsFile && lines.isEmpty()) Notice.show(act, "اختار ملف الأول", 2200L) else f() }
            }, lp(-1, -2, 8))
            if (hint.isNotEmpty()) col.addView(ui.text(hint, 11.5f, th.muted).apply { setPadding(dp(14), 0, dp(14), 0) })
        }
        action("📂", "فتح ملف ترجمة (SRT)", "بيقرأ UTF-8 وWindows-1256 وبيصلّح الترميز المتكسر لوحده", false) { pick(REQ_MAIN) }
        action("🌐", "ترجم الملف للعربي", "بالمترجم المجاني (من غير مفاتيح) — بيحفظ نسخة ‎.ar.srt‎ في التنزيلات") { translateAll() }
        action("⏱", "إزاحة التوقيت", "قدّم أو أخّر كل الجمل برقم واحد (بالثانية أو المللي)") { shiftDialog() }
        action("🎞", "تحويل سرعة الإطارات", "الترجمة بتسبق/تتأخر تدريجيًا كل ما الفيديو يمشي؟ مطّ الأزمنة (23.976↔25 أو نسبة مخصصة)") { stretchDialog() }
        action("🧹", "تنضيف الوسوم", "بيشيل وسوم HTML وأوصاف الصوت [Music] ورموز ♪ والسطور الفاضية") { cleanAll() }
        action("📊", "تقرير جودة الملف", "عدد الجمل وأسرع سطر وأطول عرض وأكبر فجوة وأي تداخل زمني — بيعرض ويحفظ نسخة نصية") { reportDialog() }
        action("🔍", "بحث واستبدال", "بدّل كلمة أو اسم في الملف كله — مفيد لتصحيح أسماء الشخصيات المتكررة غلط") { replaceDialog() }
        action("✂", "قسّم الجمل الطويلة", "الجمل الأطول من 60 حرف أو 6 ثواني بتتقسم عند الترقيم أو مسافة قريبة من النص — بتتحفظ ‎.split.srt") {
            if (lines.isEmpty()) { Notice.show(act, "افتح ملف ترجمة الأول", 2200L); return@action }
            val (out, n) = SubTools.splitLong(lines)
            if (n == 0) { Notice.show(act, "مفيش جمل طويلة محتاجة تقسيم", 2400L); return@action }
            lines = out
            info.text = "📄 " + fileName + " · " + lines.size + " جملة بعد تقسيم " + n + " جملة"
            LogStore.add("📝 SubTools: تقسيم " + n + " جملة طويلة في " + fileName)
            save(out, ".split.srt")
        }
        action("📄", "استخرج النص مقروء", "بيحوّل الترجمة لنص متصل من غير توقيتات ولا تكرار — للقراءة أو المشاركة — وبيحفظه ‎.txt") {
            if (lines.isEmpty()) { Notice.show(act, "افتح ملف ترجمة الأول", 2200L); return@action }
            val txt = SubTools.toText(lines)
            if (txt.isEmpty()) { Notice.show(act, "الملف مفيهوش نص", 2200L); return@action }
            LogStore.add("📝 SubTools: استخراج نص " + fileName + " — " + txt.length + " حرف")
            saveTxt(txt, ".txt")
        }
        action("⚡", "دمج الجمل اللاصقة", "بيلم الجمل القصيرة اللي ورا بعض (المخرجات النمطية للتفريغ الآلي) في جمل أطول مقروءة — وبيحفظ نسخة ‎.merged.srt") {
            if (lines.isEmpty()) { Notice.show(act, "افتح ملف ترجمة الأول", 2200L); return@action }
            val (out, n) = SubTools.mergeShort(lines)
            if (n == 0) { Notice.show(act, "مفيش جمل لاصقة تنفع للدمج", 2400L); return@action }
            lines = out
            info.text = "📄 " + fileName + " · " + lines.size + " جملة بعد دمج " + n + " زوج"
            LogStore.add("📝 SubTools: دمج " + n + " زوج جمل لاصقة في " + fileName)
            save(out, ".merged.srt")
        }
        action("➕", "دمج ملف تاني", "بيحط ملفين في واحد مرتّب من غير تكرار الجمل المتطابقة") { pick(REQ_MERGE) }
        action("💾", "حفظ نسخة UTF-8 مظبوطة", "لو الترميز اتصلّح وقت الفتح — احفظ النسخة المظبوطة") { save(lines, ".utf8.srt") }
        col.addView(ui.text("📂 التنزيلات/Subtitler/Subs", 11f, th.muted).apply { gravity = Gravity.CENTER; setPadding(0, dp(12), 0, dp(4)) })
        val d = ui.sheet(act, "📝 أدوات ملفات الترجمة", listOf<View>(col), false)
        dlg = d
        d.setOnDismissListener { stopTr = true; if (pendingUi?.get() === this) pendingUi = null }
        try { d.show() } catch (e: Throwable) { LogStore.err("SubTools:show", e) }
    }

    private fun pick(req: Int) {
        try { act.startActivityForResult(filePicker("*/*", "اختار ملف SRT", false), req) } catch (e: Throwable) { LogStore.err("SubTools:pick", e); Notice.show(act, "⚠ مفيش مدير ملفات يفتح الاختيار", 2600L) }
    }

    private fun load(u: Uri, merge: Boolean) {
        Thread {
            try {
                val name = try { act.contentResolver.query(u, null, null, null, null)?.use { c -> val i = c.getColumnIndex(OpenableColumns.DISPLAY_NAME); if (c.moveToFirst() && i >= 0) c.getString(i) else null } } catch (_: Throwable) { null } ?: "subs.srt"
                val bytes = act.contentResolver.openInputStream(u)?.use { it.readBytes() } ?: throw java.io.IOException("مش قادر أقرا الملف")
                val (txt, fixed) = SubTools.decodeSmart(bytes)
                val ls = SubTools.parse(txt)
                if (ls.isEmpty()) throw java.io.IOException("مفيش جمل SRT في الملف ده")
                if (merge) {
                    val m = SubTools.merge(lines, ls)
                    lines = m
                    h.post { paint(); Notice.show(act, "➕ اتدمج «" + name + "» — " + m.size + " جملة", 2600L) }
                    LogStore.add("📝 SubTools: دمج " + name + " ← " + ls.size + " جملة")
                } else {
                    fileUri = u; fileName = name; lines = ls; encFixed = fixed
                    LogStore.add("📝 SubTools: فتح " + name + " — " + ls.size + " جملة" + (if (fixed) " (ترميز اتصلّح من Windows-1256)" else ""))
                    h.post { paint() }
                }
            } catch (e: Throwable) { h.post { Notice.show(act, "⚠ " + (e.message ?: "مشكلة في الملف"), 3000L) }; LogStore.err("SubTools:load", e) }
        }.also { it.isDaemon = true }.start()
    }

    private fun paint() {
        val dur = if (lines.isEmpty()) 0 else (lines.last().end / 60).toInt()
        info.text = "📄 " + fileName + " · " + lines.size + " جملة · آخر جملة عند " + dur + "د" + (if (encFixed) " · ✅ الترميز اتصلّح" else "")
    }

    private fun save(ls: List<SubTools.Line>, suffix: String) {
        if (ls.isEmpty()) { Notice.show(act, "مفيش جمل", 1800L); return }
        Thread {
            try {
                val name = SubTools.baseName(fileName.ifBlank { "subs" }) + suffix
                val resolver = act.contentResolver
                if (android.os.Build.VERSION.SDK_INT >= 29) {
                    val cv = android.content.ContentValues().apply {
                        put(MediaStore.MediaColumns.DISPLAY_NAME, name); put(MediaStore.MediaColumns.MIME_TYPE, "application/x-subrip")
                        put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/Subtitler/Subs")
                    }
                    val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, cv) ?: throw java.io.IOException("ما قدرتش أكتب في التنزيلات")
                    resolver.openOutputStream(uri, "wt")?.use { it.write(SubTools.toSrt(ls).toByteArray(Charsets.UTF_8)) } ?: throw java.io.IOException("فشل الكتابة")
                } else {
                    @Suppress("DEPRECATION") val dir = java.io.File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), "Subtitler/Subs")
                    dir.mkdirs(); java.io.File(dir, name).writeText(SubTools.toSrt(ls), Charsets.UTF_8)
                }
                LogStore.add("📝 SubTools: حفظ " + name + " — " + ls.size + " جملة")
                h.post { Notice.show(act, "✅ اتحفظ «" + name + "» في التنزيلات/Subtitler/Subs", 3200L) }
            } catch (e: Throwable) { LogStore.err("SubTools:save", e); h.post { Notice.show(act, "⚠ فشل الحفظ: " + (e.message ?: "").take(80), 3200L) } }
        }.also { it.isDaemon = true }.start()
    }

    private fun translateAll() {
        if (stopTr) return
        stopTr = false
        val total = lines.size
        LogStore.add("📝 SubTools: ترجمة " + fileName + " ← " + total + " جملة (جوجل المجاني)")
        Thread {
            val out = ArrayList<SubTools.Line>()
            var i = 0; var failed = 0
            try {
                while (i < total && !stopTr) {
                    val chunk = ArrayList<String>(); var chars = 0
                    while (i < total && chunk.size < 40 && chars < 3200) { val t = lines[i].text.replace("\n", " ").trim(); if (t.isNotEmpty()) { chunk.add(t); chars += t.length + 1 } else chunk.add(t); i++ }
                    val startAt = i - chunk.size
                    val tr = try { GFreeTr.translate(chunk, "ar", "auto") { stopTr } } catch (e: Throwable) { LogStore.err("SubTools:trChunk", e); chunk.map { null } }
                    for (k in chunk.indices) {
                        val l = lines[startAt + k]
                        val t = tr.getOrNull(k)
                        if (t.isNullOrBlank()) { out.add(l); if (t == null) failed++ } else out.add(SubTools.Line(l.start, l.end, t))
                    }
                    val done = i
                    h.post { prog.text = "🌐 بترجم… " + done + "/" + total + (if (failed > 0) " · فشل $failed (هيفضلوا زي ما هما)" else "") }
                }
            } catch (e: Throwable) { LogStore.err("SubTools:tr", e) }
            val doneAll = !stopTr
            stopTr = false
            h.post {
                prog.text = ""
                if (doneAll) { lines = out; save(out, ".ar.srt") } else Notice.show(act, "⏹ الترجمة اتوقفت", 2200L)
            }
            LogStore.add("📝 SubTools: " + (if (doneAll) "الترجمة خلصت — فشل " + failed + " جملة" else "الترجمة اتوقفت من المستخدم"))
        }.also { it.isDaemon = true }.start()
    }

    private fun saveTxt(txt: String, suffix: String) {   // (v1643) حفظ نص عادي (تقرير الجودة) في التنزيلات/Subtitler/Subs
        Thread {
            try {
                val name = SubTools.baseName(fileName.ifBlank { "subs" }) + suffix
                val resolver = act.contentResolver
                if (android.os.Build.VERSION.SDK_INT >= 29) {
                    val cv = android.content.ContentValues().apply {
                        put(MediaStore.MediaColumns.DISPLAY_NAME, name); put(MediaStore.MediaColumns.MIME_TYPE, "text/plain")
                        put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/Subtitler/Subs")
                    }
                    val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, cv) ?: throw java.io.IOException("ما قدرتش أكتب في التنزيلات")
                    resolver.openOutputStream(uri, "wt")?.use { it.write(txt.toByteArray(Charsets.UTF_8)) } ?: throw java.io.IOException("فشل الكتابة")
                } else {
                    @Suppress("DEPRECATION") val dir = java.io.File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), "Subtitler/Subs")
                    dir.mkdirs(); java.io.File(dir, name).writeText(txt, Charsets.UTF_8)
                }
                LogStore.add("📝 SubTools: حفظ تقرير " + name)
                h.post { Notice.show(act, "✅ اتحفظ «" + name + "» في التنزيلات/Subtitler/Subs", 2600L) }
            } catch (e: Throwable) { LogStore.err("SubTools:savetxt", e); h.post { Notice.show(act, "⚠ فشل حفظ التقرير", 2400L) } }
        }.also { it.isDaemon = true }.start()
    }

    private fun shiftDialog() {
        val d = GDialog(act); d.requestWindowFeature(android.view.Window.FEATURE_NO_TITLE)
        val bx = LinearLayout(act).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(14), dp(12), dp(14), dp(12)); background = ui.box(th.card, th.border, 18) }
        bx.addView(ui.text("⏱ إزاحة التوقيت", 15.5f, th.primary, true))
        bx.addView(ui.text("اكتب الرقم بالثانية: موجب يأخّر، سالب يقدّم (مثال: 1.5 أو -0.750)", 12f, th.muted).apply { setPadding(0, dp(4), 0, dp(6)) })
        val et = ui.input("مثال: -1.25", "", 1)
        bx.addView(et, lp(-1, -2))
        bx.addView(ui.text("✅ طبّق واحفظ نسخة", 14f, th.primary, true).apply {
            gravity = Gravity.CENTER; minHeight = dp(42)
            setOnClickListener {
                val v = et.text.toString().trim().replace("٫", ".").replace("٬", ".").toDoubleOrNull()
                if (v == null || v == 0.0) { Notice.show(act, "اكتب رقم صحيح زي 1.5 أو -2", 2400L); return@setOnClickListener }
                lines = SubTools.shift(lines, v)
                LogStore.add("📝 SubTools: إزاحة " + v + "ث ← " + lines.size + " جملة")
                d.dismiss(); paint(); save(lines, ".shifted.srt")
            }
        }, lp(-1, -2, 8))
        d.setContentView(bx); try { d.show() } catch (_: Throwable) {}
    }

    private fun replaceDialog() {
        if (lines.isEmpty()) { Notice.show(act, "افتح ملف ترجمة الأول", 2200L); return }
        val d = GDialog(act); d.requestWindowFeature(android.view.Window.FEATURE_NO_TITLE)
        val bx = LinearLayout(act).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(14), dp(12), dp(14), dp(12)); background = ui.box(th.card, th.border, 18) }
        bx.addView(ui.text("🔍 بحث واستبدال في «" + fileName + "»", 15.5f, th.primary, true).apply { setPadding(0, 0, 0, dp(6)) })
        val find = EditText(act).apply { hint = "الكلمة اللي تدور عليها"; setHintTextColor(th.muted); setTextColor(th.text); textSize = 14f }
        val repl = EditText(act).apply { hint = "البديل"; setHintTextColor(th.muted); setTextColor(th.text); textSize = 14f }
        bx.addView(find); bx.addView(repl)
        bx.addView(ui.text("✅ استبدل واحفظ نسخة", 14f, th.primary, true).apply {
            gravity = Gravity.CENTER; minHeight = dp(42)
            setOnClickListener {
                val f = find.text.toString(); val r = repl.text.toString()
                if (f.isEmpty()) { Notice.show(act, "اكتب الكلمة الأول", 2200L); return@setOnClickListener }
                val (out, n) = SubTools.replaceText(lines, f, r)
                if (n == 0) { Notice.show(act, "الكلمة مش موجودة في الملف", 2400L); return@setOnClickListener }
                lines = out
                info.text = "📄 " + fileName + " · اتعدلت " + n + " جملة"
                LogStore.add("📝 SubTools: استبدال «" + f.take(30) + "» في " + n + " جملة من " + fileName)
                save(out, ".replaced.srt")
                d.dismiss()
            }
        }, lp(-1, -2, 8))
        d.setContentView(bx); try { d.show() } catch (_: Throwable) {}
    }

    private fun reportDialog() {
        val rows = SubTools.report(lines)
        val txt = rows.joinToString("\n") { it.first + ": " + it.second }
        LogStore.add("📝 SubTools: تقرير " + fileName + " ← " + rows.size + " بند")
        val d = GDialog(act); d.requestWindowFeature(android.view.Window.FEATURE_NO_TITLE)
        val bx = LinearLayout(act).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(14), dp(12), dp(14), dp(12)); background = ui.box(th.card, th.border, 18) }
        bx.addView(ui.text("📊 تقرير «" + fileName + "»", 15.5f, th.primary, true).apply { setPadding(0, 0, 0, dp(6)) })
        for (r in rows) bx.addView(ui.text(r.first + ":  " + r.second, 13.5f, th.text, false).apply { setPadding(0, dp(3), 0, dp(3)) })
        bx.addView(ui.text("💾 احفظ التقرير كملف نصي", 14f, th.primary, true).apply {
            gravity = Gravity.CENTER; minHeight = dp(42)
            setOnClickListener { saveTxt(txt, ".report.txt"); d.dismiss() }
        }, lp(-1, -2, 8))
        d.setContentView(bx); try { d.show() } catch (_: Throwable) {}
    }

    private fun stretchDialog() {
        val d = GDialog(act); d.requestWindowFeature(android.view.Window.FEATURE_NO_TITLE)
        val bx = LinearLayout(act).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(14), dp(12), dp(14), dp(12)); background = ui.box(th.card, th.border, 18) }
        bx.addView(ui.text("🎞 تحويل سرعة الإطارات (مطّ زمني)", 15.5f, th.primary, true))
        bx.addView(ui.text("لو الترجمة مظبوطة في الأول وبتبعد تدريجيًا مع الوقت: غالبًا الفيديو 23.976 إطار والترجمة 25 (أو العكس). اختار التحويل أو اكتب نسبة.", 12f, th.muted).apply { setPadding(0, dp(4), 0, dp(6)) })
        fun applyF(f: Double, tag: String) {
            val out = SubTools.stretch(lines, f)
            if (out === lines || out.isEmpty()) { Notice.show(act, "النسبة مش منطقية", 2200L); return }
            LogStore.add("📝 SubTools: مطّ ×" + f + " ← " + out.size + " جملة")
            lines = out; d.dismiss(); paint(); save(out, tag)
        }
        bx.addView(ui.text("🎬 الفيديو 23.976 والترجمة 25 (بطّئ الترجمة ×0.959)", 14f, th.primary, true).apply {
            gravity = Gravity.CENTER; minHeight = dp(42); setOnClickListener { applyF(23.976 / 25.0, ".23_976.srt") } }, lp(-1, -2, 8))
        bx.addView(ui.text("🎬 الفيديو 25 والترجمة 23.976 (سرّع الترجمة ×1.0427)", 14f, th.primary, true).apply {
            gravity = Gravity.CENTER; minHeight = dp(42); setOnClickListener { applyF(25.0 / 23.976, ".25fps.srt") } }, lp(-1, -2, 8))
        val et = ui.input("نسبة مخصصة — مثال: 1.043", "", 1)
        bx.addView(et, lp(-1, -2))
        bx.addView(ui.text("✅ طبّق النسبة المخصصة", 14f, th.primary, true).apply {
            gravity = Gravity.CENTER; minHeight = dp(42)
            setOnClickListener {
                val v = et.text.toString().trim().replace("٫", ".").replace("٬", ".").toDoubleOrNull()
                if (v == null || v <= 0.5 || v >= 2.0) { Notice.show(act, "اكتب نسبة بين 0.5 و 2.0", 2400L); return@setOnClickListener }
                applyF(v, ".stretched.srt")
            }
        }, lp(-1, -2, 8))
        d.setContentView(bx); try { d.show() } catch (_: Throwable) {}
    }

    private fun cleanAll() {
        val (c, removed) = SubTools.clean(lines)
        lines = c
        LogStore.add("📝 SubTools: تنضيف — اتشال $removed سطر فاضي/وصفي من " + fileName)
        paint(); Notice.show(act, "🧹 اتنضّف — اتشال " + removed + " سطر وصفي/فاضي", 2600L); save(c, ".clean.srt")
    }
}
