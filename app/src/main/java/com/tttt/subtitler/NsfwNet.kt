package com.tttt.subtitler

import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors

/**
 * (v2120 — خطة JOYBOY_PROTECTED_CONTENT_PLAN §4) مشغّل موديل كشف الصور (GantMan MobileNetV2 140، MIT) بكوتلن نقي:
 * من غير أي مكتبة نيتف ولا تغيير في إعدادات البيلد. الموديل نفسه اتحوّل من TFLite لصيغة JNSF (أوزان int8 لكل قناة) وبيتنزّل من «مركز الموديلات».
 * الإدخال: 224×224×3 (RGB من 0 لـ1، NHWC). الإخراج: 5 احتمالات بالترتيب drawings · hentai · neutral · porn · sexy.
 * مفيش أي اعتماد على أندرويد هنا، عشان يتجرّب لوحده.
 */
class NsfwNet private constructor(private val ops: Array<Op>, private val nTensors: Int, private val inId: Int, private val outId: Int) {
    class Op(
        val t: Int, val act: Int, val stride: Int, val a: Int, val b: Int, val out: Int, val c: Float, val k: Int, val free: IntArray,
        val kh: Int, val kw: Int, val cin: Int, val cout: Int, val sc: FloatArray?, val bias: FloatArray?, val q: ByteArray?
    )

    companion object {
        const val SIZE = 224
        val LABELS = arrayOf("drawings", "hentai", "neutral", "porn", "sexy")
        private val pool by lazy {
            val n = Runtime.getRuntime().availableProcessors().coerceIn(1, 4)
            Executors.newFixedThreadPool(n) { r -> Thread(r, "nsfw-net").apply { isDaemon = true; priority = Thread.MIN_PRIORITY } }
        }
        private val threads get() = Runtime.getRuntime().availableProcessors().coerceIn(1, 4)

        /** بيرجّع null لو الملف مش بصيغة صحيحة (مفيش كراش) */
        fun load(f: File): NsfwNet? = try { parse(f.readBytes()) } catch (_: Throwable) { null }

        fun parse(d: ByteArray): NsfwNet? {
            if (d.size < 13 || d[0] != 'J'.code.toByte() || d[1] != 'N'.code.toByte() || d[2] != 'S'.code.toByte() || d[3] != 'F'.code.toByte() || d[4].toInt() != 1) return null
            val bb = ByteBuffer.wrap(d).order(ByteOrder.LITTLE_ENDIAN)
            bb.position(5)
            val nt = bb.short.toInt() and 0xFFFF; val inp = bb.short.toInt() and 0xFFFF; val outp = bb.short.toInt() and 0xFFFF; val nop = bb.short.toInt() and 0xFFFF
            val list = ArrayList<Op>(nop)
            for (i in 0 until nop) {
                val t = bb.get().toInt() and 0xFF; val act = bb.get().toInt() and 0xFF; val st = bb.get().toInt() and 0xFF
                val a = bb.short.toInt() and 0xFFFF; val b = bb.short.toInt() and 0xFFFF; val out = bb.short.toInt() and 0xFFFF
                val c = bb.float; val k = bb.short.toInt() and 0xFFFF
                val nf = bb.get().toInt() and 0xFF
                val free = IntArray(nf) { bb.short.toInt() and 0xFFFF }
                var kh = 0; var kw = 0; var cin = 0; var cout = 0
                var sc: FloatArray? = null; var bias: FloatArray? = null; var q: ByteArray? = null
                if (t == 1 || t == 2 || t == 7) {
                    kh = bb.short.toInt() and 0xFFFF; kw = bb.short.toInt() and 0xFFFF; cin = bb.short.toInt() and 0xFFFF; cout = bb.short.toInt() and 0xFFFF
                    sc = FloatArray(cout) { bb.float }; bias = FloatArray(cout) { bb.float }
                    val n = if (t == 2) cout * kh * kw else cout * kh * kw * cin
                    if (n <= 0 || bb.remaining() < n) return null
                    q = ByteArray(n); bb.get(q)
                }
                list.add(Op(t, act, st, a, b, out, c, k, free, kh, kw, cin, cout, sc, bias, q))
            }
            if (bb.remaining() != 0) return null
            return NsfwNet(list.toTypedArray(), nt, inp, outp)
        }

        private fun parFor(n: Int, body: (Int, Int) -> Unit) {
            val th = threads
            if (th <= 1 || n < 2 * th) { body(0, n); return }
            val chunk = (n + th - 1) / th
            val latch = CountDownLatch(th)
            var err: Throwable? = null
            for (w in 0 until th) {
                val s = w * chunk; val e = minOf(n, s + chunk)
                pool.execute { try { if (s < e) body(s, e) } catch (t: Throwable) { err = t } finally { latch.countDown() } }
            }
            latch.await()
            err?.let { throw it }
        }
    }

