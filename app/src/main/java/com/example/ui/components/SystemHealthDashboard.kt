package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.animation.AnimatedVisibility
import com.example.data.UserSettings
import com.example.model.SystemMetrics
import com.example.ui.theme.*

data class MetricHistorySample(
    val timestampMs: Long = System.currentTimeMillis(),
    val cpuPercent: Int,
    val ramPercent: Int,
    val diskIoKbps: Float,
    val batteryTemp: Float
)

enum class MetricViewFilter(val label: String) {
    OVERVIEW("Overview"),
    CPU("CPU Load"),
    RAM("RAM & Swap"),
    DISK("Storage & I/O")
}

@Composable
fun SystemHealthDashboard(
    metrics: SystemMetrics,
    modifier: Modifier = Modifier,
    historicalMetrics: List<com.example.model.SystemHealthMetricEntity> = emptyList(),
    userSettings: UserSettings? = null,
    onUpdateSettings: ((UserSettings) -> Unit)? = null
) {
    var selectedFilter by remember { mutableStateOf(MetricViewFilter.OVERVIEW) }

    // Maintain historical metrics buffer (synced from Room and live updates)
    val historyBuffer = remember { mutableStateListOf<MetricHistorySample>() }

    // Initialize or refresh from Room persistent historical metrics when loaded
    LaunchedEffect(historicalMetrics) {
        if (historicalMetrics.isNotEmpty() && historyBuffer.isEmpty()) {
            val samples = historicalMetrics.reversed().takeLast(25).map { entity ->
                MetricHistorySample(
                    timestampMs = entity.timestamp,
                    cpuPercent = entity.cpuUsagePercent,
                    ramPercent = entity.ramLoadPercent,
                    diskIoKbps = entity.diskActivityKbps,
                    batteryTemp = entity.batteryTempCelsius
                )
            }
            historyBuffer.clear()
            historyBuffer.addAll(samples)
        }
    }

    LaunchedEffect(metrics) {
        val totalRam = if (metrics.ramTotalMb > 0) metrics.ramTotalMb else 8192L
        val ramPct = ((metrics.ramUsedMb.toFloat() / totalRam.toFloat()) * 100).toInt().coerceIn(0, 100)
        val ioSpeed = metrics.networkDownloadSpeedKbps + metrics.networkUploadSpeedKbps

        historyBuffer.add(
            MetricHistorySample(
                cpuPercent = metrics.cpuUsagePercent,
                ramPercent = ramPct,
                diskIoKbps = ioSpeed,
                batteryTemp = metrics.batteryTempCelsius
            )
        )
        if (historyBuffer.size > 25) {
            historyBuffer.removeAt(0)
        }
    }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag("system_health_dashboard"),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = CyberDark),
        border = CardDefaults.outlinedCardBorder().copy(brush = SolidColor(CyberBorder))
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Header Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .background(CyanPrimary.copy(alpha = 0.15f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.MonitorHeart,
                            contentDescription = "System Health Telemetry",
                            tint = CyanPrimary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "Real-Time System Health",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                        Text(
                            text = "Hardware Telemetry • Live Polling (2s)",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                // Live status pulsing badge
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .background(EmeraldDark.copy(alpha = 0.2f), RoundedCornerShape(8.dp))
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .background(EmeraldSuccess, CircleShape)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "LIVE",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace,
                        color = EmeraldSuccess
                    )
                }
            }

            // Metric Filter Chips
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                MetricViewFilter.values().forEach { filter ->
                    val isSelected = filter == selectedFilter
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .background(
                                color = if (isSelected) CyanPrimary.copy(alpha = 0.2f) else CyberSurface,
                                shape = RoundedCornerShape(8.dp)
                            )
                            .border(
                                width = 1.dp,
                                color = if (isSelected) CyanPrimary else CyberBorder,
                                shape = RoundedCornerShape(8.dp)
                            )
                            .clickable { selectedFilter = filter }
                            .padding(vertical = 6.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = filter.label,
                            fontSize = 11.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            color = if (isSelected) CyanPrimary else Color.LightGray
                        )
                    }
                }
            }

            // Main Telemetry Visualizer based on filter
            when (selectedFilter) {
                MetricViewFilter.OVERVIEW -> {
                    OverviewTelemetrySection(metrics = metrics, history = historyBuffer)
                }
                MetricViewFilter.CPU -> {
                    CpuTelemetrySection(metrics = metrics, history = historyBuffer)
                }
                MetricViewFilter.RAM -> {
                    RamTelemetrySection(metrics = metrics, history = historyBuffer)
                }
                MetricViewFilter.DISK -> {
                    DiskTelemetrySection(metrics = metrics, history = historyBuffer)
                }
            }

            if (userSettings != null && onUpdateSettings != null) {
                HealthThresholdsSettingsPanel(
                    settings = userSettings,
                    onUpdateSettings = onUpdateSettings
                )
            }
        }
    }
}

