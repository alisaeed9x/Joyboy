package com.tttt.subtitler

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.graphics.drawable.Icon
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaMetadata
import android.media.MediaPlayer
import android.media.session.MediaSession
import android.media.session.PlaybackState
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import java.util.concurrent.CopyOnWriteArrayList

/** (v190) محرك الموسيقى: مشغّل واحد للعملية كلها (مش مربوط بالشاشة) — بيكمّل شغل لما تخرج من التطبيق لأن MusicService بتخلّي العملية شغّالة */
/** التلفزيون: أغنية مبعوتة من الموبايل، والقايمة (السابق/التالي) عند الموبايل */
object TvAudio {
    @Volatile var prev = ""
    @Volatile var next = ""
    @Volatile var want = 0
    /** (v2351) قايمة الأغاني اللي الموبايل نشرها (v2355: بالمغني والمدة عشان الكلمات) */
    @Volatile var pending: List<Track> = emptyList()
    /** (v2386) أغاني الموبايل المعروضة في صفحة موسيقى التلفزيون */
    @Volatile var lib: List<Track> = emptyList()
    @Volatile var wantLib = false
    @Volatile var onLib: (() -> Unit)? = null
    /** لو الأغنية الشغّالة من القايمة: القايمة كلها بقت هنا والتالي/السابق من غير الموبايل */
    fun adopt() {
        val l = pending
        if (l.size > 1 && MusicEngine.adopt(l)) { prev = ""; next = ""; want = 0 }
    }
    /** (v2377) لينك الأغنية ← لينك غلافها على الموبايل */
    val arts = java.util.concurrent.ConcurrentHashMap<String, String>()
    fun set(p: String, n: String) { prev = p; next = n; want = 0 }
    /** (v2377) الموبايل بعت القايمة ومعاها مكان الأغنية الشغالة: التلفزيون يروح لنفس الأغنية على طول (لو شغّال) */
    fun adoptAt(i: Int) {
        val l = pending
        val a = MusicEngine.ctx() ?: return
        if (MusicEngine.adopt(l)) { prev = ""; next = ""; want = 0 }
        if (i in l.indices && MusicEngine.current?.uri != l[i].uri && MusicEngine.isPlaying) MusicEngine.play(a, l, i)
    }
    fun remote(): Boolean = (prev.isNotBlank() || next.isNotBlank()) && MusicEngine.queue.size == 1 && CastCache.isCast(MusicEngine.current?.uri)
}

object MusicEngine {
    private val main = Handler(Looper.getMainLooper())
    private var app: Context? = null
    fun ctx(): Context? = app   // (v2377) للنداءات اللي جاية من برّه (مزامنة التلفزيون)
    private var mp: MediaPlayer? = null
    var queue: List<Track> = emptyList(); private set
    var idx = -1; private set
    @Volatile var ready = false; private set
    private var wantPlay = false
    private var focusReq: AudioFocusRequest? = null
    private var resumeOnFocus = false
    val listeners = CopyOnWriteArrayList<() -> Unit>()

    // (v195) التكرار: 0 بدون تكرار · 1 تكرار الكل · 2 تكرار أغنية واحدة — والعشوائي (shuffle) زرار لوحده
    @Volatile var mode = 0; private set
    @Volatile var shuffle = false; private set
    private var pendingNext = -1          // الأغنية العشوائية الجاية (متحددة قبل الضغط عشان الشاشة تعرض غلافها)
    private val history = ArrayList<Int>()
    private val played = HashSet<String>()   // اللي اتشغّل من القايمة دي (للعشوائي من غير تكرار)
    private val rnd = java.util.Random()
    fun cycleMode(): Int { setMode((mode + 1) % 3); return mode }
    fun setMode(m: Int) { mode = m.coerceIn(0, 2); try { Cfg.put("music_mode", mode.toString()) } catch (_: Throwable) {}; changed() }
    fun toggleShuffle(): Boolean { shuffle = !shuffle; pendingNext = -1; if (shuffle) { history.clear(); played.clear(); current?.let { played.add(it.uri) } }; try { Cfg.put("music_shuffle", if (shuffle) "1" else "0") } catch (_: Throwable) {}; changed(); return shuffle }

    // (v200) سرعة التشغيل (الطبقة ثابتة) + مؤقت النوم (بعد X دقيقة بفيد تدريجي، أو لما الأغنية الحالية تخلص)
    @Volatile var speed = 1f; private set
    @Volatile var sleepAtMs = 0L; private set          // 0 = مفيش مؤقت زمني
    @Volatile var sleepEndOfTrack = false; private set
    fun sleepLeftMs(): Long = if (sleepAtMs > 0L) (sleepAtMs - System.currentTimeMillis()).coerceAtLeast(0L) else 0L
    private val sleepTick = object : Runnable {
        override fun run() {
            if (sleepAtMs <= 0L) return
            if (System.currentTimeMillis() >= sleepAtMs) { sleepFire(); return }
            main.postDelayed(this, 1000L)
        }
    }
    /** m > 0 دقايق · -1 لما الأغنية تخلص · 0 إلغاء */
    fun setSleep(m: Int) {
        main.removeCallbacks(sleepTick)
        sleepEndOfTrack = m < 0
        sleepAtMs = if (m > 0) System.currentTimeMillis() + m * 60_000L else 0L
        if (m > 0) main.postDelayed(sleepTick, 1000L)
        changed()
    }
    private fun sleepFire() {
        sleepAtMs = 0L; sleepEndOfTrack = false
        val steps = 6; var n = 0
        val fade = object : Runnable {
            override fun run() {
                n++
                val f = (1f - n / steps.toFloat()).coerceAtLeast(0f)
                try { mp?.setVolume(f, f) } catch (_: Throwable) {}   // (v270) الصوت العادي = صوت النظام، مفيش تخفيض تاني من التطبيق
                if (n < steps) main.postDelayed(this, 700L) else { pause(); applyVol() }
            }
        }
        changed(); main.post(fade)
    }
    fun setSpeed(sp: Float) {
        speed = sp.coerceIn(0.5f, 4f)
        try { Cfg.put("music_speed", speed.toString()) } catch (_: Throwable) {}
        if (isPlaying) applySpeed()
        changed()
    }
    /** بنطبّقها بعد start() بس — على بعض الإصدارات ضبط السرعة وهو واقف بيشغّل الأغنية لوحده */
    private fun applySpeed() {
        val m = mp ?: return
        if (!ready) return
        // (v2181) السرعة العادية: ما نلمسش playbackParams (على بعض الأجهزة بتمنع إشارة نهاية الأغنية)
        try { if (speed == 1f && m.playbackParams.speed == 1f) return } catch (_: Throwable) {}
        try { val pp = m.playbackParams; pp.setSpeed(speed); pp.setPitch(1f); m.playbackParams = pp } catch (e: Throwable) { LogStore.err("music-speed", e) }
    }

