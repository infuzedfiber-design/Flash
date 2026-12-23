package com.example.network

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.example.model.PortProbeResult
import java.io.ByteArrayOutputStream
import java.io.OutputStream
import java.net.InetSocketAddress
import java.net.Socket

data class TelnetUiState(
    val isConnected: Boolean = false,
    val isConnecting: Boolean = false,
    val connectedHost: String = "",
    val connectedPort: Int = 23,
    val outputLines: List<String> = listOf(
        "ONT Flash Telnet Console ready.",
        "Connect to your HG6245D gateway (default 192.168.1.1:23) after unlocking Telnet."
    )
)

class TelnetAndProbeClient(private val scope: CoroutineScope) {

    private val _telnetState = MutableStateFlow(TelnetUiState())
    val telnetState: StateFlow<TelnetUiState> = _telnetState.asStateFlow()

    private var socket: Socket? = null
    private var outputStream: OutputStream? = null
    private var readJob: Job? = null

    suspend fun probeRouterPorts(host: String): List<PortProbeResult> = withContext(Dispatchers.IO) {
        val targets = listOf(
            23 to "Telnet",
            80 to "HTTP WebUI",
            443 to "HTTPS WebUI",
            22 to "SSH",
            8080 to "Alt HTTP"
        )
        coroutineScope {
            targets.map { (port, label) ->
                async {
                    val start = System.nanoTime()
                    try {
                        Socket().use { s ->
                            s.connect(InetSocketAddress(host, port), 1500)
                        }
                        val elapsedMs = ((System.nanoTime() - start) / 1_000_000L).coerceAtLeast(1L)
                        PortProbeResult(
                            port = port,
                            serviceName = label,
                            isOpen = true,
                            latencyMs = elapsedMs,
                            statusText = "OPEN (${elapsedMs}ms)"
                        )
                    } catch (e: Exception) {
                        val reason = when {
                            e.message?.contains("timed out", ignoreCase = true) == true -> "TIMEOUT"
                            e.message?.contains("refused", ignoreCase = true) == true -> "CLOSED"
                            else -> "UNREACHABLE"
                        }
                        PortProbeResult(
                            port = port,
                            serviceName = label,
                            isOpen = false,
                            latencyMs = null,
                            statusText = reason
                        )
                    }
                }
            }.awaitAll()
        }
    }

    fun connect(host: String, port: Int) {
        disconnect()
        _telnetState.update {
            it.copy(
                isConnecting = true,
                isConnected = false,
                connectedHost = host,
                connectedPort = port,
                outputLines = it.outputLines + "[*] Connecting to $host:$port..."
            )
        }

        readJob = scope.launch(Dispatchers.IO) {
            try {
                val client = Socket()
                client.connect(InetSocketAddress(host, port), 3500)
                client.soTimeout = 0
                socket = client
                outputStream = client.getOutputStream()

                _telnetState.update {
                    it.copy(
                        isConnecting = false,
                        isConnected = true,
                        outputLines = it.outputLines + "[+] Connected to $host:$port"
                    )
                }

                val input = client.getInputStream()
                val textBuffer = ByteArrayOutputStream()
                val rawBuf = ByteArray(1024)

                while (isActive && !client.isClosed) {
                    val read = input.read(rawBuf)
                    if (read <= 0) break

                    var i = 0
                    while (i < read) {
                        val b = rawBuf[i].toInt() and 0xFF
                        if (b == 0xFF && i + 2 < read) {
                            // Telnet IAC command negotiation
                            val cmd = rawBuf[i + 1].toInt() and 0xFF
                            val opt = rawBuf[i + 2].toInt() and 0xFF
                            handleTelnetIac(cmd, opt)
                            i += 3
                        } else if (b == 0xFF && i + 1 < read) {
                            i += 2
                        } else {
                            textBuffer.write(b)
                            i++
                        }
                    }

                    val chunk = textBuffer.toString(Charsets.UTF_8.name())
                    if (chunk.isNotEmpty()) {
                        textBuffer.reset()
                        appendTerminalChunk(chunk)
                    }
                }
                appendLine("[!] Connection closed by remote host.")
            } catch (e: Exception) {
                appendLine("[!] Telnet error: ${e.message}")
            } finally {
                _telnetState.update { it.copy(isConnecting = false, isConnected = false) }
            }
        }
    }

    private fun handleTelnetIac(cmd: Int, opt: Int) {
        val out = outputStream ?: return
        // Politely refuse options so embedded busybox telnetd stays in simple line mode
        val replyCmd = when (cmd) {
            253 -> 252 // DO -> WONT
            251 -> 254 // WILL -> DONT
            else -> return
        }
        runCatching {
            out.write(byteArrayOf(0xFF.toByte(), replyCmd.toByte(), opt.toByte()))
            out.flush()
        }
    }

    fun sendCommand(command: String) {
        val out = outputStream
        if (out == null || !_telnetState.value.isConnected) {
            appendLine("[!] Not connected to a router.")
            return
        }
        scope.launch(Dispatchers.IO) {
            runCatching {
                out.write((command + "\r\n").toByteArray(Charsets.UTF_8))
                out.flush()
                appendLine("> $command")
            }.onFailure { err ->
                appendLine("[!] Send failed: ${err.message}")
            }
        }
    }

    fun disconnect() {
        runCatching { socket?.close() }
        socket = null
        outputStream = null
        readJob?.cancel()
        readJob = null
        if (_telnetState.value.isConnected || _telnetState.value.isConnecting) {
            _telnetState.update { it.copy(isConnected = false, isConnecting = false) }
            appendLine("[*] Disconnected.")
        }
    }

    fun clearOutput() {
        _telnetState.update { it.copy(outputLines = listOf("Console cleared.")) }
    }

    private fun appendTerminalChunk(chunk: String) {
        val cleaned = chunk
            .replace("\u001B\\[[0-9;]*[A-Za-z]".toRegex(), "")
            .replace("\r\n", "\n")
            .replace("\r", "\n")
        val newLines = cleaned.split("\n").filter { it.isNotEmpty() }
        if (newLines.isEmpty()) return
        _telnetState.update { state ->
            state.copy(outputLines = (state.outputLines + newLines).takeLast(200))
        }
    }

    private fun appendLine(line: String) {
        _telnetState.update { state ->
            state.copy(outputLines = (state.outputLines + line).takeLast(200))
        }
    }
}
