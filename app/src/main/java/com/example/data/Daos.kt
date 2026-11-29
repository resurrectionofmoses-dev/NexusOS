package com.example.data

import androidx.room.*
import com.example.model.AuditLogRecord
import com.example.model.CustomIsoRecord
import com.example.model.IsoRecord
import com.example.model.SnapshotRecord
import kotlinx.coroutines.flow.Flow

@Dao
interface IsoDao {
    @Query("SELECT * FROM iso_records ORDER BY dateAdded DESC")
    fun getAllIsosFlow(): Flow<List<IsoRecord>>

    @Query("SELECT * FROM iso_records ORDER BY dateAdded DESC")
    suspend fun getAllIsosList(): List<IsoRecord>

    @Query("SELECT * FROM iso_records WHERE id = :id LIMIT 1")
    suspend fun getIsoById(id: String): IsoRecord?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOrUpdate(iso: IsoRecord)

    @Delete
    suspend fun delete(iso: IsoRecord)

    @Query("UPDATE iso_records SET downloadProgress = :progress, status = :status WHERE id = :id")
    suspend fun updateProgress(id: String, progress: Int, status: String)

    @Query("UPDATE iso_records SET isVerified = :isVerified, sha256Computed = :computed WHERE id = :id")
    suspend fun updateVerification(id: String, isVerified: Boolean, computed: String)

    @Query("UPDATE iso_records SET localFilePath = :localFilePath WHERE id = :id")
    suspend fun updateFilePath(id: String, localFilePath: String)
}

@Dao
interface SnapshotDao {
    @Query("SELECT * FROM snapshot_records ORDER BY timestamp DESC")
    fun getAllSnapshotsFlow(): Flow<List<SnapshotRecord>>

    @Query("SELECT * FROM snapshot_records WHERE vmId = :vmId ORDER BY timestamp DESC")
    fun getSnapshotsForVm(vmId: String): Flow<List<SnapshotRecord>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSnapshot(snapshot: SnapshotRecord)

    @Delete
    suspend fun deleteSnapshot(snapshot: SnapshotRecord)
}

@Dao
interface AuditLogDao {
    @Query("SELECT * FROM audit_log_records ORDER BY timestamp DESC LIMIT 200")
    fun getRecentLogsFlow(): Flow<List<AuditLogRecord>>

    @Query("SELECT * FROM audit_log_records ORDER BY timestamp DESC LIMIT 200")
    suspend fun getRecentLogsList(): List<AuditLogRecord>

    @Insert
    suspend fun insertLog(log: AuditLogRecord)

    @Query("DELETE FROM audit_log_records")
    suspend fun clearLogs()
}

@Dao
interface CustomIsoDao {
    @Query("SELECT * FROM custom_iso_records ORDER BY createdDate DESC")
    fun getAllCustomIsosFlow(): Flow<List<CustomIsoRecord>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCustomIso(record: CustomIsoRecord)

    @Delete
    suspend fun deleteCustomIso(record: CustomIsoRecord)
}

@Dao
interface SystemHealthMetricDao {
    @Query("SELECT * FROM system_health_metrics ORDER BY timestamp DESC LIMIT :limit")
    fun getRecentMetricsFlow(limit: Int = 100): Flow<List<com.example.model.SystemHealthMetricEntity>>

    @Query("SELECT * FROM system_health_metrics ORDER BY timestamp DESC LIMIT :limit")
    suspend fun getRecentMetricsList(limit: Int = 100): List<com.example.model.SystemHealthMetricEntity>

    @Query("SELECT * FROM system_health_metrics WHERE timestamp >= :sinceMs ORDER BY timestamp ASC")
    fun getMetricsSinceFlow(sinceMs: Long): Flow<List<com.example.model.SystemHealthMetricEntity>>

    @Query("SELECT * FROM system_health_metrics ORDER BY timestamp DESC LIMIT 1")
    fun getLatestMetricFlow(): Flow<com.example.model.SystemHealthMetricEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMetric(metric: com.example.model.SystemHealthMetricEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMetrics(metrics: List<com.example.model.SystemHealthMetricEntity>)

    @Query("SELECT COUNT(*) FROM system_health_metrics")
    suspend fun getCount(): Int

    @Query("DELETE FROM system_health_metrics WHERE timestamp < :cutoffMs")
    suspend fun deleteOldMetrics(cutoffMs: Long): Int

    @Query("DELETE FROM system_health_metrics")
    suspend fun clearAll()
}
