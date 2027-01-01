package com.jhaiian.clint.browser.delegates

import android.widget.Toast
import androidx.lifecycle.lifecycleScope
import com.jhaiian.clint.browser.MainActivity
import com.jhaiian.clint.quiver.JoyShield
import com.jhaiian.clint.quiver.engine.QuiverGuardWebIntegration
import kotlinx.coroutines.launch

@Volatile private var joyShieldBusy = false
private var joyToast: Toast? = null

private fun MainActivity.joySay(msg: String) = runOnUiThread {
    joyToast?.cancel()
    joyToast = Toast.makeText(this, msg, Toast.LENGTH_SHORT).also { it.show() }
}

/** (v1945) أول مرة: يجهّز مانع الإعلانات بالقوايم القوية لوحده */
internal fun MainActivity.startJoyShieldIfNeeded() {
    if (joyShieldBusy || JoyShield.isSetUp(this)) return
    runJoyShield()
}

internal fun MainActivity.runJoyShield() {
    if (joyShieldBusy) { joySay("🛡 لسه بجهّز الحماية…"); return }
    joyShieldBusy = true
    joySay("🛡 بجهّز مانع الإعلانات (بينزّل القوايم)…")
    lifecycleScope.launch {
        val ok = try { JoyShield.setup(this@runJoyShield) { joySay(it) } } catch (_: Throwable) { false }
        joyShieldBusy = false
        joySay(if (ok) "🛡 مانع الإعلانات شغّال وجاهز" else "⚠ مانع الإعلانات ما اتجهّزش — اتأكد من النت وجرّب تاني")
    }
}

internal fun MainActivity.toggleAdblock() {
    if (!JoyShield.isSetUp(this)) { runJoyShield(); return }
    val on = !JoyShield.adblockOn(this)
    prefs.edit().putBoolean(QuiverGuardWebIntegration.PREF_ENABLED, on).apply()
    joySay(if (on) "🛡 مانع الإعلانات: شغّال" else "🛡 مانع الإعلانات: مقفول")
}

internal fun MainActivity.togglePopupShield() {
    val on = !JoyShield.popupOn(this)
    prefs.edit().putBoolean(JoyShield.PREF_POPUP, on).apply()
    joySay(if (on) "🚫 مانع النوافذ المنبثقة: شغّال" else "🚫 مانع النوافذ المنبثقة: مقفول")
}
