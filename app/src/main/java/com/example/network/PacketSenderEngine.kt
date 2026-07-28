package com.example.network

import com.example.model.NetworkProtocol
import com.example.model.PcapPacket
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.Socket
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class TransmissionState {
    STOPPED,
    SENDING,
    PAUSED,
    FINISHED,
    ERROR
}

enum class DelayMode(val displayName: String) {
    FIXED_10MS("10 ms"),
    FIXED_50MS("50 ms"),
    FIXED_100MS("100 ms"),
    FIXED_500MS("500 ms"),
    FIXED_1000MS("1 sec"),
    PCAP_TIMING("PCAP Original Timing"),
    BURST_0MS("Burst (0 ms)")
}

enum class PayloadMode(val displayName: String, val description: String) {
    EXTRACTED_PAYLOAD("Extracted Payload", "Send application payload (UDP/TCP data)"),
    RAW_FRAME_BYTES("Raw PCAP Frame", "Send full Ethernet/IP raw packet frame bytes")
}

data class ConsoleLogEntry(
    val id: Long = System.nanoTime(),
    val timestamp: String = SimpleDateFormat("HH:mm:ss.SSS", Locale.US).format(Date()),
    val message: String,
    val isError: Boolean = false,
    val isSuccess: Boolean = false,
    val isInfo: Boolean = true
)

data class TransmissionStats(
    val state: TransmissionState = TransmissionState.STOPPED,
    val packetsSent: Int = 0,
    val packetsTotal: Int = 0,
    val bytesSent: Long = 0L,
    val packetsSuccess: Int = 0,
    val packetsFailed: Int = 0,
    val progressFraction: Float = 0f,
    val packetsPerSec: Double = 0.0,
    val currentPacketIndex: Int = 0,
    val errorMessage: String? = null
)

class PacketSenderEngine {

    private val _stats = MutableStateFlow(TransmissionStats())
    val stats: StateFlow<TransmissionStats> = _stats.asStateFlow()

    private val _logs = MutableStateFlow<List<ConsoleLogEntry>>(emptyList())
    val logs: StateFlow<List<ConsoleLogEntry>> = _logs.asStateFlow()

    private var job: Job? = null
    private val scope = CoroutineScope(Dispatchers.IO)

    // Config fields
    var selectedProtocol: NetworkProtocol = NetworkProtocol.UDP
    var destinationIp: String = "127.0.0.1"
    var destinationPort: Int = 8080
    var delayMode: DelayMode = DelayMode.FIXED_100MS
    var payloadMode: PayloadMode = PayloadMode.EXTRACTED_PAYLOAD

    private var currentPacketList: List<PcapPacket> = emptyList()
    private var currentIndex: Int = 0
    private var bytesTransmittedSoFar: Long = 0L
    private var successCount: Int = 0
    private var failCount: Int = 0
    private var startTimeMillis: Long = 0L

    fun setPackets(packets: List<PcapPacket>) {
        currentPacketList = packets
        resetEngine()
    }

    fun startTransmission() {
        if (currentPacketList.isEmpty()) {
            addLog("No packets loaded to send. Please select a PCAP file or sample.", isError = true)
            return
        }

        if (_stats.value.state == TransmissionState.SENDING) {
            return // Already sending
        }

        if (_stats.value.state == TransmissionState.PAUSED) {
            // Resume
            addLog("Resuming transmission from packet #${currentIndex + 1}...")
            _stats.update { it.copy(state = TransmissionState.SENDING) }
            launchSendingLoop()
            return
        }

        // Fresh Start
        currentIndex = 0
        bytesTransmittedSoFar = 0L
        successCount = 0
        failCount = 0
        startTimeMillis = System.currentTimeMillis()

        addLog("Starting $selectedProtocol packet transmission to $destinationIp:$destinationPort")
        addLog("Total packets: ${currentPacketList.size} | Mode: ${payloadMode.displayName} | Delay: ${delayMode.displayName}")

        _stats.update {
            TransmissionStats(
                state = TransmissionState.SENDING,
                packetsSent = 0,
                packetsTotal = currentPacketList.size,
                bytesSent = 0L,
                packetsSuccess = 0,
                packetsFailed = 0,
                progressFraction = 0f,
                currentPacketIndex = 0
            )
        }

        launchSendingLoop()
    }

