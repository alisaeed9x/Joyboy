package com.tttt.subtitler

import android.app.Activity
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import java.util.Locale

/** (v2154) الدبلجة — مرحلة أولى: صوت الموبايل بينطق الجمل المترجمة في توقيتها. كل شخصية بطبقة صوت ثابتة. */
class Dubber(private val act: Activity, private val player: () -> PlaybackBackend?, private val subs: () -> List<Sub>) {
    private val main = Handler(Looper.getMainLooper())
    private var tts: TextToSpeech? = null
    private var ready = false
    var on = false
        private set
    private var lastStart = -1.0
    private var savedVol = -1f
    private val voices = HashMap<String, Float>()
    private val done = ArrayList<DoubleArray>()

    fun marks(): List<DoubleArray> = ArrayList(done)

    private fun log(s: String) { try { LogStore.add("🎙 دبلجة: " + s) } catch (_: Throwable) {} }

    fun toggle(): Boolean { if (on) stop() else start(); return on }

    private fun start() {
        on = true; lastStart = -1.0
        log("بدأت · جمل جاهزة: " + subs().size)
        if (tts == null) {
            tts = TextToSpeech(act.applicationContext) { st ->
                main.post {
                    val t = tts
                    val lang = if (st == TextToSpeech.SUCCESS && t != null) t.setLanguage(Locale("ar")) else TextToSpeech.LANG_NOT_SUPPORTED
                    ready = lang >= TextToSpeech.LANG_AVAILABLE
                    if (!ready) { log("✗ مفيش صوت عربي على الموبايل (status=" + st + " lang=" + lang + ")"); Notice.show(act, "نزّل صوت عربي من إعدادات «تحويل النص لكلام» في الموبايل", 3500L); stop(); return@post }
                    t?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                        override fun onStart(id: String?) {}
                        override fun onDone(id: String?) { main.post { restore() } }
                        @Deprecated("Deprecated in Java")
                        override fun onError(id: String?) { main.post { log("✗ خطأ في النطق عند " + id); restore() } }
                    })
                    log("الصوت جاهز")
                }
            }
        }
        main.removeCallbacks(tick); main.post(tick)
    }

    fun stop() {
        if (on) log("وقفت · اتدبلج " + done.size)
        on = false
        main.removeCallbacks(tick)
        try { tts?.stop() } catch (_: Throwable) {}
        restore()
    }

    fun release() { stop(); try { tts?.shutdown() } catch (_: Throwable) {}; tts = null; ready = false }

    private fun restore() {
        if (savedVol < 0f) return
        try { player()?.volume = savedVol } catch (_: Throwable) {}
        savedVol = -1f
    }

    /** نفس الشخصية = نفس الطبقة طول الفيديو (بصمة الصوت ← الاسم ← وسم المتكلم ← الجنس) */
    private fun pitchFor(s: Sub): Float {
        val key = s.voice.ifBlank { s.speakerName }.ifBlank { s.speakerTag }.ifBlank { s.gender }
        return voices.getOrPut(key) {
            val g = s.gender.trim().lowercase()
            val female = g.startsWith("f") || g.startsWith("أنث") || g.startsWith("انث") || g.startsWith("مؤنث")
            val step = (voices.size % 3) * 0.08f
            val p = if (female) 1.25f + step else 0.82f - step
            log("شخصية «" + key + "» ← " + (if (female) "ست" else "راجل") + " " + p)
            p
        }
    }

    private val tick = object : Runnable {
        override fun run() {
            if (!on) return
            try { step() } catch (e: Throwable) { log("✗ " + e) }
            main.postDelayed(this, 150L)
        }
    }

    private fun step() {
        val p = player() ?: return
        val t = tts ?: return
        if (!ready) return
        if (!p.isPlaying) { if (t.isSpeaking) { t.stop(); restore(); lastStart = -1.0 }; return }
        val now = p.currentPosition / 1000.0
        val s = subs().firstOrNull { now >= it.start && now < minOf(it.end, it.start + 0.8) } ?: return
        if (s.start == lastStart || s.isSound || s.isSong || s.translated.isBlank()) return
        lastStart = s.start
        if (savedVol < 0f) savedVol = p.volume
        p.volume = savedVol * 0.15f
        t.setPitch(pitchFor(s))
        t.setSpeechRate((s.translated.length / (13.0 * (s.end - s.start).coerceAtLeast(0.8))).toFloat().coerceIn(1f, 1.8f))
        val r = t.speak(s.translated, TextToSpeech.QUEUE_FLUSH, null, s.start.toString())
        if (r != TextToSpeech.SUCCESS) { log("✗ النطق اترفض عند " + s.start); restore(); return }
        if (done.none { it[0] == s.start }) done.add(doubleArrayOf(s.start, s.end))
    }
}
