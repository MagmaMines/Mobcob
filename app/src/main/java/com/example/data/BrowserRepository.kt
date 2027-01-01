package com.example.data

import com.example.engine.VaultCrypto
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.io.File

class BrowserRepository(
    private val database: MobcobDatabase,
    private val settingsStore: SettingsStore
) {
    private val bookmarkDao = database.bookmarkDao()
    private val historyDao = database.historyDao()
    private val downloadDao = database.downloadDao()
    private val offlineArchiveDao = database.offlineArchiveDao()
    private val sitePermissionDao = database.sitePermissionDao()
    private val passwordDao = database.passwordDao()
    private val accountDao = database.accountDao()
    private val securityAuditDao = database.securityAuditDao()

    val settings: Flow<BrowserSettings> = settingsStore.settingsFlow
    val bookmarks: Flow<List<BookmarkEntity>> = bookmarkDao.getAll()
    val pinnedBookmarks: Flow<List<BookmarkEntity>> = bookmarkDao.getPinned()
    val history: Flow<List<HistoryEntity>> = historyDao.getAll().map { list ->
        list.map { decryptHistoryIfNeeded(it) }
    }
    val downloads: Flow<List<DownloadEntity>> = downloadDao.getAll()
    val offlineArchives: Flow<List<OfflineArchiveEntity>> = offlineArchiveDao.getAll()
    val sitePermissions: Flow<List<SitePermissionEntity>> = sitePermissionDao.getAll()
    val passwords: Flow<List<SavedPasswordEntity>> = passwordDao.getAll()
    val accounts: Flow<List<BrowserAccountEntity>> = accountDao.getAll()
    val securityAudits: Flow<List<SecurityAuditEntity>> = securityAuditDao.getAll()

    suspend fun updateSettings(transform: (BrowserSettings) -> BrowserSettings) {
        settingsStore.update(transform)
    }

    suspend fun addBookmark(title: String, url: String, folder: String = "General", isPinned: Boolean = false) {
        val existing = bookmarkDao.getByUrl(url)
        if (existing != null) {
            bookmarkDao.update(existing.copy(title = title.ifBlank { existing.title }, folder = folder, isPinned = isPinned))
        } else {
            val nextOrder = if (isPinned) bookmarkDao.maxPinnedSortOrder() + 1 else 0
            bookmarkDao.insert(
                BookmarkEntity(
                    title = title.ifBlank { url },
                    url = url,
                    folder = folder,
                    isPinned = isPinned,
                    sortOrder = nextOrder
                )
            )
        }
    }

    suspend fun restoreBookmark(bookmark: BookmarkEntity) {
        bookmarkDao.insert(bookmark)
    }

    suspend fun reorderPinnedBookmarks(orderedIds: List<Long>) {
        orderedIds.forEachIndexed { idx, id ->
            bookmarkDao.updateSortOrder(id, idx)
        }
    }

    suspend fun updateBookmark(bookmark: BookmarkEntity) = bookmarkDao.update(bookmark)
    suspend fun deleteBookmarkById(id: Long) = bookmarkDao.deleteById(id)
    suspend fun deleteBookmarkByUrl(url: String) = bookmarkDao.deleteByUrl(url)
    suspend fun isBookmarked(url: String): Boolean = bookmarkDao.getByUrl(url) != null

    private fun encField(raw: String): String {
        val cipher = VaultCrypto.encrypt(raw)
        return if (cipher.isNotBlank()) "enc:$cipher" else raw
    }

    private fun decField(stored: String): String {
        if (!stored.startsWith("enc:")) return stored
        val plain = VaultCrypto.decrypt(stored.removePrefix("enc:"))
        return plain.ifBlank { stored }
    }

    private fun encryptHistory(entry: HistoryEntity, encryptAtRest: Boolean): HistoryEntity {
        if (!encryptAtRest) return entry
        return entry.copy(
            title = encField(entry.title),
            url = encField(entry.url)
        )
    }

    private fun decryptHistoryIfNeeded(entry: HistoryEntity): HistoryEntity {
        return entry.copy(
            title = decField(entry.title),
            url = decField(entry.url)
        )
    }

    suspend fun recordHistory(title: String, url: String, encryptAtRest: Boolean = true) {
        if (url.isBlank() || url.startsWith("mobcob://") || url.startsWith("about:") || url.startsWith("data:") || url.startsWith("file://")) {
            return
        }
        val entry = HistoryEntity(title = title.ifBlank { url }, url = url, visitedAt = System.currentTimeMillis())
        historyDao.insert(encryptHistory(entry, encryptAtRest))
    }

    suspend fun restoreHistoryItem(entry: HistoryEntity, encryptAtRest: Boolean = true) =
        historyDao.insert(encryptHistory(entry, encryptAtRest))

    suspend fun restoreHistoryAll(entries: List<HistoryEntity>, encryptAtRest: Boolean = true) =
        historyDao.insertAll(entries.map { encryptHistory(it, encryptAtRest) })

    suspend fun deleteHistoryItem(id: Long) = historyDao.deleteById(id)
    suspend fun clearHistorySince(sinceMillis: Long) = historyDao.deleteSince(sinceMillis)
    suspend fun clearAllHistory() = historyDao.clearAll()

    suspend fun addDownload(download: DownloadEntity): Long = downloadDao.insert(download)
    suspend fun updateDownloadStatus(id: Long, status: String, sizeBytes: Long) =
        downloadDao.updateStatus(id, status, sizeBytes)
    suspend fun deleteDownload(id: Long) = downloadDao.deleteById(id)
    suspend fun clearDownloads() = downloadDao.clearAll()

    suspend fun addOfflineArchive(archive: OfflineArchiveEntity): Long = offlineArchiveDao.insert(archive)
    suspend fun deleteOfflineArchive(archive: OfflineArchiveEntity) {
        runCatching { File(archive.filePath).delete() }
        offlineArchiveDao.deleteById(archive.id)
    }
    suspend fun deleteOfflineArchiveRowOnly(id: Long) = offlineArchiveDao.deleteById(id)
    fun deleteOfflineArchiveFileOnly(filePath: String) {
        runCatching { File(filePath).delete() }
    }

    suspend fun clearOfflineArchives(archivesDir: File) {
        runCatching {
            archivesDir.listFiles()?.forEach { it.delete() }
        }
        offlineArchiveDao.clearAll()
    }

    suspend fun getSitePermission(host: String, permissionType: String): SitePermissionEntity? =
        sitePermissionDao.getByKey("$host|$permissionType")

    suspend fun setSitePermission(host: String, permissionType: String, granted: Boolean) {
        sitePermissionDao.upsert(
            SitePermissionEntity(
                key = "$host|$permissionType",
                host = host,
                permissionType = permissionType,
                granted = granted,
                updatedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun deleteSitePermission(key: String) = sitePermissionDao.deleteByKey(key)
    suspend fun clearAllSitePermissions() = sitePermissionDao.clearAll()

    suspend fun savePassword(item: SavedPasswordEntity) = passwordDao.insert(item)
    suspend fun deletePassword(id: Long) = passwordDao.deleteById(id)
    suspend fun clearPasswords() = passwordDao.clearAll()

    suspend fun addAccount(account: BrowserAccountEntity): Long = accountDao.insert(account)
    suspend fun updateAccount(account: BrowserAccountEntity) = accountDao.update(account)
    suspend fun deleteAccount(id: Long) = accountDao.deleteById(id)

    suspend fun recordSecurityAudit(
        url: String,
        host: String,
        title: String,
        riskLevel: String,
        summary: String,
        reasons: List<String>,
        sandboxActions: List<String>,
        status: String
    ): Long {
        val existing = securityAuditDao.getByUrl(url)
        val mergedActions = (existing?.sandboxActions.orEmpty().lines().filter { it.isNotBlank() } + sandboxActions)
            .distinct()
            .joinToString("\n")
        val mergedReasons = (reasons.ifEmpty { existing?.reasons.orEmpty().lines().filter { it.isNotBlank() } })
            .distinct()
            .joinToString("\n")
        return if (existing != null) {
            securityAuditDao.update(
                existing.copy(
                    host = host.ifBlank { existing.host },
                    title = title.ifBlank { existing.title },
                    riskLevel = riskLevel.ifBlank { existing.riskLevel },
                    summary = summary.ifBlank { existing.summary },
                    reasons = mergedReasons,
                    sandboxActions = mergedActions,
                    status = status,
                    timestamp = System.currentTimeMillis()
                )
            )
            existing.id
        } else {
            securityAuditDao.insert(
                SecurityAuditEntity(
                    url = url,
                    host = host,
                    title = title,
                    riskLevel = riskLevel,
                    summary = summary,
                    reasons = mergedReasons,
                    sandboxActions = mergedActions,
                    status = status,
                    timestamp = System.currentTimeMillis()
                )
            )
        }
    }

    suspend fun appendSandboxAction(url: String, host: String, action: String) {
        val clean = action.trim()
        if (clean.isBlank() || url.isBlank()) return
        val existing = securityAuditDao.getByUrl(url)
        if (existing != null) {
            val updated = (existing.sandboxActions.lines().filter { it.isNotBlank() } + clean)
                .distinct()
                .take(40)
                .joinToString("\n")
            securityAuditDao.update(existing.copy(sandboxActions = updated, timestamp = System.currentTimeMillis()))
        } else {
            securityAuditDao.insert(
                SecurityAuditEntity(
                    url = url,
                    host = host,
                    riskLevel = "CAUTION",
                    summary = "Sandboxed session telemetry recorded",
                    reasons = "",
                    sandboxActions = clean,
                    status = "Sandboxed",
                    timestamp = System.currentTimeMillis()
                )
            )
        }
    }

    suspend fun updateAuditStatus(id: Long, status: String) {
        securityAuditDao.updateStatus(id, status)
    }

    suspend fun deleteSecurityAudit(id: Long) = securityAuditDao.deleteById(id)
    suspend fun clearAllSecurityAudits() = securityAuditDao.clearAll()
}
