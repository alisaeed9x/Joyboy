package com.tttt.subtitler

/**
 * (v1695 — بطلب علي ١٠:٢٨م) مترجم ML Kit الأوفلاين. كل كود ML Kit معزول في الملف ده بس (مش محرك: helper — ماتتسمّاش Eng*).
 * القواعد: التنزيل/الحذف من مركز الموديلات بس (يدوي — مفيش تنزيل صامت) · مفيش fallback صامت: لو الحزمة مش منزّلة بنقولها بوضوح · عربي/إنجليزي أولًا.
 * ملاحظة: ML Kit بيترجم أي زوج لغات (بيعدّي على الإنجليزي داخليًا) — يعني en→ar محتاج حزمة en وar منزّلين.
 * ما اتجرّبش على جهاز.
 */
object MlKitTr {
    const val ENTRY_PREFIX = "tool-mlkit-"          // بادئة كروت المركز
    private const val CFG_PACK = "mlkit.pack."      // + lang = "1" لما التنزيل ينجح
    private const val MB_PER_PACK = 30              // رقم جوجل الرسمي: «Language models are around 30MB»

    /** كل لغات ML Kit للترجمة (59): أهم 3 الأول (عربي · إنجليزي · ياباني) والباقي بيظهر في المركز بالبحث بس */
    val TOP = listOf("ar", "en", "ja")
    val LANGS = listOf(
        "ar" to "العربي", "en" to "الإنجليزي", "ja" to "الياباني",
        "ko" to "الكوري", "zh" to "الصيني", "fr" to "الفرنسي", "de" to "الألماني", "es" to "الإسباني",
        "tr" to "التركي", "ru" to "الروسي", "it" to "الإيطالي", "pt" to "البرتغالي", "hi" to "الهندي", "id" to "الإندونيسي",
        "af" to "الأفريقانية", "sq" to "الألباني", "be" to "البيلاروسي", "bg" to "البلغاري", "bn" to "البنغالي", "ca" to "الكتالاني",
        "hr" to "الكرواتي", "cs" to "التشيكي", "da" to "الدنماركي", "nl" to "الهولندي", "eo" to "الإسبرانتو", "et" to "الإستوني",
        "fi" to "الفنلندي", "gl" to "الجاليكي", "ka" to "الجورجي", "el" to "اليوناني", "gu" to "الغوجاراتي", "ht" to "الكريولية الهايتية",
        "he" to "العبري", "hu" to "المجري", "is" to "الأيسلندي", "ga" to "الأيرلندي", "kn" to "الكانادا", "lt" to "الليتواني",
        "lv" to "اللاتفي", "mk" to "المقدوني", "mr" to "الماراثي", "ms" to "الماليزي", "mt" to "المالطي", "no" to "النرويجي",
        "fa" to "الفارسي", "pl" to "البولندي", "ro" to "الروماني", "sk" to "السلوفاكي", "sl" to "السلوفيني", "sv" to "السويدي",
        "sw" to "السواحيلي", "tl" to "التاغالوغ", "ta" to "التاميلي", "te" to "التيلوغو", "th" to "التايلاندي", "uk" to "الأوكراني",
        "ur" to "الأردي", "vi" to "الفيتنامي", "cy" to "الويلزي",
    )
    fun langName(code: String): String = LANGS.firstOrNull { it.first == code }?.second ?: code
    fun langOf(entryId: String): String = entryId.removePrefix(ENTRY_PREFIX)

    /** (v1705) تهيئة ML Kit صراحةً قبل أي استخدام (لو الـInitProvider ما اشتغلش/اتقصّ بيفضل الـRemoteModelManager من غير مكوّنات) */
    @Volatile var appCtx: android.content.Context? = null
    private fun init(): Boolean = try {
        val c = appCtx
        if (c != null) com.google.mlkit.common.sdkinternal.MlKitContext.initializeIfNeeded(c)
        true
    } catch (_: Throwable) { false }

    /** ML Kit موجود؟ (لو Play services ناقصة على الجهاز بيفشل بأمان) */
    fun available(): Boolean = try { Class.forName("com.google.mlkit.nl.translate.Translation"); true } catch (_: Throwable) { false }

