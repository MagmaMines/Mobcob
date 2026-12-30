package com.example.engine

import android.app.ActivityManager
import android.content.ComponentCallbacks2
import android.content.Context
import android.os.Debug
import com.example.data.MemoryTelemetrySnapshot
import java.util.concurrent.ConcurrentHashMap

/**
 * Coordinates parallel per-tab RAM budgets (default virtual soft cap: 3,072 MB / 3 GB per tab)
 * safely grounded against real Android device memory via [ActivityManager.MemoryInfo] and [Debug].
 * Never fakes telemetry; always clamps active background worker counts before an OOM can occur.
 */
object DistributedMemoryManager {

    const val DEFAULT_PER_TAB_LIMIT_MB = 3072
    const val MIN_PER_TAB_LIMIT_MB = 512
    const val MAX_PER_TAB_LIMIT_MB = 4096

    private val tabHeartbeatMap = ConcurrentHashMap<String, Long>()

    fun touchTab(tabId: String) {
        tabHeartbeatMap[tabId] = System.currentTimeMillis()
    }

    fun removeTab(tabId: String) {
        tabHeartbeatMap.remove(tabId)
    }

    /**
     * Computes a safe effective per-tab cap grounded in real device memory so the user's
     * configured budget (up to ~3 GB per tab) applies on high-RAM devices without risking OOM
     * on smaller phones.
     */
    fun computeEffectivePerTabCapMb(
        requestedLimitMb: Int,
        deviceTotalMb: Long,
        deviceAvailableMb: Long,
        liveWorkers: Int
    ): Int {
        val clampedRequested = requestedLimitMb.coerceIn(MIN_PER_TAB_LIMIT_MB, MAX_PER_TAB_LIMIT_MB)
        if (deviceTotalMb <= 0L) return clampedRequested
        val safeShare = if (liveWorkers <= 1) {
            (deviceTotalMb * 0.72f).toInt()
        } else {
            ((deviceAvailableMb.coerceAtLeast(256L) + (deviceTotalMb * 0.28f).toLong()) / liveWorkers.coerceAtLeast(1)).toInt()
        }
        return minOf(clampedRequested, safeShare.coerceAtLeast(MIN_PER_TAB_LIMIT_MB))
    }

    fun resolveRecommendedWorkerLimit(
        requestedWorkers: Int,
        isBatterySaverActive: Boolean,
        isLowMemory: Boolean
    ): Int {
        return when {
            isLowMemory -> 1
            isBatterySaverActive -> minOf(requestedWorkers, 2)
            else -> requestedWorkers.coerceIn(2, maxParallelWorkersForDevice())
        }
    }

    fun maxParallelWorkersForDevice(): Int {
        val cores = Runtime.getRuntime().availableProcessors().coerceAtLeast(2)
        return (cores * 2).coerceIn(4, 10)
    }

    fun readSnapshot(
        context: Context,
        requestedPerTabMb: Int,
        liveTabWorkers: Int,
        maxParallelWorkers: Int
    ): MemoryTelemetrySnapshot {
        val activityManager = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val memInfo = ActivityManager.MemoryInfo()
        activityManager?.getMemoryInfo(memInfo)

        val totalMb = (memInfo.totalMem / (1024L * 1024L)).coerceAtLeast(0L)
        val availMb = (memInfo.availMem / (1024L * 1024L)).coerceAtLeast(0L)

        val debugMem = Debug.MemoryInfo()
        Debug.getMemoryInfo(debugMem)
        val appUsedMb = (debugMem.totalPss / 1024L).coerceAtLeast(
            (Runtime.getRuntime().totalMemory() - Runtime.getRuntime().freeMemory()) / (1024L * 1024L)
        )

        val effectiveCap = computeEffectivePerTabCapMb(
            requestedLimitMb = requestedPerTabMb,
            deviceTotalMb = totalMb,
            deviceAvailableMb = availMb,
            liveWorkers = liveTabWorkers.coerceAtLeast(1)
        )

        return MemoryTelemetrySnapshot(
            appUsedMb = appUsedMb,
            deviceTotalMb = totalMb,
            deviceAvailableMb = availMb,
            perTabBudgetMb = requestedPerTabMb.coerceIn(MIN_PER_TAB_LIMIT_MB, MAX_PER_TAB_LIMIT_MB),
            effectivePerTabCapMb = effectiveCap,
            liveTabWorkers = liveTabWorkers,
            maxParallelWorkers = maxParallelWorkers,
            isLowMemory = memInfo.lowMemory
        )
    }

    fun shouldAggressivelyTrim(level: Int): Boolean {
        return level >= ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW
    }
}
