package com.tttt.subtitler

import android.annotation.SuppressLint
import android.app.Activity
import android.app.DownloadManager
import android.app.Dialog
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.net.Uri
import android.os.Bundle
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.os.Message
import android.print.PrintAttributes
import android.print.PrintManager
import android.text.Editable
import android.text.TextUtils
import android.text.TextWatcher
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.webkit.CookieManager
import android.webkit.URLUtil
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebChromeClient.CustomViewCallback
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebStorage
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Button
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.PopupWindow
import android.widget.ScrollView
import android.widget.TextView
import org.json.JSONArray
import org.json.JSONObject
import org.json.JSONTokener

/** تخزين المتصفح: السجل · المفضلة · التبويبات المحفوظة (ملفات JSON صغيرة في filesDir) */
object BrowserStore {
    class Entry(val url: String, var title: String, var time: Long)
    private var hist: ArrayList<Entry>? = null
    private var marks: ArrayList<Entry>? = null

    private fun load(c: Context, n: String): ArrayList<Entry> {
        val out = ArrayList<Entry>()
        try {
            val a = JSONArray(java.io.File(c.filesDir, n).readText())
            for (i in 0 until a.length()) { val o = a.getJSONObject(i); out.add(Entry(o.getString("u"), o.optString("t"), o.optLong("d"))) }
        } catch (_: Exception) {}
        return out
    }
    private fun save(c: Context, n: String, l: List<Entry>) {
        try {
            val a = JSONArray()
            for (e in l) a.put(JSONObject().put("u", e.url).put("t", e.title).put("d", e.time))
            java.io.File(c.filesDir, n).writeText(a.toString())
        } catch (e: Exception) { LogStore.err("BrowserStore", e) }
    }
    private fun skip(u: String) = u.isBlank() || u.startsWith("about:") || u.startsWith("data:") || u.startsWith("javascript:")

    fun history(c: Context): ArrayList<Entry> = hist ?: load(c, "br_history.json").also { hist = it }
    private fun addTo(c: Context, h: ArrayList<Entry>, file: String, url: String, title: String) {
        if (h.isNotEmpty() && h[0].url == url) { h[0].time = System.currentTimeMillis(); if (title.isNotBlank()) h[0].title = title }
        else { h.add(0, Entry(url, title, System.currentTimeMillis())); while (h.size > 1000) h.removeAt(h.size - 1) }
        save(c, file, h)
    }
    fun addHistory(c: Context, url: String, title: String) {
        if (skip(url)) return
        addTo(c, history(c), "br_history.json", url, title)
        try { HistBackup.tick(c) } catch (_: Throwable) {}   // (v2059) سجل المتصفح بيتحفظ في النسخة الاحتياطية
    }
    fun setTitle(c: Context, url: String, title: String) {
        if (skip(url) || title.isBlank()) return
        val e = history(c).firstOrNull { it.url == url }
        if (e != null) { if (e.title != title) { e.title = title; save(c, "br_history.json", history(c)) }; return }
        val pe = privacy(c).firstOrNull { it.url == url } ?: return
        if (pe.title != title) { pe.title = title; save(c, "br_privacy.json", privacy(c)) }
    }

