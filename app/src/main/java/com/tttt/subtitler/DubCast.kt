package com.tttt.subtitler

import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * (v2222 — فكرة علي) جدول شخصيات ثابت للفيديو وقت الدبلجة: رقم لكل متكلم + عينة قصيرة من صوته
 * بتتبعت مع كل باتش، وجيميناي بيرجّع "speaker_id". الملفات جوه فولدر الدبلجة (اللي الزرار الأحمر بيمسحه).
 */
object DubCast {
    private const val MAX_CLIPS = 8
    private const val CLIP_SEC = 3.5
    private const val MIN_SEC = 1.2

    private class Member(val n: Int, var gender: String, var sec: Double, var f: Int = 0, var m: Int = 0)
    class Req(val prompt: String, val parts: String)

    @Volatile private var dir: File? = null
    private val cast = java.util.TreeMap<Int, Member>()
    /** أجزاء الصوت المرجعي للطلب اللي على الخيط ده (بتتقرا في Api) */
    val sending = ThreadLocal<String?>()

    fun active(): Boolean = dir != null && DubSet.live

    @Synchronized fun open(dubDir: File) {
        val d = File(dubDir, "cast").apply { try { mkdirs() } catch (_: Throwable) {} }
        cast.clear(); dir = d
        try {
            val a = JSONArray(File(d, "cast.json").readText())
            for (i in 0 until a.length()) {
                val o = a.getJSONObject(i)
                cast[o.getInt("n")] = Member(o.getInt("n"), o.optString("g"), o.optDouble("s", 0.0), o.optInt("f", 0), o.optInt("m", 0))
            }
        } catch (_: Throwable) {}
    }

    @Synchronized fun close() { dir = null; cast.clear() }

    @Synchronized fun genderOf(n: Int): String = when (cast[n]?.gender) { "female" -> "f"; "male" -> "m"; else -> "" }

    @Synchronized fun request(): Req? {
        val d = dir ?: return null
        val parts = StringBuilder()
        val known = ArrayList<String>()
        for (m in cast.values) {
            val wav = try { File(d, "c" + m.n + ".wav").readBytes() } catch (_: Throwable) { continue }
            val pk = AudioEnc.pack(wav)
            parts.append("{\"text\":").append(JSONObject.quote("REFERENCE VOICE of speaker_id " + m.n + " (do not transcribe):")).append("},")
            parts.append("{\"inline_data\":{\"mime_type\":\"").append(pk.mime).append("\",\"data\":\"")
                .append(java.util.Base64.getEncoder().encodeToString(pk.bytes)).append("\"}},")
            known.add(m.n.toString() + (if (m.gender.isBlank()) "" else " (" + m.gender + ")"))
        }
        if (known.isNotEmpty()) parts.append("{\"text\":").append(JSONObject.quote("MAIN AUDIO (process only this one):")).append("},")
        val next = (if (cast.isEmpty()) 0 else cast.lastKey()) + 1
        val p = "\n\n═══ CAST: fixed speaker numbers for the whole video ═══\n" +
            "- 🔴 Add to EVERY subtitle an integer field \"speaker_id\".\n" +
            (if (known.isEmpty()) "- Number the voices 1, 2, 3… by order of first appearance. The same voice always keeps the same number.\n"
            else "- Known speakers: " + known.joinToString(", ") + ". Their reference voice clips are attached BEFORE the main audio. Compare the voices themselves (timbre, age, pitch), not the words. The same voice must get its known number; only a voice matching none of them gets a new number, starting at " + next + ".\n" +
                "- 🔴 Never transcribe or translate the reference clips. All start/end times are measured from the beginning of the MAIN AUDIO only.\n")
        return Req(p, parts.toString())
    }

