package com.tttt.subtitler

import android.app.Activity
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.view.View

/** (v2291) شاشة «السجل». الفيديو المختار بيروح لـMain عن طريق TabNav.pendingHistOpen. */
class HistActivity : Activity() {
    private var leaving = false

    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        try {
            val th = Themes.current()
            window.setBackgroundDrawable(android.graphics.drawable.ColorDrawable(th.bg))
            window.statusBarColor = th.bg
            window.navigationBarColor = th.bg
            if (th.isLight) {
                var f = View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR
                if (Build.VERSION.SDK_INT >= 27) f = f or View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR
                window.decorView.systemUiVisibility = f
            }
            val goMain: (String) -> Unit = { tab -> startActivity(TabNav.main(this, tab)) }
            val onNav: ((Int) -> Unit)? = if (DeviceUi.isTv(this)) null else { n ->
                when (n) {
                    2 -> startActivity(TabNav.front(Intent(this, com.jhaiian.clint.browser.MainActivity::class.java)))
                    3 -> startActivity(TabNav.front(FilesHub.intent(this)))
                    else -> goMain(when (n) { 0 -> "videos"; 1 -> "music"; 4 -> "youtube"; 7 -> "settings"; else -> "tasks" })
                }
                overridePendingTransition(R.anim.page_in_left, R.anim.page_out)
            }
            HistRails.build(this, Ui(this, th), th, { finish() }, { leaving = true }, { _, src, ref, title ->
                TabNav.pendingHistOpen = arrayOf(src, ref, title)
                startActivity(Intent(this, MainActivity::class.java).addFlags(TabNav.F))
            }, onNav)
        } catch (e: Throwable) { LogStore.err("Hist:create", e); finish() }
    }

    override fun onStop() {
        super.onStop()
        if (leaving) finish()
    }
}
