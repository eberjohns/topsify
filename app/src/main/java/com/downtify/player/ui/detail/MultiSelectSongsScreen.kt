package com.downtify.player.ui.detail

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.unit.dp
import com.downtify.player.data.db.SongEntity
import com.downtify.player.ui.components.SongRow

@Composable
fun MultiSelectSongsScreen(
    allSongs: List<SongEntity>,
    onConfirm: (List<String>) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    var query by remember { mutableStateOf("") }
    var selectedIds by remember { mutableStateOf(setOf<String>()) }

    val filtered = remember(query, allSongs) {
        val q = query.trim()
        if (q.isEmpty()) allSongs
        else allSongs.filter {
            it.title.contains(q, ignoreCase = true) ||
                it.primaryArtist.contains(q, ignoreCase = true) ||
                it.album.contains(q, ignoreCase = true)
        }
    }

    Column(modifier = modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                }
                Text(
                    text = "Select songs (${selectedIds.size})",
                    style = MaterialTheme.typography.titleLarge
                )
            }
            Button(
                enabled = selectedIds.isNotEmpty(),
                onClick = { onConfirm(selectedIds.toList()) },
                modifier = Modifier.padding(end = 8.dp)
            ) {
                Text("Add")
            }
        }

        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            placeholder = { Text("Filter songs") },
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp)
        )

        LazyColumn(modifier = Modifier.weight(1f)) {
            items(filtered, key = { it.id }) { song ->
                val isSelected = song.id in selectedIds
                SongRow(
                    song = song,
                    isPlaying = false,
                    selectionMode = true,
                    isSelected = isSelected,
                    onClick = {
                        selectedIds = if (isSelected) selectedIds - song.id else selectedIds + song.id
                    }
                )
            }
        }
    }
}
