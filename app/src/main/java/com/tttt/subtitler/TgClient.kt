package com.tttt.subtitler

import android.content.Context
import android.os.Build
import org.drinkless.tdlib.Client
import org.drinkless.tdlib.TdApi
import java.io.File
import java.io.IOException
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/**
 * (v1424) ماسورة إنستينكت — عميل تليجرام (TDLib): الجسر بين البرنامج وبوت @instinct_telegram_bot.
 * بيشتغل بجلسة المستخدم نفسه (api_id/api_hash بيدخّلهم علي من الإعدادات، ومش بيتسجّلوا في اللوج).
 * عقد الماسورة (من تصميم علي ٢٨/١١): البرنامج يبعت باتش صوت ٥ دقايق كملف معه الترويسة
 * «المسلسل: X | الحلقة: Y | باتش: N/M» ← البوت يرد بملف .srt (الملفات المعلّمة v2 = بديل مُراجَع)
 * ← البرنامج يسحب الملف وبعدين يمسح الرسالة. الجمل المقصوصة على حدود الباتش بتكمّل في ملف الباتش اللي بعده.
 *
 * كل الدوال هنا متزامنة (blocking) عشان تركب على خيوط المحرك الشغالة من غير كوروتينات —
 * الاستدعاء من خيط واجهة ممنوع.
 */
object TgClient {

    /** حالات الدخول اللي الواجهة بتعرضها */
    const val ST_IDLE = "idle"; const val ST_WAIT_PHONE = "wait_phone"; const val ST_WAIT_CODE = "wait_code"
    const val ST_CONNECTING = "connecting"; const val ST_WAIT_PASSWORD = "wait_password"; const val ST_READY = "ready"; const val ST_CLOSED = "closed"; const val ST_ERROR = "error"

    private const val BOT_USERNAME = "instinct_telegram_bot"
    private const val POLL_MS = 2000L

    @Volatile private var client: Client? = null
    @Volatile var authState: String = ST_IDLE
        private set
    @Volatile var authDetail: String = ""
        private set
    /** بيتنده عليه من خيط خلفي عند أي تغيير في حالة الدخول — الواجهة بتحوّل لـrunOnUiThread */
    @Volatile var authListener: ((String) -> Unit)? = null

    @Volatile private var botChat: Long = 0L
    @Volatile private var libLoaded = false

    /** إعدادات تليجرام مكتملة (المعرف والهاش)؟ */
    fun configured(): Boolean = Cfg.str("tg_api_id", "").trim().toIntOrNull() != null && Cfg.str("tg_api_hash", "").trim().isNotEmpty()

    /** (v1429) نص حالة تليجرام للواجهة: العميل بيتنشأ بعد فتح التطبيق فالحالة الفعلية بتتأخر ثواني — لو اتسجّل دخول قبل كده بنقول «بيتصل» مش «مش مسجّل» */
    fun statusLabel(): String = when {
        !configured() -> "الإعداد ناقص"
        ready() -> "متصل"
        authState == ST_CONNECTING || (client == null && Cfg.bool("tg_logged", false)) -> "بيتصل…"
        else -> "مش مسجّل دخول"
    }

    /** (v1429) لو اتسجّل دخول قبل كده: ابدأ الاتصال في الخلفية (آمن يتنده كتير) */
    fun warmUp(ctx: Context) {
        if (client != null || !configured() || !Cfg.bool("tg_logged", false)) return
        val app = ctx.applicationContext
        Thread { try { ensure(app) } catch (_: Throwable) {} }.start()
    }

    /** مسجّل دخول وجاهز؟ */
    fun ready(): Boolean = authState == ST_READY && client != null

    /** إنشاء العميل لو الإعدادات موجودة. بيرجع false لو الناقص */
    @Synchronized
    fun ensure(ctx: Context): Boolean {
        if (client != null) return true
        if (!configured()) return false
        try { if (!libLoaded) { System.loadLibrary("tdjni"); libLoaded = true } }
        catch (e: Throwable) { authState = ST_ERROR; authDetail = "مكتبة تليجرام مش متاحة على الجهاز ده"; LogStore.err("Tg:lib", e); return false }
        val dir = File(ctx.filesDir, "tdlib"); dir.mkdirs()
        val c = try { Client.create({ u -> onUpdate(ctx, u) }, null, null) } catch (e: Throwable) { LogStore.err("Tg:create", e); return false }
        client = c
        authState = ST_CONNECTING   // (v1428) كانت WAIT_PHONE فبيتبعت الرقم قبل ما TDLib يوصل لحالته الحقيقية (400 unexpected) — أول UpdateAuthorizationState هيظبط الحالة
        sendParams(ctx)   // (v1427) أول تحديث ممكن يوصل قبل ما client يتعيّن فيتجاهل — نبعت المعاملات هنا برضه
        return true
    }

