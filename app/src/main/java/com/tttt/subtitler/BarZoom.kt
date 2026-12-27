package com.tttt.subtitler

import android.graphics.Bitmap
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.PixelCopy
import android.view.SurfaceView

/**
 * وضع «تكبير»: بيقيس الأشرطة السودا المحفورة جوه الفيديو (فوق وتحت) من كام فريم، عشان تتقص ومن غير مط.
 * القياس = أقل شريط اتشاف في فريم منوّر (مشهد ضلمة مايكبّرش زيادة). فيديو محمي أو فشل النسخ = من غير شريط.
 */
object BarZoom {
    private var key = ""
    private var best = -1f
    private var tries = 0
    private var busy = false
    private val h = Handler(Looper.getMainLooper())

    /** نسبة الشريط الواحد من ارتفاع الفيديو (0 لحد 0.16) */
    fun bar(videoKey: String, sv: SurfaceView, onChange: () -> Unit): Float {
        if (videoKey != key) { key = videoKey; best = -1f; tries = 0; busy = false; h.removeCallbacksAndMessages(null) }
        if (!busy && tries < 6) sample(videoKey, sv, onChange)
        return best.coerceAtLeast(0f)
    }

    private fun sample(k: String, sv: SurfaceView, onChange: () -> Unit) {
        if (Build.VERSION.SDK_INT < 24 || !sv.holder.surface.isValid) return
        busy = true
        val bmp = Bitmap.createBitmap(64, 200, Bitmap.Config.ARGB_8888)
        try {
            PixelCopy.request(sv, bmp, { r ->
                if (k == key) {
                    tries++
                    val m = if (r == PixelCopy.SUCCESS) measure(bmp) else -1f
                    if (m >= 0f && (best < 0f || m < best)) { best = m; onChange() }
                    if (tries < 6) h.postDelayed({ busy = false; if (k == key && sv.isAttachedToWindow) sample(k, sv, onChange) }, 2500L) else busy = false
                }
                bmp.recycle()
            }, h)
        } catch (_: Throwable) { busy = false; bmp.recycle() }
    }

    /** -1 لو الفريم ضلمة ومايتحكمش عليه */
    private fun measure(b: Bitmap): Float {
        fun black(y: Int): Boolean {
            for (x in 0 until b.width) { val c = b.getPixel(x, y); if (maxOf((c shr 16) and 255, (c shr 8) and 255, c and 255) > 28) return false }
            return true
        }
        val max = b.height * 16 / 100
        var top = 0
        while (top < max && black(top)) top++
        var bottom = 0
        while (bottom < max && black(b.height - 1 - bottom)) bottom++
        var lit = 0
        for (y in b.height / 4 until b.height * 3 / 4) if (!black(y)) lit++
        if (lit < b.height / 4) return -1f
        val n = minOf(top, bottom)
        return if (n < b.height * 3 / 100) 0f else n.toFloat() / b.height
    }
}
