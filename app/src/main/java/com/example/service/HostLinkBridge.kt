package com.example.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import androidx.core.content.ContextCompat
import com.example.model.HostLinkStatus
import com.example.model.SystemMetrics
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.ByteArrayOutputStream
import java.net.Inet4Address
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.Socket
import java.security.MessageDigest
import java.security.SecureRandom
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

data class LocalInterfaceEndpoint(
    val interfaceName: String,
    val ipAddress: String,
    val transportLabel: String,
    val isUsbTether: Boolean
)

class HostLinkBridge(
    private val context: Context? = null,
    private val metricsProvider: () -> SystemMetrics = { SystemMetrics() },
    private val onNotification: (title: String, message: String) -> Unit,
    private val onAuditLog: (category: String, action: String, details: String, status: String) -> Unit
) {
    companion object {
        private const val ACTION_USB_STATE = "android.hardware.usb.action.USB_STATE"
        private const val MAX_REQUEST_HEADER_BYTES = 16 * 1024
        private const val MAX_REQUEST_BODY_BYTES = 64 * 1024
        private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
        private val EMPTY_BODY = ByteArray(0).toRequestBody(null)

        fun generateSecureToken(): String {
            val bytes = ByteArray(24)
            SecureRandom().nextBytes(bytes)
            return "nx_" + bytes.joinToString("") { "%02x".format(it) }
        }

        fun constantTimeEquals(a: String, b: String): Boolean {
            return MessageDigest.isEqual(
                a.toByteArray(Charsets.UTF_8),
                b.toByteArray(Charsets.UTF_8)
            )
        }

        fun validateHttpEndpoint(rawUrl: String): String? {
            val trimmed = rawUrl.trim().trimEnd('/')
            val parsed = trimmed.toHttpUrlOrNull() ?: return null
            if (parsed.scheme != "http" && parsed.scheme != "https") return null
            if (parsed.host.isBlank() || parsed.port !in 1..65535) return null
            return trimmed
        }
    }

    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(4, TimeUnit.SECONDS)
        .readTimeout(8, TimeUnit.SECONDS)
        .writeTimeout(6, TimeUnit.SECONDS)
        .build()

    @Volatile
    private var bridgeAuthToken: String = generateSecureToken()

    @Volatile
    private var targetBearerToken: String = ""

    @Volatile
    private var serverSocket: ServerSocket? = null
    private var serverJob: Job? = null
    private var uptimeJob: Job? = null
    private var isUsbReceiverRegistered = false

    private val _linkStatus = MutableStateFlow(
        HostLinkStatus(
            isPluggedIn = true,
            isConnectedToHost = true,
            autoConnectOnPlug = true,
            hostName = "Target PC / Workstation (USB Link)",
            linkProtocol = "USB Tethering (RNDIS/NCM) + OkHttp/HTTP-1.1",
            virtualIpAddress = "127.0.0.1",
            port = 8080,
            latencyMs = 0,
            linkSpeedMbps = 480,
            packetsSent = 0L,
            packetsReceived = 0L,
            connectionUptimeSeconds = 0L
        )
    )
    val linkStatus: StateFlow<HostLinkStatus> = _linkStatus.asStateFlow()

    private val usbStateReceiver = object : BroadcastReceiver() {
        override fun onReceive(ctx: Context?, intent: Intent?) {
            if (intent?.action != ACTION_USB_STATE) return
            val connected = intent.getBooleanExtra("connected", false)
            val rndis = intent.getBooleanExtra("rndis", false)
            val ncm = intent.getBooleanExtra("ncm", false)
            val adb = intent.getBooleanExtra("adb", false)

            refreshNetworkInterfaces()
            if (connected) {
                val transport = when {
                    ncm -> "USB CDC-NCM Tethering"
                    rndis -> "USB RNDIS Ethernet"
                    adb -> "USB ADB Tunnel (adb reverse)"
                    else -> "USB Data Link"
                }
                _linkStatus.value = _linkStatus.value.copy(
                    isPluggedIn = true,
                    linkProtocol = transport,
                    linkSpeedMbps = if (ncm) 5000 else 480
                )
                handleUsbPluggedInEvent()
            } else {
                handleUsbUnpluggedEvent()
            }
        }
    }

    init {
        refreshNetworkInterfaces()
        registerUsbStateReceiver()
        startUptimeCounter()
    }

    fun getBridgeToken(): String = bridgeAuthToken

    fun rotateBridgeToken(): String {
        val next = generateSecureToken()
        bridgeAuthToken = next
        appendLog("[AUTH] Rotated local HTTP Bridge bearer token.")
        onAuditLog("SECURITY", "BRIDGE_TOKEN_ROTATED", "Rotated HostLink HTTP companion bearer token.", "INFO")
        return next
    }

    fun updateTargetEndpoint(
        pcEndpointUrl: String,
        termuxEndpointUrl: String = pcEndpointUrl,
        bearerToken: String = targetBearerToken
    ): Boolean {
        val validPc = validateHttpEndpoint(pcEndpointUrl) ?: return false
        val validTermux = validateHttpEndpoint(termuxEndpointUrl) ?: return false
        targetBearerToken = bearerToken.trim()
        _linkStatus.value = _linkStatus.value.copy(
            targetEndpointUrl = validPc,
            termuxEndpointUrl = validTermux
        )
        appendLog("[CONFIG] Updated target PC endpoint=$validPc | Termux=$validTermux")
        onAuditLog("HOST_LINK", "ENDPOINT_UPDATED", "Updated PC target=$validPc, Termux=$validTermux", "INFO")
        return true
    }

    fun refreshNetworkInterfaces(): List<LocalInterfaceEndpoint> {
        val discovered = mutableListOf<LocalInterfaceEndpoint>()
        try {
            val interfaces = NetworkInterface.getNetworkInterfaces()
            while (interfaces != null && interfaces.hasMoreElements()) {
                val intf = interfaces.nextElement()
                if (!intf.isUp) continue
                val name = intf.name ?: continue
                val addresses = intf.inetAddresses
                while (addresses.hasMoreElements()) {
                    val addr = addresses.nextElement()
                    if (addr is Inet4Address) {
                        val ip = addr.hostAddress ?: continue
                        val isUsb = name.startsWith("rndis", ignoreCase = true) ||
                            name.startsWith("ncm", ignoreCase = true) ||
                            name.startsWith("usb", ignoreCase = true) ||
                            ip.startsWith("192.168.42.")
                        val label = when {
                            addr.isLoopbackAddress -> "ADB / Loopback"
                            isUsb -> "USB Tethering"
                            name.startsWith("wlan", ignoreCase = true) -> "Wi-Fi LAN"
                            else -> "Network ($name)"
                        }
                        discovered.add(LocalInterfaceEndpoint(name, ip, label, isUsb))
                    }
                }
            }
        } catch (_: Exception) {
        }

        val sorted = discovered.sortedWith(
            compareByDescending<LocalInterfaceEndpoint> { it.isUsbTether }
                .thenByDescending { !it.ipAddress.startsWith("127.") }
        )
        val primary = sorted.firstOrNull()
        val formattedEndpoints = sorted.map { "${it.interfaceName}: ${it.ipAddress} (${it.transportLabel})" }

        _linkStatus.value = _linkStatus.value.copy(
            virtualIpAddress = primary?.ipAddress ?: "127.0.0.1",
            activeInterfaceName = primary?.interfaceName ?: "lo",
            availableEndpoints = formattedEndpoints,
            linkProtocol = primary?.let { "${it.transportLabel} (${it.interfaceName}) + HTTP/1.1" }
                ?: _linkStatus.value.linkProtocol
        )
        return sorted
    }

    fun startBridgeServer(preferredPort: Int = _linkStatus.value.port): Int? {
        if (serverSocket != null && serverSocket?.isClosed == false && _linkStatus.value.serverListening) {
            return serverSocket?.localPort
        }
        stopBridgeServer()

        return try {
            val socket = try {
                ServerSocket().apply {
                    reuseAddress = true
                    bind(InetSocketAddress("0.0.0.0", preferredPort))
                }
            } catch (_: Exception) {
                ServerSocket().apply {
                    reuseAddress = true
                    bind(InetSocketAddress("0.0.0.0", 0))
                }
            }
            serverSocket = socket
            val boundPort = socket.localPort
            refreshNetworkInterfaces()
            _linkStatus.value = _linkStatus.value.copy(
                serverListening = true,
                port = boundPort,
                isConnectedToHost = true,
                connectionUptimeSeconds = 1L
            )
            appendLog("[SERVER] Phone HTTP Companion listening on 0.0.0.0:$boundPort (${_linkStatus.value.virtualIpAddress}:$boundPort)")

            serverJob = scope.launch {
                while (isActive && !socket.isClosed) {
                    val client = try {
                        socket.accept()
                    } catch (_: Exception) {
                        break
                    }
                    launch { handleIncomingClient(client) }
                }
            }
            boundPort
        } catch (e: Exception) {
            _linkStatus.value = _linkStatus.value.copy(
                serverListening = false,
                lastHttpStatus = "Server bind error: ${e.message}"
            )
            appendLog("[SERVER ERROR] Could not bind HTTP companion port: ${e.message}")
            null
        }
    }

    fun stopBridgeServer() {
        serverJob?.cancel()
        serverJob = null
        try {
            serverSocket?.close()
        } catch (_: Exception) {
        }
        serverSocket = null
        if (_linkStatus.value.serverListening) {
            _linkStatus.value = _linkStatus.value.copy(serverListening = false)
            appendLog("[SERVER] Phone HTTP Companion server stopped.")
        }
    }

    fun handleUsbPluggedInEvent() {
        refreshNetworkInterfaces()
        val current = _linkStatus.value
        _linkStatus.value = current.copy(
            isPluggedIn = true
        )
        appendLog("[PLUG-IN] USB cable / interface check on ${current.activeInterfaceName} (${current.virtualIpAddress}).")
        onAuditLog("HOST_LINK", "USB_CABLE_PLUGGED", "USB cable attached to device port (${current.virtualIpAddress})", "INFO")

        if (current.autoConnectOnPlug && !current.isConnectedToHost) {
            connectToHost("Auto-Connected PC Link (${current.virtualIpAddress})")
        } else if (!current.isConnectedToHost) {
            onNotification("USB Cable Plugged In", "USB cable connected! Tap Connect Link to start host bridge.")
        }
    }

    fun handleUsbUnpluggedEvent() {
        stopBridgeServer()
        val current = _linkStatus.value
        _linkStatus.value = current.copy(
            isPluggedIn = false,
            isConnectedToHost = false,
            latencyMs = 0,
            connectionUptimeSeconds = 0L,
            serverListening = false,
            pcClientConnectedIp = null
        )
        appendLog("[UNPLUG] USB cable disconnected. Host communication bridge suspended.")
        onAuditLog("HOST_LINK", "USB_CABLE_UNPLUGGED", "USB cable disconnected", "WARNING")
        onNotification("Host PC Link Disconnected", "USB cable unplugged. PC communication link closed.")
    }

    fun connectToHost(hostIdentifier: String = "Connected Host PC (${_linkStatus.value.virtualIpAddress})") {
        refreshNetworkInterfaces()
        if (context != null) {
            startBridgeServer(_linkStatus.value.port)
        }
        val current = _linkStatus.value
        _linkStatus.value = current.copy(
            isPluggedIn = true,
            isConnectedToHost = true,
            hostName = hostIdentifier,
            connectionUptimeSeconds = if (current.connectionUptimeSeconds <= 0L) 1L else current.connectionUptimeSeconds,
            lastHttpStatus = if (current.serverListening) {
                "Server listening at http://${current.virtualIpAddress}:${current.port}"
            } else {
                "Link armed for ${current.targetEndpointUrl}"
            }
        )
        appendLog("[CONNECT] Bridge active on ${current.virtualIpAddress}:${current.port} -> target ${current.targetEndpointUrl}")
        onAuditLog("HOST_LINK", "CONNECT_SUCCESS", "Established USB/Network bridge with $hostIdentifier", "SUCCESS")
        onNotification("Host PC Bridge Active", "Listening on ${current.virtualIpAddress}:${current.port}")
    }

    fun disconnectFromHost() {
        stopBridgeServer()
        val current = _linkStatus.value
        if (current.isConnectedToHost) {
            _linkStatus.value = current.copy(
                isConnectedToHost = false,
                latencyMs = 0,
                serverListening = false
            )
            appendLog("[DISCONNECT] Communication bridge disconnected by user.")
            onAuditLog("HOST_LINK", "DISCONNECT", "Host bridge disconnected", "INFO")
        }
    }

    fun setAutoConnectOnPlug(enabled: Boolean) {
        _linkStatus.value = _linkStatus.value.copy(autoConnectOnPlug = enabled)
        appendLog("[SETTINGS] Auto-connect on cable plug-in set to: $enabled")
        onAuditLog("HOST_LINK", "AUTO_CONNECT_TOGGLE", "Auto-connect on plug-in changed to $enabled", "INFO")
    }

    /**
     * Performs a real HTTP GET / health probe (with raw TCP fallback) against the configured PC/Termux target endpoint.
     */
    fun sendPingToHost() {
        val current = _linkStatus.value
        if (!current.isConnectedToHost) {
            onNotification("Host Not Connected", "Connect USB link or enable bridge first.")
            return
        }

        val targetUrl = current.targetEndpointUrl
        val nextSent = current.packetsSent + 1
        _linkStatus.value = current.copy(packetsSent = nextSent)
        onAuditLog("HOST_LINK", "PING_HOST", "Sent HTTP ping probe to $targetUrl", "SUCCESS")

        scope.launch {
            executePingProbe(targetUrl)
        }
    }

    suspend fun executePingProbe(targetUrl: String = _linkStatus.value.targetEndpointUrl): Boolean =
        withContext(Dispatchers.IO) {
            val validUrl = validateHttpEndpoint(targetUrl)
            if (validUrl == null) {
                _linkStatus.value = _linkStatus.value.copy(lastHttpStatus = "Invalid target URL")
                appendLog("[PING ERROR] Invalid target URL: $targetUrl")
                return@withContext false
            }

            val startNs = System.nanoTime()
            try {
                val reqBuilder = Request.Builder().url("$validUrl/").get()
                if (targetBearerToken.isNotBlank()) {
                    reqBuilder.header("Authorization", "Bearer $targetBearerToken")
                }
                httpClient.newCall(reqBuilder.build()).execute().use { resp ->
                    val elapsedMs = ((System.nanoTime() - startNs) / 1_000_000L).toInt().coerceAtLeast(1)
                    val bodyStr = resp.body?.string()?.take(2048).orEmpty()
                    val remoteHost = extractRemoteHostLabel(bodyStr) ?: validUrl.toHttpUrlOrNull()?.host ?: validUrl

                    _linkStatus.value = _linkStatus.value.copy(
                        latencyMs = elapsedMs,
                        hostName = remoteHost,
                        packetsReceived = _linkStatus.value.packetsReceived + 1,
                        lastHttpStatus = "HTTP ${resp.code} OK (${elapsedMs}ms)"
                    )
                    appendLog("[PING ACK] HTTP ${resp.code} from $remoteHost in ${elapsedMs}ms")
                    return@withContext resp.isSuccessful
                }
            } catch (e: Exception) {
                val parsed = validUrl.toHttpUrlOrNull()
                if (parsed != null && tryTcpPing(parsed.host, parsed.port)) {
                    val elapsedMs = ((System.nanoTime() - startNs) / 1_000_000L).toInt().coerceAtLeast(1)
                    _linkStatus.value = _linkStatus.value.copy(
                        latencyMs = elapsedMs,
                        packetsReceived = _linkStatus.value.packetsReceived + 1,
                        lastHttpStatus = "TCP Socket Open (${elapsedMs}ms) — HTTP rejected"
                    )
                    appendLog("[PING TCP] Port ${parsed.port} reachable in ${elapsedMs}ms (HTTP note: ${e.message})")
                    return@withContext true
                }
                val hint = if (e.message?.contains("CLEARTEXT", ignoreCase = true) == true) {
                    "Use https:// or run 'adb reverse tcp:${parsed?.port ?: 8000} tcp:${parsed?.port ?: 8000}' -> http://127.0.0.1:${parsed?.port ?: 8000}"
                } else {
                    e.message ?: "Unreachable"
                }
                _linkStatus.value = _linkStatus.value.copy(
                    lastHttpStatus = "No response: $hint"
                )
                appendLog("[PING FAIL] $validUrl -> $hint")
                return@withContext false
            }
        }

    /**
     * Sends live Android telemetry via HTTP POST <targetUrl>/telemetry using OkHttp.
     */
    fun syncTelemetryToPc(telemetrySummary: String) {
        val current = _linkStatus.value
        if (!current.isConnectedToHost) return

        val nextSent = current.packetsSent + 1
        _linkStatus.value = current.copy(packetsSent = nextSent)
        appendLog("[SYNC] Dispatching telemetry JSON to ${current.targetEndpointUrl}/telemetry ($telemetrySummary)")
        onAuditLog("HOST_LINK", "SYNC_TELEMETRY", "Synced telemetry to host PC ($telemetrySummary)", "SUCCESS")
        onNotification("Host Link Synced", "Telemetry dispatched to ${current.targetEndpointUrl}")

        scope.launch {
            executeTelemetryPost(current.targetEndpointUrl, telemetrySummary)
        }
    }

    suspend fun executeTelemetryPost(
        targetUrl: String = _linkStatus.value.targetEndpointUrl,
        summary: String = ""
    ): Boolean = withContext(Dispatchers.IO) {
        val validUrl = validateHttpEndpoint(targetUrl) ?: return@withContext false
        val m = metricsProvider()
        val json = JSONObject().apply {
            put("device", "Moto G 2025 (NexusOS)")
            put("timestampMs", System.currentTimeMillis())
            put("cpuUsagePercent", m.cpuUsagePercent)
            put("ramUsedMb", m.ramUsedMb)
            put("ramTotalMb", m.ramTotalMb)
            put("storageFreeGb", m.storageFreeGb.toDouble())
            put("batteryPercent", m.batteryPercent)
            put("batteryTempCelsius", m.batteryTempCelsius.toDouble())
            put("summary", summary)
        }

        return@withContext try {
            val reqBuilder = Request.Builder()
                .url("$validUrl/telemetry")
                .post(json.toString().toRequestBody(JSON_MEDIA_TYPE))
            if (targetBearerToken.isNotBlank()) {
                reqBuilder.header("Authorization", "Bearer $targetBearerToken")
            }
            val startNs = System.nanoTime()
            httpClient.newCall(reqBuilder.build()).execute().use { resp ->
                val elapsedMs = ((System.nanoTime() - startNs) / 1_000_000L).toInt().coerceAtLeast(1)
                _linkStatus.value = _linkStatus.value.copy(
                    latencyMs = elapsedMs,
                    packetsReceived = _linkStatus.value.packetsReceived + 1,
                    lastHttpStatus = "POST /telemetry -> HTTP ${resp.code} (${elapsedMs}ms)"
                )
                appendLog("[SYNC ACK] POST /telemetry -> HTTP ${resp.code} in ${elapsedMs}ms")
                resp.isSuccessful
            }
        } catch (e: Exception) {
            _linkStatus.value = _linkStatus.value.copy(
                lastHttpStatus = "POST /telemetry failed: ${e.message}"
            )
            appendLog("[SYNC INFO] POST $validUrl/telemetry not answered (${e.message})")
            false
        }
    }

    /**
     * Queries the Termux FastAPI server (GET / and GET /battery from api.py).
     */
    fun probeTermuxBridge() {
        scope.launch {
            executeTermuxProbe(_linkStatus.value.termuxEndpointUrl)
        }
    }

    suspend fun executeTermuxProbe(termuxUrl: String = _linkStatus.value.termuxEndpointUrl): Boolean =
        withContext(Dispatchers.IO) {
            val validUrl = validateHttpEndpoint(termuxUrl)
            if (validUrl == null) {
                appendLog("[TERMUX ERROR] Invalid Termux FastAPI URL: $termuxUrl")
                return@withContext false
            }

            try {
                val rootReq = Request.Builder().url("$validUrl/").get().apply {
                    if (targetBearerToken.isNotBlank()) header("Authorization", "Bearer $targetBearerToken")
                }.build()

                var systemName = ""
                var online = false
                httpClient.newCall(rootReq).execute().use { resp ->
                    if (resp.isSuccessful) {
                        val body = resp.body?.string().orEmpty()
                        val json = JSONObject(body)
                        online = json.optString("status") == "online"
                        systemName = json.optString("system", "Termux FastAPI")
                    }
                }

                var batteryText = ""
                if (online) {
                    val batReq = Request.Builder().url("$validUrl/battery").get().apply {
                        if (targetBearerToken.isNotBlank()) header("Authorization", "Bearer $targetBearerToken")
                    }.build()
                    httpClient.newCall(batReq).execute().use { resp ->
                        if (resp.isSuccessful) {
                            val json = JSONObject(resp.body?.string().orEmpty())
                            if (json.has("percentage")) {
                                val pct = json.optInt("percentage", -1)
                                val plugged = json.optString("plugged", "")
                                val temp = json.optDouble("temperature", 0.0)
                                batteryText = "$pct% (${temp}°C, $plugged)"
                            } else if (json.has("error")) {
                                batteryText = json.optString("error")
                            }
                        }
                    }
                }

                _linkStatus.value = _linkStatus.value.copy(
                    termuxOnline = online,
                    termuxSystemName = systemName,
                    termuxBatterySummary = batteryText,
                    packetsSent = _linkStatus.value.packetsSent + 2,
                    packetsReceived = _linkStatus.value.packetsReceived + if (online) 2 else 0,
                    lastHttpStatus = if (online) "Termux Online ($systemName)" else "Termux FastAPI offline"
                )
                appendLog(
                    if (online) "[TERMUX] Connected to '$systemName' ($validUrl) | Battery: ${batteryText.ifBlank { "OK" }}"
                    else "[TERMUX] Endpoint $validUrl responded without 'status: online'"
                )
                onAuditLog("HOST_LINK", "TERMUX_PROBE", "Termux FastAPI probe online=$online ($systemName)", if (online) "SUCCESS" else "WARNING")
                return@withContext online
            } catch (e: Exception) {
                _linkStatus.value = _linkStatus.value.copy(
                    termuxOnline = false,
                    lastHttpStatus = "Termux unreachable: ${e.message}"
                )
                appendLog("[TERMUX] Could not reach $validUrl (${e.message}). Start uvicorn in Termux first.")
                return@withContext false
            }
        }

    fun triggerTermuxCamera(cameraId: Int = 0) {
        if (cameraId !in 0..4) return
        scope.launch {
            executeTermuxPost("/camera?camera_id=$cameraId", "TERMUX_CAMERA")
        }
    }

    fun triggerTermuxRecord(seconds: Int = 5) {
        val safeSeconds = seconds.coerceIn(1, 120)
        scope.launch {
            executeTermuxPost("/record?seconds=$safeSeconds", "TERMUX_RECORD")
        }
    }

    suspend fun executeTermuxPost(
        pathAndQuery: String,
        auditTag: String,
        termuxUrl: String = _linkStatus.value.termuxEndpointUrl
    ): Boolean = withContext(Dispatchers.IO) {
        val validUrl = validateHttpEndpoint(termuxUrl) ?: return@withContext false
        return@withContext try {
            val req = Request.Builder()
                .url("$validUrl$pathAndQuery")
                .post(EMPTY_BODY)
                .apply {
                    if (targetBearerToken.isNotBlank()) header("Authorization", "Bearer $targetBearerToken")
                }
                .build()
            httpClient.newCall(req).execute().use { resp ->
                val body = resp.body?.string()?.take(512).orEmpty()
                _linkStatus.value = _linkStatus.value.copy(
                    packetsSent = _linkStatus.value.packetsSent + 1,
                    packetsReceived = _linkStatus.value.packetsReceived + 1,
                    lastHttpStatus = "POST $pathAndQuery -> HTTP ${resp.code}"
                )
                appendLog("[TERMUX ACTION] POST $pathAndQuery -> HTTP ${resp.code} $body")
                onAuditLog("HOST_LINK", auditTag, "POST $pathAndQuery -> HTTP ${resp.code}", if (resp.isSuccessful) "SUCCESS" else "ERROR")
                resp.isSuccessful
            }
        } catch (e: Exception) {
            appendLog("[TERMUX ERROR] POST $pathAndQuery failed: ${e.message}")
            false
        }
    }

    fun buildAdbReverseCommand(): String {
        val port = _linkStatus.value.port
        val termuxPort = _linkStatus.value.termuxEndpointUrl.toHttpUrlOrNull()?.port ?: 8000
        return "adb reverse tcp:$termuxPort tcp:$termuxPort && adb forward tcp:$port tcp:$port"
    }

    fun buildTermuxServerSnippet(): String {
        return """
            pkg install -y python termux-api && pip install fastapi uvicorn
            # Save merged api.py + main.py as server.py with Bearer auth, then run:
            uvicorn server:app --host 0.0.0.0 --port 8000
        """.trimIndent()
    }

    fun close() {
        stopBridgeServer()
        uptimeJob?.cancel()
        if (isUsbReceiverRegistered && context != null) {
            try {
                context.unregisterReceiver(usbStateReceiver)
            } catch (_: Exception) {
            }
            isUsbReceiverRegistered = false
        }
        scope.cancel()
    }

    private fun registerUsbStateReceiver() {
        if (context == null || isUsbReceiverRegistered) return
        try {
            ContextCompat.registerReceiver(
                context,
                usbStateReceiver,
                IntentFilter(ACTION_USB_STATE),
                ContextCompat.RECEIVER_EXPORTED
            )
            isUsbReceiverRegistered = true
        } catch (_: Exception) {
            isUsbReceiverRegistered = false
        }
    }

    private fun startUptimeCounter() {
        uptimeJob?.cancel()
        uptimeJob = scope.launch {
            while (isActive) {
                delay(2000)
                val current = _linkStatus.value
                if (current.isConnectedToHost && current.serverListening) {
                    _linkStatus.value = current.copy(
                        connectionUptimeSeconds = current.connectionUptimeSeconds + 2
                    )
                }
            }
        }
    }

    private fun handleIncomingClient(socket: Socket) {
        try {
            socket.soTimeout = 5000
            val input = BufferedInputStream(socket.getInputStream())
            val output = BufferedOutputStream(socket.getOutputStream())
            val remoteIp = socket.inetAddress?.hostAddress ?: "unknown"

            val rawHeaders = readHeaders(input) ?: run {
                writeHttpResponse(output, 400, """{"error":"Malformed request"}""")
                return
            }

            val lines = rawHeaders.split("\r\n")
            val requestLineParts = lines.firstOrNull()?.split(" ") ?: emptyList()
            if (requestLineParts.size < 2) {
                writeHttpResponse(output, 400, """{"error":"Bad request line"}""")
                return
            }
            val method = requestLineParts[0].uppercase(Locale.US)
            val path = requestLineParts[1].substringBefore('?')

            val headers = mutableMapOf<String, String>()
            for (line in lines.drop(1)) {
                val idx = line.indexOf(':')
                if (idx > 0) {
                    headers[line.substring(0, idx).trim().lowercase(Locale.US)] =
                        line.substring(idx + 1).trim()
                }
            }

            val contentLength = headers["content-length"]?.toIntOrNull()?.coerceIn(0, MAX_REQUEST_BODY_BYTES) ?: 0
            val bodyBytes = if (contentLength > 0) readExactBytes(input, contentLength) else ByteArray(0)
            val bodyText = bodyBytes.toString(Charsets.UTF_8)

            if (method == "GET" && path == "/health") {
                val healthJson = JSONObject().apply {
                    put("status", "online")
                    put("device", "Moto G 2025")
                    put("bridge", "NexusOS-HTTP/1.1")
                }.toString()
                writeHttpResponse(output, 200, healthJson)
                return
            }

            // Require constant-time Bearer Token verification on all telemetry/control routes
            val expectedHeader = "Bearer $bridgeAuthToken"
            val authHeader = headers["authorization"].orEmpty()
            if (!constantTimeEquals(authHeader, expectedHeader)) {
                writeHttpResponse(output, 401, """{"error":"Unauthorized: valid Bearer token required"}""")
                appendLog("[SERVER AUTH] Rejected unauthenticated $method $path from $remoteIp")
                return
            }

            _linkStatus.value = _linkStatus.value.copy(
                packetsReceived = _linkStatus.value.packetsReceived + 1,
                packetsSent = _linkStatus.value.packetsSent + 1,
                pcClientConnectedIp = remoteIp
            )

            when {
                method == "GET" && path == "/status" -> {
                    val m = metricsProvider()
                    val statusJson = JSONObject().apply {
                        put("status", "online")
                        put("device", "Moto G 2025 (NexusOS)")
                        put("cpuUsagePercent", m.cpuUsagePercent)
                        put("ramUsedMb", m.ramUsedMb)
                        put("ramTotalMb", m.ramTotalMb)
                        put("batteryPercent", m.batteryPercent)
                        put("storageFreeGb", m.storageFreeGb.toDouble())
                        put("activeVmProcesses", m.activeVmProcesses)
                    }.toString()
                    writeHttpResponse(output, 200, statusJson)
                    appendLog("[SERVER] Served live status telemetry to PC client $remoteIp")
                }

                method == "POST" && path == "/ping" -> {
                    val pongJson = JSONObject().apply {
                        put("pong", true)
                        put("timestampMs", System.currentTimeMillis())
                        put("clientIp", remoteIp)
                    }.toString()
                    writeHttpResponse(output, 200, pongJson)
                    appendLog("[SERVER] Answered /ping from PC $remoteIp")
                }

                method == "POST" && path == "/telemetry" -> {
                    val pcInfo = try {
                        val json = JSONObject(bodyText.ifBlank { "{}" })
                        val host = json.optString("hostname", remoteIp)
                        val cpu = json.optDouble("cpuPercent", -1.0)
                        val ram = json.optDouble("ramFreeGb", -1.0)
                        if (host.isNotBlank()) {
                            _linkStatus.value = _linkStatus.value.copy(
                                hostName = host,
                                lastHttpStatus = "PC telemetry received from $host"
                            )
                        }
                        "host=$host" + (if (cpu >= 0) " CPU=${cpu}%" else "") + (if (ram >= 0) " RAM=${ram}GB" else "")
                    } catch (_: Exception) {
                        remoteIp
                    }
                    appendLog("[PC TELEMETRY] Received packet from $pcInfo")
                    val ack = JSONObject().apply {
                        put("received", true)
                        put("timestampMs", System.currentTimeMillis())
                    }.toString()
                    writeHttpResponse(output, 200, ack)
                }

                else -> {
                    writeHttpResponse(output, 404, """{"error":"Unknown bridge route"}""")
                }
            }
        } catch (_: Exception) {
        } finally {
            try { socket.close() } catch (_: Exception) {}
        }
    }

    private fun readHeaders(input: BufferedInputStream): String? {
        val baos = ByteArrayOutputStream()
        var lastFour = 0
        while (baos.size() < MAX_REQUEST_HEADER_BYTES) {
            val b = input.read()
            if (b == -1) return null
            baos.write(b)
            lastFour = ((lastFour shl 8) or (b and 0xFF))
            if (lastFour == 0x0D0A0D0A) {
                return baos.toString(Charsets.ISO_8859_1.name()).removeSuffix("\r\n\r\n")
            }
        }
        return null
    }

    private fun readExactBytes(input: BufferedInputStream, length: Int): ByteArray {
        val buf = ByteArray(length)
        var offset = 0
        while (offset < length) {
            val read = input.read(buf, offset, length - offset)
            if (read <= 0) break
            offset += read
        }
        return if (offset == length) buf else buf.copyOf(offset)
    }

    private fun writeHttpResponse(output: BufferedOutputStream, statusCode: Int, jsonBody: String) {
        val statusText = when (statusCode) {
            200 -> "OK"
            400 -> "Bad Request"
            401 -> "Unauthorized"
            404 -> "Not Found"
            else -> "Error"
        }
        val bodyBytes = jsonBody.toByteArray(Charsets.UTF_8)
        val header = "HTTP/1.1 $statusCode $statusText\r\n" +
            "Content-Type: application/json; charset=utf-8\r\n" +
            "Content-Length: ${bodyBytes.size}\r\n" +
            "Connection: close\r\n\r\n"
        output.write(header.toByteArray(Charsets.ISO_8859_1))
        output.write(bodyBytes)
        output.flush()
    }

    private fun tryTcpPing(host: String, port: Int): Boolean {
        return try {
            Socket().use { sock ->
                sock.connect(InetSocketAddress(InetAddress.getByName(host), port), 1500)
                true
            }
        } catch (_: Exception) {
            false
        }
    }

    private fun extractRemoteHostLabel(body: String): String? {
        return try {
            val json = JSONObject(body)
            json.optString("system").takeIf { it.isNotBlank() }
                ?: json.optString("device").takeIf { it.isNotBlank() }
                ?: json.optString("hostname").takeIf { it.isNotBlank() }
        } catch (_: Exception) {
            null
        }
    }

    private fun appendLog(message: String) {
        val ts = SimpleDateFormat("HH:mm:ss", Locale.US).format(Date())
        val current = _linkStatus.value
        val updated = (current.logMessages + "[$ts] $message").takeLast(60)
        _linkStatus.value = current.copy(logMessages = updated)
    }
}
