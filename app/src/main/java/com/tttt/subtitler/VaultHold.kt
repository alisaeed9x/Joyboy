package com.tttt.subtitler

import android.app.Activity
import android.app.KeyguardManager
import android.content.Context
import android.content.DialogInterface
import android.hardware.biometrics.BiometricManager
import android.hardware.biometrics.BiometricPrompt
import android.os.Build
import android.os.CancellationSignal
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration

/** (v2107) 🔐 دوسة مطوّلة 5 ثواني على «المتصفح» في الشريط السفلي ← اهتزاز ← تأكيد الهوية ← استرجاع آخر جلسة قبل الأحمر.
 *  (بدل 5 دوسات سريعة على الميديا اللي اتشالت). لو الميزة مقفولة أو مفيش نسخة محفوظة: مفيش أي رد فعل. */
object VaultHold {
    private const val HOLD_MS = 5000L
    private var run: Runnable? = null
    private var fired = false
    private var dx = 0f
    private var dy = 0f
    private var moved = false
    private val tapTimes = LongArray(5); private var tapN = 0   // (v2113) ٥ دوسات في أقل من ٣ ثواني (من أول دوسة لآخر دوسة) ← شاشة النمباد

    /** بتتنادى من dispatchTouchEvent بتاع خلية المتصفح — مابتستهلكش اللمسة */
    fun watch(v: View, ev: MotionEvent, act: Activity) {
        when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                cancel(v); fired = false; moved = false; dx = ev.rawX; dy = ev.rawY
                val avail = try { PanicVault.available(act.applicationContext) } catch (_: Throwable) { false }
                if (!avail) return
                val r = Runnable { run = null; fired = true; fire(v, act) }
                run = r; v.postDelayed(r, HOLD_MS)
            }
            MotionEvent.ACTION_MOVE -> {
                val slop = ViewConfiguration.get(act).scaledTouchSlop * 2
                if (Math.abs(ev.rawX - dx) > slop || Math.abs(ev.rawY - dy) > slop) { moved = true; tapN = 0 }
                if (run != null && moved) cancel(v)
            }
            MotionEvent.ACTION_UP -> {
                val wasHold = fired
                cancel(v)
                if (!wasHold && !moved) {
                    val now = android.os.SystemClock.uptimeMillis()
                    // (v2113) نخزّن آخر 5 دوسات؛ لو الفرق بين أولهم وآخرهم أقل من 3 ثواني يفتح النمباد (من غير شرط إن فيه نسخة محفوظة، عشان يبان إن الدوسات اتحسبت)
                    if (tapN > 0 && now - tapTimes[(tapN - 1) % 5] > 3000L) tapN = 0
                    tapTimes[tapN % 5] = now; tapN++
                    if (tapN >= 5) {
                        val first = tapTimes[tapN % 5]   // أقدم واحدة من الخمسة (الحلقة اتلفّت)
                        if (now - first <= 3000L) { tapN = 0; openPin(v, act) }
                    }
                }
            }
            MotionEvent.ACTION_CANCEL -> { cancel(v); fired = false }
        }
    }

    /** بعد ما الاسترجاع يبدأ، رفع الإصبع ما يفتحش المتصفح */
    fun swallowUp(ev: MotionEvent): Boolean {
        if (fired && ev.actionMasked == MotionEvent.ACTION_UP) { fired = false; return true }
        return false
    }

    private fun cancel(v: View) { run?.let { try { v.removeCallbacks(it) } catch (_: Throwable) {} }; run = null }

    /** (v2113 — طلب علي) نمباد الرقم السري: الرقم الصح = نفس استرجاع الدوسة المطوّلة من غير بصمة */
    private fun openPin(v: View, act: Activity) {
        try { Haptic.tap(v, true) } catch (_: Throwable) {}
        val rect = try { val l = IntArray(2); v.getLocationOnScreen(l); val p = 12; android.graphics.Rect(l[0] - p, l[1] - p, l[0] + v.width + p, l[1] + v.height + p) } catch (_: Throwable) { null }   // (v2133) دوسة تانية على زرار المتصفح مابتقفلش النمباد
        VaultPin.open(act, rect) {
            val avail = try { PanicVault.available(act.applicationContext) } catch (_: Throwable) { false }
            // (v2119 — طلب علي) الرقم الصح بيفتح الفولدر الآمن؛ ولو فيه جلسة محفوظة للأحمر بيسأل (فولدر آمن / استرجاع)
            SafeFolderUi.afterPin(act, avail) { try { PanicVault.restoreAndRestart(act) } catch (e: Throwable) { LogStore.err("vault:pin", e) } }
        }
    }

    private fun fire(v: View, act: Activity) {
        try { Haptic.tap(v, true) } catch (_: Throwable) {}
        gate(act) { try { PanicVault.restoreAndRestart(act) } catch (e: Throwable) { LogStore.err("vault:hold", e) } }
    }

    /** تأكيد الهوية (بصمة أو قفل الشاشة). لو الجهاز من غير قفل أو أقدم من أندرويد 9: بيكمّل زي الأول */
    @Suppress("DEPRECATION")
    private fun gate(act: Activity, ok: () -> Unit) {
        try {
            val km = act.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
            if (Build.VERSION.SDK_INT < 28 || km == null || !km.isDeviceSecure) { ok(); return }
            val b = BiometricPrompt.Builder(act).setTitle("تأكيد الهوية")
            if (Build.VERSION.SDK_INT >= 30) b.setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_WEAK or BiometricManager.Authenticators.DEVICE_CREDENTIAL)
            else if (Build.VERSION.SDK_INT >= 29) b.setDeviceCredentialAllowed(true)
            else b.setNegativeButton("إلغاء", act.mainExecutor, DialogInterface.OnClickListener { _, _ -> })
            b.build().authenticate(CancellationSignal(), act.mainExecutor, object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult?) { ok() }
            })
        } catch (e: Throwable) { LogStore.err("vault:gate", e) }
    }
}
