package com.tttt.subtitler

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.util.concurrent.atomic.AtomicInteger

/**
 * (v1425) ماسورة إنستينكت: التفريغ/الترجمة عن طريق بوت @instinct_telegram_bot في تليجرام.
 * عقد الماسورة (تصميم علي ٢٨/١١): باتش صوت ٥ دقايق يتبعت كملف مع ترويسة «المسلسل: X | الحلقة: Y | باتش: N/M»،
 * البوت يرد بملف .srt للباتش (الملفات المعلّمة v2 بديل مُراجَع)، البرنامج يسحب الملف ويمسح الرسالة.
 * الجمل المقصوصة على حدود الباتش بتكمّل في ملف اللي بعده.
 * أوامر الشات (بتتبعت أول الجلسة أو لما تتغيّر): «الوضع: سريع|متوازن|دقيق» · «اللهجة: …» (أو «تفريغ بس») ·
 * وبداية حلقة جديدة بتبعت «خلصت الحلقة» الأول عشان تفضّي اللي قبلها.
 *
 * عزل كامل زي باقي المواسير: مفيش أي نداء لجيميناي/جروك/وشبر من هنا — blocks فاضية في كل المحطات
 * (محطات السرعة بتتبعت كأمر «الوضع» للبوت، مش بلوكات إضافات جوه المحرك).
 */
