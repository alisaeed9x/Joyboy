package com.jhaiian.clint.util

import android.content.Context
import androidx.work.Configuration
import androidx.work.WorkManager

/** (v2189) WorkManager ممكن يبقى مش متهيّأ (مهيّئ androidx.startup مش شغّال في النسخة) فـgetInstance بيوقّع التطبيق.
 *  كل النداءات بتعدّي من هنا، وJoyApp بينده ensure أول ما يفتح عشان الشغل المتجدول يلاقيه. */
object ClintWork {
    @JvmStatic fun ensure(context: Context) {
        synchronized(this) {
            if (WorkManager.isInitialized()) return
            try { WorkManager.initialize(context.applicationContext, Configuration.Builder().build()) }
            catch (_: IllegalStateException) {}   // اتهيّأ من مكان تاني في نفس اللحظة
        }
    }

    @JvmStatic fun get(context: Context): WorkManager {
        ensure(context)
        return WorkManager.getInstance(context.applicationContext)
    }
}
