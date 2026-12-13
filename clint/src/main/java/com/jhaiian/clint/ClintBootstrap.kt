package com.jhaiian.clint

import android.app.Application
import com.jhaiian.clint.browser.network.NetworkSwitchMonitor
import com.jhaiian.clint.settings.datasaver.DataSaverMode
import com.jhaiian.clint.ui.theme.SystemDarkState
import com.jhaiian.clint.util.loadMeasurementSystemPreference

/** (v1912) تهيئة Clint من JoyApp (ClintApplication مابيشتغلش). القفل/PrivacyGuard متساب: القفل هيبقى بتاع Joyboy */
object ClintBootstrap {
    fun init(app: Application) {
        runCatching { SystemDarkState.install(app) }
        runCatching { loadMeasurementSystemPreference(app) }
        runCatching { DataSaverMode.register(app) }
        runCatching { NetworkSwitchMonitor.register(app) }
    }
}