    private fun openPlayer(ctx: Context, t: Track, startMs: Int) {
        if (CastCache.isCast(t.uri)) TvKeep.note(ctx, t.uri)
        val gen = ++castGen
        val uri = (if (CastCache.isCast(t.uri)) (TvKeep.local(t.uri) ?: TvPrefetch.local(ctx, t.uri))?.let { Uri.fromFile(it) } else null) ?: Uri.parse(t.uri)
        val fromPhone = CastCache.isCast(t.uri) && uri.scheme != "file" && DeviceUi.isTv(ctx)
        try {
            mp = MediaPlayer().apply {
                setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
                setWakeMode(ctx, android.os.PowerManager.PARTIAL_WAKE_LOCK)
                val yh = if (YtAudio.isRemote(uri.toString())) YtAudio.headersFor(uri.toString()) else null   // (v337) ستريم يوتيوب: بهيدرز
                if (yh != null && yh.isNotEmpty()) setDataSource(ctx, uri, yh) else setDataSource(ctx, uri)
                setOnPreparedListener { ready = true; errRow = 0; castTry = 0; applyVol(); if (startMs > 0) { try { it.seekTo(startMs) } catch (_: Throwable) {} }; if (wantPlay) { try { it.start() } catch (_: Throwable) {}; applySpeed() }; changed() }
                setOnCompletionListener { p -> if (p === mp) {
                    // (v2422) القطع ساعات بيبان «الأغنية خلصت» قبل آخرها
                    val at = try { p.currentPosition } catch (_: Throwable) { 0 }
                    val len = try { p.duration } catch (_: Throwable) { 0 }
                    if (fromPhone && len > 0 && at > 0 && at < len - 5000) castLost(ctx, t, at, gen) else onEnded()
                } }
                setOnErrorListener { p, what, extra -> if (p === mp) { val at = maxOf(if (ready) try { p.currentPosition } catch (_: Throwable) { 0 } else 0, startMs); ready = false; LogStore.add("🎵 خطأ تشغيل $what/$extra · " + t.uri.take(80)); main.post { if (fromPhone) castLost(ctx, t, at, gen) else if (isYtStream(t.uri)) ytFailed(t) else skipBad() } }; true }   // (v2402) + الرابط عشان نعرف مصدره
                prepareAsync()
            }
        } catch (e: Exception) { LogStore.err("music-play", e); release(); main.post { if (isYtStream(t.uri)) ytFailed(t) else skipBad() } }
    }
    private var castGen = 0
    private var castTry = 0
    /** (v2422 — طلب علي) أغنية الموبايل وقعت: ما ننطّش، نستنى ونكمّل من نفس الثانية */
    private fun castLost(ctx: Context, t: Track, pos: Int, gen: Int) {
        if (gen != castGen) return
        release()
        var left = 200
        val wait = object : Runnable {
            override fun run() {
                if (gen != castGen || current?.uri != t.uri || mp != null) return
                if (TvKeep.local(t.uri) != null || TvPrefetch.local(ctx, t.uri) != null) { openPlayer(ctx, t, pos); return }
                if (TvLink.phoneUp()) {
                    // الموبايل لسه محسوب متصل: كام محاولة، ولو الملف نفسه بايظ نعدّي
                    if (castTry++ < 5) openPlayer(ctx, t, pos) else { castTry = 0; skipBad() }
                    return
                }
                castTry = 0
                TvNotify.show(ctx, "music.needphone", "📱 مستني الموبايل يرجع عشان أكمّل الأغنية", 5000L, TvNotify.P_VIDEO, 30000L)
                if (left-- > 0) main.postDelayed(this, 3000L) else { wantPlay = false; changed() }
            }
        }
        main.postDelayed(wait, 4000L)
        changed()
    }
    /** (v2181) ملف بايظ/ممسوح: نعدّي للي بعده، ولو كل القايمة بايظة نقف */
    private fun skipBad() {
        errRow++
        if (queue.size > 1 && errRow < queue.size) step(1) else { errRow = 0; wantPlay = false; changed() }
    }

