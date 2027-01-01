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
import android.content.pm.ActivityInfo
import android.view.ViewGroup
import android.app.PictureInPictureParams
import android.content.res.Configuration
import android.os.Build
import android.util.Rational

// (v2377) اتفصل من Main.kt من غير تغيير في السلوك: النسخ الاحتياطي وما بعده

// ===== (v215) نسخة احتياطية كاملة: حفظ في ملف / استرجاع من ملف / استرجاع آخر نسخة تلقائية =====
/** (v469) D4 بحث شامل موحّد: بيفتّش في مكتبة الفيديو + الموسيقى + سجل يوتيوب + أقسام الإعدادات، والدوسة على أي نتيجة بتقفز لها على طول */
internal fun MainActivity.globalSearch(q0: String) {
    val thx = Themes.current()
    val dens = resources.displayMetrics.density
    fun px(n: Int) = (n * dens).toInt()
    val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; layoutDirection = com.tttt.subtitler.I18n.pageDir; setPadding(px(14), px(12), px(14), px(10)); setBackgroundColor(thx.bg) }
    val et = android.widget.EditText(this).apply { hint = "🔎 دوّر في المكتبة وسجل يوتيوب والإعدادات"; textSize = 15f; setSingleLine(); setText(q0); setTextColor(thx.text); setHintTextColor(thx.muted); layoutDirection = com.tttt.subtitler.I18n.pageDir }
    val box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
    val sv = android.widget.ScrollView(this).apply { addView(box); isVerticalScrollBarEnabled = false }
    col.addView(et, LinearLayout.LayoutParams(-1, -2)); col.addView(sv, LinearLayout.LayoutParams(-1, (resources.displayMetrics.heightPixels * 0.55f).toInt()).apply { topMargin = px(8) })
    val d = GDialog(this); d.setContentView(col)
    d.window?.setBackgroundDrawable(android.graphics.drawable.ColorDrawable(thx.bg))
    fun head(t: String) = android.widget.TextView(this).apply { text = t; textSize = 12.5f; setTextColor(thx.muted); setTypeface(typeface, android.graphics.Typeface.BOLD); setPadding(px(8), px(14), px(8), px(4)) }
    fun row(t: String, sub: String, f: () -> Unit) = android.widget.TextView(this).apply { text = if (sub.isEmpty()) t else t + "\n" + sub; textSize = 14f; setTextColor(thx.text); setPadding(px(14), px(11), px(14), px(11)); setOnClickListener { try { d.dismiss() } catch (_: Throwable) {}; f() } }
    fun run(q: String) {
        box.removeAllViews()
        if (q.length < 2) { box.addView(android.widget.TextView(this).apply { text = "اكتب حرفين على الأقل"; textSize = 13f; setTextColor(thx.muted); setPadding(px(8), px(22), px(8), px(8)) }); return }
        try { val vs = libUi?.searchHits(q)?.take(8) ?: emptyList(); if (vs.isNotEmpty()) { box.addView(head("🎬 فيديوهات المكتبة")); for (v in vs) box.addView(row("🎬 " + v.title, v.folderName) { libUi?.playItem(v) }) } } catch (_: Throwable) {}
        try { val ms = musicUi?.lib?.searchHits(q)?.take(8) ?: emptyList(); if (ms.isNotEmpty()) { box.addView(head("🎵 الموسيقى")); for (v in ms) box.addView(row("🎵 " + v.title, v.folderName) { showTabFn(1); musicUi?.lib?.playItem(v) }) } } catch (_: Throwable) {}
        try { val hs = (PubHistory.list("v", "youtube") + PubHistory.list("a", "youtube")).filter { it.title.contains(q, true) }.take(8); if (hs.isNotEmpty()) { box.addView(head("🕘 سجل يوتيوب")); for (hh in hs) box.addView(row("▶ " + hh.title, "من سجل المشاهدة") { playYt(hh.ref, hh.title, false) }) } } catch (_: Throwable) {}
        val ss = SettingsTabs.sections.filter { it.label.contains(q, true) || it.sub.contains(q, true) }
        if (ss.isNotEmpty()) { box.addView(head("⚙️ أقسام الإعدادات")); for (sec in ss) box.addView(row(sec.label, sec.sub) { settingsShow?.invoke(sec.id) }) }
        if (box.childCount == 0) box.addView(android.widget.TextView(this).apply { text = "مفيش نتائج — جرّب كلمة تانية"; textSize = 13f; setTextColor(thx.muted); setPadding(px(8), px(22), px(8), px(8)) })
        box.addView(row("🌐 ابحث في المتصفح عن «" + q.take(30) + "»", "") { webSearch(q) })
    }
    val hh2 = android.os.Handler(android.os.Looper.getMainLooper()); val go = Runnable { run(et.text.toString().trim()) }
    et.addTextChangedListener(object : android.text.TextWatcher {
        override fun afterTextChanged(e: android.text.Editable?) { hh2.removeCallbacks(go); hh2.postDelayed(go, 450L) }
        override fun beforeTextChanged(a: CharSequence?, b: Int, c: Int, dd: Int) {}
        override fun onTextChanged(a: CharSequence?, b: Int, c: Int, dd: Int) {}
    })
    run(q0.trim())
    d.show()
}

// (v469) D5 نسخة شاملة: كل الإعدادات (Backup.toJson) + ملف سجل المشاهدة/الاستئناف في JSON واحد — المفضلة والتقييمات وقوائم التشغيل والإحصائيات جوّه الإعدادات أصلًا فبتتسافر معاها
// (v1003) + قسم "studio": دوكيومنتات الاستوديو + intel + series/courses + فهرس الأصوات + excl/redact + علامة pinSet بس.
internal fun MainActivity.fullJson(): String = try { org.json.JSONObject().put("kind", "subtitler-full").put("ver", 469).put("cfg", Backup.toJson()).put("recent", try { File(filesDir, "recent.json").readText() } catch (_: Throwable) { "" }).toString() } catch (e: Throwable) { LogStore.err("Main:fullJson", e); Backup.toJson() }


