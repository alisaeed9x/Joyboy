package com.tttt.subtitler


/**
 * (v820) إعدادات كل صفحة: (v2260) الفيديوهات والموسيقى بيفتحوها من ⚙️ في العنوان، وزرار ⚙️ ثابت فوق زرار ☰ في المتصفح.
 * الإعدادات الشاملة (تبويب ⚙️ وقايمة ⚙️ المشغّل) زي ما هي بالظبط — ده «عرض مفلتر» لنفس الأقسام (نفس الـ Views) من غير ما أي إعداد يتكرر أو يتنقل،
 * فأي تغيير هنا بيتغيّر في الإعدادات الشاملة والعكس.
 * عشان تغيّر أي قسم يظهر في أي صفحة عدّل جدول SECTIONS تحت بس (الأرقام دي هي أرقام الأقسام في SettingsTabs).
 */
object PageSettings {
    const val VIDEOS = "videos"; const val MUSIC = "music"; const val TASKS = "tasks"; const val BROWSER = "browser"

    /** الصفحة ← أقسام الإعدادات اللي بتأثر عليها. قسم واحد بس = بيتفتح على طول من غير قايمة */
    private val SECTIONS = mapOf(
        VIDEOS to listOf("general", "engines", "keys", "look", "player", "history"),   // (v1393) الترجمة (وفيها التفريغ والموديل والوضع البصري بعد الدمج) · المفاتيح · شكل الترجمة · عام
        MUSIC to listOf("music"),                                                          // الكلمات · شكل الكلمات · فحص الأغاني
        TASKS to listOf("update", "more", "general", "engines"))                                                // (v1393) الطابور والبطارية · الموديل وطول المقطع (جوه تبويب الترجمة بعد الدمج)

    private val TITLES = mapOf(VIDEOS to "⚙️ إعدادات الفيديوهات", MUSIC to "⚙️ إعدادات الموسيقى", TASKS to "⚙️ إعدادات مركز التحميل", BROWSER to "⚙️ إعدادات المتصفح")

    fun sections(page: String): List<String> = SECTIONS[page] ?: emptyList()
    fun title(page: String): String = TITLES[page] ?: "⚙️ الإعدادات"
    /** رقم التبويب الداخلي في MainActivity (0 فيديوهات · 1 موسيقى · 5 مهام) ← الصفحة اللي ليها زرار إعدادات */
    fun pageOfTab(tab: Int): String? = when (tab) { 0 -> VIDEOS; 1 -> MUSIC; 5 -> TASKS; else -> null }
}
