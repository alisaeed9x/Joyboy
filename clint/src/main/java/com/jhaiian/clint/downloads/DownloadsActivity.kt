package com.jhaiian.clint.downloads

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.ViewGroup
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import com.jhaiian.clint.base.ClintActivity

open class DownloadsActivity : ClintActivity() {

    protected open val isDownloadReceiver: Boolean get() = false

    private lateinit var page: DownloadsPage

    internal val uiState: DownloadsUiState get() = page.uiState

    companion object {
        const val EXTRA_OPEN_ID = "open_download_id"

        fun open(context: Context) {
            context.startActivity(
                Intent(context, DownloadsActivity::class.java).apply {
                    addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP)
                }
            )
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        page = DownloadsPage(this, isDownloadReceiver, embedded = false) { finish() }
        page.start(intent)
        val hasBar = !isDownloadReceiver && com.jhaiian.clint.app.JoyHost.appNavBar != null
        setContent { page.Content(reserveBar = hasBar, bottomBar = if (hasBar) ({ DownloadsJoyBar() }) else null) }
    }

    /** (v1970) شريط التنقل الأساسي بتاع البرنامج جوه شاشة التنزيلات */
    @Composable
    private fun DownloadsJoyBar() {
        val barView = remember { com.jhaiian.clint.app.JoyHost.appNavBar?.invoke(this@DownloadsActivity, 21) } ?: return
        AndroidView(
            factory = { (barView.parent as? ViewGroup)?.removeView(barView); barView },
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(start = 10.dp, end = 10.dp, bottom = 6.dp)
                .height(56.dp)
        )
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        page.newIntent(intent)
    }

    override fun onResume() {
        super.onResume()
        page.resume()
    }

    override fun onDestroy() {
        page.dispose()
        super.onDestroy()
    }
}