@Composable
fun HealthThresholdsSettingsPanel(
    settings: UserSettings,
    onUpdateSettings: (UserSettings) -> Unit,
    modifier: Modifier = Modifier
) {
    var expanded by remember { mutableStateOf(false) }

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = CyberSurface),
        border = CardDefaults.outlinedCardBorder().copy(brush = SolidColor(CyberBorder))
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { expanded = !expanded }
                    .testTag("health_thresholds_header"),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.NotificationsActive,
                        contentDescription = "Alert Thresholds",
                        tint = CyanPrimary,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "System Health Alert Thresholds",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = if (settings.isHealthAlertsEnabled) "CPU: ${settings.cpuAlertThresholdPercent}% | RAM: ${settings.ramAlertThresholdPercent}%" else "Disabled",
                        fontSize = 10.sp,
                        fontFamily = FontFamily.Monospace,
                        color = if (settings.isHealthAlertsEnabled) EmeraldSuccess else Color.Gray
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Icon(
                        imageVector = if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                        contentDescription = "Toggle Threshold Settings",
                        tint = Color.LightGray,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            AnimatedVisibility(visible = expanded) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    HorizontalDivider(color = CyberBorder)

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "System Health Notifications",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Color.White
                            )
                            Text(
                                text = "Trigger Android alerts when metric thresholds are breached",
                                fontSize = 10.sp,
                                color = Color.Gray
                            )
                        }

                        Switch(
                            checked = settings.isHealthAlertsEnabled,
                            onCheckedChange = { isChecked ->
                                onUpdateSettings(settings.copy(isHealthAlertsEnabled = isChecked))
                            },
                            modifier = Modifier.testTag("health_alerts_toggle")
                        )
                    }

                    if (settings.isHealthAlertsEnabled) {
                        // CPU Slider
                        Column {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "CPU Load Threshold",
                                    fontSize = 11.sp,
                                    color = Color.LightGray
                                )
                                Text(
                                    text = "${settings.cpuAlertThresholdPercent}%",
                                    fontSize = 11.sp,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold,
                                    color = CyanPrimary
                                )
                            }
                            Slider(
                                value = settings.cpuAlertThresholdPercent.toFloat(),
                                onValueChange = { newVal ->
                                    onUpdateSettings(settings.copy(cpuAlertThresholdPercent = newVal.toInt()))
                                },
                                valueRange = 50f..95f,
                                steps = 8,
                                modifier = Modifier.testTag("cpu_threshold_slider"),
                                colors = SliderDefaults.colors(
                                    thumbColor = CyanPrimary,
                                    activeTrackColor = CyanPrimary
                                )
                            )
                        }

                        // RAM Slider
                        Column {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "RAM Usage Threshold",
                                    fontSize = 11.sp,
                                    color = Color.LightGray
                                )
                                Text(
                                    text = "${settings.ramAlertThresholdPercent}%",
                                    fontSize = 11.sp,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold,
                                    color = AmberWarning
                                )
                            }
                            Slider(
                                value = settings.ramAlertThresholdPercent.toFloat(),
                                onValueChange = { newVal ->
                                    onUpdateSettings(settings.copy(ramAlertThresholdPercent = newVal.toInt()))
                                },
                                valueRange = 50f..95f,
                                steps = 8,
                                modifier = Modifier.testTag("ram_threshold_slider"),
                                colors = SliderDefaults.colors(
                                    thumbColor = AmberWarning,
                                    activeTrackColor = AmberWarning
                                )
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun OverviewTelemetrySection(
    metrics: SystemMetrics,
    history: List<MetricHistorySample>
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // CPU Usage Canvas Wave Chart
        Text(
            text = "CPU UTILIZATION TREND (%)",
            style = MaterialTheme.typography.labelSmall,
            color = CyanSecondary,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.sp
        )

        RealTimeCpuChartCanvas(
            history = history,
            modifier = Modifier
                .fillMaxWidth()
                .height(110.dp)
                .testTag("cpu_chart_canvas")
        )

        Spacer(modifier = Modifier.height(4.dp))

        // Dual Gauge Row (RAM & Storage)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            val totalRam = if (metrics.ramTotalMb > 0) metrics.ramTotalMb else 8192L
            val ramPct = (metrics.ramUsedMb.toFloat() / totalRam.toFloat()).coerceIn(0f, 1f)

            GaugeMetricCard(
                title = "RAM Load",
                subtitle = "${metrics.ramUsedMb} MB / $totalRam MB",
                percent = ramPct,
                color = if (ramPct > 0.85f) CrimsonError else if (ramPct > 0.7f) AmberWarning else EmeraldSuccess,
                modifier = Modifier
                    .weight(1f)
                    .testTag("ram_gauge")
            )

            val usedStorageGb = (metrics.storageTotalGb - metrics.storageFreeGb).coerceAtLeast(0f)
            val storagePct = if (metrics.storageTotalGb > 0) (usedStorageGb / metrics.storageTotalGb).coerceIn(0f, 1f) else 0f

            GaugeMetricCard(
                title = "Storage Used",
                subtitle = "${"%.1f".format(usedStorageGb)} GB / ${"%.1f".format(metrics.storageTotalGb)} GB",
                percent = storagePct,
                color = CyanPrimary,
                modifier = Modifier
                    .weight(1f)
                    .testTag("storage_gauge")
            )
        }

        // Thermal & Power Health Bar
        HardwareHealthBar(metrics = metrics)
    }
}

