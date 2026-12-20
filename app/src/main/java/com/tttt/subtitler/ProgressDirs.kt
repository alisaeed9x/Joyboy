package com.tttt.subtitler

import android.content.Context
import java.io.File

/**
 * (v2116) كل فولدرات تقدّم الترجمة: `progress` (جيميناي) + `progress-<محرك>` (المحركات الجديدة: جي ترانس، سينس فويس، Arasr، تعرّف النظام، هاردسب، جروك).
 * قبل كده المكتبة والمسح بالأحمر والنسخة الاحتياطية بتاعة الاسترجاع كانوا بيبصوا على `progress` بس، فترجمات المحركات الجديدة كانت مش بتتشاف ولا بتتمسح.
 */
object ProgressDirs {
    fun names(c: Context): List<String> {
        val out = arrayListOf("progress")
        try { c.applicationContext.filesDir.listFiles()?.forEach { if (it.isDirectory && it.name.startsWith("progress-")) out.add(it.name) } } catch (_: Throwable) {}
        return out
    }
    fun dirs(c: Context): List<File> = names(c).map { File(c.applicationContext.filesDir, it) }
    fun find(c: Context, id: String): File? { val k = Store.keyFor(id); return dirs(c).map { File(it, "$k.json") }.firstOrNull { it.exists() } }
    fun deleteAll(c: Context, id: String) {
        val k = Store.keyFor(id)
        for (d in dirs(c)) { try { File(d, "$k.json").delete() } catch (_: Throwable) {}; try { File(d, "$k.json.bad").delete() } catch (_: Throwable) {} }
    }
}
