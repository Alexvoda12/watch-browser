package com.watchbrowser

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Delete
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Entity(
    tableName = "bookmarks",
    indices = [androidx.room.Index(value = ["normalizedUrl"], unique = true)]
)
data class BookmarkEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val url: String,
    val normalizedUrl: String,
    val favicon: String? = null,
    val position: Int = 0,
    val createdAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "history", indices = [androidx.room.Index("visitedAt"), androidx.room.Index("url")])
data class HistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val url: String,
    val domain: String,
    val visitedAt: Long = System.currentTimeMillis(),
    val favicon: String? = null,
)

@Entity(tableName = "downloads")
data class DownloadEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val systemId: Long = -1,
    val url: String,
    val fileName: String,
    val mimeType: String? = null,
    val totalBytes: Long = -1,
    val downloadedBytes: Long = 0,
    val status: String = DownloadStatus.PENDING.name,
    val localPath: String? = null,
    val isPrivate: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
)

@Dao
interface BookmarkDao {
    @Query("SELECT * FROM bookmarks ORDER BY position ASC, id ASC")
    fun observeAll(): Flow<List<BookmarkEntity>>

    @Query("SELECT * FROM bookmarks ORDER BY position ASC, id ASC LIMIT 20")
    fun observeStart(): Flow<List<BookmarkEntity>>

    @Query("SELECT * FROM bookmarks ORDER BY position ASC, id ASC")
    suspend fun all(): List<BookmarkEntity>

    @Query("SELECT * FROM bookmarks WHERE normalizedUrl = :normalized LIMIT 1")
    suspend fun findByNormalized(normalized: String): BookmarkEntity?

    @Query("SELECT * FROM bookmarks WHERE id = :id LIMIT 1")
    suspend fun byId(id: Long): BookmarkEntity?

    @Query("SELECT COALESCE(MAX(position), -1) FROM bookmarks")
    suspend fun maxPosition(): Int

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(bookmark: BookmarkEntity): Long

    @Update
    suspend fun update(bookmark: BookmarkEntity)

    @Delete
    suspend fun delete(bookmark: BookmarkEntity)

    @Query("UPDATE bookmarks SET position = :position WHERE id = :id")
    suspend fun setPosition(id: Long, position: Int)
}

@Dao
interface HistoryDao {
    @Query("SELECT * FROM history ORDER BY visitedAt DESC LIMIT 5000")
    fun observeAll(): Flow<List<HistoryEntity>>

    @Query("SELECT * FROM history WHERE title LIKE :pattern OR url LIKE :pattern ORDER BY visitedAt DESC LIMIT 5000")
    fun search(pattern: String): Flow<List<HistoryEntity>>

    @Query("SELECT * FROM history ORDER BY visitedAt DESC LIMIT 1")
    suspend fun latest(): HistoryEntity?

    @Insert
    suspend fun insert(entry: HistoryEntity): Long

    @Query("UPDATE history SET visitedAt = :time, title = :title, favicon = :favicon WHERE id = :id")
    suspend fun touch(id: Long, time: Long, title: String, favicon: String?)

    @Delete
    suspend fun delete(entry: HistoryEntity)

    @Query("DELETE FROM history")
    suspend fun clear()

    @Query("DELETE FROM history WHERE id NOT IN (SELECT id FROM history ORDER BY visitedAt DESC LIMIT 5000)")
    suspend fun trim()
}

@Dao
interface DownloadDao {
    @Query("SELECT * FROM downloads WHERE isPrivate = 0 ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<DownloadEntity>>

    @Query("SELECT * FROM downloads WHERE isPrivate = 0 ORDER BY createdAt DESC")
    suspend fun all(): List<DownloadEntity>

    @Query("SELECT COUNT(*) FROM downloads WHERE status IN ('PENDING', 'RUNNING', 'PAUSED')")
    suspend fun activeCount(): Int

    @Query("SELECT * FROM downloads WHERE isPrivate = 0 AND status IN ('PENDING', 'RUNNING', 'PAUSED')")
    suspend fun active(): List<DownloadEntity>

    @Query("SELECT * FROM downloads WHERE systemId = :systemId LIMIT 1")
    suspend fun bySystemId(systemId: Long): DownloadEntity?

    @Insert
    suspend fun insert(entry: DownloadEntity): Long

    @Update
    suspend fun update(entry: DownloadEntity)

    @Delete
    suspend fun delete(entry: DownloadEntity)

    @Query("DELETE FROM downloads")
    suspend fun clear()
}

@Database(
    entities = [BookmarkEntity::class, HistoryEntity::class, DownloadEntity::class],
    version = 1,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun bookmarks(): BookmarkDao
    abstract fun history(): HistoryDao
    abstract fun downloads(): DownloadDao

    companion object {
        fun create(context: Context): AppDatabase =
            Room.databaseBuilder(context, AppDatabase::class.java, "watchbrowser.db")
                .fallbackToDestructiveMigration()
                .build()
    }
}

class BookmarkRepository(private val dao: BookmarkDao) {
    val all: Flow<List<BookmarkEntity>> = dao.observeAll()
    val start: Flow<List<BookmarkEntity>> = dao.observeStart()