internal fun MainActivity.fullToFile() {
    try { saveCfgFn?.invoke() } catch (_: Throwable) {}
    val stamp = java.text.SimpleDateFormat("yyyyMMdd-HHmm", java.util.Locale.US).format(java.util.Date())
    try { startActivityForResult(Intent(Intent.ACTION_CREATE_DOCUMENT).apply { addCategory(Intent.CATEGORY_OPENABLE); type = "application/json"; putExtra(Intent.EXTRA_TITLE, "Subtitler-full-$stamp.json") }, 63) }
    catch (e: Throwable) { LogStore.err("Main:fullSave", e); Notice.show(this, "⚠ مش قادر أفتح اختيار الملف", 2600L) }
}
internal fun MainActivity.fullFromFile() {
    try { startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT).apply { addCategory(Intent.CATEGORY_OPENABLE); type = "*/*" }, 64) }
    catch (e: Throwable) { LogStore.err("Main:fullOpen", e); Notice.show(this, "⚠ مش قادر أفتح اختيار الملف", 2600L) }
}
internal fun MainActivity.restoreFull(txt: String) {
    val o = try { org.json.JSONObject(txt) } catch (_: Throwable) { null }
    if (o == null || !o.has("cfg")) { restoreBackup(txt); return }   // ملف نسخة عادية (مش شاملة) — بيترجع بالمسار العادي
    try { val rec = o.optString("recent", ""); if (rec.isNotEmpty()) File(filesDir, "recent.json").writeText(rec) } catch (e: Throwable) { LogStore.err("Main:fullRecent", e) }
    restoreBackup(o.optString("cfg", ""))
}

