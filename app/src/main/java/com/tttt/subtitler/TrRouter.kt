package com.tttt.subtitler

/**
 * (v1695 — بطلب علي ١٠:٢٨م) موزّع المترجم المركزي لمحركات التفريغ على الجهاز (مونشاين/سينس):
 * هي مش بتترجم بنفسها — المترجم اختيار معلن بيتخزن هنا وكل محركات التفريغ بتناديه.
 * بيلغي مسار جوجل الصامت اللي كان متخبّي جوه EngMoon/EngSenseVoice (كتالوج العيوب: Mis-wired + Fallback Hijack).
 * مفيش fallback صامت: المترجم المختار فشل ← رسالة واضحة بالسبب، مفيش تحويل لواحد تاني لوحدها.
 * مش محرك: helper — ماتتسمّاش Eng*.
 */
object TrRouter {
    private const val CFG_KEY = "tr.offboard_translator"   // "google" | "mlkit" | معرّف محرك ترجمة

    private const val AUTO_KEY = "tr.offboard_auto"   // "1" (الافتراضي) = النص المفرغ بيتترجم تلقائي بالمترجم المختار · "0" = تفريغ بس
    /** (v1755 — بطلب علي) القرار الوحيد: النص المفرغ من OCR/مونشاين/سينس فويس يتترجم تلقائي ولا يفضل تفريغ بس */
    fun autoTranslate(): Boolean = Cfg.str(AUTO_KEY, "1") != "0"
    fun setAutoTranslate(on: Boolean) { Cfg.put(AUTO_KEY, if (on) "1" else "0"); LogStore.add("🌍 ترجمة النص المفرغ: " + (if (on) "تلقائي بالمترجم المختار" else "تفريغ بس")) }

    private fun engKey(eng: String): String = CFG_KEY + "." + eng
    /** (v1759 — بطلب علي) مترجم التفريغ لكل محرك على حدة (مونشاين/سينس فويس): اختيار المحرك لو متحدد، وإلا الافتراضي العام من إعدادات الترجمة */
    fun chosen(eng: String = ""): String {
        val own = if (eng.isNotBlank()) Cfg.str(engKey(eng), "") else ""
        return if (own.isNotBlank()) own else Cfg.str(CFG_KEY, "google").ifBlank { "google" }
    }
    /** هل المحرك ده له اختيار مترجم خاص بيه (مش تابع للافتراضي)؟ */
    fun hasOwn(eng: String): Boolean = eng.isNotBlank() && Cfg.str(engKey(eng), "").isNotBlank()
    /** eng فاضي = الافتراضي العام · id فاضي مع eng = رجّع المحرك يتبع الافتراضي */
    fun set(id: String, eng: String = "") {
        if (eng.isBlank()) Cfg.put(CFG_KEY, id) else Cfg.put(engKey(eng), id)
        if (id == "mlkit") try { NativeLibs.promptIfMissing("mlkit_translate") } catch (_: Throwable) {}   // (v2006) «المحرك مش متنزّل، تحمّله؟»
        LogStore.add("🌍 مترجم التفريغ" + (if (eng.isBlank()) " (الافتراضي)" else " ($eng)") + ": " + (if (id.isBlank()) "زي الافتراضي" else label(id)))
    }

    fun label(id: String): String = when (id) {
        "google" -> "🌐 جوجل ترانسليت (أونلاين · مجاني)"
        "mlkit" -> "📦 ML Kit (أوفلاين)"
        else -> "✨ " + (try { EngineRegistry.byId(id)?.nameAr } catch (_: Throwable) { null } ?: id)
    }

    /** المترجمين المتاحين للاختيار في سؤال «تترجم بإيه؟»: جوجل + ML Kit + أي محرك ترجمة مفتاحه متوصل */
    fun options(): List<String> {
        val out = ArrayList<String>()
        out.add("google"); out.add("mlkit")
        try { for (p in EngineRegistry.ALL) if (p.caps.fileTranslate && p.keys.count() > 0) out.add(p.id) } catch (_: Throwable) {}
        return out
    }

    /** ملاحظة حالة الاختيار في السؤال (مثلًا: حزمة ML Kit مش منزّلة) */
    fun statusNote(id: String): String = when (id) {
        "mlkit" -> if (!NativeLibs.presentId("mlkit_translate")) "أوفلاين · محرك الترجمة مش متنزّل (من مركز الموديلات)" else if (MlKitTr.packReady("ar")) "أوفلاين · الحزم جاهزة" else "أوفلاين · ⚠ حزمة العربي مش منزّلة — من مركز الموديلات"
        "google" -> "أونلاين · من غير مفتاح · فصحى"
        else -> "أونلاين · بمفاتيحك — أدق بالسياق"
    }

