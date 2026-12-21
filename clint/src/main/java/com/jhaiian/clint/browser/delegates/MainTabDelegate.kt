package com.jhaiian.clint.browser.delegates
import com.jhaiian.clint.browser.find.closeFindForTab
import com.jhaiian.clint.browser.MainActivity

import android.annotation.SuppressLint
import com.jhaiian.clint.tabs.BrowserTab
import com.jhaiian.clint.profiles.WebProfiles
import com.jhaiian.clint.tabs.InactiveTabsPolicy
import com.jhaiian.clint.tabs.SavedTab
import com.jhaiian.clint.tabs.TabGroupPrefs
import com.jhaiian.clint.tabs.TabSessionManager
import com.jhaiian.clint.tabs.TabThumbnailCache
import com.jhaiian.clint.browser.webview.ClintAutofill
import com.jhaiian.clint.browser.webview.ClintWebChromeClient
import com.jhaiian.clint.browser.webview.ClintWebViewClient
import com.jhaiian.clint.browser.home.isClintHomeUrl
import com.jhaiian.clint.quiver.engine.BlockedRequestCounter
import android.view.ViewGroup
import android.webkit.CookieManager
import androidx.lifecycle.Lifecycle
import com.jhaiian.clint.browser.webview.TabMediaControl
import com.jhaiian.clint.profiles.ActiveProfile
import java.util.UUID

internal const val PREF_REMEMBER_BROWSING_MODE = "remember_browsing_mode"
internal const val PREF_BACK_RETURN_HOME = "back_return_home"
internal const val PREF_LAST_BROWSING_MODE_INCOGNITO = "last_browsing_mode_incognito"

internal fun MainActivity.recordBrowsingMode() {
    if (isWebApp) return
    val tab = tabManager.activeTab ?: return
    if (!tabManager.isRegularTab(tab) || tab.shortcutId != null) return
    prefs.edit().putBoolean(PREF_LAST_BROWSING_MODE_INCOGNITO, tab.isIncognito).apply()
}

internal fun MainActivity.shouldReopenInIncognito(): Boolean =
    prefs.getBoolean(PREF_REMEMBER_BROWSING_MODE, false) &&
        prefs.getBoolean(PREF_LAST_BROWSING_MODE_INCOGNITO, false)

internal fun MainActivity.closeAllIncognitoTabs() {
    if (tabManager.activeTab?.isIncognito == true) {
        val target = tabManager.tabs
            .filter { !it.isIncognito && tabManager.isRegularTab(it) }
            .maxByOrNull { it.lastActiveAt }
        if (target != null) activateTab(target.id)
    }
    tabManager.tabs.filter { it.isIncognito }.map { it.id }.forEach { onTabClosed(it) }
    if (tabManager.activeTab?.isIncognito != false) switchToTabMode(false)
    onTabGroupsChanged()
    recordBrowsingMode()
    if (!lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) {
        tabManager.activeTab?.webView?.onPause()
    }
}

internal fun MainActivity.saveTabs(blocking: Boolean = false) {
    tabManager.touchActive()
    if (isWebApp) {
        webAppShortcutId?.let { persistShortcutTabsSession(it, async = false) }
        return
    }
    val activeTab = tabManager.activeTab
    val restoreActiveId = if (activeTab != null && tabManager.isGhostTab(activeTab)) {
        activeTab.previousTabId
    } else {
        null
    }
    val savedTabs = tabManager.tabs
        .filter { !it.isIncognito && tabManager.isRegularTab(it) }
        .mapIndexedNotNull { index, tab ->
            val url = tab.restorableUrl ?: return@mapIndexedNotNull null
            SavedTab(
                position = index,
                url = url,
                title = tab.title,
                isActive = if (restoreActiveId != null) tab.id == restoreActiveId else tab == tabManager.activeTab,
                tabId = tab.id,
                shortcutId = tab.shortcutId,
                lastActiveAt = tab.lastActiveAt,
                profileId = tab.profileId,
                groupId = tab.groupId,
                isPinned = tab.isPinned
            )
        }
    val savedGroupIds = savedTabs.mapNotNull { it.groupId }.toSet()
    val savedGroups = tabManager.groups.filter { !it.isIncognito && it.id in savedGroupIds }
    if (blocking) {
        TabSessionManager.save(this, savedTabs, savedGroups)
    } else {
        TabSessionManager.saveAsync(this, savedTabs, savedGroups)
    }
    persistAllShortcutTabGroups(async = !blocking)
}

