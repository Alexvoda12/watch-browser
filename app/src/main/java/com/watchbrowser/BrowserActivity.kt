package com.watchbrowser

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.os.PowerManager
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

open class BrowserActivity : ComponentActivity() {
    protected open val privateSession: Boolean = false
    lateinit var container: AppContainer
        private set
    private lateinit var sessionStore: SessionStore
    var controller: BrowserController? = null
        private set
    private var pendingFileCallback: ((Array<Uri>?) -> Unit)? = null
    private val powerManager: PowerManager? by lazy {
        getSystemService(PowerManager::class.java)
    }
    private var lastThermalStatus = PowerManager.THERMAL_STATUS_NONE
    private val thermalListener = PowerManager.OnThermalStatusChangedListener { status ->
        lastThermalStatus = status
        controller?.onThermalStatus(status)
    }

    private val filePicker = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val callback = pendingFileCallback
        pendingFileCallback = null
        if (callback == null) return@registerForActivityResult
        if (result.resultCode == RESULT_OK) {
            val uris = when {
                result.data?.clipData != null -> {
                    val clip = result.data!!.clipData!!
                    Array(clip.itemCount) { clip.getItemAt(it).uri }
                }
                result.data?.data != null -> arrayOf(result.data!!.data!!)
                else -> emptyArray()
            }
            callback(uris.takeIf { it.isNotEmpty() })
        } else {
            callback(null)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS)
        window.setBackgroundDrawableResource(android.R.color.black)
        enterImmersiveMode()
        lastThermalStatus = powerManager?.currentThermalStatus ?: PowerManager.THERMAL_STATUS_NONE
        runCatching { powerManager?.addThermalStatusListener(mainExecutor, thermalListener) }

        val app = application as WatchBrowserApp
        container = app.container
        sessionStore = SessionStore(this)
        if (privateSession) {
            container.downloads.cancelPrivateDownloads()
            controller = BrowserController(this, container, true, null)
            showRoot()
        } else {
            lifecycleScope.launch {
                val saved = withContext(Dispatchers.IO) { sessionStore.load() }
                if (isFinishing || isDestroyed) return@launch
                controller = BrowserController(this@BrowserActivity, container, false, saved)
                showRoot()
            }
        }
    }

    private fun showRoot() {
        val browser = controller ?: return
        browser.onThermalStatus(lastThermalStatus)
        setContent {
            WatchBrowserRoot(
                activity = this,
                controller = browser,
                container = container,
                isPrivate = privateSession,
            )
        }
    }

    private fun enterImmersiveMode() {
        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowInsetsControllerCompat(window, window.decorView).apply {
            hide(WindowInsetsCompat.Type.systemBars())
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) enterImmersiveMode()
    }

    override fun onResume() {
        super.onResume()
        enterImmersiveMode()
        if (!privateSession) {
            container.settings.refreshFromMirror()
        }
        lastThermalStatus = powerManager?.currentThermalStatus ?: PowerManager.THERMAL_STATUS_NONE
        controller?.onResume()
        controller?.onThermalStatus(lastThermalStatus)
    }

    override fun onPause() {
        super.onPause()
        controller?.onPause()
        if (!privateSession) {
            controller?.let { saveSession(it.snapshot()) }
        }
    }

    override fun onDestroy() {
        runCatching { powerManager?.removeThermalStatusListener(thermalListener) }
        val browser = controller
        browser?.destroy()
        controller = null
        val erasePrivate = privateSession && !isChangingConfigurations
        if (erasePrivate) {
            container.downloads.cancelPrivateDownloads()
            PrivateStorage.clearSession(application as WatchBrowserApp)
        }
        super.onDestroy()
        if (erasePrivate) {
            android.os.Process.killProcess(android.os.Process.myPid())
        }
    }

    fun saveSession(snapshot: SavedSession) {
        if (privateSession) return
        lifecycleScope.launch(Dispatchers.IO) {
            sessionStore.save(snapshot)
        }
    }

    fun startPrivateSession() {
        if (privateSession) return
        container.settings.flushMirror()
        startActivity(
            Intent(this, PrivateActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    }

    fun finishPrivateSession() {
        if (!privateSession) return
        finishAndRemoveTask()
    }

    fun finishBrowser() {
        if (privateSession) finishPrivateSession() else finish()
    }

    fun openExternalUrl(url: String): Boolean {
        val opened = BrowserController.openExternally(this, url)
        if (!opened) {
            val message = Strings(resolveLang(container.settings.state.value.language)).noAppForLink
            Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
        }
        return opened
    }

    fun openFileChooser(
        acceptTypes: Array<String>,
        callback: (Array<Uri>?) -> Unit,
    ): Boolean {
        pendingFileCallback?.invoke(null)
        pendingFileCallback = callback
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "*/*"
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            if (acceptTypes.isNotEmpty()) {
                val cleaned = acceptTypes.filter { it.isNotBlank() }
                if (cleaned.isNotEmpty()) putExtra(Intent.EXTRA_MIME_TYPES, cleaned.toTypedArray())
            }
        }
        return try {
            filePicker.launch(intent)
            true
        } catch (_: Exception) {
            pendingFileCallback = null
            callback(null)
            val message = Strings(resolveLang(container.settings.state.value.language)).filePickerUnavailable
            Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
            false
        }
    }

    fun ensureRuntimePermissionsForSite(resources: List<String>) {
        val needed = mutableSetOf<String>()
        resources.forEach { resource ->
            when {
                resource.contains("AUDIO_CAPTURE", true) -> needed += Manifest.permission.RECORD_AUDIO
                resource.contains("VIDEO_CAPTURE", true) -> needed += Manifest.permission.CAMERA
                resource == "geolocation" -> {
                    needed += Manifest.permission.ACCESS_FINE_LOCATION
                    needed += Manifest.permission.ACCESS_COARSE_LOCATION
                }
            }
        }
        val missing = needed.filter {
            ContextCompat.checkSelfPermission(this, it) != PackageManager.PERMISSION_GRANTED
        }
        if (missing.isNotEmpty()) {
            requestPermissions(missing.toTypedArray(), REQUEST_SITE_PERMISSIONS)
        }
    }

    companion object {
        private const val REQUEST_SITE_PERMISSIONS = 701
    }
}