    /** بعد كل باتش: ناخد من أوضح وأطول جملة لكل رقم جديد (أو عينته قصيرة) عينة من صوت الباتش نفسه */
    @Synchronized fun learn(subs: List<Sub>, wav: ByteArray, startSec: Double) {
        val d = dir ?: return
        try {
            val best = HashMap<Int, Sub>()
            for (s in subs) {
                val n = number(s.speakerTag)
                if (n <= 0 || s.isSong || s.isSound || s.overlap || s.end - s.start < MIN_SEC) continue
                val b = best[n]
                if (b == null || s.end - s.start > b.end - b.start) best[n] = s
            }
            var changed = false
            // (v2237) النوع بالأغلبية من كل الجمل، مش من أول عيّنة
            for (s in subs) {
                val x = cast[number(s.speakerTag)] ?: continue
                if (s.gender == "female") x.f++ else if (s.gender == "male") x.m++ else continue
                val g = if (x.f > x.m) "female" else if (x.m > x.f) "male" else x.gender
                x.gender = g; changed = true
            }
            for ((n, s) in best) {
                val old = cast[n]
                val sec = minOf(CLIP_SEC, s.end - s.start)
                if (old != null && (old.sec >= 2.5 || sec <= old.sec)) continue
                if (old == null && cast.size >= MAX_CLIPS) continue
                val clip = cut(wav, s.start - startSec, sec) ?: continue
                File(d, "c$n.wav").writeBytes(clip)
                cast[n] = Member(n, old?.gender ?: s.gender, sec, old?.f ?: (if (s.gender == "female") 1 else 0), old?.m ?: (if (s.gender == "male") 1 else 0))
                changed = true
            }
            if (changed) {
                val a = JSONArray()
                for (m in cast.values) a.put(JSONObject().put("n", m.n).put("g", m.gender).put("s", m.sec).put("f", m.f).put("m", m.m))
                File(d, "cast.json").writeText(a.toString())
                LogStore.add("🎙 دبلجة: جدول الشخصيات بقى " + cast.size)
            }
        } catch (e: Throwable) { LogStore.err("DubCast:learn", e) }
    }

    /** "C3" ← 3 */
    fun number(tag: String): Int = if (tag.length in 2..3 && tag[0] == 'C') tag.substring(1).toIntOrNull() ?: 0 else 0

    /** قص حتة من WAV (PCM 16 بت) */
    private fun cut(wav: ByteArray, from: Double, sec: Double): ByteArray? {
        if (wav.size < 44 || String(wav, 0, 4) != "RIFF") return null
        fun le(at: Int, n: Int): Int { var v = 0; for (k in 0 until n) v = v or ((wav[at + k].toInt() and 255) shl (8 * k)); return v }
        var at = 12; var ch = 0; var rate = 0; var bits = 0; var data = -1; var len = 0
        while (at + 8 <= wav.size) {
            val id = String(wav, at, 4); val size = le(at + 4, 4)
            if (id == "fmt ") { ch = le(at + 10, 2); rate = le(at + 12, 4); bits = le(at + 22, 2) }
            if (id == "data") { data = at + 8; len = minOf(if (size > 0) size else wav.size, wav.size - data); break }
            if (size < 0) break
            at += 8 + size + (size and 1)
        }
        if (data < 0 || bits != 16 || ch < 1 || rate < 8000) return null
        val fr = ch * 2
        val a = (maxOf(0.0, from) * rate).toInt() * fr
        val b = minOf(len, a + (sec * rate).toInt() * fr)
        if (b - a < rate * fr) return null
        val n = b - a
        val o = java.nio.ByteBuffer.allocate(44 + n).order(java.nio.ByteOrder.LITTLE_ENDIAN)
        o.put("RIFF".toByteArray()); o.putInt(36 + n); o.put("WAVEfmt ".toByteArray()); o.putInt(16)
        o.putShort(1); o.putShort(ch.toShort()); o.putInt(rate); o.putInt(rate * fr); o.putShort(fr.toShort()); o.putShort(16)
        o.put("data".toByteArray()); o.putInt(n); o.put(wav, data + a, n)
        return o.array()
    }
}
