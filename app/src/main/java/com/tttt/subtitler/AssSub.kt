package com.tttt.subtitler

import io.github.peerless2012.ass.Ass
import io.github.peerless2012.ass.AssRender
import io.github.peerless2012.ass.AssTex
import io.github.peerless2012.ass.AssTexType
import io.github.peerless2012.ass.AssTrack
import android.content.Context
import java.io.File

/**
 * (v1804 — قرار علي ١٠:٠٩ص) 🔥 هارد سب مستقل بـlibass.
 *
 * الهارد سب بس هو اللي بيعدّي من هنا: الترجمة بتتحوّل لسطور ASS حقيقية (تشكيل عربي صح من libass،
 * حدود وظل ومواضع وخط مظبوط) وبتترسم صورة جاهزة فوق الفيديو — مش مسار الترجمة العادية.
 *
 * ⚠ قاعدة حديدية: أي فشل (المكتبة مش موجودة · الخط مش موجود · libass رجّع صفر صور) بيرجّع null
 *   والطبقة بترسم بالطريقة القديمة — مفيش شاشة فاضية ولا كراش، ومفيش تنزيل صامت.
 */
object AssSub {

    private const val FONT_NAME = "JoySubAr"
    private const val ST_OUT = "JoyHardOut"
    private const val ST_BOX = "JoyHardBox"

    private var lib: Ass? = null
    private var track: AssTrack? = null
    private var rend: AssRender? = null
    private var rw = 0
    private var rh = 0
    private var key = ""
    private var fontFamily = FONT_NAME
    private var asked = false   // (v2051) سؤال تنزيل libass مرة واحدة
    private var nextTryAt = 0L   // (v1809) بعد فشل، بنستنى ٣ ثواني قبل ما نحاول تاني — مش محاولة فاشلة كل فريم

    @Volatile
    var lastError = ""
        private set
    /** (v1805 — قاعدة علي: مفيش fallback صامت) فشل حقيقي + سببه بالعربي + إعلان مرة واحدة */
    @Volatile
    var failed = false
        private set
    @Volatile
    var reason = ""
        private set
    @Volatile
    private var warned = false
    @Volatile
    private var fontMissing = false

    /** مفتاح الإعدادات: 1 = الهارد سب بـlibass (افتراضي) · 0 = الرسم القديم */
    fun on(): Boolean = try { Cfg.str("ass_hard", "1") == "1" } catch (_: Throwable) { true }

    /** خط عربي من النظام (مفيش تنزيل: ملفات النظام بس) — بيرجّع (اسم العيلة الحقيقي، البايتات). أول ملف موجود بيكسب. */
    private fun fontFile(): Pair<String, ByteArray>? {
        val cands = listOf(
            "/system/fonts/NotoSansArabic-Regular.ttf" to "Noto Sans Arabic",
            "/system/fonts/NotoSansArabicUI-Regular.ttf" to "Noto Sans Arabic UI",
            "/system/fonts/NotoNaskhArabic-Regular.ttf" to "Noto Naskh Arabic",
            "/system/fonts/DroidSansArabic.ttf" to "Droid Sans Arabic",
            "/system/fonts/DroidNaskh-Regular.ttf" to "Droid Naskh"
        )   // (v1814) Roboto اتشال من القايمة: مفيش فيه حروف عربية، فكان libass «بينجح» ويرسم مربعات فاضية مكان الترجمة
        for ((p, fam) in cands) try {
            val f = File(p)
            if (f.isFile && f.length() > 1000L) return fam to f.readBytes()
        } catch (_: Throwable) {}
        fontMissing = true
        return null
    }

    private fun ensureLib(): Ass? {
        lib?.let { return it }
        // (v2051) لازم قبل أي لمس لكلاس Ass: لو libass ناقصة الكلاس بيفشل للأبد طول العملية
        if (!NativeLibs.use("ass")) {
            failed = true
            reason = "مكتبة libass لسه ما نزلتش — رجعنا للرسم القديم"
            nextTryAt = android.os.SystemClock.uptimeMillis() + 3000L
            if (!asked) { asked = true; try { NativeLibs.promptIfMissing("ass") } catch (_: Throwable) {} }
            return null
        }
        return try {
            // (v1814) مفيش خط عربي في النظام = الهارد سب مش هيرسم عربي صح: نفشل بوضوح ونرجع للرسم القديم بدل مربعات فاضية
            val ff = fontFile()
            if (ff == null) {
                failed = true
                reason = "مفيش خط عربي في /system/fonts — رجعنا للرسم القديم"
                return null
            }
            val a = Ass()
            a.addFont(ff.first, ff.second); fontFamily = ff.first
            lib = a
            a
        } catch (t: Throwable) {
            lastError = "init: " + (t.message ?: t.javaClass.simpleName)
            failed = true
            reason = "مكتبة libass مش محمّلة (" + (t.message ?: t.javaClass.simpleName) + ")"
            null
        }
    }

