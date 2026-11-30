package com.tttt.subtitler

import android.content.Context
import android.os.Build
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL

/**
 * (v1475) نسخة APK المناسبة للتلفزيون: الموبايل بيحمّلها من ريليز GitHub بنفس إصدار الموبايل حسب معمارية التلفزيون
 * (armeabi-v7a لو التلفزيون 32-bit أو ما قالش) ويوزّعها بدل ملف الموبايل نفسه (arm64) اللي كان بيطلع «مش متوافق».
 * ما اتجرّبش على جهاز.
 */
object TvApk {
    /** معمارية الملف المناسب: أول معمارية معروفة من قايمة التلفزيون، وغير كده armeabi-v7a (الأوسع توافقًا) */
    fun pickAbi(tvAbis: String): String {
        val l = tvAbis.split(",").map { it.trim() }.filter { it.isNotEmpty() }
        for (a in l) if (a == "arm64-v8a" || a == "armeabi-v7a") return a
        return "armeabi-v7a"
    }

    private fun vcode(pi: android.content.pm.PackageInfo): Long = if (Build.VERSION.SDK_INT >= 28) pi.longVersionCode else @Suppress("DEPRECATION") pi.versionCode.toLong()

    private fun valid(ctx: Context, f: File, wantCode: Long): Boolean = try {
        if (!f.isFile || f.length() < 100_000L) false
        else {
            val pi = ctx.packageManager.getPackageArchiveInfo(f.path, 0)
            pi != null && pi.packageName == ctx.packageName && vcode(pi) == wantCode
        }
    } catch (_: Throwable) { false }

    /** @return ملف جاهز + رسالة فاضية، أو null + سبب الفشل. بيتنادى من خيط خلفي بس (شبكة). */
    fun ensure(ctx: Context, vname: String, wantCode: Long, abi: String, log: (String) -> Unit): Pair<File?, String> {
        val dest = File(ctx.cacheDir, "tv_push_" + abi + ".apk")
        if (valid(ctx, dest, wantCode)) return dest to ""
        return try {
            val want = UpdateSheet.verParts(vname)
            if (want.isEmpty()) return null to "مش عارف إصدار البرنامج"
            val c = URL("https://api.github.com/repos/alisaeed9x/Joyboy/releases?per_page=30").openConnection() as HttpURLConnection
            var url = ""; var size = 0L
            try {
                c.connectTimeout = 8000; c.readTimeout = 12000
                c.setRequestProperty("Accept", "application/vnd.github+json"); c.setRequestProperty("User-Agent", "Joyboy")
                if (c.responseCode != 200) return null to ("رد النت " + c.responseCode)
                val arr = org.json.JSONArray(c.inputStream.bufferedReader().readText())
                for (i in 0 until arr.length()) {
                    val rel = arr.optJSONObject(i) ?: continue
                    if (rel.optBoolean("draft")) continue
                    val got = UpdateSheet.verParts(rel.optString("name"))
                    if (got.size < 2 || got != want) continue
                    val assets = rel.optJSONArray("assets") ?: continue
                    for (k in 0 until assets.length()) {
                        val o = assets.getJSONObject(k)
                        val n = o.optString("name")
                        if (n.endsWith(".apk") && n.contains(abi)) { url = o.optString("browser_download_url"); size = o.optLong("size"); break }
                    }
                    if (url.isNotEmpty()) break
                }
            } finally { try { c.disconnect() } catch (_: Throwable) {} }
            if (url.isEmpty()) return null to ("ما لقيتش ملف " + abi + " لإصدار " + vname + " على GitHub")
            log("⬇ بنزّل نسخة التلفزيون (" + abi + ") من GitHub")
            try { dest.delete() } catch (_: Throwable) {}
            val d = URL(url).openConnection() as HttpURLConnection
            try {
                d.connectTimeout = 8000; d.readTimeout = 20000
                if (d.responseCode != 200) return null to ("تنزيل نسخة التلفزيون رد " + d.responseCode)
                d.inputStream.use { ins -> FileOutputStream(dest).use { out -> ins.copyTo(out, 65536) } }
            } finally { try { d.disconnect() } catch (_: Throwable) {} }
            if (size > 0L && dest.length() != size) { try { dest.delete() } catch (_: Throwable) {}; return null to "نسخة التلفزيون نزلت ناقصة" }
            if (!valid(ctx, dest, wantCode)) { try { dest.delete() } catch (_: Throwable) {}; return null to "ملف التلفزيون مش مطابق لنسخة الموبايل (حزمة أو رقم بناء)" }
            dest to ""
        } catch (e: Throwable) { null to ("ما قدرتش أجيب نسخة التلفزيون: " + (e.message ?: e.javaClass.simpleName).take(80)) }
    }
}