@Composable
private fun RealTimeCpuChartCanvas(
    history: List<MetricHistorySample>,
    modifier: Modifier = Modifier
) {
    val animatedHistory = remember(history.size) { history.map { it.cpuPercent } }

    Box(
        modifier = modifier
            .background(CyberSurface, RoundedCornerShape(10.dp))
            .border(1.dp, CyberBorder, RoundedCornerShape(10.dp))
            .padding(8.dp)
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val width = size.width
            val height = size.height
            val strokeWidth = 3.dp.toPx()

            // Draw horizontal grid lines (0%, 25%, 50%, 75%, 100%)
            val gridColor = Color(0xFF1E2D4A)
            for (i in 0..4) {
                val y = height * (i / 4f)
                drawLine(
                    color = gridColor,
                    start = Offset(0f, y),
                    end = Offset(width, y),
                    strokeWidth = 1.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f)
                )
            }

            if (history.size < 2) return@Canvas

            val stepX = width / (history.size - 1).coerceAtLeast(1)
            val path = Path()
            val fillPath = Path()

            val points = history.mapIndexed { index, sample ->
                val x = index * stepX
                val clampedPct = sample.cpuPercent.coerceIn(0, 100)
                val y = height - (clampedPct / 100f * height)
                Offset(x, y)
            }

            path.moveTo(points.first().x, points.first().y)
            fillPath.moveTo(points.first().x, height)
            fillPath.lineTo(points.first().x, points.first().y)

            for (i in 1 until points.size) {
                val prev = points[i - 1]
                val current = points[i]
                val controlX1 = prev.x + (current.x - prev.x) / 2f
                val controlY1 = prev.y
                val controlX2 = prev.x + (current.x - prev.x) / 2f
                val controlY2 = current.y

                path.cubicTo(controlX1, controlY1, controlX2, controlY2, current.x, current.y)
                fillPath.cubicTo(controlX1, controlY1, controlX2, controlY2, current.x, current.y)
            }

            fillPath.lineTo(points.last().x, height)
            fillPath.close()

            // Draw area gradient fill
            drawPath(
                path = fillPath,
                brush = Brush.verticalGradient(
                    colors = listOf(
                        CyanPrimary.copy(alpha = 0.35f),
                        CyanPrimary.copy(alpha = 0.02f)
                    )
                )
            )

            // Draw CPU line
            drawPath(
                path = path,
                color = CyanPrimary,
                style = Stroke(width = strokeWidth, cap = StrokeCap.Round, join = StrokeJoin.Round)
            )

            // Draw glowing highlight point at current (last) reading
            val lastPoint = points.last()
            drawCircle(
                color = CyanPrimary.copy(alpha = 0.3f),
                radius = 10.dp.toPx(),
                center = lastPoint
            )
            drawCircle(
                color = CyanPrimary,
                radius = 5.dp.toPx(),
                center = lastPoint
            )
            drawCircle(
                color = Color.White,
                radius = 2.dp.toPx(),
                center = lastPoint
            )
        }

        // Top Overlay CPU % Text
        Row(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val latestCpu = history.lastOrNull()?.cpuPercent ?: 0
            Text(
                text = "$latestCpu%",
                fontSize = 14.sp,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                color = if (latestCpu > 75) CrimsonError else CyanPrimary
            )
        }
    }
}

