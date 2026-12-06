package com.watchbrowser

import android.app.Application
import android.os.Build
import java.io.File

class WatchBrowserApp : Application() {
    lateinit var container: AppContainer
        private set
    var isPrivateProcess: Boolean = false
        private set

    override fun onCreate() {
        super.onCreate()
        val processName = if (Build.VERSION.SDK_INT >= 28) Application.getProcessName() else ""
        isPrivateProcess = processName.endsWith(":private")
        if (isPrivateProcess) {
            // GeckoView's private profile must be empty before the runtime is created.
            PrivateStorage.wipePrivateWebData(this)
        }
        container = AppContainer(this, isPrivateProcess)
    }
}

object PrivateStorage {
    fun wipePrivateWebData(context: Application) {
        BrowserController.privateProfileRoot(context).deleteRecursively()
        File(context.cacheDir, "gecko_private").deleteRecursively()
        context.getExternalFilesDir(null)?.let { ext ->
            File(ext, "Download/private").deleteRecursively()
        }
        File(context.filesDir, "private_downloads").deleteRecursively()
    }

    fun clearSession(context: Application) {
        BrowserController.shutdownSharedRuntime()
        wipePrivateWebData(context)
    }
}
