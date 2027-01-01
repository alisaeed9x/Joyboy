import com.tttt.subtitler.*

private var passed = 0
private var failed = 0
private fun check(name: String, ok: Boolean) { if (ok) passed++ else { failed++; println("FAIL: $name") } }

fun main() {
    val dark = ColorTokens(0xFF000000.toInt(), 0xFF171717.toInt(), 0xFF222222.toInt(), 0xFF38332D.toInt(), 0xFFE9D9BE.toInt(),
        0xFFC9AE82.toInt(), 0xFFF4EFE6.toInt(), 0xFFB8B1A6.toInt(), 0xFFD9806E.toInt(), 0xFF8FBF9F.toInt(), false)
    val a = ThemeSnapshot(dark)
    val b = ThemeSnapshot(dark.copy(primary = 0xFF59B7D9.toInt()))
    val c = ThemeSnapshot(dark.copy(primary = 0xFFE084AC.toInt()))

    val s = ThemeStore(a)
    val seen = ArrayList<Int>()
    val off = s.subscribe { seen.add(it.colors.primary) }
    check("same snapshot is silent", !s.publish(ThemeSnapshot(dark.copy())) && seen.isEmpty() && s.version == 0)
    check("change notifies once", s.publish(b) && seen == listOf(b.colors.primary) && s.version == 1)
    off(); s.publish(c)
    check("unsubscribe stops updates", seen.size == 1 && s.listenerCount == 0)

    val s2 = ThemeStore(a); var reached = false
    s2.subscribe { throw IllegalStateException("x") }; s2.subscribe { reached = true }
    s2.publish(b)
    check("broken listener does not block others", reached)

    val s3 = ThemeStore(a); val last = ArrayList<Int>()
    s3.subscribe { if (it == b) s3.publish(c) }
    s3.subscribe { last.add(it.colors.primary) }
    s3.publish(b)
    check("nested publish never delivers a stale theme", last == listOf(c.colors.primary) && s3.state == c)

    val s4 = ThemeStore(a); var second = 0; var off2: () -> Unit = {}
    s4.subscribe { off2() }; off2 = s4.subscribe { second++ }
    s4.publish(b)
    check("listener removed during notify is skipped", second == 0)

    val s5 = ThemeStore(a); var n = 0
    repeat(1000) { val o = s5.subscribe { n++ }; o() }
    repeat(100) { s5.publish(if (it % 2 == 0) b else c) }
    check("no leftover listeners after churn", s5.listenerCount == 0 && n == 0 && s5.version == 100)

    check("role match", ColorRole.match(dark.muted, dark) == ColorRole.MUTED && ColorRole.match(0xFFFFFFFF.toInt(), dark) == null)
    check("role follows new theme", ColorRole.PRIMARY.of(b.colors) == 0xFF59B7D9.toInt())
    val same = dark.copy(accent = dark.muted)
    check("ambiguous colour prefers muted", ColorRole.match(same.muted, same) == ColorRole.MUTED)

    val css = ThemeCss.vars(dark)
    check("css vars", css.contains("--joy-bg:#000000;") && css.contains("--joy-primary:#e9d9be;") && css.contains("color-scheme:dark"))
    check("css script", ThemeCss.script(dark).let { it.startsWith("(function(){") && it.count { ch -> ch == '\'' } % 2 == 0 })

    println("passed=$passed failed=$failed")
    if (failed > 0) kotlin.system.exitProcess(1)
}
