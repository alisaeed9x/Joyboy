package com.jhaiian.clint.downloads

import android.view.View
import androidx.compose.ui.platform.ComposeView
import androidx.fragment.app.FragmentActivity

/** (v2379) مدخل :app لصفحة التحميلات من غير ما يحتاج Compose عنده */
object DownloadsPageHost {
    fun create(act: FragmentActivity, onExit: () -> Unit): DownloadsPage =
        DownloadsPage(act, isDownloadReceiver = false, embedded = true, onExit = onExit).also { it.start(null) }

    fun view(act: FragmentActivity, page: DownloadsPage): View =
        ComposeView(act).apply { setContent { page.Content(reserveBar = true) } }
}