internal fun MainActivity.discardSavedTabs() {
    if (isWebApp) return
    TabSessionManager.awaitPendingWrites()
    TabSessionManager.clear(this)
    TabThumbnailCache.pruneDisk(this, emptySet())
}

internal fun MainActivity.discardSavedTabsAsync() {
    if (isWebApp) return
    TabSessionManager.clearAsync(this)
    TabThumbnailCache.pruneDisk(this, emptySet())
}

internal fun MainActivity.restoreTabs(): Boolean {
    TabSessionManager.awaitPendingWrites()
    migrateTabsFromPrefsIfNeeded()
    val savedTabs = TabSessionManager.load(this).filter { it.shortcutId == null }
    if (savedTabs.isEmpty()) return false
    val activeIndex = savedTabs.indexOfFirst { it.isActive }.coerceAtLeast(0)
    val groupsEnabled = TabGroupPrefs.isEnabled(prefs)
    val referencedGroupIds = savedTabs.mapNotNull { it.groupId }.toSet()
    if (groupsEnabled) {
        TabSessionManager.loadGroups(this)
            .filter { it.id in referencedGroupIds }
            .forEach { tabManager.restoreGroup(it) }
    }
    // (v2134) لوج + حماية لكل تاب: أي تاب بيفشل مايوقّعش الاسترجاع كله، والسبب بيظهر في لوج الجلسة
    try { val rt = Runtime.getRuntime(); jlog("🧠 استرجاع التابات: " + savedTabs.size + " تاب · ذاكرة " + ((rt.totalMemory() - rt.freeMemory()) / 1048576) + "MB من " + (rt.maxMemory() / 1048576) + "MB") } catch (_: Throwable) {}
    var failedTabs = 0
    savedTabs.forEachIndexed { index, saved ->
        try {
            openNewTabSilent(saved.url, saved.tabId, saved.shortcutId, deferLoad = index != activeIndex, title = saved.title, profileId = saved.profileId, groupId = saved.groupId.takeIf { groupsEnabled }, isPinned = saved.isPinned)
        } catch (e: Throwable) {
            failedTabs++
            try { jlog("⚠ تاب ما اتفتحش: " + saved.url.take(60) + " · " + e.javaClass.simpleName + ": " + (e.message ?: "").take(80)) } catch (_: Throwable) {}
        }
    }
    if (failedTabs > 0) try { jlog("⚠ تابات فشلت في الاسترجاع: " + failedTabs + " من " + savedTabs.size) } catch (_: Throwable) {}
    if (tabManager.tabs.isEmpty()) return false
    tabManager.pruneEmptyGroups()
    val activeTabId = savedTabs[activeIndex].tabId
    tabManager.switchTo(tabManager.indexOf(activeTabId).coerceAtLeast(0))
    savedTabs.forEach { saved ->
        tabManager.find(saved.tabId)?.lastActiveAt = saved.lastActiveAt
    }
    attachActiveWebView()
    TabThumbnailCache.pruneDisk(this, savedTabs.map { it.tabId }.toSet())
    return true
}

internal fun MainActivity.closeInactiveTabs() {
    val setting = InactiveTabsPolicy.normalize(prefs.getString(InactiveTabsPolicy.PREF_DELETE_INACTIVE_TABS, null))
    if (setting == InactiveTabsPolicy.NEVER) return
    tabManager.touchActive()
    val activeId = tabManager.activeTab?.id ?: return
    val threshold = InactiveTabsPolicy.thresholdMillis(setting)
    val now = System.currentTimeMillis()
    val expired = tabManager.tabs.filter { tab ->
        tab.id != activeId &&
            tabManager.isRegularTab(tab) &&
            !tab.isPinned &&
            now - tab.lastActiveAt >= threshold
    }
    if (expired.isEmpty()) return
    recordClosedTabs(expired, now)
    discardTabs(expired)
    val activeIndex = tabManager.indexOf(activeId)
    if (activeIndex != -1) tabManager.activeIndex = activeIndex
    updateTabCount()
    saveTabs()
}

