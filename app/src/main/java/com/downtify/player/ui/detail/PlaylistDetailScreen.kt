package com.downtify.player.ui.detail

import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DragHandle
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.downtify.player.data.db.PlaylistEntity
import com.downtify.player.data.db.PlaylistSource
import com.downtify.player.data.db.SongEntity
import com.downtify.player.ui.components.PlaylistCoverArt
import com.downtify.player.ui.components.SongRow

@Composable
fun PlaylistDetailScreen(
    playlist: PlaylistEntity?,
    songs: List<SongEntity>,
    currentSongId: String?,
    onBack: () -> Unit,
    onPlayAll: () -> Unit,
    onShufflePlay: () -> Unit,
    onSongClick: (Int) -> Unit,
    onSongMoreClick: (index: Int, song: SongEntity) -> Unit,
    onRenameClick: () -> Unit,
    onDeleteClick: () -> Unit,
    onAddSongsClick: () -> Unit,
    onCopyM3uClick: () -> Unit,
    onReorderSongs: (List<String>) -> Unit,
    modifier: Modifier = Modifier
) {
    val isUserPlaylist = playlist?.source == PlaylistSource.USER
    var localSongs by remember { mutableStateOf(songs) }
    var draggingIndex by remember { mutableIntStateOf(-1) }
    var dragOffsetY by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(songs) {
        if (draggingIndex == -1) {
            localSongs = songs
        }
    }

    val trackCovers = remember(localSongs) {
        localSongs.mapNotNull { it.coverPath }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 16.dp)
    ) {
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back"
                        )
                    }
                    if (isUserPlaylist) {
                        Row {
                            IconButton(onClick = onAddSongsClick) {
                                Icon(Icons.Rounded.Add, contentDescription = "Add songs")
                            }
                            IconButton(onClick = onRenameClick) {
                                Icon(Icons.Rounded.Edit, contentDescription = "Rename playlist")
                            }
                            IconButton(onClick = onDeleteClick) {
                                Icon(Icons.Rounded.Delete, contentDescription = "Delete playlist")
                            }
                        }
                    }
                }

                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    PlaylistCoverArt(
                        coverPath = playlist?.coverPath,
                        trackCoverPaths = trackCovers,
                        contentDescription = playlist?.name,
                        modifier = Modifier.size(200.dp),
                        cornerRadius = 8.dp
                    )
                }
                Spacer(Modifier.height(16.dp))
                Text(
                    text = playlist?.name ?: "Playlist",
                    style = MaterialTheme.typography.headlineSmall,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = buildString {
                        append("${localSongs.size} songs")
                        if (playlist?.source == PlaylistSource.M3U) append(" • M3U (Read-only)")
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        enabled = localSongs.isNotEmpty(),
                        onClick = onPlayAll
                    ) {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                        Spacer(Modifier.width(4.dp))
                        Text("Play")
                    }
                    OutlinedButton(
                        enabled = localSongs.isNotEmpty(),
                        onClick = onShufflePlay
                    ) {
                        Icon(Icons.Rounded.Shuffle, contentDescription = null)
                        Spacer(Modifier.width(4.dp))
                        Text("Shuffle")
                    }
                    if (playlist?.source == PlaylistSource.M3U) {
                        IconButton(onClick = onCopyM3uClick) {
                            Icon(
                                imageVector = Icons.Rounded.ContentCopy,
                                contentDescription = "Make a copy"
                            )
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
            }
        }

        if (localSongs.isEmpty()) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (isUserPlaylist) "Empty playlist — tap + to add songs" else "No songs in this playlist",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            itemsIndexed(localSongs, key = { _, s -> s.id }) { index, song ->
                val isDragging = index == draggingIndex
                val currentIndexState by rememberUpdatedState(index)
                SongRow(
                    song = song,
                    isPlaying = song.id == currentSongId,
                    onClick = { onSongClick(index) },
                    onMoreClick = { onSongMoreClick(index, song) },
                    modifier = Modifier
                        .zIndex(if (isDragging) 1f else 0f)
                        .graphicsLayer {
                            translationY = if (isDragging) dragOffsetY else 0f
                            scaleX = if (isDragging) 1.02f else 1f
                            scaleY = if (isDragging) 1.02f else 1f
                        },
                    trailingExtra = if (isUserPlaylist) {
                        {
                            Icon(
                                imageVector = Icons.Rounded.DragHandle,
                                contentDescription = "Reorder",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier
                                    .padding(horizontal = 8.dp)
                                    .pointerInput(Unit) {
                                        val rowHeightPx = 64.dp.toPx()
                                        detectVerticalDragGestures(
                                            onDragStart = {
                                                draggingIndex = currentIndexState
                                                dragOffsetY = 0f
                                            },
                                            onVerticalDrag = { change, dragAmount ->
                                                change.consume()
                                                if (draggingIndex == -1) return@detectVerticalDragGestures
                                                dragOffsetY += dragAmount
                                                val target = (draggingIndex + (dragOffsetY / rowHeightPx).toInt())
                                                    .coerceIn(0, localSongs.lastIndex)
                                                if (target != draggingIndex) {
                                                    val mutable = localSongs.toMutableList()
                                                    val moved = mutable.removeAt(draggingIndex)
                                                    mutable.add(target, moved)
                                                    localSongs = mutable
                                                    dragOffsetY -= (target - draggingIndex) * rowHeightPx
                                                    draggingIndex = target
                                                }
                                            },
                                            onDragEnd = {
                                                draggingIndex = -1
                                                dragOffsetY = 0f
                                                onReorderSongs(localSongs.map { it.id })
                                            },
                                            onDragCancel = {
                                                draggingIndex = -1
                                                dragOffsetY = 0f
                                                localSongs = songs
                                            }
                                        )
                                    }
                            )
                        }
                    } else null
                )
            }
        }
    }
}
