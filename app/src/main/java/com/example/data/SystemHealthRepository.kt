package com.example.data

import com.example.model.SystemHealthMetricEntity
import com.example.model.SystemMetrics
import kotlinx.coroutines.flow.Flow

/**
 * Repository interface and implementation for accessing system health metrics
 * following Android Room Database & Clean Architecture best practices.
 */
class SystemHealthRepository(
    private val metricDao: SystemHealthMetricDao
) {
    /**
     * Observable stream of the most recent health metrics for real-time dashboard plotting.
     */
    fun getRecentMetrics(limit: Int = 50): Flow<List<SystemHealthMetricEntity>> {
        return metricDao.getRecentMetricsFlow(limit)
    }

    /**
     * Observable stream of metrics since a given epoch timestamp.
     */
    fun getMetricsSince(sinceMs: Long): Flow<List<SystemHealthMetricEntity>> {
        return metricDao.getMetricsSinceFlow(sinceMs)
    }

    /**
     * Observable stream of the single latest metric.
     */
    fun getLatestMetric(): Flow<SystemHealthMetricEntity?> {
        return metricDao.getLatestMetricFlow()
    }

    /**
     * Records a real-time system metrics reading into Room storage.
     */
    suspend fun recordMetric(metrics: SystemMetrics): Long {
        val totalRam = if (metrics.ramTotalMb > 0) metrics.ramTotalMb else 8192L
        val ramLoadPct = ((metrics.ramUsedMb.toFloat() / totalRam.toFloat()) * 100).toInt().coerceIn(0, 100)
        val diskActivity = metrics.networkDownloadSpeedKbps + metrics.networkUploadSpeedKbps

        val entity = SystemHealthMetricEntity(
            timestamp = System.currentTimeMillis(),
            cpuUsagePercent = metrics.cpuUsagePercent,
            ramUsedMb = metrics.ramUsedMb,
            ramTotalMb = metrics.ramTotalMb,
            ramLoadPercent = ramLoadPct,
            storageFreeGb = metrics.storageFreeGb,
            storageTotalGb = metrics.storageTotalGb,
            diskActivityKbps = diskActivity,
            diskReadSpeedKbps = metrics.networkDownloadSpeedKbps,
            diskWriteSpeedKbps = metrics.networkUploadSpeedKbps,
            batteryPercent = metrics.batteryPercent,
            batteryTempCelsius = metrics.batteryTempCelsius,
            activeVmProcesses = metrics.activeVmProcesses
        )
        return metricDao.insertMetric(entity)
    }

    /**
     * Fetch snapshot of recent metrics for export or analysis.
     */
    suspend fun getRecentMetricsList(limit: Int = 100): List<SystemHealthMetricEntity> {
        return metricDao.getRecentMetricsList(limit)
    }

    /**
     * Prune metrics older than the retention period (default 24 hours).
     */
    suspend fun pruneOldMetrics(retentionHours: Int = 24): Int {
        val cutoff = System.currentTimeMillis() - (retentionHours * 3600 * 1000L)
        return metricDao.deleteOldMetrics(cutoff)
    }

    /**
     * Clear all recorded health metrics.
     */
    suspend fun clearAll() {
        metricDao.clearAll()
    }
}
