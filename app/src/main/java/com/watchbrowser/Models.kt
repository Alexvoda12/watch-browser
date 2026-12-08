package com.watchbrowser

import android.net.Uri
import java.net.URLEncoder
import java.util.Locale

enum class SearchEngine(val key: String, val label: String, val searchUrl: String) {
    GOOGLE("google", "Google", "https://www.google.com/search?q=%s"),
    YANDEX("yandex", "Яндекс", "https://yandex.ru/search/?text=%s"),
    BING("bing", "Bing", "https://www.bing.com/search?q=%s"),
    DUCKDUCKGO("duckduckgo", "DuckDuckGo", "https://duckduckgo.com/?q=%s");

    fun queryUrl(query: String): String =
        searchUrl.format(Locale.ROOT, URLEncoder.encode(query, "UTF-8"))

    companion object {
        fun fromKey(key: String?): SearchEngine =
            entries.firstOrNull { it.key == key } ?: GOOGLE
    }
}

enum class ThemeId { BLACK_BLUE, ONE_UI }

enum class Language { SYSTEM, RU, EN }

enum class CookiePolicy { ALL, THIRD_PARTY, BLOCK_ALL }

enum class StartupMode { START_PAGE, LAST_PAGE }

enum class DownloadStatus { PENDING, RUNNING, PAUSED, DONE, ERROR, CANCELLED }

data class SettingsData(
    val searchEngine: SearchEngine = SearchEngine.GOOGLE,
    val homePage: String? = null,
    val startupMode: StartupMode = StartupMode.START_PAGE,
    /** 0 means fit-to-width, otherwise 50..200 */
    val pageScale: Int = 0,
    val desktopMode: Boolean = false,
    val adblock: Boolean = true,
    val cookiePolicy: CookiePolicy = CookiePolicy.ALL,
    val javaScript: Boolean = true,
    val blockPopups: Boolean = true,
    /** Disable multisample anti-aliasing and other GPU extras to reduce watch heating. */
    val powerSaving: Boolean = true,
    val theme: ThemeId = ThemeId.BLACK_BLUE,
    val language: Language = Language.SYSTEM,
    val desktopHosts: Set<String> = emptySet(),
    val desktopDisabledHosts: Set<String> = emptySet(),
    val adblockDisabledHosts: Set<String> = emptySet(),
    val version: Long = 0L,
) {
    companion object {
        val DEFAULT = SettingsData()
    }
}

data class UrlTarget(
    val url: String? = null,
    val query: String? = null,
) {
    companion object {
        private val SCHEME_RE = Regex("^[a-zA-Z][a-zA-Z0-9+.-]*:")
        private val DOMAIN_RE = Regex(
            "^([a-zA-Z0-9]([a-zA-Z0-9-]{0,61}[a-zA-Z0-9])?\\.)+[a-zA-Z]{2,63}(:\\d{1,5})?(/.*)?$"
        )

        fun resolve(input: String, engine: SearchEngine): UrlTarget {
            val text = input.trim()
            if (text.isEmpty()) return UrlTarget()
            if (SCHEME_RE.containsMatchIn(text)) {
                val scheme = text.substringBefore(':').lowercase(Locale.ROOT)
                return if (scheme == "http" || scheme == "https") {
                    UrlTarget(url = text)
                } else {
                    UrlTarget(url = text) // handled as unsupported/external by the caller
                }
            }
            val looksLikeHost = !text.contains(' ') && (
                DOMAIN_RE.matches(text) ||
                    (text.startsWith("localhost") && !text.contains(' '))
                )
            return if (looksLikeHost) {
                UrlTarget(url = "https://$text")
            } else {
                UrlTarget(query = text)
            }
        }
    }
}

fun hostOf(url: String?): String {
    if (url.isNullOrBlank()) return ""
    val h = runCatching { Uri.parse(url).host }.getOrNull()
    return (h ?: url).removePrefix("www.")
}

fun normalizeUrl(url: String): String {
    val parsed = runCatching { Uri.parse(url.trim()) }.getOrNull() ?: return url.trim().lowercase(Locale.ROOT)
    val scheme = parsed.scheme?.lowercase(Locale.ROOT) ?: "https"
    val host = parsed.host?.lowercase(Locale.ROOT)?.removePrefix("www.") ?: ""
    val path = (parsed.path ?: "/").let { if (it.length > 1) it.trimEnd('/') else it }
    val query = parsed.query?.let { "?$it" } ?: ""
    return "$scheme://$host$path$query"
}

fun isHttpUrl(url: String?): Boolean {
    if (url.isNullOrBlank()) return false
    val parsed = runCatching { Uri.parse(url) }.getOrNull() ?: return false
    val scheme = parsed.scheme?.lowercase(Locale.ROOT)
    return (scheme == "http" || scheme == "https") && !parsed.host.isNullOrBlank()
}

fun sanitizeFileName(raw: String): String {
    val base = raw.substringAfterLast('/').substringBefore('?').ifBlank { "file" }
    val cleaned = base.replace(Regex("[\\\\/:*?\"<>|\\u0000-\\u001F]"), "_").trim('.', ' ')
    return cleaned.take(180).ifBlank { "file" }
}

fun uniqueFileName(dir: java.io.File, wanted: String): String {
    val safe = sanitizeFileName(wanted)
    val dot = safe.lastIndexOf('.')
    val stem = if (dot > 0) safe.substring(0, dot) else safe
    val ext = if (dot > 0) safe.substring(dot) else ""
    var candidate = safe
    var n = 1
    while (java.io.File(dir, candidate).exists()) {
        candidate = "$stem ($n)$ext"
        n++
    }
    return candidate
}
