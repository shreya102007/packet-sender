package com.example.network

import com.example.model.NetworkProtocol
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.ServerSocket
import java.net.Socket
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class ReceivedPacket(
    val id: Long = System.nanoTime(),
    val timestamp: String = SimpleDateFormat("HH:mm:ss.SSS", Locale.US).format(Date()),
    val protocol: NetworkProtocol,
    val senderAddress: String,
    val senderPort: Int,
    val payload: ByteArray
) {
    val length: Int get() = payload.size

    val asciiSnippet: String get() {
        return payload.map { b ->
            val c = b.toInt().toChar()
            if (c in ' '..'~') c else '.'
        }.joinToString("")
    }

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (javaClass != other?.javaClass) return false
        other as ReceivedPacket
        return id == other.id
    }

    override fun hashCode(): Int {
        return id.hashCode()
    }
}

class EchoReceiverServer {

    private val _isListening = MutableStateFlow(false)
    val isListening: StateFlow<Boolean> = _isListening.asStateFlow()

    private val _listeningPort = MutableStateFlow(8080)
    val listeningPort: StateFlow<Int> = _listeningPort.asStateFlow()

    private val _listeningProtocol = MutableStateFlow(NetworkProtocol.UDP)
    val listeningProtocol: StateFlow<NetworkProtocol> = _listeningProtocol.asStateFlow()

    private val _receivedPackets = MutableStateFlow<List<ReceivedPacket>>(emptyList())
    val receivedPackets: StateFlow<List<ReceivedPacket>> = _receivedPackets.asStateFlow()

    private var job: Job? = null
    private val scope = CoroutineScope(Dispatchers.IO)

    fun startListening(port: Int, protocol: NetworkProtocol) {
        stopListening()
        _listeningPort.value = port
        _listeningProtocol.value = protocol
        _isListening.value = true

        job = scope.launch {
            if (protocol == NetworkProtocol.UDP) {
                listenUdp(port)
            } else {
                listenTcp(port)
            }
        }
    }

    fun stopListening() {
        _isListening.value = false
        job?.cancel()
        job = null
    }

    fun clearReceivedPackets() {
        _receivedPackets.value = emptyList()
    }

    private suspend fun listenUdp(port: Int) = withContext(Dispatchers.IO) {
        var socket: DatagramSocket? = null
        try {
            socket = DatagramSocket(port)
            val buffer = ByteArray(65535)

            while (_isListening.value) {
                val packet = DatagramPacket(buffer, buffer.size)
                socket.receive(packet)

                val data = packet.data.copyOfRange(packet.offset, packet.offset + packet.length)
                val rx = ReceivedPacket(
                    protocol = NetworkProtocol.UDP,
                    senderAddress = packet.address.hostAddress ?: "unknown",
                    senderPort = packet.port,
                    payload = data
                )

                _receivedPackets.update { list ->
                    val updated = listOf(rx) + list
                    if (updated.size > 100) updated.take(100) else updated
                }
            }
        } catch (_: Exception) {
            // Socket closed or cancelled
        } finally {
            socket?.close()
            _isListening.value = false
        }
    }

    private suspend fun listenTcp(port: Int) = withContext(Dispatchers.IO) {
        var serverSocket: ServerSocket? = null
        try {
            serverSocket = ServerSocket(port)

            while (_isListening.value) {
                val clientSocket: Socket = serverSocket.accept()
                scope.launch {
                    handleTcpClient(clientSocket)
                }
            }
        } catch (_: Exception) {
            // Socket closed or cancelled
        } finally {
            serverSocket?.close()
            _isListening.value = false
        }
    }

    private suspend fun handleTcpClient(socket: Socket) = withContext(Dispatchers.IO) {
        try {
            val inputStream = socket.getInputStream()
            val buffer = ByteArray(4096)
            val senderIp = socket.inetAddress?.hostAddress ?: "127.0.0.1"
            val senderPort = socket.port

            while (_isListening.value && !socket.isClosed) {
                val read = inputStream.read(buffer)
                if (read <= 0) break

                val data = buffer.copyOfRange(0, read)
                val rx = ReceivedPacket(
                    protocol = NetworkProtocol.TCP,
                    senderAddress = senderIp,
                    senderPort = senderPort,
                    payload = data
                )

                _receivedPackets.update { list ->
                    val updated = listOf(rx) + list
                    if (updated.size > 100) updated.take(100) else updated
                }
            }
        } catch (_: Exception) {
        } finally {
            try {
                socket.close()
            } catch (_: Exception) {}
        }
    }
}
