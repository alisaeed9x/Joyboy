package com.tttt.subtitler

import android.view.View

/**
 * (v1902) حركة القوايم المنسدلة: القوايم اللي بتفتح بـPopupMenu كانت بتظهر فجأة.
 * أندرويد مش بيدي الـView بتاع القايمة بشكل عام، فبنوصله بالانعكاس (best effort):
 * لو الطريقة اتغيّرت في إصدار أندرويد، القايمة بتفتح عادي زي الأول — بس من غير حركة.
 * كل حاجة في try/catch، ومفيش أي مسار بيقدر يفشّل الفتح نفسه.
 */
object MenuFx {

    fun show(m: android.widget.PopupMenu) {
        try { m.show() } catch (_: Throwable) { return }
        animate(m)
    }

    fun show(m: androidx.appcompat.widget.PopupMenu) {
        try { m.show() } catch (_: Throwable) { return }
        animate(m)
    }

    private fun animate(menu: Any) {
        try {
            val helper = field(menu, "mPopup") ?: return
            val popup = call(helper, "getPopup") ?: helper
            val lv = (call(popup, "getListView") as? View) ?: (call(popup, "getMenuView") as? View) ?: return
            lv.post { try { Motion.popIn(lv, true) } catch (_: Throwable) {} }
        } catch (_: Throwable) {}
    }

    private fun field(o: Any, name: String): Any? = try {
        val f = o.javaClass.getDeclaredField(name)
        f.isAccessible = true
        f.get(o)
    } catch (_: Throwable) { null }

    private fun call(o: Any, name: String): Any? = try {
        val m = o.javaClass.getMethod(name)
        m.isAccessible = true
        m.invoke(o)
    } catch (_: Throwable) { null }
}