    // (v358) سجل الخصوصية: اللينكات اللي اتصنّفت «للكبار» (محليًا أو بالذكاء الصناعي). بيتعرض بعد القفل بس.
    private var priv: ArrayList<Entry>? = null
    fun privacy(c: Context): ArrayList<Entry> = priv ?: load(c, "br_privacy.json").also { priv = it }
    fun removePrivacy(c: Context, e: Entry) { privacy(c).remove(e); save(c, "br_privacy.json", privacy(c)) }
    fun clearPrivacy(c: Context) { privacy(c).clear(); save(c, "br_privacy.json", privacy(c)) }
    private fun addPrivacy(c: Context, url: String, title: String) { addTo(c, privacy(c), "br_privacy.json", url, title) }
    /** نقل زيارة اتسجّلت عادي لسجل الخصوصية (بعد ما الذكاء الصناعي صنّفها) */
    fun moveToPrivacy(c: Context, url: String) {
        val h = history(c); val e = h.firstOrNull { it.url == url } ?: return
        h.remove(e); save(c, "br_history.json", h)
        addPrivacy(c, e.url, e.title)
    }
    /** كل زيارة صفحة بتعدّي من هنا: للكبار ← سجل الخصوصية، غير كده ← السجل العادي + تصنيف بالذكاء الصناعي في الخلفية */
    fun recordVisit(c: Context, url: String, title: String) {
        if (skip(url)) return
        if (!PrivacyFilter.on()) { addHistory(c, url, title); return }
        if (PrivacyFilter.localAdult(url, title)) { addPrivacy(c, url, title); return }
        addHistory(c, url, title)
        PrivacyFilter.aiCheck(url, title) { moveToPrivacy(c, url) }
    }
    fun removeHistory(c: Context, e: Entry) { history(c).remove(e); save(c, "br_history.json", history(c)) }
    /** (v412) اللي اتمسح من السجل (العادي أو الخصوصية) بسبب حجب موقع — بيتحفظ عشان زرار ↩ تراجع يرجّعه */
    class Purged(val priv: Boolean, val e: Entry)
    /** بيمسح من السجل وسجل الخصوصية كل لينك الدومين بتاعه فيه كلمة [key] */
    fun purgeByKey(c: Context, key: String): List<Purged> {
        val out = ArrayList<Purged>()
        val h = history(c); val hi = h.filter { SiteBlock.purgeMatch(key, it.url) }
        if (hi.isNotEmpty()) { h.removeAll(hi.toSet()); hi.forEach { out.add(Purged(false, it)) }; save(c, "br_history.json", h) }
        val p = privacy(c); val pi = p.filter { SiteBlock.purgeMatch(key, it.url) }
        if (pi.isNotEmpty()) { p.removeAll(pi.toSet()); pi.forEach { out.add(Purged(true, it)) }; save(c, "br_privacy.json", p) }
        return out
    }
    fun restorePurged(c: Context, l: List<Purged>) {
        if (l.isEmpty()) return
        val h = history(c); val p = privacy(c)
        for (x in l) (if (x.priv) p else h).add(x.e)
        h.sortByDescending { it.time }; p.sortByDescending { it.time }
        save(c, "br_history.json", h); save(c, "br_privacy.json", p)
    }
    /** (v2072) 🚨 الطوارئ: امسح الصفحات اللي اتفتحت من وقت since بس */
    fun clearHistorySince(c: Context, since: Long) { history(c).removeAll { it.time >= since }; save(c, "br_history.json", history(c)); try { HistBackup.force(c) } catch (_: Throwable) {} }
    fun clearHistory(c: Context) { history(c).clear(); save(c, "br_history.json", history(c)); try { HistBackup.force(c) } catch (_: Throwable) {} }

    fun bookmarks(c: Context): ArrayList<Entry> = marks ?: load(c, "br_bookmarks.json").also { marks = it }
    fun isMarked(c: Context, url: String) = bookmarks(c).any { it.url == url }
    /** بيرجّع true لو اتضافت، false لو اتشالت */
    fun toggleMark(c: Context, url: String, title: String): Boolean {
        val b = bookmarks(c)
        val ex = b.firstOrNull { it.url == url }
        val added = if (ex != null) { b.remove(ex); false } else { b.add(0, Entry(url, title, System.currentTimeMillis())); true }
        save(c, "br_bookmarks.json", b); return added
    }
    fun removeMark(c: Context, e: Entry) { bookmarks(c).remove(e); save(c, "br_bookmarks.json", bookmarks(c)) }
    fun saveBookmarks(c: Context) { save(c, "br_bookmarks.json", bookmarks(c)) }   // (v1800) حفظ بعد الاستيراد