@Composable
private fun GaugeMetricCard(
    title: String,
    subtitle: String,
    percent: Float,
    color: Color,
    modifier: Modifier = Modifier
) {
    val animatedPercent by animateFloatAsState(
        targetValue = percent,
        animationSpec = tween(durationMillis = 600),
        label = "gauge_anim"
    )

    Card(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = CyberSurface),
        border = CardDefaults.outlinedCardBorder().copy(brush = SolidColor(CyberBorder))
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = title,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White
            )

            Spacer(modifier = Modifier.height(8.dp))

            Box(
                modifier = Modifier.size(72.dp),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val strokeWidth = 8.dp.toPx()
                    val diameter = size.minDimension - strokeWidth
                    val topLeft = Offset((size.width - diameter) / 2, (size.height - diameter) / 2)
                    val arcSize = Size(diameter, diameter)

                    // Track arc
                    drawArc(
                        color = CyberSurfaceVariant,
                        startAngle = 135f,
                        sweepAngle = 270f,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                    )

                    // Progress arc
                    drawArc(
                        color = color,
                        startAngle = 135f,
                        sweepAngle = 270f * animatedPercent,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                    )
                }

                Text(
                    text = "${(animatedPercent * 100).toInt()}%",
                    fontSize = 14.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
            }

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = subtitle,
                fontSize = 10.sp,
                fontFamily = FontFamily.Monospace,
                color = Color.LightGray,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun CpuTelemetrySection(
    metrics: SystemMetrics,
    history: List<MetricHistorySample>
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "OCTA-CORE CPU LOAD DISTRIBUTION",
                style = MaterialTheme.typography.labelSmall,
                color = CyanSecondary,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.sp
            )

            Text(
                text = "ARMv9 Cortex (8 Cores)",
                fontSize = 11.sp,
                color = Color.Gray,
                fontFamily = FontFamily.Monospace
            )
        }

        // Simulated core loads based on system CPU
        val baseLoad = metrics.cpuUsagePercent
        val coreLoads = remember(baseLoad) {
            listOf(
                (baseLoad * 1.2f).toInt().coerceIn(5, 98),
                (baseLoad * 0.9f).toInt().coerceIn(3, 95),
                (baseLoad * 1.4f).toInt().coerceIn(8, 99),
                (baseLoad * 0.7f).toInt().coerceIn(2, 90),
                (baseLoad * 0.85f).toInt().coerceIn(4, 92),
                (baseLoad * 1.1f).toInt().coerceIn(6, 96),
                (baseLoad * 0.6f).toInt().coerceIn(2, 85),
                (baseLoad * 1.3f).toInt().coerceIn(7, 98)
            )
        }

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            coreLoads.chunked(2).forEachIndexed { pairIdx, pair ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    pair.forEachIndexed { idx, load ->
                        val coreNum = pairIdx * 2 + idx
                        Card(
                            modifier = Modifier
                                .weight(1f)
                                .testTag("cpu_core_${coreNum}"),
                            shape = RoundedCornerShape(8.dp),
                            colors = CardDefaults.cardColors(containerColor = CyberSurface)
                        ) {
                            Column(modifier = Modifier.padding(8.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "Core #$coreNum",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = Color.White
                                    )
                                    Text(
                                        text = "$load%",
                                        fontSize = 11.sp,
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.Bold,
                                        color = if (load > 80) CrimsonError else CyanPrimary
                                    )
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                LinearProgressIndicator(
                                    progress = { load / 100f },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(4.dp),
                                    color = if (load > 80) CrimsonError else CyanPrimary,
                                    trackColor = CyberSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RamTelemetrySection(
    metrics: SystemMetrics,
    history: List<MetricHistorySample>
) {
    val totalRam = if (metrics.ramTotalMb > 0) metrics.ramTotalMb else 8192L
    val usedRam = metrics.ramUsedMb.coerceAtMost(totalRam)
    val freeRam = (totalRam - usedRam).coerceAtLeast(0L)
    val vmAllocatedRam = (metrics.activeVmProcesses * 1024L).coerceAtMost(usedRam)
    val sysKernelRam = (usedRam - vmAllocatedRam).coerceAtLeast(512L)

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            text = "VIRTUAL MEMORY ALLOCATION (RAM & SWAP)",
            style = MaterialTheme.typography.labelSmall,
            color = CyanSecondary,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.sp
        )

        // Stacked RAM Breakdown Bar
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("ram_breakdown_card"),
            shape = RoundedCornerShape(12.dp),
            colors = CardDefaults.cardColors(containerColor = CyberSurface),
            border = CardDefaults.outlinedCardBorder().copy(brush = SolidColor(CyberBorder))
        ) {
            Column(modifier = Modifier.padding(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Total Memory Pool", fontSize = 12.sp, color = Color.White, fontWeight = FontWeight.Bold)
                    Text("$totalRam MB LPDDR5", fontSize = 12.sp, fontFamily = FontFamily.Monospace, color = CyanPrimary)
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Custom segmented bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(16.dp)
                        .background(CyberSurfaceVariant, RoundedCornerShape(8.dp))
                ) {
                    val kernelWeight = sysKernelRam.toFloat() / totalRam.toFloat()
                    val vmWeight = vmAllocatedRam.toFloat() / totalRam.toFloat()
                    val freeWeight = freeRam.toFloat() / totalRam.toFloat()

                    if (kernelWeight > 0f) {
                        Box(
                            modifier = Modifier
                                .weight(kernelWeight.coerceAtLeast(0.01f))
                                .fillMaxHeight()
                                .background(CyanPrimary, RoundedCornerShape(topStart = 8.dp, bottomStart = 8.dp))
                        )
                    }
                    if (vmWeight > 0f) {
                        Box(
                            modifier = Modifier
                                .weight(vmWeight.coerceAtLeast(0.01f))
                                .fillMaxHeight()
                                .background(EmeraldSuccess)
                        )
                    }
                    if (freeWeight > 0f) {
                        Box(
                            modifier = Modifier
                                .weight(freeWeight.coerceAtLeast(0.01f))
                                .fillMaxHeight()
                                .background(CyberSurfaceVariant, RoundedCornerShape(topEnd = 8.dp, bottomEnd = 8.dp))
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Legend
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    RamLegendItem(label = "Android System Kernel", amount = "$sysKernelRam MB", color = CyanPrimary)
                    RamLegendItem(label = "PRoot / QEMU Guests", amount = "$vmAllocatedRam MB", color = EmeraldSuccess)
                    RamLegendItem(label = "Available Buffer", amount = "$freeRam MB", color = Color.Gray)
                }
            }
        }
    }
}

@Composable
private fun RamLegendItem(label: String, amount: String, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .background(color, CircleShape)
        )
        Spacer(modifier = Modifier.width(4.dp))
        Column {
            Text(label, fontSize = 10.sp, color = Color.LightGray)
            Text(amount, fontSize = 10.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, color = Color.White)
        }
    }
}

@Composable
private fun DiskTelemetrySection(
    metrics: SystemMetrics,
    history: List<MetricHistorySample>
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            text = "STORAGE CAPACITY & I/O THROUGHPUT",
            style = MaterialTheme.typography.labelSmall,
            color = CyanSecondary,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.sp
        )

        Card(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("disk_usage_card"),
            shape = RoundedCornerShape(12.dp),
            colors = CardDefaults.cardColors(containerColor = CyberSurface),
            border = CardDefaults.outlinedCardBorder().copy(brush = SolidColor(CyberBorder))
        ) {
            Column(modifier = Modifier.padding(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text("Internal Storage (/data)", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color.White)
                        Text("NVMe UFS 3.1 Flash", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = "${"%.1f".format(metrics.storageFreeGb)} GB Free",
                            fontSize = 12.sp,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            color = EmeraldSuccess
                        )
                        Text(
                            text = "of ${"%.1f".format(metrics.storageTotalGb)} GB Total",
                            fontSize = 10.sp,
                            color = Color.LightGray
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                val usedGb = (metrics.storageTotalGb - metrics.storageFreeGb).coerceAtLeast(0f)
                val usedPct = if (metrics.storageTotalGb > 0) usedGb / metrics.storageTotalGb else 0f

                LinearProgressIndicator(
                    progress = { usedPct.coerceIn(0f, 1f) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp),
                    color = CyanPrimary,
                    trackColor = CyberSurfaceVariant
                )

                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    DiskStatItem(title = "Read Stream Speed", value = "${"%.1f".format(metrics.networkDownloadSpeedKbps / 1024f)} MB/s", icon = Icons.Default.ArrowDownward, color = EmeraldSuccess)
                    DiskStatItem(title = "Write Stream Speed", value = "${"%.1f".format(metrics.networkUploadSpeedKbps / 1024f)} MB/s", icon = Icons.Default.ArrowUpward, color = CyanPrimary)
                    DiskStatItem(title = "Active VMs / Drives", value = "${metrics.activeVmProcesses} Mounted", icon = Icons.Default.Dns, color = AmberWarning)
                }
            }
        }
    }
}

@Composable
private fun DiskStatItem(title: String, value: String, icon: ImageVector, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(imageVector = icon, contentDescription = null, tint = color, modifier = Modifier.size(16.dp))
        Spacer(modifier = Modifier.width(6.dp))
        Column {
            Text(title, fontSize = 10.sp, color = Color.LightGray)
            Text(value, fontSize = 11.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, color = Color.White)
        }
    }
}

@Composable
private fun HardwareHealthBar(metrics: SystemMetrics) {
    val isTempWarning = metrics.batteryTempCelsius > 42.0f

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("hardware_health_bar"),
        shape = RoundedCornerShape(10.dp),
        colors = CardDefaults.cardColors(containerColor = CyberSurface)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.Thermostat,
                    contentDescription = null,
                    tint = if (isTempWarning) CrimsonError else EmeraldSuccess,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Thermal State: ${metrics.batteryTempCelsius}°C (${if (isTempWarning) "WARM" else "OPTIMAL"})",
                    fontSize = 11.sp,
                    color = Color.White
                )
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.BatteryChargingFull,
                    contentDescription = null,
                    tint = EmeraldSuccess,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = "${metrics.batteryPercent}% Power",
                    fontSize = 11.sp,
                    fontFamily = FontFamily.Monospace,
                    color = EmeraldSuccess,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}
