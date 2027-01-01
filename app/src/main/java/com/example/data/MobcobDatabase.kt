package com.example.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Update
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch

@Dao
interface BookmarkDao {
    @Query("SELECT * FROM bookmarks ORDER BY isPinned DESC, sortOrder ASC, createdAt ASC")
    fun getAll(): Flow<List<BookmarkEntity>>

    @Query("SELECT * FROM bookmarks WHERE isPinned = 1 ORDER BY sortOrder ASC, createdAt ASC")
    fun getPinned(): Flow<List<BookmarkEntity>>

    @Query("SELECT * FROM bookmarks WHERE url = :url LIMIT 1")
    suspend fun getByUrl(url: String): BookmarkEntity?

    @Query("SELECT COALESCE(MAX(sortOrder), -1) FROM bookmarks WHERE isPinned = 1")
    suspend fun maxPinnedSortOrder(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(bookmark: BookmarkEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(bookmarks: List<BookmarkEntity>)

    @Update
    suspend fun update(bookmark: BookmarkEntity)

    @Query("UPDATE bookmarks SET sortOrder = :sortOrder WHERE id = :id")
    suspend fun updateSortOrder(id: Long, sortOrder: Int)

    @Query("DELETE FROM bookmarks WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM bookmarks WHERE url = :url")
    suspend fun deleteByUrl(url: String)

    @Query("SELECT COUNT(*) FROM bookmarks")
    suspend fun count(): Int
}

@Dao
interface HistoryDao {
    @Query("SELECT * FROM history ORDER BY visitedAt DESC LIMIT 500")
    fun getAll(): Flow<List<HistoryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entry: HistoryEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(entries: List<HistoryEntity>)

    @Query("DELETE FROM history WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM history WHERE visitedAt >= :sinceMillis")
    suspend fun deleteSince(sinceMillis: Long)

    @Query("DELETE FROM history")
    suspend fun clearAll()
}

@Dao
interface DownloadDao {
    @Query("SELECT * FROM downloads ORDER BY createdAt DESC")
    fun getAll(): Flow<List<DownloadEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(download: DownloadEntity): Long

    @Query("UPDATE downloads SET status = :status, sizeBytes = :sizeBytes WHERE id = :id")
    suspend fun updateStatus(id: Long, status: String, sizeBytes: Long)

    @Query("DELETE FROM downloads WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM downloads")
    suspend fun clearAll()
}

@Dao
interface OfflineArchiveDao {
    @Query("SELECT * FROM offline_archives ORDER BY savedAt DESC")
    fun getAll(): Flow<List<OfflineArchiveEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(archive: OfflineArchiveEntity): Long

    @Query("DELETE FROM offline_archives WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM offline_archives")
    suspend fun clearAll()
}

@Dao
interface SitePermissionDao {
    @Query("SELECT * FROM site_permissions ORDER BY updatedAt DESC")
    fun getAll(): Flow<List<SitePermissionEntity>>

    @Query("SELECT * FROM site_permissions WHERE key = :key LIMIT 1")
    suspend fun getByKey(key: String): SitePermissionEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(permission: SitePermissionEntity)

    @Query("DELETE FROM site_permissions WHERE key = :key")
    suspend fun deleteByKey(key: String)

    @Query("DELETE FROM site_permissions")
    suspend fun clearAll()
}

@Dao
interface PasswordDao {
    @Query("SELECT * FROM saved_passwords ORDER BY updatedAt DESC")
    fun getAll(): Flow<List<SavedPasswordEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(item: SavedPasswordEntity): Long

    @Query("DELETE FROM saved_passwords WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM saved_passwords")
    suspend fun clearAll()
}

@Dao
interface AccountDao {
    @Query("SELECT * FROM browser_accounts ORDER BY id ASC")
    fun getAll(): Flow<List<BrowserAccountEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(account: BrowserAccountEntity): Long

    @Update
    suspend fun update(account: BrowserAccountEntity)

    @Query("DELETE FROM browser_accounts WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("SELECT COUNT(*) FROM browser_accounts")
    suspend fun count(): Int
}

@Dao
interface SecurityAuditDao {
    @Query("SELECT * FROM security_audits ORDER BY timestamp DESC LIMIT 500")
    fun getAll(): Flow<List<SecurityAuditEntity>>

    @Query("SELECT * FROM security_audits WHERE url = :url ORDER BY timestamp DESC LIMIT 1")
    suspend fun getByUrl(url: String): SecurityAuditEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(audit: SecurityAuditEntity): Long

    @Update
    suspend fun update(audit: SecurityAuditEntity)

    @Query("UPDATE security_audits SET status = :status WHERE id = :id")
    suspend fun updateStatus(id: Long, status: String)

    @Query("DELETE FROM security_audits WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM security_audits")
    suspend fun clearAll()
}

@Database(
    entities = [
        BookmarkEntity::class,
        HistoryEntity::class,
        DownloadEntity::class,
        OfflineArchiveEntity::class,
        SitePermissionEntity::class,
        SavedPasswordEntity::class,
        BrowserAccountEntity::class,
        SecurityAuditEntity::class
    ],
    version = 5,
    exportSchema = false
)
abstract class MobcobDatabase : RoomDatabase() {
    abstract fun bookmarkDao(): BookmarkDao
    abstract fun historyDao(): HistoryDao
    abstract fun downloadDao(): DownloadDao
    abstract fun offlineArchiveDao(): OfflineArchiveDao
    abstract fun sitePermissionDao(): SitePermissionDao
    abstract fun passwordDao(): PasswordDao
    abstract fun accountDao(): AccountDao
    abstract fun securityAuditDao(): SecurityAuditDao

    companion object {
        @Volatile
        private var INSTANCE: MobcobDatabase? = null

        private val MIGRATION_2_3 = object : androidx.room.migration.Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE bookmarks ADD COLUMN sortOrder INTEGER NOT NULL DEFAULT 0")
            }
        }

        private val MIGRATION_3_4 = object : androidx.room.migration.Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE bookmarks ADD COLUMN isLocked INTEGER NOT NULL DEFAULT 0")
            }
        }

