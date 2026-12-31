package com.downtify.player.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.downtify.player.data.scan.StorageVolumeInfo
import java.io.File

@Composable
fun FolderPickerScreen(
    volumes: List<StorageVolumeInfo>,
    onSelectFolder: (File) -> Unit,
    onCancel: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    var selectedVolume by remember(volumes) {
        mutableStateOf(volumes.firstOrNull { it.isRemovable } ?: volumes.firstOrNull())
    }
    var currentDir by remember(selectedVolume) {
        mutableStateOf(selectedVolume?.rootDir)
    }

    val subDirs = remember(currentDir) {
        currentDir?.listFiles()
            ?.filter { it.isDirectory && !it.name.startsWith(".") }
            ?.sortedBy { it.name.lowercase() }
            .orEmpty()
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {
        Text(
            text = "Choose Downtify music folder",
            style = MaterialTheme.typography.headlineSmall
        )
        Spacer(Modifier.height(12.dp))

        if (volumes.isEmpty()) {
            Text(
                text = "No readable storage volumes found.",
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                volumes.forEach { vol ->
                    val isSelected = vol.rootDir.absolutePath == selectedVolume?.rootDir?.absolutePath
                    if (isSelected) {
                        Button(onClick = {
                            selectedVolume = vol
                            currentDir = vol.rootDir
                        }) {
                            Text(vol.label)
                        }
                    } else {
                        OutlinedButton(onClick = {
                            selectedVolume = vol
                            currentDir = vol.rootDir
                        }) {
                            Text(vol.label)
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(12.dp))
        Text(
            text = currentDir?.absolutePath ?: "",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(8.dp))

        val canGoUp = currentDir != null &&
            selectedVolume != null &&
            currentDir?.absolutePath != selectedVolume?.rootDir?.absolutePath

        if (canGoUp) {
            OutlinedButton(
                onClick = { currentDir = currentDir?.parentFile },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Up (..)")
            }
            Spacer(Modifier.height(8.dp))
        }

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            items(subDirs, key = { it.absolutePath }) { dir ->
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { currentDir = dir },
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant
                    )
                ) {
                    Text(
                        text = dir.name,
                        style = MaterialTheme.typography.bodyLarge,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            }
        }

        Spacer(Modifier.height(12.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)
        ) {
            if (onCancel != null) {
                OutlinedButton(onClick = onCancel) {
                    Text("Cancel")
                }
            }
            Button(
                enabled = currentDir != null,
                onClick = { currentDir?.let(onSelectFolder) }
            ) {
                Text("Use this folder")
            }
        }
    }
}
