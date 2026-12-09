package com.watchbrowser

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.net.Uri
import android.os.PowerManager
import android.os.SystemClock
import android.util.Log
import android.util.SparseArray
import android.view.InputDevice
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import org.mozilla.geckoview.AllowOrDeny
import org.mozilla.geckoview.Autofill
import org.mozilla.geckoview.ContentBlocking
import org.mozilla.geckoview.GeckoResult
import org.mozilla.geckoview.GeckoRuntime
import org.mozilla.geckoview.GeckoRuntimeSettings
import org.mozilla.geckoview.GeckoSession
import org.mozilla.geckoview.GeckoSessionSettings
import org.mozilla.geckoview.GeckoView
import org.mozilla.geckoview.StorageController
import org.mozilla.geckoview.WebRequestError
import java.io.File
import java.net.URLDecoder
import java.util.Locale
import java.util.UUID

enum class PageErrorKind { NO_INTERNET, LOAD_FAILED, SSL, STOPPED, CRASHED }

data class PageError(
    val kind: PageErrorKind,
    val url: String,
    val code: Int = 0,
)

data class SavedTab(
    val url: String?,
    val title: String,
    val favicon: String?,
    val showStart: Boolean,
)

data class SavedSession(
    val tabs: List<SavedTab>,
    val activeIndex: Int,
)

data class PendingDownload(
    val url: String,
    val fileName: String,
    val mimeType: String?,
    val contentLength: Long,
    val userAgent: String?,
    val cookies: String?,
    val isPrivate: Boolean,
    val isInsecure: Boolean,
)

data class LinkHit(
    val url: String,
    val likelyDownload: Boolean,
)

class SitePermissionPrompt(
    val origin: String,
    val resources: List<String>,
    private val responder: (Boolean) -> Unit,
) {
    val host: String = hostOf(origin)

    fun resolve(allow: Boolean) {
        responder(allow)
    }
}

class BrowserTab(
    val id: String = UUID.randomUUID().toString(),
) {
    var url by mutableStateOf<String?>(null)
    var title by mutableStateOf("")
    var favicon by mutableStateOf<String?>(null)
    var showStart by mutableStateOf(true)
    var hasPage by mutableStateOf(false)
    var loading by mutableStateOf(false)
    var progress by mutableStateOf(0)
    var canGoBack by mutableStateOf(false)
    var canGoForward by mutableStateOf(false)
    var error by mutableStateOf<PageError?>(null)
    var zoomPercent by mutableIntStateOf(100)
    var findQuery by mutableStateOf("")
    var findOrdinal by mutableIntStateOf(0)
    var findTotal by mutableIntStateOf(0)
    var startBehind = true
    var waitingForPopup = false
    var warnedHttp = false

    var session: GeckoSession? = null
    var geckoView: GeckoView? = null
    var loadedUrl: String? = null
    var stopRequested = false
    var autofillSession: Autofill.Session? = null
    var autofillNoticeAt = 0L
    // Set when Gecko tells us that the content process died. The Android view and the
    // GeckoSession cannot be reused after this point, so the tab is rebuilt on retry/resume.
    var sessionDead = false
}