    /** الحزمة منزّلة؟ (علم محلي من التنزيل الناجح + تأكيد من مدير ML Kit لما ينفع) */
    fun packReady(lang: String): Boolean {
        if (Cfg.str(CFG_PACK + lang, "") == "1") return true
        return try {
            init()
            val models = com.google.android.gms.tasks.Tasks.await(
                com.google.mlkit.common.model.RemoteModelManager.getInstance()
                    .getDownloadedModels(com.google.mlkit.nl.translate.TranslateRemoteModel::class.java),
                4L, java.util.concurrent.TimeUnit.SECONDS,
            )
            val ok = models.any { it.language == lang }
            if (ok) Cfg.put(CFG_PACK + lang, "1")   // (v1695) تبنّي حزم متنزّلة قبل الميزة
            ok
        } catch (_: Throwable) { false }
    }

    /** الحزم المتنزّلة فعليًا على الجهاز (نداء واحد — خيط خلفي بس). بيتبنّى أي حزم قديمة في العلم المحلي. */
    fun downloadedPacks(): Set<String> = try {
        init()
        com.google.android.gms.tasks.Tasks.await(
            com.google.mlkit.common.model.RemoteModelManager.getInstance()
                .getDownloadedModels(com.google.mlkit.nl.translate.TranslateRemoteModel::class.java),
            4L, java.util.concurrent.TimeUnit.SECONDS,
        ).mapNotNull { it.language }.toSet().also { dl -> for (l in dl) Cfg.put(CFG_PACK + l, "1") }
    } catch (_: Throwable) { emptySet() }

    /** لغات LANGS الجاهزة دلوقتي (علم محلي أو متنزّلة فعليًا) — خيط خلفي بس */
    fun readySet(): Set<String> {
        val dl = downloadedPacks()
        return LANGS.map { it.first }.filter { dl.contains(it) || Cfg.str(CFG_PACK + it, "") == "1" }.toSet()
    }

    /** تنزيل حزمة لغة (يدوي من المركز بس). النتيجة على الخيط الرئيسي.
     *  (v1719 — علي) شريط تقدم: الـSDK مابيديش نسبة، فبنقيس حجم الحزمة على القرص كل ثانية ونص (تقدير زمني بسقف ٩٥٪ لو القرص مش مقروء) — الحالة بتتحدّث في ModelDl فبيظهر في المركز لوحده */
    fun downloadPack(lang: String, onDone: (Boolean, String) -> Unit) {
        LogStore.add("📦 ML Kit: تنزيل حزمة " + langName(lang) + " (~" + MB_PER_PACK + "MB) بدأ")
        try {
            init()
            val model = com.google.mlkit.nl.translate.TranslateRemoteModel.Builder(lang).build()
            val cond = com.google.mlkit.common.model.DownloadConditions.Builder().build()
            val entryId = ENTRY_PREFIX + lang
            var totalB = MB_PER_PACK * 1_000_000L
            val doneFlag = java.util.concurrent.atomic.AtomicBoolean(false)
            // (v1767) النهاية مرة واحدة بس — من الـlistener أو من حارس التنزيل (الياباني كان بيقف عند ٩٠–٩٩٪)
            val fin = java.util.concurrent.atomic.AtomicBoolean(false)
            fun finish(ok: Boolean, msg: String) {
                if (!fin.compareAndSet(false, true)) return
                doneFlag.set(true)
                if (ok) { Cfg.put(CFG_PACK + lang, "1"); ModelDl.extProgress(entryId, totalB, totalB, false); LogStore.add("📦 ML Kit: حزمة " + langName(lang) + " اتنزّلت ✅") }
                else { ModelDl.extProgress(entryId, 0L, totalB, false, msg); LogStore.add("⚠ ML Kit: تنزيل " + langName(lang) + " فشل: " + msg) }
                onDone(ok, msg)
            }
            ModelDl.extProgress(entryId, 0L, totalB, true)
            Thread {
                val t0 = System.currentTimeMillis()
                var lastBytes = 0L; var lastGrow = t0; var lastCheck = t0
                while (!doneFlag.get()) {
                    val now = System.currentTimeMillis()
                    val bytes = packBytesOnDisk(lang)
                    if (bytes > lastBytes) { lastBytes = bytes; lastGrow = now }
                    // الحجم الحقيقي أكبر من التقدير (٣٠MB): بنكبّر الإجمالي عشان الشريط مايقفش عند ٩٩٪ والتنزيل لسه شغّال
                    if (bytes > totalB * 9 / 10) totalB = bytes * 12 / 10
                    val est = ((now - t0) / 1000.0 * 0.625 * 1_000_000L).toLong()   // تقدير زمني: ~٣٠MB في ٤٨ث
                    val d = if (bytes > 0L) minOf(bytes, totalB * 99 / 100) else minOf(est, totalB * 95 / 100)
                    ModelDl.extProgress(entryId, d, totalB, true)
                    // الحزمة نزلت فعلًا لكن الـlistener ما ردّش: نتأكد من مدير ML Kit كل ٦ ثواني بعد أول ٢٠ ثانية
                    if (now - t0 > 20_000L && now - lastCheck > 6_000L) {
                        lastCheck = now
                        val have = try { com.google.android.gms.tasks.Tasks.await(com.google.mlkit.common.model.RemoteModelManager.getInstance().isModelDownloaded(model), 4L, java.util.concurrent.TimeUnit.SECONDS) } catch (_: Throwable) { false }
                        if (have) { finish(true, ""); break }
                    }
                    // مفيش أي زيادة على القرص ٩٠ ثانية = واقف (النت): نعلن الفشل بدل شريط ثابت للأبد
                    if (now - lastGrow > 90_000L && now - t0 > 90_000L) { finish(false, "التنزيل واقف من ٩٠ ثانية — اتأكد من النت وجرّب تاني"); break }
                    try { Thread.sleep(1500L) } catch (_: InterruptedException) { break }
                }
            }.apply { isDaemon = true; name = "mlkit-dl" }.start()
            com.google.mlkit.common.model.RemoteModelManager.getInstance().download(model, cond)
                .addOnSuccessListener { Cfg.put(CFG_PACK + lang, "1"); finish(true, "") }
                .addOnFailureListener { e -> finish(false, errText(e)) }
        } catch (t: Throwable) { LogStore.err("MlKitTr:download", t); onDone(false, (t.message ?: t.javaClass.simpleName).take(90)) }
    }