    /** ترجمة نصوص للعربي بالمترجم المختار. خيط خلفي. مفيش fallback صامت. */
    fun translate(texts: List<String>, srcLang: String, log: (String) -> Unit, eng: String = "", autoSwitch: Boolean = false): List<String?> {
        if (!autoTranslate()) { log("ℹ إعداد «ترجمة النص المفرغ» = تفريغ بس — من غير ترجمة"); return texts }   // (v1755)
        val id = chosen(eng)
        if (autoSwitch && id == "google") return googleOrAlt(texts, srcLang, log)
        return translateAs(id, texts, srcLang, log)
    }

    /** (v1767 — بطلب علي) البصري: جوجل رفض (429) ← بيتحوّل لمترجم تاني متاح (ML Kit لو الحزم جاهزة، وإلا محرك ترجمة بمفتاح) ومعلن في اللوج — مش صامت. لو مفيش بديل بيرمي نفس خطأ جوجل. */
    @Volatile private var googleBlockedUntil = 0L
    private fun alternatives(srcLang: String, texts: List<String>): List<String> {
        val out = ArrayList<String>()
        try {
            val s0 = srcLang.trim().lowercase()
            val s = if (s0.isBlank() || s0 == "auto") MlKitTr.guessLang(texts) else s0
            if (MlKitTr.available() && MlKitTr.packReady(s) && MlKitTr.packReady("ar")) out.add("mlkit")
        } catch (_: Throwable) {}
        try { for (p in EngineRegistry.ALL) if (p.caps.fileTranslate && p.keys.count() > 0) out.add(p.id) } catch (_: Throwable) {}
        return out
    }
    private fun googleOrAlt(texts: List<String>, srcLang: String, log: (String) -> Unit): List<String?> {
        val now = System.currentTimeMillis()
        var first: Throwable? = null
        if (now >= googleBlockedUntil) {
            try { return translateAs("google", texts, srcLang, log) }
            catch (e: java.io.IOException) {
                if (!(e.message ?: "").contains("429")) throw e
                googleBlockedUntil = now + 120_000L; first = e
            }
        }
        for (alt in alternatives(srcLang, texts)) {
            log("↪ جوجل رفض الطلب (429) — حوّلت الترجمة لـ" + label(alt) + " (مؤقتًا ٢ دقيقة)")
            val r = try { translateAs(alt, texts, srcLang, log) } catch (_: Throwable) { null }
            if (r != null && r.any { !it.isNullOrBlank() }) return r
        }
        throw first ?: java.io.IOException("جوجل رفض الطلب (429 — طلبات كتير) ومفيش مترجم بديل جاهز — نزّل حزمة ML Kit أو ضيف مفتاح محرك ترجمة")
    }

    fun translateAs(id: String, texts: List<String>, srcLang: String, log: (String) -> Unit): List<String?> {
        when (id) {
            "mlkit" -> return MlKitTr.translate(texts, srcLang, "ar", log)
            "google" -> {
                log("🌐 ترجمة جوجل (فصحى): " + texts.size + " جملة")
                val t0 = System.currentTimeMillis()
                val r = GFreeTr.translate(texts, "ar", srcLang.ifBlank { "auto" })
                log("🌐 جوجل رجّع " + r.count { !it.isNullOrBlank() } + "/" + texts.size + " ترجمة في " + (System.currentTimeMillis() - t0) + "م.ث")   // (v1770) تشخيص: لو السطر ده مش بيظهر يبقى الطلب معلّق
                return r
            }
        }
        // محرك ترجمة (جيميناي/جروك…): عبر موزّع ترجمة النصوص الموجود
        return try {
            val cues = texts.map { SubFileTr.Cue(0.0, 0.0, it) }
            val out = SubFileTr.translate(cues, id, { m -> log(m) }, { false }, null, null, srcLang.ifBlank { null })
            if (out.error.isNotEmpty()) { log("⚠ " + label(id) + ": " + out.error.take(80)); texts.map { null } }
            else out.texts.map { it.takeIf { t -> t.isNotBlank() } }
        } catch (t: Throwable) { log("⚠ " + label(id) + " فشل: " + (t.message ?: "").take(70)); texts.map { null } }
    }
}
