package com.tttt.subtitler

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.IBinder

/**
 * (v2413 — طلب علي #8) الاتصال بالموبايل يعيش أطول من الشاشة.
 *
 * المشكلة: TvLink (سيرفر الريموت + النبضة) كان شغّال جوه بروسس التطبيق. التلفزيون لما المستخدم
 * يفتح تطبيق تاني أو الشاشة تقف، أندرويد حر فيقتل البروسس → الموبايل يشوف «فصل» ويفضل يعيد
 * المحاولة من غير سبب حقيقي.
 *
 * الحل: خدمة أمامية بنوع connectedDevice (النوع الصح لاتصال بجهاز تاني، مش dataSync ومش
 * mediaPlayback) — بتفضل شغّالة والاتصال موجود، وبتقف لوحدها أول ما TvLink يبقى مش شغّال.
 * إشعارها بأقل أهمية ممكنة (IMPORTANCE_MIN) من غير صوت ولا بادج، عشان ما تزعجش المشاهدة.
 */
class TvLinkFg : Service() {
    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        try {
            if (!TvLink.running) { stopSelf(); return START_NOT_STICKY }   // مفيش لينك = مفيش خدمة
            startForeground(NID, build())
        } catch (e: Throwable) {
            // أندرويد 12+: تشغيل خدمة أمامية من الخلفية ممنوع — بنسكت ونكمل عادي، الاتصال نفسه ما بيتأثرش
            LogStore.err("TvLinkFg:start", e)
        }
        return START_STICKY
    }

    private fun build(): Notification {
        val b = if (Build.VERSION.SDK_INT >= 26) Notification.Builder(this, CH)
        else @Suppress("DEPRECATION") Notification.Builder(this)
        return b.setContentTitle("Joyboy")
            .setContentText("الاتصال بالموبايل شغّال")
            .setSmallIcon(android.R.drawable.stat_sys_data_bluetooth)
            .setOngoing(true)
            .setShowWhen(false)
            .build()
    }

    companion object {
        private const val CH = "tvlink_conn"
        private const val NID = 7421

        /** بتشتغل مرة واحدة بس (startService على خدمة شغّالة = onStartCommand تاني، مش نسخة جديدة) */
        fun start(c: Context) {
            try {
                val nm = c.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                if (Build.VERSION.SDK_INT >= 26 && nm.getNotificationChannel(CH) == null) {
                    nm.createNotificationChannel(NotificationChannel(CH, "اتصال الموبايل", NotificationManager.IMPORTANCE_MIN).apply { setShowBadge(false) })
                }
                if (Build.VERSION.SDK_INT >= 26) c.startForegroundService(Intent(c, TvLinkFg::class.java))
                else c.startService(Intent(c, TvLinkFg::class.java))
            } catch (e: Throwable) { LogStore.err("TvLinkFg:startSvc", e) }
        }

        fun stop(c: Context) {
            try { c.stopService(Intent(c, TvLinkFg::class.java)) } catch (_: Throwable) {}
        }
    }
}
