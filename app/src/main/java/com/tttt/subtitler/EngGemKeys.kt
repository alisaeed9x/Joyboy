package com.tttt.subtitler

/** (v1503) مفاتيح جيميناي وتوزيع أدوارها (نقلت من Core): الأساسي + الإضافي + الاحتياطي، وتوزيع ترجمة/تنقيح/احتياطي */
object GemKeys {
    /** كل مفاتيح الأساسي + الإضافية بترتيبها (أوضاع المفاتيح بتقابل الترتيب ده) */
    /** (v1517) R4: قراءة قايمة مفاتيح من مساحة جيميناي (e.gemini.<n>) — مفيش قراءة من المساحة العامة */
    fun list(n: String): List<String> = Cfg.str("e.gemini.$n").lines().map { it.trim() }.filter { it.length > 10 }
    fun all() = (list("keys") + list("extra") + list("backup")).distinct()

    /** (v1530) المفاتيح موحدة (مفيش مفاتيح بصري منفصلة): كل المفاتيح لكل وضع · (v1711) تقسيم ٧٥/٢٥ بتاع الوضع المشطوب اتشال معاه — مفيش نصيب بصري/صوتي تاني */
    /** (v1780 — قرار علي) المسار الصوتي بياخد القايمة الموحدة كلها (تقسيم v1775 اتشال مع فصل المسارين) */
    fun audioShare(): List<String> = all()

    // ===== (v1780 — قرار علي) مفاتيح المسار البصري منفصلة تمامًا: مساحة vkeys (اتملت بنسخة من الموحدة في هجرة لمرة واحدة) =====
    fun visualAll(): List<String> = list("vkeys")
    fun addVisual(k: String) { if (k.length > 10 && !visualAll().contains(k)) Cfg.put("e.gemini.vkeys", (visualAll() + k).joinToString("\n")) }
    fun removeVisual(k: String) { Cfg.put("e.gemini.vkeys", visualAll().filter { it != k }.joinToString("\n")) }
    /** مسح مفتاح من مساحة الصوتي (القوائم التلاتة) — بيتستخدم في نقله للمسار التاني */
    fun removeAudio(k: String) { val e = Cfg.p.edit(); for (n in listOf("keys", "extra", "backup")) e.putString("e.gemini." + n, list(n).filter { it != k }.joinToString("\n")); e.apply() }

    /** (v158) توزيع المفاتيح تلقائيًا: (ترجمة، تنقيح، احتياطي). المنقّح بيشتغل كمان كاحتياطي لو مفاتيح الترجمة اتعطّلت */
    fun roleCounts(n: Int): Triple<Int, Int, Int> {
        if (n <= 5) return Triple(n, 0, 0)   // (v459) لحد 5 مفاتيح: الكل أساسي بيترجم بالتوازي (مفيش مفتاح مركون تنقيح/احتياطي) — التنقيح بياخد أي مفتاح فاضي
        val ref = when { n >= 12 -> 3; n >= 7 -> 2; else -> 1 }
        val res = when { n >= 10 -> 2; n >= 6 -> 1; else -> 0 }
        return Triple(n - ref - res, ref, res)
    }
    /** (ترجمة، تنقيح، احتياطي) بنفس ترتيب المفاتيح في الإعدادات */
    fun roles(): Triple<List<String>, List<String>, List<String>> {
        val ks = audioShare()   // (v1530) المفاتيح الموحدة كلها · (v1711) مفيش تقسيم صوتي/بصري تاني
        // (v208) السلايدرات «عدد المفاتيح الأساسية / الاحتياطية» لو متظبطة (> 0) بتغلب التوزيع التلقائي. الباقي بينقّح.
        val nm = Cfg.int("e.gemini.nmain", 0); val nb = Cfg.int("e.gemini.nback", 0); val n = ks.size
        if ((nm > 0 || nb > 0) && n > 0) {
            val m = (if (nm > 0) nm else n - nb).coerceIn(1, n)
            val b = (if (nb > 0) nb else 0).coerceIn(0, n - m)
            return Triple(ks.take(m), ks.drop(m).take(n - m - b), ks.drop(n - b))
        }
        val (nt, nr, _) = roleCounts(n)
        return Triple(ks.take(nt), ks.drop(nt).take(nr), ks.drop(nt + nr))
    }
}
