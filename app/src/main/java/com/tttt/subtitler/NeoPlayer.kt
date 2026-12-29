package com.tttt.subtitler

import android.content.Context
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.InsetDrawable
import android.view.View

/** (v2323) شكل قوايم وأزرار المشغّل في سمة «نيو» بس. القديم والتلفزيون بيرجّعوا الأصلي زي ما هو.
 *  الألوان غامقة ثابتة لأن اللوح فوق الفيديو والنص أبيض، والإضاءة بلون الثيم. */
object NeoPlayer {
    fun on(c: Context): Boolean = Design.isNeo() && !TvFocus.onCtx(c)

    private fun alpha(c: Int, a: Int) = (a shl 24) or (c and 0x00FFFFFF)

    /** لوح: معدني غامق وخط مضيء حواليه بتوهّج خفيف */
    fun panel(c: Context, old: Drawable): Drawable {
        if (!on(c)) return old
        val d = c.resources.displayMetrics.density
        val pri = Themes.current().primary
        val glow = GradientDrawable().apply { cornerRadius = 28 * d; setStroke((4 * d).toInt(), alpha(pri, 0x26)) }
        val body = GradientDrawable(GradientDrawable.Orientation.TL_BR, intArrayOf(0xF5211C19.toInt(), 0xF70B0A0A.toInt())).apply {
            cornerRadius = 26 * d; setStroke(maxOf(1, d.toInt()), alpha(pri, 0x99))
        }
        return android.graphics.drawable.LayerDrawable(arrayOf<Drawable>(glow, InsetDrawable(body, (2 * d).toInt())))
    }

    /** زرار: نفس لونه بس بتدرّج ولمعة من فوق */
    fun btn(c: Context, fill: Int, old: Drawable): Drawable {
        if (!on(c)) return old
        val d = c.resources.displayMetrics.density
        val a = fill ushr 24
        val top = if (a < 0x80) 0x40FFFFFF else alpha(JbUi.mix(fill, -1, 0.14f), a)
        val low = if (a < 0x80) 0x14FFFFFF else fill
        return GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, intArrayOf(top, low)).apply {
            cornerRadius = 16 * d; setStroke(maxOf(1, d.toInt()), 0x3DFFFFFF)
        }
    }

    /** دخول القايمة: تطلع بنطّة والبنود ورا بعض */
    fun enter(v: View) {
        if (!on(v.context)) return
        v.translationY = 60 * v.resources.displayMetrics.density
        v.post {
            v.animate().translationY(0f).setDuration(Skins.dur(380L)).setInterpolator(Motion.BOUNCE).start()
            JoyFx.cascade(v)
        }
    }
}
