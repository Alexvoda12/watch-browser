package com.watchbrowser

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.concurrent.atomic.AtomicLong

private val Context.browserSettingsDataStore by preferencesDataStore(name = "browser_settings")

interface SettingsStore {
    val state: StateFlow<SettingsData>
    fun update(transform: (SettingsData) -> SettingsData)
    fun refreshFromMirror() {}
    fun flushMirror() {}
}

private object SettingsKeys {
    val SEARCH = stringPreferencesKey("search_engine")
    val HOME = stringPreferencesKey("home_page")
    val STARTUP = stringPreferencesKey("startup")
    val PAGE_SCALE = intPreferencesKey("page_scale")
    val DESKTOP = booleanPreferencesKey("desktop")
    val ADBLOCK = booleanPreferencesKey("adblock")
    val COOKIES = stringPreferencesKey("cookies")
    val JAVASCRIPT = booleanPreferencesKey("javascript")
    val BLOCK_POPUPS = booleanPreferencesKey("block_popups")
    val POWER_SAVING = booleanPreferencesKey("power_saving")
    val THEME = stringPreferencesKey("theme")
    val LANGUAGE = stringPreferencesKey("language")
    val DESKTOP_HOSTS = stringSetPreferencesKey("desktop_hosts")
    val DESKTOP_DISABLED_HOSTS = stringSetPreferencesKey("desktop_disabled_hosts")
    val ADBLOCK_HOSTS = stringSetPreferencesKey("adblock_disabled_hosts")
    val VERSION = longPreferencesKey("settings_version")
}

class MainSettingsStore(context: Context) : SettingsStore {
    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val lock = Any()
    private val _state = MutableStateFlow(
        readSettingsMirror(appContext) ?: SettingsData.DEFAULT
    )
    override val state: StateFlow<SettingsData> = _state.asStateFlow()

    init {
        scope.launch {
            val fromDataStore = runCatching {
                appContext.browserSettingsDataStore.data.first().toSettings()
            }.getOrNull()
            val mirror = readSettingsMirror(appContext)
            val chosen = when {
                fromDataStore == null -> mirror ?: SettingsData.DEFAULT
                mirror != null && mirror.version > fromDataStore.version -> mirror
                else -> fromDataStore
            }
            _state.value = chosen
            if (fromDataStore == null || chosen.version > fromDataStore.version) {
                runCatching { appContext.browserSettingsDataStore.edit { it.writeSettings(chosen) } }
            }
            if (mirror == null || mirror.version != chosen.version) writeSettingsMirror(appContext, chosen)

            appContext.browserSettingsDataStore.data.collect { prefs ->
                val incoming = prefs.toSettings()
                val current = _state.value
                if (incoming.version > current.version) {
                    _state.value = incoming
                    writeSettingsMirror(appContext, incoming)
                }
            }
        }
    }

    override fun update(transform: (SettingsData) -> SettingsData) {
        synchronized(lock) {
            val current = _state.value
            var next = transform(current)
            next = next.copy(version = current.version + 1)
            _state.value = next
            writeSettingsMirror(appContext, next)
            scope.launch {
                runCatching {
                    appContext.browserSettingsDataStore.edit { prefs ->
                        prefs.writeSettings(next)
                    }
                }
            }
        }
    }

    override fun refreshFromMirror() {
        synchronized(lock) {
            val mirror = readSettingsMirror(appContext) ?: return
            val current = _state.value
            if (mirror.version > current.version) {
                _state.value = mirror
                writeSettingsMirror(appContext, mirror)
                scope.launch {
                    runCatching {
                        appContext.browserSettingsDataStore.edit { it.writeSettings(mirror) }
                    }
                }
            }
        }
    }

    override fun flushMirror() {
        writeSettingsMirror(appContext, _state.value)
    }
}

class PrivateSettingsStore(context: Context) : SettingsStore {
    private val appContext = context.applicationContext
    private val lock = Any()
    private val _state = MutableStateFlow(
        readSettingsMirror(appContext) ?: SettingsData.DEFAULT
    )
    override val state: StateFlow<SettingsData> = _state.asStateFlow()

