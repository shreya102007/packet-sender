package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Router
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.NetworkProtocol
import com.example.network.ReceivedPacket

@Composable
fun LocalEchoView(
    isListening: Boolean,
    echoPortString: String,
    echoProtocol: NetworkProtocol,
    receivedPackets: List<ReceivedPacket>,
    onPortChanged: (String) -> Unit,
    onProtocolChanged: (NetworkProtocol) -> Unit,
    onToggleEchoServer: () -> Unit,
    onClearReceivedPackets: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Echo Server Config Card
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
        ) {
            Column(
                modifier = Modifier
                    .padding(16.dp)
                    .fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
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
                            imageVector = Icons.Default.Router,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "Local Receiver Tester",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    // Active badge
                    val badgeBg = if (isListening) Color(0xFF2E7D32) else MaterialTheme.colorScheme.outline
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(badgeBg.copy(alpha = 0.15f))
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = if (isListening) "LISTENING ON 127.0.0.1" else "STOPPED",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = badgeBg
                        )
                    }
                }

                Text(
                    text = "Start a local socket listener on this device to verify packet transmission directly without external network servers.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                // Protocol & Port Selection
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Protocol Radio
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(
                            selected = echoProtocol == NetworkProtocol.UDP,
                            onClick = { if (!isListening) onProtocolChanged(NetworkProtocol.UDP) },
                            enabled = !isListening,
                            modifier = Modifier.testTag("radio_echo_udp")
                        )
                        Text("UDP")

                        RadioButton(
                            selected = echoProtocol == NetworkProtocol.TCP,
                            onClick = { if (!isListening) onProtocolChanged(NetworkProtocol.TCP) },
                            enabled = !isListening,
                            modifier = Modifier.testTag("radio_echo_tcp")
                        )
                        Text("TCP")
                    }

                    OutlinedTextField(
                        value = echoPortString,
                        onValueChange = onPortChanged,
                        label = { Text("Port") },
                        enabled = !isListening,
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("input_echo_port"),
                        shape = RoundedCornerShape(10.dp)
                    )
                }

                // Toggle Listener Button
                Button(
                    onClick = onToggleEchoServer,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("button_toggle_echo_server"),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isListening) MaterialTheme.colorScheme.error else Color(0xFF2E7D32)
                    )
                ) {
                    Text(
                        text = if (isListening) "Stop Local Receiver" else "Start Local Receiver on Port $echoPortString",
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        // Received Packets Feed Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Received Packets Stream (${receivedPackets.size})",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )

            IconButton(onClick = onClearReceivedPackets) {
                Icon(imageVector = Icons.Default.DeleteSweep, contentDescription = "Clear Received")
            }
        }

        // Received Packets List
        if (receivedPackets.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .background(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f),
                        shape = RoundedCornerShape(12.dp)
                    ),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = if (isListening) "Waiting for incoming packets on 127.0.0.1:$echoPortString..." else "Receiver is stopped. Click 'Start Local Receiver' above to begin.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(
                    items = receivedPackets,
                    key = { it.id }
                ) { packet ->
                    ReceivedPacketCard(packet = packet)
                }
            }
        }
    }
}

@Composable
private fun ReceivedPacketCard(packet: ReceivedPacket) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
    ) {
        Column(
            modifier = Modifier
                .padding(12.dp)
                .fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "${packet.protocol.displayName} from ${packet.senderAddress}:${packet.senderPort}",
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.primary
                )

                Text(
                    text = packet.timestamp,
                    fontSize = 11.sp,
                    fontFamily = FontFamily.Monospace,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Text(
                text = "Length: ${packet.length} bytes | Data: ${packet.asciiSnippet}",
                fontSize = 12.sp,
                fontFamily = FontFamily.Monospace,
                color = MaterialTheme.colorScheme.onSurface
            )

            // Mini Hex view
            HexDumpViewer(
                data = packet.payload,
                modifier = Modifier.padding(top = 4.dp)
            )
        }
    }
}
