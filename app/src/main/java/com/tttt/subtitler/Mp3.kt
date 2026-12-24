package com.tttt.subtitler

import android.app.Activity
import android.app.AlertDialog
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import java.io.File
import java.nio.ByteOrder

/** (v2228 — طلب علي) الصوت المتحمّل MP3: فك m4a بـMediaCodec وترميزه بمكتبة LAME (cpp/mp3bridge.c) */
object Mp3 {
    private external fun nOpen(rate: Int, ch: Int, kbps: Int): Long
    private external fun nEncode(h: Long, pcm: ShortArray, frames: Int, ch: Int, out: ByteArray): Int
    private external fun nFlush(h: Long, out: ByteArray): Int
    private external fun nClose(h: Long)

    /** سؤال الصيغة. onPick(true) = MP3. لازم من الـUI thread */
    fun ask(act: Activity, onPick: (Boolean) -> Unit) {
        if (act.isFinishing || act.isDestroyed) return
        AlertDialog.Builder(act).setTitle("🎧 تحميل الصوت")
            .setItems(arrayOf("MP3 — يشتغل على أي جهاز", "M4A — أسرع، زي ما هو من يوتيوب")) { _, i -> onPick(i == 0) }
            .show()
    }

    /** من خيط خلفي. false = فشل (الملف الأصلي مايتلمسش) */
    fun encode(src: File, out: File, stop: () -> Boolean): Boolean {
        val ex = MediaExtractor()
        var dec: MediaCodec? = null
        var h = 0L
        try {
            System.loadLibrary("mp3bridge")
            ex.setDataSource(src.absolutePath)
            val track = (0 until ex.trackCount).firstOrNull { ex.getTrackFormat(it).getString(MediaFormat.KEY_MIME)?.startsWith("audio/") == true } ?: return false
            val fmt = ex.getTrackFormat(track)
            ex.selectTrack(track)
            val d = MediaCodec.createDecoderByType(fmt.getString(MediaFormat.KEY_MIME)!!)
            dec = d
            d.configure(fmt, null, null, 0)
            d.start()
            var rate = fmt.getInteger(MediaFormat.KEY_SAMPLE_RATE)
            var ch = fmt.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
            val info = MediaCodec.BufferInfo()
            var inDone = false
            var outDone = false
            out.outputStream().use { os ->
                while (!outDone) {
                    if (stop()) return false
                    if (!inDone) {
                        val i = d.dequeueInputBuffer(10000L)
                        if (i >= 0) {
                            val n = ex.readSampleData(d.getInputBuffer(i)!!, 0)
                            if (n < 0) {
                                d.queueInputBuffer(i, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                                inDone = true
                            } else {
                                d.queueInputBuffer(i, 0, n, ex.sampleTime, 0)
                                ex.advance()
                            }
                        }
                    }
                    val o = d.dequeueOutputBuffer(info, 10000L)
                    if (o == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                        rate = d.outputFormat.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                        ch = d.outputFormat.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
                    } else if (o >= 0) {
                        if (info.size > 0) {
                            if (ch !in 1..2) return false
                            val b = d.getOutputBuffer(o)!!
                            b.position(info.offset)
                            b.limit(info.offset + info.size)
                            val sb = b.order(ByteOrder.nativeOrder()).asShortBuffer()
                            val pcm = ShortArray(sb.remaining())
                            sb.get(pcm)
                            val frames = pcm.size / ch
                            if (h == 0L) h = nOpen(rate, ch, 192)
                            if (h == 0L) return false
                            val mp3 = ByteArray(frames * 2 + 16384)
                            val n = nEncode(h, pcm, frames, ch, mp3)
                            if (n < 0) return false
                            os.write(mp3, 0, n)
                        }
                        d.releaseOutputBuffer(o, false)
                        if ((info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) outDone = true
                    }
                }
                if (h == 0L) return false
                val tail = ByteArray(16384)
                val n = nFlush(h, tail)
                if (n > 0) os.write(tail, 0, n)
            }
            return out.length() > 0L
        } catch (t: Throwable) {
            LogStore.err("Mp3.encode", t)
            return false
        } finally {
            if (h != 0L) try { nClose(h) } catch (_: Throwable) {}
            try { dec?.stop() } catch (_: Throwable) {}
            try { dec?.release() } catch (_: Throwable) {}
            try { ex.release() } catch (_: Throwable) {}
        }
    }
}
