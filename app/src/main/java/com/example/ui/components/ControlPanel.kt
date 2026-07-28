package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.network.TransmissionState

@Composable
fun ControlPanel(
    transmissionState: TransmissionState,
    onStart: () -> Unit,
    onPause: () -> Unit,
    onStop: () -> Unit,
    onReset: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        val isSending = transmissionState == TransmissionState.SENDING
        val isPaused = transmissionState == TransmissionState.PAUSED
        val isStopped = transmissionState == TransmissionState.STOPPED || transmissionState == TransmissionState.FINISHED || transmissionState == TransmissionState.ERROR

        // Start / Resume Button
        Button(
            onClick = onStart,
            enabled = !isSending,
            modifier = Modifier
                .weight(1f)
                .testTag("button_start"),
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = Color(0xFF2E7D32), // Forest green
                contentColor = Color.White
            )
        ) {
            Icon(
                imageVector = Icons.Default.PlayArrow,
                contentDescription = if (isPaused) "Resume" else "Start"
            )
            Text(
                text = if (isPaused) "Resume" else "Start",
                modifier = Modifier.padding(start = 4.dp)
            )
        }

        // Pause Button
        Button(
            onClick = onPause,
            enabled = isSending,
            modifier = Modifier
                .weight(1f)
                .testTag("button_pause"),
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = Color(0xFFED6C02), // Amber
                contentColor = Color.White
            )
        ) {
            Icon(
                imageVector = Icons.Default.Pause,
                contentDescription = "Pause"
            )
            Text(
                text = "Pause",
                modifier = Modifier.padding(start = 4.dp)
            )
        }

        // Stop Button
        Button(
            onClick = onStop,
            enabled = isSending || isPaused,
            modifier = Modifier
                .weight(1f)
                .testTag("button_stop"),
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.error,
                contentColor = MaterialTheme.colorScheme.onError
            )
        ) {
            Icon(
                imageVector = Icons.Default.Stop,
                contentDescription = "Stop"
            )
            Text(
                text = "Stop",
                modifier = Modifier.padding(start = 4.dp)
            )
        }

        // Reset Button
        OutlinedButton(
            onClick = onReset,
            enabled = !isSending,
            modifier = Modifier
                .weight(1f)
                .testTag("button_reset"),
            shape = RoundedCornerShape(12.dp)
        ) {
            Icon(
                imageVector = Icons.Default.RestartAlt,
                contentDescription = "Reset"
            )
            Text(
                text = "Reset",
                modifier = Modifier.padding(start = 4.dp)
            )
        }
    }
}
