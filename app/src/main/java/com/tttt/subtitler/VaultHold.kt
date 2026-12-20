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
    private var taps = 0; private var lastTap = 0L; private var moved = false   // (v2109) ٥ دوسات سريعة ورا بعض (كل واحدة خلال ثانية من اللي قبلها)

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
                if (Math.abs(ev.rawX - dx) > slop || Math.abs(ev.rawY - dy) > slop) { moved = true; taps = 0 }
                if (run != null && moved) cancel(v)
            }
            MotionEvent.ACTION_UP -> {
                val wasHold = fired
                cancel(v)
                if (!wasHold && !moved) {
                    val now = android.os.SystemClock.uptimeMillis()
                    taps = if (now - lastTap <= 1000L) taps + 1 else 1; lastTap = now
                    if (taps >= 5) {
                        taps = 0
                        val avail = try { PanicVault.available(act.applicationContext) } catch (_: Throwable) { false }
                        if (avail) fire(v, act)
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
