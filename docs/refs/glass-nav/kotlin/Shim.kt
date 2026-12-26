package android.graphics
import java.awt.geom.*
class Shader { enum class TileMode { CLAMP } }
class LinearGradientData(val x0: Float, val y0: Float, val x1: Float, val y1: Float, val c: IntArray, val s: FloatArray)
typealias ShaderT = LinearGradientData
fun LinearGradient(x0: Float, y0: Float, x1: Float, y1: Float, a: Int, b: Int, t: Shader.TileMode) = LinearGradientData(x0, y0, x1, y1, intArrayOf(a, b), floatArrayOf(0f, 1f))
fun LinearGradient(x0: Float, y0: Float, x1: Float, y1: Float, c: IntArray, s: FloatArray, t: Shader.TileMode) = LinearGradientData(x0, y0, x1, y1, c, s)
class Paint(flags: Int = 0) {
    enum class Style { FILL, STROKE }
    enum class Cap { ROUND }
    enum class Join { ROUND }
    var style = Style.FILL; var color = -16777216; var strokeWidth = 1f; var strokeCap = Cap.ROUND; var strokeJoin = Join.ROUND
    var shader: ShaderT? = null
    var alpha: Int get() = color ushr 24; set(v) { color = (color and 0xFFFFFF) or (v shl 24) }
    companion object { const val ANTI_ALIAS_FLAG = 1 }
}
class Path {
    enum class Direction { CW }
    val g = Path2D.Float()
    fun reset() = g.reset()
    fun moveTo(x: Float, y: Float) = g.moveTo(x, y)
    fun lineTo(x: Float, y: Float) = g.lineTo(x, y)
    fun quadTo(a: Float, b: Float, x: Float, y: Float) = g.quadTo(a, b, x, y)
    fun cubicTo(a: Float, b: Float, c: Float, d: Float, x: Float, y: Float) = g.curveTo(a, b, c, d, x, y)
    fun close() = g.closePath()
    fun addCircle(x: Float, y: Float, r: Float, d: Direction) = g.append(Ellipse2D.Float(x - r, y - r, 2 * r, 2 * r), false)
}
class Canvas(val g: java.awt.Graphics2D) {
    private val stack = ArrayList<Pair<AffineTransform, java.awt.Shape?>>()
    private fun col(c: Int) = java.awt.Color(c, true)
    private fun put(s: java.awt.Shape, p: Paint) {
        val sh = p.shader
        g.paint = if (sh != null) java.awt.LinearGradientPaint(sh.x0, sh.y0, sh.x1, sh.y1, sh.s, Array(sh.c.size) { col(sh.c[it]) }) else col(p.color)
        if (p.style == Paint.Style.FILL) g.fill(s) else { g.stroke = java.awt.BasicStroke(p.strokeWidth, java.awt.BasicStroke.CAP_ROUND, java.awt.BasicStroke.JOIN_ROUND); g.draw(s) }
    }
    fun drawPath(path: Path, p: Paint) = put(path.g, p)
    fun drawCircle(x: Float, y: Float, r: Float, p: Paint) = put(Ellipse2D.Float(x - r, y - r, 2 * r, 2 * r), p)
    fun save() { stack.add(g.transform to g.clip) }
    fun clipPath(path: Path) = g.clip(path.g)
    fun restore() { val (t, c) = stack.removeAt(stack.size - 1); g.transform = t; g.clip = c }
    fun translate(x: Float, y: Float) = g.translate(x.toDouble(), y.toDouble())
    fun scale(x: Float, y: Float) = g.scale(x.toDouble(), y.toDouble())
}