internal fun MainActivity.captureActiveTabThumbnail() {
    if (uiState.isHomePage) return
    val tab = tabManager.activeTab ?: return
    TabThumbnailCache.capture(tab.id, tab.webView, tab.isIncognito)
}

private fun MainActivity.migrateTabsFromPrefsIfNeeded() {
    if (!TabSessionManager.isEmpty(this)) return
    val savedUrls = prefs.getString("saved_tab_urls", null)
        ?.split("\n")
        ?.filter { it.isNotEmpty() }
        ?: return
    if (savedUrls.isEmpty()) return
    val activeIdx = prefs.getInt("saved_tab_active", 0).coerceIn(0, savedUrls.lastIndex)
    val migratedTabs = savedUrls.mapIndexed { index, url ->
        SavedTab(
            position = index,
            url = url,
            title = "",
            isActive = index == activeIdx,
            tabId = UUID.randomUUID().toString()
        )
    }
    TabSessionManager.save(this, migratedTabs)
    prefs.edit()
        .remove("saved_tab_urls")
        .remove("saved_tab_active")
        .apply()
}

@SuppressLint("SetJavaScriptEnabled")
internal fun MainActivity.openNewTabSilent(
    url: String,
    id: String = UUID.randomUUID().toString(),
    shortcutId: String? = null,
    deferLoad: Boolean = false,
    title: String? = null,
    profileId: String = WebProfiles.DEFAULT_ID,
    groupId: String? = null,
    isPinned: Boolean = false
) {
    val webView = createWebView(false, WebProfiles.resolve(this, profileId))
    val tab = BrowserTab(id = id, url = url, shortcutId = shortcutId, profileId = WebProfiles.profileOf(webView), groupId = groupId, isPinned = isPinned, webView = webView)
    if (!title.isNullOrBlank()) tab.title = title
    tabManager.add(tab)
    bindTab(tab)
    if (deferLoad) tab.pendingUrl = url else {
        prepareCacheForNavigation(tab, url)
        webView.loadUrl(url)
    }
}

internal fun MainActivity.openNewTabInBackground(url: String, openerTabId: String? = null): BrowserTab {
    val sourceTab = tabManager.find(openerTabId) ?: tabManager.activeTab
    val isIncognito = sourceTab?.isIncognito == true
    val sourceProfile = sourceTab?.takeIf { !it.isIncognito }?.profileId ?: tabManager.activeProfileId
    val webView = createWebView(isIncognito, WebProfiles.resolve(this, sourceProfile))
    val inheritedGroupId = sourceTab?.groupId
    val tab = BrowserTab(url = url, isIncognito = isIncognito, openerTabId = openerTabId, profileId = WebProfiles.profileOf(webView), groupId = inheritedGroupId, webView = webView)
    tabManager.addInBackground(tab)
    bindTab(tab)
    prepareCacheForNavigation(tab, url)
    webView.loadUrl(url)
    webView.onPause()
    updateTabCount()
    return tab
}

internal fun MainActivity.activeProfileId(): String = tabManager.activeProfileId

internal fun MainActivity.applyActiveProfile(profileId: String) {
    val resolved = WebProfiles.resolve(this, profileId)
    tabManager.activeProfileId = resolved
    ActiveProfile.set(this, resolved)
    uiState.profileRevision++
}

internal fun MainActivity.syncProfileToActiveTab(tab: BrowserTab) {
    if (tab.isIncognito || tabManager.effectiveShortcutId(tab) != null) return
    if (tab.profileId != tabManager.activeProfileId) applyActiveProfile(tab.profileId)
}

