package com.downtify.player.ui.detail

import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.downtify.player.data.db.ArtistEntity
import com.downtify.player.data.db.ArtistSummary
import com.downtify.player.data.db.SongEntity
import com.downtify.player.ui.components.CoverArt
import com.downtify.player.ui.components.SongRow
import kotlinx.serialization.json.Json

@Composable
fun ArtistDetailScreen(
    artistName: String,
    artist: ArtistEntity?,
    songs: List<SongEntity>,
    allArtistsByName: Map<String, ArtistSummary>,
    currentSongId: String?,
    onBack: () -> Unit,
    onPlayAll: () -> Unit,
    onShufflePlay: () -> Unit,
    onSongClick: (Int) -> Unit,
    onSongMoreClick: (SongEntity) -> Unit,
    onRelatedArtistClick: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val relatedInLibrary = remember(artist?.relatedArtistsJson, allArtistsByName) {
        val raw = artist?.relatedArtistsJson ?: "[]"
        val parsed = runCatching { Json.decodeFromString<List<String>>(raw) }.getOrDefault(emptyList())
        parsed.mapNotNull { allArtistsByName[it] }
    }

    val coverPath = artist?.imagePath ?: songs.firstOrNull { it.coverPath != null }?.coverPath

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
                IconButton(onClick = onBack) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back"
                    )
                }
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    CoverArt(
                        coverPath = coverPath,
                        contentDescription = artistName,
                        modifier = Modifier.size(180.dp),
                        cornerRadius = 90.dp
                    )
                }
                Spacer(Modifier.height(16.dp))
                Text(
                    text = artistName,
                    style = MaterialTheme.typography.headlineSmall
                )
                val subtitle = buildString {
                    append("${songs.size} songs")
                    if (!artist?.genre.isNullOrBlank()) {
                        append(" • ${artist?.genre}")
                    }
                }
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                if (!artist?.bio.isNullOrBlank()) {
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = artist?.bio.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 4,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Button(enabled = songs.isNotEmpty(), onClick = onPlayAll) {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("Play")
                    }
                    OutlinedButton(enabled = songs.isNotEmpty(), onClick = onShufflePlay) {
                        Icon(Icons.Rounded.Shuffle, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("Shuffle")
                    }
                }
                Spacer(Modifier.height(8.dp))
            }
        }

        if (songs.isEmpty()) {
            item {
                Text(
                    text = "No songs for this artist",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(16.dp)
                )
            }
        } else {
            itemsIndexed(songs, key = { _, s -> s.id }) { index, song ->
                SongRow(
                    song = song,
                    isPlaying = song.id == currentSongId,
                    onClick = { onSongClick(index) },
                    onLongClick = { onSongMoreClick(song) },
                    onMoreClick = { onSongMoreClick(song) }
                )
            }
        }

        if (relatedInLibrary.isNotEmpty()) {
            item {
                Spacer(Modifier.height(16.dp))
                Text(
                    text = "Related artists in library",
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                )
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(relatedInLibrary, key = { it.name }) { rel ->
                        Column(
                            modifier = Modifier
                                .width(100.dp)
                                .clickable { onRelatedArtistClick(rel.name) },
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            CoverArt(
                                coverPath = rel.imagePath,
                                contentDescription = rel.name,
                                modifier = Modifier.size(96.dp),
                                cornerRadius = 48.dp
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = rel.name,
                                style = MaterialTheme.typography.bodySmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}
