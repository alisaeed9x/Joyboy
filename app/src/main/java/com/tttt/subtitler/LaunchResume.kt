package com.tttt.subtitler

import android.content.Context
import android.net.Uri
import java.io.File

/**
 * (v1848 — بطلب علي) التطبيق يفتح على آخر فيديو اتفرّج عليه، ولو الملف المحلي اتمسح
 * بيتسأل سؤال بخيارين، ولو محدش اختار في ٥ ثواني الشاشة بترجع للقايمة اللي كان فيها.
 * الفيديو اللي اتسأل عليه بيتسجّل عشان ما يتسألش تاني مع كل فتحة.
 */
object LaunchResume {
    private const val SKIP_KEY = "resume_skip"
    private val MEDIA = Regex("\\.(mp4|m3u8|webm|mkv|mov|m4v)([?#]|$)", RegexOption.IGNORE_CASE)

    /** آخر فيديو (يوتيوب · متصفح · محلي) بالأحدث */
    fun last(ctx: Context): Recent? = try { Recents.merged(ctx, 30).firstOrNull { r -> r.posSec > 0.0 || r.durSec > 0.0 || r.subs > 0 || r.uri.isNotEmpty() } } catch (_: Throwable) { null }   // (v1854) صفحات PubHistory بتدخل بتقدّم صفر فمكانت بتنفع «آخر فيديو»

    /** الملف المحلي مش موجود أو مش مقروء */
    fun gone(ctx: Context, r: Recent): Boolean {
        val u = r.uri
        if (u.isEmpty()) return false
        return try {
            when {
                u.startsWith("file:", true) -> { val p = Uri.parse(u).path; p == null || !File(p).exists() }
                u.startsWith("content:", true) -> try { ctx.contentResolver.openAssetFileDescriptor(Uri.parse(u), "r")?.close(); false } catch (_: Throwable) { true }   // (v1854) الشرط كان معكوس: الملف الموجود كان بيتقال عليه «مش موجود»
                else -> false
            }
        } catch (_: Throwable) { true }
    }

    /** آخر فيديو محلي لسه موجود على الجهاز */
    fun lastLocal(ctx: Context): Recent? = try {
        Recents.merged(ctx, 60).firstOrNull { it.uri.isNotEmpty() && !gone(ctx, it) }
    } catch (_: Throwable) { null }

    /** صفحة الموقع اللي الفيديو جاي منها (مش لينك الستريم المؤقت) */
    fun pageOf(ctx: Context, r: Recent): String {
        val p = try { WebVideos.find(ctx, r.id)?.page ?: "" } catch (_: Throwable) { "" }
        if (p.isNotEmpty()) return p
        val u = r.url
        return if (u.startsWith("http", true) && !MEDIA.containsMatchIn(u)) u else ""
    }

    /** الفيديو ده اتسأل عليه خلاص (محدش اختار) — مش هنسأل تاني */
    // (v1854) قايمة صغيرة بدل معرّف واحد — فيديو تاني كان بيمسح اللي قبله فيتسأل عليه تاني كل فتحة
    fun skipped(id: String): Boolean = Cfg.str(SKIP_KEY, "").split(',').any { it == id }
    fun skip(id: String) {
        try {
            val cur = Cfg.str(SKIP_KEY, "").split(',').filter { it.isNotBlank() && it != id }
            Cfg.put(SKIP_KEY, (cur + id).takeLast(20).joinToString(","))
        } catch (_: Throwable) {}
    }
}
