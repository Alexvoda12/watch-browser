package com.watchbrowser

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.first
import org.json.JSONArray
import org.json.JSONObject

private val Context.sessionDataStore by preferencesDataStore(name = "browser_session")

class SessionStore(private val context: Context) {
    private val key = stringPreferencesKey("saved_session")

    suspend fun load(): SavedSession? {
        val raw = runCatching { context.sessionDataStore.data.first()[key] }.getOrNull() ?: return null
        return runCatching {
            val root = JSONObject(raw)
            val arr = root.optJSONArray("tabs") ?: return null
            val tabs = buildList {
                for (i in 0 until arr.length().coerceAtMost(5)) {
                    val item = arr.optJSONObject(i) ?: continue
                    val url = item.optString("url", "").takeIf { it.isNotBlank() }
                    add(
                        SavedTab(
                            url = url,
                            title = item.optString("title", ""),
                            favicon = item.optString("favicon", "").takeIf { it.isNotBlank() },
                            showStart = item.optBoolean("showStart", url == null),
                        )
                    )
                }
            }
            if (tabs.isEmpty()) null else SavedSession(
                tabs = tabs,
                activeIndex = root.optInt("active", 0).coerceIn(0, tabs.lastIndex),
            )
        }.getOrNull()
    }

    suspend fun save(session: SavedSession) {
        val root = JSONObject().apply {
            put("active", session.activeIndex)
            put("tabs", JSONArray().apply {
                session.tabs.take(5).forEach { tab ->
                    put(JSONObject().apply {
                        put("url", tab.url ?: "")
                        put("title", tab.title)
                        put("favicon", tab.favicon ?: "")
                        put("showStart", tab.showStart)
                    })
                }
            })
        }
        runCatching { context.sessionDataStore.edit { it[key] = root.toString() } }
    }
}
