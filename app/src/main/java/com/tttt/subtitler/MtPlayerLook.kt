package com.tttt.subtitler

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import android.graphics.drawable.Animatable
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.view.Gravity
import android.view.View
import android.widget.HorizontalScrollView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import java.io.File

/**
 * (v899) مظهر المشغّل من MeeTube — كل الخيارات هنا متوصّلة فعليًا ومحفوظة في Cfg (بتفضل بعد إعادة التشغيل):
 *  • (v1901) مفيش اختيار لودر خلاص: لودر MeeTube اتشال، واللودينج الرسمي هو حلقة نقط ويندوز 8.1 (WinSpinnerDrawable)
 *  • progress_glow    توهّج رأس شريط التقدم (GlowProgressBar.Head بتاع MeeTube)
 *  • seek thumb       نقطة / صورة (نفس ملف filesDir/seek_thumb بتاع SeekThumb في MeeTube)
 *  • gest_levels / gest_seek / gest_dbl_ms   إيماءات المشغّل (مستويات الصوت/السطوع · سحب التقديم · مدة الضغطتين)
 *  • mt_player_anim   انتقال فتح/قفل المشغّل (player_open_enter / player_close_exit)
 *  • hide_btn_dl      إخفاء زرار ⬇ من شريط المشغّل
 * كله موبايل/تابلت (MtGlass.on()) — التلفزيون ما بيتلمسش.
 */
object MtLook {
    // ---------- توهّج رأس الشريط ----------
    fun glowOn(): Boolean = try { Cfg.bool("progress_glow", true) } catch (_: Throwable) { true }

    /** منقول من GlowProgressBar.Head في MeeTube: بيضاوي بلون الرأس بيتلاشى بنعومة (جرس مش خط مستقيم) */
    class Glow {
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        private var radius = 0f
        private var colorSet = 0
        fun draw(c: Canvas, x: Float, cy: Float, r: Float, color: Int) {
            if (!glowOn() || r <= 0f) return
            if (color != colorSet || r != radius || paint.shader == null) {
                colorSet = color; radius = r
                val rgb = color and 0x00FFFFFF
                val a = Color.alpha(color) * 0xB3 / 255
                val colors = IntArray(FALLOFF.size) { rgb or (Math.round(a * FALLOFF[it]) shl 24) }
                paint.shader = RadialGradient(0f, 0f, r, colors, STOPS, Shader.TileMode.CLAMP)
            }
            val save = c.save()
            c.translate(x, cy); c.scale(1f, 0.6f)
            c.drawCircle(0f, 0f, r, paint)
            c.restoreToCount(save)
        }
        companion object {
            private val STOPS = floatArrayOf(0f, 0.2f, 0.4f, 0.6f, 0.8f, 1f)
            private val FALLOFF = floatArrayOf(1f, 0.78f, 0.45f, 0.2f, 0.06f, 0f)
        }
    }

    // ---------- مقبض السيك (نقطة / صورة) ----------
    private fun thumbFile(ctx: Context) = File(ctx.filesDir, "seek_thumb")
    fun thumbIsPicture(ctx: Context): Boolean = try { thumbFile(ctx).exists() } catch (_: Throwable) { false }

    /** منقول من SeekThumb.load: الصورة (GIF/WebP متحرك كمان) بحد أقصى 192px */
    fun loadThumb(ctx: Context): Drawable? {
        val f = thumbFile(ctx)
        if (!f.exists()) return null
        return try {
            val d: Drawable? = if (Build.VERSION.SDK_INT >= 28) {
                android.graphics.ImageDecoder.decodeDrawable(android.graphics.ImageDecoder.createSource(f)) { dec, info, _ ->
                    val mx = Math.max(info.size.width, info.size.height)
                    if (mx > 192) dec.setTargetSampleSize(Math.max(1, mx / 192))
                }
            } else {
                val o = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
                android.graphics.BitmapFactory.decodeFile(f.path, o)
                o.inSampleSize = Math.max(1, Math.max(o.outWidth, o.outHeight) / 192); o.inJustDecodeBounds = false
                android.graphics.BitmapFactory.decodeFile(f.path, o)?.let { BitmapDrawable(ctx.resources, it) }
            }
            (d as? Animatable)?.start()
            d
        } catch (_: Throwable) { null }
    }

