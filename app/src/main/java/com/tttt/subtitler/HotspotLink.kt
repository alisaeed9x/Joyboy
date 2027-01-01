package com.tttt.subtitler

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.wifi.WifiConfiguration
import android.net.wifi.WifiManager
import android.net.wifi.WifiNetworkSuggestion
import android.os.Build
import android.provider.Settings
import android.widget.EditText
import android.widget.LinearLayout
import org.json.JSONObject

/**
 * (v2346) التلفزيون يلقط هوت سبوت الموبايل لوحده لما مفيش واي فاي:
 * أندرويد مبيسمحش للتطبيق يشغّل الهوت سبوت ولا يقرا اسمه — فالمستخدم بيكتبه مرة، ويتبعت للتلفزيون (/wifisave)
 * ويتحفظ هناك كشبكة، وبعدها أندرويد التلفزيون بيتصل بيها لوحده.
 */
object HotspotLink {
    private const val K_SSID = "hs_ssid"
    private const val K_PASS = "hs_pass"
    private const val K_DONE = "hs_done"   // التلفزيون: آخر بيانات اتحفظت
    private const val K_NET = "hs_net"     // التلفزيون: رقم الشبكة المحفوظة (أندرويد 9 وأقدم)
    private const val K_FORCE = "hs_force" // (v2349) الموبايل: المستخدم حفظ بإيده ← التلفزيون يعيد الإضافة

    fun ssid(): String = Cfg.str(K_SSID, "")

    /** الموبايل: اسم وباسورد الهوت سبوت */
    fun ask(a: Activity, onSaved: () -> Unit) {
        val name = EditText(a).apply { hint = "اسم الهوت سبوت"; setSingleLine(); setText(Cfg.str(K_SSID, "")) }
        val pass = EditText(a).apply { hint = "الباسورد (٨ حروف على الأقل)"; setSingleLine(); setText(Cfg.str(K_PASS, "")) }
        val box = LinearLayout(a).apply { orientation = LinearLayout.VERTICAL; addView(name); addView(pass) }
        GAlert(a).setTitle("📶 بيانات الهوت سبوت")
            .setMessage("اكتبهم زي ما هم في إعدادات الهوت سبوت بالظبط. بيتبعتوا للتلفزيون مرة وهو متصل، وبعدها يلقط الهوت سبوت لوحده.")
            .setView(box)
            .setPositiveButton("حفظ") { _, _ ->
                val s = name.text.toString().trim(); val p = pass.text.toString()
                if (s.isEmpty() || (p.isNotEmpty() && p.length < 8)) Notice.show(a, "⚠ الاسم فاضي أو الباسورد أقل من ٨", 3000L)
                else {
                    Cfg.put(K_SSID, s); Cfg.put(K_PASS, p); Cfg.put(K_FORCE, "1")
                    if (RemoteClient.state == RemoteClient.St.CONNECTED) Thread { push() }.apply { isDaemon = true }.start()
                    onSaved()
                }
            }
            .setNegativeButton("إلغاء", null).show()
    }

    /** الموبايل → التلفزيون (blocking — من خيط خلفي) */
    fun push() {
        try {
            val s = Cfg.str(K_SSID, "")
            if (s.isEmpty() || RemoteClient.state != RemoteClient.St.CONNECTED) return
            val (c, _) = RemoteClient.postJson("/wifisave", JSONObject().put("ssid", s).put("pass", Cfg.str(K_PASS, "")).put("force", Cfg.str(K_FORCE, "") == "1"))
            if (c == 200) Cfg.put(K_FORCE, "")
            LogStore.add(if (c == 200) "📶 بيانات الهوت سبوت وصلت التلفزيون" else "📶 بيانات الهوت سبوت ما اتحفظتش على التلفزيون ($c)")
        } catch (e: Throwable) { LogStore.err("HotspotLink:push", e) }
    }

    fun openTether(a: Activity) {
        val tries = listOf(Intent().setClassName("com.android.settings", "com.android.settings.TetherSettings"),
            Intent("android.settings.TETHER_SETTINGS"), Intent(Settings.ACTION_WIRELESS_SETTINGS), Intent(Settings.ACTION_SETTINGS))
        for (i in tries) { try { a.startActivity(i); return } catch (_: Throwable) {} }
    }

