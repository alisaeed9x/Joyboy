package com.tttt.subtitler

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.RectF
import android.graphics.Shader
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager

/** دايرة لقط اللينك بتصميم نيو: لودينج الفيديو وهي بتدوّر، وبعدين دواير حوالين دايرة في نص الشاشة */
class NeoLinkBubble(
    private val ctx: Context, private val wm: WindowManager, private val type: Int,
    private val links: List<String>, private val red: Boolean,
    private val onOpen: (String, ClipVideo?, String) -> Unit
) : LinkPopup {
    override var onClosed: (() -> Unit)? = null
    private class Item(val label: String, val icon: String, val act: String)

    private val main = Handler(Looper.getMainLooper())
    private val d = ctx.resources.displayMetrics.density
    private val th = Themes.current()
    private val spin = WinSpinnerDrawable()
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val box = RectF()
    @Volatile private var result: ClipVideo? = null
    @Volatile private var done = false
    private var known = false
    private var open = false
    private var quality = false
    private var items: List<Item> = emptyList()
    private var fly = 0f
    private var anim: ValueAnimator? = null
    private var closed = false
    private var t0 = System.currentTimeMillis()
    private val born = t0
    private val view = object : View(ctx) {
        override fun onDraw(c: Canvas) { paintAll(c, width.toFloat(), height.toFloat()) }
        override fun onTouchEvent(e: MotionEvent): Boolean {
            if (e.action == MotionEvent.ACTION_UP) tap(e.x, e.y, width.toFloat(), height.toFloat())
            return true
        }
    }
    private val ticker = object : Runnable { override fun run() { tick() } }

    private fun params(full: Boolean): WindowManager.LayoutParams {
        val s = if (full) WindowManager.LayoutParams.MATCH_PARENT else (80 * d).toInt()
        val lp = WindowManager.LayoutParams(s, s, type,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL, PixelFormat.TRANSLUCENT)
        lp.gravity = Gravity.CENTER_VERTICAL or Gravity.END
        lp.x = if (full) 0 else (8 * d).toInt()
        return lp
    }

    override fun start() {
        try { wm.addView(view, params(false)) } catch (e: Throwable) { LogStore.err("NeoBubble:add", e); closed = true; onClosed?.invoke(); return }
        view.scaleX = 0.3f; view.scaleY = 0.3f
        view.animate().scaleX(1f).scaleY(1f).setDuration(260).start()
        val u = links[0]
        Thread {
            result = try { ClipWatch.resolve(ctx, u) } catch (_: Throwable) { null }
            done = true
        }.apply { isDaemon = true }.start()
        main.post(ticker)
    }

    private fun life() = if (open) 8000L else 6000L

    private fun tick() {
        if (closed) return
        val now = System.currentTimeMillis()
        if (done && !known) {
            known = true; t0 = now; spin.stop()
            if (result == null && red) { close(true); return }
        }
        if (known && now - t0 >= life()) { close(true); return }
        if (!known && now - born >= 26000L) { close(true); return }
        view.invalidate()
        main.postDelayed(ticker, 40L)
    }

    private fun mainItems(): List<Item> =
        if (result == null) listOf(Item("متصفح Joyboy", "globe", "web"))
        else listOf(Item("تحميل", "download", "q"), Item("مشاهدة", "play", "watch"), Item("مشاهدة وترجمة", "translate", "tr"),
            Item("متصفح Joyboy", "globe", "web"), Item("التلفزيون", "tv", "tv"))

    private fun qualityItems(): List<Item> =
        listOf("1080", "720", "480", "360").map { Item(it + "p", "", "dl" + it) } + Item("صوت بس", "headphones", "dlaudio")

    private fun show(list: List<Item>) {
        items = list; t0 = System.currentTimeMillis()
        anim?.cancel()
        anim = ValueAnimator.ofFloat(0f, 1f).apply { duration = 320; addUpdateListener { fly = it.animatedValue as Float; view.invalidate() }; start() }
    }

    private fun satX(i: Int, cx: Float) = cx + (Math.cos(Math.toRadians(i * 360.0 / items.size - 90.0)) * 118 * d * fly).toFloat()
    private fun satY(i: Int, cy: Float) = cy + (Math.sin(Math.toRadians(i * 360.0 / items.size - 90.0)) * 118 * d * fly).toFloat()

    private fun tap(x: Float, y: Float, w: Float, h: Float) {
        if (closed) return
        if (!open) {
            if (!known) return
            open = true
            try { wm.updateViewLayout(view, params(true)) } catch (_: Throwable) {}
            show(mainItems())
            return
        }
        val cx = w / 2f; val cy = h / 2f
        for (i in items.indices) {
            if (Math.hypot((x - satX(i, cx)).toDouble(), (y - satY(i, cy)).toDouble()) <= 38 * d) { pick(items[i]); return }
        }
        if (Math.hypot((x - cx).toDouble(), (y - cy).toDouble()) <= 40 * d && quality) { quality = false; show(mainItems()); return }
        close(true)
    }

    private fun pick(it: Item) {
        val r = result
        if (it.act == "q") {
            // اختيار الجودة دواير ليوتيوب بس — غيره بيروح لمسار التحميل العادي
            if (r != null && r.kind == "YT") { quality = true; show(qualityItems()); return }
            close(true); onOpen("dl", r, links[0]); return
        }
        close(true)
        onOpen(it.act, r, links[0])
    }

    private fun disc(c: Canvas, x: Float, y: Float, r: Float) {
        p.reset(); p.isAntiAlias = true; p.color = th.card
        p.setShadowLayer(8 * d, 0f, 3 * d, 0x66000000)
        c.drawCircle(x, y, r, p)
        p.clearShadowLayer(); p.style = Paint.Style.STROKE; p.strokeWidth = 2 * d; p.color = th.primary
        c.drawCircle(x, y, r, p)
    }

    private fun icon(c: Canvas, name: String, x: Float, y: Float, s: Float, col: Int) {
        if (name == "tv" || name == "x") {
            p.reset(); p.isAntiAlias = true; p.style = Paint.Style.STROKE; p.strokeWidth = 2.2f * d; p.strokeCap = Paint.Cap.ROUND; p.color = col
            val h = s / 2f
            if (name == "tv") {
                box.set(x - h, y - h * 0.75f, x + h, y + h * 0.5f); c.drawRoundRect(box, 3 * d, 3 * d, p)
                c.drawLine(x - h * 0.5f, y + h * 0.85f, x + h * 0.5f, y + h * 0.85f, p)
            } else {
                val k = h * 0.6f
                c.drawLine(x - k, y - k, x + k, y + k, p); c.drawLine(x + k, y - k, x - k, y + k, p)
            }
        } else Icons.draw(c, name, x - s / 2f, y - s / 2f, s, col)
    }

    private fun paintAll(c: Canvas, w: Float, h: Float) {
        var cx = w / 2f; val cy = h / 2f
        if (open) {
            c.drawColor(Color.argb((190 * fly).toInt().coerceIn(0, 255), 0, 0, 0))
            if (!quality) cx = (w - 48 * d) + (w / 2f - (w - 48 * d)) * fly
            for (i in items.indices) {
                val x = satX(i, cx); val y = satY(i, cy)
                disc(c, x, y, 32 * d)
                val it = items[i]
                if (it.icon.isNotEmpty()) icon(c, it.icon, x, y, 26 * d, th.text)
                p.reset(); p.isAntiAlias = true; p.textAlign = Paint.Align.CENTER; p.typeface = android.graphics.Typeface.DEFAULT_BOLD
                if (it.icon.isEmpty()) { p.color = th.text; p.textSize = 14 * d; c.drawText(it.label, x, y + 5 * d, p) }
                else { p.color = Color.WHITE; p.textSize = 12 * d; c.drawText(it.label, x, y + 48 * d, p) }
            }
        }
        val r = 33 * d
        p.reset(); p.isAntiAlias = true
        p.shader = LinearGradient(cx - r, cy - r, cx + r, cy + r, th.primary, th.accent, Shader.TileMode.CLAMP)
        c.drawCircle(cx, cy, r, p)
        p.shader = null
        if (!known) {
            val s = (18 * d).toInt()
            spin.setBounds(cx.toInt() - s, cy.toInt() - s, cx.toInt() + s, cy.toInt() + s)
            spin.draw(c)
        } else {
            icon(c, if (open) { if (quality) "download" else "x" } else if (result != null) "play" else "globe", cx, cy, 28 * d, th.onPrimary)
            val left = 1f - ((System.currentTimeMillis() - t0).toFloat() / life()).coerceIn(0f, 1f)
            p.reset(); p.isAntiAlias = true; p.style = Paint.Style.STROKE; p.strokeWidth = 3 * d; p.strokeCap = Paint.Cap.ROUND; p.color = th.primary
            box.set(cx - r - 4 * d, cy - r - 4 * d, cx + r + 4 * d, cy + r + 4 * d)
            c.drawArc(box, -90f, 360f * left, false, p)
        }
    }

    override fun close(animate: Boolean) {
        if (closed) return
        closed = true
        main.removeCallbacks(ticker); anim?.cancel(); spin.stop()
        onClosed?.invoke()
        val drop = Runnable { try { wm.removeView(view) } catch (_: Throwable) {} }
        if (!animate) { drop.run(); return }
        // الخروج عكس الظهور: الدواير ترجع للمركز، وبعدين الدايرة تصغر وتختفي
        val shrink = Runnable { view.animate().scaleX(0f).scaleY(0f).alpha(0f).setDuration(240)
            .setInterpolator(android.view.animation.AnticipateInterpolator()).withEndAction(drop).start() }
        if (open && fly > 0f) {
            anim = ValueAnimator.ofFloat(fly, 0f).apply { duration = 220; addUpdateListener { fly = it.animatedValue as Float; view.invalidate() }; start() }
            main.postDelayed(shrink, 220L)
        } else shrink.run()
        main.postDelayed(drop, 700L)
    }
}
