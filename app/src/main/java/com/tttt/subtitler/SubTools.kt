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