class InstinctPipe(
    private val ctxOf: () -> Context?,
    private val host: Host,
    private val dot: AtomicInteger,
    private val isClosed: () -> Boolean,
    private val titleNow: () -> String
) {
    /** (v1425) بلوكات السرعة بتاعت ماسورة إنستينكت: فاضية عامد — السرعة بتتبلّغ للبوت بأمر «الوضع» ومفيش إضافات محرك بتشتغل على نتايجها */
    val blocks: Map<Pipe.Speed, Set<String>> = mapOf(
        Pipe.Speed.FAST to emptySet(),
        Pipe.Speed.BALANCED to emptySet(),
        Pipe.Speed.ACCURATE to emptySet()
    )

    /** مفتاح الجلسة (مسلسل+حلقة+وضع+لهجة) اللي اتبعتت بيه الأوامر — علشان منعيدش الأوامر كل باتش */
    @Volatile private var cmdKey: String = ""

    /** آخر رسالة اتبعتت — سحب الـ.srt بيدوّر على اللي أحدث منها بس */
    @Volatile private var lastSentId: Long = 0L

    private fun modeCmd(): String = when (try { Pipe.speedOf(Cfg.bool("fastmode", false), Cfg.bool("tr_bal", false)) } catch (_: Throwable) { Pipe.Speed.BALANCED }) {
        Pipe.Speed.FAST -> "الوضع: سريع"
        Pipe.Speed.BALANCED -> "الوضع: متوازن"
        Pipe.Speed.ACCURATE -> "الوضع: دقيق"
    }

    private fun dialectCmd(): String {
        val mode = try { TrProfile.uiMode() } catch (_: Throwable) { TrProfile.MSA }
        val dl = Cfg.str("conv_dialect", "").trim()
        return when {
            mode == TrProfile.TX -> "اللهجة: تفريغ بس"
            mode == TrProfile.DIA && dl.isNotEmpty() -> "اللهجة: $dl"
            else -> "اللهجة: فصحى"
        }
    }

    /** رقم الحلقة من عنوان الملف (S01E03 / الحلقة 3 / EP3) — لو مفيش بيرجع «-» */
    private fun episodeOf(t: String): String {
        val m = Regex("(?i)(?:s\\d{1,2}[ex]|ep?\\.?\\s*|الحلقة\\s*)(\\d{1,3})").find(t) ?: return "-"
        return m.groupValues[1]
    }

    /** سلسلة أوامر الجلسة: بتتبعت مرة واحدة لكل (عنوان/حلقة/وضع/لهجة) — وأول مرة (أو بعد تغيير) بتفضّي بـ«خلصت الحلقة» */
    @Throws(IOException::class)
    private fun syncSession() {
        val t = titleNow()
        val key = t + "|" + episodeOf(t) + "|" + modeCmd() + "|" + dialectCmd()
        if (key == cmdKey) return
        if (cmdKey.isNotEmpty()) { try { TgClient.sendText("خلصت الحلقة") } catch (_: Throwable) {} }
        TgClient.sendText(modeCmd())
        TgClient.sendText(dialectCmd())
        cmdKey = key
    }

    /**
     * الباتش الواحد: بعت الصوت + استنى ملف الـ.srt + حوّله لنفس JSON بتاع المواسير (subtitles: start/end/original/translated بالثواني نسبة لبداية الباتش).
     * التفريغ (tx=true): السطور بتتحط في original. الترجمة المباشرة: في original وtranslated (الملف واحد — القيد موثّق).
     * بيرمي IOException لو تليجرام مش جاهز أو البوت ماردّش في المهلة — المحرك بيتعامل معاها زي أي فشل طلب.
     */
    @Throws(IOException::class)
    fun runBatch(idx: Int, count: Int, bytes: ByteArray, durSec: Double, tx: Boolean): Api.Result {
        host.log("🤖 باتش " + (idx + 1) + ": دخل ماسورة إنستينكت")
        // (v1428) باتش واحد في الوقت: ملف الرد بيتسحب بالترتيب والأوامر ما تتكررش — والانتظار بيتفحص عليه الإلغاء
        gateEnter(idx)   // (v1437) الدور بالأقل رقم باتش — باتش ٢ ما يسبقش باتش ١ ويسيبه مستني ٨ دقايق
        try { return runBatchLocked(idx, count, bytes, durSec, tx) }
        catch (e: Throwable) { host.log("⚠ باتش " + (idx + 1) + ": إنستينكت فشل — " + (e.message ?: e.javaClass.simpleName).take(160)); throw e }
        finally { gateExit() }
    }

    private val gate = Object()
    private var gateBusy = false
    private val gateWaiting = ArrayList<Int>()
    private val gateSeen = HashSet<Int>()
    @Throws(IOException::class)
    private fun gateEnter(idx: Int) {
        synchronized(gate) {
            gateWaiting.add(idx)
            val t0 = System.currentTimeMillis()
            try {
                // (v1437) باتش N بيستنى لحد ٤٠ث باتش N-1 لو لسه ما وصلش (فك صوته أبطأ) — عشان الباتشات تتبعت بالترتيب
                while (gateBusy || (gateWaiting.minOrNull() ?: idx) != idx || (idx > 0 && !gateSeen.contains(idx - 1) && System.currentTimeMillis() - t0 < 40_000L)) {
                    if (isClosed()) throw IOException("اتلغى")
                    try { gate.wait(1000L) } catch (_: InterruptedException) { throw IOException("اتلغى") }
                }
                gateBusy = true; gateSeen.add(idx)
            } finally { gateWaiting.remove(Integer.valueOf(idx)); gate.notifyAll() }
        }
    }
    private fun gateExit() { synchronized(gate) { gateBusy = false; gate.notifyAll() } }

    @Throws(IOException::class)
    private fun runBatchLocked(idx: Int, count: Int, bytes: ByteArray, durSec: Double, tx: Boolean): Api.Result {
        val ctx = ctxOf() ?: throw IOException("التطبيق مش جاهز")
        if (!TgClient.configured()) throw IOException("ماسورة إنستينكت محتاجة api_id وapi_hash — من الإعدادات ← المفاتيح")
        if (!TgClient.ensure(ctx)) throw IOException("عميل تليجرام مش متاح على الجهاز")
        TgClient.awaitState(15000L)   // (v1429) بعد فتح التطبيق العميل بيحتاج ثواني يرجّع الجلسة المحفوظة
        if (!TgClient.ready()) throw IOException("سجّل دخولك لتليجرام الأول — الإعدادات ← المفاتيح ← إنستينكت")
        dot.set(2)   // 🔵 طلب إنستينكت شغّال
        try {
            syncSession()
            val t = titleNow().ifBlank { "-" }
            val caption = "المسلسل: " + t + " | الحلقة: " + episodeOf(t) + " | باتش: " + (idx + 1) + "/" + count
            val tmp = File(ctx.cacheDir, "instinct_batch_" + System.currentTimeMillis() + ".ogg")
            try { tmp.writeBytes(bytes) } catch (e: Throwable) { throw IOException("فشل تجهيز ملف الباتش") }
            host.log("🤖 باتش " + (idx + 1) + ": بيتبعت لإنستينكت عبر تليجرام (" + (bytes.size / 1024) + "KB)")
            val sentId = try { TgClient.sendBatch(tmp.absolutePath, caption) } finally { try { tmp.delete() } catch (_: Throwable) {} }
            lastSentId = sentId
            host.log("⏳ باتش " + (idx + 1) + ": مستني ملف إنستينكت…")
            val got = TgClient.pullSrt(sentId - 1, 8L * 60 * 1000) { isClosed() }
                ?: throw IOException(if (isClosed()) "اتلغى" else "البوت ماردّش بملف في ٨ دقايق")
            TgClient.deleteMessage(sentId)   // تنضيف: مسح رسالة الصوت بعد ما الملف وصل (بروتوكول علي: البرنامج بيمسح بعد السحب)
            val srt = String(got.second, Charsets.UTF_8)
            val json = srtToJson(srt, tx)
            host.log("✅ باتش " + (idx + 1) + ": ملف إنستينكت وصل (" + (got.second.size) + " بايت)")
            return Api.Result(json, "STOP")
        } finally { dot.set(0) }
    }

    /** تحويل .srt لنص JSON بصيغة المواسير. tx=true ← السطور originals بس؛ غير كده ← original+translated بنفس السطر (ملف البوت النهائي) */
    private fun srtToJson(srt: String, tx: Boolean): String {
        val out = JSONArray()
        val blocksRaw = srt.replace("\r\n", "\n").split(Regex("\n\\s*\n"))
        for (b in blocksRaw) {
            val lines = b.trim().lines().filter { it.isNotBlank() }
            if (lines.size < 2) continue
            val tIdx = lines.indexOfFirst { it.contains("-->") }
            if (tIdx < 0 || tIdx == lines.size - 1) continue
            val tm = Regex("(\\d+):(\\d+):(\\d+)[,.](\\d+)\\s*-->\\s*(\\d+):(\\d+):(\\d+)[,.](\\d+)").find(lines[tIdx]) ?: continue
            val st = tm.groupValues[1].toLong() * 3600 + tm.groupValues[2].toLong() * 60 + tm.groupValues[3].toLong() + tm.groupValues[4].toLong() / 1000.0
            val en = tm.groupValues[5].toLong() * 3600 + tm.groupValues[6].toLong() * 60 + tm.groupValues[7].toLong() + tm.groupValues[8].toLong() / 1000.0
            val txt = lines.subList(tIdx + 1, lines.size).joinToString("\n").trim()
            if (txt.isEmpty()) continue
            val o = JSONObject().put("start", st).put("end", en)
            if (tx) o.put("original", txt) else o.put("original", txt).put("translated", txt)
            out.put(o)
        }
        return JSONObject().put("subtitles", out).toString()
    }
}