    /** x: 224*224*3 floats (RGB، 0..1). بيرجّع 5 احتمالات. ممكن يرمي استثناء لو الذاكرة خلصت — اللي ينده يلقطه. */
    fun run(x: FloatArray): FloatArray {
        val T = arrayOfNulls<FloatArray>(nTensors)
        val H = IntArray(nTensors); val W = IntArray(nTensors); val C = IntArray(nTensors)
        T[inId] = x; H[inId] = SIZE; W[inId] = SIZE; C[inId] = 3
        var wbuf = FloatArray(0)
        for (op in ops) {
            val xin = T[op.a] ?: return FloatArray(5)
            val h = H[op.a]; val w = W[op.a]; val c = C[op.a]
            var y: FloatArray; var oh = h; var ow = w; var oc = c
            when (op.t) {
                4 -> { y = FloatArray(xin.size) { xin[it] * op.c } }
                5 -> { y = FloatArray(xin.size) { xin[it] - op.c } }
                3 -> {
                    y = FloatArray(xin.size)
                    if (op.b != 0xFFFF) { val z = T[op.b]!!; for (i in y.indices) y[i] = xin[i] + z[i] } else for (i in y.indices) y[i] = xin[i] + op.c
                }
                6 -> {
                    oh = 1; ow = 1; y = FloatArray(c)
                    val n = h * w
                    for (p in 0 until n) { val o = p * c; for (i in 0 until c) y[i] += xin[o + i] }
                    val inv = 1f / n; for (i in 0 until c) y[i] *= inv
                }
                8 -> {
                    y = FloatArray(xin.size)
                    var mx = Float.NEGATIVE_INFINITY; for (v in xin) if (v > mx) mx = v
                    var s = 0f; for (i in xin.indices) { val e = Math.exp((xin[i] - mx).toDouble()).toFloat(); y[i] = e; s += e }
                    for (i in y.indices) y[i] /= s
                }
                7 -> {
                    oc = op.cout; oh = 1; ow = 1; y = FloatArray(oc)
                    val q = op.q!!; val cin = op.cin
                    for (o in 0 until oc) { var s = 0f; val base = o * cin; for (i in 0 until cin) s += xin[i] * q[base + i]; y[o] = s * op.sc!![o] + op.bias!![o] }
                }
                else -> {
                    val s = op.stride; val kh = op.kh; val kw = op.kw; oc = op.cout
                    oh = (h + s - 1) / s; ow = (w + s - 1) / s
                    val padH = maxOf((oh - 1) * s + kh - h, 0); val padW = maxOf((ow - 1) * s + kw - w, 0)
                    val pt = padH / 2; val pl = padW / 2
                    y = FloatArray(oh * ow * oc)
                    val q = op.q!!; val sc = op.sc!!; val bias = op.bias!!
                    if (op.t == 1) {
                        val cin = op.cin
                        val need = oc * kh * kw * cin
                        if (wbuf.size < need) wbuf = FloatArray(need)
                        val wf = wbuf
                        for (o in 0 until oc) { val sco = sc[o]; val b0 = o * kh * kw * cin; for (i in 0 until kh * kw * cin) wf[b0 + i] = q[b0 + i] * sco }
                        if (kh == 1 && kw == 1 && s == 1) {
                            parFor(h * w) { p0, p1 ->
                                for (p in p0 until p1) {
                                    val xo = p * cin; val yo = p * oc
                                    for (o in 0 until oc) { var a = bias[o]; val wo = o * cin; for (i in 0 until cin) a += xin[xo + i] * wf[wo + i]; y[yo + o] = a }
                                }
                            }
                        } else {
                            parFor(oh) { r0, r1 ->
                                for (oy in r0 until r1) for (ox in 0 until ow) {
                                    val yo = (oy * ow + ox) * oc
                                    for (o in 0 until oc) {
                                        var a = bias[o]; val wo = o * kh * kw * cin
                                        for (ky in 0 until kh) {
                                            val iy = oy * s + ky - pt; if (iy < 0 || iy >= h) continue
                                            for (kx in 0 until kw) {
                                                val ix = ox * s + kx - pl; if (ix < 0 || ix >= w) continue
                                                val xo = (iy * w + ix) * cin; val wk = wo + (ky * kw + kx) * cin
                                                for (i in 0 until cin) a += xin[xo + i] * wf[wk + i]
                                            }
                                        }
                                        y[yo + o] = a
                                    }
                                }
                            }
                        }
                    } else {
                        // depthwise: نعيد ترتيب الأوزان [k][c] عشان القناة تبقى متتالية
                        val kk = kh * kw
                        if (wbuf.size < kk * oc) wbuf = FloatArray(kk * oc)
                        val wf = wbuf
                        for (cc in 0 until oc) for (k in 0 until kk) wf[k * oc + cc] = q[cc * kk + k] * sc[cc]
                        parFor(oh) { r0, r1 ->
                            for (oy in r0 until r1) for (ox in 0 until ow) {
                                val yo = (oy * ow + ox) * oc
                                for (cc in 0 until oc) y[yo + cc] = bias[cc]
                                for (ky in 0 until kh) {
                                    val iy = oy * s + ky - pt; if (iy < 0 || iy >= h) continue
                                    for (kx in 0 until kw) {
                                        val ix = ox * s + kx - pl; if (ix < 0 || ix >= w) continue
                                        val xo = (iy * w + ix) * oc; val wk = (ky * kw + kx) * oc
                                        for (cc in 0 until oc) y[yo + cc] += xin[xo + cc] * wf[wk + cc]
                                    }
                                }
                            }
                        }
                    }
                }
            }
            if (op.act == 3) for (i in y.indices) { val v = y[i]; y[i] = if (v < 0f) 0f else if (v > 6f) 6f else v }
            T[op.out] = y; H[op.out] = oh; W[op.out] = ow; C[op.out] = oc
            for (f in op.free) T[f] = null
        }
        return T[outId] ?: FloatArray(5)
    }
}
