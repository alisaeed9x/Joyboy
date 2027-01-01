package com.jhaiian.clint.quiver

import android.content.Context
import android.webkit.JavascriptInterface
import androidx.preference.PreferenceManager
import com.jhaiian.clint.quiver.engine.QuiverGuardPaths
import com.jhaiian.clint.quiver.engine.QuiverGuardWebIntegration
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** (v1945) درع Joyboy: إعداد مانع الإعلانات بقوايم قوية (تلقائي أول مرة) + حارس النوافذ المنبثقة (POPUP) */
internal object JoyShield {
    const val PREF_POPUP = "joy_popup_shield"
    private const val PREF_SETUP = "joy_shield_setup_v1"

    /** عدد النوافذ المنبثقة والطبقات الخادعة اللي اتمنعت من ساعة ما التطبيق فتح */
    val popupBlocked = AtomicInteger(0)

    fun popupOn(ctx: Context): Boolean = PreferenceManager.getDefaultSharedPreferences(ctx).getBoolean(PREF_POPUP, true)

    fun adblockOn(ctx: Context): Boolean = QuiverGuardWebIntegration.isEnabled(ctx)

    fun isSetUp(ctx: Context): Boolean =
        PreferenceManager.getDefaultSharedPreferences(ctx).getBoolean(PREF_SETUP, false) && QuiverGuardPaths.databaseFile(ctx).exists()

    /** بينزّل القوايم المفعّلة ويجمّعها ويشغّل المانع. بيرجّع false لو مفيش ولا قايمة نزلت أو التجميع فشل */
    suspend fun setup(ctx: Context, status: (String) -> Unit): Boolean = withContext(Dispatchers.IO) {
        val app = ctx.applicationContext
        val db = FilterListDatabase(app)
        try {
            db.ensureStrongPreset()
            val lists = db.getAllFilterLists().filter { it.isEnabled && !it.isLocal }
            var n = 0
            for (l in lists) {
                n++
                if (l.isDownloaded) continue
                status("🛡 بنزّل: " + l.name + " (" + n + "/" + lists.size + ")")
                try {
                    FilterListDownloader.download(app, l).collect { p ->
                        if (p is FilterListDownloadProgress.Success) {
                            db.updateDownloadResult(l.id, p.file.absolutePath, p.bytesTotal, System.currentTimeMillis(), p.ruleCount, p.etag, p.lastModified)
                        }
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Throwable) {
                }
            }
            if (db.getAllFilterLists().none { it.isEnabled && it.isDownloaded }) return@withContext false
            status("🛡 بجمّع القوايم…")
            val ok = QuiverGuardAutoUpdater.recompile(app, db)
            if (ok) {
                PreferenceManager.getDefaultSharedPreferences(app).edit()
                    .putBoolean(PREF_SETUP, true).putBoolean(QuiverGuardWebIntegration.PREF_ENABLED, true).apply()
            }
            ok
        } finally {
            db.close()
        }
    }
}

/** (v1945) جسر JS ← حارس النوافذ المنبثقة: بيسأل لو شغّال وبيبلّغ عن اللي اتمنع */
internal class JoyPopupBridge(private val ctx: Context) {
    @JavascriptInterface fun on(): Boolean = try { JoyShield.popupOn(ctx) } catch (_: Throwable) { true }
    @JavascriptInterface fun hit(kind: String?, url: String?) { JoyShield.popupBlocked.incrementAndGet() }
}
