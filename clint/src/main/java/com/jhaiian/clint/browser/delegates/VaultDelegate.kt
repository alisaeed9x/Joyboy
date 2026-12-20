package com.jhaiian.clint.browser.delegates

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.fragment.app.FragmentActivity
import com.jhaiian.clint.app.JoyHost
import com.jhaiian.clint.backup.AuthGateResult
import com.jhaiian.clint.backup.BackupAuthGate
import com.jhaiian.clint.browser.MainActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/** (v2105) 🔐 5 دوسات سريعة على زرار الميديا (لو الميزة شغّالة وفيه نسخة محفوظة) ← أيقونة بصمة ← تأكيد الهوية ← استرجاع آخر جلسة قبل الأحمر */
private object VaultTapState { var n = 0; var last = 0L; var view: View? = null }

/** بيرجّع true لو الدوسة دي اتستهلكت (مفيش فتح لشاشة الميديا). أول دوسة بتفتح عادي، والباقي بيتعدّ بس */
internal fun MainActivity.vaultTap(): Boolean {
    val avail = try { JoyHost.vaultAvailable?.invoke() == true } catch (_: Throwable) { false }
    if (!avail) { VaultTapState.n = 0; return false }
    val now = android.os.SystemClock.uptimeMillis()
    VaultTapState.n = if (now - VaultTapState.last <= 1500L) VaultTapState.n + 1 else 1
    VaultTapState.last = now
    if (VaultTapState.n >= 5) { VaultTapState.n = 0; showVaultFingerprint(); return true }
    return VaultTapState.n >= 2
}

private fun MainActivity.showVaultFingerprint() {
    val root: ViewGroup = (try { findViewById<ViewGroup>(android.R.id.content) } catch (_: Throwable) { null }) ?: return
    VaultTapState.view?.let { try { (it.parent as? ViewGroup)?.removeView(it) } catch (_: Throwable) {} }
    val d = resources.displayMetrics.density
    val v = FingerprintView(this)
    val lp = FrameLayout.LayoutParams((60 * d).toInt(), (60 * d).toInt(), Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL)
    lp.bottomMargin = (150 * d).toInt()
    v.elevation = 12 * d
    v.setOnClickListener {
        try { root.removeView(v) } catch (_: Throwable) {}
        VaultTapState.view = null
        val fa = this as? FragmentActivity
        if (fa == null) { JoyHost.vaultRestore?.invoke(this); return@setOnClickListener }
        CoroutineScope(Dispatchers.Main).launch {
            val r = BackupAuthGate.authenticate(fa, "تأكيد الهوية", "")
            if (r is AuthGateResult.Success || r is AuthGateResult.NotAvailable) JoyHost.vaultRestore?.invoke(fa)
        }
    }
    root.addView(v, lp)
    VaultTapState.view = v
    v.postDelayed({ try { root.removeView(v) } catch (_: Throwable) {}; if (VaultTapState.view === v) VaultTapState.view = null }, 15000L)
}

private class FingerprintView(ctx: android.content.Context) : View(ctx) {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND; color = 0xFFFFFFFF.toInt() }
    init { background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(0xE61C1C1E.toInt()); setStroke(2, 0x55FFFFFF) } }
    override fun onDraw(c: Canvas) {
        val w = width.toFloat()
        p.strokeWidth = w * 0.045f
        val cx = w / 2f; val cy = height / 2f
        for (i in 1..4) { val r = w * (0.07f + i * 0.07f); c.drawArc(cx - r, cy - r, cx + r, cy + r, 195f, 150f + i * 12f, false, p) }
        c.drawLine(cx, cy - w * 0.06f, cx, cy + w * 0.14f, p)
    }
}