    // (v193) الصوت: 0..100 صوت عادي · 100..200 تضخيم (LoudnessEnhancer لحد +15dB) — نفس فكرة مشغّل الفيديو
    @Volatile var volPct = 100; private set
    private var loud: android.media.audiofx.LoudnessEnhancer? = null
    fun loadPrefs() {
        try {
            val raw = Cfg.str("music_mode", "0").toIntOrNull() ?: 0
            mode = if (raw >= 3) 0 else raw.coerceIn(0, 2)                    // (v193 القديم: 3 = عشوائي)
            shuffle = raw == 3 || Cfg.str("music_shuffle", "0") == "1"
            volPct = (Cfg.str("music_vol", "100").toIntOrNull() ?: 100).coerceIn(0, 200)
            speed = (Cfg.str("music_speed", "1").toFloatOrNull() ?: 1f).coerceIn(0.5f, 4f)
        } catch (_: Throwable) {}
    }
    /** (v302) محدش بيستخدمها من الواجهة (السلايدر اتشال) — لو اتنادت بتحرّك صوت النظام على نفس المقياس (0..200 ← 0..100) */
    /**
     * (v302) الصوت = زراري الفوليوم بس: صوت النظام 0..100% بيتحوّل لـ 0..200% (كل خطوة فوليوم = خطوتين في المقياس).
     * لحد 100% صوت عادي، وفوق 100% (يعني النظام فوق النص) بيتضاف تضخيم LoudnessEnhancer لحد +15dB لما النظام على الآخر (200%).
     */
    fun syncSys() {
        val a = app ?: return
        val np = (SysVol.get(a) * 2).coerceIn(0, 200)
        if (np != volPct) { volPct = np; try { Cfg.put("music_vol", volPct.toString()) } catch (_: Throwable) {}; applyVol() }
    }
    private var volWatch: SysVol.Watch? = null
    fun boostDbText(): String = if (volPct <= 100) "" else "+" + "%.1f".format((volPct - 100) * 0.15) + " dB"
    private fun applyVol() {
        val m = mp ?: return
        try { m.setVolume(1f, 1f) } catch (_: Throwable) {}
        try {
            val b = (volPct - 100).coerceAtLeast(0)
            if (b > 0) {
                if (loud == null) loud = android.media.audiofx.LoudnessEnhancer(m.audioSessionId)
                loud?.setTargetGain(b * 15)   // مللي-ديسيبل: 100 → +15dB
                loud?.enabled = true
            } else { loud?.enabled = false }
        } catch (e: Throwable) { LogStore.err("music-boost", e) }
    }

    val current: Track? get() = queue.getOrNull(idx)
    val sessionId: Int get() = try { mp?.audioSessionId ?: 0 } catch (_: Throwable) { 0 }
    val isPlaying: Boolean get() = try { mp?.isPlaying == true } catch (_: Throwable) { false }
    val posMs: Int get() = try { if (ready) mp?.currentPosition ?: 0 else if (mp == null) resumeMs else 0 } catch (_: Throwable) { 0 }
    val durMs: Int get() = try { if (ready) mp?.duration ?: 0 else (current?.durMs ?: 0L).toInt() } catch (_: Throwable) { 0 }

    /** (v351) مكان الوقوف الفعلي لصوت يوتيوب: بيتحفظ بنفس مفتاح مشغّل الفيديو (lastpos) عشان لما تفتح الفيديو تاني يكمّل من هنا مش من قبل ما تخرج */
    private var lastYtPosSave = 0L
    private fun saveYtPos(force: Boolean = false) {
        try {
            val now = System.currentTimeMillis()
            if (!force && now - lastYtPosSave < 3000L) return
            val id = YtAudio.itemOf(current)?.id ?: return
            val p = posMs; if (p <= 1000) return
            lastYtPosSave = now
            Cfg.p.edit().putString("lastpos", "yt:" + id + "\t" + p).apply()
        } catch (_: Throwable) {}
    }
    private fun changed() { saveYtPos(); saveQueue(); main.post { for (l in listeners) { try { l() } catch (_: Throwable) {} }; MusicService.refresh() } }

    private val focusListener = AudioManager.OnAudioFocusChangeListener { c ->
        when (c) {
            AudioManager.AUDIOFOCUS_LOSS -> { resumeOnFocus = false; pause() }
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> { val was = isPlaying || resumeOnFocus; pause(); resumeOnFocus = was }
            AudioManager.AUDIOFOCUS_GAIN -> if (resumeOnFocus) { resumeOnFocus = false; resume() }
        }
    }
    private fun gainFocus() {
        val a = app ?: return
        try {
            val am = a.getSystemService(Context.AUDIO_SERVICE) as AudioManager
            // (v2403 — سبب «الأغاني بتقف بعد ٣-٤») كان بيعمل AudioFocusRequest جديد مع كل أغنية والطلب القديم
            // ما بيتسابش ولا مرة غير لما توقف الموسيقى خالص. بعد كام أغنية النظام بيبدأ يرفض الطلبات (أو بيسحب
            // الفوكس من الأبلكيشن)، فالصوت مايبدأش والتنقّل والمعلومات لسه شغالين. دلوقتي بنعيد استخدام نفس الطلب.
            val have = focusReq
            if (have != null) { am.requestAudioFocus(have); return }
            val r = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
                .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
                .setOnAudioFocusChangeListener(focusListener).build()
            focusReq = r
            val got = am.requestAudioFocus(r)
            if (got != AudioManager.AUDIOFOCUS_REQUEST_GRANTED) LogStore.add("🎵 فوكس الصوت اترفض ($got) — بنكمل من غير فوكس")
        } catch (_: Throwable) {}
    }
    private fun dropFocus() {
        val a = app ?: return
        try { focusReq?.let { (a.getSystemService(Context.AUDIO_SERVICE) as AudioManager).abandonAudioFocusRequest(it) } } catch (_: Throwable) {}
        focusReq = null
    }

