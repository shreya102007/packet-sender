package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun HexDumpViewer(
    data: ByteArray,
    modifier: Modifier = Modifier
) {
    val hScrollState = rememberScrollState()

    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                shape = RoundedCornerShape(8.dp)
            )
            .padding(12.dp)
    ) {
        if (data.isEmpty()) {
            Text(
                text = "< Empty Payload >",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.outline
            )
        } else {
            SelectionContainer {
                Column(
                    modifier = Modifier.horizontalScroll(hScrollState),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    val lines = (data.size + 15) / 16
                    for (lineIdx in 0 until lines) {
                        val offset = lineIdx * 16
                        val offsetHex = String.format("%04X", offset)

                        val chunkEnd = (offset + 16).coerceAtMost(data.size)
                        val chunk = data.copyOfRange(offset, chunkEnd)

                        val hexSb = StringBuilder()
                        val asciiSb = StringBuilder()

                        for (i in 0 until 16) {
                            if (i < chunk.size) {
                                val b = chunk[i].toInt() and 0xFF
                                hexSb.append(String.format("%02X ", b))
                                val c = b.toChar()
                                if (c in ' '..'~') asciiSb.append(c) else asciiSb.append('.')
                            } else {
                                hexSb.append("   ")
                            }
                            if (i == 7) hexSb.append(" ")
                        }

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            // Offset
                            Text(
                                text = offsetHex,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )

                            // Hex bytes
                            Text(
                                text = hexSb.toString(),
                                fontFamily = FontFamily.Monospace,
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurface
                            )

                            // ASCII representation
                            Text(
                                text = "| $asciiSb |",
                                fontFamily = FontFamily.Monospace,
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.tertiary
                            )
                        }
                    }
                }
            }
        }
    }
}
