package com.downtify.player.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.downtify.player.data.scan.ScanProgress
import com.downtify.player.data.scan.ScanResult

@Composable
fun SettingsScreen(
    folderPath: String,
    songCount: Int,
    isScanning: Boolean,
    scanProgress: ScanProgress?,
    lastScanResult: ScanResult?,
    onRescan: () -> Unit,
    onChangeFolder: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Back"
                )
            }
            Text(
                text = "Settings",
                style = MaterialTheme.typography.headlineSmall
            )
        }

        Spacer(Modifier.height(16.dp))
        Text(
            text = "Music folder",
            style = MaterialTheme.typography.titleMedium
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = folderPath,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(Modifier.height(16.dp))
        Text(
            text = "Library",
            style = MaterialTheme.typography.titleMedium
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = "$songCount songs indexed",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        if (lastScanResult is ScanResult.StorageUnavailable) {
            Spacer(Modifier.height(8.dp))
            Text(
                text = "SD card not available",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error
            )
        } else if (lastScanResult is ScanResult.Success) {
            Spacer(Modifier.height(4.dp))
            Text(
                text = "Last scan: ${lastScanResult.totalAudioFiles} audio files, ${lastScanResult.duplicatesHidden} duplicates hidden, ${lastScanResult.playlistsImported} M3U playlists",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        if (isScanning && scanProgress != null) {
            Spacer(Modifier.height(12.dp))
            Text(
                text = if (scanProgress.totalFiles > 0) {
                    "${scanProgress.phase} (${scanProgress.scannedFiles}/${scanProgress.totalFiles})"
                } else {
                    scanProgress.phase
                },
                style = MaterialTheme.typography.bodySmall
            )
            Spacer(Modifier.height(6.dp))
            if (scanProgress.totalFiles > 0) {
                LinearProgressIndicator(
                    progress = { scanProgress.scannedFiles.toFloat() / scanProgress.totalFiles },
                    modifier = Modifier.fillMaxWidth()
                )
            } else {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }
        }

        Spacer(Modifier.height(16.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Button(enabled = !isScanning, onClick = onRescan) {
                Text(if (lastScanResult is ScanResult.StorageUnavailable) "Retry" else "Rescan")
            }
            OutlinedButton(enabled = !isScanning, onClick = onChangeFolder) {
                Text("Change folder")
            }
        }
    }
}
