package com.tttt.subtitler

import android.app.Activity
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.text.TextUtils
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import com.bumptech.glide.Glide

/** (v1926) تلفزيون + يوتيوب: آخر 15 ثانية صف فيديوهات فوق الصورة · ◀ ▶ تنقّل · OK تشغيل · ▲/▼/رجوع إخفاء. أزرار ريموت الموبايل بتوصل هنا بنفس المفاتيح */
class TvUpNext(private val act: Activity, private val host: FrameLayout, private val onPick: (NpItem) -> Unit) {
    private var id = ""
    private var items: List<NpItem> = emptyList()
    private var loading = false
    private var tries = 0
    private var dismissed = false
    private var box: LinearLayout? = null
    private var scroll: HorizontalScrollView? = null
    private val cards = ArrayList<View>()
    private var sel = 0

    /** المستخدم اتنقل بين الكروت: التشغيل التلقائي مايخطفش منه */
    var touched = false
        private set
    val visible: Boolean get() = box != null
    val height: Int get() = box?.height ?: 0

    private fun dp(v: Int) = (v * act.resources.displayMetrics.density).toInt()

    fun tick(vid: String, pos: Long, dur: Long) {
        if (vid != id) { hide(); id = vid; items = emptyList(); loading = false; tries = 0; dismissed = false; touched = false }
        if (dur < 30_000L) return
        val left = dur - pos
        if (left > 17_000L) { dismissed = false; touched = false; if (visible) hide() }
        if (left <= 45_000L && items.isEmpty() && !loading && tries < 2) load(vid)
        if (left <= 15_000L && !visible && !dismissed && items.isNotEmpty()) show()
    }

    private fun load(vid: String) {
        loading = true; tries++
        Thread {
            val r = try { YtNext.fetch(vid).first } catch (e: Throwable) { LogStore.err("TvUpNext:load", e); emptyList() }
            act.runOnUiThread {
                if (vid != id) return@runOnUiThread
                loading = false
                val i = r.indexOfFirst { it.id == vid }
                val l = if (i >= 0) r.drop(i + 1) + r.take(i) else r   // قايمة تشغيل: اللي بعد الحالي الأول
                items = l.filter { it.id != vid && it.id.length == 11 }.take(20)
            }
        }.apply { isDaemon = true }.start()
    }

    private fun show() {
        if (host.width <= 0) return
        cards.clear(); sel = 0
        val w = maxOf(dp(150), host.width / 5)
        val ih = w * 9 / 16
        val row = LinearLayout(act).apply { orientation = LinearLayout.HORIZONTAL; layoutDirection = View.LAYOUT_DIRECTION_LTR }
        for (v in items) {
            val card = LinearLayout(act).apply {
                orientation = LinearLayout.VERTICAL; setPadding(dp(4), dp(4), dp(4), dp(4))
                isClickable = true; setOnClickListener { pick(v) }
            }
            card.addView(ImageView(act).apply {
                scaleType = ImageView.ScaleType.CENTER_CROP; setBackgroundColor(Color.BLACK)
                if (v.thumb.isNotBlank()) try { Glide.with(act).load(v.thumb).override(w, ih).centerCrop().into(this) } catch (e: Throwable) { LogStore.err("TvUpNext:thumb", e) }
            }, LinearLayout.LayoutParams(w, ih))
            card.addView(TextView(act).apply {
                text = v.title; textSize = 12f; setTextColor(Color.WHITE); maxLines = 2; ellipsize = TextUtils.TruncateAt.END
                layoutDirection = com.tttt.subtitler.I18n.pageDir; setPadding(0, dp(3), 0, 0)
            }, LinearLayout.LayoutParams(w, -2))
            row.addView(card, LinearLayout.LayoutParams(-2, -2).apply { setMargins(dp(3), 0, dp(3), 0) })
            cards.add(card)
        }
        val sc = HorizontalScrollView(act).apply { isFocusable = false; isHorizontalScrollBarEnabled = false; layoutDirection = View.LAYOUT_DIRECTION_LTR; addView(row) }
        val b = LinearLayout(act).apply {
            orientation = LinearLayout.VERTICAL; setPadding(dp(10), dp(8), dp(10), dp(10)); setBackgroundColor(0xD9000000.toInt())
            addView(TextView(act).apply { text = "⏭ اختار اللي بعده  ·  ◀ ▶ تنقّل  ·  OK تشغيل  ·  رجوع إخفاء"; textSize = 13f; setTextColor(0xFFE6D8C5.toInt()); gravity = Gravity.CENTER })
            addView(sc, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(6) })
        }
        host.addView(b, FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM))
        box = b; scroll = sc
        paint()
    }

    private fun paint() {
        for ((i, c) in cards.withIndex()) c.background = if (i == sel) GradientDrawable().apply { cornerRadius = dp(10).toFloat(); setColor(0x40FFFFFF); setStroke(dp(3), Color.WHITE) } else null
        val c = cards.getOrNull(sel) ?: return
        scroll?.let { s -> s.post { s.smoothScrollTo(c.left - (s.width - c.width) / 2, 0) } }
    }

    fun hide() {
        box?.let { host.removeView(it) }
        box = null; scroll = null; cards.clear()
    }

    private fun pick(v: NpItem) { dismissed = true; hide(); onPick(v) }

    /** true = المفتاح اتاكل هنا */
    fun key(ev: KeyEvent): Boolean {
        if (!visible) return false
        val k = ev.keyCode
        val nav = k == KeyEvent.KEYCODE_DPAD_LEFT || k == KeyEvent.KEYCODE_DPAD_RIGHT
        val ok = k == KeyEvent.KEYCODE_DPAD_CENTER || k == KeyEvent.KEYCODE_ENTER || k == KeyEvent.KEYCODE_NUMPAD_ENTER
        val close = k == KeyEvent.KEYCODE_BACK || k == KeyEvent.KEYCODE_DPAD_UP || k == KeyEvent.KEYCODE_DPAD_DOWN
        if (!nav && !ok && !close) return false
        if (ev.action != KeyEvent.ACTION_DOWN) return true
        when {
            nav -> { touched = true; sel = (sel + if (k == KeyEvent.KEYCODE_DPAD_RIGHT) 1 else -1).coerceIn(0, (cards.size - 1).coerceAtLeast(0)); paint() }
            ok -> if (ev.repeatCount == 0) items.getOrNull(sel)?.let { pick(it) }
            else -> { dismissed = true; hide() }
        }
        return true
    }
}
