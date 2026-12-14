package com.jhaiian.clint.app

import android.app.Activity
import android.app.Application
import android.content.Context
import android.os.Bundle
import androidx.appcompat.app.AppCompatDelegate
import androidx.preference.PreferenceManager
import com.jhaiian.clint.browser.network.NetworkSwitchMonitor
import com.jhaiian.clint.downloads.ClintDownloadManager
import com.jhaiian.clint.privacy.PrivacyGuard
import com.jhaiian.clint.quiver.QuiverGuardAutoUpdater
import com.jhaiian.clint.settings.datasaver.DataSaverMode
import com.jhaiian.clint.ui.theme.AppearancePrefs
import com.jhaiian.clint.ui.theme.SystemDarkState
import com.jhaiian.clint.util.get
import com.jhaiian.clint.util.loadMeasurementSystemPreference
import com.jhaiian.clint.widget.DownloadsWidgetUpdater
import com.jhaiian.clint.widget.SearchWidgetUpdater
import java.lang.ref.WeakReference

/** (v1941) تهيئة Clint من داخل Application بتاع Joyboy (بدل ClintApplication). بتتنادى مرة واحدة من JoyApp.onCreate. */
object ClintHost {
    private var started = false
    private var cur: WeakReference<Activity>? = null
    val currentActivity: Activity? get() = cur?.get()

    @Synchronized
    fun init(app: Application) {
        if (started) return
        started = true
        applyNightMode(app)
        SystemDarkState.install(app)
        loadMeasurementSystemPreference(app)
        DataSaverMode.register(app)
        NetworkSwitchMonitor.register(app)
        PrivacyGuard.install(app)
        SearchWidgetUpdater.install(app)
        DownloadsWidgetUpdater.install(app)
        ClintDownloadManager.init(app)
        QuiverGuardAutoUpdater.schedule(app)
        app.registerActivityLifecycleCallbacks(object : Application.ActivityLifecycleCallbacks {
            override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) {}
            override fun onActivityStarted(activity: Activity) {}
            override fun onActivityResumed(activity: Activity) { cur = WeakReference(activity) }
            override fun onActivityPaused(activity: Activity) { if (cur?.get() === activity) cur = null }
            override fun onActivityStopped(activity: Activity) {}
            override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) {}
            override fun onActivityDestroyed(activity: Activity) { if (cur?.get() === activity) cur = null }
        })
    }

    fun applyNightMode(ctx: Context) {
        val prefs = PreferenceManager.getDefaultSharedPreferences(ctx)
        val theme = prefs[AppearancePrefs.THEME]
        AppCompatDelegate.setDefaultNightMode(
            when (theme) {
                "dark" -> AppCompatDelegate.MODE_NIGHT_YES
                "light" -> AppCompatDelegate.MODE_NIGHT_NO
                else -> AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM
            }
        )
    }
}
