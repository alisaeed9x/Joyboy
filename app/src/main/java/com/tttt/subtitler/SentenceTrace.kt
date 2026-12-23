package com.tttt.subtitler

import java.util.Locale

/**
 * (v2182) سجل الجمل والدبلجة: إمتى كل جملة ظهرت واختفت، وإمتى اتنطقت وخدت قد إيه، وإيه اللي ما ظهرش/ما اتقالش.
 * في الذاكرة بس (+ لوج تشغيلة الفيديو LogArchive اللي الأحمر بيمسحه) — ممنوع يتكتب في LogStore.
 */
class SentenceTrace(private val playerName: String, private val sink: (String) -> Unit = {}) {
    companion object {
        @Volatile private var wipeGen = 0
        fun wipeAll() { wipeGen++ }
        private const val MAX = 300_000
    }

    private class Shown(var s: Sub, val at: Long, val off: Long)
    private class Said(val startMs: Long, val winMs: Long, val audioMs: Long, val at: Long, val head: String, val body: String)

    /** (v2197) الترجمة المشكّلة للجملة لو خط الدبلجة شكّلها */
    var voweled: (Long) -> String? = { null }

    private val buf = StringBuilder()
    private val active = LinkedHashMap<String, Shown>()
    private val speaking = HashMap<String, Said>()
    private val everShown = HashSet<String>()
    private var gen = wipeGen
    private var key = ""
    private var last = -1L
    private var from = 0L
    private var off = 0L
    private var nShown = 0; private var nHidden = 0
    private var nSaid = 0; private var nMissed = 0; private var nLate = 0; private var nLong = 0; private var nCut = 0

    private fun clear() {
        buf.setLength(0); active.clear(); speaking.clear(); everShown.clear(); last = -1L
        nShown = 0; nHidden = 0; nSaid = 0; nMissed = 0; nLate = 0; nLong = 0; nCut = 0
    }
    private fun checkWipe() { if (gen != wipeGen) { gen = wipeGen; clear() } }

    private fun t(ms: Long): String {
        val v = ms.coerceAtLeast(0L)
        return String.format(Locale.US, "%d:%02d.%d", v / 60000, v / 1000 % 60, v % 1000 / 100)
    }
    private fun sec(ms: Long): String = String.format(Locale.US, "%.1fث", ms / 1000.0)
    private fun keyOf(s: Sub) = (s.start * 1000).toLong().toString() + "|" + s.original

    private fun emit(x: String) {
        buf.append(x).append('\n')
        if (buf.length > MAX) buf.delete(0, MAX / 4)
        sink(x)
    }

    /** اللي على الشاشة دلوقتي (فاضية = مفيش جملة) */
    fun shown(list: List<Sub>, posMs: Long) {
        checkWipe()
        val now = list.associateBy { keyOf(it) }
        val it = active.entries.iterator()
        while (it.hasNext()) { val e = it.next(); if (e.key !in now) { close(e.value, posMs); it.remove() } }
        for ((k, s) in now) {
            val a = active[k]
            if (a != null) a.s = s else { active[k] = Shown(s, posMs, off); everShown.add(k); nShown++ }
        }
    }

    private fun close(a: Shown, posMs: Long) {
        // بعد قفزة: وقت الاختفاء هو آخر مكان قبلها
        val end = if (last >= 0 && kotlin.math.abs(posMs - last) > 1500L) last else posMs
        val st = (a.s.start * 1000).toLong() + a.off
        val en = (a.s.end * 1000).toLong() + a.off
        val late = a.at - st
        emit("💬 [" + playerName + "] ظهرت " + t(a.at) + " ← اختفت " + t(end) + " (" + sec(end - a.at) + ") · وقتها " + t(st) + "–" + t(en) +
            (if (late > 700L) " · ⏰ متأخرة " + sec(late) else "") +
            "\n   الأصل: " + a.s.original + "\n   الترجمة: " + a.s.translated +
            (voweled((a.s.start * 1000).toLong())?.takeIf { it.isNotBlank() && it != a.s.translated }?.let { "\n   بالتشكيل: " + it } ?: ""))
    }