    /** (v1818) لون RGB بس (&HBBGGRR) من غير قناة شفافية — عشان ما نلمسش شفافية النص بالغلط */
    private fun rgb(argb: Int): String {
        val r = (argb shr 16) and 0xFF
        val g = (argb shr 8) and 0xFF
        val b = argb and 0xFF
        return String.format(java.util.Locale.US, "&H%02X%02X%02X", b, g, r)
    }

    /** (v1818) شفافية الخلفية زي ما libass بيقراها: 00 = معتم · FF = شفاف (opacity_pct=100 يعني خلفية معتمة) */
    private fun alphaHex(opacityPct: Int): String =
        String.format(java.util.Locale.US, "%02X", 255 - (opacityPct.coerceIn(0, 100) * 255 / 100))

    private fun esc(s: String): String = s.replace("\\", "\\\\").replace("{", "\\{").replace("}", "\\}").replace("\r", "").replace("\n", "\\N").trim()

    /** سكربت ASS كامل من الصناديق الظاهرة دلوقتي — منطق صرف (مختبر في dev-tests) */
    fun scriptOf(boxes: List<VisBox>, w: Int, h: Int): String {
        val W = if (w > 0) w else 1280
        val H = if (h > 0) h else 720
        val sb = StringBuilder(1024)
        sb.append("[Script Info]\nScriptType: v4.00+\nPlayResX: ").append(W).append("\nPlayResY: ").append(H)
        sb.append("\nWrapStyle: 0\nScaledBorderAndShadow: yes\nYCbCr Matrix: TV.709\n\n")
        sb.append("[V4+ Styles]\n")
        sb.append("Format: Name, Fontname, Fontsize, PrimaryColour, SecondaryColour, OutlineColour, BackColour, Bold, Italic, Underline, StrikeOut, ScaleX, ScaleY, Spacing, Angle, BorderStyle, Outline, Shadow, Alignment, MarginL, MarginR, MarginV, Encoding\n")
        val fs = (H * 0.055f).toInt().coerceIn(12, 96)
        val outline = (H * 0.0035f).coerceAtLeast(1.2f)
        val shadow = (H * 0.0016f).coerceAtLeast(0.6f)
        sb.append("Style: ").append(ST_OUT).append(',').append(fontFamily).append(',').append(fs)
            .append(",&H00FFFFFF,&H00FFFFFF,&H00000000,&H80000000,-1,0,0,0,100,100,0,0,1,")
            .append(String.format(java.util.Locale.US, "%.2f", outline)).append(',')
            .append(String.format(java.util.Locale.US, "%.2f", shadow)).append(",5,0,0,0,1\n")
        sb.append("Style: ").append(ST_BOX).append(',').append(fontFamily).append(',').append(fs)
            .append(",&H00FFFFFF,&H00FFFFFF,&H00000000,&H00000000,-1,0,0,0,100,100,0,0,3,")
            .append(String.format(java.util.Locale.US, "%.2f", outline * 1.6f)).append(',')
            .append(String.format(java.util.Locale.US, "%.2f", shadow)).append(",5,0,0,0,1\n\n")
        sb.append("[Events]\n")
        sb.append("Format: Layer, Start, End, Style, Name, MarginL, MarginR, MarginV, Effect, Text\n")
        for (b in boxes) {
            val txt = esc(b.translated)
            if (txt.isEmpty()) continue
            val x = (b.x.coerceIn(0f, 1f) * W).toInt()
            val y = (b.y.coerceIn(0f, 1f) * H).toInt()
            val style = if (b.hasBox) ST_BOX else ST_OUT
            // (v1821) حجم الخط لكل سطر من ارتفاع الصندوق اللي الموديل رصده (زي الرسم القديم) بدل ٥٫٥٪ ثابتة للكل
            val fsPx = (b.h.coerceIn(0f, 1f) * H * 0.92f).coerceIn(H * 0.02f, H * 0.075f)
            // (v1818) النص: لون صريح من غير قناة شفافية (قبل كده كان &HFFBBGGRR = نص شفاف في libass)، والخلفية: لون + \3a للشفافية
            val prim = "\\c" + rgb(b.fg)
            val back = if (b.hasBox) "\\3c" + rgb(b.bg) + "\\3a&H" + alphaHex(b.opacity) + "&" else ""
            sb.append("Dialogue: 0,0:00:00.00,9:59:59.99,").append(style).append(",,0,0,0,,")
                .append("{\\an5\\pos(").append(x).append(',').append(y).append(')')
                .append(if (b.angle != 0f) "\\frz" + String.format(java.util.Locale.US, "%.1f", b.angle) else "")   // (v1819) ميل النص (لافتات مايلة) زي الرسم القديم
                .append("\\fs").append(String.format(java.util.Locale.US, "%.1f", fsPx))
                .append(prim).append(back).append('}')
                .append(txt).append('\n')
        }
        return sb.toString()
    }