    private fun onUpdate(ctx: Context, u: TdApi.Object) {
        if (u is TdApi.UpdateMessageSendSucceeded) { sendResults[u.oldMessageId] = u.message.id; return }
        if (u is TdApi.UpdateMessageSendFailed) { sendResults[u.oldMessageId] = (u.error?.message ?: "فشل الرفع"); return }
        if (u is TdApi.UpdateAuthorizationState) when (val st = u.authorizationState) {
            is TdApi.AuthorizationStateWaitTdlibParameters -> sendParams(ctx)
            is TdApi.AuthorizationStateWaitPhoneNumber -> setState(ST_WAIT_PHONE, "")
            is TdApi.AuthorizationStateWaitCode -> setState(ST_WAIT_CODE, "")
            is TdApi.AuthorizationStateWaitPassword -> setState(ST_WAIT_PASSWORD, "")
            is TdApi.AuthorizationStateReady -> setState(ST_READY, "")
            is TdApi.AuthorizationStateClosed -> { setState(ST_CLOSED, ""); client = null; botChat = 0L; paramsSent = false }
            else -> {}
        }
    }

    @Volatile private var paramsSent = false

    /** (v1427) setTdlibParameters مرة واحدة لكل عميل — من الـhandler أو من ensure، أيهما الأول (السباق كان بيسيب العميل من غير معاملات) */
    @Synchronized
    private fun sendParams(ctx: Context) {
        if (paramsSent) return
        val c = client ?: return
        val dir = File(ctx.filesDir, "tdlib").absolutePath
        paramsSent = true
        try { c.send(TdApi.SetTdlibParameters(
            false, dir, dir, ByteArray(0), true, true, true, false,
            Cfg.str("tg_api_id", "").trim().toIntOrNull() ?: 0, Cfg.str("tg_api_hash", "").trim(),
            "ar", Build.MODEL ?: "Android", Build.VERSION.RELEASE ?: "", "Joyboy")) { r -> if (r is TdApi.Error) { paramsSent = false; LogStore.add("⚠ تليجرام setTdlibParameters: " + r.message) } } } catch (_: Throwable) { paramsSent = false }
    }

    /** (v1428) استنى لحد ما الحالة الحقيقية توصل من TDLib (مش «connecting»/«idle») — بيرجع الحالة */
    fun awaitState(ms: Long): String {
        val end = System.currentTimeMillis() + ms
        while (authState == ST_CONNECTING && System.currentTimeMillis() < end) { try { Thread.sleep(150) } catch (_: InterruptedException) { break } }
        return authState
    }

    /** (v1428) نتايج رفع الرسايل: المفتاح = رقم الرسالة المؤقت، القيمة = الرقم الحقيقي بعد الرفع (Long) أو نص الخطأ (String) */
    private val sendResults = java.util.concurrent.ConcurrentHashMap<Long, Any>()

    private fun setState(s: String, d: String) {
        authState = s; authDetail = d
        if (s == ST_READY) try { Cfg.put("tg_logged", "1") } catch (_: Throwable) {}   // (v1429) علامة «اتسجّل دخول قبل كده» — عشان الواجهة متقولش «مش مسجّل» قبل ما العميل يتصل بعد فتح التطبيق
        try { authListener?.invoke(s) } catch (_: Throwable) {}
    }

    /** طلب متزامن مع مهلة — بيرمي IOException لو خطأ/مهلة */
    @Throws(IOException::class)
    private fun <T : TdApi.Object> req(f: TdApi.Function<T>, ms: Long = 20000L): T {
        val c = client ?: throw IOException("عميل تليجرام مش متجهّز")
        val latch = CountDownLatch(1)
        val box = arrayOfNulls<TdApi.Object>(1)
        try { c.send(f) { r -> box[0] = r; latch.countDown() } } catch (e: Throwable) { throw IOException("فشل إرسال الطلب لتليجرام") }
        if (!latch.await(ms, TimeUnit.MILLISECONDS)) throw IOException("تليجرام ماردّش في الوقت")
        val r = box[0] ?: throw IOException("رد فاضي من تليجرام")
        if (r is TdApi.Error) throw IOException("تليجرام (" + r.code + "): " + r.message)
        @Suppress("UNCHECKED_CAST") return r as T
    }

    // ───────── الدخول ─────────
    /** الخطوة 1: إرسال رقم الموبايل — بيرمي خطأ برسالة جاهزة للعرض */
    @Throws(IOException::class)
    fun submitPhone(phone: String) { req(TdApi.SetAuthenticationPhoneNumber(phone.trim(), null), 30000L) }

    /** الخطوة 2: كود التفعيل من تليجرام */
    @Throws(IOException::class)
    fun submitCode(code: String) { req(TdApi.CheckAuthenticationCode(code.trim()), 30000L) }

