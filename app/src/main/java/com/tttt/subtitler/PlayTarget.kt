package com.tttt.subtitler

import android.app.Activity
import android.content.Intent

/**
 * (v543 م3/م4) وصف فيديو للتشغيل. نفس حقول المواصفة (م0-ب) + how (video / video_tr) عشان يوتيوب يترجم على التلفزيون.
 * headers مفاتيحها: ref · ua · cookie (نفس /open).
 */
data class MediaSpec(
    val uri: String? = null,
    val url: String? = null,
    val audioUrl: String? = null,
    val headers: Map<String, String> = emptyMap(),
    val title: String = "",
    val ytid: String? = null,
    val startMs: Long = 0L,
    val how: String = ""
)

/**
 * (v543) «وضع التلفزيون» على الموبايل: لو مفعّل، أي فيديو بيتبعت للتلفزيون بدل ما يشتغل على الموبايل.
 * قرار علي: التلفزيون مش متصل = مفيش تشغيل على الموبايل (إعادة المحاولة بس).
 * (v554) بعد الإرسال بس إشعار — مفيش شاشة تحكم على الموبايل (الريموت اتلغى).
 */
object PlayTarget {
    const val KEY = "tv_mode"

    fun enabled(): Boolean = Cfg.bool(KEY, false)

    /** (v560) اسم الفيديو اللي شغّال دلوقتي على التلفزيون (اتبعت من الموبايل ده) — الكبسولة «اسم ✕» بتظهر طول ما هو مش null */
    @Volatile var nowTitle: String? = null
    /** (v809) مصدر الفيديو الشغّال (ملف/رابط) عشان لقطات المعاينة على شريط التقدم في الريموت */
    @Volatile var nowSrc: String? = null
    @Volatile var nowHeaders: Map<String, String> = emptyMap()
    /** (v662) بعد ✕ على الكبسولة: ما نكتشفش «فيديو شغّال على التلفزيون» تاني قبل الوقت ده (لحد ما التلفزيون يقفل المشغّل فعلًا) */
    @Volatile var noAutoUntil = 0L


    /** (v560) يقفل الفيديو على التلفزيون (الأمر close) ويشيل الكبسولة فورًا */
    fun closeOnTv(ctx: android.content.Context, done: (Boolean) -> Unit = {}) {
        nowTitle = null; nowSrc = null; noAutoUntil = System.currentTimeMillis() + 10_000L; TvQueue.clear(); CastServer.clear(); TvModeFab.refresh()
        val app = ctx.applicationContext
        Thread {
            var ok = false
            try {
                RemoteClient.init(app)
                if (RemoteClient.lastTv() != null && RemoteClient.ensureConnected(app, 6000L)) { RemoteClient.player("close"); ok = true }
            } catch (e: Throwable) { LogStore.err("PlayTarget:close", e) }
            done(ok)
        }.also { it.isDaemon = true }.start()
    }

    /**
     * @return true = PlayTarget مسك الطلب (اتبعت للتلفزيون أو اتعرض خطأ) وإنت ما تكمّلش محلي؛
     *         false = وضع التلفزيون مقفول (أو الجهاز نفسه تلفزيون/مفيش حاجة تتبعت) — كمّل السلوك المحلي زي ما كان.
     */
    /** (v680) اختيار «على الموبايل» من النافذة: الاستدعاء الجاي لـ open (إعادة تشغيل نفس الطلب) يكمّل محلي */
    @Volatile private var phoneOnce = false

    /** (v694) الطابور / «كمّل على الموبايل»: الفيديو الجاي يتشغّل على الموبايل حتى لو «وضع التلفزيون» شغّال (مرة واحدة، وتتلغي لوحدها بعد 8 ثواني لو ماحدش استهلكها) */
    fun allowPhoneOnce() {
        if (!enabled()) return
        phoneOnce = true
        android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({ phoneOnce = false }, 8000L)
    }

    /**
     * (v680) وضع التلفزيون شغّال: بدل ما كل فيديو يروح للتلفزيون غصب (وده كان بيقطع اللي شغّال عليه)، بتظهر نافذة «تشغّله فين؟ 📺 تلفزيون / 📱 موبايل».
     * [again] = إعادة تنفيذ نفس الطلب من الأول (لو اخترت الموبايل بيتنادى ومعاه open بترجّع false فيكمّل محلي).
     */
    fun open(act: Activity, spec: MediaSpec, again: (() -> Unit)? = null): Boolean {
        if (!enabled()) return false
        if (phoneOnce) { phoneOnce = false; return false }
        if (again != null && !DeviceUi.isTv(act)) {
            askWhere(act, spec.title, { force(act, spec) }, { phoneOnce = true; try { again() } finally { phoneOnce = false } })
            return true
        }
        return force(act, spec)
    }

