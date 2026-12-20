package com.tttt.subtitler

/** (v2128 — مرحلة 10) زرار من أزرار Joyboy المشتركة اللي بتتركّب على أي مشغّل */
class JoyBtn(val id: String, val icon: String, val label: String, val defSlot: String)

/**
 * سجل أزرار JoyKit (ID ثابت لكل زرار) + تخصيص كل مشغّل: المفتاح pbtn.<مشغّل>.<زرار> = مكان التركيب (PlayerSlots) أو hidden.
 * المشغّل الأساسي شكله ثابت حاليًا — التخصيص بيسري على المشغّلات الجديدة اللي بتركّب الأزرار (مرحلة 6 وما بعدها).
 */
object JoyKit {
    val BUTTONS: List<JoyBtn> = listOf(
        JoyBtn("translate", "🌐", "ترجم", PlayerSlots.TOP),
        JoyBtn("lanes", "🔊", "صوتي | بصري", PlayerSlots.TOP),
        JoyBtn("tr_engine", "⚙", "محرك الترجمة", PlayerSlots.MORE),
        JoyBtn("tr_settings", "🎛", "إعدادات الترجمة", PlayerSlots.MORE),
        JoyBtn("dialect", "🗣", "اللهجة", PlayerSlots.MORE),
        JoyBtn("batches", "🧩", "الباتشات", PlayerSlots.MORE),
        JoyBtn("sentences", "💬", "الجمل", PlayerSlots.BOTTOM),
        JoyBtn("log", "📜", "اللوج", PlayerSlots.MORE),
        JoyBtn("sub_style", "🎨", "شكل الترجمة", PlayerSlots.MORE),
        JoyBtn("sub_fonts", "🔤", "خطوط الترجمة", PlayerSlots.MORE),
        JoyBtn("sub_sync", "⏱", "مزامنة التوقيت", PlayerSlots.MORE),
        JoyBtn("sub_studio", "🎬", "استوديو الترجمة", PlayerSlots.MORE),
        JoyBtn("sub_files", "📄", "ملفات الترجمة", PlayerSlots.MORE),
        JoyBtn("versions", "🗂", "النسخ", PlayerSlots.MORE),
        JoyBtn("visual_mode", "👁", "الوضع البصري", PlayerSlots.MORE),
        JoyBtn("audio_route", "🎧", "مسار الصوت", PlayerSlots.MORE),
        JoyBtn("send_tv", "📺", "ابعت للتلفزيون", PlayerSlots.MORE),
        JoyBtn("audio_only", "🎵", "صوت بس", PlayerSlots.MORE),
        JoyBtn("download", "⬇", "تحميل", PlayerSlots.MORE),
        JoyBtn("queue", "📃", "قايمة التشغيل", PlayerSlots.SIDE),
        JoyBtn("pip", "🪟", "صورة داخل صورة", PlayerSlots.TOP),
        JoyBtn("study", "🎓", "أدوات التعلّم", PlayerSlots.MORE),
        JoyBtn("player_settings", "⚙", "إعدادات المشغّل", PlayerSlots.TOP)
    )

    fun key(player: String, btn: String): String = "pbtn." + player + "." + btn

    /** مكان الزرار في المشغّل ده (الافتراضي من السجل) — أو PlayerSlots.HIDDEN لو مخفي */
    fun slotOf(player: String, b: JoyBtn): String = try { Cfg.str(key(player, b.id), b.defSlot).ifBlank { b.defSlot } } catch (_: Throwable) { b.defSlot }

    fun setSlot(player: String, b: JoyBtn, slot: String) { try { Cfg.put(key(player, b.id), slot) } catch (_: Throwable) {} }

    fun reset(player: String) { for (b in BUTTONS) setSlot(player, b, b.defSlot) }
}
