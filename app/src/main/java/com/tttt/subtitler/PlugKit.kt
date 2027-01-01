package com.tttt.subtitler

import android.app.Activity
import android.content.SharedPreferences
import android.view.View
import android.widget.EditText

/**
 * (v1532) أدوات عامة لمحركات «مفتاح/إعدادات بسيطة»: محايدة (مابتعرفش اسم أي محرك). كل محرك بيدّيها معرّفه وخاناته.
 * مفاتيح الإعداد بتتكتب في مساحة أسماء المحرك e.<id>.<name> بس. ما اتجرّبش على جهاز.
 */
class KitField(val name: String, val hint: String, val lines: Int = 1, val default: String = "")

/** مفاتيح المحرك: سطر لكل مفتاح، مخزّنة في e.<id>.<name> */
class KitKeys(private val cfg: EngineCfg, private val name: String = "keys") : EngineKeys {
    fun list(): List<String> = cfg.str(name, "").lines().map { it.trim() }.filter { it.length > 5 }.distinct()
    override fun all(): List<String> = list()
    override fun add(k: String): Boolean { if (has(k)) return false; cfg.put(name, (list() + k.trim()).joinToString("\n")); return true }
    override fun summary(): String = "مفاتيح: " + list().size
    private val rr = java.util.concurrent.atomic.AtomicInteger(0)
    /** مفتاح بالتناوب (round-robin) */
    fun next(): String? { val l = list(); if (l.isEmpty()) return null; return l[Math.floorMod(rr.getAndIncrement(), l.size)] }
}

/** شاشة إعدادات بسيطة: خانات نصية في مساحة المحرك + سطر شرح */
class KitSettings(val act: Activity, val ui: Ui, val th: Theme, private val cfg: EngineCfg, private val title: String, private val fields: List<KitField>, private val noteText: String) : EngineSettingsUi {
    private val inputs = fields.map { f -> ui.input(f.hint, cfg.str(f.name, f.default), f.lines) }
    override val modelSection: View = ui.section(title, false, ui.text(noteText, 12f, th.muted, false))
    override val keyTabViews: List<View> = listOf(ui.section(title, false, *inputs.toTypedArray<View>()))
    override fun save(e: SharedPreferences.Editor) { for ((i, f) in fields.withIndex()) e.putString(cfg.key(f.name), inputs[i].text.toString().trim()) }
    override fun refresh() {}
    override fun reload() { for ((i, f) in fields.withIndex()) inputs[i].setText(cfg.str(f.name, f.default)) }
}

/** نافذة طلب مفتاح بسيطة: بتطلب مفتاح واحد وتحفظه في مساحة المحرك */
object KitKeyAsk {
    fun ask(act: Activity, plug: EnginePlug, keys: KitKeys, help: String, onSaved: () -> Unit) {
        if (DeviceUi.isTv(act)) { Notice.show(act, "🔑 مفيش مفتاح — وصّل التلفزيون بالموبايل وادخل المفتاح فيه", 4500L); return }   // (v2153) المفتاح بيتدخل من الموبايل
        val th = Themes.current(); val ui = Ui(act, th)
        val et: EditText = ui.input(plug.keyHint, "", 1)
        GAlert(act).setTitle("🔑 " + plug.keysTitle).setMessage(help).setView(et)
            .setPositiveButton("حفظ") { _, _ -> val k = et.text.toString().trim(); if (k.length > 5) { keys.add(k); onSaved() } }
            .setNegativeButton("إلغاء", null).show()
    }
}

/** (v1548) سؤال «الموديل مش منزّل» الموحّد: رسالة واضحة + زرار بيفتح مركز الموديلات */
object KitModelAsk {
    /** (v1780) المتصل بيحط هنا اللي يتكمّل بعد التنزيل (مرة واحدة) */
    @Volatile var after: (() -> Unit)? = null
    /** (v1780 — قرار علي) تنزيل في المكان من غير مركز الموديلات: نافذة «مش متنزّلة» + زرار + دايرة % */
    fun ask(act: Activity, name: String, ids: List<String>): Boolean {
        val cont = after; after = null
        InPlaceDl.ask(act, name, ids.map { InPlaceDl.modelItem(it) }) { try { cont?.invoke() } catch (e: Throwable) { LogStore.err("KitModelAsk:after", e) } }
        return true
    }
}


/** (v1549) قسم إعدادات للمحركات المحلية (من غير مفاتيح): اختيارات المحرك المعلنة + زرار مركز الموديلات */
class KitLocalSettings(act: Activity, ui: Ui, th: Theme, plug: EnginePlug, title: String, noteText: String) : EngineSettingsUi {
    override val modelSection: android.view.View
    override val keyTabViews: List<android.view.View> = emptyList()
    init {
        val kids = ArrayList<android.view.View>()
        kids.add(ui.text(noteText, 12f, th.muted, false))
        val pc = EngineCfg(plug.id)   // (v1550) إصلاح ربط: الاختيارات بتتقري وتتكتب في مساحة المحرك صاحب القسم مش المحرك الحالي
        for (ch in plug.choices) {
            kids.add(ui.text(ch.title, 13f, th.text, true))
            kids.add(ui.chips(ch.labels, { ch.labels[pc.int(ch.key, ch.default).coerceIn(0, ch.labels.size - 1)] }) { n ->
                val i = ch.labels.indexOf(n); if (i >= 0) { pc.put(ch.key, i.toString()); Notice.show(act, ch.said[i], 2200L) }
            })
            if (ch.note.isNotBlank()) kids.add(ui.text(ch.note, 12f, th.muted, false))
        }
        kids.add(ui.button("⬇ مركز الموديلات") { ModelCenterUi(act, Ui(act, th), th).show() })
        modelSection = ui.section(title, false, *kids.toTypedArray())
    }
    override fun save(e: android.content.SharedPreferences.Editor) {}
    override fun refresh() {}
    override fun reload() {}
}