    /** (v1719) حجم ملفات الحزمة على القرص: مشوار في no_backup عن أي مقطع مسار بيساوي كود اللغة أو بيبدأ بيه — 0 لو مش مقروء/مش موجود */
    private fun packBytesOnDisk(lang: String): Long = try {
        val root = appCtx?.noBackupFilesDir ?: return 0L
        var sum = 0L
        root.walkTopDown().forEach { f ->
            if (f.isFile && f.absolutePath.split('/').any { it == lang || it.startsWith(lang + "_") || it.startsWith(lang + "-") || it.startsWith(lang + ".") }) sum += f.length()
        }
        sum
    } catch (_: Throwable) { 0L }

    /** حذف حزمة. النتيجة على الخيط الرئيسي. */
    fun deletePack(lang: String, onDone: (Boolean) -> Unit) {
        try {
            init()
            val model = com.google.mlkit.nl.translate.TranslateRemoteModel.Builder(lang).build()
            com.google.mlkit.common.model.RemoteModelManager.getInstance().deleteDownloadedModel(model)
                .addOnSuccessListener { Cfg.put(CFG_PACK + lang, "0"); LogStore.add("🗑 ML Kit: حزمة " + langName(lang) + " اتحذفت"); onDone(true) }
                .addOnFailureListener { onDone(false) }
        } catch (_: Throwable) { onDone(false) }
    }

    /**
     * ترجمة نصوص srcLang → dstLang (الافتراضي عربي). خيط خلفي بس (فيها انتظار blocking).
     * مفيش fallback صامت: لو حزمة ناقصة أو ML Kit فشل بيرجّع null لكل النصوص ويكتب السبب في اللوج — المشغّل بيعلن الفشل.
     */
    fun translate(texts: List<String>, srcLang: String, dstLang: String = "ar", log: (String) -> Unit): List<String?> {
        val src0 = srcLang.trim().lowercase()
        val src = if (src0.isBlank() || src0 == "auto") guessLang(texts) else src0   // (v1695) «auto» مش لغة عند ML Kit: تخمين من السكربت
        for (need in listOf(src, dstLang).distinct()) {
            if (!packReady(need)) { log("⚠ ML Kit: حزمة «" + langName(need) + "» مش منزّلة — نزّلها من مركز الموديلات ← ترجمة أوفلاين"); return texts.map { null } }
        }
        if (!NativeLibs.use("mlkit_translate")) {   // (v2006) المكتبة النيتف مش متنزّلة: مفيش fallback صامت
            log("⚠ ML Kit: محرك الترجمة الأوفلاين مش متنزّل — نزّله من مركز الموديلات")
            try { NativeLibs.promptIfMissing("mlkit_translate") } catch (_: Throwable) {}
            return texts.map { null }
        }
        val client = try {
            com.google.mlkit.nl.translate.Translation.getClient(
                com.google.mlkit.nl.translate.TranslatorOptions.Builder()
                    .setSourceLanguage(com.google.mlkit.nl.translate.TranslateLanguage.fromLanguageTag(src) ?: src)
                    .setTargetLanguage(com.google.mlkit.nl.translate.TranslateLanguage.fromLanguageTag(dstLang) ?: dstLang)
                    .build(),
            )
        } catch (t: Throwable) { log("⚠ ML Kit مش متاح على الجهاز ده: " + errText(t)); return texts.map { null } }
        try {
            com.google.android.gms.tasks.Tasks.await(client.downloadModelIfNeeded(), 120L, java.util.concurrent.TimeUnit.SECONDS)
        } catch (t: Throwable) { try { client.close() } catch (_: Throwable) {}; log("⚠ ML Kit: تجهيز النموذج فشل: " + errText(t)); return texts.map { null } }
        log("📦 ML Kit (أوفلاين): بترجم " + texts.size + " جملة " + langName(src) + " ← " + langName(dstLang))
        val out = ArrayList<String?>(texts.size)
        var ok = 0
        for (t in texts) {
            val r = try { com.google.android.gms.tasks.Tasks.await(client.translate(t), 30L, java.util.concurrent.TimeUnit.SECONDS) } catch (_: Throwable) { null }
            if (!r.isNullOrBlank()) ok++
            out.add(r?.takeIf { it.isNotBlank() })
        }
        try { client.close() } catch (_: Throwable) {}
        log("📦 ML Kit: خلّص — اتترجم $ok من " + texts.size + (if (ok == 0) " · شغّالة بس بدون تأثير" else ""))
        return out
    }

