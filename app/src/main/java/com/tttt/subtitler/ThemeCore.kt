package com.tttt.subtitler

/* نواة محرك التصميم: Kotlin صِرف (من غير Android) عشان تتختبر على أي JVM. الألوان مصدرها Themes في Theme.kt. */

data class ColorTokens(
    val bg: Int, val surface: Int, val card: Int, val border: Int, val primary: Int, val accent: Int,
    val text: Int, val muted: Int, val danger: Int, val success: Int, val light: Boolean)

data class TypeTokens(val title: Float = 20f, val body: Float = 14f, val item: Float = 15f,
                      val tvTitle: Float = 22f, val tvBody: Float = 17f, val tvItem: Float = 18f)
/** أنصاف الأقطار بالـdp */
data class ShapeTokens(val field: Int = 10, val card: Int = 14, val button: Int = 17, val dialog: Int = 28)
/** المسافات بالـdp */
data class SpaceTokens(val xs: Int = 4, val s: Int = 8, val m: Int = 12, val l: Int = 16, val xl: Int = 24)

data class ThemeSnapshot(val colors: ColorTokens, val type: TypeTokens = TypeTokens(),
                         val shape: ShapeTokens = ShapeTokens(), val space: SpaceTokens = SpaceTokens())

/** دور اللون النصّي: العنصر يفتكر «أنا نص ثانوي» مش «أنا رمادي» */
enum class ColorRole {
    TEXT, MUTED, PRIMARY, ACCENT, DANGER, SUCCESS;
    fun of(c: ColorTokens): Int = when (this) {
        TEXT -> c.text; MUTED -> c.muted; PRIMARY -> c.primary
        ACCENT -> c.accent; DANGER -> c.danger; SUCCESS -> c.success
    }
    companion object {
        /** null = لون مش من الثيم (أبيض فوق فيديو مثلًا) ← مايتلمسش. الترتيب بيحسم لو لونين متساويين */
        fun match(color: Int, c: ColorTokens): ColorRole? = values().firstOrNull { it.of(c) == color }
    }
}

/** حالة الثيم التفاعلية. بتتنادى من خيط واحد (الخيط الرئيسي على أندرويد). */
class ThemeStore(initial: ThemeSnapshot) {
    var state: ThemeSnapshot = initial
        private set
    var version: Int = 0
        private set
    private val listeners = LinkedHashSet<(ThemeSnapshot) -> Unit>()
    val listenerCount: Int get() = listeners.size

    /** بيرجّع دالة إلغاء الاشتراك */
    fun subscribe(listener: (ThemeSnapshot) -> Unit): () -> Unit {
        listeners.add(listener)
        return { listeners.remove(listener) }
    }

    /** false = مفيش تغيير فمفيش إشعار */
    fun publish(next: ThemeSnapshot): Boolean {
        if (next == state) return false
        state = next
        val v = ++version
        for (l in ArrayList(listeners)) {
            if (v != version) break               // مستمع نشر تغيير أحدث: الباقيين خدوه خلاص
            if (l !in listeners) continue         // اتلغى وإحنا بنلف
            try { l(next) } catch (_: Exception) {}   // مستمع بايظ مايوقفش الباقي
        }
        return true
    }
}

/** Adapter للويب: نفس الرموز كمتغيرات CSS (لسه مش متوصل بأي WebView) */
object ThemeCss {
    private fun hex(c: Int) = "#" + (c and 0xFFFFFF).toString(16).padStart(6, '0')
    fun vars(c: ColorTokens): String = ":root{color-scheme:" + (if (c.light) "light" else "dark") +
        ";--joy-bg:" + hex(c.bg) + ";--joy-surface:" + hex(c.surface) + ";--joy-card:" + hex(c.card) +
        ";--joy-border:" + hex(c.border) + ";--joy-primary:" + hex(c.primary) + ";--joy-accent:" + hex(c.accent) +
        ";--joy-text:" + hex(c.text) + ";--joy-muted:" + hex(c.muted) + ";--joy-danger:" + hex(c.danger) +
        ";--joy-success:" + hex(c.success) + "}"
    /** سكريبت يحدّث المتغيرات من غير إعادة تحميل الصفحة */
    fun script(c: ColorTokens): String = "(function(){var s=document.getElementById('joy-theme');" +
        "if(!s){s=document.createElement('style');s.id='joy-theme';(document.head||document.documentElement).appendChild(s)}" +
        "s.textContent='" + vars(c) + "'})();"
}