class BrowserController(
    private val activity: Activity,
    private val container: AppContainer,
    val isPrivate: Boolean,
    initialSession: SavedSession?,
) {
    private val appContext = activity.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    var settings: SettingsData = container.settings.state.value
        private set
    private var thermalPressure = false

    val tabs = androidx.compose.runtime.mutableStateListOf<BrowserTab>()
    var activeId by mutableStateOf("")
        private set
    val activeTab: BrowserTab?
        get() = tabs.firstOrNull { it.id == activeId }

    var pendingPermission by mutableStateOf<SitePermissionPrompt?>(null)
        private set
    var pendingPasswordSave by mutableStateOf<PasswordSavePrompt?>(null)
        private set
    var sessionRevision by mutableIntStateOf(0)
        private set
    var resumed by mutableStateOf(true)
        private set

    var onToast: ((String) -> Unit)? = null
    var onDownloadRequest: ((PendingDownload) -> Unit)? = null
    var onExternalRequest: ((String) -> Unit)? = null
    var onLinkLongPress: ((LinkHit) -> Unit)? = null
    var onPrivateEmptied: (() -> Unit)? = null

    private var host: FrameLayout? = null

    init {
        val restored = initialSession?.tabs?.filter { it.url != null || !it.showStart }?.map { saved ->
            BrowserTab().apply {
                url = saved.url
                title = saved.title
                favicon = saved.favicon
                showStart = saved.showStart
                hasPage = saved.url != null
                startBehind = true
                zoomPercent = 100
            }
        }.orEmpty()

        if (restored.isNotEmpty()) {
            tabs.addAll(restored)
            val activeIndex = (initialSession?.activeIndex ?: 0).coerceIn(0, tabs.lastIndex)
            activeId = tabs[activeIndex].id
            if (settings.startupMode == StartupMode.START_PAGE) {
                tabs[activeIndex].showStart = true
            }
        } else {
            val tab = BrowserTab().apply {
                zoomPercent = 100
            }
            tabs.add(tab)
            activeId = tab.id
        }
        persist()
    }

    private fun strings(): Strings = Strings(resolveLang(settings.language))

    private fun runtime(): GeckoRuntime? {
        sharedRuntime?.let { return it }
        if (sharedRuntimeFailed) return null
        return try {
            val ctx: Context = if (isPrivate) {
                IsolatedProfileContext(appContext, privateProfileRoot(appContext))
            } else {
                appContext
            }
            val blocking = ContentBlocking.Settings.Builder()
                .cookieBehavior(cookieBehavior())
                .cookieBehaviorPrivateMode(cookieBehavior())
                .enhancedTrackingProtectionLevel(
                    if (settings.adblock) ContentBlocking.EtpLevel.STRICT
                    else ContentBlocking.EtpLevel.NONE
                )
                .safeBrowsing(ContentBlocking.SafeBrowsing.DEFAULT)
                .build()
            val runtimeSettings = GeckoRuntimeSettings.Builder()
                .aboutConfigEnabled(false)
                .displayDensityOverride(1.0f)
                .javaScriptEnabled(true)
                .forceUserScalableEnabled(true)
                // MSAA is expensive on a tiny wearable GPU. Power saving turns it off.
                .glMsaaLevel(if (settings.powerSaving) 0 else 4)
                .remoteDebuggingEnabled(false)
                .consoleOutput(false)
                .contentBlocking(blocking)
                .build()
            GeckoRuntime.create(ctx, runtimeSettings).also { sharedRuntime = it }
        } catch (t: Throwable) {
            Log.e(TAG, "GeckoRuntime initialization failed", t)
            sharedRuntimeFailed = true
            onToast?.invoke(strings().webViewCrashed)
            null
        }
    }

    private fun cookieBehavior(): Int = when (settings.cookiePolicy) {
        CookiePolicy.ALL -> ContentBlocking.CookieBehavior.ACCEPT_ALL
        CookiePolicy.THIRD_PARTY -> ContentBlocking.CookieBehavior.ACCEPT_FIRST_PARTY
        CookiePolicy.BLOCK_ALL -> ContentBlocking.CookieBehavior.ACCEPT_NONE
    }

    fun bindHost(newHost: FrameLayout) {
        host = newHost
        newHost.setBackgroundColor(android.graphics.Color.BLACK)
        refreshHost()
    }

    fun unbindHost(oldHost: FrameLayout) {
        if (host === oldHost) {
            oldHost.removeAllViews()
            host = null
            tabs.forEach { it.session?.setActive(false) }
        }
    }

    fun refreshHost() {
        val h = host ?: return
        h.removeAllViews()
        val tab = activeTab ?: return
        tabs.forEach { other ->
            if (other.id != tab.id) {
                other.session?.setActive(false)
                other.session?.setFocused(false)
            }
        }
        if (tab.showStart) {
            tab.session?.setActive(false)
            tab.session?.setFocused(false)
            return
        }
        val view = ensureView(tab) ?: return
        if (view.parent == null) {
            h.addView(
                view,
                FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
            )
        }
        tab.session?.setActive(true)
        tab.session?.setFocused(true)
    }

    fun currentPageHost(): String = hostOf(activeTab?.url)

    fun effectiveDesktop(host: String): Boolean {
        if (host.isBlank()) return settings.desktopMode
        return when {
            settings.desktopHosts.contains(host) -> true
            settings.desktopDisabledHosts.contains(host) -> false
            else -> settings.desktopMode
        }
    }

    fun effectiveAdblock(host: String): Boolean =
        settings.adblock && !settings.adblockDisabledHosts.contains(host)

    fun applySettings(newSettings: SettingsData) {
        val old = settings
        settings = newSettings
        applyCookiePolicy()
        sharedRuntime?.settings?.contentBlocking?.setEnhancedTrackingProtectionLevel(
            if (newSettings.adblock) ContentBlocking.EtpLevel.STRICT
            else ContentBlocking.EtpLevel.NONE
        )
        applyPowerSettings()
        tabs.forEach { tab ->
            tab.session?.let { configureSession(tab, it) }
        }
        val reloadNeeded =
            old.javaScript != newSettings.javaScript ||
                old.cookiePolicy != newSettings.cookiePolicy ||
                old.desktopMode != newSettings.desktopMode ||
                old.adblock != newSettings.adblock ||
                old.pageScale != newSettings.pageScale
        if (reloadNeeded) {
            activeTab?.takeIf { it.hasPage && !it.showStart && it.error == null }?.session?.reload()
        }
    }

    private fun applyCookiePolicy() {
        val cb = sharedRuntime?.settings?.contentBlocking ?: return
        cb.setCookieBehavior(cookieBehavior())
        cb.setCookieBehaviorPrivateMode(cookieBehavior())
    }

    private fun applyPowerSettings() {
        val msaa = if (settings.powerSaving || thermalPressure) 0 else 4
        runCatching { sharedRuntime?.settings?.setGlMsaaLevel(msaa) }
    }

    /**
     * Called from the activity's thermal listener. Moderate pressure disables MSAA; severe
     * pressure also stops an in-flight page load so the watch can cool. Autoplay is always
     * denied by the permission delegate, independent of this.
     */
    fun onThermalStatus(status: Int) {
        val pressure = status >= PowerManager.THERMAL_STATUS_MODERATE
        val changed = pressure != thermalPressure
        thermalPressure = pressure
        if (changed) {
            applyPowerSettings()
            onToast?.invoke(
                if (pressure) strings().thermalReduced else strings().thermalNormal
            )
        }
        if (status >= PowerManager.THERMAL_STATUS_SEVERE) {
            val tab = activeTab ?: return
            if (tab.loading) {
                tab.stopRequested = true
                tab.session?.stop()
                tab.loading = false
                tab.progress = 0
                onToast?.invoke(strings().thermalLoadPaused)
            }
        }
    }

    fun newTab(activate: Boolean = true): BrowserTab? {
        if (tabs.size >= limit()) {
            onToast?.invoke(strings().limitMessage(isPrivate))
            return null
        }
        val tab = BrowserTab().apply {
            zoomPercent = 100
        }
        tabs.add(tab)
        if (activate) selectTab(tab.id)
        persist()
        return tab
    }

    fun selectTab(id: String) {
        if (activeId == id) return
        activeTab?.session?.setActive(false)
        activeTab?.session?.setFocused(false)
        activeId = id
        refreshHost()
        persist()
    }

    fun navigate(tab: BrowserTab?, rawUrl: String) {
        val target = tab ?: activeTab ?: return
        if (!isHttpUrl(rawUrl)) {
            onToast?.invoke(strings().linkBlocked)
            return
        }
        val firstPage = !target.hasPage
        target.url = rawUrl
        target.error = null
        target.loading = true
        target.progress = 0
        target.showStart = false
        target.hasPage = true
        target.waitingForPopup = false
        target.startBehind = true
        target.stopRequested = false
        target.loadedUrl = rawUrl
        target.title = if (target.title.isBlank()) hostOf(rawUrl) else target.title
        // Gecko resets page scale on every top-level navigation. The configured page scale
        // (if any) is applied in onPageStop once the new document has been laid out.
        target.zoomPercent = 100
        val session = ensureSession(target)
        if (target.id == activeId) refreshHost()
        if (session == null) {
            target.error = PageError(PageErrorKind.CRASHED, rawUrl, 0)
            target.loading = false
            persist()
            return
        }
        session.loadUri(rawUrl)
        persist()
    }

    fun openInNewTab(rawUrl: String): Boolean {
        if (tabs.size >= limit()) {
            onToast?.invoke(strings().limitMessage(isPrivate))
            return false
        }
        val tab = BrowserTab().apply {
            url = rawUrl
            hasPage = true
            showStart = false
            title = hostOf(rawUrl)
            zoomPercent = 100
        }
        tabs.add(tab)
        selectTab(tab.id)
        navigate(tab, rawUrl)
        persist()
        return true
    }

    fun showStart(tab: BrowserTab? = activeTab) {
        val target = tabs.firstOrNull { it.id == tab?.id } ?: return
        target.showStart = true
        target.session?.setActive(false)
        host?.removeAllViews()
        persist()
    }

    fun showPage(tab: BrowserTab? = activeTab): Boolean {
        val target = tab ?: return false
        if (!target.hasPage) return false
        target.showStart = false
        if (target.id == activeId) refreshHost()
        persist()
        return true
    }

    fun closeTab(tab: BrowserTab?) {
        val target = tabs.firstOrNull { it.id == tab?.id } ?: return
        if (tabs.size == 1) {
            if (isPrivate) {
                onPrivateEmptied?.invoke()
            } else {
                destroyTab(target)
                tabs.remove(target)
                val newOne = BrowserTab().apply {
                    zoomPercent = 100
                }
                tabs.add(newOne)
                activeId = newOne.id
                refreshHost()
                persist()
            }
            return
        }
        val wasActive = activeId == target.id
        val index = tabs.indexOf(target)
        destroyTab(target)
        tabs.removeAt(index)
        if (wasActive) {
            activeId = tabs[(index).coerceAtMost(tabs.lastIndex)].id
            refreshHost()
        }
        persist()
    }

    fun closeActiveTab() = closeTab(activeTab)

    private fun destroyTab(tab: BrowserTab) {
        tab.geckoView?.let { view ->
            runCatching { view.releaseSession() }
            (view.parent as? ViewGroup)?.removeView(view)
        }
        tab.geckoView = null
        runCatching { tab.session?.close() }
        tab.session = null
        tab.loadedUrl = null
        tab.autofillSession = null
        if (pendingPasswordSave?.tabId == tab.id) pendingPasswordSave = null
    }

    private fun limit(): Int = if (isPrivate) 3 else 5

    fun reloadOrStop() {
        val tab = activeTab ?: return
        val session = tab.session
        if (session != null && tab.loading) {
            tab.stopRequested = true
            session.stop()
            tab.loading = false
            tab.progress = 0
            return
        }
        tab.error = null
        val current = tab.url ?: return
        if (!isHttpUrl(current)) return
        tab.loading = true
        tab.stopRequested = false
        tab.showStart = false
        if (session == null) {
            ensureView(tab)
            refreshHost()
            tab.session?.loadUri(current)
        } else {
            session.reload()
        }
    }

    fun goBackPage(): Boolean {
        val tab = activeTab ?: return false
        val session = tab.session ?: return false
        if (!tab.canGoBack) return false
        session.goBack()
        return true
    }

    fun goForwardPage(): Boolean {
        val tab = activeTab ?: return false
        val session = tab.session ?: return false
        if (!tab.canGoForward) return false
        session.goForward()
        return true
    }

    fun changeZoom(delta: Int, showToast: Boolean = true) {
        val tab = activeTab ?: return
        val previous = tab.zoomPercent
        val next = (previous + delta).coerceIn(50, 250)
        if (next == previous) return
        tab.zoomPercent = next
        pinchFactor(tab, next.toFloat() / previous.toFloat())
        if (showToast) onToast?.invoke(strings().zoomValue(next))
    }

    fun resetZoom() {
        val tab = activeTab ?: return
        tab.zoomPercent = 100
        tab.session?.reload()
        onToast?.invoke(strings().zoomValue(100))
    }

    private fun pinch(tab: BrowserTab, zoomIn: Boolean) =
        pinchFactor(tab, if (zoomIn) 1.12f else 1f / 1.12f)

    private fun pinchFactor(tab: BrowserTab, factor: Float) {
        if (factor <= 0f || kotlin.math.abs(factor - 1f) < 0.01f) return
        val view = tab.geckoView ?: return
        if (view.width <= 0 || view.height <= 0) {
            view.post { pinchFactor(tab, factor) }
            return
        }
        // The view is normally disabled while the control panel is open, but the zoom buttons
        // still need to deliver a synthetic pinch. Enable it only for the duration of the gesture.
        val wasEnabled = view.isEnabled
        if (!wasEnabled) view.isEnabled = true
        try {
        val cx = view.width / 2f
        val cy = view.height / 2f
        val startDistance = 100f
        val endDistance = (startDistance * factor).coerceIn(15f, 300f)
        val downTime = SystemClock.uptimeMillis()
        val times = 8

        fun event(action: Int, count: Int, d: Float, index: Int = 0): MotionEvent {
            val props = Array(count) { i ->
                MotionEvent.PointerProperties().apply {
                    id = i
                    toolType = MotionEvent.TOOL_TYPE_FINGER
                }
            }
            val coords = Array(count) { i ->
                val direction = if (i == 0) -1f else 1f
                MotionEvent.PointerCoords().apply {
                    x = cx + direction * d / 2f
                    y = cy
                    pressure = 1f
                    size = 1f
                }
            }
            return MotionEvent.obtain(
                downTime,
                SystemClock.uptimeMillis(),
                action,
                count,
                props,
                coords,
                0,
                0,
                1f,
                1f,
                0,
                0,
                InputDevice.SOURCE_TOUCHSCREEN,
                0
            )
        }

        view.dispatchTouchEvent(event(MotionEvent.ACTION_DOWN, 1, 0f))
        view.dispatchTouchEvent(
            event(
                MotionEvent.ACTION_POINTER_DOWN or (1 shl MotionEvent.ACTION_POINTER_INDEX_SHIFT),
                2,
                startDistance
            )
        )
        for (step in 1..times) {
            val d = startDistance + (endDistance - startDistance) * step / times
            view.dispatchTouchEvent(event(MotionEvent.ACTION_MOVE, 2, d))
        }
        view.dispatchTouchEvent(
            event(
                MotionEvent.ACTION_POINTER_UP or (1 shl MotionEvent.ACTION_POINTER_INDEX_SHIFT),
                2,
                endDistance
            )
        )
        view.dispatchTouchEvent(event(MotionEvent.ACTION_UP, 1, 0f))
        } finally {
            if (!wasEnabled) view.isEnabled = false
        }
    }

    private fun applyPageScale(tab: BrowserTab) {
        val desired = if (settings.pageScale > 0) settings.pageScale else 100
        if (desired == tab.zoomPercent) return
        val factor = desired.toFloat() / tab.zoomPercent.coerceAtLeast(1)
        tab.zoomPercent = desired
        tab.geckoView?.post { pinchFactor(tab, factor) }
    }

    fun toggleAdblockForCurrentSite(): Boolean {
        val host = currentPageHost()
        if (host.isBlank()) return false
        val currentlyEnabled = effectiveAdblock(host)
        container.settings.update { current ->
            if (currentlyEnabled) {
                current.copy(adblockDisabledHosts = current.adblockDisabledHosts + host)
            } else {
                current.copy(adblockDisabledHosts = current.adblockDisabledHosts - host)
            }
        }
        settings = container.settings.state.value
        onToast?.invoke(
            if (currentlyEnabled) strings().adblockDisabledHere else strings().adblockEnabledHere
        )
        activeTab?.let { tab ->
            tab.session?.let { configureSession(tab, it) }
            tab.session?.reload()
        }
        return !currentlyEnabled
    }

    fun toggleDesktopForCurrentSite(): Boolean {
        val host = currentPageHost()
        if (host.isBlank()) return false
        val currentlyDesktop = effectiveDesktop(host)
        container.settings.update { current ->
            if (currentlyDesktop) {
                current.copy(
                    desktopHosts = current.desktopHosts - host,
                    desktopDisabledHosts = current.desktopDisabledHosts + host,
                )
            } else {
                current.copy(
                    desktopHosts = current.desktopHosts + host,
                    desktopDisabledHosts = current.desktopDisabledHosts - host,
                )
            }
        }
        settings = container.settings.state.value
        activeTab?.let { tab ->
            tab.session?.let { configureSession(tab, it) }
            tab.session?.reload()
        }
        return !currentlyDesktop
    }

    fun reloadCurrent() {
        activeTab?.let { tab ->
            tab.error = null
            tab.session?.reload()
        }
    }

    fun retry() {
        val tab = activeTab ?: return
        val url = tab.url ?: return
        tab.error = null
        tab.loading = true
        tab.stopRequested = false
        if (tab.sessionDead || tab.session == null) {
            // A crashed/killed content process leaves the old GeckoSession unusable.
            // Recreate both the session and its GeckoView instead of calling loadUri on
            // a dead session (which used to leave the page permanently black).
            tab.sessionDead = true
            tab.loadedUrl = null
            tab.hasPage = true
            tab.showStart = false
            refreshHost()
            if (tab.session == null) {
                tab.loading = false
                if (host != null) {
                    tab.sessionDead = false
                    tab.error = PageError(PageErrorKind.CRASHED, url, 0)
                }
                persist()
            }
            return
        }
        tab.session?.loadUri(url)
    }

    fun findInPage(query: String) {
        val tab = activeTab ?: return
        tab.findQuery = query
        val finder = tab.session?.getFinder() ?: return
        finder.setDisplayFlags(GeckoSession.FINDER_DISPLAY_HIGHLIGHT_ALL)
        if (query.isBlank()) {
            finder.clear()
            tab.findTotal = 0
            tab.findOrdinal = 0
            return
        }
        finder.find(query, 0).accept({ result ->
            if (result != null) {
                tab.findOrdinal = result.current
                tab.findTotal = result.total
            }
        }, {})
    }

    fun findNext(forward: Boolean) {
        val tab = activeTab ?: return
        if (tab.findQuery.isBlank()) return
        val finder = tab.session?.getFinder() ?: return
        val flags = if (forward) GeckoSession.FINDER_FIND_FORWARD else GeckoSession.FINDER_FIND_BACKWARDS
        finder.find(tab.findQuery, flags).accept({ result ->
            if (result != null) {
                tab.findOrdinal = result.current
                tab.findTotal = result.total
            }
        }, {})
    }

    fun closeFind() {
        val tab = activeTab ?: return
        tab.findQuery = ""
        tab.findTotal = 0
        tab.findOrdinal = 0
        tab.session?.getFinder()?.clear()
    }

    fun resolvePermission(allow: Boolean) {
        val prompt = pendingPermission ?: return
        pendingPermission = null
        prompt.resources.forEach { resource ->
            container.permissions.remember(prompt.origin, resource, allow)
        }
        prompt.resolve(allow)
        if (allow) {
            (activity as? BrowserActivity)?.ensureRuntimePermissionsForSite(prompt.resources)
        }
    }

    fun permissionLabel(resource: String): String {
        val s = strings()
        return when {
            resource.contains("AUDIO_CAPTURE", true) -> s.permissionMicrophone
            resource.contains("VIDEO_CAPTURE", true) -> s.permissionCamera
            resource == "geolocation" -> s.permissionLocation
            resource == "notifications" -> s.permissionNotifications
            resource.contains("MIDI", true) -> "MIDI"
            else -> resource.substringAfterLast('.').replace('_', ' ').lowercase(Locale.ROOT)
        }
    }

    fun savePassword(prompt: PasswordSavePrompt) {
        val saved = container.passwords.save(prompt.host, prompt.username, prompt.password)
        if (pendingPasswordSave == prompt) pendingPasswordSave = null
        onToast?.invoke(
            when {
                !saved -> strings().passwordSaveFailed
                prompt.update -> strings().passwordUpdated
                else -> strings().passwordSaved
            }
        )
    }

    fun dismissPasswordSave() {
        pendingPasswordSave = null
    }

    fun snapshot(): SavedSession {
        val activeIndex = tabs.indexOfFirst { it.id == activeId }.coerceAtLeast(0)
        return SavedSession(
            tabs = tabs.map {
                SavedTab(
                    url = it.url,
                    title = it.title,
                    favicon = it.favicon,
                    showStart = it.showStart,
                )
            },
            activeIndex = activeIndex,
        )
    }

    fun onPause() {
        resumed = false
        // Stop page timers, media and compositing while the watch screen is off. This is the
        // most important battery safeguard for GeckoView on a small wearable.
        tabs.forEach { tab ->
            tab.geckoView?.isEnabled = false
            tab.session?.setActive(false)
            tab.session?.setFocused(false)
        }
    }

    fun onResume() {
        resumed = true
        val tab = activeTab ?: return
        if (tab.showStart) return
        if (tab.sessionDead) {
            // The OS may kill the Gecko content process while the watch is asleep.
            // Reload into a fresh session instead of leaving the user on a dead page.
            retry()
            return
        }
        if (tab.error == null) {
            tab.session?.setActive(true)
            tab.session?.setFocused(true)
        }
    }

    fun destroy() {
        tabs.forEach { destroyTab(it) }
        tabs.clear()
        pendingPermission = null
        host = null
    }

    fun persist() {
        sessionRevision++
    }

    fun clearCookiesAndSiteData() {
        val storage = sharedRuntime?.storageController ?: return
        storage.clearData(
            StorageController.ClearFlags.COOKIES or
                StorageController.ClearFlags.DOM_STORAGES or
                StorageController.ClearFlags.SITE_SETTINGS or
                StorageController.ClearFlags.AUTH_SESSIONS
        )
    }

    fun clearCache() {
        sharedRuntime?.storageController?.clearData(StorageController.ClearFlags.ALL_CACHES)
    }

    fun clearSitePermissions() {
        sharedRuntime?.storageController?.clearData(StorageController.ClearFlags.PERMISSIONS)
        container.permissions.clear()
    }

    private fun ensureSession(tab: BrowserTab): GeckoSession? {
        tab.session?.let { return it }
        val rt = runtime() ?: return null
        val session = GeckoSession(buildSessionSettings(tab))
        session.open(rt)
        tab.session = session
        wireDelegates(tab, session)
        return session
    }

    private fun ensureView(tab: BrowserTab): GeckoView? {
        if (tab.sessionDead) {
            val url = tab.url
            val hadPage = tab.hasPage && !tab.showStart
            destroyTab(tab)
            tab.sessionDead = false
            tab.error = null
            tab.loadedUrl = null
            tab.url = url
            tab.hasPage = hadPage
            tab.showStart = !hadPage
            tab.loading = hadPage
            tab.stopRequested = false
        }
        val session = ensureSession(tab) ?: return null
        var view = tab.geckoView
        if (view == null) {
            view = GeckoView(activity).apply {
                // GeckoView installs its own Android Autofill delegate by default, which would
                // replace our browser-level password manager. Keep that delegate ours.
                setAutofillEnabled(false)
                setBackgroundColor(android.graphics.Color.BLACK)
                overScrollMode = View.OVER_SCROLL_NEVER
                isVerticalScrollBarEnabled = false
                isHorizontalScrollBarEnabled = false
                layoutParams = FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
                setSession(session)
            }
            tab.geckoView = view
        }
        val url = tab.url
        if (tab.loadedUrl == null && tab.hasPage && !tab.showStart && isHttpUrl(url)) {
            tab.loadedUrl = url
            session.loadUri(url!!)
        }
        return view
    }

    private fun buildSessionSettings(tab: BrowserTab): GeckoSessionSettings {
        val host = hostOf(tab.url)
        val desktop = effectiveDesktop(host)
        return GeckoSessionSettings.Builder()
            .usePrivateMode(isPrivate)
            .contextId(if (isPrivate) "watchbrowser-private" else "watchbrowser-main")
            .allowJavascript(settings.javaScript)
            .userAgentMode(
                if (desktop) GeckoSessionSettings.USER_AGENT_MODE_DESKTOP
                else GeckoSessionSettings.USER_AGENT_MODE_MOBILE
            )
            .viewportMode(
                if (desktop) GeckoSessionSettings.VIEWPORT_MODE_DESKTOP
                else GeckoSessionSettings.VIEWPORT_MODE_MOBILE
            )
            .useTrackingProtection(effectiveAdblock(host))
            .suspendMediaWhenInactive(true)
            .displayMode(GeckoSessionSettings.DISPLAY_MODE_BROWSER)
            .build()
    }

    private fun configureSession(tab: BrowserTab, session: GeckoSession) {
        val host = hostOf(tab.url)
        val desktop = effectiveDesktop(host)
        session.settings.setAllowJavascript(settings.javaScript)
        session.settings.setUserAgentMode(
            if (desktop) GeckoSessionSettings.USER_AGENT_MODE_DESKTOP
            else GeckoSessionSettings.USER_AGENT_MODE_MOBILE
        )
        session.settings.setViewportMode(
            if (desktop) GeckoSessionSettings.VIEWPORT_MODE_DESKTOP
            else GeckoSessionSettings.VIEWPORT_MODE_MOBILE
        )
        session.settings.setUseTrackingProtection(effectiveAdblock(host))
    }

    private fun isLive(tab: BrowserTab, session: GeckoSession): Boolean =
        tab.session === session && tabs.any { it.id == tab.id }

    private fun collectAutofillNodes(root: Autofill.Node): List<Autofill.Node> {
        val result = ArrayList<Autofill.Node>()
        fun visit(node: Autofill.Node) {
            result.add(node)
            node.children.forEach(::visit)
        }
        visit(root)
        return result
    }

    private fun autofillValue(root: Autofill.Session, node: Autofill.Node): String =
        runCatching { root.dataFor(node).value?.toString().orEmpty() }.getOrDefault("")

    /**
     * Passwords are only offered on HTTPS and local development hosts. An HTTP page must never
     * receive a saved login, even if its host happens to match.
     */
    private fun secureLoginContext(tab: BrowserTab): Boolean {
        val url = tab.url ?: return false
        if (url.startsWith("https://", ignoreCase = true)) return true
        val host = normalizeHost(url)
        return host == "localhost" || host == "127.0.0.1" || host == "::1" || host.endsWith(".localhost")
    }

    private fun maybeAutofill(tab: BrowserTab, session: GeckoSession, focused: Autofill.Node) {
        if (isPrivate || !secureLoginContext(tab)) return
        if (focused.hint != Autofill.Hint.PASSWORD &&
            focused.hint != Autofill.Hint.USERNAME &&
            focused.hint != Autofill.Hint.EMAIL_ADDRESS
        ) return
        val host = normalizeHost(focused.domain).ifBlank { normalizeHost(tab.url.orEmpty()) }
        if (host.isBlank()) return
        val entry = container.passwords.forHost(host).firstOrNull() ?: return
        val autofill = tab.autofillSession ?: runCatching { session.autofillSession }.getOrNull() ?: return
        val nodes = collectAutofillNodes(autofill.root)
        val usernameNode = nodes.firstOrNull {
            it.hint == Autofill.Hint.USERNAME || it.hint == Autofill.Hint.EMAIL_ADDRESS
        }
        val passwordNode = nodes.firstOrNull { it.hint == Autofill.Hint.PASSWORD } ?: return
        if (autofillValue(autofill, passwordNode).isNotEmpty()) return
        val currentUsername = usernameNode?.let { autofillValue(autofill, it) }.orEmpty()
        if (currentUsername.isNotEmpty() &&
            !currentUsername.equals(entry.username, ignoreCase = true)
        ) return

        val values = SparseArray<CharSequence>()
        if (currentUsername.isEmpty() && usernameNode != null && entry.username.isNotEmpty()) {
            runCatching { autofill.dataFor(usernameNode).id }.getOrNull()?.let {
                values.put(it, entry.username)
            }
        }
        runCatching { autofill.dataFor(passwordNode).id }.getOrNull()?.let {
            values.put(it, entry.password)
        }
        if (values.size() == 0) return
        autofill.autofill(values)
        container.passwords.markUsed(entry.id)
        if (BuildConfig.DEBUG) Log.d(TAG, "autofill filled ${values.size()} field(s)")
        val now = SystemClock.uptimeMillis()
        if (now - tab.autofillNoticeAt > 8_000) {
            tab.autofillNoticeAt = now
            onToast?.invoke(strings().passwordFilled)
        }
    }

    private fun rememberLogin(
        tab: BrowserTab,
        session: GeckoSession,
        committedNode: Autofill.Node,
        committedData: Autofill.NodeData,
    ) {
        if (isPrivate || pendingPasswordSave != null || !secureLoginContext(tab)) return
        val autofill = tab.autofillSession ?: runCatching { session.autofillSession }.getOrNull() ?: return
        val nodes = collectAutofillNodes(autofill.root)
        val passwordNode = nodes.firstOrNull { it.hint == Autofill.Hint.PASSWORD } ?: return
        val password = autofillValue(autofill, passwordNode).ifBlank {
            if (committedNode.hint == Autofill.Hint.PASSWORD) committedData.value.orEmpty() else ""
        }
        if (password.isEmpty()) return
        val host = normalizeHost(committedNode.domain)
            .ifBlank { normalizeHost(passwordNode.domain) }
            .ifBlank { normalizeHost(tab.url.orEmpty()) }
        if (host.isBlank()) return
        val username = nodes.firstOrNull {
            it.hint == Autofill.Hint.USERNAME || it.hint == Autofill.Hint.EMAIL_ADDRESS
        }?.let { autofillValue(autofill, it) }.orEmpty()
        val existing = container.passwords.matches(host, username)
        if (existing?.password == password) return
        if (BuildConfig.DEBUG) Log.d(TAG, "login commit: host=$host hasUsername=${username.isNotBlank()}")
        pendingPasswordSave = PasswordSavePrompt(
            tabId = tab.id,
            host = host,
            username = username,
            password = password,
            update = existing != null,
        )
    }

    private fun wireDelegates(tab: BrowserTab, session: GeckoSession) {
        session.navigationDelegate = object : GeckoSession.NavigationDelegate {
            override fun onLocationChange(
                session: GeckoSession,
                url: String?,
                perms: MutableList<GeckoSession.PermissionDelegate.ContentPermission>,
                hasUserGesture: Boolean
            ) {
                if (!isLive(tab, session)) return
                if (!url.isNullOrBlank() && url.startsWith("http", true)) {
                    tab.url = url
                    tab.hasPage = true
                    tab.showStart = false
                    tab.loadedUrl = url
                }
                persist()
            }

            override fun onCanGoBack(session: GeckoSession, canGoBack: Boolean) {
                if (isLive(tab, session)) tab.canGoBack = canGoBack
            }

            override fun onCanGoForward(session: GeckoSession, canGoForward: Boolean) {
                if (isLive(tab, session)) tab.canGoForward = canGoForward
            }

            override fun onLoadRequest(
                session: GeckoSession,
                request: GeckoSession.NavigationDelegate.LoadRequest
            ): GeckoResult<AllowOrDeny> {
                if (!isLive(tab, session)) return GeckoResult.deny()
                val uri = request.uri
                if (uri == "about:blank" || isHttpUrl(uri)) return GeckoResult.allow()
                if (uri.startsWith("http", true)) return GeckoResult.allow()
                onExternalRequest?.invoke(uri)
                return GeckoResult.deny()
            }

            override fun onNewSession(
                session: GeckoSession,
                uri: String
            ): GeckoResult<GeckoSession>? {
                if (!isLive(tab, session)) return null
                if (!isHttpUrl(uri)) {
                    onExternalRequest?.invoke(uri)
                    return null
                }
                if (tabs.size >= limit()) {
                    onToast?.invoke(strings().limitMessage(isPrivate))
                    return null
                }
                val newTab = BrowserTab().apply {
                    url = uri
                    hasPage = true
                    showStart = false
                    loading = true
                    startBehind = true
                    title = hostOf(uri)
                    loadedUrl = uri
                    zoomPercent = 100
                }
                // GeckoView requires an unopened session here and will open it itself. We attach
                // the tab to our UI when the first page starts, after Gecko has opened it.
                val newSession = GeckoSession(buildSessionSettings(newTab))
                newTab.session = newSession
                wireDelegates(newTab, newSession)
                tabs.add(newTab)
                persist()
                return GeckoResult.fromValue(newSession)
            }

            override fun onLoadError(
                session: GeckoSession,
                uri: String?,
                error: WebRequestError
            ): GeckoResult<String> {
                if (isLive(tab, session)) {
                    val kind = when {
                        tab.stopRequested -> PageErrorKind.STOPPED
                        error.category == WebRequestError.ERROR_CATEGORY_SECURITY -> PageErrorKind.SSL
                        error.category == WebRequestError.ERROR_CATEGORY_NETWORK -> PageErrorKind.NO_INTERNET
                        else -> PageErrorKind.LOAD_FAILED
                    }
                    tab.error = PageError(kind, uri ?: tab.url.orEmpty(), error.code)
                    tab.loading = false
                    tab.progress = 0
                    persist()
                }
                return GeckoResult.fromValue("")
            }
        }

        session.progressDelegate = object : GeckoSession.ProgressDelegate {
            override fun onPageStart(session: GeckoSession, url: String) {
                if (!isLive(tab, session)) return
                tab.loading = true
                tab.progress = 0
                tab.error = null
                tab.stopRequested = false
                if (url.startsWith("http", true)) {
                    tab.url = url
                    tab.hasPage = true
                    tab.showStart = false
                    tab.loadedUrl = url
                    tab.zoomPercent = 100
                }
                if (tab.startBehind) {
                    tab.startBehind = false
                    selectTab(tab.id)
                }
                persist()
            }

            override fun onPageStop(session: GeckoSession, success: Boolean) {
                if (!isLive(tab, session)) return
                tab.loading = false
                tab.progress = 100
                if (!success && tab.error == null) {
                    tab.error = if (tab.stopRequested) {
                        PageError(PageErrorKind.STOPPED, tab.url.orEmpty(), 0)
                    } else {
                        PageError(PageErrorKind.LOAD_FAILED, tab.url.orEmpty(), 0)
                    }
                }
                if (success && tab.error == null) {
                    val url = tab.url
                    if (isHttpUrl(url)) {
                        val title = tab.title.ifBlank { hostOf(url) }
                        scope.launch {
                            runCatching { container.history.record(url!!, title, tab.favicon) }
                        }
                    }
                    applyPageScale(tab)
                }
                persist()
            }

            override fun onProgressChange(session: GeckoSession, progress: Int) {
                if (isLive(tab, session)) tab.progress = progress.coerceIn(0, 100)
            }

            override fun onSecurityChange(
                session: GeckoSession,
                securityInfo: GeckoSession.ProgressDelegate.SecurityInformation
            ) = Unit
        }

        session.contentDelegate = object : GeckoSession.ContentDelegate {
            override fun onTitleChange(session: GeckoSession, title: String?) {
                if (!isLive(tab, session)) return
                tab.title = title?.trim().orEmpty()
                persist()
            }

            override fun onExternalResponse(session: GeckoSession, response: org.mozilla.geckoview.WebResponse) {
                if (!isLive(tab, session)) return
                val url = response.uri
                if (!isHttpUrl(url)) return
                handleDownload(
                    tab = tab,
                    url = url,
                    userAgent = null,
                    contentDisposition = header(response.headers, "Content-Disposition"),
                    mimeType = header(response.headers, "Content-Type"),
                    contentLength = header(response.headers, "Content-Length")?.toLongOrNull() ?: -1,
                )
            }

            override fun onCrash(session: GeckoSession) {
                if (!isLive(tab, session)) return
                tab.sessionDead = true
                tab.error = PageError(PageErrorKind.CRASHED, tab.url.orEmpty(), 0)
                tab.loading = false
                persist()
            }

            override fun onKill(session: GeckoSession) {
                if (!isLive(tab, session)) return
                tab.sessionDead = true
                tab.error = PageError(PageErrorKind.CRASHED, tab.url.orEmpty(), 0)
                tab.loading = false
                persist()
            }

            override fun onContextMenu(
                session: GeckoSession,
                x: Int,
                y: Int,
                element: GeckoSession.ContentDelegate.ContextElement
            ) {
                if (!isLive(tab, session)) return
                val link = element.linkUri
                if (!link.isNullOrBlank() && isHttpUrl(link)) {
                    onLinkLongPress?.invoke(LinkHit(link, looksLikeDownload(link)))
                }
            }
        }

        session.autofillDelegate = object : Autofill.Delegate {
            override fun onSessionStart(session: GeckoSession) {
                if (!isLive(tab, session)) return
                tab.autofillSession = runCatching { session.autofillSession }.getOrNull()
                if (BuildConfig.DEBUG) Log.d(TAG, "autofill session start")
            }

            override fun onSessionCancel(session: GeckoSession) {
                if (!isLive(tab, session)) return
                tab.autofillSession = null
            }

            override fun onNodeFocus(
                session: GeckoSession,
                node: Autofill.Node,
                data: Autofill.NodeData
            ) {
                if (!isLive(tab, session)) return
                tab.autofillSession = runCatching { session.autofillSession }.getOrNull()
                if (BuildConfig.DEBUG) {
                    Log.d(TAG, "autofill focus hint=${node.hint} hasValue=${!data.value.isNullOrEmpty()}")
                }
                maybeAutofill(tab, session, node)
            }

            override fun onSessionCommit(
                session: GeckoSession,
                node: Autofill.Node,
                data: Autofill.NodeData
            ) {
                if (!isLive(tab, session)) return
                if (BuildConfig.DEBUG) {
                    Log.d(TAG, "autofill commit hint=${node.hint} hasValue=${!data.value.isNullOrEmpty()}")
                }
                rememberLogin(tab, session, node, data)
            }
        }

        session.permissionDelegate = object : GeckoSession.PermissionDelegate {
            override fun onContentPermissionRequest(
                session: GeckoSession,
                permission: GeckoSession.PermissionDelegate.ContentPermission
            ): GeckoResult<Int> {
                if (!isLive(tab, session)) {
                    return GeckoResult.fromValue(GeckoSession.PermissionDelegate.ContentPermission.VALUE_DENY)
                }
                // GeckoView 140: autoplay permissions are 4 (inaudible) and 5 (audible).
                // Automatic media is one of the biggest heat sources on a watch, so always
                // deny it. Tap-to-play still works normally.
                if (permission.permission == 4 || permission.permission == 5) {
                    return GeckoResult.fromValue(
                        GeckoSession.PermissionDelegate.ContentPermission.VALUE_DENY
                    )
                }
                val resource = permissionResource(permission.permission)
                val remembered = container.permissions.decision(permission.uri, resource)
                if (remembered != null) {
                    return GeckoResult.fromValue(
                        if (remembered) GeckoSession.PermissionDelegate.ContentPermission.VALUE_ALLOW
                        else GeckoSession.PermissionDelegate.ContentPermission.VALUE_DENY
                    )
                }
                val result = GeckoResult<Int>()
                pendingPermission = SitePermissionPrompt(permission.uri, listOf(resource)) { allow ->
                    result.complete(
                        if (allow) GeckoSession.PermissionDelegate.ContentPermission.VALUE_ALLOW
                        else GeckoSession.PermissionDelegate.ContentPermission.VALUE_DENY
                    )
                }
                return result
            }

            override fun onMediaPermissionRequest(
                session: GeckoSession,
                uri: String,
                video: Array<GeckoSession.PermissionDelegate.MediaSource>?,
                audio: Array<GeckoSession.PermissionDelegate.MediaSource>?,
                callback: GeckoSession.PermissionDelegate.MediaCallback
            ) {
                if (!isLive(tab, session)) {
                    callback.reject()
                    return
                }
                val resources = buildList {
                    if (!video.isNullOrEmpty()) add("VIDEO_CAPTURE")
                    if (!audio.isNullOrEmpty()) add("AUDIO_CAPTURE")
                }
                pendingPermission = SitePermissionPrompt(uri, resources) { allow ->
                    if (allow) callback.grant(video?.firstOrNull()?.id, audio?.firstOrNull()?.id)
                    else callback.reject()
                }
            }

            override fun onAndroidPermissionsRequest(
                session: GeckoSession,
                permissions: Array<String>?,
                callback: GeckoSession.PermissionDelegate.Callback
            ) {
                if (isLive(tab, session)) {
                    (activity as? BrowserActivity)?.ensureRuntimePermissionsForSite(
                        permissions?.toList().orEmpty()
                    )
                }
                callback.grant()
            }
        }

        session.promptDelegate = object : GeckoSession.PromptDelegate {
            override fun onFilePrompt(
                session: GeckoSession,
                prompt: GeckoSession.PromptDelegate.FilePrompt
            ): GeckoResult<GeckoSession.PromptDelegate.PromptResponse> {
                val result = GeckoResult<GeckoSession.PromptDelegate.PromptResponse>()
                val opened = (activity as? BrowserActivity)?.openFileChooser(prompt.mimeTypes ?: emptyArray()) { uris ->
                    if (uris != null && uris.isNotEmpty()) {
                        result.complete(prompt.confirm(activity, uris))
                    } else {
                        result.complete(prompt.dismiss())
                    }
                } ?: false
                if (!opened) result.complete(prompt.dismiss())
                return result
            }

            override fun onAlertPrompt(
                session: GeckoSession,
                prompt: GeckoSession.PromptDelegate.AlertPrompt
            ): GeckoResult<GeckoSession.PromptDelegate.PromptResponse> =
                GeckoResult.fromValue(prompt.dismiss())

            override fun onBeforeUnloadPrompt(
                session: GeckoSession,
                prompt: GeckoSession.PromptDelegate.BeforeUnloadPrompt
            ): GeckoResult<GeckoSession.PromptDelegate.PromptResponse> =
                GeckoResult.fromValue(prompt.confirm(AllowOrDeny.ALLOW))

            override fun onRepostConfirmPrompt(
                session: GeckoSession,
                prompt: GeckoSession.PromptDelegate.RepostConfirmPrompt
            ): GeckoResult<GeckoSession.PromptDelegate.PromptResponse> =
                GeckoResult.fromValue(prompt.confirm(AllowOrDeny.ALLOW))

            override fun onButtonPrompt(
                session: GeckoSession,
                prompt: GeckoSession.PromptDelegate.ButtonPrompt
            ): GeckoResult<GeckoSession.PromptDelegate.PromptResponse> =
                GeckoResult.fromValue(prompt.confirm(0))

            override fun onTextPrompt(
                session: GeckoSession,
                prompt: GeckoSession.PromptDelegate.TextPrompt
            ): GeckoResult<GeckoSession.PromptDelegate.PromptResponse> =
                GeckoResult.fromValue(prompt.confirm(prompt.defaultValue.orEmpty()))

            override fun onAuthPrompt(
                session: GeckoSession,
                prompt: GeckoSession.PromptDelegate.AuthPrompt
            ): GeckoResult<GeckoSession.PromptDelegate.PromptResponse> =
                GeckoResult.fromValue(prompt.dismiss())
        }
    }

    private fun permissionResource(permission: Int): String = when (permission) {
        GeckoSession.PermissionDelegate.PERMISSION_GEOLOCATION -> "geolocation"
        GeckoSession.PermissionDelegate.PERMISSION_DESKTOP_NOTIFICATION -> "notifications"
        GeckoSession.PermissionDelegate.PERMISSION_PERSISTENT_STORAGE -> "storage"
        GeckoSession.PermissionDelegate.PERMISSION_STORAGE_ACCESS -> "storage"
        GeckoSession.PermissionDelegate.PERMISSION_TRACKING -> "tracking"
        else -> "permission_$permission"
    }

    private fun header(headers: Map<String, String>, name: String): String? =
        headers.entries.firstOrNull { it.key.equals(name, true) }?.value

    fun handleDownload(
        tab: BrowserTab,
        url: String,
        userAgent: String?,
        contentDisposition: String?,
        mimeType: String?,
        contentLength: Long,
    ) {
        if (!isHttpUrl(url)) {
            onToast?.invoke(strings().downloadFailed)
            return
        }
        val fileName = fileNameFromDisposition(contentDisposition, url)
        onDownloadRequest?.invoke(
            PendingDownload(
                url = url,
                fileName = fileName,
                mimeType = mimeType,
                contentLength = contentLength,
                userAgent = userAgent,
                cookies = null,
                isPrivate = isPrivate,
                isInsecure = url.startsWith("http://", true),
            )
        )
    }

    fun requestDownloadForUrl(url: String) {
        val tab = activeTab ?: return
        handleDownload(
            tab = tab,
            url = url,
            userAgent = null,
            contentDisposition = null,
            mimeType = null,
            contentLength = -1,
        )
    }

    private fun fileNameFromDisposition(contentDisposition: String?, url: String): String {
        var name: String? = null
        if (!contentDisposition.isNullOrBlank()) {
            val star = Regex("filename\\*\\s*=\\s*(?:UTF-8|utf-8)''([^;]+)").find(contentDisposition)
            if (star != null) {
                name = runCatching { URLDecoder.decode(star.groupValues[1], "UTF-8") }.getOrNull()
            }
            if (name.isNullOrBlank()) {
                val plain = Regex("filename\\s*=\\s*\"?([^\";]+)\"?").find(contentDisposition)
                name = plain?.groupValues?.getOrNull(1)
            }
        }
        if (name.isNullOrBlank()) {
            name = runCatching { Uri.parse(url).lastPathSegment }.getOrNull()
        }
        return sanitizeFileName(name ?: "download")
    }

    private fun looksLikeDownload(url: String): Boolean {
        val path = runCatching { Uri.parse(url).path?.lowercase(Locale.ROOT) }.getOrNull() ?: return false
        return listOf(
            ".zip", ".apk", ".pdf", ".mp3", ".mp4", ".m4a", ".ogg", ".wav", ".png", ".jpg",
            ".jpeg", ".webp", ".gif", ".doc", ".docx", ".xls", ".xlsx", ".ppt", ".pptx", ".txt"
        ).any { path.endsWith(it) }
    }

    companion object {
        private const val TAG = "WatchBrowser"
        private var sharedRuntime: GeckoRuntime? = null
        private var sharedRuntimeFailed = false

        fun shutdownSharedRuntime() {
            runCatching { sharedRuntime?.shutdown() }
            sharedRuntime = null
            sharedRuntimeFailed = false
        }

        fun privateProfileRoot(context: Context): File = File(context.filesDir, "gecko_private")

        fun openExternally(activity: Activity, url: String): Boolean {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            return if (intent.resolveActivity(activity.packageManager) != null) {
                runCatching { activity.startActivity(intent) }.isSuccess
            } else {
                false
            }
        }
    }
}