    /** (v1767) سبب الفشل بالنص الفعلي: الرسالة، وإلا سبب الخطأ الجوّاني، وإلا نوع الخطأ — مابقتش بتطلع فاضية (TimeoutException مثلًا من غير رسالة) */
    fun errText(t: Throwable): String {
        var x: Throwable? = t
        while (x != null) {
            val m = x.message?.trim().orEmpty()
            if (m.isNotEmpty()) return m.take(90)
            x = if (x.cause === x) null else x.cause
        }
        return when (t) {
            is java.util.concurrent.TimeoutException -> "انتهت المهلة — النت واقع أو بطيء"
            is java.net.UnknownHostException -> "مفيش اتصال بالنت"
            else -> t.javaClass.simpleName
        }
    }

    /** تخمين لغة النصوص من السكربت (من غير مكتبة كشف لغة — عشان سطر Gradle واحد بس) */
    fun guessLang(texts: List<String>): String {
        var ar = 0; var ko = 0; var ja = 0; var zh = 0; var ru = 0; var tot = 0
        for (t in texts.take(40)) for (ch in t) {
            if (!ch.isLetter()) continue
            tot++
            val c = ch.code
            when {
                c in 0x0600..0x06FF || c in 0xFB50..0xFEFF -> ar++
                c in 0xAC00..0xD7A3 || c in 0x1100..0x11FF -> ko++
                c in 0x3040..0x30FF -> ja++
                c in 0x4E00..0x9FFF -> zh++
                c in 0x0400..0x04FF -> ru++
            }
        }
        if (tot < 10) return "en"
        val best = listOf(ar to "ar", ko to "ko", ja to "ja", zh to "zh", ru to "ru").maxByOrNull { it.first } ?: (0 to "en")
        return if (best.first * 100 / tot > 40) best.second else "en"
    }

    /** تسجيل كروت المركز (بتتنده من Core.attach) */
    fun attach() {
        try {
            val tint = 0xFF00897B.toInt()
            ModelDl.register(LANGS.map { (code, name) ->
                ModelDl.Entry(ENTRY_PREFIX + code, GRP, "🆕 📦 $name (ML Kit)", MB_PER_PACK,
                    "ترجمة أوفلاين $name ← العربي على الجهاز — من غير نت بعد التنزيل",
                    "مجاني (Google ML Kit)", "mlkit", emptyList(),
                    46, tint, "", code == "ar", SEC, SEC_D, langs = code, tool = "text")
            })
        } catch (t: Throwable) { LogStore.err("MlKitTr:attach", t) }
    }
    private const val GRP = "🌍 ترجمة أوفلاين (ML Kit)"
    private const val SEC = "🌍 ترجمة أوفلاين"
    private const val SEC_D = "حزم لغات ML Kit: ~30MB للغة، بتتنزّل مرة واحدة وتفضل شغّالة من غير نت. الترجمة بتعدّي على الإنجليزي داخليًا — يعني لأي لغة محتاج حزمتها + الإنجليزي + العربي."
}
