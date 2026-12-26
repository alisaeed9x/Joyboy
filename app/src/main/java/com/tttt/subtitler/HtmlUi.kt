package com.tttt.subtitler

import android.app.Activity
import android.app.Dialog
import android.view.KeyEvent
import android.webkit.JavascriptInterface
import android.webkit.WebView

/** الواجهة الجديدة (HTML من assets/ui) فوق الشاشة الحالية — القديمة زي ما هي */
object HtmlUi {
    fun show(act: Activity, run: (String) -> Unit) {
        val d = Dialog(act, android.R.style.Theme_Black_NoTitleBar)
        val w = WebView(act)
        w.settings.javaScriptEnabled = true
        fun leave(block: () -> Unit) = act.runOnUiThread {
            d.dismiss()
            try { block() } catch (e: Throwable) { LogStore.err("HtmlUi", e) }
        }
        w.addJavascriptInterface(object {
            @JavascriptInterface fun get(k: String): String = Cfg.str(k, "")
            @JavascriptInterface fun set(k: String, v: String) { Cfg.put(k, v) }
            @JavascriptInterface fun dark(): Boolean =
                (act.resources.configuration.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK) == android.content.res.Configuration.UI_MODE_NIGHT_YES
            @JavascriptInterface fun open(tab: String) { leave { (act as? MainActivity)?.openSettingsTab(tab) } }
            @JavascriptInterface fun more(name: String) { leave { run(name) } }
        }, "Android")
        d.setContentView(w)
        d.setOnKeyListener { _, code, ev ->
            if (code != KeyEvent.KEYCODE_BACK) false else {
                if (ev.action == KeyEvent.ACTION_UP) w.evaluateJavascript("back()") { if (it != "true") d.dismiss() }
                true
            }
        }
        d.setOnDismissListener { w.destroy() }
        w.loadUrl("file:///android_asset/ui/joyboy.html")
        d.show()
    }
}