    class SavedTab(val url: String, val title: String, val desktop: Boolean, val state: String = "")
    /** (v820) حالة الـWebView (تاريخ الرجوع/التقدّم + مكان السكرول) كنص — عشان الرجوع جوه المتصفح يفضل شغّال حتى بعد ما المتصفح يتقفل ويتفتح تاني (كان بيتحفظ الرابط بس) */
    fun packState(b: android.os.Bundle?): String {
        if (b == null) return ""
        return try {
            val p = android.os.Parcel.obtain()
            try { b.writeToParcel(p, 0); val by = p.marshall(); if (by.size > 400_000) "" else android.util.Base64.encodeToString(by, android.util.Base64.NO_WRAP) } finally { p.recycle() }
        } catch (_: Throwable) { "" }
    }
    fun unpackState(s: String): android.os.Bundle? {
        if (s.isBlank()) return null
        return try {
            val by = android.util.Base64.decode(s, android.util.Base64.NO_WRAP)
            val p = android.os.Parcel.obtain()
            try { p.unmarshall(by, 0, by.size); p.setDataPosition(0); android.os.Bundle.CREATOR.createFromParcel(p) } finally { p.recycle() }
        } catch (_: Throwable) { null }
    }
    fun saveTabs(c: Context, tabs: List<SavedTab>, cur: Int) {
        try {
            val a = JSONArray()
            for (t in tabs) a.put(JSONObject().put("u", t.url).put("t", t.title).put("k", t.desktop).put("s", t.state))
            java.io.File(c.filesDir, "br_tabs.json").writeText(JSONObject().put("cur", cur).put("tabs", a).toString())
        } catch (e: Exception) { LogStore.err("BrowserStore.tabs", e) }
    }
    // ===== (v1168) جلسة المتصفح المخفي: بتتحفظ مشفّرة (Keystore) جوه التطبيق عشان تفضل حتى لو التطبيق اتقفل/اتقتل · الدخول عليها ببصمة بس =====
    private const val PRIV_FILE = "br_priv_session.bin"
    private var privSig = ""
    private fun privKey(): javax.crypto.SecretKey {
        val ks = java.security.KeyStore.getInstance("AndroidKeyStore"); ks.load(null)
        (ks.getKey("joy_priv_session", null) as? javax.crypto.SecretKey)?.let { return it }
        val g = javax.crypto.KeyGenerator.getInstance(android.security.keystore.KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        g.init(android.security.keystore.KeyGenParameterSpec.Builder("joy_priv_session", android.security.keystore.KeyProperties.PURPOSE_ENCRYPT or android.security.keystore.KeyProperties.PURPOSE_DECRYPT)
            .setBlockModes(android.security.keystore.KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(android.security.keystore.KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256).build())
        return g.generateKey()
    }
    private fun privEnc(txt: String): ByteArray {
        val ci = javax.crypto.Cipher.getInstance("AES/GCM/NoPadding"); ci.init(javax.crypto.Cipher.ENCRYPT_MODE, privKey())
        return ci.iv + ci.doFinal(txt.toByteArray(Charsets.UTF_8))
    }
    private fun privDec(b: ByteArray): String {
        val ci = javax.crypto.Cipher.getInstance("AES/GCM/NoPadding")
        ci.init(javax.crypto.Cipher.DECRYPT_MODE, privKey(), javax.crypto.spec.GCMParameterSpec(128, b, 0, 12))
        return String(ci.doFinal(b, 12, b.size - 12), Charsets.UTF_8)
    }
    fun hasPriv(c: Context): Boolean = java.io.File(c.filesDir, PRIV_FILE).let { it.exists() && it.length() > 12 }
    fun clearPriv(c: Context) { privSig = ""; try { java.io.File(c.filesDir, PRIV_FILE).delete() } catch (_: Throwable) {} }
    fun savePriv(c: Context, tabs: List<SavedTab>, cur: Int) {
        try {
            if (tabs.isEmpty()) { if (privSig != "" || hasPriv(c)) clearPriv(c); return }
            val a = JSONArray()
            for (t in tabs) a.put(JSONObject().put("u", t.url).put("t", t.title).put("k", t.desktop).put("s", t.state))
            val txt = JSONObject().put("cur", cur).put("tabs", a).toString()
            if (txt == privSig) return
            val tmp = java.io.File(c.filesDir, PRIV_FILE + ".tmp")
            tmp.writeBytes(privEnc(txt))
            if (!tmp.renameTo(java.io.File(c.filesDir, PRIV_FILE))) { java.io.File(c.filesDir, PRIV_FILE).delete(); tmp.renameTo(java.io.File(c.filesDir, PRIV_FILE)) }
            privSig = txt
        } catch (e: Throwable) { LogStore.err("BrowserStore.priv", e) }
    }
    fun loadPriv(c: Context): Pair<List<SavedTab>, Int> {
        val out = ArrayList<SavedTab>(); var cur = 0
        try {
            val o = JSONObject(privDec(java.io.File(c.filesDir, PRIV_FILE).readBytes()))
            cur = o.optInt("cur", 0); val a = o.getJSONArray("tabs")
            for (i in 0 until a.length()) { val t = a.getJSONObject(i); out.add(SavedTab(t.getString("u"), t.optString("t"), t.optBoolean("k", false), t.optString("s", ""))) }
        } catch (e: Throwable) { LogStore.err("BrowserStore.privLoad", e) }
        return out to cur
    }
    fun loadTabs(c: Context): Pair<List<SavedTab>, Int> {
        val out = ArrayList<SavedTab>(); var cur = 0
        try {
            val o = JSONObject(java.io.File(c.filesDir, "br_tabs.json").readText())
            cur = o.optInt("cur", 0); val a = o.getJSONArray("tabs")
            for (i in 0 until a.length()) { val t = a.getJSONObject(i); out.add(SavedTab(t.getString("u"), t.optString("t"), t.optBoolean("k", false), t.optString("s", ""))) }
        } catch (_: Exception) {}
        return out to cur
    }
}
