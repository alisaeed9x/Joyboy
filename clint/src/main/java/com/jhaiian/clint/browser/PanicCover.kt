package com.jhaiian.clint.browser

import android.content.Context
import android.graphics.Matrix
import android.graphics.SurfaceTexture
import android.media.MediaPlayer
import android.net.Uri
import android.view.Surface
import android.view.TextureView
import android.widget.FrameLayout
import com.jhaiian.clint.R

/** (v2366) ستارة الزرار الأحمر: فيديو فراخ خفيف صامت بيلف (بدل الشاشة السادة). بيتقفل بلمسة أو رجوع. */
internal class PanicCover(ctx: Context) : FrameLayout(ctx), TextureView.SurfaceTextureListener {
    private var player: MediaPlayer? = null
    private var surface: Surface? = null
    private val video = TextureView(ctx)

    init {
        setBackgroundColor(0xFF97D2EF.toInt())
        isClickable = true
        video.surfaceTextureListener = this
        addView(video, LayoutParams(-1, -1))
    }

    /** قص من النص عشان الفيديو يملا الشاشة من غير مط */
    private fun crop(w: Int, h: Int) {
        if (w <= 0 || h <= 0) return
        val s = maxOf(w / 480f, h / 854f)
        val m = Matrix()
        m.setScale(480f * s / w, 854f * s / h, w / 2f, h / 2f)
        video.setTransform(m)
    }

    override fun onSurfaceTextureAvailable(st: SurfaceTexture, w: Int, h: Int) {
        crop(w, h)
        try {
            val sf = Surface(st)
            surface = sf
            val p = MediaPlayer()
            player = p
            p.setDataSource(context, Uri.parse("android.resource://" + context.packageName + "/" + R.raw.panic_chicks))
            p.setSurface(sf)
            p.isLooping = true
            p.setVolume(0f, 0f)
            p.setOnPreparedListener { it.start() }
            p.prepareAsync()
        } catch (_: Throwable) { release() }
    }

    override fun onSurfaceTextureSizeChanged(st: SurfaceTexture, w: Int, h: Int) { crop(w, h) }
    override fun onSurfaceTextureUpdated(st: SurfaceTexture) {}
    override fun onSurfaceTextureDestroyed(st: SurfaceTexture): Boolean { release(); return true }

    private fun release() {
        try { player?.release() } catch (_: Throwable) {}
        player = null
        try { surface?.release() } catch (_: Throwable) {}
        surface = null
    }
}
