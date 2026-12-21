package com.tttt.subtitler

import android.app.Activity
import android.content.Context
import android.graphics.Typeface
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
    /** (v2153) على التلفزيون أكواد ريموت IR مش مطلوبة (التلفزيون مابيبعتش IR) — بتتنزّل على الموبايل بس */
    private val TV_SKIP = setOf("irdb_tv_mi.txt", "irdb_sat.txt", "irdb_tv.txt")
    fun wanted(): List<A> = if (DeviceUi.tvNow()) ALL.filter { it.name !in TV_SKIP } else ALL
    fun missing(c: Context): List<A> = wanted().filter { !present(c, it) }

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
    fun fetchOne(c: Context, a: A, prog: (Long, Long) -> Unit = { _, _ -> }): Boolean {
        if (present(c, a)) return true
        if (!busy.add(a.name)) return false
        val tmp = File(root(c), a.name + ".part")
        return try {
            root(c).mkdirs()
            val cn = java.net.URL(BASE + a.name + ".gz").openConnection()
            cn.connectTimeout = 15000; cn.readTimeout = 60000
            val total = cn.contentLengthLong
            var cnt = 0L
            cn.getInputStream().use { raw ->
                // (v2077) عدّاد بايتات الملف المضغوط (اللي بينزل فعلًا) عشان نسبة التقدّم
                val counting = object : java.io.FilterInputStream(raw) {
                    override fun read(): Int { val r = super.read(); if (r >= 0) { cnt++; prog(cnt, total) }; return r }
                    override fun read(b: ByteArray, off: Int, len: Int): Int { val r = super.read(b, off, len); if (r > 0) { cnt += r; prog(cnt, total) }; return r }
                }
                GZIPInputStream(counting).use { gz -> tmp.outputStream().use { out -> gz.copyTo(out, 64 * 1024) } }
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

    /** (v2077) كل الناقص بيعدّي على طابور FrQueue (واحد ورا واحد). الكولباكات القديمة مابقتش بتتنده (الشريط فوق بيعرض التقدّم). */
    fun downloadMissing(c: Context, onTick: () -> Unit = {}, onDone: () -> Unit = {}) {
        for (a in missing(c)) try { FrQueue.retry(c, "asset:" + a.name) } catch (_: Throwable) {}
    }

    fun totalMb(c: Context): Int = missing(c).sumOf { it.mb }
}

/** (v2050) الخطوط برّه الـAPK: Cairo وIBM Plex بس مدمجين، والباقي بيتنزّل في الخلفية لـ`filesDir/fonts`. */
object FontStore {
    private val bundled = setOf("cairo.ttf", "ibm_plex.ttf")
    private const val BASE = "https://raw.githubusercontent.com/alisaeed9x/Joyboy/1a3588a4f8bae7a6efa51faf4f5d214f1d87ebf2/app/src/main/assets/fonts/"
    private val running = java.util.concurrent.atomic.AtomicBoolean(false)
    private val remote: Map<String, String> = mapOf(
        "almarai.ttf" to "5a27c0335fb86512c8a9fce4afdfb54d9bf22b21077702bae8ce7b1dc665fca6",
        "amiri.ttf" to "0c7ce4c081c691fece2cef08994a6503dc2edc0ae5ce6a6c9ebe11098abf1e21",
        "aref_ruqaa.ttf" to "824749357a2770e6cd9d1cbd8b24b14dc91465d0a83d7485101c6c93a7589acf",
        "changa.ttf" to "64124e8e4c08ff873698c2549a9e410a961cfc10537cf48f9b5a8b869f2b382c",
        "el_messiri.ttf" to "b14f456353aa1d3e127d8e8f8afa6a199c0f0af18b63f15d6bdc0805daf9aaf7",
        "harmattan.ttf" to "b29f6f0091b79f752013c5e0a1e608034d3a04940f779cf92ef2f98373cdb2f8",
        "jomhuria.ttf" to "b58fb58cb5ba1059a9f95a261c9078daf44d19f91c26d4f041ddbc4d4b87d204",
        "katibeh.ttf" to "8f13c22d864d997a52aaa70baea36b133425135eb0f5e42573376113426e92e9",
        "lalezar.ttf" to "239dd57895afd7bf2a0ef6e867a9daa73b9ed38cb322359555d23ff030141145",
        "lateef.ttf" to "a8ab9d69e8b793fa612712b6e16db6681efe9ce23a48d38b33b1775e704191d6",
        "mada.ttf" to "d471809edabf1319d00f3f4d52cdaa904137ca24c14a99f042cb45e0bf62d974",
        "marhey.ttf" to "28ab0d9b45cb0e3fd13aa29e2bd59950ad05f9da0ed5781521d9c09a135a7450",
        "mirza.ttf" to "845e89bd50ad0daeacfb7055e1cca08d9795a7ee89540e30af565e2470401875",
        "noto_kufi.ttf" to "27343e169ff1ea8521dc6fe898da8029e62df31b8cf3bcc4897ce5db6d2c0aa7",
        "noto_naskh.ttf" to "f3134a5df9046a545ac66cbc54668b9df278a73561147ef58bea2c1747773de8",
        "noto_sans_arabic.ttf" to "5ee57918223d58ffc45d55a476f4fbadb7724f6c5021026b872e2bfd6511e6a8",
        "readex_pro.ttf" to "65d8bdbdf97bc5d514740bdfbddb98ae23681435134bbfa33c6cba65ce22637c",
        "reem_kufi.ttf" to "d417a105e4caee4a3d606818b382ef45b72c32c933d641acce0120228ac4a3cf",
        "scheherazade.ttf" to "cc6b40c13db51359bde99cf91b5a9a3af512e702141808773beffbcad615560b",
        "tajawal.ttf" to "047b9285b8930b5182baabd6c0c9c4a3863db898b935960f5e6171c9be318c4d"
    )

    /** null = الخط لسه ما نزلش (المنادي بيستخدم خط النظام ومايخزّنوش في الكاش) */
    fun load(c: Context, fn: String, wght: Int): Typeface? {
        val f = File(File(c.filesDir, "fonts"), fn)
        if (f.isFile) {
            try { Typeface.Builder(f).setFontVariationSettings("'wght' $wght").build()?.let { return it } } catch (_: Exception) {}
            return try { Typeface.createFromFile(f) } catch (_: Exception) { null }
        }
        if (fn !in bundled) { sync(c.applicationContext); return null }
        try { Typeface.Builder(c.assets, "fonts/$fn").setFontVariationSettings("'wght' $wght").build()?.let { return it } } catch (_: Exception) {}
        return try { Typeface.createFromAsset(c.assets, "fonts/$fn") } catch (_: Exception) { null }
    }

    fun missing(c: Context): Int = remote.keys.count { !File(File(c.filesDir, "fonts"), it).isFile }
    fun reset(c: Context) { for (n in remote.keys) File(File(c.filesDir, "fonts"), n).delete() }

    /** (v2077) بيحط الخطوط الناقصة في طابور FrQueue (آخر الطابور). آمن يتنده كتير (من load) — لو في الطابور أو فشل قبل كده مابيعملش حاجة. */
    fun sync(c: Context) {
        if (missing(c) == 0) return
        try { FrQueue.ensure(c, "fonts") } catch (_: Throwable) {}
    }

    /** (v2077) بينزّل كل الخطوط الناقصة واحد ورا واحد من خيط الطابور. prog(بايتات نزلت, تقدير الإجمالي). false = في خط فشل (الباقي اتجرّب). */
    fun fetchAll(c: Context, prog: (Long, Long) -> Unit): Boolean {
        if (!running.compareAndSet(false, true)) return false
        val dir = File(c.filesDir, "fonts")
        var allOk = true
        try {
            dir.mkdirs()
            val todo = remote.entries.filter { !File(dir, it.key).isFile }
            var got = 0L
            val est = (todo.size * 330L * 1024L).coerceAtLeast(1L)   // تقدير لحد ما الأحجام الفعلية تتعرف
            for ((name, sha) in todo) {
                try {
                    val tmp = File(dir, "$name.part")
                    val cn = java.net.URL(BASE + name).openConnection()
                    cn.connectTimeout = 15000; cn.readTimeout = 30000
                    cn.getInputStream().use { i -> tmp.outputStream().use { o ->
                        val b = ByteArray(32 * 1024)
                        while (true) { val r = i.read(b); if (r < 0) break; o.write(b, 0, r); got += r; prog(got, maxOf(est, got + 1L)) }
                    } }
                    val h = MessageDigest.getInstance("SHA-256").digest(tmp.readBytes()).joinToString("") { "%02x".format(it) }
                    if (h == sha) tmp.renameTo(File(dir, name)) else { tmp.delete(); allOk = false }
                } catch (t: Throwable) { LogStore.err("FontStore:" + name, t); allOk = false }
            }
        } catch (t: Throwable) { LogStore.err("FontStore", t); allOk = false } finally { running.set(false) }
        return allOk && missing(c) == 0
    }
}