    // ───────── التلفزيون ─────────
    /** حفظ الشبكة على التلفزيون. true = اتحفظت (أو أندرويد هيسأل مرة على الشاشة) */
    @Suppress("DEPRECATION")
    fun save(ctx: Context, top: Activity?, ssid: String, pass: String, force: Boolean = false): Boolean {
        if (ssid.isBlank()) return false
        val app = ctx.applicationContext
        val sig = ssid + "\n" + pass
        Cfg.put(K_SSID, ssid); Cfg.put(K_PASS, pass)
        if (!force && Cfg.str(K_DONE, "") == sig) return true
        return try {
            val w = app.getSystemService(Context.WIFI_SERVICE) as WifiManager
            if (Build.VERSION.SDK_INT < 29) {
                val c = WifiConfiguration().apply {
                    SSID = "\"" + ssid + "\""
                    if (pass.isEmpty()) allowedKeyManagement.set(WifiConfiguration.KeyMgmt.NONE) else preSharedKey = "\"" + pass + "\""
                }
                val id = w.addNetwork(c)
                if (id == -1) false else {
                    w.enableNetwork(id, false); w.saveConfiguration()   // false = ما نقفلش شبكة البيت
                    Cfg.put(K_NET, id.toString()); Cfg.put(K_DONE, sig); true
                }
            } else {
                val b = WifiNetworkSuggestion.Builder().setSsid(ssid)
                if (pass.isNotEmpty()) b.setWpa2Passphrase(pass)
                val list = arrayListOf(b.build())
                // (v2349) تلفزيونات كتير مفيهاش شاشة «إضافة شبكة»، أو البرنامج في الخلفية: ساعتها اقتراح شبكة بدل ما نقول «اتحفظت» وخلاص
                val suggest = {
                    val r = w.addNetworkSuggestions(list)
                    val ok = r == WifiManager.STATUS_NETWORK_SUGGESTIONS_SUCCESS || r == WifiManager.STATUS_NETWORK_SUGGESTIONS_ERROR_ADD_DUPLICATE
                    if (ok) Cfg.put(K_DONE, sig)
                    LogStore.add("📶 اقتراح شبكة الهوت سبوت: " + r)
                    ok
                }
                if (Build.VERSION.SDK_INT >= 30 && top != null) {
                    top.runOnUiThread {
                        try {
                            top.startActivity(Intent(Settings.ACTION_WIFI_ADD_NETWORKS).putParcelableArrayListExtra(Settings.EXTRA_WIFI_NETWORK_LIST, list))
                            Cfg.put(K_DONE, sig)
                        } catch (e: Throwable) {
                            LogStore.err("HotspotLink:add", e)
                            try { suggest() } catch (x: Throwable) { LogStore.err("HotspotLink:suggest", x) }
                        }
                    }
                    true
                } else suggest()
            }
        } catch (e: Throwable) { LogStore.err("HotspotLink:save", e); false }
    }

    @Volatile private var watching = false

    /** التلفزيون: لو مفيش شبكة خالص، ندوّر كل ٢٠ث عشان يلقط الهوت سبوت بسرعة */
    @Suppress("DEPRECATION")
    fun watch(ctx: Context) {
        if (watching) return
        watching = true
        val app = ctx.applicationContext
        Thread {
            while (true) {
                try { Thread.sleep(20_000L) } catch (_: InterruptedException) { break }
                try {
                    if (Cfg.str(K_SSID, "").isEmpty()) continue
                    val cm = app.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
                    val caps = cm.getNetworkCapabilities(cm.activeNetwork)
                    if (caps != null && (caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) || caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET))) continue
                    val w = app.getSystemService(Context.WIFI_SERVICE) as WifiManager
                    if (!w.isWifiEnabled) continue   // المستخدم قافل الواي فاي بإيده
                    w.startScan()
                    if (Build.VERSION.SDK_INT < 29) {
                        val id = Cfg.str(K_NET, "").toIntOrNull()
                        if (id != null) w.enableNetwork(id, false)
                        w.reconnect()
                    }
                } catch (e: Throwable) { LogStore.err("HotspotLink:watch", e) }
            }
            watching = false
        }.apply { isDaemon = true; start() }
    }
}
