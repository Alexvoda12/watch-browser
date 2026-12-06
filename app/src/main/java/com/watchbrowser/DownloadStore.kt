package com.watchbrowser

import android.app.DownloadManager
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Environment
import android.webkit.MimeTypeMap
import androidx.core.content.FileProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import java.io.File

class DownloadStore(
    private val context: Context,
    private val dao: DownloadDao,
    val isPrivate: Boolean,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val _records = MutableStateFlow<List<DownloadEntity>>(emptyList())
    val records: StateFlow<List<DownloadEntity>> = _records.asStateFlow()

    init {
        if (!isPrivate) {
            scope.launch {
                dao.observeAll().collect { _records.value = it }
            }
        }
    }

    @Synchronized
    fun canAddDownload(): Boolean {
        val active = runBlocking(Dispatchers.IO) {
            val candidates = if (isPrivate) {
                _records.value.filter { isActiveStatus(it.status) }
            } else {
                runCatching { dao.active() }.getOrDefault(emptyList())
            }
            var count = 0
            candidates.forEach { record ->
                val dmStatus = queryManagerStatus(record.systemId)
                if (dmStatus == null) {
                    runCatching { updateRecord(record, DownloadStatus.ERROR) }
                } else {
                    val status = mapManagerStatus(dmStatus)
                    if (status.name != record.status) {
                        runCatching { updateRecord(record, status) }
                    }
                    if (isActiveStatus(status.name)) count++
                }
            }
            count
        }
        return active < 2
    }

    @Synchronized
    fun enqueue(request: PendingDownload): Boolean {
        if (!canAddDownload()) return false
        val manager = context.getSystemService(DownloadManager::class.java) ?: return false
        val baseDir = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: return false
        val relativeDir = if (isPrivate) "private" else ""
        val targetDir = if (relativeDir.isBlank()) baseDir else File(baseDir, relativeDir)
        if (!targetDir.exists() && !targetDir.mkdirs()) return false
        val safeName = uniqueFileName(targetDir, request.fileName)
        val localFile = File(targetDir, safeName)
        val subPath = if (relativeDir.isBlank()) safeName else "$relativeDir/$safeName"

        val downloadRequest = DownloadManager.Request(Uri.parse(request.url)).apply {
            setTitle(safeName)
            setDescription(hostOf(request.url))
            setNotificationVisibility(
                if (isPrivate) DownloadManager.Request.VISIBILITY_HIDDEN
                else DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED
            )
            setAllowedOverMetered(true)
            setAllowedOverRoaming(true)
            setDestinationInExternalFilesDir(context, Environment.DIRECTORY_DOWNLOADS, subPath)
            request.mimeType?.takeIf { it.isNotBlank() }?.let(::setMimeType)
            request.userAgent?.takeIf { it.isNotBlank() }?.let { addRequestHeader("User-Agent", it) }
            request.cookies?.takeIf { it.isNotBlank() }?.let { addRequestHeader("Cookie", it) }
        }
        val systemId = runCatching { manager.enqueue(downloadRequest) }.getOrNull() ?: return false
        val record = DownloadEntity(
            systemId = systemId,
            url = request.url,
            fileName = safeName,
            mimeType = request.mimeType,
            totalBytes = request.contentLength.coerceAtLeast(-1),
            downloadedBytes = 0,
            status = DownloadStatus.PENDING.name,
            localPath = localFile.absolutePath,
            isPrivate = isPrivate,
            createdAt = System.currentTimeMillis(),
        )
        if (isPrivate) {
            _records.value = listOf(record) + _records.value
        } else {
            runBlocking(Dispatchers.IO) { runCatching { dao.insert(record) } }
        }
        return true
    }

    private fun isActiveStatus(status: String): Boolean =
        status == DownloadStatus.PENDING.name ||
            status == DownloadStatus.RUNNING.name ||
            status == DownloadStatus.PAUSED.name

    private fun queryManagerStatus(systemId: Long): Int? {
        if (systemId < 0) return null
        val manager = context.getSystemService(DownloadManager::class.java) ?: return null
        val cursor = runCatching {
            manager.query(DownloadManager.Query().setFilterById(systemId))
        }.getOrNull() ?: return null
        return cursor.use {
            if (!it.moveToFirst()) null
            else it.getInt(it.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS))
        }
    }

    private fun mapManagerStatus(dmStatus: Int): DownloadStatus = when (dmStatus) {
        DownloadManager.STATUS_SUCCESSFUL -> DownloadStatus.DONE
        DownloadManager.STATUS_FAILED -> DownloadStatus.ERROR
        DownloadManager.STATUS_PAUSED -> DownloadStatus.PAUSED
        DownloadManager.STATUS_RUNNING,
        DownloadManager.STATUS_PENDING -> DownloadStatus.RUNNING
        else -> DownloadStatus.PENDING
    }

    private suspend fun updateRecord(record: DownloadEntity, status: DownloadStatus) {
        val updated = record.copy(status = status.name)
        if (isPrivate) {
            _records.value = _records.value.map { if (it.id == record.id) updated else it }
        } else {
            dao.update(updated)
        }
    }

    suspend fun refresh() = withContext(Dispatchers.IO) {
        val manager = context.getSystemService(DownloadManager::class.java) ?: return@withContext
        val current = _records.value
        if (current.isEmpty()) return@withContext
        val changed = mutableListOf<DownloadEntity>()
        for (record in current) {
            if (record.systemId < 0) continue
            val projection = arrayOf(
                DownloadManager.COLUMN_STATUS,
                DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR,
                DownloadManager.COLUMN_TOTAL_SIZE_BYTES,
            )
            val cursor = runCatching {
                manager.query(DownloadManager.Query().setFilterById(record.systemId))
            }.getOrNull() ?: continue
            cursor.use {
                if (!it.moveToFirst()) {
                    if (record.status !in setOf(
                            DownloadStatus.DONE.name,
                            DownloadStatus.ERROR.name,
                            DownloadStatus.CANCELLED.name
                        )
                    ) {
                        changed += record.copy(status = DownloadStatus.ERROR.name)
                    }
                    return@use
                }
                val dmStatus = it.getInt(it.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS))
                val downloaded = it.getLong(
                    it.getColumnIndexOrThrow(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR)
                )
                val total = it.getLong(it.getColumnIndexOrThrow(DownloadManager.COLUMN_TOTAL_SIZE_BYTES))
                val status = when (dmStatus) {
                    DownloadManager.STATUS_SUCCESSFUL -> DownloadStatus.DONE
                    DownloadManager.STATUS_FAILED -> DownloadStatus.ERROR
                    DownloadManager.STATUS_PAUSED -> DownloadStatus.PAUSED
                    DownloadManager.STATUS_RUNNING,
                    DownloadManager.STATUS_PENDING -> DownloadStatus.RUNNING
                    else -> DownloadStatus.PENDING
                }
                if (status.name != record.status || downloaded != record.downloadedBytes ||
                    (total > 0 && total != record.totalBytes)
                ) {
                    changed += record.copy(
                        status = status.name,
                        downloadedBytes = downloaded,
                        totalBytes = if (total > 0) total else record.totalBytes,
                    )
                }
            }
        }
        if (changed.isEmpty()) return@withContext
        if (isPrivate) {
            val byId = changed.associateBy { it.id }
            _records.value = _records.value.map { byId[it.id] ?: it }
        } else {
            changed.forEach { runCatching { dao.update(it) } }
        }
    }

    fun remove(record: DownloadEntity) {
        val manager = context.getSystemService(DownloadManager::class.java)
        if (record.status in setOf(
                DownloadStatus.PENDING.name,
                DownloadStatus.RUNNING.name,
                DownloadStatus.PAUSED.name
            )
        ) {
            runCatching { manager?.remove(record.systemId) }
            record.localPath?.let { runCatching { File(it).delete() } }
        }
        if (isPrivate) {
            _records.value = _records.value.filterNot { it.id == record.id }
        } else {
            scope.launch { runCatching { dao.delete(record) } }
        }
    }

    fun clearCompleted() {
        val completed = _records.value.filter {
            it.status in setOf(
                DownloadStatus.DONE.name,
                DownloadStatus.ERROR.name,
                DownloadStatus.CANCELLED.name
            )
        }
        completed.forEach { record ->
            if (!isPrivate) scope.launch { runCatching { dao.delete(record) } }
        }
        if (isPrivate) {
            _records.value = _records.value.filterNot { rec -> completed.any { it.id == rec.id } }
        }
    }

    fun open(activity: android.app.Activity, record: DownloadEntity): Boolean {
        val path = record.localPath ?: return false
        val file = File(path)
        if (!file.exists()) return false
        val uri = runCatching {
            FileProvider.getUriForFile(activity, "${BuildConfig.APPLICATION_ID}.fileprovider", file)
        }.getOrNull() ?: return false
        val mime = record.mimeType?.takeIf { it.isNotBlank() }
            ?: MimeTypeMap.getSingleton().getMimeTypeFromExtension(file.extension.lowercase())
            ?: "*/*"
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, mime)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return try {
            activity.startActivity(intent)
            true
        } catch (_: ActivityNotFoundException) {
            false
        } catch (_: SecurityException) {
            false
        }
    }

    fun share(activity: android.app.Activity, record: DownloadEntity): Boolean {
        val path = record.localPath ?: return false
        val file = File(path)
        if (!file.exists()) return false
        val uri = runCatching {
            FileProvider.getUriForFile(activity, "${BuildConfig.APPLICATION_ID}.fileprovider", file)
        }.getOrNull() ?: return false
        val mime = record.mimeType?.takeIf { it.isNotBlank() }
            ?: MimeTypeMap.getSingleton().getMimeTypeFromExtension(file.extension.lowercase())
            ?: "*/*"
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mime
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        return runCatching {
            activity.startActivity(Intent.createChooser(intent, "Share"))
            true
        }.getOrDefault(false)
    }

    fun clearAllRecords() {
        _records.value = emptyList()
        if (!isPrivate) {
            scope.launch { runCatching { dao.clear() } }
        }
    }

    fun cancelPrivateDownloads() {
        val manager = context.getSystemService(DownloadManager::class.java)
        if (manager != null) {
            val cursor = runCatching { manager.query(DownloadManager.Query()) }.getOrNull()
            cursor?.use {
                val idColumn = it.getColumnIndex(DownloadManager.COLUMN_ID)
                val localColumn = it.getColumnIndex(DownloadManager.COLUMN_LOCAL_URI)
                if (idColumn >= 0 && localColumn >= 0) {
                    while (it.moveToNext()) {
                        val local = it.getString(localColumn).orEmpty()
                        if (local.contains("/Download/private/")) {
                            runCatching { manager.remove(it.getLong(idColumn)) }
                        }
                    }
                }
            }
        }
        _records.value = emptyList()
        clearPrivateFiles()
    }

    fun clearPrivateFiles() {
        context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS)?.let { base ->
            File(base, "private").deleteRecursively()
        }
    }
}
