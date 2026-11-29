package com.example.service

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import com.example.model.AuditLogRecord
import com.example.model.IsoRecord
import com.example.model.RepairExecutionState
import com.example.model.SnapshotRecord
import com.example.model.SystemMetrics
import com.example.ui.components.MetricHistorySample
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object DataExportService {

    fun exportHealthAndLogsAsJson(
        context: Context,
        metrics: SystemMetrics,
        repairState: RepairExecutionState,
        auditLogs: List<AuditLogRecord>,
        snapshots: List<SnapshotRecord> = emptyList(),
        isos: List<IsoRecord> = emptyList(),
        metricHistory: List<MetricHistorySample> = emptyList()
    ): File {
        val root = JSONObject()
        val dateFormat = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.US)

        root.put("exportTimestamp", dateFormat.format(Date()))
        root.put("deviceModel", "Motorola Moto G (2025)")
        root.put("platform", "Android / NexusOS Rootless Deployment Hub")

        // System Health Metrics
        val metricsJson = JSONObject().apply {
            put("cpuUsagePercent", metrics.cpuUsagePercent)
            put("ramUsedMb", metrics.ramUsedMb)
            put("ramTotalMb", metrics.ramTotalMb)
            put("ramUsagePercent", if (metrics.ramTotalMb > 0) (metrics.ramUsedMb * 100 / metrics.ramTotalMb) else 0)
            put("storageFreeGb", metrics.storageFreeGb)
            put("storageTotalGb", metrics.storageTotalGb)
            put("batteryPercent", metrics.batteryPercent)
            put("batteryTempCelsius", metrics.batteryTempCelsius)
            put("isCharging", metrics.isCharging)
            put("networkDownloadSpeedKbps", metrics.networkDownloadSpeedKbps)
            put("networkUploadSpeedKbps", metrics.networkUploadSpeedKbps)
            put("activeVmProcesses", metrics.activeVmProcesses)
        }
        root.put("currentSystemMetrics", metricsJson)

        // Telemetry Samples History
        val historyArray = JSONArray()
        metricHistory.forEach { sample ->
            val sampleObj = JSONObject().apply {
                put("timestampMs", sample.timestampMs)
                put("timestampIso", dateFormat.format(Date(sample.timestampMs)))
                put("cpuPercent", sample.cpuPercent)
                put("ramPercent", sample.ramPercent)
                put("diskIoKbps", sample.diskIoKbps)
                put("batteryTempCelsius", sample.batteryTemp)
            }
            historyArray.put(sampleObj)
        }
        root.put("metricHistorySamples", historyArray)

        // Repair State & Logs
        val repairObj = JSONObject().apply {
            put("activeToolId", repairState.activeToolId ?: "none")
            put("targetOs", repairState.targetOs?.label ?: "Universal")
            put("currentStep", repairState.currentStep)
            put("progressPercent", repairState.progressPercent)
            put("isRunning", repairState.isRunning)
            put("isCompleted", repairState.isCompleted)
            put("success", repairState.success)
            put("summaryReport", repairState.summaryReport ?: "")

            val repairLogsArray = JSONArray()
            repairState.logOutput.forEach { line ->
                repairLogsArray.put(line)
            }
            put("repairConsoleOutput", repairLogsArray)

            // Live progress details
            val liveObj = JSONObject().apply {
                put("activeStage", repairState.liveProgress.activeStage.name)
                put("overallPercent", repairState.liveProgress.overallPercent)
                put("stagePercent", repairState.liveProgress.stagePercent)
                put("currentActivity", repairState.liveProgress.currentActivity)
                put("sectorsScanned", repairState.liveProgress.sectorsScanned)
                put("filesRestoredCount", repairState.liveProgress.filesRestoredCount)
                put("totalBytesRestored", repairState.liveProgress.totalBytesRestored)
                put("throughputMBps", repairState.liveProgress.throughputMBps)
                put("bootSectorVerified", repairState.liveProgress.bootSectorVerified)
            }
            put("liveTelemetry", liveObj)
        }
        root.put("systemRepairState", repairObj)

        // Audit Log History
        val auditArray = JSONArray()
        auditLogs.forEach { log ->
            val logObj = JSONObject().apply {
                put("id", log.id)
                put("timestamp", log.timestamp)
                put("timestampIso", dateFormat.format(Date(log.timestamp)))
                put("category", log.category)
                put("action", log.action)
                put("details", log.details)
                put("status", log.status)
                put("isEncrypted", log.isEncrypted)
            }
            auditArray.put(logObj)
        }
        root.put("auditLogs", auditArray)

        // Snapshots
        val snapshotArray = JSONArray()
        snapshots.forEach { snap ->
            val snapObj = JSONObject().apply {
                put("id", snap.id)
                put("name", snap.name)
                put("baseDistro", snap.baseDistro)
                put("sizeMb", snap.sizeMb)
                put("checksum", snap.checksum)
                put("timestamp", snap.timestamp)
            }
            snapshotArray.put(snapObj)
        }
        root.put("virtualSnapshots", snapshotArray)

        // ISO Catalog
        val isoArray = JSONArray()
        isos.forEach { iso ->
            val isoObj = JSONObject().apply {
                put("id", iso.id)
                put("name", iso.name)
                put("distroId", iso.distroId)
                put("architecture", iso.architecture)
                put("sizeBytes", iso.sizeBytes)
                put("isVerified", iso.isVerified)
                put("isBuiltCustom", iso.isBuiltCustom)
            }
            isoArray.put(isoObj)
        }
        root.put("isoCatalog", isoArray)

        // Write to exports folder
        val exportsDir = File(context.filesDir, "exports")
        exportsDir.mkdirs()
        val exportFile = File(exportsDir, "NexusOS_Data_Export_${System.currentTimeMillis()}.json")
        FileOutputStream(exportFile).use { fos ->
            fos.write(root.toString(2).toByteArray(Charsets.UTF_8))
        }

        return exportFile
    }

    fun exportHealthAndLogsAsCsv(
        context: Context,
        metrics: SystemMetrics,
        repairState: RepairExecutionState,
        auditLogs: List<AuditLogRecord>,
        snapshots: List<SnapshotRecord> = emptyList(),
        isos: List<IsoRecord> = emptyList(),
        metricHistory: List<MetricHistorySample> = emptyList()
    ): File {
        val sb = StringBuilder()
        val dateFormat = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US)

        sb.append("# NEXUS-OS DATA EXPORT REPORT\n")
        sb.append("# Generated: ").append(dateFormat.format(Date())).append("\n")
        sb.append("# Device: Motorola Moto G (2025) Host\n\n")

        // SECTION 1: SYSTEM HEALTH METRICS
        sb.append("=== CURRENT SYSTEM HEALTH METRICS ===\n")
        sb.append("Metric,Value,Unit\n")
        sb.append("CPU Usage,").append(metrics.cpuUsagePercent).append(",%\n")
        sb.append("RAM Used,").append(metrics.ramUsedMb).append(",MB\n")
        sb.append("RAM Total,").append(metrics.ramTotalMb).append(",MB\n")
        sb.append("Storage Free,").append("%.2f".format(metrics.storageFreeGb)).append(",GB\n")
        sb.append("Storage Total,").append("%.2f".format(metrics.storageTotalGb)).append(",GB\n")
        sb.append("Battery Percent,").append(metrics.batteryPercent).append(",%\n")
        sb.append("Battery Temperature,").append(metrics.batteryTempCelsius).append(",Celsius\n")
        sb.append("Download Speed,").append("%.1f".format(metrics.networkDownloadSpeedKbps)).append(",Kbps\n")
        sb.append("Upload Speed,").append("%.1f".format(metrics.networkUploadSpeedKbps)).append(",Kbps\n")
        sb.append("Active VMs,").append(metrics.activeVmProcesses).append(",Count\n\n")

        // SECTION 2: METRIC HISTORY SAMPLES
        sb.append("=== TELEMETRY HISTORY SAMPLES ===\n")
        sb.append("Timestamp,CPU_Percent,RAM_Percent,Disk_IO_Kbps,Battery_Temp_C\n")
        if (metricHistory.isEmpty()) {
            sb.append(dateFormat.format(Date())).append(",")
                .append(metrics.cpuUsagePercent).append(",")
                .append(if (metrics.ramTotalMb > 0) metrics.ramUsedMb * 100 / metrics.ramTotalMb else 0).append(",")
                .append("%.1f".format(metrics.networkDownloadSpeedKbps)).append(",")
                .append(metrics.batteryTempCelsius).append("\n")
        } else {
            metricHistory.forEach { sample ->
                sb.append(dateFormat.format(Date(sample.timestampMs))).append(",")
                    .append(sample.cpuPercent).append(",")
                    .append(sample.ramPercent).append(",")
                    .append("%.1f".format(sample.diskIoKbps)).append(",")
                    .append("%.1f".format(sample.batteryTemp)).append("\n")
            }
        }
        sb.append("\n")

        // SECTION 3: SYSTEM REPAIR LOGS
        sb.append("=== REPAIR TASK STATE & CONSOLE LOGS ===\n")
        sb.append("Parameter,Value\n")
        sb.append("Active Tool ID,").append(repairState.activeToolId ?: "None").append("\n")
        sb.append("Target OS,").append(repairState.targetOs?.label ?: "Universal").append("\n")
        sb.append("Current Step,").append(escapeCsv(repairState.currentStep)).append("\n")
        sb.append("Progress Percent,").append(repairState.progressPercent).append("%\n")
        sb.append("Status,").append(if (repairState.isRunning) "RUNNING" else if (repairState.isCompleted) (if (repairState.success) "SUCCESS" else "FAILED") else "IDLE").append("\n")
        sb.append("Summary,").append(escapeCsv(repairState.summaryReport ?: "")).append("\n\n")

        sb.append("Repair Log Console Line\n")
        repairState.logOutput.forEach { line ->
            sb.append(escapeCsv(line)).append("\n")
        }
        sb.append("\n")

        // SECTION 4: SYSTEM AUDIT LOGS
        sb.append("=== SYSTEM & SECURITY AUDIT LOGS ===\n")
        sb.append("ID,Timestamp,Category,Action,Status,Encrypted,Details\n")
        auditLogs.forEach { log ->
            sb.append(log.id).append(",")
                .append(dateFormat.format(Date(log.timestamp))).append(",")
                .append(escapeCsv(log.category)).append(",")
                .append(escapeCsv(log.action)).append(",")
                .append(log.status).append(",")
                .append(log.isEncrypted).append(",")
                .append(escapeCsv(log.details)).append("\n")
        }
        sb.append("\n")

        // SECTION 5: SNAPSHOTS
        sb.append("=== VIRTUAL MACHINE SNAPSHOTS ===\n")
        sb.append("ID,Name,BaseDistro,SizeMB,Checksum,Timestamp\n")
        snapshots.forEach { snap ->
            sb.append(snap.id).append(",")
                .append(escapeCsv(snap.name)).append(",")
                .append(escapeCsv(snap.baseDistro)).append(",")
                .append(snap.sizeMb).append(",")
                .append(snap.checksum).append(",")
                .append(dateFormat.format(Date(snap.timestamp))).append("\n")
        }

        val exportsDir = File(context.filesDir, "exports")
        exportsDir.mkdirs()
        val exportFile = File(exportsDir, "NexusOS_Data_Export_${System.currentTimeMillis()}.csv")
        FileOutputStream(exportFile).use { fos ->
            fos.write(sb.toString().toByteArray(Charsets.UTF_8))
        }

        return exportFile
    }

    private fun escapeCsv(value: String): String {
        if (value.contains(",") || value.contains("\"") || value.contains("\n")) {
            return "\"" + value.replace("\"", "\"\"") + "\""
        }
        return value
    }

    fun shareExportFile(context: Context, file: File): Boolean {
        return try {
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = if (file.extension == "json") "application/json" else "text/csv"
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val chooser = Intent.createChooser(intent, "Export NexusOS Data")
            chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(chooser)
            true
        } catch (e: Exception) {
            false
        }
    }
}