    fun pauseTransmission() {
        if (_stats.value.state == TransmissionState.SENDING) {
            job?.cancel()
            _stats.update { it.copy(state = TransmissionState.PAUSED) }
            addLog("Transmission paused at packet #${currentIndex + 1} of ${currentPacketList.size}.")
        }
    }

    fun stopTransmission() {
        job?.cancel()
        _stats.update { it.copy(state = TransmissionState.STOPPED) }
        addLog("Transmission stopped by user.")
    }

    fun resetEngine() {
        job?.cancel()
        currentIndex = 0
        bytesTransmittedSoFar = 0L
        successCount = 0
        failCount = 0

        _stats.update {
            TransmissionStats(
                state = TransmissionState.STOPPED,
                packetsSent = 0,
                packetsTotal = currentPacketList.size,
                bytesSent = 0L,
                packetsSuccess = 0,
                packetsFailed = 0,
                progressFraction = 0f,
                currentPacketIndex = 0
            )
        }
        addLog("Engine reset. Ready to send ${currentPacketList.size} packets.")
    }

    fun clearLogs() {
        _logs.value = emptyList()
    }

    private fun addLog(message: String, isError: Boolean = false, isSuccess: Boolean = false) {
        val entry = ConsoleLogEntry(
            message = message,
            isError = isError,
            isSuccess = isSuccess,
            isInfo = !isError && !isSuccess
        )
        _logs.update { list ->
            val updated = list + entry
            if (updated.size > 200) updated.takeLast(200) else updated
        }
    }

    private fun launchSendingLoop() {
        job?.cancel()
        job = scope.launch {
            when (selectedProtocol) {
                NetworkProtocol.UDP -> sendUdpPackets()
                NetworkProtocol.TCP -> sendTcpPackets()
                else -> sendUdpPackets()
            }
        }
    }

    private suspend fun sendUdpPackets() = withContext(Dispatchers.IO) {
        var socket: DatagramSocket? = null
        try {
            socket = DatagramSocket()
            val address = InetAddress.getByName(destinationIp)

            var prevPktMicros = if (currentPacketList.isNotEmpty()) {
                currentPacketList[0].timestampSeconds * 1_000_000L + currentPacketList[0].timestampMicros
            } else 0L

            while (currentIndex < currentPacketList.size && _stats.value.state == TransmissionState.SENDING) {
                val packet = currentPacketList[currentIndex]

                // Calculate delay before packet
                val currPktMicros = packet.timestampSeconds * 1_000_000L + packet.timestampMicros
                val delayMs = calculateDelayMs(currPktMicros - prevPktMicros)
                if (delayMs > 0) {
                    delay(delayMs)
                }
                prevPktMicros = currPktMicros

                val dataToSend = if (payloadMode == PayloadMode.EXTRACTED_PAYLOAD) {
                    if (packet.payloadBytes.isNotEmpty()) packet.payloadBytes else packet.rawFrameBytes
                } else {
                    packet.rawFrameBytes
                }

                try {
                    val dgPacket = DatagramPacket(dataToSend, dataToSend.size, address, destinationPort)
                    socket.send(dgPacket)

                    successCount++
                    bytesTransmittedSoFar += dataToSend.size
                    addLog("UDP Sent Packet #${packet.index} (${dataToSend.size} bytes) -> $destinationIp:$destinationPort", isSuccess = true)
                } catch (e: Exception) {
                    failCount++
                    addLog("UDP Error Packet #${packet.index}: ${e.localizedMessage ?: "Transmission failed"}", isError = true)
                }

                currentIndex++
                updateStatsProgress()
            }

            if (currentIndex >= currentPacketList.size) {
                _stats.update { it.copy(state = TransmissionState.FINISHED) }
                addLog("Completed sending all ${currentPacketList.size} packets via UDP!", isSuccess = true)
            }
        } catch (e: Exception) {
            _stats.update { it.copy(state = TransmissionState.ERROR, errorMessage = e.localizedMessage) }
            addLog("Socket Initialization Error: ${e.localizedMessage}", isError = true)
        } finally {
            socket?.close()
        }
    }

