package com.watchbrowser

import android.app.Activity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object WebDataCleaner {
    fun clearCookiesAndSiteData(activity: Activity, controller: BrowserController) {
        controller.clearCookiesAndSiteData()
        controller.tabs.forEach { runCatching { it.session?.reload() } }
    }

    fun clearCache(controller: BrowserController) {
        controller.clearCache()
    }

    suspend fun clearDownloadRecords(container: AppContainer) = withContext(Dispatchers.IO) {
        runCatching { container.downloadDao.clear() }
    }

    fun clearPermissions(container: AppContainer) {
        container.permissions.clear()
    }

    fun clearEverything(
        activity: Activity,
        controller: BrowserController,
        container: AppContainer,
        selection: ClearSelection,
    ) {
        if (selection.cookies) clearCookiesAndSiteData(activity, controller)
        if (selection.cache) clearCache(controller)
        if (selection.permissions) {
            controller.clearSitePermissions()
            clearPermissions(container)
        }
    }
}

data class ClearSelection(
    val cookies: Boolean = false,
    val cache: Boolean = false,
    val history: Boolean = false,
    val permissions: Boolean = false,
    val downloads: Boolean = false,
) {
    val any: Boolean get() = cookies || cache || history || permissions || downloads
}