    // (v2212) القايمة ومكان الوقوف بيتحفظوا عشان يرجعوا بعد قفل التطبيق (روابط يوتيوب المؤقتة لأ)
    private var resumeMs = 0
    private var savedQ: List<Track>? = null
    private var lastQSave = 0L
    private fun saveQueue(force: Boolean = true) {
        try {
            val now = System.currentTimeMillis()
            if (!force && now - lastQSave < 3000L) return
            val q = queue; val t = q.getOrNull(idx) ?: return
            if (YtAudio.isRemote(t.uri)) return
            val e = Cfg.p.edit()
            if (q !== savedQ) {
                val a = org.json.JSONArray()
                for (x in q) if (!YtAudio.isRemote(x.uri)) a.put(org.json.JSONObject().put("i", x.id).put("u", x.uri).put("t", x.title).put("a", x.artist).put("d", x.durMs).put("k", x.folderKey).put("n", x.folderName))
                e.putString("mus_queue", a.toString()); savedQ = q
            }
            val at = q.take(idx).count { !YtAudio.isRemote(it.uri) }
            e.putString("mus_queue_at", at.toString() + "\t" + (if (ready) posMs else resumeMs)).apply()
            lastQSave = now
        } catch (_: Throwable) {}
    }
    /** يرجّع آخر قايمة محفوظة من غير ما يشغّلها */
    fun restoreQueue(ctx: Context) {
        if (queue.isNotEmpty()) return
        try {
            app = ctx.applicationContext
            val a = org.json.JSONArray(Cfg.str("mus_queue", "[]"))
            val l = ArrayList<Track>()
            for (i in 0 until a.length()) { val o = a.getJSONObject(i); l.add(Track(o.getLong("i"), o.getString("u"), o.optString("t"), o.optString("a"), o.optLong("d"), o.optString("k"), o.optString("n"))) }
            if (l.isEmpty()) return
            val at = Cfg.str("mus_queue_at", "0\t0").split('\t')
            queue = l; savedQ = l
            idx = (at.getOrNull(0)?.toIntOrNull() ?: 0).coerceIn(0, l.size - 1)
            resumeMs = at.getOrNull(1)?.toIntOrNull() ?: 0
            changed()
        } catch (_: Throwable) {}
    }
    /** الزرار الأحمر: وقّف وامسح القايمة المحفوظة */
    fun wipeQueue() {
        main.post {
            stopAll()
            try { savedQ = null; resumeMs = 0; Cfg.p.edit().remove("mus_queue").remove("mus_queue_at").apply() } catch (_: Throwable) {}
        }
    }