    /** (v680) نافذة «تشغّله فين؟» — إغلاقها من برّه = إلغاء (ما بيحصلش حاجة، واللي شغّال على التلفزيون يكمّل) */
    fun askWhere(act: Activity, title: String, onTv: () -> Unit, onPhone: () -> Unit) {
        if (!Design.isNeo()) return askWhereClassic(act, title, onTv, onPhone)
        try {
            val msg = title.ifBlank { "الفيديو" } + (if (nowTitle != null) "\n\n📺 شغّال دلوقتي على التلفزيون: " + nowTitle else "")
            val th = Themes.current(); val ui = Ui(act, th); val den = act.resources.displayMetrics.density
            val box = android.widget.LinearLayout(act).apply {
                orientation = android.widget.LinearLayout.VERTICAL; layoutDirection = I18n.pageDir
                setPadding(ui.dp(14), 0, ui.dp(14), ui.dp(18))
            }
            box.addView(ui.text("تشغّله فين؟", 20f, th.text, true).apply { gravity = android.view.Gravity.CENTER })
            box.addView(ui.text(msg, 13f, th.muted).apply { gravity = android.view.Gravity.CENTER; setPadding(0, ui.dp(6), 0, ui.dp(12)) })
            val row = android.widget.LinearLayout(act).apply { layoutDirection = I18n.pageDir }
            var dlg: android.app.Dialog? = null
            fun card(icon: String, label: String, on: Boolean, tag: String, run: () -> Unit) {
                val c = ui.text(icon + "\n" + label, 16f, th.text, true).apply {
                    gravity = android.view.Gravity.CENTER; background = JbUi.surface(th, 17 * den, den, on)
                    isClickable = true; isFocusable = true
                    setOnClickListener { dlg?.dismiss(); try { run() } catch (e: Throwable) { LogStore.err(tag, e) } }
                }
                Glass.pressable(c)
                row.addView(c, android.widget.LinearLayout.LayoutParams(0, ui.dp(150), 1f).apply { marginStart = ui.dp(4); marginEnd = ui.dp(4) })
            }
            card("📺", "عرض", true, "PlayTarget:askTv") { CastServer.keepNext = false; onTv() }
            card("📥", "عرض ونقل", false, "PlayTarget:askKeep") { CastServer.keepNext = true; onTv() }
            card("📱", "على الموبايل", false, "PlayTarget:askPhone", onPhone)
            box.addView(row)
            dlg = JbSheet.show(act, box)
        } catch (e: Throwable) { LogStore.err("PlayTarget:askWhere", e); onTv() }
    }

    /**
     * نفس open بس من غير فحص «وضع التلفزيون»: لما الشخص نفسه اختار التلفزيون (مثلًا من «مكتبة التلفزيون»).
     * false = مفيش حاجة تتبعت (الجهاز نفسه تلفزيون، أو مفيش رابط صالح).
     */
    fun force(act: Activity, spec: MediaSpec, onSent: (() -> Unit)? = null): Boolean {   // (v619) onSent: بعد ما الفيديو يتفتح على التلفزيون (مشغّل الموبايل بيوقّف نفسه)
        if (DeviceUi.isTv(act)) return false
        val local = isLocal(spec.uri)   // (v564) فيديو من الموبايل نفسه ← الموبايل يقدّمه والتلفزيون يسحبه على دفعات
        val target = if (local) "cast" else (targetUrl(spec) ?: return false)
        try { RemoteClient.init(act) } catch (_: Throwable) {}
        if (RemoteClient.lastTv() == null) {
            Notice.show(act, "📺 مفيش تلفزيون متصل — دوس الزرار العايم 📺 أو اخرج من وضع التلفزيون", 4200L)
            return true
        }
        // (v1762) الموبايل مابقاش يسأل «كمّل من حيث وقفت؟» — السؤال على نسخة التلفزيون بس
        send(act, spec, target, local, onSent)
        return true
    }