    override fun update(transform: (SettingsData) -> SettingsData) {
        synchronized(lock) {
            val next = transform(_state.value).copy(version = _state.value.version + 1)
            _state.value = next
            writeSettingsMirror(appContext, next)
        }
    }

    override fun refreshFromMirror() {
        synchronized(lock) {
            val mirror = readSettingsMirror(appContext) ?: return
            if (mirror.version > _state.value.version) _state.value = mirror
        }
    }

    override fun flushMirror() {
        writeSettingsMirror(appContext, _state.value)
    }
}

private fun Preferences.toSettings(): SettingsData {
    val d = SettingsData.DEFAULT
    return SettingsData(
        searchEngine = SearchEngine.fromKey(this[SettingsKeys.SEARCH]),
        homePage = this[SettingsKeys.HOME]?.takeIf { it.isNotBlank() },
        startupMode = runCatching {
            StartupMode.valueOf(this[SettingsKeys.STARTUP] ?: d.startupMode.name)
        }.getOrDefault(d.startupMode),
        pageScale = this[SettingsKeys.PAGE_SCALE] ?: d.pageScale,
        desktopMode = this[SettingsKeys.DESKTOP] ?: d.desktopMode,
        adblock = this[SettingsKeys.ADBLOCK] ?: d.adblock,
        cookiePolicy = runCatching {
            CookiePolicy.valueOf(this[SettingsKeys.COOKIES] ?: d.cookiePolicy.name)
        }.getOrDefault(d.cookiePolicy),
        javaScript = this[SettingsKeys.JAVASCRIPT] ?: d.javaScript,
        blockPopups = this[SettingsKeys.BLOCK_POPUPS] ?: d.blockPopups,
        powerSaving = this[SettingsKeys.POWER_SAVING] ?: d.powerSaving,
        theme = runCatching {
            ThemeId.valueOf(this[SettingsKeys.THEME] ?: d.theme.name)
        }.getOrDefault(d.theme),
        language = runCatching {
            Language.valueOf(this[SettingsKeys.LANGUAGE] ?: d.language.name)
        }.getOrDefault(d.language),
        desktopHosts = this[SettingsKeys.DESKTOP_HOSTS] ?: emptySet(),
        desktopDisabledHosts = this[SettingsKeys.DESKTOP_DISABLED_HOSTS] ?: emptySet(),
        adblockDisabledHosts = this[SettingsKeys.ADBLOCK_HOSTS] ?: emptySet(),
        version = this[SettingsKeys.VERSION] ?: 0L,
    )
}

private fun androidx.datastore.preferences.core.MutablePreferences.writeSettings(s: SettingsData) {
    this[SettingsKeys.SEARCH] = s.searchEngine.key
    s.homePage?.let { this[SettingsKeys.HOME] = it } ?: remove(SettingsKeys.HOME)
    this[SettingsKeys.STARTUP] = s.startupMode.name
    this[SettingsKeys.PAGE_SCALE] = s.pageScale
    this[SettingsKeys.DESKTOP] = s.desktopMode
    this[SettingsKeys.ADBLOCK] = s.adblock
    this[SettingsKeys.COOKIES] = s.cookiePolicy.name
    this[SettingsKeys.JAVASCRIPT] = s.javaScript
    this[SettingsKeys.BLOCK_POPUPS] = s.blockPopups
    this[SettingsKeys.POWER_SAVING] = s.powerSaving
    this[SettingsKeys.THEME] = s.theme.name
    this[SettingsKeys.LANGUAGE] = s.language.name
    this[SettingsKeys.DESKTOP_HOSTS] = s.desktopHosts
    this[SettingsKeys.DESKTOP_DISABLED_HOSTS] = s.desktopDisabledHosts
    this[SettingsKeys.ADBLOCK_HOSTS] = s.adblockDisabledHosts
    this[SettingsKeys.VERSION] = s.version
}

private val MIRROR_LOCK = Any()

private fun mirrorFile(context: Context): File = File(context.filesDir, "settings_mirror.json")