    fun play(ctx: Context, q: List<Track>, i: Int, fromHistory: Boolean = false, startMs: Int = 0) {
        if (i !in q.indices) return
        app = ctx.applicationContext
        if (volWatch == null) volWatch = SysVol.watch(ctx.applicationContext) { syncSys() }   // (v302) زراري الفوليوم بيغيّروا التضخيم فورًا حتى والشاشة مقفولة/المشغّل مقفول
        syncSys()
        if (!fromHistory && queue === q && idx in q.indices && idx != i) { history.add(idx); if (history.size > 50) history.removeAt(0) }
        if (queue !== q) { history.clear(); played.clear() }
        played.add(q[i].uri)
        queue = q; idx = i; resumeMs = startMs; ready = false; endedNow = false; endSince = 0L; wantPlay = true; pendingNext = -1; ytBroken = false
        if (!stallOn) { stallOn = true; stallPos = -1; stallSince = 0L; stallResumes = 0; main.postDelayed(stallTick, 1000L) }   // (v1309)
        release()
        MusicService.start(ctx.applicationContext)
        gainFocus()
        val t = q[i]
        try { if (!YtAudio.isRemote(t.uri)) { RecentSongs.add(t.uri); PubHistory.add("a", "music", t.title, t.uri) } } catch (_: Throwable) {}   // (v337) روابط يوتيوب مؤقتة: مش بتتسجّل في «آخر المشغّل»
        openPlayer(ctx.applicationContext, t, startMs)   // (v343) startMs: تحويل فيديو→صوت يكمّل من نفس المكان
        changed()
        prefetch()
    }
    /** (v2351) بدّل القايمة من غير ما الأغنية الشغّالة تتقطع */
    fun adopt(l: List<Track>): Boolean {
        val cu = current ?: return false
        val i = l.indexOfFirst { it.uri == cu.uri }
        if (i < 0) return false
        queue = l; idx = i; history.clear(); pendingNext = -1
        changed(); prefetch()
        return true
    }
    /** (v2351) أغاني الموبايل: اللي بعدها واللي قبلها يتحمّلوا على التلفزيون فالتقليب فوري */
    private fun prefetch() {
        val a = app ?: return
        val t = current ?: return
        if (queue.size < 2 || !CastCache.isCast(t.uri)) return
        // (v2352) كذا أغنية قدّام: لو الموبايل نام أو الشبكة قطعت، التلفزيون يكمّل من اللي عنده
        val ahead = if (shuffle) emptyList() else (2..10).mapNotNull { queue.getOrNull((idx + it) % queue.size)?.uri }
        TvPrefetch.around(a, (listOfNotNull(neighbor(1)?.uri, neighbor(-1)?.uri, t.uri) + ahead).distinct())
    }
    /** (v2211) ضيف أغنية للقايمة الشغّالة: next = بعد الحالية على طول. false = مفيش حاجة شغّالة */
    fun enqueue(t: Track, next: Boolean): Boolean {
        if (idx !in queue.indices) return false
        val l = ArrayList(queue)
        if (next) {
            val at = idx + 1
            l.add(at, t)
            for (i in history.indices) if (history[i] >= at) history[i] = history[i] + 1
            queue = l; pendingNext = at
        } else { l.add(t); queue = l; pendingNext = -1 }
        changed()
        return true
    }
    /** (v2212) شيل (to = -1) أو حرّك أغنية في القايمة وهي شغّالة — الشغّالة نفسها ماتتشالش */
    fun editQueue(from: Int, to: Int): Boolean {
        if (from !in queue.indices || idx !in queue.indices) return false
        if (to == -1 && from == idx) return false
        if (to != -1 && to !in queue.indices) return false
        val order = ArrayList<Int>(queue.indices.toList())
        order.removeAt(from)
        if (to != -1) order.add(to, from)
        val old = queue
        val h = history.map { order.indexOf(it) }.filter { it >= 0 }
        history.clear(); history.addAll(h)
        queue = order.map { old[it] }
        idx = order.indexOf(idx); pendingNext = -1
        changed()
        return true
    }
    private fun peekRandom(): Int {
        if (queue.size <= 1) return 0
        if (pendingNext in queue.indices && pendingNext != idx) return pendingNext
        val recent = HashSet(history.takeLast(queue.size / 2)).apply { add(idx) }
        val pool = queue.indices.filter { it !in recent }.ifEmpty { queue.indices.filter { it != idx } }
        val n = pool[rnd.nextInt(pool.size)]
        pendingNext = n
        return n
    }
    private fun randomOther(): Int { val n = peekRandom(); pendingNext = -1; return n }
    /** (v195) الأغنية اللي هتشتغل لو داس التالي (d=1) أو السابق (d=-1) — للعرض بس (الغلاف على جنب الأسطوانة) */
    fun neighbor(d: Int): Track? {
        if (queue.size < 2 || idx !in queue.indices) return null
        if (shuffle) return if (d > 0) queue.getOrNull(peekRandom()) else history.lastOrNull()?.let { queue.getOrNull(it) }
        val n = idx + d
        return queue.getOrNull(if (n in queue.indices) n else if (d > 0) 0 else queue.size - 1)
    }
    /**
     * (v341) صوت يوتيوب: الـqueue فيها فيديو واحد، فالتالي بييجي من قايمة التشغيل/المقترحات عن طريق Main.
     * ytStep(1) = التالي · ytStep(0) = إعادة جلب رابط نفس الفيديو (الرابط بيخلص). بترجّع true لو اتعامل معاها.
     * الأغنية الحالية بتفضل شغّالة لحد ما اللي بعدها يجهز (مش بنوقفها).
     */
    @Volatile var ytStep: ((Int) -> Boolean)? = null
    @Volatile private var ytRetryId = Long.MIN_VALUE

    // (v1309) رقيب تجمّد بث صوت يوتيوب: أحيانًا الرابط بيبعت شوية ثواني ويقف من غير خطأ (المشغّل بيفضل «شغّال» والموضع ثابت).
    // لو الموضع ثابت 6 ثواني وإحنا المفروض بنشغّل = انقطاع بث → نجيب رابط جديد ونكمّل من نفس الثانية (ytStep(0) بيمرّر الموضع). بحد أقصى 4 مرات ورا بعض.
    private var stallPos = -1
    private var stallSince = 0L
    private var stallResumes = 0
    private var stallOn = false
    private var endedNow = false
    private var endSince = 0L
    private var endPos = -1
    private var errRow = 0
    private val stallTick = object : Runnable {
        override fun run() {
            try {
                val t = current
                val p = posMs
                if (wantPlay && ready) saveQueue(false)
                val d = durMs
                // (v2181) «الأغنية خلصت» مابتوصلش من المشغّل على بعض الأجهزة: بنكتشفها بنفسنا (وقف لوحده، أو الموضع ثابت في الآخر)
                if (t != null && wantPlay && ready && !endedNow && p > 0 && (!isPlaying || (d > 0 && p >= d - 1500 && p == endPos))) {
                    if (endSince == 0L) endSince = System.currentTimeMillis()
                    else if (System.currentTimeMillis() - endSince > 2500L) { endSince = 0L; LogStore.add("🎵 الأغنية وقفت في $p/$d من غير إشارة نهاية"); onEnded() }
                } else endSince = 0L
                endPos = p
                if (t != null && wantPlay && ready && !endedNow && isYtStream(t.uri) && (d <= 0 || p < d - 2500)) {
                    if (p == stallPos) {
                        if (stallSince == 0L) stallSince = System.currentTimeMillis()
                        else if (System.currentTimeMillis() - stallSince > 6000L) {
                            stallSince = 0L; stallPos = -1
                            if (stallResumes < 4) {
                                stallResumes++
                                if (ytStep?.invoke(0) == true) { main.postDelayed(this, 3000L); return }
                            }
                        }
                    } else {
                        // الموضع بيتحرك: البث سليم. نصفّر عدّاد الاستئنافات بعد ما نعدّي نقطة التجمّد السابقة
                        if (stallResumes > 0 && p > stallPos + 4000) stallResumes = 0
                        stallPos = p; stallSince = 0L
                    }
                } else { stallPos = -1; stallSince = 0L }
            } catch (_: Throwable) {}
            main.postDelayed(this, 1000L)
        }
    }
    private fun ytFailed(t: Track) {
        // أول فشل لنفس الفيديو: نجيب رابط جديد تلقائي. تاني فشل: نقف ونسيب الزرار ▶ يعيد المحاولة
        if (ytRetryId != t.id && ytStep?.invoke(0) == true) { ytRetryId = t.id; return }
        wantPlay = false; ytBroken = true; changed()
    }
    @Volatile private var ytBroken = false