    private suspend fun sendTcpPackets() = withContext(Dispatchers.IO) {
        var socket: Socket? = null
        try {
            addLog("Connecting TCP Socket to $destinationIp:$destinationPort...")
            socket = Socket(destinationIp, destinationPort)
            socket.soTimeout = 3000
            val outputStream = socket.getOutputStream()
            addLog("TCP Connected successfully to $destinationIp:$destinationPort!", isSuccess = true)

            var prevPktMicros = if (currentPacketList.isNotEmpty()) {
                currentPacketList[0].timestampSeconds * 1_000_000L + currentPacketList[0].timestampMicros
            } else 0L

            while (currentIndex < currentPacketList.size && _stats.value.state == TransmissionState.SENDING) {
                val packet = currentPacketList[currentIndex]

                val currPktMicros = packet.timestampSeconds * 1_000_000L + packet.timestampMicros
                val delayMs = calculateDelayMs(currPktMicros - prevPktMicros)
                if (delayMs > 0) {
                    delay(delayMs)
                }
                prevPktMicros = currPktMicros

                val dataToSend = if (payloadMode == PayloadMode.EXTRACTED_PAYLOAD) {
                    if (packet.payloadBytes.isNotEmpty()) packet.payloadBytes else packet.rawFrameBytes
                } else {
                    packet.rawFrameBytes
                }

                try {
                    outputStream.write(dataToSend)
                    outputStream.flush()

                    successCount++
                    bytesTransmittedSoFar += dataToSend.size
                    addLog("TCP Sent Packet #${packet.index} (${dataToSend.size} bytes) -> $destinationIp:$destinationPort", isSuccess = true)
                } catch (e: Exception) {
                    failCount++
                    addLog("TCP Error Packet #${packet.index}: ${e.localizedMessage}", isError = true)
                }

                currentIndex++
                updateStatsProgress()
            }

            if (currentIndex >= currentPacketList.size) {
                _stats.update { it.copy(state = TransmissionState.FINISHED) }
                addLog("Completed sending all ${currentPacketList.size} packets via TCP!", isSuccess = true)
            }
        } catch (e: Exception) {
            _stats.update { it.copy(state = TransmissionState.ERROR, errorMessage = e.localizedMessage) }
            addLog("TCP Connection Failed ($destinationIp:$destinationPort): ${e.localizedMessage}", isError = true)
        } finally {
            try {
                socket?.close()
            } catch (_: Exception) {}
        }
    }

    private fun calculateDelayMs(diffMicros: Long): Long {
        return when (delayMode) {
            DelayMode.FIXED_10MS -> 10L
            DelayMode.FIXED_50MS -> 50L
            DelayMode.FIXED_100MS -> 100L
            DelayMode.FIXED_500MS -> 500L
            DelayMode.FIXED_1000MS -> 1000L
            DelayMode.BURST_0MS -> 0L
            DelayMode.PCAP_TIMING -> {
                val ms = diffMicros / 1000L
                ms.coerceIn(1L, 2000L) // Clamp extreme PCAP gaps for pleasant UX
            }
        }
    }

    private fun updateStatsProgress() {
        val total = currentPacketList.size
        val fraction = if (total > 0) currentIndex.toFloat() / total.toFloat() else 0f

        val elapsedSec = (System.currentTimeMillis() - startTimeMillis) / 1000.0
        val pps = if (elapsedSec > 0) currentIndex / elapsedSec else 0.0

        _stats.update {
            it.copy(
                packetsSent = currentIndex,
                packetsTotal = total,
                bytesSent = bytesTransmittedSoFar,
                packetsSuccess = successCount,
                packetsFailed = failCount,
                progressFraction = fraction.coerceIn(0f, 1f),
                packetsPerSec = pps,
                currentPacketIndex = currentIndex
            )
        }
    }
}
