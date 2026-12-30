package com.tttt.subtitler

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager

/** (v2346 — طلب علي) زرار التلفزيون ثابت في شريط الإشعارات (موبايل بس) */
object TvNotif {
    const val ACTION = "com.tttt.subtitler.TV_NOTIF"
    private const val CH = "tvbtn"
    private const val NID = 5190
    private const val KEY = "tv_notif_on"

    fun on(): Boolean = Cfg.str(KEY, "1") != "0"
    fun label(): String = if (on()) "🔔  زرار الإشعارات: شغّال (دوس يقفله)" else "🔕  زرار الإشعارات: مقفول (دوس يشغّله)"
    fun toggle(c: Context) { Cfg.put(KEY, if (on()) "0" else "1"); show(c) }

    fun show(c: Context) {
        try {
            val app = c.applicationContext
            val pm = app.packageManager
            if (pm.hasSystemFeature(PackageManager.FEATURE_LEANBACK) || pm.hasSystemFeature("android.hardware.type.television")) return
            val nm = app.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            if (!on()) { nm.cancel(NID); return }
            nm.createNotificationChannel(NotificationChannel(CH, "زرار التلفزيون", NotificationManager.IMPORTANCE_LOW))
            val flags = PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            val open = PendingIntent.getActivity(app, 41, Intent(app, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                .putExtra("tv_notif", true), flags)
            // أندرويد 14 بيسمح بمسح الإشعار الثابت: لو اتمسح بنرجّعه
            val again = PendingIntent.getBroadcast(app, 42, Intent(app, BootReceiver::class.java).setAction(ACTION), flags)
            nm.notify(NID, Notification.Builder(app, CH).setSmallIcon(R.drawable.ic_stat_sub)
                .setContentTitle("📺 التلفزيون").setContentText("دوس للاتصال أو فتح الريموت")
                .setOngoing(true).setShowWhen(false).setContentIntent(open).setDeleteIntent(again).build())
        } catch (e: Throwable) { LogStore.err("TvNotif", e) }
    }
}
