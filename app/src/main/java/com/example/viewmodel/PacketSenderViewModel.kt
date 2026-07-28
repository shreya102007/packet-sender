package com.example.viewmodel

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.model.NetworkProtocol
import com.example.model.PcapFileInfo
import com.example.model.PcapPacket
import com.example.network.ConsoleLogEntry
import com.example.network.DelayMode
import com.example.network.EchoReceiverServer
import com.example.network.PacketSenderEngine
import com.example.network.PayloadMode
import com.example.network.ReceivedPacket
import com.example.network.TransmissionStats
import com.example.parser.PcapParser
import com.example.parser.PcapSampleGenerator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class UiState(
    val isLoadingFile: Boolean = false,
    val loadedFile: PcapFileInfo? = null,
    val selectedPacketForInspection: PcapPacket? = null,
    val destinationIp: String = "127.0.0.1",
    val destinationPortString: String = "8080",
    val selectedProtocol: NetworkProtocol = NetworkProtocol.UDP,
    val delayMode: DelayMode = DelayMode.FIXED_100MS,
    val payloadMode: PayloadMode = PayloadMode.EXTRACTED_PAYLOAD,
    val isEchoServerActive: Boolean = false,
    val echoPortString: String = "8080",
    val echoProtocol: NetworkProtocol = NetworkProtocol.UDP,
    val activeTab: Int = 0 // 0: Sender Controls & Progress, 1: Packets Table, 2: Echo Receiver, 3: Console Logs
)

class PacketSenderViewModel : ViewModel() {

    val engine = PacketSenderEngine()
    val echoServer = EchoReceiverServer()

    private val _uiState = MutableStateFlow(UiState())
    val uiState: StateFlow<UiState> = _uiState.asStateFlow()

    val transmissionStats: StateFlow<TransmissionStats> = engine.stats
    val consoleLogs: StateFlow<List<ConsoleLogEntry>> = engine.logs

    val isListeningEcho: StateFlow<Boolean> = echoServer.isListening
    val echoReceivedPackets: StateFlow<List<ReceivedPacket>> = echoServer.receivedPackets

    private val _toastEvent = MutableSharedFlow<String>()
    val toastEvent: SharedFlow<String> = _toastEvent.asSharedFlow()

    init {
        // Load default DNS sample file on initialization so app has ready-to-test data out of the box!
        loadSamplePcap(PcapSampleGenerator.SampleType.DNS_QUERIES)
    }

    fun selectTab(tabIndex: Int) {
        _uiState.update { it.copy(activeTab = tabIndex) }
    }

