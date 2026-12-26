import android.graphics.Canvas
import com.tttt.subtitler.GlassNavPainter
import java.awt.*
import java.awt.image.BufferedImage

fun main() {
    val w = 1080; val hh = 420; val top = 190f; val n = 6
    val nav = GlassNavPainter(3f); val accent = 0xFF8B6B50.toInt()
    var frame = 0; var pos = 0f
    fun shot(press: Int, finger: Float?) {
        val img = BufferedImage(w, hh, BufferedImage.TYPE_INT_RGB); val g = img.createGraphics()
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON)
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE)
        g.color = Color(0x171213); g.fillRect(0, 0, w, 230); g.color = Color(0x8D7A6A); g.fillRect(0, 230, w, 110); g.color = Color(0x9A6C47); g.fillRect(0, 340, w, 80)
        nav.draw(Canvas(g), w.toFloat(), top, n, pos, accent, press)
        if (finger != null) { g.color = Color(255, 255, 255, 110); g.fillOval(finger.toInt() - 30, (top + 100).toInt(), 60, 60) }
        javax.imageio.ImageIO.write(img, "png", java.io.File("out/%04d.png".format(frame++))); g.dispose()
    }
    fun x(i: Float) = nav.iconX(w.toFloat(), n, i)
    fun wait(k: Int) = repeat(k) { shot(-1, null) }
    fun tap(to: Int) {
        repeat(5) { shot(to, x(to.toFloat())) }
        val from = pos
        for (f in 1..8) { pos = from + (to - from) * nav.ease(f / 8f); shot(-1, null) }
        wait(14)
    }
    wait(15); tap(1); tap(2); tap(5); tap(0)
    for (f in 0..75) { pos = 4.3f * nav.ease(f / 75f); shot(-1, x(pos)) }
    val from = pos
    for (f in 1..8) { pos = from + (4 - from) * nav.ease(f / 8f); shot(-1, null) }
    wait(20)
}