    /** بيتنده دوريًا: بيكتشف الجمل اللي وقتها عدّى من غير ما تظهر */
    fun tick(posMs: Long, playing: Boolean, subs: List<Sub>, videoKey: String, offsetMs: Long, ccOn: Boolean) {
        checkWipe()
        if (videoKey != key) { if (key.isNotEmpty()) clear(); key = videoKey }
        off = offsetMs
        if (last < 0 || posMs < last - 300L || posMs - last > 1500L) from = posMs
        else if (playing && ccOn && posMs > last) for (s in subs) {
            val st = (s.start * 1000).toLong() + off
            val en = (s.end * 1000).toLong() + off
            if (en <= last || en > posMs || st < from - 200L || s.isSound || s.translated.isBlank()) continue
            if (keyOf(s) in everShown) continue
            nHidden++
            emit("💬 ✗ ما ظهرتش خالص [" + playerName + "] · وقتها " + t(st) + "–" + t(en) + "\n   الأصل: " + s.original + "\n   الترجمة: " + s.translated)
        }
        last = posMs
    }

    fun dubStart(id: String, startMs: Long, winMs: Long, audioMs: Long, speed: Float, original: String, translated: String, spokenText: String, engine: String, posMs: Long) {
        checkWipe()
        speaking[id] = Said(startMs, winMs, audioMs, posMs,
            "[" + engine + " · " + playerName + "]" + (if (speed > 1.01f) " · سرعة " + String.format(Locale.US, "%.2f", speed) else ""),
            "\n   الأصل: " + original + "\n   الترجمة: " + translated + "\n   المنطوق بالتشكيل: " + spokenText)
    }

    /** cut فاضي = الصوت خلص لوحده */
    fun dubEnd(id: String, posMs: Long, cut: String = "") {
        checkWipe()
        val d = speaking.remove(id) ?: return
        nSaid++
        val late = d.at - d.startMs
        val over = d.audioMs - d.winMs
        val after = posMs - (d.startMs + d.winMs)
        if (late > 700L) nLate++
        if (over > 300L) nLong++
        if (cut.isNotEmpty()) nCut++
        emit("🎙 " + d.head + " ظهرت " + t(d.at) + " ← اختفت " + t(posMs) + " · مدة الصوت " + sec(d.audioMs) + " · وقتها " + t(d.startMs) + "–" + t(d.startMs + d.winMs) + " (" + sec(d.winMs) + ")" +
            (if (late > 700L) " · ⏰ بدأت متأخرة " + sec(late) else "") +
            (if (over > 300L) " · ⏱ صوتها أطول من وقتها بـ" + sec(over) else "") +
            (if (after > 500L) " · خلصت بعد وقتها بـ" + sec(after) else "") +
            (if (cut.isNotEmpty()) " · ✂ اتقطعت (" + cut + ")" else "") + d.body)
    }

    fun dubMissed(startMs: Long, winMs: Long, original: String, translated: String, engine: String, why: String) {
        checkWipe()
        nMissed++
        emit("🎙 ✗ ما اتقالتش [" + engine + " · " + playerName + "] · وقتها " + t(startMs) + "–" + t(startMs + winMs) + " · السبب: " + why +
            "\n   الأصل: " + original + "\n   الترجمة: " + translated)
    }

    fun text(): String {
        checkWipe()
        return "📊 المشغل: " + playerName + "\nالترجمة: ظهرت " + nShown + " · ما ظهرتش " + nHidden +
            "\nالدبلجة: اتقالت " + nSaid + " · ما اتقالتش " + nMissed + " · متأخرة " + nLate + " · أطول من وقتها " + nLong + " · اتقطعت " + nCut +
            "\n\n" + buf.toString().ifBlank { "لسه مفيش جمل — شغّل الفيديو والترجمة" }
    }
}
