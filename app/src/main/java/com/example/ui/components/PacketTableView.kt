package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.NetworkProtocol
import com.example.model.PcapFileInfo
import com.example.model.PcapPacket

@Composable
fun PacketTableView(
    pcapFileInfo: PcapFileInfo?,
    selectedPacket: PcapPacket?,
    onPacketSelected: (PcapPacket) -> Unit,
    modifier: Modifier = Modifier
) {
    var searchQuery by remember { mutableStateOf("") }

    if (pcapFileInfo == null || pcapFileInfo.packets.isEmpty()) {
        Card(
            modifier = modifier
                .fillMaxWidth()
                .padding(16.dp),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Info,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "No PCAP Packets Loaded",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Please load a PCAP file or select a sample dataset to view parsed packets.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        return
    }

    val filteredPackets = remember(searchQuery, pcapFileInfo) {
        if (searchQuery.isBlank()) {
            pcapFileInfo.packets
        } else {
            pcapFileInfo.packets.filter { pkt ->
                pkt.index.toString().contains(searchQuery) ||
                        (pkt.srcIp?.contains(searchQuery) == true) ||
                        (pkt.dstIp?.contains(searchQuery) == true) ||
                        pkt.detectedProtocol.displayName.contains(searchQuery, ignoreCase = true) ||
                        pkt.payloadPreviewSnippet().contains(searchQuery, ignoreCase = true)
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Search bar
        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            placeholder = { Text("Filter packets by IP, protocol, payload...") },
            leadingIcon = { Icon(imageVector = Icons.Default.Search, contentDescription = null) },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("packet_search_input"),
            shape = RoundedCornerShape(12.dp)
        )

        Text(
            text = "Showing ${filteredPackets.size} of ${pcapFileInfo.totalPackets} packets in ${pcapFileInfo.fileName}",
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.primary
        )

        // Packet List
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(
                items = filteredPackets,
                key = { it.index }
            ) { packet ->
                val isSelected = selectedPacket?.index == packet.index
                val firstMicros = pcapFileInfo.firstPacketMicros

                PacketItemRow(
                    packet = packet,
                    firstMicros = firstMicros,
                    isSelected = isSelected,
                    onClick = { onPacketSelected(packet) }
                )
            }
        }
    }
}

@Composable
private fun PacketItemRow(
    packet: PcapPacket,
    firstMicros: Long,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    val protoColor = when (packet.detectedProtocol) {
        NetworkProtocol.UDP -> Color(0xFF0284C7) // Sky blue
        NetworkProtocol.TCP -> Color(0xFF16A34A) // Green
        NetworkProtocol.ICMP -> Color(0xFFD97706) // Amber
        NetworkProtocol.OTHER -> MaterialTheme.colorScheme.outline
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable { onClick() }
            .testTag("packet_item_${packet.index}"),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isSelected) {
                MaterialTheme.colorScheme.primaryContainer
            } else {
                MaterialTheme.colorScheme.surface
            }
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = if (isSelected) 4.dp else 1.dp)
    ) {
        Column(
            modifier = Modifier
                .padding(12.dp)
                .fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            // Header: #Index | Protocol Tag | Time Offset
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "#${packet.index}",
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 14.sp,
                        color = MaterialTheme.colorScheme.onSurface
                    )

                    // Protocol Tag
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(protoColor.copy(alpha = 0.15f))
                            .padding(horizontal = 8.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = packet.detectedProtocol.displayName,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = protoColor
                        )
                    }
                }

                Text(
                    text = packet.formattedTimeOffset(firstMicros),
                    fontSize = 12.sp,
                    fontFamily = FontFamily.Monospace,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // IP Route row (if extracted)
            val routeStr = if (packet.srcIp != null && packet.dstIp != null) {
                "${packet.srcIp}${packet.srcPort?.let { ":$it" } ?: ""} → ${packet.dstIp}${packet.dstPort?.let { ":$it" } ?: ""}"
            } else {
                "Frame Length: ${packet.capturedLength} bytes"
            }

            Text(
                text = routeStr,
                fontSize = 12.sp,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary
            )

            // Payload snippet
            Text(
                text = "Payload: ${packet.payloadPreviewSnippet(40)}",
                fontSize = 11.sp,
                fontFamily = FontFamily.Monospace,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