    fun loadSamplePcap(sampleType: PcapSampleGenerator.SampleType) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingFile = true) }
            try {
                val sampleInfo = withContext(Dispatchers.Default) {
                    PcapSampleGenerator.generateSample(sampleType)
                }
                _uiState.update {
                    it.copy(
                        isLoadingFile = false,
                        loadedFile = sampleInfo,
                        selectedPacketForInspection = sampleInfo.packets.firstOrNull()
                    )
                }
                engine.setPackets(sampleInfo.packets)
                _toastEvent.emit("Loaded ${sampleInfo.fileName} (${sampleInfo.totalPackets} packets)")
            } catch (e: Exception) {
                _uiState.update { it.copy(isLoadingFile = false) }
                _toastEvent.emit("Failed to load sample: ${e.localizedMessage}")
            }
        }
    }

    fun loadPcapFromUri(context: Context, uri: Uri) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingFile = true) }
            try {
                val fileInfo = withContext(Dispatchers.IO) {
                    val fileName = queryFileName(context, uri) ?: "file.pcap"
                    val contentResolver = context.contentResolver
                    val size = queryFileSize(context, uri)
                    contentResolver.openInputStream(uri)?.use { stream ->
                        PcapParser.parsePcapStream(stream, fileName, size)
                    } ?: throw IllegalStateException("Could not open file input stream")
                }

                _uiState.update {
                    it.copy(
                        isLoadingFile = false,
                        loadedFile = fileInfo,
                        selectedPacketForInspection = fileInfo.packets.firstOrNull()
                    )
                }
                engine.setPackets(fileInfo.packets)
                _toastEvent.emit("Successfully loaded ${fileInfo.fileName} (${fileInfo.totalPackets} packets)")
            } catch (e: Exception) {
                _uiState.update { it.copy(isLoadingFile = false) }
                _toastEvent.emit("Error reading PCAP file: ${e.localizedMessage ?: "Invalid format"}")
            }
        }
    }

    fun setDestinationIp(ip: String) {
        _uiState.update { it.copy(destinationIp = ip) }
        engine.destinationIp = ip.trim()
    }

    fun setDestinationPort(portStr: String) {
        _uiState.update { it.copy(destinationPortString = portStr) }
        val port = portStr.toIntOrNull() ?: 8080
        engine.destinationPort = port
    }

    fun setProtocol(protocol: NetworkProtocol) {
        _uiState.update { it.copy(selectedProtocol = protocol) }
        engine.selectedProtocol = protocol
    }

    fun setDelayMode(delayMode: DelayMode) {
        _uiState.update { it.copy(delayMode = delayMode) }
        engine.delayMode = delayMode
    }

    fun setPayloadMode(payloadMode: PayloadMode) {
        _uiState.update { it.copy(payloadMode = payloadMode) }
        engine.payloadMode = payloadMode
    }

    fun inspectPacket(packet: PcapPacket?) {
        _uiState.update { it.copy(selectedPacketForInspection = packet) }
    }

    // Engine Controls
    fun startTransmission() {
        engine.destinationIp = _uiState.value.destinationIp.ifBlank { "127.0.0.1" }
        engine.destinationPort = _uiState.value.destinationPortString.toIntOrNull() ?: 8080
        engine.selectedProtocol = _uiState.value.selectedProtocol
        engine.delayMode = _uiState.value.delayMode
        engine.payloadMode = _uiState.value.payloadMode
        engine.startTransmission()
    }

    fun pauseTransmission() {
        engine.pauseTransmission()
    }

    fun stopTransmission() {
        engine.stopTransmission()
    }

    fun resetTransmission() {
        engine.resetEngine()
    }

    fun clearLogs() {
        engine.clearLogs()
    }

    // Echo Receiver controls
    fun setEchoPort(portStr: String) {
        _uiState.update { it.copy(echoPortString = portStr) }
    }

    fun setEchoProtocol(protocol: NetworkProtocol) {
        _uiState.update { it.copy(echoProtocol = protocol) }
    }

    fun toggleEchoServer() {
        if (isListeningEcho.value) {
            echoServer.stopListening()
            viewModelScope.launch { _toastEvent.emit("Local Echo Receiver Stopped") }
        } else {
            val port = _uiState.value.echoPortString.toIntOrNull() ?: 8080
            val proto = _uiState.value.echoProtocol
            echoServer.startListening(port, proto)
            viewModelScope.launch { _toastEvent.emit("Started Local ${proto.displayName} Receiver on port $port") }
        }
    }

    fun clearEchoPackets() {
        echoServer.clearReceivedPackets()
    }

    private fun queryFileName(context: Context, uri: Uri): String? {
        var name: String? = null
        if (uri.scheme == "content") {
            context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex("_display_name")
                    if (idx >= 0) name = cursor.getString(idx)
                }
            }
        }
        if (name == null) {
            name = uri.path
            val cut = name?.lastIndexOf('/')
            if (cut != null && cut != -1) {
                name = name.substring(cut + 1)
            }
        }
        return name
    }

    private fun queryFileSize(context: Context, uri: Uri): Long {
        var size: Long = 0L
        if (uri.scheme == "content") {
            context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex("_size")
                    if (idx >= 0) size = cursor.getLong(idx)
                }
            }
        }
        return size
    }
}