    fun setThumbDot(ctx: Context) { try { thumbFile(ctx).delete() } catch (_: Throwable) {} }
    fun pickThumbPicture(ctx: Context) { try { com.tttt.subtitler.mtui.SeekThumb.setType(ctx, com.tttt.subtitler.mtui.SeekThumb.PICTURE) } catch (_: Throwable) {} }

    // ---------- الإيماءات (PlayerGesturePrefs في MeeTube) ----------
    fun levelSwipes(): Boolean = try { !MtGlass.on() || Cfg.bool("gest_levels", true) } catch (_: Throwable) { true }
    fun seekSwipe(): Boolean = try { !MtGlass.on() || Cfg.bool("gest_seek", true) } catch (_: Throwable) { true }
    fun doubleTapMs(): Long = try { if (!MtGlass.on()) 10_000L else Cfg.int("gest_dbl_ms", 10).coerceIn(5, 60) * 1000L } catch (_: Throwable) { 10_000L }

    // ---------- انتقال المشغّل ----------
    fun playerAnim(): Boolean = try { MtGlass.on() && Cfg.bool("mt_player_anim", true) } catch (_: Throwable) { false }
    fun hideDl(): Boolean = try { Cfg.bool("hide_btn_dl", false) } catch (_: Throwable) { false }

    // ================= واجهة الإعدادات =================
    fun views(ctx: Context, ui: Ui, th: Theme): List<View> = listOf(
        ui.noHint(),
        ui.text("✨ شريط التقدّم ومقبض السيك", 13f, th.text, true),
        ui.chips(listOf("⚪ نقطة", "🖼 صورة"), { if (thumbIsPicture(ctx)) "🖼 صورة" else "⚪ نقطة" }) { n -> if (n == "🖼 صورة") pickThumbPicture(ctx) else setThumbDot(ctx) },
        ui.noHint(),
        ui.text("👆 إيماءات المشغّل", 13f, th.text, true),
        ui.switchRow("سحب الصوت/السطوع على جانبي الفيديو", levelSwipes()) { Cfg.put("gest_levels", if (it) "1" else "0") },
        ui.switchRow("سحب أفقي للتقديم/الترجيع", seekSwipe()) { Cfg.put("gest_seek", if (it) "1" else "0") },
        ui.slider("مدة الضغطتين للتقديم/الترجيع", Cfg.int("gest_dbl_ms", 10).coerceIn(5, 60), 5, 60, " ث") { Cfg.put("gest_dbl_ms", it.toString()) },
        ui.text("🎞 الحركة والأزرار", 13f, th.text, true),
        ui.switchRow("إخفاء زرار ⬇ تحميل من شريط المشغّل", hideDl()) { Cfg.put("hide_btn_dl", if (it) "1" else "0") })   // (v1390) اللودر وتوهّج التقدّم وحركة فتح/قفل المشغّل مكانهم «✨ الأنيميشن والمظهر» في تبويب المظهر (كانت مكررة ٣ مرات)

    /** (v1277) قسم «✨ الأنيميشن والمظهر» · (v1390) بقى في تبويب المظهر بس (اتشال من يوتيوب) — كل مفتاح بيتعرض من مكان واحد */
    fun animSection(ctx: Context, ui: Ui, th: Theme): View = ui.section("✨ الأنيميشن والمظهر", true,
        ui.switchRow("🎞 حركة فتح/قفل المشغّل (تكبير ناعم + تلاشي)", Cfg.bool("mt_player_anim", true)) { Cfg.put("mt_player_anim", if (it) "1" else "0") },
        ui.switchRow("✨ توهّج رأس شريط التقدّم", glowOn()) { Cfg.put("progress_glow", if (it) "1" else "0") },
        ui.switchRow("🫧 زجاج سائل (Liquid Glass)", try { com.tttt.subtitler.mtui.Glass.isLiquid(ctx) } catch (_: Throwable) { false }) { try { com.tttt.subtitler.mtui.Glass.setLiquid(ctx, it) } catch (_: Throwable) {} },
        ui.switchRow("🔍 عدسة وحركة شريط التبويبات", try { com.tttt.subtitler.mtui.NavLens.enabled(ctx) } catch (_: Throwable) { false }) { try { com.tttt.subtitler.mtui.NavLens.setEnabled(ctx, it) } catch (_: Throwable) {} },
        ui.text("بعض التغييرات بتظهر بعد قفل وفتح الصفحة أو التطبيق.", 12f, th.muted))   // (v1390) «انتقالات التبويبات» و«الاهتزاز اللمسي» مكانهم قسم «الحركة والوصول» تحت (كانوا مكررين هنا)
}
