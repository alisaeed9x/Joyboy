package com.tttt.subtitler

import android.net.Uri
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.TransferListener
import java.util.concurrent.ConcurrentHashMap

/** (v1925) مواقع كتير بتحط ترويسة صورة (PNG/JPG/GIF…) قبل بيانات TS: مشغّل الويب بيتخطّاها وExoPlayer بيقول "Cannot find sync byte". بنقصّها من أول الملف بس؛ أي محتوى تاني بيعدّي زي ما هو */
class TsUnwrap private constructor(private val up: DataSource, private val skips: ConcurrentHashMap<String, Int>) : DataSource {
    private var head = ByteArray(0)
    private var at = 0

    override fun addTransferListener(transferListener: TransferListener) = up.addTransferListener(transferListener)
    override fun getUri(): Uri? = up.uri
    override fun getResponseHeaders(): Map<String, List<String>> = up.responseHeaders
    override fun close() { head = ByteArray(0); at = 0; up.close() }

    override fun open(dataSpec: DataSpec): Long {
        head = ByteArray(0); at = 0
        val key = dataSpec.uri.toString()
        if (!key.startsWith("http", true)) return up.open(dataSpec)
        if (dataSpec.position > 0L) {
            val s = skips[key] ?: 0
            return up.open(if (s > 0) dataSpec.buildUpon().setPosition(dataSpec.position + s).build() else dataSpec)
        }
        val len = up.open(dataSpec)
        if (dataSpec.length != -1L) return len   // طلب byte-range: مانلمسوش
        var buf = ByteArray(64 * 1024)
        var n = 0
        var eof = false
        fun fill(want: Int) {
            if (want > buf.size) buf = buf.copyOf(want)
            while (!eof && n < want) { val r = up.read(buf, n, want - n); if (r < 0) eof = true else n += r }
        }
        fill(377)   // (v1953) ٣ حزم TS عشان نعرف الملف السليم
        var off = 0
        if (!known(buf, n)) {
            val img = image(buf, n)
            val need = if (img) 3 else 5   // من غير ترويسة صورة بنطلب تكرار أكتر عشان المقاطع المشفّرة ماتتقصش غلط
            val max = if (img) 512 * 1024 else 64 * 1024
            var i = 1
            var want = 4096
            while (off == 0) {
                fill(minOf(want, max))
                while (i + 188 * (need - 1) < n) {
                    var k = 0
                    while (k < need && buf[i + 188 * k] == SYNC) k++
                    if (k == need) { off = i; break }
                    i++
                }
                if (eof || want >= max) break
                want *= 4
            }
        }
        if (off > 0) {
            if (skips.put(key, off) == null) LogStore.add("🧩 المقطع متغلّف بترويسة مزيفة — اتقص " + off + " بايت")
        }
        head = buf.copyOf(n); at = off
        return if (len == -1L) len else len - off
    }

    override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
        if (at < head.size) {
            val c = minOf(length, head.size - at)
            System.arraycopy(head, at, buffer, offset, c)
            at += c
            return c
        }
        return up.read(buffer, offset, length)
    }

    companion object {
        private const val SYNC: Byte = 0x47
        fun factory(upstream: DataSource.Factory): DataSource.Factory {
            val skips = ConcurrentHashMap<String, Int>()
            return DataSource.Factory { TsUnwrap(upstream.createDataSource(), skips) }
        }
        private fun tag(b: ByteArray, n: Int, o: Int, s: String): Boolean = n >= o + s.length && s.indices.all { b[o + it] == s[it].code.toByte() }
        private fun image(b: ByteArray, n: Int): Boolean =
            tag(b, n, 1, "PNG") || tag(b, n, 0, "GIF8") || tag(b, n, 0, "BM") || tag(b, n, 8, "WEBP") ||
                (n > 2 && b[0] == 0xFF.toByte() && b[1] == 0xD8.toByte())
        private fun known(b: ByteArray, n: Int): Boolean =
            (n > 376 && b[0] == SYNC && b[188] == SYNC && b[376] == SYNC) ||   // (v1953) TS سليم: كان بيتقص منه أول حزمة (PAT) فالمشغّل مايلاقيش أي مسار
            tag(b, n, 0, "#EXT") || tag(b, n, 0, "ID3") || tag(b, n, 4, "ftyp") || tag(b, n, 4, "styp") || tag(b, n, 4, "moof") ||
                tag(b, n, 4, "moov") || tag(b, n, 4, "sidx") || tag(b, n, 0, "FLV") || tag(b, n, 0, "OggS") || tag(b, n, 8, "AVI ")
    }
}
