package com.tttt.subtitler

import android.view.Gravity
import android.view.ViewGroup
import android.widget.FrameLayout
import com.jhaiian.clint.downloads.DownloadsPage
import com.jhaiian.clint.downloads.DownloadsPageHost

/** (v2379) صفحة التحميلات جوه MainActivity: من غير Activity جديدة، وشريط التنقل فوقها. */
class DownloadsInside private constructor(private val act: androidx.fragment.app.FragmentActivity) {
    private var backCb: androidx.activity.OnBackPressedCallback? = null   // (v2427) فوق المتصفح: زرار الرجوع يقفل الصفحة
    lateinit var page: DownloadsPage
        private set
    private lateinit var root: FrameLayout

    fun back() {
        val d = act.onBackPressedDispatcher
        if (d.hasEnabledCallbacks()) d.onBackPressed() else close()
    }

    fun close() {
        if (act is MainActivity) { if (act.dlPage !== this) return; act.dlPage = null }
        else { if (over?.get() !== this) return; over = null; backCb?.remove(); backCb = null }
        (root.parent as? ViewGroup)?.removeView(root)
        if (::page.isInitialized) page.dispose()
    }

    companion object {
        private var over: java.lang.ref.WeakReference<DownloadsInside>? = null

        /** (v2427) التحميلات صفحة فوق المتصفح، من غير Activity جديدة */
        fun overBrowser(act: androidx.fragment.app.FragmentActivity) {
            val cur = over?.get()
            if (cur != null && cur.act === act && cur.root.parent != null) return
            val self = show(act) { n ->
                if (n != 2) act.startActivity(TabNav.main(act, when (n) { 0 -> "videos"; 1 -> "music"; 4 -> "youtube"; 7 -> "settings"; else -> "tasks" }))
            }
            over = java.lang.ref.WeakReference(self)
            val cb = object : androidx.activity.OnBackPressedCallback(true) { override fun handleOnBackPressed() { self.close() } }
            act.onBackPressedDispatcher.addCallback(act, cb)
            self.backCb = cb
        }

        fun show(act: androidx.fragment.app.FragmentActivity, onNav: (Int) -> Unit): DownloadsInside {
            val self = DownloadsInside(act)
            val content = act.findViewById<ViewGroup>(android.R.id.content)
            val th = Themes.current()
            val ui = Ui(act, th)
            val root = FrameLayout(act).apply { isClickable = true; fitsSystemWindows = true; setBackgroundColor(th.bg) }
            self.root = root
            val skel = HistRails.skeletonOver(root, th, ui)   // (v2436) السكلتون الأول، والصفحة التقيلة تتبني بعده
            val bar = BottomNav(act, ui, th, BottomNav.DL, false) { i -> self.close(); onNav(i) }
            bar.onHist = { self.close(); if (act is MainActivity) act.openHistFromDownloads() else HistRails.overBrowser(act) }
            root.addView(MtFloat.capsule(act, th, ui, bar), FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM))
            content.addView(root, FrameLayout.LayoutParams(-1, -1))
            root.requestApplyInsets()
            root.startAnimation(android.view.animation.AnimationUtils.loadAnimation(act, R.anim.page_in_smooth))
            root.postDelayed({
                if (root.parent == null || act.isFinishing || act.isDestroyed) return@postDelayed
                try {
                    self.page = DownloadsPageHost.create(act) { self.close() }
                    root.addView(DownloadsPageHost.view(act, self.page), 0, FrameLayout.LayoutParams(-1, -1))
                    Skeleton.hide(skel)
                } catch (e: Throwable) { LogStore.err("DownloadsInside:build", e); self.close() }
            }, 200L)
            return self
        }
    }
}