    /** التالي/السابق بالزرار — بيلف دايمًا (حتى لو التكرار مقفول) */
    /** (v2363) أغاني الموبايل على التلفزيون لينكات http بس مش يوتيوب */
    private fun isYtStream(u: String) = YtAudio.isRemote(u) && !CastCache.isCast(u)
    fun step(d: Int) {
        if (queue.isEmpty()) return
        val a = app ?: return
        val cu = current
        if (TvAudio.remote()) { TvAudio.want = d; return }   // القايمة على الموبايل
        if (cu != null && isYtStream(cu.uri)) {   // (v341) صوت يوتيوب: مفيش «سابق» — بيرجّع لأول الفيديو بس
            if (d < 0) { seekTo(0); return }
            if (ytStep?.invoke(1) != true) Notice.show(a, "مفيش أغنية تالية")
            return
        }
        if (d < 0 && posMs > 3000) { seekTo(0); return }   // السابق بعد 3 ثواني = من أول الأغنية
        if (shuffle) {
            if (d < 0) { if (history.isNotEmpty()) play(a, queue, history.removeAt(history.size - 1), true) else seekTo(0); return }
            play(a, queue, randomOther()); return
        }
        val n = idx + d
        if (n in queue.indices) play(a, queue, n) else play(a, queue, if (d > 0) 0 else queue.size - 1)
    }
    /** الأغنية خلصت لوحدها */
    private fun onEnded() {
        val a = app ?: return
        if (queue.isEmpty()) return
        if (endedNow) return
        endedNow = true
        try { if (mode != 2) current?.let { TvPrefetch.drop(a, it.uri) } } catch (_: Throwable) {}   // (v2377) الأغنية خلصت: امسح نسختها المحمّلة على التلفزيون
        LogStore.add("🎵 خلصت ${idx + 1}/${queue.size} · تكرار=$mode · عشوائي=$shuffle")
        // (v2180) المشغّل بيسيب قفل الصحيان لما الأغنية تخلص: بنمسكه لحد ما اللي بعدها يتجاب (الشاشة مقفولة)
        try { (a.getSystemService(Context.POWER_SERVICE) as android.os.PowerManager).newWakeLock(android.os.PowerManager.PARTIAL_WAKE_LOCK, "joyboy:next").acquire(30_000L) } catch (_: Throwable) {}
        if (sleepEndOfTrack) { sleepEndOfTrack = false; wantPlay = false; try { mp?.seekTo(0) } catch (_: Throwable) {}; changed(); return }   // (v200) مؤقت النوم: آخر الأغنية
        val cu = current
        if (mode != 2 && TvAudio.remote()) { TvAudio.want = 1; wantPlay = false; changed(); return }
        if (mode != 2 && cu != null && isYtStream(cu.uri) && ytStep?.invoke(1) == true) return   // (v341) صوت يوتيوب: كمّل على الفيديو التالي
        when {
            mode == 2 -> { endedNow = false; try { mp?.seekTo(0); mp?.start() } catch (_: Throwable) {}; changed() }
            shuffle && mode == 1 -> play(a, queue, randomOther())
            shuffle -> {   // التكرار مقفول: كل أغنية مرة واحدة وبعدين يقف
                val left = queue.indices.filter { queue[it].uri !in played }
                if (left.isEmpty()) { played.clear(); current?.let { played.add(it.uri) }; wantPlay = false; try { mp?.pause(); mp?.seekTo(0) } catch (_: Throwable) {}; changed() }
                else { val n = if (pendingNext in left) pendingNext else left[rnd.nextInt(left.size)]; pendingNext = -1; play(a, queue, n) }
            }
            mode == 1 -> play(a, queue, if (idx + 1 in queue.indices) idx + 1 else 0)
            else -> if (idx + 1 in queue.indices) play(a, queue, idx + 1) else { wantPlay = false; try { mp?.pause(); mp?.seekTo(0) } catch (_: Throwable) {}; changed(); LogStore.add("🎵 القايمة خلصت: " + (idx + 1) + "/" + queue.size + " — وقفت (مفيش تكرار)") }   // (v2402) سطر واضح: وقف لأن القايمة خلصت ولا لأن التشغيل فشل
        }
    }
    fun toggle() { if (isPlaying || (wantPlay && !ready && mp != null)) pause() else resume() }
    fun resume() {
        val cu = current
        if (cu != null && isYtStream(cu.uri) && ytBroken) { ytBroken = false; wantPlay = true; if (ytStep?.invoke(0) == true) { changed(); return } }   // (v341) الرابط خلص/فشل: ▶ بيجيب رابط جديد
        val m = mp
        if (m == null) { app?.let { if (queue.isNotEmpty()) play(it, queue, idx.coerceAtLeast(0), startMs = resumeMs) }; return }
        wantPlay = true; endedNow = false; gainFocus()
        if (ready) { try { m.start() } catch (_: Throwable) {}; applySpeed() }
        changed()
    }
    fun pause() { resumeOnFocus = false; saveYtPos(true); wantPlay = false; try { if (mp?.isPlaying == true) mp?.pause() } catch (_: Throwable) {}; changed() }
    fun seekTo(ms: Int) { endedNow = false; if (mp == null) resumeMs = ms; if (ready) try { mp?.seekTo(ms) } catch (_: Throwable) {}; changed() }
    private fun release() { try { loud?.release() } catch (_: Throwable) {}; loud = null; try { mp?.release() } catch (_: Throwable) {}; mp = null; ready = false }
    /** إيقاف نهائي (زرار ✕ في الإشعار) */
    fun stopAll() {
        sleepAtMs = 0L; sleepEndOfTrack = false; main.removeCallbacks(sleepTick)
        saveYtPos(true); saveQueue()
        wantPlay = false; release(); dropFocus(); queue = emptyList(); idx = -1
        app?.let { MusicService.stop(it) }
        changed()
    }
}

