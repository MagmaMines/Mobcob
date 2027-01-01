package com.example.engine

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.R
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.withContext
import org.json.JSONArray
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.security.MessageDigest
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong
import kotlin.math.floor
import kotlin.math.max

/**
 * Shared CPU-aware parallel worker pool using harmonic core allocation (phi^-1 weighting)
 * and Exponential Moving Average (EMA) task latency tracking to keep frame rendering fluid.
 */
object BrowserWorkerPool {

    private const val DOWNLOAD_CHANNEL_ID = "mobcob_downloads"
    private const val PHI_INV = 0.6180339887
    private val HEX_CHARS = "0123456789abcdef".toCharArray()
    private val notificationCounter = AtomicInteger(4100)

    val cpuCores: Int = Runtime.getRuntime().availableProcessors().coerceAtLeast(2)
    val computeParallelism: Int = max(2, floor(cpuCores * PHI_INV).toInt())
    val ioParallelism: Int = max(3, (cpuCores / 2).coerceAtMost(6))

    private val emaLatencyBits = AtomicLong(java.lang.Double.doubleToRawLongBits(14.0))

    @OptIn(ExperimentalCoroutinesApi::class)
    val computeDispatcher: CoroutineDispatcher =
        Dispatchers.Default.limitedParallelism(computeParallelism)

    @OptIn(ExperimentalCoroutinesApi::class)
    val ioDispatcher: CoroutineDispatcher =
        Dispatchers.IO.limitedParallelism(ioParallelism)

    fun avgLatencyMs(): Double = java.lang.Double.longBitsToDouble(emaLatencyBits.get())

    suspend fun <T, R> processInWorkerChunks(
        items: List<T>,
        chunkSize: Int = (items.size / computeParallelism).coerceAtLeast(16),
        transform: (T) -> R
    ): List<R> = withContext(computeDispatcher) {
        if (items.size <= chunkSize) return@withContext items.map(transform)
        val t0 = System.nanoTime()
        val chunks = items.chunked(chunkSize)
        val out = chunks.map { chunk ->
            async(computeDispatcher) { chunk.map(transform) }
        }.awaitAll().flatten()
        recordLatency((System.nanoTime() - t0) / 1_000_000.0)
        out
    }

    private fun recordLatency(elapsedMs: Double) {
        while (true) {
            val prevBits = emaLatencyBits.get()
            val next = 0.75 * java.lang.Double.longBitsToDouble(prevBits) + 0.25 * elapsedMs
            if (emaLatencyBits.compareAndSet(prevBits, java.lang.Double.doubleToRawLongBits(next))) break
        }
    }

    suspend fun hashPin(pin: String): String = withContext(computeDispatcher) {
        val t0 = System.nanoTime()
        val salt = "mobcob.fons.publicus.vault.v1:"
        val bytes = MessageDigest.getInstance("SHA-256")
            .digest((salt + pin).toByteArray(Charsets.UTF_8))
        val out = CharArray(bytes.size * 2)
        for (i in bytes.indices) {
            val v = bytes[i].toInt() and 0xFF
            out[i * 2] = HEX_CHARS[v ushr 4]
            out[i * 2 + 1] = HEX_CHARS[v and 0x0F]
        }
        recordLatency((System.nanoTime() - t0) / 1_000_000.0)
        String(out)
    }

    suspend fun fetchSearchSuggestions(query: String): List<String> = withContext(ioDispatcher) {
        val t0 = System.nanoTime()
        val trimmed = query.trim()
        if (trimmed.length < 2 || trimmed.contains("://")) return@withContext emptyList()
        val result = runCatching {
            val encoded = URLEncoder.encode(trimmed, "UTF-8")
            val url = URL("https://duckduckgo.com/ac/?q=$encoded&type=list")
            var conn: HttpURLConnection? = null
            try {
                conn = (url.openConnection() as HttpURLConnection).apply {
                    connectTimeout = 2000
                    readTimeout = 2000
                    requestMethod = "GET"
                    setRequestProperty("Accept", "application/json")
                }
                if (conn.responseCode != 200) return@runCatching emptyList()
                val body = conn.inputStream.bufferedReader().use { it.readText() }
                val arr = JSONArray(body)
                if (arr.length() < 2) return@runCatching emptyList()
                val suggestions = arr.getJSONArray(1)
                buildList {
                    for (i in 0 until suggestions.length().coerceAtMost(12)) {
                        val s = suggestions.optString(i)
                        if (s.isNotBlank()) add(s)
                    }
                }
            } finally {
                conn?.disconnect()
            }
        }.getOrDefault(emptyList())
        recordLatency((System.nanoTime() - t0) / 1_000_000.0)
        result
    }

    fun faviconUrlFor(pageUrl: String): String? {
        val host = UrlHelper.extractHost(pageUrl)
        if (host.isBlank() || host == "localhost" || UrlHelper.isLocalhostUrl(pageUrl)) return null
        return "https://icons.duckduckgo.com/ip3/$host.ico"
    }

    fun ensureNotificationChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            if (nm.getNotificationChannel(DOWNLOAD_CHANNEL_ID) == null) {
                val channel = NotificationChannel(
                    DOWNLOAD_CHANNEL_ID,
                    "Downloads & Browser Activity",
                    NotificationManager.IMPORTANCE_LOW
                ).apply {
                    description = "Shows progress and completion alerts for downloaded files and media"
                }
                nm.createNotificationChannel(channel)
            }
        }
    }

    fun nextNotificationId(): Int = notificationCounter.getAndIncrement()

    private fun canPostNotifications(context: Context): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            return ContextCompat.checkSelfPermission(
                context,
                android.Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        }
        return true
    }

    /**
     * Animated system download icon notification (uses android.R.drawable.stat_sys_download)
     * with live progress bar and ongoing state. Reuse the same notificationId for updates.
     */
    fun postDownloadProgressNotification(
        context: Context,
        notificationId: Int,
        title: String,
        message: String,
        progress: Int = 0,
        indeterminate: Boolean = true
    ) {
        ensureNotificationChannel(context)
        if (!canPostNotifications(context)) return
        val notif = NotificationCompat.Builder(context, DOWNLOAD_CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setContentTitle(title)
            .setContentText(message)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setProgress(100, progress.coerceIn(0, 100), indeterminate)
            .build()
        runCatching {
            NotificationManagerCompat.from(context).notify(notificationId, notif)
        }
    }

    /**
     * Completion/failure update that replaces an ongoing download notification using the same ID
     * and swaps the icon to stat_sys_download_done (or alert on failure).
     */
    fun postDownloadCompleteNotification(
        context: Context,
        notificationId: Int,
        title: String,
        message: String,
        isError: Boolean = false
    ) {
        ensureNotificationChannel(context)
        if (!canPostNotifications(context)) return
        val icon = if (isError) android.R.drawable.stat_notify_error else android.R.drawable.stat_sys_download_done
        val notif = NotificationCompat.Builder(context, DOWNLOAD_CHANNEL_ID)
            .setSmallIcon(icon)
            .setContentTitle(title)
            .setContentText(message)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setOngoing(false)
            .setProgress(0, 0, false)
            .setAutoCancel(true)
            .build()
        runCatching {
            NotificationManagerCompat.from(context).notify(notificationId, notif)
        }
    }

    fun postDownloadNotification(
        context: Context,
        title: String,
        message: String,
        isError: Boolean = false
    ) {
        postDownloadCompleteNotification(
            context = context,
            notificationId = nextNotificationId(),
            title = title,
            message = message,
            isError = isError
        )
    }
}
