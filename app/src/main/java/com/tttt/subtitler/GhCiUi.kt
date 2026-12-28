package com.tttt.subtitler
import android.app.Activity

/** (v2293) «مركز التحديث» بقى هو صفحة التحديث الجديدة (UpdPage) من أي مدخل. */
object GhCiUi {
    fun show(a: Activity) { Cfg.ensure(a); UpdPage.show(a) }
}
