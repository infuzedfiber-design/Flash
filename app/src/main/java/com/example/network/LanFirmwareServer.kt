package com.example.network

import android.content.Context
import android.net.Uri
import com.example.model.LanAddressInfo
import com.example.model.ServerLogEntry
import com.example.model.ServerRuntimeState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.Inet4Address
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.Socket
import java.net.SocketException
import java.net.SocketTimeoutException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.atomic.AtomicLong

class LanFirmwareServer(
    private val context: Context,
    private val scope: CoroutineScope
) {
    private val _state = MutableStateFlow(ServerRuntimeState())
    val state: StateFlow<ServerRuntimeState> = _state.asStateFlow()

    private val logCounter = AtomicLong(0)
    private var httpServerSocket: ServerSocket? = null
    private var httpJob: Job? = null

    private var tftpSocket: DatagramSocket? = null
    private var tftpJob: Job? = null

    @Volatile
    private var activeFirmwareUri: Uri? = null

    @Volatile
    private var activeFirmwareName: String = "firmware.bin"

    @Volatile
    private var activeFirmwareSize: Long = 0L

    fun updateFirmwareTarget(uri: Uri?, fileName: String, sizeBytes: Long) {
        activeFirmwareUri = uri
        activeFirmwareName = fileName.ifBlank { "firmware.bin" }
        activeFirmwareSize = sizeBytes
        if (uri == null) {
            stopAll()
        }
    }

    fun startHttpServer(port: Int) {
        val targetUri = activeFirmwareUri
        if (targetUri == null) {
            appendLog("HTTP", "Select a .bin firmware file first.", isError = true)
            return
        }
        stopHttpServer()

        httpJob = scope.launch(Dispatchers.IO) {
            try {
                val server = ServerSocket(port)
                httpServerSocket = server
                _state.update { it.copy(httpRunning = true, httpPort = port) }
                appendLog("HTTP", "Listening on TCP port $port for /$activeFirmwareName")

                while (isActive && !server.isClosed) {
                    val client = try {
                        server.accept()
                    } catch (_: SocketException) {
                        break
                    }
                    launch(Dispatchers.IO) {
                        handleHttpClient(client, targetUri)
                    }
                }
            } catch (e: Exception) {
                appendLog("HTTP", "Bind failed on port $port: ${e.message}", isError = true)
            } finally {
                _state.update { it.copy(httpRunning = false) }
            }
        }
    }

    fun stopHttpServer() {
        runCatching { httpServerSocket?.close() }
        httpServerSocket = null
        httpJob?.cancel()
        httpJob = null
        if (_state.value.httpRunning) {
            _state.update { it.copy(httpRunning = false) }
            appendLog("HTTP", "Server stopped.")
        }
    }

    private fun handleHttpClient(socket: Socket, firmwareUri: Uri) {
        val clientAddr = socket.inetAddress.hostAddress ?: "unknown"
        socket.use { client ->
            client.soTimeout = 15_000
            val reader = BufferedReader(InputStreamReader(client.getInputStream()))
            val requestLine = reader.readLine() ?: return
            while (true) {
                val header = reader.readLine() ?: break
                if (header.isEmpty()) break
            }

            val parts = requestLine.split(" ")
            val method = parts.getOrNull(0)?.uppercase(Locale.US) ?: "GET"
            val rawPath = parts.getOrNull(1) ?: "/"
            val out = BufferedOutputStream(client.getOutputStream())

            if (method != "GET" && method != "HEAD") {
                val body = "Method Not Allowed\n".toByteArray()
                out.write(
                    ("HTTP/1.1 405 Method Not Allowed\r\n" +
                        "Content-Length: ${body.size}\r\n" +
                        "Connection: close\r\n\r\n").toByteArray()
                )
                out.write(body)
                out.flush()
                appendLog("HTTP", "$clientAddr -> $method $rawPath (405)", isError = true)
                return
            }

            val contentType = if (activeFirmwareName.lowercase(Locale.US).endsWith(".apk")) {
                "application/vnd.android.package-archive"
            } else {
                "application/octet-stream"
            }
            val sizeHeader = if (activeFirmwareSize > 0L) "Content-Length: $activeFirmwareSize\r\n" else ""
            val headers = buildString {
                append("HTTP/1.1 200 OK\r\n")
                append("Content-Type: $contentType\r\n")
                append("Content-Disposition: attachment; filename=\"$activeFirmwareName\"\r\n")
                append(sizeHeader)
                append("Connection: close\r\n\r\n")
            }
            out.write(headers.toByteArray())

            var bytesSent = 0L
            if (method == "GET") {
                context.contentResolver.openInputStream(firmwareUri)?.use { input ->
                    val buffer = ByteArray(16 * 1024)
                    while (true) {
                        val read = input.read(buffer)
                        if (read <= 0) break
                        out.write(buffer, 0, read)
                        bytesSent += read
                    }
                }
            }
            out.flush()

            _state.update {
                it.copy(
                    httpDownloads = it.httpDownloads + if (method == "GET") 1 else 0,
                    httpBytesServed = it.httpBytesServed + bytesSent
                )
            }
            appendLog("HTTP", "$clientAddr $method $rawPath -> 200 OK ($bytesSent B)")
        }
    }

    fun startTftpServer(port: Int) {
        val targetUri = activeFirmwareUri
        if (targetUri == null) {
            appendLog("TFTP", "Select a .bin firmware file first.", isError = true)
            return
        }
        stopTftpServer()

        tftpJob = scope.launch(Dispatchers.IO) {
            try {
                val socket = DatagramSocket(port)
                tftpSocket = socket
                _state.update { it.copy(tftpRunning = true, tftpPort = port) }
                appendLog("TFTP", "Listening on UDP port $port (RFC 1350 octet RRQ)")

                val packetBuffer = ByteArray(516)
                while (isActive && !socket.isClosed) {
                    val packet = DatagramPacket(packetBuffer, packetBuffer.size)
                    try {
                        socket.receive(packet)
                    } catch (_: SocketException) {
                        break
                    }
                    val payload = packet.data.copyOf(packet.length)
                    val clientAddress = packet.address
                    val clientPort = packet.port

                    if (payload.size >= 4 && payload[0] == 0.toByte() && payload[1] == 1.toByte()) {
                        val requestedName = extractNullTerminatedString(payload, 2)
                        launch(Dispatchers.IO) {
                            serveTftpReadRequest(clientAddress, clientPort, requestedName, targetUri)
                        }
                    } else {
                        appendLog("TFTP", "Ignored non-RRQ packet from ${clientAddress.hostAddress}:$clientPort", isError = true)
                    }
                }
            } catch (e: Exception) {
                val hint = if (port < 1024) " (Android blocks ports <1024 without root; use 6969)" else ""
                appendLog("TFTP", "Bind failed on UDP $port$hint: ${e.message}", isError = true)
            } finally {
                _state.update { it.copy(tftpRunning = false) }
            }
        }
    }

    fun stopTftpServer() {
        runCatching { tftpSocket?.close() }
        tftpSocket = null
        tftpJob?.cancel()
        tftpJob = null
        if (_state.value.tftpRunning) {
            _state.update { it.copy(tftpRunning = false) }
            appendLog("TFTP", "Server stopped.")
        }
    }

    private fun serveTftpReadRequest(
        clientAddr: java.net.InetAddress,
        clientPort: Int,
        requestedName: String,
        firmwareUri: Uri
    ) {
        appendLog("TFTP", "RRQ '$requestedName' from ${clientAddr.hostAddress}:$clientPort -> streaming $activeFirmwareName")
        try {
            DatagramSocket().use { transferSocket ->
                transferSocket.soTimeout = 3000
                context.contentResolver.openInputStream(firmwareUri)?.use { rawIn ->
                    val input = BufferedInputStream(rawIn, 16 * 1024)
                    var blockNumber = 1
                    val fileChunk = ByteArray(512)
                    var lastPacketWasFull = true

                    while (lastPacketWasFull) {
                        val read = readFullOrEof(input, fileChunk)
                        val dataLen = maxOf(0, read)
                        lastPacketWasFull = dataLen == 512

                        val tftpPacket = ByteArray(4 + dataLen)
                        tftpPacket[0] = 0
                        tftpPacket[1] = 3 // DATA opcode
                        tftpPacket[2] = ((blockNumber shr 8) and 0xFF).toByte()
                        tftpPacket[3] = (blockNumber and 0xFF).toByte()
                        if (dataLen > 0) {
                            System.arraycopy(fileChunk, 0, tftpPacket, 4, dataLen)
                        }

                        var acked = false
                        var attempts = 0
                        while (!acked && attempts < 5) {
                            attempts++
                            transferSocket.send(DatagramPacket(tftpPacket, tftpPacket.size, clientAddr, clientPort))
                            val ackBuf = ByteArray(64)
                            val ackPacket = DatagramPacket(ackBuf, ackBuf.size)
                            try {
                                transferSocket.receive(ackPacket)
                                if (ackPacket.length >= 4 &&
                                    ackBuf[0] == 0.toByte() &&
                                    ackBuf[1] == 4.toByte()
                                ) {
                                    val ackBlock = ((ackBuf[2].toInt() and 0xFF) shl 8) or (ackBuf[3].toInt() and 0xFF)
                                    if (ackBlock == (blockNumber and 0xFFFF)) {
                                        acked = true
                                    }
                                }
                            } catch (_: SocketTimeoutException) {
                                // Retry block send
                            }
                        }

                        if (!acked) {
                            appendLog("TFTP", "Timed out waiting ACK at block $blockNumber", isError = true)
                            return
                        }

                        _state.update { it.copy(tftpBlocksSent = it.tftpBlocksSent + 1) }
                        blockNumber = (blockNumber + 1) and 0xFFFF
                        if (blockNumber == 0) blockNumber = 1
                    }
                }
                _state.update { it.copy(tftpTransfers = it.tftpTransfers + 1) }
                appendLog("TFTP", "Transfer complete to ${clientAddr.hostAddress}")
            }
        } catch (e: Exception) {
            appendLog("TFTP", "Transfer error: ${e.message}", isError = true)
        }
    }

    private fun readFullOrEof(input: BufferedInputStream, target: ByteArray): Int {
        var total = 0
        while (total < target.size) {
            val count = input.read(target, total, target.size - total)
            if (count <= 0) break
            total += count
        }
        return total
    }

    private fun extractNullTerminatedString(data: ByteArray, offset: Int): String {
        val sb = StringBuilder()
        var idx = offset
        while (idx < data.size && data[idx] != 0.toByte()) {
            sb.append((data[idx].toInt() and 0xFF).toChar())
            idx++
        }
        return sb.toString()
    }

    fun stopAll() {
        stopHttpServer()
        stopTftpServer()
    }

    fun clearLogs() {
        _state.update { it.copy(logs = emptyList()) }
    }

    private fun appendLog(protocol: String, message: String, isError: Boolean = false) {
        val time = SimpleDateFormat("HH:mm:ss", Locale.US).format(Date())
        val entry = ServerLogEntry(
            id = logCounter.incrementAndGet(),
            timestamp = time,
            protocol = protocol,
            message = message,
            isError = isError
        )
        _state.update { current ->
            current.copy(logs = (listOf(entry) + current.logs).take(60))
        }
    }

    companion object {
        fun getLocalLanIpv4Addresses(): List<LanAddressInfo> {
            return runCatching {
                val results = mutableListOf<LanAddressInfo>()
                val interfaces = NetworkInterface.getNetworkInterfaces() ?: return emptyList()
                for (iface in interfaces) {
                    if (!iface.isUp || iface.isLoopback) continue
                    for (addr in iface.inetAddresses) {
                        if (addr is Inet4Address && !addr.isLoopbackAddress) {
                            val host = addr.hostAddress ?: continue
                            results += LanAddressInfo(
                                interfaceName = iface.displayName ?: iface.name,
                                ipAddress = host
                            )
                        }
                    }
                }
                results
            }.getOrDefault(emptyList())
        }
    }
}