    suspend fun find(url: String): BookmarkEntity? = dao.findByNormalized(normalizeUrl(url))

    suspend fun add(url: String, title: String, favicon: String?): Long? {
        if (!isHttpUrl(url)) return null
        if (dao.findByNormalized(normalizeUrl(url)) != null) return null
        val pos = dao.maxPosition() + 1
        return runCatching {
            dao.insert(
                BookmarkEntity(
                    title = title.ifBlank { hostOf(url) },
                    url = url,
                    normalizedUrl = normalizeUrl(url),
                    favicon = favicon,
                    position = pos
                )
            )
        }.getOrNull()
    }

    suspend fun addManual(url: String, title: String): Boolean =
        add(url, title, null) != null

    suspend fun update(bookmark: BookmarkEntity, title: String, url: String): Boolean {
        if (!isHttpUrl(url)) return false
        val normalized = normalizeUrl(url)
        val duplicate = dao.findByNormalized(normalized)
        if (duplicate != null && duplicate.id != bookmark.id) return false
        dao.update(bookmark.copy(title = title, url = url, normalizedUrl = normalized))
        return true
    }

    suspend fun remove(bookmark: BookmarkEntity) {
        dao.delete(bookmark)
        normalizePositions()
    }

    suspend fun move(bookmark: BookmarkEntity, up: Boolean) {
        val list = dao.all()
        val index = list.indexOfFirst { it.id == bookmark.id }
        if (index < 0) return
        val target = if (up) index - 1 else index + 1
        if (target !in list.indices) return
        val a = list[index]
        val b = list[target]
        dao.setPosition(a.id, b.position)
        dao.setPosition(b.id, a.position)
        normalizePositions()
    }

    private suspend fun normalizePositions() {
        dao.all().forEachIndexed { index, bookmark ->
            if (bookmark.position != index) dao.setPosition(bookmark.id, index)
        }
    }
}

class HistoryRepository(private val dao: HistoryDao) {
    val all: Flow<List<HistoryEntity>> = dao.observeAll()

    fun search(query: String): Flow<List<HistoryEntity>> {
        val q = "%${query.replace("%", "\\%").replace("_", "\\_")}%"
        return dao.search(q)
    }

    suspend fun record(url: String, title: String, favicon: String?) {
        if (!isHttpUrl(url)) return
        val now = System.currentTimeMillis()
        val latest = dao.latest()
        if (latest != null && normalizeUrl(latest.url) == normalizeUrl(url) && now - latest.visitedAt <= 2_000) {
            dao.touch(latest.id, now, title.ifBlank { latest.title }, favicon)
        } else {
            dao.insert(
                HistoryEntity(
                    title = title.ifBlank { hostOf(url) },
                    url = url,
                    domain = hostOf(url),
                    visitedAt = now,
                    favicon = favicon
                )
            )
            dao.trim()
        }
    }

    suspend fun delete(entry: HistoryEntity) = dao.delete(entry)
    suspend fun clear() = dao.clear()
}

class PermissionStore(context: Context, private val ephemeral: Boolean) {
    private val prefs = context.getSharedPreferences("site_permissions", Context.MODE_PRIVATE)
    private val memory = mutableMapOf<String, Boolean>()

    fun decision(origin: String, resource: String): Boolean? =
        if (ephemeral) memory["${origin.lowercase()}|$resource"]
        else prefs.getString("${origin.lowercase()}|$resource", null)?.toBooleanStrictOrNull()

    fun remember(origin: String, resource: String, allow: Boolean) {
        if (ephemeral) memory["${origin.lowercase()}|$resource"] = allow
        else prefs.edit().putString("${origin.lowercase()}|$resource", allow.toString()).apply()
    }

    fun clear() {
        memory.clear()
        prefs.edit().clear().apply()
    }
}
