package com.tttt.subtitler

import android.app.Activity
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Handler
import android.os.Looper

/**
 * (v2009) الملفات الكبيرة ([BigAssets]) والمكتبات ([NativeLibs]) بتتنزّل أول تشغيل بدل ما تبقى جوه الـAPK.
 *
 * (v2012 — بطلب علي) مفيش شاشة بتقف في الوش: التنزيل بيجري في الخلفية لوحده، ولما يخلص كله
 * بيوصل إشعار واحد بس. كان فيه دايلوج مش بيتقفل بلمسة برّه (كان بيقفل التطبيق لحد ما ينزّل ١٣ ميجا).
 */
object FirstRun {
    private const val CH = "first_run"
    private const val N_ID = 32712
    private const val MAX_CHECKS = 100          // كلب أمان: ١٠٠ فحص × ٣ ثواني ≈ ٥ دقايق
    private val h = Handler(Looper.getMainLooper())

    @Volatile private var started = false
    @Volatile private var finished = false

    /** بيتنده من Main.onCreate — مابيفتحش أي حاجة، بيبدأ التنزيل في الخلفية لو فيه ناقص */
    fun maybeShow(a: Activity) {
        if (a.isFinishing || a.isDestroyed) return
        // (v2020 — عطل علي: بعد مسح الداتا مفيش أي حاجة بتقول إن فيه تنزيل شغّال) الإشعار هو السطح الوحيد،
        // ولازم إذن الإشعارات (أندرويد 13+). بنطلبه مرة واحدة، مش بنستنى رد، ومابنمنعش أي حاجة.
        try {
            if (Build.VERSION.SDK_INT >= 33 && a.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
                a.requestPermissions(arrayOf(android.Manifest.permission.POST_NOTIFICATIONS), 32812)
            }
        } catch (_: Throwable) {}
        start(a.applicationContext)
    }

    /** ينزّل الناقص في الخلفية. آمن يتنده كذا مرة — بيشتغل مرة واحدة. */
    fun start(c: Context) {
        val app = c.applicationContext
        val missA = try { BigAssets.missing(app) } catch (_: Throwable) { return }
        val missL = try { NativeLibs.ALL.filter { !NativeLibs.present(app, it) } } catch (_: Throwable) { emptyList() }
        if (missA.isEmpty() && missL.isEmpty()) { finished = true; return }
        if (started) return
        started = true
        LogStore.add("FirstRun: تنزيل في الخلفية — " + missA.size + " ملف كبير + " + missL.size + " مكتبة")
        for (l in missL) try { NativeLibs.download(app, l) } catch (e: Throwable) { LogStore.err("FirstRun:lib", e) }
        try { BigAssets.downloadMissing(app, {}, {}) } catch (e: Throwable) { LogStore.err("FirstRun:assets", e) }
        watch(app, 0)
    }

    /** الملفات بتنزّل على خيوط مختلفة، فبنسأل كل شوية بدل ما نعتمد على كولباك واحد */
    private fun watch(app: Context, n: Int) {
        h.postDelayed({
            if (finished) return@postDelayed
            if (allReady(app)) { finished = true; notifyDone(app); return@postDelayed }
            if (n >= MAX_CHECKS) { LogStore.add("FirstRun: التنزيل لسه ماخلصش بعد ٥ دقايق — هيكمّل لما تفتح تاني"); started = false; return@postDelayed }
            watch(app, n + 1)
        }, 3000L)
    }

    private fun allReady(c: Context): Boolean {
        val a = try { BigAssets.missing(c).isEmpty() } catch (_: Throwable) { true }
        val l = try { NativeLibs.ALL.all { NativeLibs.present(c, it) } } catch (_: Throwable) { true }
        return a && l
    }

    private fun notifyDone(c: Context) {
        LogStore.add("FirstRun: كل الملفات جاهزة")
        try {
            val nm = c.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            if (Build.VERSION.SDK_INT >= 26) nm.createNotificationChannel(NotificationChannel(CH, "تجهيز أول تشغيل", NotificationManager.IMPORTANCE_DEFAULT))
            val i = Intent(c, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            val pi = PendingIntent.getActivity(c, N_ID, i, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
            val nb = if (Build.VERSION.SDK_INT >= 26) Notification.Builder(c, CH) else @Suppress("DEPRECATION") Notification.Builder(c)
            nb.setSmallIcon(android.R.drawable.stat_sys_download_done)
                .setContentTitle("✅ كل حاجة جاهزة")
                .setContentText("التنزيل اللي في الخلفية خلص — مانع الإعلانات وأكواد الريموت شغالين.")
                .setContentIntent(pi).setAutoCancel(true)
            nm.notify(N_ID, nb.build())
        } catch (e: Throwable) { LogStore.err("FirstRun:notify", e) }
    }
}