    /** (v564) ملف على الموبايل (مش tv:// ولا لينك) */
    fun isLocal(u: String?): Boolean = !u.isNullOrEmpty() && !u.startsWith(LibraryCore.SCHEME, true) && (u.startsWith("content:", true) || u.startsWith("file:", true) || u.startsWith("/"))

    /** الرابط اللي هيتبعت للتلفزيون، أو null لو مفيش حاجة تتبعت (مثلًا ملف محلي على الموبايل) */
    internal fun targetUrl(spec: MediaSpec): String? {
        val id = spec.ytid
        if (!id.isNullOrEmpty()) return YtHistory.watchUrl(id)
        val u = spec.uri
        if (!u.isNullOrEmpty() && LibraryCore.idOf(u) != null) return u
        val w = spec.url
        if (!w.isNullOrEmpty() && (w.startsWith("http://", true) || w.startsWith("https://", true))) return w
        return null
    }


    /** (v810) 🚨: مسح سجل المشاهدة كله على الجهاز ده: آخر المشغّلة + سجل المشاهدة (متصفح/يوتيوب/ملفات) + سجل يوتيوب + الفيديوهات المصطادة (حتى المخفي). مابيمسحش الفيديوهات نفسها ولا الترجمة المحفوظة */
    fun wipeWatchHistory(ctx: android.content.Context) {
        try { Recents.clearAll(ctx) } catch (e: Throwable) { LogStore.err("PlayTarget:wipeRecents", e) }
        try { PubHistory.clear("v", null) } catch (e: Throwable) { LogStore.err("PlayTarget:wipePub", e) }
        try { YtHistory.clear(ctx) } catch (e: Throwable) { LogStore.err("PlayTarget:wipeYt", e) }
        try { WebVideos.removeMany(ctx, WebVideos.load(ctx).map { it.id }.toSet()) } catch (e: Throwable) { LogStore.err("PlayTarget:wipeWeb", e) }
    }

    /** (v2072) 🚨 الطوارئ: نفس wipeWatchHistory بس للجلسة دي بس (من وقت since) */
    fun wipeWatchHistorySince(ctx: android.content.Context, since: Long) {
        try { Recents.clearSince(ctx, since) } catch (e: Throwable) { LogStore.err("PlayTarget:wipeRecentsSince", e) }
        try { PubHistory.clearSince(since) } catch (e: Throwable) { LogStore.err("PlayTarget:wipePubSince", e) }
        try { YtHistory.clearSince(ctx, since) } catch (e: Throwable) { LogStore.err("PlayTarget:wipeYtSince", e) }
        try { WebVideos.wipeSince(ctx, since) } catch (e: Throwable) { LogStore.err("PlayTarget:wipeWebSince", e) }
    }

    /**
     * (v558) مسح سجل على التلفزيون (تطبيق التلفزيون منفصل عن الموبايل فبنبعتله أمر /clear). what = "browser" | "yt".
     * بيشتغل في وضع التلفزيون بس (لازم يكون متصل)، من غير ما يعطّل الواجهة.
     */
    fun clearTvHistory(ctx: android.content.Context, what: String) {
        if (!enabled() || DeviceUi.isTv(ctx)) return
        val app = ctx.applicationContext
        Thread {
            try {
                RemoteClient.init(app)
                if (RemoteClient.lastTv() != null && RemoteClient.ensureConnected(app, 6000L))
                    RemoteClient.postJson("/clear", org.json.JSONObject().put("what", what))
            } catch (e: Throwable) { LogStore.err("PlayTarget:clearTv", e) }
        }.also { it.isDaemon = true }.start()
    }

