package com.example.ui

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Router
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ui.components.ConsoleLogView
import com.example.ui.components.ControlPanel
import com.example.ui.components.LocalEchoView
import com.example.ui.components.NetworkSettingsCard
import com.example.ui.components.PacketInspectorDialog
import com.example.ui.components.PacketTableView
import com.example.ui.components.ProgressStatsCard
import com.example.viewmodel.PacketSenderViewModel
import kotlinx.coroutines.flow.collectLatest

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PacketSenderApp(
    viewModel: PacketSenderViewModel = viewModel()
) {
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsState()
    val stats by viewModel.transmissionStats.collectAsState()
    val logs by viewModel.consoleLogs.collectAsState()
    val isListeningEcho by viewModel.isListeningEcho.collectAsState()
    val echoReceivedPackets by viewModel.echoReceivedPackets.collectAsState()

    val snackbarHostState = remember { SnackbarHostState() }

    // File Picker Launcher for browsing file manager
    val pcapFilePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        uri?.let { viewModel.loadPcapFromUri(context, it) }
    }

    // Handle toast events
    LaunchedEffect(Unit) {
        viewModel.toastEvent.collectLatest { msg ->
            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "Packet Sender",
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.titleLarge
                        )
                        Text(
                            text = "PCAP File Network Transmission Tool",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    titleContentColor = MaterialTheme.colorScheme.onPrimaryContainer
                ),
                actions = {
                    if (uiState.isLoadingFile) {
                        CircularProgressIndicator(
                            modifier = Modifier.padding(end = 16.dp),
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }
            )
        },
        bottomBar = {
            NavigationBar(
                modifier = Modifier.testTag("bottom_navigation_bar")
            ) {
                NavigationBarItem(
                    selected = uiState.activeTab == 0,
                    onClick = { viewModel.selectTab(0) },
                    icon = { Icon(Icons.Default.PlayCircle, contentDescription = "Sender Controls") },
                    label = { Text("Sender Controls") },
                    modifier = Modifier.testTag("tab_sender_controls")
                )
                NavigationBarItem(
                    selected = uiState.activeTab == 1,
                    onClick = { viewModel.selectTab(1) },
                    icon = { Icon(Icons.Default.List, contentDescription = "PCAP Packets") },
                    label = { Text("PCAP Packets") },
                    modifier = Modifier.testTag("tab_pcap_packets")
                )
                NavigationBarItem(
                    selected = uiState.activeTab == 2,
                    onClick = { viewModel.selectTab(2) },
                    icon = { Icon(Icons.Default.Router, contentDescription = "Local Receiver") },
                    label = { Text("Local Receiver") },
                    modifier = Modifier.testTag("tab_local_receiver")
                )
            }
        },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            when (uiState.activeTab) {
                0 -> {
                    // TAB 0: SENDER CONTROLS & PROGRESS
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(16.dp)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        // 1. Progress & Stats Card (Progress bar using Kotlin/Android)
                        ProgressStatsCard(stats = stats)

                        // 2. Control Buttons (Start, Pause, Stop, Reset)
                        ControlPanel(
                            transmissionState = stats.state,
                            onStart = { viewModel.startTransmission() },
                            onPause = { viewModel.pauseTransmission() },
                            onStop = { viewModel.stopTransmission() },
                            onReset = { viewModel.resetTransmission() }
                        )

                        // 3. Network Interface & File Selection Settings
                        NetworkSettingsCard(
                            loadedFile = uiState.loadedFile,
                            destinationIp = uiState.destinationIp,
                            destinationPort = uiState.destinationPortString,
                            selectedProtocol = uiState.selectedProtocol,
                            delayMode = uiState.delayMode,
                            payloadMode = uiState.payloadMode,
                            onBrowseFile = {
                                pcapFilePickerLauncher.launch(arrayOf("*/*", "application/vnd.tcpdump.pcap", "application/x-pcap"))
                            },
                            onSelectSample = { sampleType ->
                                viewModel.loadSamplePcap(sampleType)
                            },
                            onIpChanged = { viewModel.setDestinationIp(it) },
                            onPortChanged = { viewModel.setDestinationPort(it) },
                            onProtocolChanged = { viewModel.setProtocol(it) },
                            onDelayModeChanged = { viewModel.setDelayMode(it) },
                            onPayloadModeChanged = { viewModel.setPayloadMode(it) }
                        )

                        // 4. Console Log View
                        ConsoleLogView(
                            logs = logs,
                            onClearLogs = { viewModel.clearLogs() }
                        )
                    }
                }

                1 -> {
                    // TAB 1: PCAP PACKETS TABLE
                    PacketTableView(
                        pcapFileInfo = uiState.loadedFile,
                        selectedPacket = uiState.selectedPacketForInspection,
                        onPacketSelected = { packet ->
                            viewModel.inspectPacket(packet)
                        }
                    )
                }

                2 -> {
                    // TAB 2: LOCAL ECHO RECEIVER TESTER
                    LocalEchoView(
                        isListening = isListeningEcho,
                        echoPortString = uiState.echoPortString,
                        echoProtocol = uiState.echoProtocol,
                        receivedPackets = echoReceivedPackets,
                        onPortChanged = { viewModel.setEchoPort(it) },
                        onProtocolChanged = { viewModel.setEchoProtocol(it) },
                        onToggleEchoServer = { viewModel.toggleEchoServer() },
                        onClearReceivedPackets = { viewModel.clearEchoPackets() }
                    )
                }
            }

            // Packet Inspector Dialog (if selected)
            if (uiState.selectedPacketForInspection != null && uiState.activeTab == 1) {
                PacketInspectorDialog(
                    packet = uiState.selectedPacketForInspection!!,
                    onDismiss = { viewModel.inspectPacket(null) }
                )
            }
        }
    }
}
