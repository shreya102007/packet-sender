package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.NetworkCheck
import androidx.compose.material.icons.filled.Receipt
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.NetworkProtocol
import com.example.model.PcapFileInfo
import com.example.network.DelayMode
import com.example.network.PayloadMode
import com.example.parser.PcapSampleGenerator

@Composable
fun NetworkSettingsCard(
    loadedFile: PcapFileInfo?,
    destinationIp: String,
    destinationPort: String,
    selectedProtocol: NetworkProtocol,
    delayMode: DelayMode,
    payloadMode: PayloadMode,
    onBrowseFile: () -> Unit,
    onSelectSample: (PcapSampleGenerator.SampleType) -> Unit,
    onIpChanged: (String) -> Unit,
    onPortChanged: (String) -> Unit,
    onProtocolChanged: (NetworkProtocol) -> Unit,
    onDelayModeChanged: (DelayMode) -> Unit,
    onPayloadModeChanged: (PayloadMode) -> Unit,
    modifier: Modifier = Modifier
) {
    var sampleMenuExpanded by remember { mutableStateOf(false) }
    var delayMenuExpanded by remember { mutableStateOf(false) }
    var payloadMenuExpanded by remember { mutableStateOf(false) }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. PCAP File Selection Card
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
            )
        ) {
            Column(
                modifier = Modifier
                    .padding(16.dp)
                    .fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Receipt,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "PCAP File Source",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    // Sample File Selector Button
                    Box {
                        OutlinedButton(
                            onClick = { sampleMenuExpanded = true },
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.testTag("button_sample_pcaps")
                        ) {
                            Text("Samples", fontSize = 12.sp)
                            Icon(imageVector = Icons.Default.ArrowDropDown, contentDescription = null)
                        }

                        DropdownMenu(
                            expanded = sampleMenuExpanded,
                            onDismissRequest = { sampleMenuExpanded = false }
                        ) {
                            PcapSampleGenerator.SampleType.values().forEach { sample ->
                                DropdownMenuItem(
                                    text = {
                                        Column {
                                            Text(sample.title, fontWeight = FontWeight.Bold)
                                            Text(sample.description, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                    },
                                    onClick = {
                                        sampleMenuExpanded = false
                                        onSelectSample(sample)
                                    }
                                )
                            }
                        }
                    }
                }

                // Selected File Info Display
                if (loadedFile != null) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                color = MaterialTheme.colorScheme.surface,
                                shape = RoundedCornerShape(10.dp)
                            )
                            .padding(12.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = loadedFile.fileName,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "Packets: ${loadedFile.totalPackets} | Size: ${loadedFile.fileSize} bytes | Type: ${loadedFile.linkTypeName}",
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                // Browse File Manager Button
                Button(
                    onClick = onBrowseFile,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("button_browse_file"),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary
                    )
                ) {
                    Icon(imageVector = Icons.Default.FolderOpen, contentDescription = "Browse File Manager")
                    Text(
                        text = "Browse File Manager (.pcap)",
                        modifier = Modifier.padding(start = 8.dp),
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        // 2. Network Interface & Destination Configuration Card
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surface
            ),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
        ) {
            Column(
                modifier = Modifier
                    .padding(16.dp)
                    .fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.NetworkCheck,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "Network Interface Settings",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }

                // Network Protocol Choice (UDP vs TCP)
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "Network Interface / Protocol",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { onProtocolChanged(NetworkProtocol.UDP) }
                                .padding(end = 8.dp)
                        ) {
                            RadioButton(
                                selected = selectedProtocol == NetworkProtocol.UDP,
                                onClick = { onProtocolChanged(NetworkProtocol.UDP) },
                                modifier = Modifier.testTag("radio_udp")
                            )
                            Text(text = "UDP Protocol", fontWeight = FontWeight.Medium)
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { onProtocolChanged(NetworkProtocol.TCP) }
                                .padding(end = 8.dp)
                        ) {
                            RadioButton(
                                selected = selectedProtocol == NetworkProtocol.TCP,
                                onClick = { onProtocolChanged(NetworkProtocol.TCP) },
                                modifier = Modifier.testTag("radio_tcp")
                            )
                            Text(text = "TCP Protocol", fontWeight = FontWeight.Medium)
                        }
                    }
                }

                // Destination IP and Port Inputs
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // Destination IP Field
                    OutlinedTextField(
                        value = destinationIp,
                        onValueChange = onIpChanged,
                        label = { Text("Destination IP") },
                        placeholder = { Text("127.0.0.1") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier
                            .weight(1.8f)
                            .testTag("input_dest_ip"),
                        shape = RoundedCornerShape(10.dp)
                    )

                    // Destination Port Field
                    OutlinedTextField(
                        value = destinationPort,
                        onValueChange = onPortChanged,
                        label = { Text("Port") },
                        placeholder = { Text("8080") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("input_dest_port"),
                        shape = RoundedCornerShape(10.dp)
                    )
                }

                // Quick IP Preset Chips
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Presets:", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    listOf("127.0.0.1", "10.0.2.2", "192.168.1.1").forEach { preset ->
                        FilterChip(
                            selected = destinationIp == preset,
                            onClick = { onIpChanged(preset) },
                            label = { Text(preset, fontSize = 11.sp) }
                        )
                    }
                }

                // Delay Mode Selector
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "Inter-Packet Delay",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Box(modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(
                            onClick = { delayMenuExpanded = true },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(text = delayMode.displayName)
                                Icon(imageVector = Icons.Default.ArrowDropDown, contentDescription = null)
                            }
                        }

                        DropdownMenu(
                            expanded = delayMenuExpanded,
                            onDismissRequest = { delayMenuExpanded = false }
                        ) {
                            DelayMode.values().forEach { mode ->
                                DropdownMenuItem(
                                    text = { Text(mode.displayName) },
                                    onClick = {
                                        delayMenuExpanded = false
                                        onDelayModeChanged(mode)
                                    }
                                )
                            }
                        }
                    }
                }

                // Payload Mode Selector
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "Transmission Payload Mode",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Box(modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(
                            onClick = { payloadMenuExpanded = true },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(text = payloadMode.displayName)
                                Icon(imageVector = Icons.Default.ArrowDropDown, contentDescription = null)
                            }
                        }

                        DropdownMenu(
                            expanded = payloadMenuExpanded,
                            onDismissRequest = { payloadMenuExpanded = false }
                        ) {
                            PayloadMode.values().forEach { mode ->
                                DropdownMenuItem(
                                    text = {
                                        Column {
                                            Text(mode.displayName, fontWeight = FontWeight.Bold)
                                            Text(mode.description, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                    },
                                    onClick = {
                                        payloadMenuExpanded = false
                                        onPayloadModeChanged(mode)
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