    /** الخطوة 3 (لو مفعّل): باسورد التحقق بخطوتين */
    @Throws(IOException::class)
    fun submitPassword(pw: String) { req(TdApi.CheckAuthenticationPassword(pw), 30000L) }

    @Throws(IOException::class)
    fun logOut() { try { req(TdApi.LogOut(), 15000L) } finally { botChat = 0L; try { Cfg.put("tg_logged", "0") } catch (_: Throwable) {} } }

    // ───────── شات البوت ─────────
    /** معرّف شات البوت (بيتجاب مرة ويتحفظ) */
    @Throws(IOException::class)
    fun botChatId(): Long {
        if (botChat != 0L) return botChat
        val chat = req(TdApi.SearchPublicChat(BOT_USERNAME), 20000L)
        botChat = chat.id
        return chat.id
    }

    /** إرسال باتش صوت (ملف على القرص) مع الترويسة ككابشن — بيرجع رقم الرسالة */
    @Throws(IOException::class)
    fun sendBatch(filePath: String, caption: String): Long {
        val doc = TdApi.InputDocument()
        doc.document = TdApi.InputFileLocal(filePath)
        doc.disableContentTypeDetection = false
        val content = TdApi.InputMessageDocument(doc, TdApi.FormattedText(caption, emptyArray<TdApi.TextEntity>()))
        val msg = req(TdApi.SendMessage(botChatId(), null, null, null, null, content), 30000L)
        // (v1428) SendMessage بيرجع فورًا والرفع بيتم بعدين من الملف — لازم نستنى نجاح الرفع قبل ما الملف المؤقت يتمسح، ونرجع الرقم الحقيقي
        val end = System.currentTimeMillis() + 180000L
        while (System.currentTimeMillis() < end) {
            when (val r = sendResults.remove(msg.id)) {
                is Long -> return r
                is String -> throw IOException("رفع الباتش لتليجرام فشل: " + r)
            }
            try { Thread.sleep(200) } catch (_: InterruptedException) { throw IOException("اتلغى") }
        }
        throw IOException("رفع الباتش لتليجرام اتأخر أكتر من ٣ دقايق")
    }

    /** رسالة نصية لشات البوت (أوامر الماسورة: الوضع / اللهجة / وقف / خلصت الحلقة) — بيرجع رقم الرسالة */
    @Throws(IOException::class)
    fun sendText(text: String): Long {
        val content = TdApi.InputMessageText(TdApi.FormattedText(text, emptyArray<TdApi.TextEntity>()), null, false)
        val msg = req(TdApi.SendMessage(botChatId(), null, null, null, null, content), 20000L)
        return msg.id
    }

    /**
     * استنى ملف .srt جديد من البوت (أحدث من afterId) واسحبه وامسح رسالته.
     * بيرجع (رقم الرسالة، محتوى الملف) أو null عند المهلة/الإيقاف. shouldAbort بتتفحص كل دورة.
     */
    fun pullSrt(afterId: Long, timeoutMs: Long, shouldAbort: () -> Boolean = { false }): Pair<Long, ByteArray>? {
        val chat = try { botChatId() } catch (_: Throwable) { return null }
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            if (shouldAbort()) return null
            try {
                val history = req(TdApi.GetChatHistory(chat, 0L, 0, 20, false), 15000L)
                for (m in history.messages) {
                    if (m.id <= afterId) continue
                    val doc = (m.content as? TdApi.MessageDocument)?.document ?: continue
                    if (!doc.fileName.endsWith(".srt", true)) continue
                    val f = doc.document
                    val done = req(TdApi.DownloadFile(f.id, 16, 0L, 0L, true), 60000L)
                    val path = done.local?.path ?: continue
                    val bytes = try { File(path).readBytes() } catch (_: Throwable) { continue }
                    if (bytes.isEmpty()) continue
                    try { req(TdApi.DeleteMessages(chat, longArrayOf(m.id), true), 15000L) } catch (_: Throwable) {}
                    return Pair(m.id, bytes)
                }
            } catch (_: Throwable) {}
            try { Thread.sleep(POLL_MS) } catch (_: InterruptedException) { return null }
        }
        return null
    }

    /** مسح رسالة الباتش المرفوعة بعد ما نتيجتها وصلت (تنضيف الشات) */
    fun deleteMessage(msgId: Long) {
        try { req(TdApi.DeleteMessages(botChatId(), longArrayOf(msgId), true), 15000L) } catch (_: Throwable) {}
    }

    /** إغلاق العميل نهائيًا (جلسة الدخول بتفضل محفوظة على القرص) */
    @Synchronized
    fun close() {
        try { client?.send(TdApi.Close()) {} } catch (_: Throwable) {}
        client = null; botChat = 0L; authState = ST_IDLE
    }
}