internal fun MainActivity.backupToFile() {
    try { saveCfgFn?.invoke() } catch (_: Throwable) {}   // اللي اتكتب في الخانات ولسه ما اتحفظش
    val stamp = java.text.SimpleDateFormat("yyyyMMdd-HHmm", java.util.Locale.US).format(java.util.Date())
    try { startActivityForResult(Intent(Intent.ACTION_CREATE_DOCUMENT).apply { addCategory(Intent.CATEGORY_OPENABLE); type = "application/json"; putExtra(Intent.EXTRA_TITLE, "Subtitler-backup-$stamp.json") }, 61) }
    catch (e: Throwable) { LogStore.err("Main:backupSave", e); Notice.show(this, "⚠ مش قادر أفتح اختيار الملف", 2600L) }
}
internal fun MainActivity.backupFromFile() {
    try { startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT).apply { addCategory(Intent.CATEGORY_OPENABLE); type = "*/*" }, 62) }
    catch (e: Throwable) { LogStore.err("Main:backupOpen", e); Notice.show(this, "⚠ مش قادر أفتح اختيار الملف", 2600L) }
}
internal fun MainActivity.restoreAuto() {
    val j = Backup.readAuto(this)
    if (j == null) { Notice.show(this, "مفيش نسخة تلقائية على الجهاز", 2600L); return }
    val t = BackupCodec.timestamp(j)
    val d = if (t > 0) java.text.SimpleDateFormat("yyyy-MM-dd HH:mm", java.util.Locale.US).format(java.util.Date(t)) else "—"
    Notice.ask(this, "أسترجع النسخة التلقائية ($d)؟ هتتبدّل الإعدادات الحالية.", "استرجع", "لا", 6000L, { restoreBackup(j) }, { })
}
internal fun MainActivity.restoreBackup(json: String) {
    val n = try { Backup.apply(json) } catch (e: Throwable) { Notice.show(this, ("⚠ " + (e.message ?: "الملف مش صالح")).toString(), 3400L); return }
    noSaveCfg = true
    try { Extras.load() } catch (_: Throwable) {}
    Notice.show(this, ("✅ اتسترجع $n إعداد — بعيد فتح البرنامج").toString(), 2800L)
    if (!fromPlayer) intent?.putExtra("reopen_tab", "more")   // (v1393) صفوف النسخ اتنقلت جوه تبويب «عام»
    dismissSettings?.invoke()
    if (fromPlayer) finish() else recreate()
}
/** لمسة على دايرة الكليبورد: فيديو مباشر يشتغل على طول، يوتيوب يتفتح عن طريق يوتيوب، وغير كده شاشة الصيد */
/** فيديو من سجل «المصطادة»: يفتح بنفس الرابط والهيدرز ويكمّل من آخر مكان وقفت عنده. روابط يوتيوب بتنتهي — فبنفتح صفحة الفيديو */
internal fun MainActivity.playWeb(w: WebVid) {
    // (v1855 — بطلب علي) اللينك اللي خلص مابقاش بيطلّع رسالة على الرئيسية: بنفتح المشغّل زي أي فيديو والخطأ بيظهر جواه
    if (w.kind == "YT" && w.id.startsWith("yt:")) { playYt(w.id.removePrefix("yt:"), w.title, true, false); return }
    if (w.kind == "YT" && w.ref.isNotEmpty() && w.url.isEmpty()) { openLink(w.ref); return }
    // (v543 م4) وضع التلفزيون: الفيديو المصطاد بيتبعت للتلفزيون بنفس الهيدرز (Referer/UA/Cookie)
    if (PlayTarget.open(this, MediaSpec(url = w.url, headers = mapOf("ref" to w.ref, "ua" to w.ua, "cookie" to w.cookie), title = w.title, how = Links.VIDEO), { playWeb(w) })) return
    ensureKeys {
        startActivity(PlayerLauncher.intent(this).pipTask(this).apply {
            putExtra("url", w.url); putExtra("ref", w.ref); putExtra("ua", w.ua); putExtra("cookie", w.cookie)
            if (w.page.isNotEmpty()) putExtra("page", w.page)   // (v750)
            putExtra("title", w.title); putExtra("autotr", false)   // (v157) الترجمة بإيدك بس: زرار «ترجمة» في المشغّل
        })
    }
}
/** (v117) دخول مباشر لفيديو يوتيوب من معرّفه: بيجيب أحسن لينك فيه صوت وصورة ويفتح المشغّل (لو فشل بيفتح صفحته في المتصفح) */
internal fun MainActivity.playYt(id: String, title: String, translate: Boolean = true, auto: Boolean = translate, startMs: Long = 0L, handoff: YtPick? = null, retOv: String = "") {
    // (v543 م4) وضع التلفزيون شغّال: يوتيوب بيتبعت للتلفزيون على طول (ytid + مكان البداية) وبعدين شاشة الريموت — من غير سؤال
    if ((handoff == null || PlayTarget.enabled()) && id.length == 11 && PlayTarget.open(this, MediaSpec(ytid = id, title = title, startMs = startMs, how = if (translate) Links.VIDEO_TR else Links.VIDEO), if (handoff == null) ({ playYt(id, title, translate, auto, startMs, null, retOv) }) else null)) {
        return
    }
    if (!translate && handoff == null && startMs <= 0L && askTv(id, title, retOv)) return   // (v532) «تشغّله على التلفزيون؟»
    playYtHere(id, title, translate, auto, startMs, handoff, retOv)
}
internal fun MainActivity.playYtHere(id: String, title: String, translate: Boolean = true, auto: Boolean = translate, startMs: Long = 0L, handoff: YtPick? = null, retOv: String = "") {
    // (v339) مفتاح الترجمة الأول (لو ناقص بيسأل) وبعدها ندخل صفحة المشغّل فورًا
    if (translate) ensureKeys { ytStart(id, title, translate, auto, startMs, handoff, retOv) } else ytStart(id, title, translate, auto, startMs, handoff, retOv)
}
/** (v532) على الموبايل ومعاه تلفزيون مقترن: قبل ما فيديو يوتيوب يشتغل يسأل «تشغّله على التلفزيون؟». true = اتعرضت القايمة (والتشغيل هيكمّل من اختيارك) */
internal fun MainActivity.askTv(id: String, title: String, ret: String): Boolean {
    if (isFinishing || isDestroyed || fromPlayer || id.length != 11) return false
    if (DeviceUi.isTv(this)) return false
    val paired = try { RemoteClient.init(this); RemoteClient.lastTv() != null } catch (_: Throwable) { false }
    if (!paired) return false
    if (!ytTvMode) return false   // (v554) مفيش سؤال «تشغّله على التلفزيون؟»: بره وضع التلفزيون = الموبايل، جوّاه PlayTarget بيبعت لوحده
    if (Cfg.str("tv_ask", "1") == "0") return false   // (v1396) «متسألنيش تاني» بقت محترمة — المفتاح كان بيتكتب ومش بيتقرأ
    val b = GAlert(this).setTitle("📺 تشغّله على التلفزيون؟").setMessage(title.ifBlank { "فيديو يوتيوب" })
        .setPositiveButton("📺 على التلفزيون") { _, _ -> sendYtToTv(id, title, ret) }
        .setNegativeButton("📱 هنا في الموبايل") { _, _ -> playYtHere(id, title, false, false, 0L, null, ret) }
    b.setNeutralButton("📱 هنا ومتسألنيش تاني") { _, _ -> Cfg.put("tv_ask", "0"); playYtHere(id, title, false, false, 0L, null, ret) }   // (v1396) الزرار بقى بيظهر فعلًا — كان جوه شرط ميت (!ytTvMode بعد return false فوقه)
    b.show()
    return true
}
/** (v532) يبعت الفيديو للتلفزيون ويفتح شاشة تحكم مشغّل الفيديو على الموبايل (جودة · لغة · تقديم · صوت…) */
internal fun MainActivity.sendYtToTv(id: String, title: String, ret: String) {
    Notice.show(this, "📺 بوصّل بالتلفزيون…", 2500L)
    Thread {
        val er: String? = try {
            if (!RemoteClient.ensureConnected(this, 8000L)) "ما قدرتش أوصل للتلفزيون — اتأكد إنه شغّال وعلى نفس الواي فاي"
            else RemoteClient.openLink(YtHistory.watchUrl(id), title)
        } catch (e: Throwable) { LogStore.err("Main:ytToTv", e); "حصلت مشكلة" }
        runOnUiThread {
            if (isFinishing || isDestroyed) return@runOnUiThread
            if (er == null) {
                ytTvSent = true
                Notice.show(this, "📺 اتفتح على التلفزيون", 2800L)   // (v554) مفيش شاشة ريموت
            } else {
                GAlert(this).setTitle("⚠ ما اتبعتش للتلفزيون").setMessage(er)
                    .setPositiveButton("📱 شغّله هنا") { _, _ -> playYtHere(id, title, false, false, 0L, null, ret) }
                    .setNegativeButton("إغلاق", null).show()
            }
        }
    }.also { it.isDaemon = true }.start()
}
/** (v532) لينك يوتيوب مش فيديو (قناة / قايمة تشغيل / بحث): بيتفتح في تاب يوتيوب بتاع البرنامج مش في المتصفح */
internal fun MainActivity.openYtPage(u: String) {
    // (v1105 Y5) قناة/قايمة/بحث ← تبويب يوتيوب Joyboy (YtProUi.openUrl)؛ لو بحث بيتفتح في بحث التبويب
    try {
        showTabFn(4)
        val y = ytUi
        if (y != null && !y.openUrl(u)) {
            val q = Regex("[?&](?:search_query|q)=([^&]+)").find(u)?.groupValues?.get(1)
            if (q != null) y.voiceResult(java.net.URLDecoder.decode(q, "UTF-8"))
        }
    } catch (e: Throwable) { LogStore.err("Main:ytPage", e) }
}
/** (v339) بنفتح «صفحة المشغّل» فورًا (لودينج جواها) وبنجيب رابط الفيديو في الخلفية؛ لو فشل بنقفلها ونطلّع الدايلوج ونفضل في يوتيوب */
/** (v351) بنفتح المشغّل الكامل فورًا؛ هو اللي بيجيب رابط الفيديو ويحمّل جواه (من غير شاشة اللودينج السودا القديمة) */
internal fun MainActivity.ytStart(id: String, title: String, translate: Boolean, auto: Boolean, startMs: Long = 0L, handoff: YtPick? = null, retOv: String = "") {
    if (id.length != 11) { ytStartLegacy(id, title, translate, auto, startMs); return }
    ytLoadLaunched = true
    val ret = if (retOv.isNotEmpty()) retOv else if (curTab == 4) "yt" else ""
    if (handoff != null) {   // (v406) المشغّل المصغّر اتسلّم (YtHandoff): المشغّل الكامل بياخده شغّال من غير ما يجيب الرابط ويحمّل من الأول
        val pgItem = YtHandoff.pageItem; YtHandoff.pageItem = null   // (v1162) التكبير من الدوك = يرجع صفحة المشاهدة
        val pageCls = PlayerRegistry.chosen().ytPageClass   // (v2136) المشغّل المختار هو اللي بيتفتح؛ صفحة المشاهدة للأساسي بس
        val toPage = pageCls != null && pgItem != null && pgItem.id == id && !YtHandoff.pipNext && !DeviceUi.isTv(this)
        startActivity((if (toPage && pageCls != null) Intent(this, pageCls) else PlayerLauncher.intent(this)).let { i0 -> if (toPage) i0 else i0.pipTask(this) }.apply {   // (v1351) صفحة المشاهدة بتتفتح بالنسخة الشفافة (PlayerYtActivity) عشان الفيد يفضل ظاهر ورا السحب (بطلب علي)   // (v1346) الرجوع لصفحة المشاهدة من الدوك: نفس تاسك Main عشان السحب يكشف الفيد مش سواد
            putExtra("handoff", true)
            if (toPage && pgItem != null) { putExtra("ytpage", true); putExtra("ytchan", pgItem.channel); putExtra("ytchanurl", pgItem.channelUrl); putExtra("ytthumb", pgItem.thumb); putExtra("ytav", pgItem.avatar); putExtra("ytcid", pgItem.channelId); putExtra("ytcount", pgItem.count); putExtra("ytage", pgItem.age); putExtra("ytdur", pgItem.dur) }
            putExtra("url", handoff.url); putExtra("aurl", handoff.audio ?: ""); putExtra("ref", "https://www.youtube.com/"); putExtra("ua", handoff.ua)
            if (handoff.qlist.isNotEmpty()) putExtra("qlist", handoff.qlist)
            putExtra("title", title.ifBlank { handoff.title }); putExtra("ytid", id); putExtra("ytsrc", true)   // (v1994) مصدر يوتيوب
            putExtra("nosub", !translate); putExtra("autotr", auto); putExtra("ret", ret); if (startMs > 0L) putExtra("startms", startMs)
            // (v606) الخروج من التطبيق: المشغّل يدخل PiP أول ما يفتح
            if (YtHandoff.pipNext) {
                YtHandoff.pipNext = false
                putExtra("pip", true)
            }
        })
        if (toPage) overridePendingTransition(0, 0)   // (v1347) إلغاء كل أنيميشن وترانزيشن في قسم يوتيوب (بطلب علي): الرجوع من الدوك فوري
        return
    }
    if (ytPipF?.expandIfPlaying(id) == true) return   // (v1356) نفس الفيديو الشغّال في الـPiP: كبّره بدل مشغّل جديد من الصفر (بطلب علي)
    ytPipF?.dismissIfPlayingOther(id)   // (v1356)
    startActivity(PlayerLauncher.intent(this).pipTask(this).apply {
        putExtra("ytpend", true); putExtra("ytid", id); putExtra("title", title); putExtra("ytsrc", true)   // (v1994)
        putExtra("ref", "https://www.youtube.com/")
        putExtra("nosub", !translate); putExtra("autotr", auto); putExtra("ret", ret); if (startMs > 0L) putExtra("startms", startMs)
    })
}
/** (v1133) صفحة المشاهدة جوه المشغّل: المشغّل الحقيقي فوق وصفحة الفيديو تحته؛ التكبير بزرار ⛶ في نفس الأكتيفيتي */
internal fun MainActivity.ytStartPage(v: NpItem, startMs: Long, srcRect: android.graphics.Rect? = null, srcThumb: android.graphics.drawable.Drawable? = null) {
    ytLoadLaunched = true
    if (ytPipF?.expandIfPlaying(v.id) == true) return   // (v1356) نفس الفيديو الشغّال في الـPiP: كبّر المشغّل القائم بدل صفحة جديدة بسبينر (بطلب علي)
    ytPipF?.dismissIfPlayingOther(v.id)   // (v1356) فيديو مختلف بيتفتح: اقفل الـPiP القديم (بطلب علي)
    if (PlayerRegistry.chosen().ytPageClass == null) { if (curTab != 4) showTabFn(4); ytStart(v.id, v.title, false, false, startMs); return }   // (v2136) المشغّل المختار من غير صفحة مشاهدة: يفتح فيه على طول
    if (curTab != 4) showTabFn(4)   // (v1343) صفحة الفيديو بتتسحب لتحت وتكشف اللي وراها — يبقى دايمًا قايمة يوتيوب مش تبويب تاني (بطلب علي)
    val ret = if (curTab == 4) "yt" else ""
    val pi = Intent(this, PlayerRegistry.chosen().ytPageClass ?: PlayerYtActivity::class.java).apply {   // (v1351) صفحة يوتيوب بتتفتح بالنسخة الشفافة من المشغّل (ثيم المانيفست الشفاف بيخلّي الفيد ظاهر وراها وقت السحب) — التاسك نفسه زي v1346 (بطلب علي) صفحة يوتيوب بتفتح في نفس تاسك Main (من غير NEW_DOCUMENT): النافذة الشفافة بتكشف الفيد الحقيقي وراها وقت الفتح والسحب زي يوتيوب — التاسك المنفصل كان بيخلّي اللي وراها سواد (بطلب علي)
        putExtra("ytpend", true)
        putExtra("ytid", v.id); putExtra("ytsrc", true)   // (v1994)
        putExtra("title", v.title)
        putExtra("ref", "https://www.youtube.com/")
        if (try { YtHandoff.peek() != null } catch (_: Throwable) { false }) putExtra("handoff", true)   // (v1422) رجوع من الـPiP: نفس المشغّل الشغّال يتسلّم للصفحة من غير إعادة تحميل
        putExtra("nosub", true)
        putExtra("autotr", false)
        putExtra("ret", ret)
        if (startMs > 0L) putExtra("startms", startMs)
        putExtra("ytpage", true)
        putExtra("ytchan", v.channel)
        putExtra("ytchanurl", v.channelUrl)
        putExtra("ytthumb", v.thumb)
        putExtra("ytav", v.avatar)
        putExtra("ytcid", v.channelId)
        putExtra("ytcount", v.count)
        putExtra("ytage", v.age)
        putExtra("ytdur", v.dur)
    }
    startActivity(pi)   // (v1347) فتح فوري من غير أي أنيميشن أو ترانزيشن (بطلب علي: «مفيش انيميشن واحد يفضل ولا ترانزيشت») — أنيميشن ytExpandOpen اتشال بالكامل
    overridePendingTransition(0, 0)
}
internal fun MainActivity.ytStartLegacy(id: String, title: String, translate: Boolean, auto: Boolean, startMs: Long = 0L) {
    val tok = ++ytLoadTok; ytLoadLaunched = false
    val ret = if (curTab == 4) "yt" else ""   // الرجوع من المشغّل لصفحة يوتيوب بس لو إحنا جينا منها (مش من المكتبة)
    Thread {
        val best = try { YtExtract.fetchPick(id, Cfg.int("yt_maxh", 0)) } catch (_: Throwable) { null }   // (v889) من محرك MeeTube
        val np: YtPick? = null
        runOnUiThread {
            if (tok != ytLoadTok) return@runOnUiThread   // اتلغى (رجوع/✕) أو طلب أحدث
            if (isFinishing || isDestroyed) return@runOnUiThread
            if (best == null && np != null) {
                ytLoadLaunched = true
                startActivity(PlayerLauncher.intent(this).pipTask(this).apply {
                    putExtra("url", np.url); putExtra("aurl", np.audio ?: ""); putExtra("ref", "https://www.youtube.com/"); putExtra("ua", np.ua)
                    if (np.qlist.isNotEmpty()) putExtra("qlist", np.qlist)
                    putExtra("title", title.ifBlank { np.title }); putExtra("ytid", id); putExtra("ytsrc", true)   // (v1994)
                    putExtra("nosub", !translate); putExtra("autotr", auto); putExtra("ret", ret); if (startMs > 0L) putExtra("startms", startMs)
                })
                return@runOnUiThread
            }
            if (best == null) {
                // (v119) مفيش رمي أوتوماتيك على المتصفح: بنقولك السبب وإنت تختار (تعيد / تفتحه في المتصفح / تقفل)
                val why = YtExtract.lastWhy.ifBlank { "السبب مش معروف (راجع اللوج)" }
                GAlert(this).setTitle("⚠ ما قدرتش أجيب الفيديو")
                    .setMessage("يوتيوب ما رضيش يدّي لينك للفيديو ده من التطبيق.\n\n" + why)
                    .setPositiveButton("🔁 جرّب تاني") { _, _ -> ytStart(id, title, translate, auto, startMs) }
                    .setNeutralButton("🌐 افتحه في المتصفح") { _, _ -> openClintBrowser(YtHistory.watchUrl(id)) }
                    .setNegativeButton("إغلاق", null).show()
                return@runOnUiThread
            }
            val ttl = title.ifBlank { best.title }
            ytLoadLaunched = true
            startActivity(PlayerLauncher.intent(this).pipTask(this).apply {
                putExtra("url", best.url); putExtra("aurl", best.audio ?: ""); putExtra("qlist", best.optsJson()); putExtra("ref", "https://www.youtube.com/"); putExtra("ua", best.ua)
                putExtra("title", ttl); putExtra("ytid", id); putExtra("ytsrc", true)   // (v1994)
                putExtra("nosub", !translate); putExtra("autotr", auto); putExtra("ret", ret); if (startMs > 0L) putExtra("startms", startMs)
            })
        }
    }.apply { isDaemon = true }.start()
}
/** (v337) 🎧 صوت بس: بنجيب رابط الصوت بس (من غير داتا فيديو) ونشغّله في مشغّل الموسيقى — الاسم والمغني من عنوان الفيديو والكلمات/الغلاف بنفس طريقة الأغاني */
internal fun MainActivity.playYtAudio(id: String, title: String, channel: String, thumb: String, quiet: Boolean = false, startMs: Int = 0,
                preUrl: String? = null, preUa: String = "", preDur: Long = 0L) {
    MusicEngine.ytStep = { d -> ytAudioStep(d) }   // (v341) التالي/إعادة المحاولة لصوت يوتيوب
    YtNext.markPlayed(id)
    try { PubHistory.add("a", "youtube", title, id) } catch (_: Throwable) {}   // (v349) السجل العام
    try { YtHistory.add(this, id, title, channel, true) } catch (_: Throwable) {}   // (v407) سجل يوتيوب المنفصل
    // (v339) بنفتح مشغّل الموسيقى الكامل فورًا (لودينج مكان الألبوم) وبنفتكر إحنا جينا منين عشان نرجع لنفس المكان لما نقفله
    // (v341) quiet = تالي/إعادة محاولة: الأغنية الحالية تكمّل وإحنا ماشيين، من غير ما نغيّر الشاشة ولا نفتح لودينج
    val tok = ++ytAudTok
    // (v429) جاي من صفحة المشاهدة: رابط الصوت جاهز عندها — نشغّله فورًا من نفس الموضع من غير جلب جديد
    var pu = preUrl; var pua = preUa; var sm = startMs
    // (v351) رابط الصوت جاهز من مشغّل الفيديو: نشغّله فورًا (نفس المكان) من غير لودينج ولا جلب جديد
    if (pu != null && !quiet) {
        try {
            if (curTab != 1) musicReturnTab = curTab
            showTabFn(1)
            val tr = YtAudio.track(id, title, channel, thumb, YtPick(pu!!, null, pua.ifBlank { "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0 Mobile Safari/537.36" }, title, 0, "", preDur))
            MusicEngine.play(this, listOf(tr), 0, false, sm)
            musicOpenFn?.invoke()
            return
        } catch (e: Throwable) { LogStore.err("Main:preAudio", e) }   // فشل؟ نكمّل بالطريقة العادية تحت
    }
    if (!quiet) {
        if (curTab != 1) musicReturnTab = curTab
        showTabFn(1)
        musicUi?.showYtLoading(title, channel)
    }
    Thread {
        // (v354) أسرع: نفس الاستخراج السريع بتاع الفيديو (متوازي + كاش) وبعدها NewPipe كاحتياطي — والكاش بيخلّي التحويل لفيديو فوري
        val a = try { MtYt.audio(id, Cfg.int("yt_maxh", 0)) } catch (_: Throwable) { null }   // (v889) من محرك MeeTube
        runOnUiThread {
            if (tok != ytAudTok) return@runOnUiThread   // قفلت المشغّل أو دوست على حاجة تانية
            if (isFinishing || isDestroyed) return@runOnUiThread
            if (a == null) {
                if (!quiet) { musicUi?.endYtLoading(); musicUi?.closeFull() }   // ← بيرجّعك لصفحة يوتيوب (onFullClosed)
                else MusicEngine.pause()
                Notice.show(this, ("ما قدرتش أجيب صوت الفيديو ده — جرّب تاني أو شغّله فيديو").toString(), 3800L); return@runOnUiThread
            }
            val tr = YtAudio.track(id, title, channel, thumb, a)
            MusicEngine.play(this, listOf(tr), 0, false, startMs)
            if (!quiet) {
                musicOpenFn?.invoke()
                // (v345) اللودينج يفضل ظاهر لحد ما الصوت يشتغل فعلًا (مش لحد ما الرابط يتجاب) — حد أقصى 30 ثانية
                val hh = android.os.Handler(android.os.Looper.getMainLooper()); val t0 = System.currentTimeMillis()
                val poll = object : Runnable { override fun run() {
                    if (tok != ytAudTok || isFinishing || isDestroyed) return
                    if (MusicEngine.isPlaying || System.currentTimeMillis() - t0 > 30000L) { musicUi?.endYtLoading(); return }
                    hh.postDelayed(this, 200L)
                } }
                hh.postDelayed(poll, 200L)
            }
        }
    }.apply { isDaemon = true }.start()
}
/** (v337) ⬇ تحميل فيديو يوتيوب (صوت بس أو فيديو بالجودة الافتراضية) — مهمة في تبويب المهام، والملف في التنزيلات/Subtitler، ومعلوماته بتتسجّل (إعدادات يوتيوب ← التحميلات المسجّلة) */
/** (v716) فيديو (مش صوت) من غير جودة محدّدة ← بيسأل عن الجودة الأول (قايمة الجودات الحقيقية للفيديو). maxH >= 0 = الجودة اتحدّدت (0 = الأعلى) */
internal fun MainActivity.ytDownload(n: NpItem, audioOnly: Boolean, maxH: Int = -1, mp3: Boolean? = null) {
    if (audioOnly && mp3 == null) { Mp3.ask(this) { ytDownload(n, true, maxH, it) }; return }   // (v2228)
    if (!audioOnly && maxH < 0) { TvDl.where(this, { ytDownloadAsk(n) }, { TvDl.yt(this, n.id, n.title) }); return }   // (v1485) متصل بالتلفزيون: يسأل الأول «تلفزيون ولا موبايل؟» قبل منتقي الجودة
    val app = applicationContext
    val nm = n.title.ifBlank { n.id } + (if (!audioOnly && maxH > 0) " [${maxH}p]" else "")
    TaskCenter.add(app, "download", (if (audioOnly) "🎧 " else "⬇ ") + nm) { t ->
        t.msg = "بجيب الرابط…"; TaskCenter.changed()
        var res: Pair<Boolean, String> = Pair(false, "")
        for (att in 0..2) {   // (v2076) 403 = الرابط اتقفل: نبلّغ المحرك ونجيب رابط من مصدر تاني (لحد 3 مرات)
            val p = (if (audioOnly) MtYt.audio(n.id) else MtYt.pick(n.id, maxH.coerceAtLeast(0))) ?: throw java.io.IOException("ما قدرتش أجيب رابط التحميل")
            val hs = mapOf("User-Agent" to p.ua, "Referer" to "https://www.youtube.com/")
            val job = if (audioOnly) Downloader.Job(nm, p.url, null, false, 1, hs, true)
                      else Downloader.Job(nm, p.url, p.audio, p.url.contains(".m3u8", true), p.h, hs)
            job.ytId = n.id   // (v2227)
            job.mp3 = mp3 == true
            job.ctl.cancelled = false; job.ctl.paused = false
            job.ctl.ext = { t.cancelled }
            t.onCancel = { job.ctl.cancelled = true }
            t.onPause = { pz -> job.ctl.paused = pz }
            res = Downloader.run(app, job) { what, pct -> t.pct = pct.coerceIn(0, 99); t.msg = what; TaskCenter.changed() }
            if (res.first || t.cancelled || att == 2 || !res.second.contains("403")) break
            t.msg = "الرابط اتقفل (403) — بجرّب مصدر تاني…"; TaskCenter.changed()
            MtYt.mediaForbidden(n.id)
        }
        if (!res.first) throw java.io.IOException(res.second)
        t.msg = ""; t.outPath = res.second
        Downloader.takeLastOut()?.let { t.outUri = it.first; t.mime = it.second }   // (v472) دوسة على المهمة الخالصة تفتح الفيديو
    }
    Notice.show(this, ("⬇ اتضاف للتحميل — تابعه من «مركز التحميل»").toString(), 3000L)
}
/** (v716) بيجيب جودات الفيديو ويعرض قايمة الاختيار؛ لو جودة واحدة بس أو الجلب فشل بيحمّل على طول */
internal fun MainActivity.ytDownloadAsk(n: NpItem) {
    Notice.show(this, "⏳ بجيب الجودات…", 1500L)
    Thread {
        val opts = try { DlQuality.fromQlist(MtYt.video(n.id, 0)?.qlist ?: "") } catch (_: Throwable) { emptyList() }
        runOnUiThread {
            if (isFinishing || isDestroyed) return@runOnUiThread
            if (opts.size <= 1) ytDownload(n, false, opts.firstOrNull()?.h ?: 0)
            else DlQuality.show(this, "⬇ اختار جودة التحميل", opts, { ytDownload(n, true) }) { o -> ytDownload(n, false, o.h) }
        }
    }.apply { isDaemon = true }.start()
}
/** (v472) دوسة على مهمة خالصة في صفحة المهام = افتح الفيديو/الصوت اللي طلع منها في مشغّل البرنامج */
internal fun MainActivity.openTaskOutput(t: TaskItem) {
    val u: Uri? = t.outUri ?: (if (t.outPath.startsWith("/") && java.io.File(t.outPath).isFile) Uri.fromFile(java.io.File(t.outPath)) else if (t.state != 2 && t.partPath.isNotEmpty() && java.io.File(t.partPath).isFile) Uri.fromFile(java.io.File(t.partPath)) else null)
    if (u == null) { Notice.show(this, ("الملف مش متاح للفتح من هنا — موجود في: " + t.outPath.take(60)).toString(), 3400L); return }
    play("", u, !t.mime.startsWith("audio"))
}
internal fun MainActivity.playClip(c: ClipVideo) {
    fun go(u: String, ref: String, ua: String) {
        if (ref.isEmpty() && ua.isEmpty()) { play(u, null); return }
        ensureKeys { startActivity(PlayerLauncher.intent(this).pipTask(this).apply { putExtra("url", u); putExtra("ref", ref); putExtra("ua", ua) }) }
    }
    if (c.playUrl.isNotEmpty()) { go(c.playUrl, c.ref, c.ua); return }
    val id = YtExtract.videoId(c.url)
    if (id == null) { openLink(c.url); return }   // مش يوتيوب ومفيش رابط مباشر: شاشة الصيد في المتصفح
    playYt(id, c.title.takeIf { it.isNotBlank() && it != c.url } ?: "", true, false)   // (v358) لينك يوتيوب: بيتفتح عن طريق يوتيوب
}
/** (v708) أزرار دواير الكليبورد بعد ما الفيديو يتلقط في الخلفية: tv أحمر · dl أزرق · tr أخضر (شاهد وترجم) · watch أصفر (شاهد بس). أي نوع فيديو (يوتيوب/فيسبوك/لينك مباشر/صفحة) */
internal fun MainActivity.clipAction(act: String, c: ClipVideo) {
    if (isFinishing || isDestroyed) return
    val direct = c.playUrl.isNotEmpty()
    val yid = if (c.kind == "YT" || !direct) YtExtract.videoId(c.url) else null
    val title = c.title.takeIf { it.isNotBlank() && it != c.url } ?: ""
    if (yid == null && !direct) { clipResolveThen(act, c.url); return }   // لسه ما اتلقطش: نلقطه الأول وبعدين ننفّذ
    when (act) {
        "dl1080", "dl720", "dl480", "dl360", "dlaudio" -> if (yid != null) {
            val audio = act == "dlaudio"
            ytDownload(NpItem(yid, title.ifBlank { yid }, "", "", "https://i.ytimg.com/vi/$yid/hqdefault.jpg", 0L, -1L, "", 0, c.url), audio, if (audio) -1 else (act.removePrefix("dl").toIntOrNull() ?: 720))
        } else if (direct) clipDownload(c, title) else openLink(c.url)
        "watch" -> if (yid != null) playYt(yid, title, false, false) else if (direct) clipPlay(c, true) else openLink(c.url)
        "tr" -> if (yid != null) playYt(yid, title, true, true) else if (direct) clipPlay(c, false) else openLink(c.url)
        "tv" -> {
            val ok = when {
                yid != null -> PlayTarget.force(this, MediaSpec(ytid = yid, title = title, how = Links.VIDEO))
                direct -> PlayTarget.force(this, MediaSpec(url = c.playUrl, headers = mapOf("ref" to c.ref, "ua" to c.ua, "cookie" to (try { android.webkit.CookieManager.getInstance().getCookie(c.playUrl) ?: "" } catch (_: Throwable) { "" })), title = title, how = Links.VIDEO))
                else -> { Links.sendToTv(this, c.url); true }
            }
            if (!ok) Notice.show(this, "📺 ما اتبعتش للتلفزيون", 3000L)
        }
        "dl" -> when {
            yid != null -> ytDownload(NpItem(yid, title.ifBlank { yid }, "", "", "https://i.ytimg.com/vi/$yid/hqdefault.jpg", 0L, -1L, "", 0, c.url), false)
            direct -> clipDownload(c, title)
            else -> openLink(c.url)
        }
    }
}
internal fun MainActivity.clipResolveThen(act: String, url: String) {
    if (clipBusy) { Notice.show(this, "⏳ لسه بدوّر على الفيديو…", 2000L); return }
    clipBusy = true
    Notice.show(this, "⏳ بدوّر على الفيديو في اللينك…", 8000L)
    Thread {
        val r = try { ClipWatch.resolve(this, url) } catch (e: Throwable) { LogStore.err("Main:clipResolve", e); null }
        runOnUiThread {
            clipBusy = false
            if (isFinishing || isDestroyed) return@runOnUiThread
            if (r != null && (r.playUrl.isNotEmpty() || r.kind == "YT")) clipAction(act, r)
            else GAlert(this).setTitle("ما لقتش فيديو في اللينك")
                .setMessage("ممكن ما يكونش فيديو، أو محتاج يتفتح في المتصفح عشان يتلقط.")
                .setPositiveButton("🧭 افتح المتصفح") { _, _ -> openLink(url) }
                .setNegativeButton("إلغاء", null).show()
        }
    }.apply { isDaemon = true }.start()
}
/** لينك اتشارك للبرنامج: نسأل الأول */
internal fun MainActivity.askShared(url: String) {
    val acts = arrayOf("watch", "tr", "dl", "tv", "web")
    GAlert(this).setTitle("تعمل إيه باللينك؟")
        .setItems(arrayOf("▶ شغّل في المشغّل", "🌐 شغّل وترجم", "⬇ تحميل", "📺 على التلفزيون", "🧭 افتح في المتصفح")) { _, i ->
            if (acts[i] == "web") openLinkAs(url, Links.WEB) else clipAction(acts[i], ClipVideo(url, "", null, "", "WEB"))
        }.setNegativeButton("إلغاء", null).show()
}
/** (v708) تشغيل فيديو مباشر من دايرة الكليبورد بنفس الهيدرز (Referer/UA)؛ noSub = شاهد بس من غير ترجمة */
internal fun MainActivity.clipPlay(c: ClipVideo, noSub: Boolean) {
    val u = c.playUrl
    if (c.ref.isEmpty() && c.ua.isEmpty()) { play(u, null, false, false, noSub); return }
    val go = { startActivity(PlayerLauncher.intent(this).pipTask(this).apply { putExtra("url", u); putExtra("ref", c.ref); putExtra("ua", c.ua); putExtra("title", c.title); putExtra("nosub", noSub); putExtra("autotr", !noSub) }) }
    if (noSub) go() else ensureKeys { go() }
}
/** (v708) تحميل فيديو مباشر (mp4/HLS) — مهمة في تبويب «المهام» زي تحميل المتصفح */
internal fun MainActivity.clipHeaders(c: ClipVideo): HashMap<String, String> {
    val hd = HashMap<String, String>()
    if (c.ua.isNotEmpty()) hd["User-Agent"] = c.ua
    if (c.ref.isNotEmpty()) hd["Referer"] = c.ref
    val ck = try { android.webkit.CookieManager.getInstance().getCookie(c.playUrl) ?: "" } catch (_: Throwable) { "" }
    if (ck.isNotEmpty()) hd["Cookie"] = ck
    return hd
}
/** (v716) HLS: بيجيب الجودات من الماستر ويسأل تحمّل بأنهي واحدة (جودة واحدة بس ← بيحمّل على طول) */
internal fun MainActivity.clipAskHls(c: ClipVideo, title: String) {
    Notice.show(this, "⏳ بجيب الجودات…", 1500L)
    val hd = clipHeaders(c)
    Thread {
        val vs = try { Downloader.variants(c.playUrl, hd) } catch (_: Throwable) { emptyList() }
        val sz = if (vs.size > 1) try { Downloader.variantBytes(vs, hd) } catch (_: Throwable) { emptyList() } else emptyList()   // (v975) الحجم الكلي لكل جودة
        runOnUiThread {
            if (isFinishing || isDestroyed) return@runOnUiThread
            if (vs.size <= 1) clipDownload(c, title, vs.firstOrNull()?.url ?: c.playUrl, vs.firstOrNull()?.h ?: 0)
            else DlQuality.show(this, "⬇ اختار جودة التحميل",
                vs.mapIndexed { i, v -> DlQuality.Opt(Downloader.variantLabel(v, sz.getOrElse(i) { 0L }), v.h, v.url, null, true) }, null) { o -> clipDownload(c, title, o.url, o.h) }
        }
    }.apply { isDaemon = true }.start()
}
internal fun MainActivity.clipDownload(c: ClipVideo, title: String, u0: String = "", h0: Int = -1) {
    val hls = c.kind == "HLS" || c.playUrl.contains(".m3u8", true)
    if (hls && u0.isEmpty()) { clipAskHls(c, title); return }
    val app = applicationContext
    val nm = title.ifBlank { Sniff.nameOf(c.playUrl) }.take(90) + (if (h0 > 0) " [${h0}p]" else "")
    val hd = clipHeaders(c)
    val job = Downloader.Job(nm, u0.ifEmpty { c.playUrl }, null, hls, maxOf(h0, 0), hd)
    TaskCenter.add(app, "download", "⬇ " + job.name) { t ->
        job.ctl.cancelled = false; job.ctl.paused = false
        job.ctl.ext = { t.cancelled }
        t.onCancel = { job.ctl.cancelled = true }
        t.onPause = { p -> job.ctl.paused = p }
        val res = Downloader.run(app, job) { what, pct -> t.pct = pct.coerceIn(0, 99); t.msg = what; TaskCenter.changed() }
        if (!res.first) throw java.io.IOException(res.second)
        t.msg = ""; t.outPath = res.second
    }
    Notice.show(this, "⬇ اتضاف للتحميل — تابعه من «مركز التحميل»", 3000L)
}
internal fun MainActivity.openSettingsTab(t: String) { try { settingsShow?.invoke(t) } catch (_: Throwable) {} }
internal fun MainActivity.showYtHistory() { try { showTabFn(4); ytUi?.tapTab(BottomNav.YT_ME - BottomNav.YT_HOME, false) } catch (e: Throwable) { LogStore.err("Main:ytHist", e) } }   // (v1105 Y5) سجل يوتيوب = تبويب «أنت»
/** (v1522) شاشة السجل الموحّدة (بطلب علي): نفس شاشة زرار السجل العلوي — ميديا/يوتيوب/متصفح بتتشغّل من مكانها */
/** (v2059) تشغيل عنصر من «السجل» — مشترك بين السجل جوه Main والسجل المفتوح فوق المتصفح */
internal fun MainActivity.histOpenTarget(src: String, ref: String, title: String) {
    when {
        src == "youtube" -> playYt(ref, title, false)
        src == "local" -> play("", android.net.Uri.parse(ref), true)
        else -> openLink(ref)
    }
}
internal fun MainActivity.openHistRails() { try {
    val u = uiRef
    if (u == null || DeviceUi.isTv(this)) HistRails.open(this)
    else HistRails.showOver(this, u, Themes.current()) { src, ref, title -> histOpenTarget(src, ref, title) }
} catch (e: Throwable) { LogStore.err("Main:histNav", e) } }
internal fun MainActivity.tvToLauncher(show: String) {
    try { startActivity(Intent(this, TvActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP).putExtra("tv_show", show)); finish() }
    catch (_: Throwable) { showTabFn(0) }
}
internal fun MainActivity.updateUpdBadge() { try { navUi?.badge(BottomNav.MORE, Upd.count) } catch (_: Throwable) {} }   // (v1259) بادج أحمر على «المزيد»
internal fun MainActivity.updateYtBadge() { navUi?.badge(4, try { YtNotify.badgeCount() } catch (_: Throwable) { 0 }); try { ytUi?.subsBadgePaint() } catch (_: Throwable) {} }   // (v1107) عدّاد الفيديوهات الجديدة على «الاشتراكات» · (v1597) نفس الرقم على زرار الاشتراكات جوه يوتيوب (ريل الموبايل/تابات التلفزيون) — متزامن ويتمسح مع الفتح زي الخارجي بالظبط
/** (v475) الشريط السفلي: وانت في يوتيوب بيعرض (الرئيسية · الاشتراكات · أنا)؛ اللايت ترتيبه ثابت (الرئيسية · الاشتراكات · محلي · أنا) */
/** (v1350) الـPiP العايمة بتاعة يوتيوب: Main بتمتلكها وتضيفها للجذر مرة واحدة فبتفضل ظاهرة على كل التبويبات (بطلب علي). التلفزيون من غيرها (شريط YtProUi القديم) */
internal fun MainActivity.ensureYtPip(): YtDock? {
    try { if (DeviceUi.isTv(this)) return null } catch (_: Throwable) {}
    ytPipF?.let { return it }
    val fr = rootFrame ?: return null
    val u = uiRef ?: return null
    // (v1422 — بطلب علي) زرار تكبير الـPiP الجوّانية بيرجّع لصفحة الفيديو (الفيديو فوق + الاقتراحات والكومنتات تحت) مش المشغّل الكامل؛ الـPiP السيستم بره البرنامج زي ما هو
    val pip = YtDock(this, u) { id, t, pos, pk ->
        val pi = try { YtHandoff.pageItem } catch (_: Throwable) { null }
        if (ytPipF?.takeFull() == true) playYt(id, t, false, false, pos, pk)   // (v2394) من المصغّر: ملء الشاشة
        else if (pk == null && pi != null && pi.id == id) ytStartPage(pi, pos)
        else if (pi != null && pi.id == id) {   // (v2207) التكبير: نفس المشغّل الشغّال برابطه — ytStartPage كانت بتجيب رابط جديد وتحمّل من الأول
            if (PlayerRegistry.chosen().ytPageClass != null && curTab != 4) showTabFn(4)
            ytStart(id, t, false, false, pos, pk)
        } else playYt(id, t, false, false, pos, pk)
    }
    fr.addView(pip, FrameLayout.LayoutParams(u.dp(150), u.dp(114), Gravity.BOTTOM or Gravity.END).apply { marginEnd = u.dp(10) })
    ytPipF = pip
    pip.onDownloadPick = { n, audio, h -> ytDownload(n, audio, h) }
    navUi?.view?.post { try { pip.bottomClear = (navUi?.view?.height ?: 0) + u.dp(10); pip.reinset() } catch (_: Throwable) {} }
    return pip
}