/** (v190) خدمة foreground لتشغيل الموسيقى في الخلفية: إشعار تحكم (⏮ ⏯ ⏭ ✕) + MediaSession (أزرار السماعة والشاشة المقفولة) */
class MusicService : Service() {
    private val main = Handler(Looper.getMainLooper())
    private var session: MediaSession? = null
    private var recv: BroadcastReceiver? = null

    override fun onBind(i: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        inst = this
        try {
            val s = MediaSession(this, "subtitler-music")
            s.setCallback(object : MediaSession.Callback() {
                override fun onPlay() { MusicEngine.resume() }
                override fun onPause() { MusicEngine.pause() }
                override fun onSkipToNext() { MusicEngine.step(1) }
                override fun onSkipToPrevious() { MusicEngine.step(-1) }
                override fun onSeekTo(pos: Long) { MusicEngine.seekTo(pos.toInt()) }
                override fun onStop() { MusicEngine.stopAll() }
            })
            s.isActive = true
            session = s
        } catch (e: Throwable) { LogStore.err("music-session", e) }
        val r = object : BroadcastReceiver() {
            override fun onReceive(c: Context?, i: Intent?) {
                if (i?.action == AudioManager.ACTION_AUDIO_BECOMING_NOISY) { MusicEngine.pause(); return }
                when (i?.getStringExtra("cmd")) {
                    "prev" -> MusicEngine.step(-1); "next" -> MusicEngine.step(1); "toggle" -> MusicEngine.toggle()
                    "close" -> MusicEngine.stopAll()
                    "noisy" -> MusicEngine.pause()
                }
            }
        }
        recv = r
        try {
            val f = IntentFilter(ACT); f.addAction(AudioManager.ACTION_AUDIO_BECOMING_NOISY)
            if (Build.VERSION.SDK_INT >= 33) registerReceiver(r, f, Context.RECEIVER_NOT_EXPORTED) else registerReceiver(r, f)
        } catch (e: Throwable) { LogStore.err("music-recv", e) }
    }

    override fun onStartCommand(i: Intent?, flags: Int, startId: Int): Int {
        val n = build()
        if (Build.VERSION.SDK_INT >= 29) startForeground(ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK) else startForeground(ID, n)
        return START_NOT_STICKY
    }

    private fun pi(cmd: String, code: Int): PendingIntent =
        PendingIntent.getBroadcast(this, 100 + code, Intent(ACT).setPackage(packageName).putExtra("cmd", cmd), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)

    private fun act(res: Int, label: String, cmd: String, code: Int): Notification.Action =
        Notification.Action.Builder(Icon.createWithResource(this, res), label, pi(cmd, code)).build()

    private fun clock(ms: Int): String {
        val s = (ms / 1000).coerceAtLeast(0)
        return if (s >= 3600) String.format("%d:%02d:%02d", s / 3600, s / 60 % 60, s % 60) else String.format("%02d:%02d", s / 60, s % 60)
    }

