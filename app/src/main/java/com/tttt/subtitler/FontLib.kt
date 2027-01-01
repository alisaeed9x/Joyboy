package com.tttt.subtitler

import android.content.Context
import android.os.Handler
import android.os.Looper
import java.io.File
import java.security.MessageDigest

/** (v2292) تنزيل خطوط المكتبة (Google Fonts، نسخة مثبّتة + بصمة) في filesDir/fonts */
object FontLib {
    private const val BASE = "https://raw.githubusercontent.com/google/fonts/d50d12f162efc7bde4ce60f64b03949c56c9f317/ofl/"
    private class F(val path: String, val size: Long, val sha: String, val latin: Boolean)
    private val files: Map<String, F> = mapOf(
        "lib_alexandria.ttf" to F("alexandria/Alexandria%5Bwght%5D.ttf", 332488L, "db8ae03b62d55a65aa4e04307878df8c00d6e5388e4800635cbe0e22b6411b64", false),
        "lib_rubik.ttf" to F("rubik/Rubik%5Bwght%5D.ttf", 359804L, "1b3a7437ba2af80e465e773ed60c5036d1ba6ace492d89046dbcf18fb31e4e88", false),
        "lib_vazirmatn.ttf" to F("vazirmatn/Vazirmatn%5Bwght%5D.ttf", 241328L, "696249a2c74b39ffdef55de4df2809c5b639d3ff80d618d8160a095d2fd49dca", false),
        "lib_markazitext.ttf" to F("markazitext/MarkaziText%5Bwght%5D.ttf", 296896L, "424b7331681160ff2a4b209bfc356ea9564d429a7daea43ee4dc28de8ff4f9fe", false),
        "lib_kufam.ttf" to F("kufam/Kufam%5Bwght%5D.ttf", 428544L, "f17a89b518c833de289598d0662bb9a07d09cc7d75b7079a15f1305f624bbcda", false),
        "lib_lemonada.ttf" to F("lemonada/Lemonada%5Bwght%5D.ttf", 189204L, "84134e9e1da7d593839073157980a4d38296d2be10b61469a8f3169204959ad9", false),
        "lib_rakkas.ttf" to F("rakkas/Rakkas-Regular.ttf", 146824L, "54278882e4774c14d50c3b555f127d0fe586366d5b787316ebbcbd8108829e60", false),
        "lib_baloobhaijaan2.ttf" to F("baloobhaijaan2/BalooBhaijaan2%5Bwght%5D.ttf", 285508L, "3e9f07fbc796c0ddcb3e6e0aa26f9c86741d9f5b7f5cb72f4ed3c06e55a19336", false),
        "lib_qahiri.ttf" to F("qahiri/Qahiri-Regular.ttf", 40728L, "9c4d8cfba7b663dad7eeeeb52a625749f3e1f5ec472a0a6333e1684a2f43dbdf", false),
        "lib_blaka.ttf" to F("blaka/Blaka-Regular.ttf", 58104L, "5cd0ff67dcfbc371c6450afffe10f6e7027ffada0c31f436beb8865e57b781a3", false),
        "lib_roboto.ttf" to F("roboto/Roboto%5Bwdth%2Cwght%5D.ttf", 488584L, "d7598e12c5dbef095ff8272cfc55da0250bd07fbdecbac8a530b9b277872a134", true),
        "lib_opensans.ttf" to F("opensans/OpenSans%5Bwdth%2Cwght%5D.ttf", 532636L, "36643644f318a812aab2d2ed3bb98f8cf0872527f835fe9398d95fe6b9adb878", true),
        "lib_poppins.ttf" to F("poppins/Poppins-SemiBold.ttf", 157312L, "d3bf1bdaf0550e83da9ac0b1d1d9fe6db086835a83aa28578e609a394b9a0286", true),
        "lib_montserrat.ttf" to F("montserrat/Montserrat%5Bwght%5D.ttf", 744936L, "0f7b311b2f3279e4eef9b2f968bcdbab6e28f4daeb1f049f4f278a902bcd82f7", true),
        "lib_inter.ttf" to F("inter/Inter%5Bopsz%2Cwght%5D.ttf", 876576L, "29160a80ff49ddcab2c97711247e08b1fab27a484a329ce8b813d820dc559031", true),
        "lib_nunito.ttf" to F("nunito/Nunito%5Bwght%5D.ttf", 276932L, "bb55a5ca5c2042335b3991af27c4d0705d0ef41cac6164ac737fd8f2a1e85207", true),
        "lib_oswald.ttf" to F("oswald/Oswald%5Bwght%5D.ttf", 172088L, "5b38c246e255a12f5712d640d56bcced0472466fc68983d2d0410ec0457c2817", true),
        "lib_merriweather.ttf" to F("merriweather/Merriweather%5Bopsz%2Cwdth%2Cwght%5D.ttf", 4628080L, "d0ed0e359e396af7ad05e73dffd11a3a4c326ea0d0283c56bd9361cb2cc86a96", true),
        "lib_comicneue.ttf" to F("comicneue/ComicNeue-Bold.ttf", 55716L, "3e7e5fccfd7e0788f317b43312151c1bd5cf058c9697a8d83eac3939050bd61e", true),
        "lib_bebasneue.ttf" to F("bebasneue/BebasNeue-Regular.ttf", 61400L, "08e4623805102d819f58601e46e345648846075e363b2ceb23313c2d1c83ec73", true)
    )
    private val running = java.util.Collections.synchronizedSet(HashSet<String>())

    fun isLatin(f: FontOpt) = files[f.file]?.latin == true
    fun busy(f: FontOpt) = f.file in running
    fun sizeText(f: FontOpt): String {
        val n = files[f.file]?.size ?: return ""   // خطوط التطبيق الأساسية بتنزل لوحدها
        return String.format(java.util.Locale.US, "%.1f MB", n / 1048576.0)
    }

    fun download(c: Context, f: FontOpt, done: (Boolean) -> Unit) {
        val name = f.file ?: return
        val info = files[name]
        if (info == null) { FontStore.sync(c.applicationContext); return }
        if (!running.add(name)) return
        val app = c.applicationContext
        Thread {
            var ok = false
            val dir = File(app.filesDir, "fonts")
            val tmp = File(dir, "$name.part")
            try {
                dir.mkdirs()
                val cn = java.net.URL(BASE + info.path).openConnection()
                cn.connectTimeout = 15000; cn.readTimeout = 30000
                cn.getInputStream().use { i -> tmp.outputStream().use { o -> i.copyTo(o) } }
                val h = MessageDigest.getInstance("SHA-256").digest(tmp.readBytes()).joinToString("") { "%02x".format(it) }
                ok = h == info.sha && tmp.renameTo(File(dir, name))
            } catch (e: Throwable) { LogStore.err("FontLib:$name", e) }
            if (!ok) tmp.delete()
            running.remove(name)
            Handler(Looper.getMainLooper()).post { done(ok) }
        }.start()
    }
}