internal fun MainActivity.syncNav() {
    tvBar?.select(if (curTab == 4) 2 else if (curTab == 0) 4 else -1)   // (v516)
    ytPipF?.syncBlocked()
    val n = navUi ?: return
    val liteApp = packageName.endsWith(".lite")
    n.mode(curTab == 4)
    mediaSw?.show(-1)   // (v2269) الشريط العلوي اتشال: فيديو وموسيقى زرارين تحت
    n.set(if (curTab == 4) BottomNav.YT_HOME + (ytUi?.currentTab ?: 0).coerceIn(0, 2) else if (liteApp && curTab == 7) BottomNav.YT_ME else curTab)   // (v1103 Y2)
}
internal fun MainActivity.openSettingsRoot() { try { settingsShow?.invoke(null) } catch (_: Throwable) {} }
internal fun MainActivity.ytBackgroundSync() {
    val now = android.os.SystemClock.elapsedRealtime()
    if (ytBgAt != 0L && now - ytBgAt < 20L * 60_000L) return
    ytBgAt = now
    window.decorView.postDelayed({
        if (isFinishing || isDestroyed) return@postDelayed
        Thread {
            try { android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_BACKGROUND) } catch (_: Throwable) {}
            try {
                Cfg.ensure(this)
            } catch (_: Throwable) {}
        }.apply { isDaemon = true; start() }
    }, 3500L)
}
internal fun MainActivity.showBrowserLoading() {
    try {
        if (browserLoadingOv != null) return
        val ov = NavLoadBar.make(this)   // (v1143) شريط لامع رفيع فوق بدل الحبّة/السبينر الكبير
        (window.decorView as? android.view.ViewGroup)?.addView(ov)
        browserLoadingOv = ov
    } catch (_: Throwable) {}
}

internal fun MainActivity.hideBrowserLoading() {
    try {
        val ov = browserLoadingOv ?: return
        browserLoadingOv = null
        (window.decorView as? android.view.ViewGroup)?.removeView(ov)
    } catch (_: Throwable) {}
}

internal fun MainActivity.startupPopups() {
    if (fromPlayer) return
    CrashLog.showIfAny(this)
    Upd.onChange = { updateUpdBadge() }; updateUpdBadge(); Upd.onOpen(this)
    GhCi.onForeground(this)
    UpdateSheet.whatsNew(this)
}

/** (v327) إشعار فيديو جديد: افتح تفاصيله في بوابة يوتيوب (الدالة بتتركّب أول ما بوابة يوتيوب تتبني؛ showTabFn(4) بتبنيها) */
internal fun MainActivity.openYtFromIntent(i: Intent?) {
    val id = i?.getStringExtra("yt_open") ?: return
    i.removeExtra("yt_open")
    try { playYt(id, "", false) } catch (e: Throwable) { LogStore.err("Main:ytOpen", e) }   // (v888) إشعار فيديو جديد ← مباشرة للمشغّل (MeeTube أو Joyboy)
}