    private fun build(): Notification {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.createNotificationChannel(NotificationChannel(CH, "تشغيل الموسيقى", NotificationManager.IMPORTANCE_LOW).apply { setShowBadge(false) })
        val t = MusicEngine.current
        val playing = MusicEngine.isPlaying
        val dur = MusicEngine.durMs; val pos = MusicEngine.posMs
        val title = t?.title ?: "الموسيقى"
        // (v1855 — بطلب علي) الفنان والألبوم من ميتاداتا الأغنية (نفس مصدر الكلمات) لو الملف مفيهوش
        val meta = try { t?.let { TrackMeta.cached(this, it) } } catch (_: Throwable) { null }
        val who = listOf(t?.artist ?: "", meta?.artist ?: "").firstOrNull { it.isNotBlank() } ?: ""
        val alb = meta?.album ?: ""
        val sub = (if (who.isNotBlank()) who + (if (alb.isNotBlank()) " · " + alb else "") + " · " else "") + (if (dur > 0) "${clock(pos)} / ${clock(dur)}" else "")
        val open = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_REORDER_TO_FRONT).putExtra("tab", "music"), PendingIntent.FLAG_IMMUTABLE)
        try {
            session?.setMetadata(MediaMetadata.Builder().putString(MediaMetadata.METADATA_KEY_TITLE, title)
                .putString(MediaMetadata.METADATA_KEY_ARTIST, who).putString(MediaMetadata.METADATA_KEY_ALBUM, alb).putLong(MediaMetadata.METADATA_KEY_DURATION, dur.toLong().coerceAtLeast(0)).build())
            session?.setPlaybackState(PlaybackState.Builder()
                .setActions(PlaybackState.ACTION_PLAY or PlaybackState.ACTION_PAUSE or PlaybackState.ACTION_PLAY_PAUSE or PlaybackState.ACTION_SEEK_TO or PlaybackState.ACTION_SKIP_TO_NEXT or PlaybackState.ACTION_SKIP_TO_PREVIOUS or PlaybackState.ACTION_STOP)
                .setState(if (playing) PlaybackState.STATE_PLAYING else PlaybackState.STATE_PAUSED, pos.toLong(), if (playing) 1f else 0f).build())
        } catch (_: Throwable) {}
        val b = Notification.Builder(this, CH)
            .setContentTitle(title).setContentText(sub)
            .setSmallIcon(R.drawable.ic_stat_sub)
            .setContentIntent(open).setOngoing(playing).setOnlyAlertOnce(true)
            .setVisibility(Notification.VISIBILITY_PUBLIC)
            .addAction(act(android.R.drawable.ic_media_previous, "السابق", "prev", 1))
            .addAction(act(if (playing) android.R.drawable.ic_media_pause else android.R.drawable.ic_media_play, if (playing) "إيقاف" else "تشغيل", "toggle", 2))
            .addAction(act(android.R.drawable.ic_media_next, "التالي", "next", 3))
            .addAction(act(android.R.drawable.ic_menu_close_clear_cancel, "إغلاق", "close", 4))
        try { t?.let { TrackMeta.coverBitmap(this, it) }?.let { b.setLargeIcon(it) } } catch (_: Throwable) {}   // (v1855) غلاف الأغنية في الإشعار
        val ms = Notification.MediaStyle().setShowActionsInCompactView(0, 1, 2)
        try { session?.sessionToken?.let { ms.setMediaSession(it) } } catch (_: Throwable) {}
        b.setStyle(ms)
        return b.build()
    }

    private fun refreshNow() {
        try { (getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager).notify(ID, build()) } catch (e: Throwable) { LogStore.err("music-notif", e) }
    }

    override fun onDestroy() {
        try { MusicEngine.stopAll() } catch (_: Throwable) {}   // (v1785 — تدقيق2-5) مسح التطبيق من Recents كان بيسيب الصوت شغّال بلا تحكم
        if (inst === this) inst = null
        try { recv?.let { unregisterReceiver(it) } } catch (_: Throwable) {}
        try { session?.isActive = false; session?.release() } catch (_: Throwable) {}
        super.onDestroy()
    }

    companion object {
        private const val CH = "music_ctl"
        private const val ID = 78
        const val ACT = "com.tttt.subtitler.MUSIC_CMD"
        @Volatile private var inst: MusicService? = null
        fun start(c: Context) { try { c.startForegroundService(Intent(c, MusicService::class.java)) } catch (_: Exception) {} }
        fun stop(c: Context) { try { c.stopService(Intent(c, MusicService::class.java)) } catch (_: Exception) {} }
        fun refresh() { val s = inst ?: return; s.main.post { s.refreshNow(); try { WidgetHub.poke(s) } catch (_: Throwable) {} } }
    }
}

/** (v2351) كاش على التلفزيون: الحالية واللي قبلها، و(v2352) لحد ١٠ أغاني قدّام */
object TvPrefetch {
    private val io = java.util.concurrent.Executors.newSingleThreadExecutor { r -> Thread(r).also { it.isDaemon = true } }
    private const val MAX = 60L * 1024 * 1024
    private const val TOTAL = 300L * 1024 * 1024
    @Volatile private var gen = 0
    private fun dir(c: Context) = java.io.File(c.cacheDir, "tvmusic")
    private fun file(c: Context, u: String): java.io.File {
        val p = u.substringBefore('?').split('/')
        return java.io.File(dir(c), (p.getOrNull(p.size - 2) ?: u.hashCode().toString()) + "." + p.last().substringAfterLast('.', "mp3"))
    }
    fun local(c: Context, u: String): java.io.File? = file(c, u).takeIf { it.isFile && it.length() > 0L }
    /** (v2377) خلصت الأغنية: امسح نسختها من كاش التلفزيون */
    fun drop(c: Context, u: String) {
        val a = c.applicationContext
        io.execute { try { file(a, u).delete() } catch (_: Throwable) {} }
    }
    fun around(c: Context, urls: List<String>) {
        val app = c.applicationContext
        val mine = ++gen
        io.execute {
            try {
                if (mine != gen) return@execute
                dir(app).mkdirs()
                val keep = urls.map { file(app, it).name }.toSet()
                dir(app).listFiles()?.forEach { if (it.name !in keep) it.delete() }
                for (u in urls) {
                    if (mine != gen) break   // القايمة اتحرّكت: الطلب الأحدث يكمّل
                    if ((dir(app).listFiles()?.sumOf { it.length() } ?: 0L) > TOTAL) break
                    if (!TvKeep.wants(u) && local(app, u) == null) fetch(app, u)
                }
            } catch (e: Throwable) { LogStore.err("TvPrefetch", e) }
        }
    }
    private fun fetch(c: Context, u: String) {
        val out = file(c, u)
        val part = java.io.File(out.path + ".part")
        var h: java.net.HttpURLConnection? = null
        try {
            h = java.net.URL(u).openConnection() as java.net.HttpURLConnection
            h.connectTimeout = 4000; h.readTimeout = 15000
            val len = h.contentLength.toLong()
            if (h.responseCode != 200 || len <= 0L || len > MAX) return
            h.inputStream.use { i -> part.outputStream().use { o -> i.copyTo(o, 65536) } }
            if (part.length() == len) part.renameTo(out)
        } catch (e: java.io.IOException) { LogStore.add("🎵 تحميل مسبق ما تمّش: " + (e.message ?: "")) }
        finally { part.delete(); h?.disconnect() }
    }
}