/**
 * GeckoView keeps its profile under the application's data directories. The private browser
 * process gets a redirected set of directories so it can never reuse the normal profile.
 */
private class IsolatedProfileContext(
    base: Context,
    private val root: File,
) : ContextWrapper(base) {
    init {
        File(root, "files").mkdirs()
        File(root, "cache").mkdirs()
        File(root, "no_backup").mkdirs()
        File(root, "databases").mkdirs()
        File(root, "external").mkdirs()
    }

    // GeckoView stores the context it receives via getApplicationContext() in GeckoAppShell and
    // resolves its profile from that context. Returning the base Application would silently point
    // the private runtime at the normal profile, which then fails to lock and exits.
    override fun getApplicationContext(): Context = this

    override fun getDataDir(): File = root

    override fun getFilesDir(): File = File(root, "files").apply { mkdirs() }

    override fun getCacheDir(): File = File(root, "cache").apply { mkdirs() }

    override fun getNoBackupFilesDir(): File = File(root, "no_backup").apply { mkdirs() }

    override fun getDir(name: String, mode: Int): File =
        File(root, "app_$name").apply { mkdirs() }

    override fun getDatabasePath(name: String): File =
        File(File(root, "databases").apply { mkdirs() }, name)

    override fun getExternalFilesDir(type: String?): File =
        File(root, if (type.isNullOrBlank()) "external" else "external/$type").apply { mkdirs() }

    override fun getExternalCacheDir(): File = File(root, "external_cache").apply { mkdirs() }
}
