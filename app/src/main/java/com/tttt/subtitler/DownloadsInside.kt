package com.tttt.subtitler

import android.view.Gravity
import android.view.ViewGroup
import android.widget.FrameLayout
import com.jhaiian.clint.downloads.DownloadsPage
import com.jhaiian.clint.downloads.DownloadsPageHost

/** (v2379) صفحة التحميلات جوه MainActivity: من غير Activity جديدة، وشريط التنقل فوقها. */
class DownloadsInside private constructor(private val act: MainActivity) {
    lateinit var page: DownloadsPage
        private set
    private lateinit var root: FrameLayout

    fun back() {
        val d = act.onBackPressedDispatcher
        if (d.hasEnabledCallbacks()) d.onBackPressed() else close()
    }

    fun close() {
        if (act.dlPage !== this) return
        act.dlPage = null
        (root.parent as? ViewGroup)?.removeView(root)
        page.dispose()
    }

    companion object {
        fun show(act: MainActivity, onNav: (Int) -> Unit): DownloadsInside {
            val self = DownloadsInside(act)
            val content = act.findViewById<ViewGroup>(android.R.id.content)
            val th = Themes.current()
            val ui = Ui(act, th)
            self.page = DownloadsPageHost.create(act) { self.close() }
            val root = FrameLayout(act).apply { isClickable = true; fitsSystemWindows = true; setBackgroundColor(th.bg) }
            self.root = root
            root.addView(DownloadsPageHost.view(act, self.page), FrameLayout.LayoutParams(-1, -1))
            val bar = BottomNav(act, ui, th, BottomNav.DL, false) { i -> self.close(); onNav(i) }
            bar.onHist = { self.close(); act.openHistFromDownloads() }
            root.addView(MtFloat.capsule(act, th, ui, bar), FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM))
            content.addView(root, FrameLayout.LayoutParams(-1, -1))
            root.requestApplyInsets()
            root.startAnimation(android.view.animation.AnimationUtils.loadAnimation(act, R.anim.page_in_smooth))
            return self
        }
    }
}