fun readSettingsMirror(context: Context): SettingsData? = synchronized(MIRROR_LOCK) {
    val file = mirrorFile(context)
    if (!file.exists()) return null
    runCatching {
        val json = JSONObject(file.readText())
        SettingsData(
            searchEngine = SearchEngine.fromKey(json.optString("searchEngine", SearchEngine.GOOGLE.key)),
            homePage = json.optString("homePage", "").takeIf { it.isNotBlank() },
            startupMode = runCatching {
                StartupMode.valueOf(json.optString("startupMode", StartupMode.START_PAGE.name))
            }.getOrDefault(StartupMode.START_PAGE),
            pageScale = json.optInt("pageScale", 0).coerceIn(0, 200),
            desktopMode = json.optBoolean("desktopMode", false),
            adblock = json.optBoolean("adblock", true),
            cookiePolicy = runCatching {
                CookiePolicy.valueOf(json.optString("cookiePolicy", CookiePolicy.ALL.name))
            }.getOrDefault(CookiePolicy.ALL),
            javaScript = json.optBoolean("javaScript", true),
            blockPopups = json.optBoolean("blockPopups", true),
            powerSaving = json.optBoolean("powerSaving", true),
            theme = runCatching {
                ThemeId.valueOf(json.optString("theme", ThemeId.BLACK_BLUE.name))
            }.getOrDefault(ThemeId.BLACK_BLUE),
            language = runCatching {
                Language.valueOf(json.optString("language", Language.SYSTEM.name))
            }.getOrDefault(Language.SYSTEM),
            desktopHosts = json.optJSONArray("desktopHosts").toStringSet(),
            desktopDisabledHosts = json.optJSONArray("desktopDisabledHosts").toStringSet(),
            adblockDisabledHosts = json.optJSONArray("adblockDisabledHosts").toStringSet(),
            version = json.optLong("version", 0L),
        )
    }.getOrNull()
}

fun writeSettingsMirror(context: Context, settings: SettingsData) = synchronized(MIRROR_LOCK) {
    runCatching {
        val json = JSONObject().apply {
            put("searchEngine", settings.searchEngine.key)
            put("homePage", settings.homePage ?: "")
            put("startupMode", settings.startupMode.name)
            put("pageScale", settings.pageScale)
            put("desktopMode", settings.desktopMode)
            put("adblock", settings.adblock)
            put("cookiePolicy", settings.cookiePolicy.name)
            put("javaScript", settings.javaScript)
            put("blockPopups", settings.blockPopups)
            put("powerSaving", settings.powerSaving)
            put("theme", settings.theme.name)
            put("language", settings.language.name)
            put("desktopHosts", JSONArray(settings.desktopHosts.toList()))
            put("desktopDisabledHosts", JSONArray(settings.desktopDisabledHosts.toList()))
            put("adblockDisabledHosts", JSONArray(settings.adblockDisabledHosts.toList()))
            put("version", settings.version)
        }
        val target = mirrorFile(context)
        val temp = File(target.parentFile, target.name + ".tmp")
        temp.writeText(json.toString())
        if (!temp.renameTo(target)) {
            target.writeText(json.toString())
            temp.delete()
        }
    }
}

private fun JSONArray?.toStringSet(): Set<String> {
    if (this == null) return emptySet()
    val out = mutableSetOf<String>()
    for (i in 0 until length()) {
        val value = optString(i, "")
        if (value.isNotBlank()) out += value
    }
    return out
}

class AppContainer(context: Context, val isPrivate: Boolean) {
    val database: AppDatabase = AppDatabase.create(context.applicationContext)
    val bookmarks = BookmarkRepository(database.bookmarks())
    val history = HistoryRepository(database.history())
    val downloadDao = database.downloads()
    val downloads = DownloadStore(context.applicationContext, downloadDao, isPrivate)
    val settings: SettingsStore =
        if (isPrivate) PrivateSettingsStore(context) else MainSettingsStore(context)
    val permissions = PermissionStore(context, ephemeral = isPrivate)
    /** Never used by the private browser; it keeps saved logins out of private sessions. */
    val passwords = PasswordStore(context.applicationContext)
}
