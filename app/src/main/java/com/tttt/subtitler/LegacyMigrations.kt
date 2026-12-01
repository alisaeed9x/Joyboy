package com.tttt.subtitler

/**
 * ترحيلات تنظيف لمرة واحدة (محركات قديمة اتحذفت: مفاتيح وإعدادات). خارج Main ومن غير ذكر محرك في الشاشات (R2).
 * السلوك زي ما كان بالظبط: كل ترحيل بيتعلّم بمفتاح mig_* ومابيشتغلش تاني.
 */
object LegacyMigrations {
    fun run(ctx: android.content.Context) {
    try { if (!Cfg.bool("mig_del_inst_chain", false)) { Cfg.put("mig_del_inst_chain", "1"); for (k in listOf("tg_api_id", "tg_api_hash", "tg_phone", "tg_logged", "fl_gem_key", "fl_groq_key", "fl_srv_key", "fl_srv_model", "fl_url", "libre_url", "libre_key", "tx_order", "ext_primary", "ext_strict", "tr_autoswap", "wtr", "conv_via")) Cfg.put(k, ""); if (Cfg.str("mt_tr_mode", "") == "instinct") Cfg.put("mt_tr_mode", EngineRegistry.current().id); try { java.io.File(ctx.filesDir, "tdlib").deleteRecursively() } catch (_: Throwable) {} } } catch (_: Throwable) {}
    try { if (!Cfg.bool("mig_gem_only", false)) { Cfg.put("mig_gem_only", "1"); Cfg.put("mt_tr_mode", EngineRegistry.current().id); Cfg.put("stt_offline", "0"); EngineRegistry.select(EngineRegistry.current().id); Cfg.put("tr_method", EngineRegistry.current().id); if (EngineRegistry.cfg().str("tr_mode_id", "") !in setOf(EngineRegistry.current().modeWav, EngineRegistry.current().modeAac)) EngineRegistry.cfg().put("tr_mode_id", EngineRegistry.current().modeWav); LogStore.add("🔄 v1458: ${EngineRegistry.nm} بقى المحرك الوحيد") } } catch (_: Throwable) {}
    try { if (!Cfg.bool("mig_groq_gem", false)) { Cfg.put("mig_groq_gem", "1"); if (Cfg.str("mt_tr_mode", "") == "groq") { Cfg.put("mt_tr_mode", EngineRegistry.current().id); LogStore.add("🔄 ترحيل v1400: محرك التفريغ رجع ☁ ${EngineRegistry.nm} (كان ⚡ جروك)") } } } catch (_: Throwable) {}
    try { if (!Cfg.bool("mig_groq_offline_wipe", false)) { Cfg.put("mig_groq_offline_wipe", "1"); for (k in listOf("groq_key", "groq_key_state", "groq_model", "groq_chunk2", "off_model", "stt_offline", "stt_par", "stt_lang", "stt_engine")) Cfg.put(k, ""); if (Cfg.str("mt_tr_mode", "") in setOf("groq", "whisper")) Cfg.put("mt_tr_mode", EngineRegistry.current().id); try { java.io.File(ctx.filesDir, "models").listFiles()?.forEach { f -> if (f.name != "voice") f.deleteRecursively() } } catch (_: Throwable) {}; try { ctx.externalMediaDirs?.forEach { d -> d?.let { java.io.File(it, "models").deleteRecursively() } } } catch (_: Throwable) {}; LogStore.add("🧹 v1466: اتمسحت بقايا جروك/ويشبر/أوفلاين (مفاتيح وإعدادات وموديلات قديمة)") } } catch (_: Throwable) {}
    try { if (!Cfg.bool("mig_v1470_sheet", false)) { Cfg.put("mig_v1470_sheet", "1"); Cfg.put("tr_sheet_v2", "") } } catch (_: Throwable) {}   // (v1470) مفتاح الشكل القديم لشاشة المحرك والترجمة — اتشالت
    }
}
