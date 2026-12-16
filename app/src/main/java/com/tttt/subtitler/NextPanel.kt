package com.tttt.subtitler

import android.animation.ValueAnimator
import android.app.Activity
import android.content.Context
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import com.bumptech.glide.Glide
import java.util.Locale

/**
 * (v381) لوحة «التالي» جوه مشغّل يوتيوب:
 *  - مقفولة = شريط رفيع جدًا (~3% من مساحة المشغّل) فيه مقبض صغير بس — مفيش فيديوهات ظاهرة.
 *  - سحب لفوق (أو دوسة على المقبض) = تتفتح بنسبة 40% من مساحة المشغّل: صف أفقي من كروت الفيديوهات كاملة (صورة + عنوان + قناة + مدة) تسحبها يمين/شمال.
 *  - سحب لتحت / دوسة على المقبض / زرار الرجوع = ترجع الشريط الرفيع. مفيش قايمة طولية خالص.
 *  - دوسة على أي فيديو = يشتغل. لو الفيديو جاي من قايمة تشغيل → فيديوهات القايمة، وإلا المقترحات (YtNext).
 */
class NextPanel(
    private val act: Activity, private val ui: Ui, private val th: Theme, private val host: FrameLayout,
    private val curId: String, private val onPick: (NpItem) -> Unit,
    private val lift: (Int) -> Unit,            // يرفع شريط التحكم عشان اللوحة تتحط تحته
    private val hold: (Boolean) -> Unit,        // true = ماتخفّيش الشريط (اللوحة مفتوحة)
    @Suppress("UNUSED_PARAMETER") progBottom: () -> Int = { 0 }
) {
    private enum class S { HIDDEN, PEEK, OPEN }
    private var st = S.HIDDEN
    private var items: List<NpItem> = emptyList()
    private var loading = false
    private var loaded = false
    private var anim: ValueAnimator? = null

    /** بيلقط السحب الرأسي (لتحت = قفل بس — الفتح بالسحب لفوق اتشال في بند ٢٤) ويسيب السحب الأفقي للصف */
    private class VSwipe(c: Context, val onUp: () -> Unit, val onDown: () -> Unit) : LinearLayout(c) {
        private var x0 = 0f; private var y0 = 0f; private var fired = false
        private val slop = ViewConfiguration.get(c).scaledTouchSlop
        override fun onInterceptTouchEvent(e: MotionEvent): Boolean {
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> { x0 = e.x; y0 = e.y; fired = false }
                MotionEvent.ACTION_MOVE -> {
                    val dy = e.y - y0; val dx = e.x - x0
                    if (!fired && Math.abs(dy) > slop * 2 && Math.abs(dy) > Math.abs(dx) * 1.2f) { fired = true; if (dy < 0) onUp() else onDown(); return true }
                }
            }
            return false
        }
        override fun onTouchEvent(e: MotionEvent): Boolean {
            // السحب الرأسي اللي بدأ على المقبض نفسه (من غير ما يعدّي على الصف) برضه يفتح/يقفل
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> { x0 = e.x; y0 = e.y; fired = false }
                MotionEvent.ACTION_MOVE -> {
                    val dy = e.y - y0; val dx = e.x - x0
                    if (!fired && Math.abs(dy) > slop * 2 && Math.abs(dy) > Math.abs(dx) * 1.2f) { fired = true; if (dy < 0) onUp() else onDown() }
                }
            }
            return true
        }
    }

    private val handleTv = ui.text("⏭ التالي  ▾", 11.5f, Color.WHITE, true).apply { gravity = Gravity.CENTER; visibility = View.GONE }
    private val strip = LinearLayout(act).apply { orientation = LinearLayout.HORIZONTAL; layoutDirection = View.LAYOUT_DIRECTION_LTR; setPadding(ui.dp(4), 0, ui.dp(4), ui.dp(4)) }
    private val stripScroll = HorizontalScrollView(act).apply { isHorizontalScrollBarEnabled = false; visibility = View.GONE; addView(strip) }
    private val root = VSwipe(act, { /* (v1862 — بند ٢٤) الفتح بالسحب لفوق اتشال — الفتح بزرار «التالي» بس */ }, { collapse() }).apply {
        orientation = LinearLayout.VERTICAL; visibility = View.GONE; isClickable = true
        background = GradientDrawable().apply { setColor(0xF2101014.toInt()); cornerRadii = floatArrayOf(ui.dp(12).toFloat(), ui.dp(12).toFloat(), ui.dp(12).toFloat(), ui.dp(12).toFloat(), 0f, 0f, 0f, 0f); setStroke(ui.dp(1), 0x29FFFFFF) }
    }
    /** (v1879 — طلب علي) زرار «تحديث» في هيدر الشريط: بيظهر في وضع الكروت الجاهزة بس، وبيعيد تحميل نفس القايمة */
    var onRefresh: (() -> Unit)? = null
    private val refreshB = ui.text("🔄 تحديث", 11f, Color.WHITE, true).apply {
        gravity = Gravity.CENTER; setPadding(ui.dp(10), ui.dp(3), ui.dp(10), ui.dp(3))
        background = ui.box(0x33FFFFFF, 0x44FFFFFF, 12); visibility = View.GONE
        setOnClickListener { v -> try { (v as android.widget.TextView).text = "🔄…"; onRefresh?.invoke() } catch (_: Throwable) {} }
    }
    private val handleRow = LinearLayout(act).apply {
        orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER
        setPadding(0, ui.dp(2), 0, ui.dp(4))   // (v1882) حشو الهيدر: 2dp فوق و4dp تحت (الكروت بتبدأ بعده)
        setOnClickListener { if (st == S.PEEK) expand() else if (st == S.OPEN) collapse() }
    }

    init {
        val grab = View(act).apply { background = GradientDrawable().apply { setColor(0xAAFFFFFF.toInt()); cornerRadius = ui.dp(2).toFloat() } }
        handleRow.addView(grab, LinearLayout.LayoutParams(ui.dp(40), ui.dp(4)))
        handleRow.addView(handleTv, LinearLayout.LayoutParams(-1, ui.dp(18)))
        // (v1879) شريط صغير فيه زرار التحديث — جوّه الهيدر عشان ماياخدش مساحة من الكروت
        val refreshRow = LinearLayout(act).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER; layoutDirection = com.tttt.subtitler.I18n.pageDir }
        refreshRow.addView(refreshB, LinearLayout.LayoutParams(-2, ui.dp(24)))
        handleRow.addView(refreshRow, LinearLayout.LayoutParams(-1, ui.dp(26)))
        root.addView(handleRow, LinearLayout.LayoutParams(-1, peekH()))
        root.addView(stripScroll, LinearLayout.LayoutParams(-1, 0, 1f))
        host.addView(root, FrameLayout.LayoutParams(-1, peekH(), Gravity.BOTTOM))
    }

    /**
     * (v1882 — من صورة علي) ارتفاع الهيدر الطبيعي: مقبض 4dp + سطر العنوان 18dp + صف زرار التحديث 26dp + حشو 2dp فوق و4dp تحت = 54dp.
     * قبل كده كان الهيدر بيتقفل على 22dp واللي جواه 48dp، و`gravity = CENTER` كان بيوزّع الفرق (13dp) فوق وتحت —
     * فالعنوان طلع بره حدود البانل من فوق وصف التحديث دخل تحت الكروت.
     */
    private fun headerH(): Int = ui.dp(4) + ui.dp(18) + ui.dp(26) + ui.dp(2) + ui.dp(4)
    /** (v1882) الهيدر بارتفاع محتواه الحقيقي بدل رقم ثابت */
    private fun handleWrap() { val lp = handleRow.layoutParams; lp.height = LinearLayout.LayoutParams.WRAP_CONTENT; handleRow.layoutParams = lp }

    /** مقفولة: ~3% من ارتفاع المشغّل (بحد أدنى صغير عشان المقبض يتلمس) */
    private fun peekH(): Int = maxOf(ui.dp(16), (host.height * 0.03f).toInt())
    /** مفتوحة: 40% من ارتفاع المشغّل */
    private fun openH(): Int = maxOf(ui.dp(120), (host.height * 0.40f).toInt(), headerH() + ui.dp(104))   // (v1882) بحد أدنى: هيدر 54dp + كارت كامل — كان 40% بس فالبانل كان بيتقصّ في العرضي
    private fun setH(h: Int) { val lp = root.layoutParams; lp.height = h; root.layoutParams = lp }
    private fun handleH(h: Int) { val lp = handleRow.layoutParams; lp.height = h; handleRow.layoutParams = lp }
    private fun fmtDur(s: Long): String = if (s <= 0) "" else if (s >= 3600) String.format(Locale.US, "%d:%02d:%02d", s / 3600, s % 3600 / 60, s % 60) else String.format(Locale.US, "%d:%02d", s / 60, s % 60)

    private fun load() {
        if (loading || loaded) return
        if (curId.length != 11) { loaded = true; return }   // (v1858 — بند ١٩) الفيديو المحلي: مفيش «التالي» يوتيوب
        loading = true
        Thread {
            val r = try { YtNext.fetch(curId) } catch (_: Throwable) { null }
            act.runOnUiThread {
                loading = false
                if (act.isFinishing || act.isDestroyed) return@runOnUiThread
                if (r == null || r.first.isEmpty()) return@runOnUiThread   // هيتجرّب تاني في الظهور الجاي
                loaded = true; items = r.first.take(60)
                if (chromeOn && st == S.HIDDEN) show()
                if (wantOpen) { wantOpen = false; if (st == S.HIDDEN) show(); expand() }   // (v531) الفيديو خلص: افتح اللوحة أول ما تتحمّل
            }
        }.apply { isDaemon = true }.start()
    }

    /** (v1877 — طلب علي) ⏭/⏮ في يوتيوب: التنقل بترتيب ليستة «فيديوهات قد تعجبك» المعروضة نفسها.
     *  الفيديو الحالي مش في الليستة (أو لسه ما اتحمّلتش) → أول عنصر للقدام وآخر عنصر للخلف. */
    fun stepBy(d: Int): Boolean {
        if (curId.length != 11) return false            // الفيديو المحلي/الموسيقى: سلوكهم زي ما هو
        if (items.isEmpty()) { if (!loaded) load(); return false }
        val ids = items.map { it.id }
        val i = ids.indexOf(curId)
        val pick = if (i >= 0) {
            var j = i + d
            while (j in ids.indices && ids[j] == curId) j += d
            items.getOrNull(j)
        } else if (d > 0) items.firstOrNull { it.id != curId } else items.lastOrNull { it.id != curId }
        if (pick == null || pick.id == curId) return false
        onPick(pick); return true
    }

    /** كروت كاملة: صورة 16:9 (ومدة) + عنوان سطرين + القناة — بحجم يملا الـ40% */
    /** (v1997 — تصميم/أداء) كارت واحد في الستريب — اتطلّع برّه عشان البناء يتقسّم على أكتر من فريم */
    private fun addStripCard(v: NpItem, pw: Int, ph: Int) {
        val card = LinearLayout(act).apply {
            orientation = LinearLayout.VERTICAL; setOnClickListener { onPick(v) }
            if (DeviceUi.isTv(act)) {   // (v531) الريموت: الكارت يتفوكس ويتظلّل
                isFocusable = true; isClickable = true
                setOnFocusChangeListener { vw, f -> vw.setBackgroundColor(if (f) 0x55FFFFFF else 0) }
            }
        }
        val imgBox = FrameLayout(act)
        imgBox.addView(ImageView(act).apply {
            scaleType = ImageView.ScaleType.CENTER_CROP; setBackgroundColor(Color.BLACK)
            if (v.thumb.isNotBlank()) try { Glide.with(act).load(v.thumb).override(pw, ph).centerCrop().thumbnail(0.3f).into(this) } catch (_: Throwable) {}   // (v1879) مقاس الكارت بالظبط = decode أخف بكتير
        }, FrameLayout.LayoutParams(pw, ph))
        fmtDur(v.dur).takeIf { it.isNotEmpty() }?.let { d ->
            imgBox.addView(TextView(act).apply {
                text = d; textSize = 10f; setTextColor(Color.WHITE); setPadding(ui.dp(4), ui.dp(1), ui.dp(4), ui.dp(1))
                background = GradientDrawable().apply { setColor(0xCC000000.toInt()); cornerRadius = ui.dp(4).toFloat() }
            }, FrameLayout.LayoutParams(-2, -2, Gravity.BOTTOM or Gravity.END).apply { setMargins(0, 0, ui.dp(4), ui.dp(4)) })
        }
        card.addView(imgBox, LinearLayout.LayoutParams(pw, ph))
        card.addView(TextView(act).apply {
            text = v.title; textSize = 11.5f; setTextColor(Color.WHITE); maxLines = 2; ellipsize = android.text.TextUtils.TruncateAt.END
            layoutDirection = com.tttt.subtitler.I18n.pageDir; textAlignment = View.TEXT_ALIGNMENT_VIEW_START; setPadding(ui.dp(2), ui.dp(3), ui.dp(2), 0)
        }, LinearLayout.LayoutParams(pw, -2))
        if (v.channel.isNotBlank()) card.addView(TextView(act).apply {
            text = v.channel; textSize = 10f; setTextColor(0xFFB0B0B8.toInt()); setSingleLine(); ellipsize = android.text.TextUtils.TruncateAt.END
            layoutDirection = com.tttt.subtitler.I18n.pageDir; textAlignment = View.TEXT_ALIGNMENT_VIEW_START; setPadding(ui.dp(2), 0, ui.dp(2), 0)
        }, LinearLayout.LayoutParams(pw, -2))
        strip.addView(card, LinearLayout.LayoutParams(pw, -2).apply { setMargins(ui.dp(5), ui.dp(2), ui.dp(5), 0) })
    }

    /** (v1997) رقم الجيل: أي buildStrip جديد بيلغي الدفعات اللي لسه ما اتنفذتش */
    private var stripGen = 0

    private fun buildStrip() {
        strip.removeAllViews()
        if (customItems != null || customLoading || customEmpty.isNotBlank()) { buildCustom(); return }
        val cardH = openH() - headerH() - ui.dp(6)
        val ph = (cardH - ui.dp(54)).coerceAtLeast(ui.dp(48))
        val pw = minOf((ph * 16f / 9f).toInt(), (host.width * 0.62f).toInt().coerceAtLeast(ui.dp(120)))
        val list = items.filter { it.id != curId }.take(40)
        val gen = ++stripGen
        // (v1997 — أداء) كان 40 كارت (~160 view) بيتبنوا في فريم واحد = 1004ms على المين (كل TextView بتحلّ ستايل الثيم).
        // بقى: أول 6 في نفس الفريم، والباقي دفعات 6 كل فريم — نفس الشكل والنهاية، بس من غير فريم متجمّد.
        list.take(6).forEach { addStripCard(it, pw, ph) }
        val rest = list.drop(6)
        if (rest.isEmpty()) return
        fun batch(from: Int) {
            if (gen != stripGen || act.isFinishing) return
            rest.drop(from).take(6).forEach { addStripCard(it, pw, ph) }
            val next = from + 6
            if (next < rest.size) strip.post { batch(next) }
        }
        strip.post { batch(0) }
    }

    private var chromeOn = false
    private var wantOpen = false
    private var suppressed = false

    /** (v1858 — بند ١٩) كروت النتيجة الجاهزة: صورة (أو فريم من فيديو محلي) + عنوان + سطر + مدة */
    private fun buildCustom() {
        val cardH = openH() - headerH() - ui.dp(6)
        val ph = (cardH - ui.dp(54)).coerceAtLeast(ui.dp(48))
        val pw = minOf((ph * 16f / 9f).toInt(), (host.width * 0.62f).toInt().coerceAtLeast(ui.dp(120)))
        val list = customItems.orEmpty()
        if (list.isEmpty()) {
            strip.addView(TextView(act).apply {
                text = if (customLoading) "⏳ بجيب…" else customEmpty.ifBlank { "مفيش حاجة هنا" }
                textSize = 12.5f; setTextColor(0xFFD6D6DC.toInt()); gravity = Gravity.CENTER_VERTICAL
                layoutDirection = com.tttt.subtitler.I18n.pageDir; setPadding(ui.dp(16), 0, ui.dp(16), 0)
            }, LinearLayout.LayoutParams(-2, ph))
            return
        }
        for (c in list) {
            if (c.header) {
                strip.addView(TextView(act).apply {
                    text = c.title; textSize = 11.5f; setTextColor(0xFFFFD479.toInt()); gravity = Gravity.CENTER_VERTICAL
                    layoutDirection = com.tttt.subtitler.I18n.pageDir; setPadding(ui.dp(12), 0, ui.dp(12), 0)
                }, LinearLayout.LayoutParams(-2, ph))
                continue
            }
            val card = LinearLayout(act).apply {
                orientation = LinearLayout.VERTICAL
                setOnClickListener { try { c.onClick() } catch (e: Throwable) { LogStore.err("NextPanel:custom", e) } }
                if (DeviceUi.isTv(act)) {
                    isFocusable = true; isClickable = true
                    setOnFocusChangeListener { vw, f -> vw.setBackgroundColor(if (f) 0x55FFFFFF else 0) }
                }
            }
            val imgBox = FrameLayout(act)
            val img = ImageView(act).apply { scaleType = ImageView.ScaleType.CENTER_CROP; setBackgroundColor(Color.BLACK) }
            imgBox.addView(img, FrameLayout.LayoutParams(pw, ph))
            if (c.thumb.isNotBlank()) {
                try { Glide.with(act).load(c.thumb).override(pw, ph).centerCrop().thumbnail(0.3f).into(img) } catch (_: Throwable) {}   // (v1879)
            } else if (c.localUri.isNotBlank()) {   // (بند ١٦) فريم من الفيديو المحلي نفسه
                val u = c.localUri; val d = c.durSec * 1000L
                Thread {
                    val f = PlayerRail.LocalThumb.get(act, u, d)
                    if (f.isNotBlank()) act.runOnUiThread { try { Glide.with(act).load(java.io.File(f)).override(pw, ph).centerCrop().thumbnail(0.3f).into(img) } catch (_: Throwable) {} }   // (v1879)
                }.apply { isDaemon = true }.start()
            }
            fmtDur(c.durSec).takeIf { it.isNotEmpty() }?.let { d ->
                imgBox.addView(TextView(act).apply {
                    text = d; textSize = 10f; setTextColor(Color.WHITE); setPadding(ui.dp(4), ui.dp(1), ui.dp(4), ui.dp(1))
                    background = GradientDrawable().apply { setColor(0xCC000000.toInt()); cornerRadius = ui.dp(4).toFloat() }
                }, FrameLayout.LayoutParams(-2, -2, Gravity.BOTTOM or Gravity.END).apply { setMargins(0, 0, ui.dp(4), ui.dp(4)) })
            }
            card.addView(imgBox, LinearLayout.LayoutParams(pw, ph))
            card.addView(TextView(act).apply {
                text = c.title; textSize = 11.5f; setTextColor(Color.WHITE); maxLines = 2; ellipsize = android.text.TextUtils.TruncateAt.END
                layoutDirection = com.tttt.subtitler.I18n.pageDir; textAlignment = View.TEXT_ALIGNMENT_VIEW_START; setPadding(ui.dp(2), ui.dp(3), ui.dp(2), 0)
            }, LinearLayout.LayoutParams(pw, -2))
            if (c.sub.isNotBlank()) card.addView(TextView(act).apply {
                text = c.sub; textSize = 10f; setTextColor(0xFFB0B0B8.toInt()); maxLines = 2; ellipsize = android.text.TextUtils.TruncateAt.END
                layoutDirection = com.tttt.subtitler.I18n.pageDir; textAlignment = View.TEXT_ALIGNMENT_VIEW_START; setPadding(ui.dp(2), 0, ui.dp(2), 0)
            }, LinearLayout.LayoutParams(pw, -2))
            strip.addView(card, LinearLayout.LayoutParams(pw, -2).apply { setMargins(ui.dp(5), ui.dp(2), ui.dp(5), 0) })
        }
    }

    /** (v1858 — بند ١٩) نتيجة جاهزة تتعرض في نفس الشريط (شاهد أيضاً / اشتراكاتك / اكمل المشاهدة) */
    class Custom(val title: String, val sub: String, val thumb: String, val durSec: Long,
                 val localUri: String = "", val header: Boolean = false, val onClick: () -> Unit = {})

    private var customItems: List<Custom>? = null
    private var customLoading = false
    private var customEmpty = ""

    /** (v1858 — بند ١٩) املأ الشريط بنتيجة جاهزة بدل شاشة كبيرة · loading = لسه بيجيب · list فاضية = رسالة قصيرة */
    fun showCustom(label: String, loading: Boolean, emptyMsg: String, list: List<Custom>) {
        if (suppressed) return
        customLoading = loading; customEmpty = emptyMsg; customItems = list
        handleTv.text = label + "  ▾"
        refreshB.visibility = View.VISIBLE; refreshB.text = "🔄 تحديث"
        if (st == S.HIDDEN) {
            anim?.cancel(); st = S.PEEK; setH(peekH()); root.visibility = View.VISIBLE
            root.alpha = 0f; root.animate().alpha(1f).setDuration(180).start(); lift(peekH())
        }
        if (st == S.PEEK) expand() else buildStrip()
    }

    /** رجع للوضع الأصلي: الشريط بتاع «التالي» تاني */
    fun clearCustom() { customItems = null; customLoading = false; customEmpty = ""; handleTv.text = "⏭ التالي  ▾"; refreshB.visibility = View.GONE }

    /** (v1844 — بطلب علي) في PiP اللوحة ممنوعة تظهر خالص: بتختفي، ولو الفيديو خلص والنافذة صغيرة مش بتتفتح */
    fun setSuppressed(b: Boolean) {
        suppressed = b
        if (b) { wantOpen = false; hide() }
    }

    /** (v531) لما الفيديو يخلص: اظهر لوحة الفيديوهات القريبة مفتوحة (وحمّلها لو لسه) من غير ما تنتظر لمسة */
    fun reveal() {
        if (suppressed) return
        chromeOn = true
        if (!loaded) { wantOpen = true; load(); return }
        if (st == S.HIDDEN) show()
        if (st == S.PEEK) expand()
    }

    /** بيتنادى من applyChromeFn: الشريط ظهر/اختفى */
    fun onChrome(on: Boolean) {
        chromeOn = on
        if (suppressed) { hide(); return }
        if (on) { if (st == S.HIDDEN) { if (loaded) show() else load() } }
        else if (st != S.HIDDEN) hide()
    }

    private fun show() {
        if (suppressed) return
        if (customItems == null && items.none { it.id != curId }) return
        anim?.cancel(); st = S.PEEK
        stripScroll.visibility = View.GONE; handleTv.visibility = View.GONE; handleH(peekH())
        setH(peekH()); root.visibility = View.VISIBLE
        root.alpha = 0f; root.animate().alpha(1f).setDuration(200).start()
        lift(peekH())
    }

    private fun hide() {
        anim?.cancel(); val was = st; st = S.HIDDEN
        root.animate().cancel(); root.visibility = View.GONE
        if (was == S.OPEN) { stripScroll.visibility = View.GONE; handleTv.visibility = View.GONE; handleH(peekH()) }
        lift(0)
    }

    private fun animH(to: Int, end: () -> Unit = {}) {
        anim?.cancel()
        val from = root.height.takeIf { it > 0 } ?: peekH()
        anim = ValueAnimator.ofInt(from, to).apply {
            duration = 220
            addUpdateListener { setH(it.animatedValue as Int) }
            addListener(object : android.animation.AnimatorListenerAdapter() { override fun onAnimationEnd(a: android.animation.Animator) { end() } })
            start()
        }
    }

    fun expand() {
        if (st != S.PEEK) return
        st = S.OPEN; hold(true)
        buildStrip()
        handleTv.visibility = View.VISIBLE; handleWrap(); stripScroll.scrollTo(0, 0); stripScroll.visibility = View.VISIBLE   // (v1882) الهيدر بارتفاعه الطبيعي (54dp) بدل 22dp
        lift(openH())
        animH(openH())
        if (DeviceUi.isTv(act)) strip.post { try { strip.getChildAt(0)?.requestFocus() } catch (_: Throwable) {} }   // (v531) تلفزيون: الفوكس على أول كارت
    }

    fun collapse() {
        if (st != S.OPEN) return
        st = S.PEEK
        lift(peekH())
        animH(peekH()) { if (st == S.PEEK) { stripScroll.visibility = View.GONE; handleTv.visibility = View.GONE; handleH(peekH()) } }
        hold(false)
    }

    /** زرار الرجوع: لو اللوحة مفتوحة تتقفل بدل ما المشغّل يتقفل */
    fun consumeBack(): Boolean { if (st == S.OPEN) { collapse(); return true }; return false }
}
