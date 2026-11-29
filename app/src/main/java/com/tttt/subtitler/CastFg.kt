package com.tttt.subtitler

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder

/**
 * (v1459) خدمة أمامية بسيطة وقت بث فيديو الموبايل للتلفزيون (CastServer): بتخلّي العملية بأولوية أعلى فالنظام مايجمّدش السيرفر
 * أو يقتله والتطبيق في الخلفية. الإشعار على الموبايل بس، هادي (IMPORTANCE_LOW)، وبيتشال أول ما البث يخلص.
 */
class CastFg : Service() {
    override fun onBind(i: Intent?): IBinder? = null
    override fun onStartCommand(i: Intent?, flags: Int, startId: Int): Int {
        if (i?.action == "stop") { try { stopForeground(STOP_FOREGROUND_REMOVE) } catch (_: Throwable) {}; stopSelf(); return START_NOT_STICKY }
        try {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            nm.createNotificationChannel(NotificationChannel("cast_fg", "بث للتلفزيون", NotificationManager.IMPORTANCE_LOW))
            val open = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP), PendingIntent.FLAG_IMMUTABLE)
            val n = Notification.Builder(this, "cast_fg").setSmallIcon(R.drawable.ic_stat_sub).setContentTitle(Icons.plain("📺 بيبث الفيديو للتلفزيون")).setContentText("سيب التطبيق شغّال لحد ما الفيديو يخلص")
                .setContentIntent(open).setOngoing(true).setOnlyAlertOnce(true).build()
            if (Build.VERSION.SDK_INT >= 29) startForeground(NID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK) else startForeground(NID, n)
        } catch (e: Throwable) { LogStore.err("CastFg:start", e); stopSelf(); return START_NOT_STICKY }
        return START_NOT_STICKY
    }
    companion object {
        private const val NID = 7310
        fun start(c: Context) { try { c.startForegroundService(Intent(c, CastFg::class.java)) } catch (e: Throwable) { LogStore.err("CastFg:startSvc", e) } }
        fun stop(c: Context) { try { c.stopService(Intent(c, CastFg::class.java)) } catch (_: Throwable) {} }
    }
}
