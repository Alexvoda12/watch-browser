package com.watchbrowser

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.security.KeyStore
import java.util.Locale
import java.util.UUID
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

data class SavedPassword(
    val id: String,
    val host: String,
    val username: String,
    val password: String,
    val updatedAt: Long = System.currentTimeMillis(),
)

data class PasswordSavePrompt(
    val tabId: String,
    val host: String,
    val username: String,
    val password: String,
    val update: Boolean,
)

/**
 * Small local password manager. Entries are encrypted with a key that never leaves the
 * Android Keystore, so the JSON file on disk contains only ciphertext.
 */
class PasswordStore(context: Context) {
    private val file = File(context.applicationContext.filesDir, "saved_passwords.dat")
    private val lock = Any()
    private val _entries = MutableStateFlow(load())
    val entries: StateFlow<List<SavedPassword>> = _entries.asStateFlow()

    fun forHost(host: String): List<SavedPassword> {
        val clean = normalizeHost(host)
        if (clean.isBlank()) return emptyList()
        // Match the exact host only. A login saved for example.com must never be offered to
        // an attacker-controlled subdomain such as evil.example.com.
        return _entries.value
            .filter { it.host == clean }
            .sortedByDescending { it.updatedAt }
    }

    fun matches(host: String, username: String): SavedPassword? {
        val clean = normalizeHost(host)
        return _entries.value.firstOrNull {
            it.host == clean && it.username.equals(username.trim(), ignoreCase = true)
        }
    }

    /** Adds a login or replaces the existing login for the same host and username. */
    fun save(host: String, username: String, password: String): Boolean = synchronized(lock) {
        if (host.isBlank() || password.isEmpty()) return false
        val cleanHost = normalizeHost(host)
        val cleanUser = username.trim()
        val list = _entries.value.toMutableList()
        val index = list.indexOfFirst {
            it.host == cleanHost && it.username.equals(cleanUser, ignoreCase = true)
        }
        val entry = if (index >= 0) {
            list[index].copy(username = cleanUser, password = password, updatedAt = System.currentTimeMillis())
        } else {
            SavedPassword(
                id = UUID.randomUUID().toString(),
                host = cleanHost,
                username = cleanUser,
                password = password,
            )
        }
        if (index >= 0) list[index] = entry else list.add(entry)
        val sorted = list.sortedByDescending { it.updatedAt }
        if (!write(sorted)) return false
        _entries.value = sorted
        return true
    }

    fun remove(id: String): Boolean = synchronized(lock) {
        val next = _entries.value.filterNot { it.id == id }
        if (next.size == _entries.value.size) return true
        if (!write(next)) return false
        _entries.value = next
        true
    }

    fun clear(): Boolean = synchronized(lock) {
        if (!write(emptyList())) return false
        _entries.value = emptyList()
        true
    }

    fun markUsed(id: String) {
        val list = _entries.value
        val index = list.indexOfFirst { it.id == id }
        if (index < 0) return
        _entries.value = list.toMutableList().also {
            it[index] = it[index].copy(updatedAt = System.currentTimeMillis())
        }
    }

    private fun write(entries: List<SavedPassword>): Boolean = runCatching {
        val array = JSONArray()
        entries.forEach { entry ->
            array.put(
                JSONObject().apply {
                    put("id", entry.id)
                    put("host", entry.host)
                    put("username", entry.username)
                    put("password", entry.password)
                    put("updatedAt", entry.updatedAt)
                }
            )
        }
        val payload = JSONObject().apply {
            put("version", 1)
            put("entries", array)
        }
        val packed = encrypt(payload.toString().toByteArray(Charsets.UTF_8))
        val encoded = Base64.encodeToString(packed, Base64.NO_WRAP)
        val target = file
        val temp = File(target.parentFile, target.name + ".tmp")
        temp.writeText(encoded)
        if (!temp.renameTo(target)) {
            target.writeText(encoded)
            temp.delete()
        }
        true
    }.getOrElse {
        Log.e(TAG, "Could not store passwords", it)
        false
    }

    private fun load(): List<SavedPassword> {
        if (!file.exists()) return emptyList()
        return runCatching {
            val packed = Base64.decode(file.readText(), Base64.NO_WRAP)
            if (packed.size < 2) return emptyList()
            val ivLength = packed[0].toInt() and 0xFF
            if (ivLength <= 0 || packed.size <= 1 + ivLength) return emptyList()
            val iv = packed.copyOfRange(1, 1 + ivLength)
            val ciphertext = packed.copyOfRange(1 + ivLength, packed.size)
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, secretKey(), GCMParameterSpec(128, iv))
            val json = JSONObject(String(cipher.doFinal(ciphertext), Charsets.UTF_8))
            val array = json.optJSONArray("entries") ?: JSONArray()
            buildList {
                for (i in 0 until array.length()) {
                    val item = array.optJSONObject(i) ?: continue
                    val host = normalizeHost(item.optString("host", ""))
                    val password = item.optString("password", "")
                    if (host.isBlank() || password.isEmpty()) continue
                    add(
                        SavedPassword(
                            id = item.optString("id", UUID.randomUUID().toString()),
                            host = host,
                            username = item.optString("username", ""),
                            password = password,
                            updatedAt = item.optLong("updatedAt", 0L),
                        )
                    )
                }
            }.sortedByDescending { it.updatedAt }
        }.getOrElse {
            Log.e(TAG, "Could not read passwords", it)
            emptyList()
        }
    }

    private fun encrypt(plain: ByteArray): ByteArray {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, secretKey())
        val iv = cipher.iv
        val encrypted = cipher.doFinal(plain)
        return ByteArray(1 + iv.size + encrypted.size).also { out ->
            out[0] = iv.size.toByte()
            iv.copyInto(out, 1)
            encrypted.copyInto(out, 1 + iv.size)
        }
    }

    private fun secretKey(): SecretKey {
        val store = KeyStore.getInstance(KEYSTORE).apply { load(null) }
        (store.getEntry(KEY_ALIAS, null) as? KeyStore.SecretKeyEntry)?.secretKey?.let { return it }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE)
        generator.init(
            KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setRandomizedEncryptionRequired(true)
                .build()
        )
        return generator.generateKey()
    }

    companion object {
        private const val TAG = "WatchBrowserPasswords"
        private const val KEYSTORE = "AndroidKeyStore"
        private const val KEY_ALIAS = "watch_browser_passwords"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
    }
}

fun normalizeHost(host: String): String {
    val raw = host.trim().lowercase(Locale.ROOT)
    if (raw.isBlank()) return ""
    val parsed = runCatching { android.net.Uri.parse(if (raw.contains("://")) raw else "https://$raw") }.getOrNull()
    return (parsed?.host ?: raw).removePrefix("www.")
}