    private fun keyOf(boxes: List<VisBox>, w: Int, h: Int): String {
        val sb = StringBuilder()
        sb.append(w).append('x').append(h)
        for (b in boxes) sb.append('|').append(b.translated).append('@').append((b.x * 1000).toInt()).append(',').append((b.y * 1000).toInt()).append(',').append(if (b.hasBox) 1 else 0).append(',').append(b.bg).append(',').append(b.fg).append(',').append(b.opacity).append(',').append((b.h * 1000).toInt()).append(',').append((b.angle * 10).toInt())   // (v1821) الارتفاع والميل بيأثروا في السكربت
        return sb.toString()
    }

    /**
     * صور الهارد سب الجاهزة للرسم عند الحجم ده. null = مفيش (الطبقة ترسم بالطريقة القديمة).
     */
    @Synchronized
    fun images(boxes: List<VisBox>, w: Int, h: Int): List<AssTex>? {
        if (boxes.isEmpty() || w < 32 || h < 32) return null
        if (nextTryAt > android.os.SystemClock.uptimeMillis()) return null   // (v1809) لسه في فترة التهدئة بعد فشل
        return try {
            val a = ensureLib() ?: return null
            val k = keyOf(boxes, w, h)
            if (k != key || rend == null || track == null || w != rw || h != rh) {
                // (v1820) بنعيد استخدام المشغّل لو المقاس ما اتغيّرش: كل سطر ترجمة جديد كان بيفك ويبني مشغّل libass من الأول
                val sizeSame = rend != null && w == rw && h == rh
                try { track?.release() } catch (_: Throwable) {}
                track = null
                val tr = a.createTrack()
                val bytes = scriptOf(boxes, w, h).toByteArray(Charsets.UTF_8)
                tr.readBuffer(bytes, 0, bytes.size)
                if (sizeSame) {
                    try { rend?.setTrack(tr) } catch (_: Throwable) {
                        try { rend?.release() } catch (_: Throwable) {}
                        rend = null
                    }
                } else {
                    try { rend?.release() } catch (_: Throwable) {}
                    rend = null
                }
                if (rend == null) {
                    val rd = a.createRender()
                    rd.setFrameSize(w, h)
                    rd.setStorageSize(w, h)
                    rd.setCacheLimit(1024, 16)
                    rd.setTrack(tr)
                    rend = rd
                }
                track = tr
                key = k
                rw = w
                rh = h
            }
            val f = rend?.renderFrame(1000L, AssTexType.BITMAP_RGBA) ?: return null
            val imgs = f.images
            if (imgs.isNullOrEmpty()) {
                nextTryAt = android.os.SystemClock.uptimeMillis() + 3000L   // (v1809)
                lastError = "no-images"
                failed = true
                reason = "libass رجّع صفر صور" + (if (fontMissing) " — والخط العربي مش موجود في /system/fonts" else "")
                null
            } else {
                failed = false
                reason = ""
                imgs.toList()
            }
        } catch (t: Throwable) {
            nextTryAt = android.os.SystemClock.uptimeMillis() + 3000L   // (v1809)
            lastError = "render: " + (t.message ?: t.javaClass.simpleName)
            failed = true
            reason = "خطأ جوه libass (" + (t.message ?: t.javaClass.simpleName) + ")"
            null
        }
    }

    /** (v1805) إعلان الفشل مرة واحدة: لوج + سجل الفحص + رسالة على الشاشة — مش رجوع صامت */
    fun warnOnce(ctx: Context?) {
        if (warned) return
        warned = true
        val why = reason.ifBlank { "سبب غير معروف" }
        val msg = "🔥 libass مش اشتغل — الهارد سب رجع للرسم القديم: " + why
        try { LogStore.add(msg) } catch (_: Throwable) {}
        try { CheckLog.tap(CheckLog.TOPIC_VISUAL, "🔥 libass رجع للرسم القديم", why) } catch (_: Throwable) {}
        try { if (ctx != null) Notice.show(ctx, msg, 4500L) } catch (_: Throwable) {}
    }

    /** (v1809) تفريغ مشغّل libass بعد قفل اللاعب: بنفك المسار والمشغّل (الذاكرة) ونسيب المكتبة محمّلة — الرجوع أسرع */
    @Synchronized
    fun trim() {
        try { rend?.release() } catch (_: Throwable) {}
        try { track?.release() } catch (_: Throwable) {}
        rend = null
        track = null
        key = ""
        rw = 0
        rh = 0
    }

    @Synchronized
    fun release() {
        try { rend?.release() } catch (_: Throwable) {}
        try { track?.release() } catch (_: Throwable) {}
        try { lib?.release() } catch (_: Throwable) {}
        rend = null
        track = null
        lib = null
        key = ""
        rw = 0
        rh = 0
    }
}
