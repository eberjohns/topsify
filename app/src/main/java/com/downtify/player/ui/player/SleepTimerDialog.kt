package com.downtify.player.ui.player

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@Composable
fun SleepTimerDialog(
    remainingMs: Long?,
    onSelectMinutes: (Int?) -> Unit,
    onDismiss: () -> Unit
) {
    val presets = listOf(5, 10, 15, 30, 45, 60)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Sleep timer") },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                if (remainingMs != null) {
                    val mins = (remainingMs / 60_000L).toInt()
                    val secs = ((remainingMs % 60_000L) / 1000L).toInt()
                    Text(
                        text = "Time remaining: %d:%02d".format(mins, secs),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(bottom = 8.dp)
                    )
                }
                presets.forEach { mins ->
                    ListItem(
                        headlineContent = { Text("$mins minutes") },
                        modifier = Modifier.clickable {
                            onSelectMinutes(mins)
                            onDismiss()
                        }
                    )
                }
                if (remainingMs != null) {
                    ListItem(
                        headlineContent = {
                            Text("Turn off timer", color = MaterialTheme.colorScheme.error)
                        },
                        modifier = Modifier.clickable {
                            onSelectMinutes(null)
                            onDismiss()
                        }
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Close")
            }
        }
    )
}
