package com.tttt.subtitler

/**
 * (v2124) اختيار المشغّل: إعداد player_id بيحدّد المشغّل الافتراضي. لو مش موجود أو مش متاح بيرجع لأول مشغّل في القايمة (الأساسي).
 * مابيذكرش اسم أي مشغّل — البوابة dev-tests/check_player_door.sh بتتأكد.
 */
object PlayerRegistry {
    /** (v2150) على التلفزيون المشغّل الأساسي (أول واحد) هو الوحيد: باقي المشغّلات ما بتظهرش ولا بتتفتح (مفيش فيها تحكّم ريموت) */
    private fun tvOnly(): Boolean = try {
        val m = DeviceUi.pref()
        m == DeviceUi.TV || (m == DeviceUi.AUTO && DeviceUi.realTvCached)
    } catch (_: Throwable) { false }

    val all: List<PlayerPlug> get() {
        val l = PlayerList.BASE.filter { try { it.available() } catch (_: Throwable) { false } }
        return if (tvOnly() && l.isNotEmpty()) listOf(l.first()) else l
    }

    fun chosen(): PlayerPlug {
        val l = all
        val want = try { Cfg.str("player_id", "").ifEmpty { PlayerList.DEFAULT_ID } } catch (_: Throwable) { PlayerList.DEFAULT_ID }
        return l.firstOrNull { it.id == want } ?: l.first()
    }

    /** (v2128) المشغّل المختار لو بيدعم القدرة دي، وإلا الأساسي (أول واحد في القايمة) */
    fun chosenFor(cap: String): PlayerPlug {
        val c = chosen()
        return if (cap in c.caps) c else all.first()
    }
}
