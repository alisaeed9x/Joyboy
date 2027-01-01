package com.liskovsoft.youtubeapi.app

import com.liskovsoft.youtubeapi.app.potokennp2.PoTokenProviderImpl

/**
 * (v1997 — Joyboy) مدخل عام لطبقة التطبيق: الحاجات دي كانت `internal` في الموديول فالتطبيق ماكانش يقدر يناديها.
 *  - [releasePoToken]: تحرير محرك الـBotGuard (WebView) عند ضغط الذاكرة.
 *  - [warmNet]: بناء عميل OkHttp بتاع InnerTube في الخلفية بدل ما يتبني على المين ثريد وقت فتح فيديو.
 */
object YtMemoryBridge {
    @JvmStatic
    fun releasePoToken() {
        try { PoTokenProviderImpl.releaseGenerator() } catch (_: Throwable) {}
    }

    @JvmStatic
    fun warmNet() {
        try { com.liskovsoft.googlecommon.common.helpers.RetrofitOkHttpHelper.client } catch (_: Throwable) {}
    }
}
