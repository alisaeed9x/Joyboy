package com.tttt.subtitler

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.security.SecureRandom

/** (v2386 — طلب علي) «أغاني الموبايل» في موسيقى التلفزيون: التلفزيون يطلب، والموبايل ينشر ملفاته ويبعت القايمة */
object PhoneLib {
    @Volatile private var busy = false

    fun send(c: Context) {
        if (busy) return
        busy = true
        val app = c.applicationContext
        Thread {
            try {
                if (!MusicScan.hasPermission(app)) { LogStore.add("📱 أغاني للتلفزيون: مفيش إذن قراية الأغاني"); return@Thread }
                val all = MusicScan.cache ?: MusicScan.scan(app)
                if (Cfg.str("cast_secret", "").isEmpty())
                    Cfg.put("cast_secret", ByteArray(16).also { SecureRandom().nextBytes(it) }.joinToString("") { "%02x".format(it) })
                val arr = JSONArray()
                for (t in all.sortedBy { it.title.lowercase() }) {
                    if (arr.length() >= 1500) break
                    val url = CastServer.publishMore(app, t.uri) ?: continue
                    arr.put(JSONObject().put("url", url).put("title", t.title).put("artist", t.artist).put("dur", t.durMs).put("folder", t.folderName))
                }
                if (arr.length() == 0) return@Thread
                CastFg.start(app)   // عشان الملفات تفضل متاحة والشاشة مقفولة
                val (code, _) = RemoteClient.postJson("/music", JSONObject().put("a", "lib").put("items", arr))
                LogStore.add("📱 اتبعت للتلفزيون " + arr.length() + " أغنية (" + code + ")")
            } catch (e: Throwable) { LogStore.err("PhoneLib", e) } finally { busy = false }
        }.apply { isDaemon = true }.start()
    }
}
