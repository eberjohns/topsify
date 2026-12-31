package com.downtify.player.ui.library

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SecondaryTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.downtify.player.data.db.AlbumSummary
import com.downtify.player.data.db.ArtistSummary
import com.downtify.player.data.db.PlaylistSource
import com.downtify.player.data.db.PlaylistSummary
import com.downtify.player.data.db.SongEntity
import com.downtify.player.ui.components.CoverArt
import com.downtify.player.ui.components.PlaylistCoverArt
import com.downtify.player.ui.components.SongRow

enum class LibraryTab(val label: String) {
    PLAYLISTS("Playlists"),
    SONGS("Songs"),
    ALBUMS("Albums"),
    ARTISTS("Artists")
}

enum class SongSortOrder(val label: String) {
    TITLE("Title"),
    ARTIST("Artist"),
    RECENTLY_ADDED("Recently added")
}

@Composable
fun LibraryScreen(
    likedCount: Int,
    playlists: List<PlaylistSummary>,
    playlistTrackCovers: Map<String, List<String>>,
    songs: List<SongEntity>,
    albums: List<AlbumSummary>,
    artists: List<ArtistSummary>,
    songSortOrder: SongSortOrder,
    onSongSortChange: (SongSortOrder) -> Unit,
    currentSongId: String?,
    onCreatePlaylist: () -> Unit,
    onLikedSongsClick: () -> Unit,
    onSongClick: (Int) -> Unit,
    onSongMoreClick: (SongEntity) -> Unit,
    onAddManyToPlaylist: (List<String>) -> Unit,
    onAlbumClick: (album: String, primaryArtist: String) -> Unit,
    onArtistClick: (String) -> Unit,
    onPlaylistClick: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedTab by rememberSaveable { mutableStateOf(LibraryTab.SONGS) }
    var multiSelectMode by rememberSaveable { mutableStateOf(false) }
    var selectedSongIds by rememberSaveable { mutableStateOf(listOf<String>()) }

    Column(modifier = modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "Your Library",
                style = MaterialTheme.typography.headlineMedium
            )
            Row {
                if (selectedTab == LibraryTab.SONGS) {
                    IconButton(onClick = {
                        multiSelectMode = !multiSelectMode
                        if (!multiSelectMode) selectedSongIds = emptyList()
                    }) {
                        Icon(
                            imageVector = if (multiSelectMode) Icons.Rounded.Close else Icons.Rounded.Checklist,
                            contentDescription = if (multiSelectMode) "Cancel selection" else "Select songs"
                        )
                    }
                }
                IconButton(onClick = onCreatePlaylist) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = "Create playlist"
                    )
                }
            }
        }

        SecondaryTabRow(selectedTabIndex = selectedTab.ordinal) {
            LibraryTab.entries.forEach { tab ->
                Tab(
                    selected = selectedTab == tab,
                    onClick = {
                        selectedTab = tab
                        if (tab != LibraryTab.SONGS) {
                            multiSelectMode = false
                            selectedSongIds = emptyList()
                        }
                    },
                    text = { Text(tab.label, maxLines = 1) }
                )
            }
        }

        when (selectedTab) {
            LibraryTab.PLAYLISTS -> {
                LazyColumn(modifier = Modifier.fillMaxSize()) {
                    item(key = "liked_songs") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(onClick = onLikedSongsClick)
                                .padding(horizontal = 16.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(56.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(MaterialTheme.colorScheme.primary),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Favorite,
                                    contentDescription = "Liked Songs",
                                    tint = MaterialTheme.colorScheme.onPrimary
                                )
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Liked Songs",
                                    style = MaterialTheme.typography.bodyLarge
                                )
                                Text(
                                    text = "$likedCount songs",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    items(playlists, key = { it.id }) { playlist ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onPlaylistClick(playlist.id) }
                                .padding(horizontal = 16.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            PlaylistCoverArt(
                                coverPath = playlist.coverPath,
                                trackCoverPaths = playlistTrackCovers[playlist.id].orEmpty(),
                                contentDescription = playlist.name,
                                modifier = Modifier.size(56.dp),
                                cornerRadius = 6.dp
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = playlist.name,
                                    style = MaterialTheme.typography.bodyLarge,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = buildString {
                                        append("${playlist.songCount} songs")
                                        if (playlist.source == PlaylistSource.M3U) {
                                            append(" • M3U (Read-only)")
                                        }
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            LibraryTab.SONGS -> {
                if (multiSelectMode) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${selectedSongIds.size} selected",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Button(
                            enabled = selectedSongIds.isNotEmpty(),
                            onClick = {
                                val ids = selectedSongIds
                                multiSelectMode = false
                                selectedSongIds = emptyList()
                                onAddManyToPlaylist(ids)
                            }
                        ) {
                            Text("Add to playlist")
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        SongSortOrder.entries.forEach { order ->
                            FilterChip(
                                selected = songSortOrder == order,
                                onClick = { onSongSortChange(order) },
                                label = { Text(order.label) }
                            )
                        }
                    }
                }

                if (songs.isEmpty()) {
                    EmptyState("No songs in library")
                } else {
                    val selectedSet = selectedSongIds.toSet()
                    LazyColumn(modifier = Modifier.fillMaxSize()) {
                        itemsIndexed(songs, key = { _, s -> s.id }) { idx, song ->
                            val isSelected = song.id in selectedSet
                            SongRow(
                                song = song,
                                isPlaying = song.id == currentSongId,
                                selectionMode = multiSelectMode,
                                isSelected = isSelected,
                                onClick = {
                                    if (multiSelectMode) {
                                        selectedSongIds = if (isSelected) {
                                            selectedSongIds - song.id
                                        } else {
                                            selectedSongIds + song.id
                                        }
                                    } else {
                                        onSongClick(idx)
                                    }
                                },
                                onLongClick = {
                                    if (!multiSelectMode) {
                                        onSongMoreClick(song)
                                    }
                                },
                                onMoreClick = { onSongMoreClick(song) }
                            )
                        }
                    }
                }
            }

            LibraryTab.ALBUMS -> {
                if (albums.isEmpty()) {
                    EmptyState("No albums found")
                } else {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(2),
                        contentPadding = PaddingValues(16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(albums, key = { "${it.primaryArtist}::${it.album}" }) { album ->
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onAlbumClick(album.album, album.primaryArtist) }
                            ) {
                                CoverArt(
                                    coverPath = album.coverPath,
                                    contentDescription = album.album,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .aspectRatio(1f),
                                    cornerRadius = 8.dp
                                )
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    text = album.album,
                                    style = MaterialTheme.typography.bodyMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = album.primaryArtist,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }

            LibraryTab.ARTISTS -> {
                if (artists.isEmpty()) {
                    EmptyState("No artists found")
                } else {
                    LazyColumn(modifier = Modifier.fillMaxSize()) {
                        items(artists, key = { it.name }) { artist ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onArtistClick(artist.name) }
                                    .padding(horizontal = 16.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                CoverArt(
                                    coverPath = artist.imagePath,
                                    contentDescription = artist.name,
                                    modifier = Modifier.size(56.dp),
                                    cornerRadius = 28.dp
                                )
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = artist.name,
                                        style = MaterialTheme.typography.bodyLarge,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = buildString {
                                            append("${artist.songCount} songs")
                                            if (artist.genre.isNotBlank()) append(" • ${artist.genre}")
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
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
    }
}

@Composable
private fun EmptyState(message: String) {
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