    private fun send(act: Activity, spec: MediaSpec, target0: String, local: Boolean = false, onSent: (() -> Unit)? = null) {
        Notice.show(act, "📺 بوصّل بالتلفزيون…", 2500L)
        if (local) PermAsk.battery(act) {}   // البث من الموبايل محتاج التطبيق يفضل صاحي في الخلفية
        Thread {
            var started = false   // (v1975) true = التلفزيون أكّد إنه فتح المشغّل فعلاً
            val er: String? = try {
                if (!RemoteClient.ensureConnected(act, 8000L)) "ما قدرتش أوصل للتلفزيون — اتأكد إنه شغّال وعلى نفس الواي فاي"
                else {
                    TvSync.pushDisplayNow()   // (v568) إعدادات العرض من الموبايل توصل التلفزيون قبل الفيديو
                    // (v2309) ملف صوت من الموبايل يفتح مشغّل الموسيقى على التلفزيون، مش مشغّل الفيديو (كان بيظهر صورة الغلاف بس)
                    val audioFile = local && spec.how != Links.VIDEO_TR && spec.uri?.let { u ->
                        (try { act.contentResolver.getType(android.net.Uri.parse(u))?.startsWith("audio/") == true } catch (_: Throwable) { false }) || Links.kind(u) == Links.Kind.AUDIO
                    } == true
                    val how = if (audioFile) Links.AUDIO else spec.how
                    val target = if (local) CastServer.publish(act, spec.uri ?: "", spec.title) else target0
                    if (target == null) "ما قدرتش أجهّز الفيديو للإرسال — اتأكد إن الموبايل على الواي فاي والملف موجود"
                    else {
                        // (v1975) لوج واضح: اللي بيتبعت فعلاً للتلفزيون (من غير توكنات) + رد التلفزيون الحقيقي
                        LogStore.add("📺 ← تلفزيون · محلي=" + local + " · how=" + how.ifBlank { "auto" } + " · " + target.take(180))
                        val out = RemoteClient.openLinkFull(
                            target, spec.title, how,
                            spec.headers["ref"] ?: "", spec.headers["ua"] ?: "", spec.headers["cookie"] ?: "", spec.startMs
                        )
                        started = out.started
                        LogStore.add("📺 → رد التلفزيون · code=" + out.code + " · فتح المشغّل=" + (if (out.started) "أيوه" else "لأ") + (if (out.err != null) " · " + out.err else ""))
                        out.err
                    }
                }
            } catch (e: Throwable) { LogStore.err("PlayTarget:send", e); "حصلت مشكلة" }
            act.runOnUiThread {
                if (act.isFinishing || act.isDestroyed) return@runOnUiThread
                if (er == null) {
                    TvQueue.keep(spec.uri)
                    try { onSent?.invoke() } catch (_: Throwable) { }
                    // (v554) مفيش شاشة ريموت/متحكم على الموبايل: الفيديو اشتغل على التلفزيون وبتتحكم من ريموت التلفزيون
                    // (v1975) الإشعار ما يقولش «اتفتح» غير لما التلفزيون يأكّد التشغيل — غير كده بيقول اتبعت ومستني التأكيد
                    val suffix = if (spec.title.isNotBlank()) " — " + spec.title else ""
                    Notice.show(act, if (started) "📺 اتفتح على التلفزيون$suffix" else "📺 اتبعت للتلفزيون — مستني تأكيد التشغيل$suffix", 3200L)
                    TvModeFab.miniReset(spec.startMs.coerceAtLeast(0L)); nowTitle = spec.title.ifBlank { "فيديو على التلفزيون" }; nowSrc = (if (local) spec.uri else (spec.url ?: target0)); nowHeaders = spec.headers; TvModeFab.refresh()   // (v560) كبسولة «اسم ✕» · (v761) بقت مشغّل مصغّر بشريط بيتحرك
                    // (v761) ما بقاش بيفتح صفحة المشغّل على الموبايل — التحكم من الريموت (🎮) أو من المشغّل المصغّر
                } else {
                    GAlert(act).setTitle("⚠ ما اتبعتش للتلفزيون").setMessage(er)
                        .setPositiveButton("🔄 إعادة المحاولة") { _, _ -> send(act, spec, target0, local, onSent) }
                        .setNegativeButton("إغلاق", null).show()
                }
            }
        }.also { it.isDaemon = true }.start()
    }

    // ── الشكل القديم (قبل v2299) — ممنوع يتعدّل ──
    private fun askWhereClassic(act: Activity, title: String, onTv: () -> Unit, onPhone: () -> Unit) {
        try {
            val msg = title.ifBlank { "الفيديو" } + (if (nowTitle != null) "\n\n📺 شغّال دلوقتي على التلفزيون: " + nowTitle else "")
            GAlert(act).setTitle("تشغّله فين؟").setMessage(msg)
                .setNeutralButton("📥 عرض ونقل") { _, _ -> CastServer.keepNext = true; try { onTv() } catch (e: Throwable) { LogStore.err("PlayTarget:askKeep", e) } }
                .setPositiveButton("📺 على التلفزيون") { _, _ -> CastServer.keepNext = false; try { onTv() } catch (e: Throwable) { LogStore.err("PlayTarget:askTv", e) } }
                .setNegativeButton("📱 على الموبايل") { _, _ -> try { onPhone() } catch (e: Throwable) { LogStore.err("PlayTarget:askPhone", e) } }
                .show()
        } catch (e: Throwable) { LogStore.err("PlayTarget:askWhere", e); onTv() }
    }
}

