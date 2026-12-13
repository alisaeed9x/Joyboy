package com.tttt.subtitler

import android.app.Activity
import com.jhaiian.clint.downloads.DownloadHandoff
import com.jhaiian.clint.mediacapture.MediaCaptureHandoff
import com.jhaiian.clint.ui.theme.AppThemeHandoff

/**
 * (v1891) تحميلات المتصفح بقت تروح لمركز تحميلات Joyboy (نفس مسار الأداة القديمة):
 * المهمة بتظهر في مركز التحميلات وتقدر تتوقف/تكمّل/تتلغي وتتسترجع من هناك، بدل ما تتحفظ في قائمة المتصفح لوحده.
 */
internal object ClintDownloadBridge {
    fun install() {
        // (v1895) ثيم المتصفح يتبع ثيم التطبيق (فاتح/كريمي · داكن/AMOLED) بدل إعداد المتصفح لوحده.
        AppThemeHandoff.install { MeeRes.night() }
        // (v1911) شريط Joyboy السفلي بيظهر جوه تبويب المتصفح
        try { JoyboyBrowserBar.install() } catch (t: Throwable) { LogStore.err("clintNavBar", t) }
        // (v1912) جسور التشغيل والتحميل: Joyboy هو اللي بيقرر، وClint واجهة بس
        try { ClintBridges.install() } catch (t: Throwable) { LogStore.err("clintBridges", t) }

        DownloadHandoff.sink = DownloadHandoff.Sink { ctx, url, name, mime, ua, ref, ck, _ ->
            try {
                DmTasks.start(ctx.applicationContext, url, name, mime.ifBlank { null }, ua, ck.ifBlank { null }, ref)
                true
            } catch (t: Throwable) {
                LogStore.err("clintDl", t)
                false
            }
        }
        // (v1893) «تلفزيون» في لوحة الالتقاط: نفس مسار الإرسال القديم (Links.sendToTv)
        MediaCaptureHandoff.tv = MediaCaptureHandoff.TvSink { ctx, url, _, _, _, _ ->
            try {
                val act = ctx as? Activity
                if (act == null) false else { Links.sendToTv(act, url); true }
            } catch (t: Throwable) {
                LogStore.err("clintTv", t)
                false
            }
        }
    }
}