internal fun MainActivity.switchProfile(profileId: String) {
    val resolved = WebProfiles.resolve(this, profileId)
    val active = tabManager.activeTab
    if (active != null && !active.isIncognito && active.profileId == resolved) return
    captureActiveTabThumbnail()
    val index = tabManager.lastActiveTabIndexIn(resolved)
    if (!activateTab(index)) openNewTab(isIncognito = false, profileId = resolved)
    onTabGroupsChanged()
    if (uiState.tabStrip != null) refreshTabStrip()
    saveTabs()
}

internal fun MainActivity.openNewTab(isIncognito: Boolean, url: String = getHomepageUrl(isIncognito), openerTabId: String? = null, shortcutId: String? = null, previousTabId: String? = null, profileId: String? = null, groupId: String? = null, openedExternally: Boolean = false) {
    captureActiveTabThumbnail()
    val opener = tabManager.find(openerTabId)
    val resolvedGroupId = groupId ?: opener?.takeIf { it.isIncognito == isIncognito && shortcutId == null }?.groupId
    val requestedProfile = when {
        isIncognito -> WebProfiles.DEFAULT_ID
        profileId != null -> profileId
        else -> opener?.takeIf { !it.isIncognito }?.profileId ?: tabManager.activeProfileId
    }
    val resolvedProfile = WebProfiles.resolve(this, requestedProfile)
    val inShortcut = shortcutId != null || opener?.let { tabManager.effectiveShortcutId(it) } != null
    if (!isIncognito && !inShortcut && resolvedProfile != tabManager.activeProfileId) applyActiveProfile(resolvedProfile)
    val webView = createWebView(isIncognito, resolvedProfile)
    val tab = BrowserTab(isIncognito = isIncognito, openerTabId = openerTabId, shortcutId = shortcutId, previousTabId = previousTabId, profileId = WebProfiles.profileOf(webView), groupId = resolvedGroupId, openedExternally = openedExternally, webView = webView)
    val index = tabManager.add(tab)
    bindTab(tab)
    activateTab(index)
    loadUrl(url)
}

internal fun MainActivity.switchToTabMode(incognito: Boolean) {
    val index = tabManager.tabs.indexOfLast {
        it.isIncognito == incognito && tabManager.isRegularTab(it)
    }
    if (index == -1) {
        openNewTab(isIncognito = incognito)
        return
    }
    captureActiveTabThumbnail()
    activateTab(index)
}

internal fun MainActivity.attachActiveWebView() {
    val tab = tabManager.activeTab ?: return
    closeFindForTab(tab.webView)
    if (isVideoFullscreen() && fullscreenWebView != null && fullscreenWebView !== tab.webView) exitFullscreen()
    tab.lastActiveAt = System.currentTimeMillis()
    syncShortcutOverrides()
    ClintAutofill.cancel(this)
    if (tab.webView.parent !== webContainer) {
        (tab.webView.parent as? ViewGroup)?.removeView(tab.webView)
        webContainer.addView(tab.webView, ViewGroup.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.MATCH_PARENT
        ))
    }
    syncParkedMediaViews()
    desktopMode.cancelReload()
    syncDesktopModeForUrl(tab.pendingUrl ?: tab.webView.url ?: tab.url)
    applyWebTheme(tab)
    tab.pendingUrl?.let { pending ->
        tab.pendingUrl = null
        prepareCacheForNavigation(tab, pending)
        tab.webView.loadUrl(pending)
    }
    updateIncognitoState(tab.isIncognito)
    uiState.activeTabId = tab.id
    updateSwipeRefreshColors(tab.isIncognito)
    syncProfileToActiveTab(tab)
    updateTabCount()
    updateAddressBar(tab.webView.url ?: tab.url)
    uiState.activePage = tab.webView.pageState
    updateBookmarkIcon()
    BlockedRequestCounter.setActiveTab(tab.id)
    if (tab.isIncognito) {
        CookieManager.getInstance().setAcceptCookie(false)
    } else {
        val cookieManager = WebProfiles.cookieManagerFor(tab.webView)
        cookieManager.setAcceptCookie(true)
        cookieManager.setAcceptThirdPartyCookies(tab.webView, !prefs.getBoolean("block_third_party_cookies", true))
    }
    resetBars()
    attachScrollListener(tab.webView)
    injectScrollTracker(tab.webView)
    syncTabPlayback()
    refreshVideoCandidates(tab.webView)
}