        private val MIGRATION_4_5 = object : androidx.room.migration.Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS security_audits (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        url TEXT NOT NULL,
                        host TEXT NOT NULL,
                        title TEXT NOT NULL,
                        riskLevel TEXT NOT NULL,
                        summary TEXT NOT NULL,
                        reasons TEXT NOT NULL,
                        sandboxActions TEXT NOT NULL,
                        status TEXT NOT NULL,
                        timestamp INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        fun getInstance(context: Context): MobcobDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    MobcobDatabase::class.java,
                    "mobcob_browser.db"
                )
                    .addMigrations(MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5)
                    .fallbackToDestructiveMigration(true)
                    .addCallback(object : Callback() {
                        override fun onCreate(db: SupportSQLiteDatabase) {
                            super.onCreate(db)
                            CoroutineScope(Dispatchers.IO).launch {
                                val built = getInstance(context)
                                seedStarterBookmarks(built.bookmarkDao())
                                seedStarterAccounts(built.accountDao())
                            }
                        }

                        override fun onOpen(db: SupportSQLiteDatabase) {
                            super.onOpen(db)
                            CoroutineScope(Dispatchers.IO).launch {
                                seedStarterAccounts(getInstance(context).accountDao())
                            }
                        }
                    })
                    .build()
                INSTANCE = instance
                instance
            }
        }

        private suspend fun seedStarterAccounts(dao: AccountDao) {
            if (dao.count() > 0) return
            dao.insert(
                BrowserAccountEntity(
                    displayName = "Personal",
                    email = "Local Profile",
                    avatarColorHex = 0xFF1D4ED8L,
                    themePaletteId = ThemePalette.ALPINE.id
                )
            )
            dao.insert(
                BrowserAccountEntity(
                    displayName = "Work",
                    email = "Isolated Session",
                    avatarColorHex = 0xFF0F766EL,
                    themePaletteId = ThemePalette.BOTANICAL.id
                )
            )
        }

        private suspend fun seedStarterBookmarks(dao: BookmarkDao) {
            if (dao.count() > 0) return
            val now = System.currentTimeMillis()
            val starters = listOf(
                BookmarkEntity(title = "DuckDuckGo", url = "https://duckduckgo.com", folder = "General", isPinned = true, sortOrder = 0, createdAt = now),
                BookmarkEntity(title = "Wikipedia", url = "https://www.wikipedia.org", folder = "Reference", isPinned = true, sortOrder = 1, createdAt = now + 1),
                BookmarkEntity(title = "MDN Docs", url = "https://developer.mozilla.org", folder = "Dev", isPinned = true, sortOrder = 2, createdAt = now + 2),
                BookmarkEntity(title = "GitHub", url = "https://github.com", folder = "Dev", isPinned = true, sortOrder = 3, createdAt = now + 3),
                BookmarkEntity(title = "Brave", url = "https://search.brave.com", folder = "General", isPinned = true, sortOrder = 4, createdAt = now + 4),
                BookmarkEntity(title = "Python", url = "https://docs.python.org/3/", folder = "Dev", isPinned = true, sortOrder = 5, createdAt = now + 5),
                BookmarkEntity(title = "WASM", url = "https://webassembly.org", folder = "Dev", isPinned = false, sortOrder = 6, createdAt = now + 6)
            )
            starters.forEach { dao.insert(it) }
        }
    }
}