/**
 * (v568/v569) مزامنة إعدادات الموبايل مع التلفزيون: أي إعداد بتغيّره على الموبايل وهو متصل بالتلفزيون (أو في «وضع التلفزيون»)
 * بيتبعت للتلفزيون ويتطبّق فورًا. ولما الموبايل يتصل بالتلفزيون (أو قبل ما أي فيديو يتفتح عليه) بتتبعت لقطة كاملة بكل الإعدادات
 * (خط/خلفية/حجم الترجمة، اللغة، محرك الترجمة والتفريغ، اللهجة، النغمة…) + مفاتيح المحرك، عشان التلفزيون يبقى نسخة من الموبايل.
 * المستثنى: المظهر والثيم وإعدادات شكل التلفزيون نفسه وكل حاجة خاصة بالجهاز (شوف BrainRpc.allowed).
 */
object TvSync {
    private val h = android.os.Handler(android.os.Looper.getMainLooper())
    private val pend = HashMap<String, String>()
    private val flush = Runnable {
        val m = synchronized(pend) { HashMap(pend).also { pend.clear() } }
        if (m.isNotEmpty()) LinkSession.setCfg(m)
    }
    private val keysRun = Runnable {
        Thread { try { if (RemoteClient.state == RemoteClient.St.CONNECTED && RemoteClient.hasKeys()) RemoteClient.sendKeys() } catch (e: Throwable) { LogStore.err("TvSync:keys", e) } }
            .also { it.isDaemon = true }.start()
    }
    /** المفاتيح اللي بتتزامن: كل الإعدادات ما عدا المستثنى (BrainRpc.allowed) */
    fun syncable(k: String): Boolean = BrainRpc.allowed(k)
    private fun live(): Boolean = PlayTarget.enabled() || RemoteClient.state == RemoteClient.St.CONNECTED

    fun install(ctx: android.content.Context) {
        if (DeviceUi.isTv(ctx)) return
        Cfg.onPut = { k, v ->
            if (live()) {
                if (syncable(k) && (Cfg.tvOv != null || Cfg.str("tv_sync_off", "0") != "1")) { synchronized(pend) { pend[k] = v }; h.removeCallbacks(flush); h.postDelayed(flush, 350L) }   // مجمّع 350ms عشان السلايدرز
                else if (k in RemoteClient.KEY_FIELDS || k == "e.groq.keys" || k == "e.groq.tkeys") { h.removeCallbacks(keysRun); h.postDelayed(keysRun, 1500L) }          // تغيير في المفاتيح ← يتبعت مرة واحدة بعد ما تسكت
            }
        }
    }

    /** (v569) لقطة كاملة بكل الإعدادات (blocking — من thread خلفي بس). اتنادت أول ما الموبايل يتصل وقبل فتح أي فيديو على التلفزيون */
    fun pushAllNow(withKeys: Boolean = true) {
        try {
            var set = org.json.JSONObject(); var size = 0
            fun post() { if (set.length() > 0) RemoteClient.postJson("/cfg", org.json.JSONObject().put("set", set)); set = org.json.JSONObject(); size = 0 }
            for ((k, v) in Cfg.p.all) {
                if (Cfg.str("tv_sync_off", "0") == "1") break   // (v727) المزامنة التلقائية للتلفزيون مقفولة
                if (v == null || !(v is String || v is Boolean || v is Int || v is Long || v is Float)) continue
                if (!syncable(k)) continue
                val sv = CfgCodec.str(v, "")
                if (sv.length > 20_000) continue
                if (size + sv.length > 60_000) post()   // سيرفر التلفزيون بيقبل جسم لحد 256KB (والعربي بايتين للحرف) ← دفعات
                set.put(k, sv); size += sv.length + k.length
            }
            post()
            if (withKeys) RemoteClient.sendKeys()
            HotspotLink.push()   // (v2346)
        } catch (e: Throwable) { LogStore.err("TvSync:push", e) }
    }

    /** اسم قديم (v568): بقى بيبعت كل الإعدادات */
    fun pushDisplayNow() = pushAllNow(false)

}
