package com.tttt.subtitler

import android.app.Activity
import android.content.Context
import android.os.Handler
import android.os.Looper
import java.io.File
import java.io.InputStream
import java.security.MessageDigest
import java.util.concurrent.ConcurrentHashMap
import java.util.zip.GZIPInputStream

/**
 * (v2009 — طلب علي: تصغير الـAPK) الملفات النصية الكبيرة برّه الـAPK: قاعدة مانع الإعلانات وأكواد ريموت IR.
 * نفس فكرة [NativeLibs] بالظبط: الملفات موجودة في ريبو Joyboy في مجلد `big-assets/` كـgzip،
 * بتتنزّل مرة واحدة لأول تشغيل لـ`filesDir/bigassets`، والبصمة SHA-256 مكتوبة هنا جوه الكود.
 * القرّاء ([Sniffer] و[IrTv]) بيفضّلوا الملف المنزّل، ولو مش موجود بيرجعوا للنسخة المدمجة (لو لسه في الـAPK)
 * أو بيتعاملوا مع الغياب بهدوء بدل ما يكرشوا.
 */
object BigAssets {
    class A(val name: String, val nameAr: String, val mb: Int, val sha: String)

    val ALL: List<A> = listOf(
        A("ad_hosts.txt", "قاعدة مانع الإعلانات (٢٢٤ ألف دومين)", 6, "fb8d2ba02effb6800214dd024b368ffe1a366989a2158a22e599c32faefe837d"),
        A("irdb_tv_mi.txt", "أكواد ريموت التلفزيون (إضافية)", 5, "271fe525c7423d9cb0b2ef1e451ecb95e1f181daabbd810a814c7b46fcfa6852"),
        A("irdb_sat.txt", "أكواد ريموت الرسيفر", 1, "faf4c369be3dc286e7b1f62145db86ca69590e2c39271f01a21fb9e0c84e6ef5"),
        A("irdb_tv.txt", "أكواد ريموت التلفزيون (أساسية)", 1, "49a0639725c35bc2b4b9a0a06eedeefe9bc2b2b40f00897df04bf891b79de44c"),
    )

    private const val BASE = "https://raw.githubusercontent.com/alisaeed9x/Joyboy/main/big-assets/"
    private val verified = ConcurrentHashMap<String, Boolean>()
    private val busy = java.util.Collections.newSetFromMap(ConcurrentHashMap<String, Boolean>())

    private fun root(c: Context): File = File(c.filesDir, "bigassets")
    fun file(c: Context, name: String): File = File(root(c), name)
    fun present(c: Context, a: A): Boolean = file(c, a.name).isFile

    /** 0 = جاهز · 1 = بيتنزّل · 2 = ناقص */
    fun status(c: Context, a: A): Int = if (present(c, a)) 0 else if (busy.contains(a.name)) 1 else 2
    fun missing(c: Context): List<A> = ALL.filter { !present(c, it) }

    /** القراءة: الملف المنزّل الأول، وبعده النسخة المدمجة لو لسه موجودة. null = مفيش حاجة (الميزة بتتعطّل بهدوء) */
    fun open(c: Context, name: String): InputStream? {
        val f = file(c, name)
        if (f.isFile) return try { f.inputStream() } catch (_: Throwable) { null }
        return try { c.assets.open(name) } catch (_: Throwable) { null }
    }

    private fun sha256(f: File): String {
        val md = MessageDigest.getInstance("SHA-256")
        f.inputStream().use { i -> val b = ByteArray(64 * 1024); while (true) { val n = i.read(b); if (n < 0) break; md.update(b, 0, n) } }
        return md.digest().joinToString("") { "%02x".format(it) }
    }

    /** ينزّل ملف واحد: gzip من الريبو → فك → ملف مؤقت → بصمة → مكانه النهائي. true = بقى جاهز */
    private fun fetch(c: Context, a: A): Boolean {
        if (present(c, a)) return true
        if (!busy.add(a.name)) return false
        val tmp = File(root(c), a.name + ".part")
        return try {
            root(c).mkdirs()
            val cn = java.net.URL(BASE + a.name + ".gz").openConnection()
            cn.connectTimeout = 15000; cn.readTimeout = 60000
            cn.getInputStream().use { raw ->
                GZIPInputStream(raw).use { gz -> tmp.outputStream().use { out -> gz.copyTo(out, 64 * 1024) } }
            }
            val ok = sha256(tmp).equals(a.sha, true)
            if (ok) {
                val dst = file(c, a.name)
                try { dst.delete() } catch (_: Throwable) {}
                tmp.renameTo(dst)
                verified[a.name] = true
                LogStore.add("⬇ " + a.nameAr + ": اتنزّل (" + (dst.length() / 1024) + " كيلو)")
            } else {
                try { tmp.delete() } catch (_: Throwable) {}
                LogStore.add("⚠ " + a.nameAr + ": البصمة مش مطابقة — الملف اتمسح")
            }
            ok
        } catch (t: Throwable) {
            try { tmp.delete() } catch (_: Throwable) {}
            LogStore.err("BigAssets:" + a.name, t)
            false
        } finally { busy.remove(a.name) }
    }

    /** ينزّل كل الناقص على خيط خلفي، وبعد كل ملف بينادي onTick عشان الشاشة تتحدّث */
    fun downloadMissing(c: Context, onTick: () -> Unit = {}, onDone: () -> Unit = {}) {
        Thread {
            for (a in missing(c)) { fetch(c, a); try { Handler(Looper.getMainLooper()).post { onTick() } } catch (_: Throwable) {} }
            try { Handler(Looper.getMainLooper()).post { onDone() } } catch (_: Throwable) {}
        }.apply { isDaemon = true }.start()
    }

    fun totalMb(c: Context): Int = missing(c).sumOf { it.mb }
}