internal fun MainActivity.syncTabPlayback() {
    val activeId = tabManager.activeTab?.id
    tabManager.tabs.forEach { tab ->
        if (tab.id == activeId) {
            tab.webView.onResume()
        } else if (tab.pendingUrl == null && !backgroundPlaybackTracker.isPlaying(tab.id)) {
            tab.webView.evaluateJavascript(TabMediaControl.PAUSE_SCRIPT, null)
            tab.webView.onPause()
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
internal fun MainActivity.openRefreshLinkTab(url: String) {
    captureActiveTabThumbnail()
    val webView = createWebView(false)
    val tab = BrowserTab(url = url, isRefreshLinkTab = true, webView = webView)
    val index = tabManager.add(tab)
    bindTab(tab)
    activateTab(index)
    loadUrl(url)
}

private fun MainActivity.bindTab(tab: BrowserTab) {
    if (desktopMode.enabled) addDesktopScript(tab)
    addAutoplayScript(tab)
    addSaveDataScript(tab)
    addDoNotTrackScript(tab)
    addDataSaverMediaScript(tab)
    addUserScripts(tab)
    addBackgroundPlaybackScript(tab)
    addVideoTakeoverScript(tab)
    val isActive = { tabManager.activeTab?.id == tab.id }
    tab.webView.webViewClient = ClintWebViewClient(
        prefs = prefs,
        isActive = isActive,
        onPageStartedCallback = { url -> if (isActive()) onPageStarted(url) },
        onPageFinishedCallback = { url -> if (isActive()) onPageFinished(url) },
        onTabUrlUpdatedCallback = { wv, url -> onTabUrlUpdated(wv, url) },
        onWebsiteBlockedCallback = { blockedUrl -> onWebsiteBlocked(blockedUrl, tab.url, tab.id) },
        onQuiverGuardDocumentBlocked = { blockedUrl -> onQuiverGuardDocumentBlocked(blockedUrl, tab.id) },
        getDesktopHeaders = { buildRequestHeaders() },
        getTabId = { tab.id },
        isIncognito = { tab.isIncognito },
        isCustomHttpAuthEnabled = { isCustomHttpAuthEnabled() },
        onHttpAuthRequest = { request -> onHttpAuthRequest(request) },
        isCustomSslWarningEnabled = { isCustomSslWarningEnabled() },
        onSslWarning = { request -> onSslWarningRequest(request) },
        onHttpsOnlyBlocked = { request -> onHttpsOnlyBlockedRequest(request) },
        onLeaveLinkScope = { url -> isActive() && openOutsideLinkScope(url, tab.profileId) },
        bypassWebsiteBlocker = { isActive() && shortcutBypassesWebsiteBlocker() }
    )
    tab.webView.webChromeClient = ClintWebChromeClient(
        isActive = isActive,
        onTitleChanged = { title ->
            tab.title = title
            if (isActive()) updateTabCount() else if (uiState.tabStrip != null) refreshTabStrip()
        },
        onUrlChanged = { url -> if (isActive()) updateAddressBar(url) },
        onFullscreenShow = { view, cb -> onShowCustomView(view, cb) },
        onFullscreenHide = { onPageFullscreenHidden() },
        onFileChooser = { callback, params -> onShowFileChooser(callback, params) },
        onWebPermissionRequest = { request -> onWebPermissionRequest(request, tab.isIncognito) },
        onGeolocationRequest = { origin, callback -> onWebGeolocationRequest(origin, tab.isIncognito, callback) },
        isCustomJsDialogsEnabled = { isCustomJsDialogsEnabled() },
        onJsDialog = { request -> onJsDialogRequest(request) },
        isFullscreenActive = { uiState.isFullscreen },
        onNewWindowRequest = { newUrl ->
            if (!(isActive() && openOutsideLinkScope(newUrl, tab.profileId))) showPopupAlertDialog(newUrl, tab.isIncognito, tab.id)
        }
    )
}

internal fun MainActivity.closePopupTabToOpener(tab: BrowserTab): Boolean {
    val openerId = tab.openerTabId ?: return false
    return closeTabAndSwitchTo(tab, openerId)
}

internal fun MainActivity.closeTabOnBack(tab: BrowserTab): Boolean =
    when (prefs.getString("back_close_tab", "opener") ?: "opener") {
        "never" -> false
        "any" -> closePopupTabToOpener(tab) || closeTabToLastUsed(tab)
        else -> closePopupTabToOpener(tab)
    }

internal fun MainActivity.returnHomeOnBack(tab: BrowserTab): Boolean {
    if (!prefs.getBoolean(PREF_BACK_RETURN_HOME, false)) return false
    if (tab.openedExternally || tab.isRefreshLinkTab || tabManager.effectiveShortcutId(tab) != null) return false
    val webView = tab.webView
    if (webView.returnedHomeOnBack) return false
    val current = webView.url
    if (current.isNullOrEmpty() || isClintHomeUrl(current)) return false
    val home = getHomepageUrl(tab.isIncognito)
    if (homepageKey(current) == homepageKey(home)) return false
    tab.url = home
    if (tabManager.activeTab?.id == tab.id) uiState.isHomePage = isClintHomeUrl(home)
    webView.loadUrlReplacingHistory(home)
    return true
}

private fun homepageKey(url: String): String =
    url.substringBefore('#').substringAfter("://").removePrefix("www.").trimEnd('/').lowercase()

private fun MainActivity.closeTabToLastUsed(tab: BrowserTab): Boolean {
    if (tab.isPinned || tab.isRefreshLinkTab) return false
    val shortcutId = tabManager.effectiveShortcutId(tab)
    val target = tabManager.tabs
        .filter {
            it.id != tab.id && !it.isRefreshLinkTab &&
                it.isIncognito == tab.isIncognito &&
                (tab.isIncognito || it.profileId == tab.profileId) &&
                tabManager.effectiveShortcutId(it) == shortcutId
        }
        .maxByOrNull { it.lastActiveAt } ?: return false
    return closeTabAndSwitchTo(tab, target.id)
}

private fun MainActivity.closeTabAndSwitchTo(tab: BrowserTab, targetId: String): Boolean {
    if (tabManager.find(targetId) == null || tabManager.find(tab.id) == null) return false
    discardTab(tab)
    return activateTab(targetId)
}

// ===== (v1997 — طلب علي) تحرير تابات المتصفح وهو مش ظاهر =====
/** تاب متوقف: بياناته + حالته (saveState) في الذاكرة، والـWebView بتاعه اتقفل وذاكرته اتحررت. */
internal class ParkedTab(
    val id: String, val url: String, val title: String, val index: Int,
    val isIncognito: Boolean, val profileId: String, val groupId: String?,
    val isPinned: Boolean, val shortcutId: String?, val lastActiveAt: Long,
    val state: android.os.Bundle?
)

private val parkedTabs = java.util.WeakHashMap<MainActivity, MutableList<ParkedTab>>()

/**
 * المتصفح بقى مش ظاهر (فتح فيديو / رجع للتطبيق): كل تاب **غير النشط** بنحفظ حالته بـ`saveState`
 * ونقفل الـWebView بتاعه — وكل WebView = محرك كروم كامل في الذاكرة. التاب النشط بيفضل عايش.
 * الرجوع للمتصفح بيرجّع كل التابات زي ما كانت (نفس الصفحة والتاريخ) — [unparkTabs].
 */
internal fun MainActivity.parkInactiveTabs() {
    try {
        if (isInPictureInPictureMode) return
        val live = tabManager.tabs
        if (live.size <= 2) return   // (v1998) أقل من 3 تابات: مفيش حاجة تستاهل المخاطرة
        val list = parkedTabs.getOrPut(this) { mutableListOf() }
        if (list.isNotEmpty()) return
        val activeId = tabManager.activeTab?.id
        // (v1998 — قرار علي) بنسيب **تابين** شغّالين: النشط + اللي قبله (آخر واحد اتستخدم)، ونوقف الباقي بس.
        val secondId = live.filter { it.id != activeId && !it.isRefreshLinkTab }.maxByOrNull { it.lastActiveAt }?.id
        val keep = ArrayList<BrowserTab>()
        live.forEachIndexed { i, t ->
            if (t.id == activeId || t.id == secondId || t.isRefreshLinkTab) { keep.add(t); return@forEachIndexed }
            val b = android.os.Bundle()
            try { t.webView.saveState(b) } catch (_: Throwable) {}
            list.add(ParkedTab(t.id, t.restorableUrl ?: t.url, t.title, i, t.isIncognito, t.profileId, t.groupId, t.isPinned, t.shortcutId, t.lastActiveAt, b))
            try { (t.webView.parent as? ViewGroup)?.removeView(t.webView) } catch (_: Throwable) {}
            try { t.webView.stopLoading() } catch (_: Throwable) {}
            try { t.webView.destroy() } catch (_: Throwable) {}
            jlog("🧠 تاب متوقف: " + t.id.take(8) + " · " + (t.restorableUrl ?: "").take(60))
        }
        if (list.isEmpty()) return
        live.clear(); live.addAll(keep)
        tabManager.activeIndex = keep.indexOfFirst { it.id == activeId }.coerceAtLeast(0)
        updateTabCount()
        jlog("🧠 المتصفح: وقفت " + list.size + " تاب · فضل " + keep.size + " شغّالين (النشط + اللي قبله)")
    } catch (_: Throwable) {}
}

/** (v2075) 🚨 الطوارئ: فضّي التابات المتوقفة في الذاكرة عشان ماترجعش لما ترجع للمتصفح */
internal fun MainActivity.dropParkedTabs() { try { parkedTabs.remove(this) } catch (_: Throwable) {} }

/** رجوع المتصفح: إعادة بناء التابات المتوقفة بنفس المكان، وبـ`restoreState` (الصفحة + تاريخ الرجوع/التقدم).
 *  لو الاسترجاع فشل لأي سبب: الصفحة بتتفتح من رابطها. */
internal fun MainActivity.unparkTabs() {
    val list = parkedTabs.remove(this) ?: return
    if (list.isEmpty()) return
    val activeId = tabManager.activeTab?.id
    var okCount = 0; var failCount = 0
    for (p in list.sortedBy { it.index }) {
        try {
            val wv = createWebView(p.isIncognito, WebProfiles.resolve(this, p.profileId))
            val tab = BrowserTab(id = p.id, title = p.title, url = p.url, isIncognito = p.isIncognito, shortcutId = p.shortcutId, profileId = p.profileId, groupId = p.groupId, isPinned = p.isPinned, webView = wv)
            tab.lastActiveAt = p.lastActiveAt
            tabManager.tabs.add(p.index.coerceIn(0, tabManager.tabs.size), tab)
            bindTab(tab)
            val restored = try { if (p.state != null) wv.restoreState(p.state) else null } catch (_: Throwable) { null }
            if (restored == null) wv.loadUrl(p.url)
            if (restored != null) okCount++ else failCount++
            jlog("🧠 تاب رجع: " + p.id.take(8) + " · restoreState=" + (if (restored != null) "نجح" else "فشل→فتحت الرابط") + " · " + p.url.take(60))
        } catch (e: Throwable) {
            failCount++
            jlog("🧠 تاب رجع بالفشل: " + p.id.take(8) + " · " + (e.javaClass.simpleName) + " → تاب جديد بالرابط")
            try { openNewTabSilent(url = p.url, id = p.id, title = p.title, profileId = p.profileId, groupId = p.groupId) } catch (_: Throwable) {}
        }
    }
    if (activeId != null) { val i = tabManager.indexOf(activeId); if (i >= 0) tabManager.activeIndex = i }
    updateTabCount()
    jlog("🧠 المتصفح: رجّعت " + list.size + " تاب · استرجاع كامل " + okCount + " · بالرابط " + failCount)
}

/** (v1998) لوج التابات المتوقفة — بيروح للوج البرنامج نفسه (📜) عشان اللوج الجاي يقول بالأرقام إيه اللي حصل */
private fun jlog(m: String) {
    try { com.jhaiian.clint.app.JoyHost.log?.invoke(m) } catch (_: Throwable) {}
}
