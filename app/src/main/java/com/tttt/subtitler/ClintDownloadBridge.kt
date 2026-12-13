package com.tttt.subtitler

import com.jhaiian.clint.downloads.DownloadHandoff

/**
 * (v1891) تحميلات المتصفح بقت تروح لمركز تحميلات Joyboy (نفس مسار الأداة القديمة):
 * المهمة بتظهر في مركز التحميلات وتقدر تتوقف/تكمّل/تتلغي وتتسترجع من هناك، بدل ما تتحفظ في قائمة المتصفح لوحده.
 */
internal object ClintDownloadBridge {
    fun install() {
        DownloadHandoff.sink = DownloadHandoff.Sink { ctx, url, name, mime, ua, ref, ck, _ ->
            try {
                DmTasks.start(ctx.applicationContext, url, name, mime.ifBlank { null }, ua, ck.ifBlank { null }, ref)
                true
            } catch (t: Throwable) {
                LogStore.err("clintDl", t)
                false
            }
        }
    }
}
