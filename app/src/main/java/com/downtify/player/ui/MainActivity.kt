package com.downtify.player.ui

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.downtify.player.data.SettingsStore
import com.downtify.player.data.db.DowntifyDatabase
import com.downtify.player.data.scan.LibraryScanner
import com.downtify.player.data.scan.ScanProgress
import com.downtify.player.data.scan.ScanResult
import com.downtify.player.data.scan.StorageHelper
import com.downtify.player.playback.PlaybackController
import com.downtify.player.ui.detail.ArtistDetailScreen
import com.downtify.player.ui.detail.CollectionDetailScreen
import com.downtify.player.ui.home.HomeScreen
import com.downtify.player.ui.library.LibraryScreen
import com.downtify.player.ui.library.SongSortOrder
import com.downtify.player.ui.player.FullPlayerScreen
import com.downtify.player.ui.player.MiniPlayer
import com.downtify.player.ui.search.SearchScreen
import com.downtify.player.ui.settings.SettingsScreen
import com.downtify.player.ui.theme.DowntifyTheme
import kotlinx.coroutines.launch
import java.io.File

class MainActivity : ComponentActivity() {
    private lateinit var playbackController: PlaybackController

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val db = DowntifyDatabase.getInstance(applicationContext)
        val settings = SettingsStore(applicationContext)
        val scanner = LibraryScanner(db.dao())
        playbackController = PlaybackController(applicationContext)

        setContent {
            DowntifyTheme {
                DowntifyRoot(
                    db = db,
                    settings = settings,
                    scanner = scanner,
                    playbackController = playbackController
                )
            }
        }
    }

    override fun onDestroy() {
        playbackController.release()
        super.onDestroy()
    }
}

private object Routes {
    const val HOME = "home"
    const val SEARCH = "search"
    const val LIBRARY = "library"
    const val SETTINGS = "settings"
    const val ALBUM = "album/{album}/{artist}"
    const val ARTIST = "artist/{name}"
    const val PLAYLIST = "playlist/{id}"

    fun album(album: String, artist: String) = "album/${Uri.encode(album)}/${Uri.encode(artist)}"
    fun artist(name: String) = "artist/${Uri.encode(name)}"
    fun playlist(id: String) = "playlist/${Uri.encode(id)}"
}

@Composable
private fun DowntifyRoot(
    db: DowntifyDatabase,
    settings: SettingsStore,
    scanner: LibraryScanner,
    playbackController: PlaybackController
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val dao = remember { db.dao() }

    var hasPermission by remember { mutableStateOf(StorageHelper.hasStoragePermission(context)) }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                hasPermission = StorageHelper.hasStoragePermission(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val legacyPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasPermission = granted || StorageHelper.hasStoragePermission(context)
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { }

    LaunchedEffect(hasPermission) {
        if (hasPermission && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    val folderPath by settings.musicFolderPath.collectAsState(initial = null)
    val visibleCount by dao.observeVisibleSongCount().collectAsState(initial = 0)
    val playbackState by playbackController.uiState.collectAsState()

    var showPicker by remember { mutableStateOf(false) }
    var showFullPlayer by remember { mutableStateOf(false) }
    var isScanning by remember { mutableStateOf(false) }
    var scanProgress by remember { mutableStateOf<ScanProgress?>(null) }
    var lastScanResult by remember { mutableStateOf<ScanResult?>(null) }

    LaunchedEffect(playbackState.errorMessage) {
        val msg = playbackState.errorMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        playbackController.clearError()
    }

    fun startScan(path: String) {
        if (isScanning) return
        scope.launch {
            isScanning = true
            scanProgress = ScanProgress(0, 0, "Starting scan...")
            val result = scanner.scan(File(path)) { progress ->
                scanProgress = progress
            }
            lastScanResult = result
            if (result is ScanResult.Success) {
                settings.setLastScanAt(System.currentTimeMillis())
            }
            isScanning = false
        }
    }

    LaunchedEffect(hasPermission, folderPath) {
        val path = folderPath
        if (hasPermission && path != null && !File(path).exists()) {
            lastScanResult = ScanResult.StorageUnavailable
        }
    }

    if (!hasPermission) {
        Scaffold(snackbarHost = { SnackbarHost(snackbarHostState) }) { padding ->
            PermissionScreen(
                onGrantClick = {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                        context.startActivity(StorageHelper.createAllFilesAccessIntent(context))
                    } else {
                        legacyPermissionLauncher.launch(Manifest.permission.READ_EXTERNAL_STORAGE)
                    }
                },
                modifier = Modifier.padding(padding)
            )
        }
        return
    }

    if (folderPath == null || showPicker) {
        val volumes = remember(hasPermission) { StorageHelper.listStorageVolumes(context) }
        Scaffold(snackbarHost = { SnackbarHost(snackbarHostState) }) { padding ->
            FolderPickerScreen(
                volumes = volumes,
                onSelectFolder = { dir ->
                    showPicker = false
                    scope.launch {
                        settings.setMusicFolderPath(dir.absolutePath)
                        startScan(dir.absolutePath)
                    }
                },
                onCancel = if (folderPath != null) ({ showPicker = false }) else null,
                modifier = Modifier.padding(padding)
            )
        }
        return
    }

    val rootPath = folderPath!!
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route

    val playlists by dao.observePlaylists().collectAsState(initial = emptyList())
    val albums by dao.observeAlbums().collectAsState(initial = emptyList())
    val artists by dao.observeArtists().collectAsState(initial = emptyList())
    val artistsByName = remember(artists) { artists.associateBy { it.name } }

    var songSortOrder by rememberSaveable { mutableStateOf(SongSortOrder.TITLE) }
    val songsFlow = remember(songSortOrder) {
        when (songSortOrder) {
            SongSortOrder.TITLE -> dao.observeVisibleSongs()
            SongSortOrder.ARTIST -> dao.observeVisibleSongsByArtist()
            SongSortOrder.RECENTLY_ADDED -> dao.observeVisibleSongsByAdded()
        }
    }
    val songs by songsFlow.collectAsState(initial = emptyList())

    var searchQuery by rememberSaveable { mutableStateOf("") }
    val searchedSongs by remember(searchQuery) {
        dao.searchSongs(searchQuery.trim())
    }.collectAsState(initial = emptyList())
    val matchedArtists = remember(searchQuery, artists) {
        val q = searchQuery.trim()
        if (q.isEmpty()) emptyList() else artists.filter { it.name.contains(q, ignoreCase = true) }
    }
    val matchedAlbums = remember(searchQuery, albums) {
        val q = searchQuery.trim()
        if (q.isEmpty()) emptyList() else albums.filter {
            it.album.contains(q, ignoreCase = true) || it.primaryArtist.contains(q, ignoreCase = true)
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            snackbarHost = { SnackbarHost(snackbarHostState) },
            bottomBar = {
                Column {
                    MiniPlayer(
                        state = playbackState,
                        onTogglePlayPause = { playbackController.togglePlayPause() },
                        onSkipNext = { playbackController.skipNext() },
                        onOpenFullPlayer = { showFullPlayer = true }
                    )
                    NavigationBar {
                        val topDestinations = listOf(
                            Triple(Routes.HOME, "Home", Icons.Rounded.Home),
                            Triple(Routes.SEARCH, "Search", Icons.Rounded.Search),
                            Triple(Routes.LIBRARY, "Library", Icons.Rounded.LibraryMusic)
                        )
                        topDestinations.forEach { (route, label, icon) ->
                            val selected = currentRoute == route
                            NavigationBarItem(
                                selected = selected,
                                onClick = {
                                    navController.navigate(route) {
                                        popUpTo(navController.graph.findStartDestination().id) {
                                            saveState = true
                                        }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                icon = { Icon(icon, contentDescription = label) },
                                label = { Text(label) }
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            NavHost(
                navController = navController,
                startDestination = Routes.HOME,
                modifier = Modifier.padding(innerPadding)
            ) {
                composable(Routes.HOME) {
                    HomeScreen(
                        playlists = playlists,
                        albums = albums,
                        storageUnavailable = lastScanResult is ScanResult.StorageUnavailable,
                        onOpenSettings = { navController.navigate(Routes.SETTINGS) },
                        onOpenPlaylist = { id -> navController.navigate(Routes.playlist(id)) },
                        onOpenAlbum = { album, artist ->
                            navController.navigate(Routes.album(album, artist))
                        }
                    )
                }

                composable(Routes.SEARCH) {
                    SearchScreen(
                        query = searchQuery,
                        onQueryChange = { searchQuery = it },
                        matchedSongs = searchedSongs,
                        matchedArtists = matchedArtists,
                        matchedAlbums = matchedAlbums,
                        currentSongId = playbackState.currentSongId,
                        onSongClick = { list, idx ->
                            playbackController.playSongs(list, idx, rootPath)
                        },
                        onArtistClick = { name -> navController.navigate(Routes.artist(name)) },
                        onAlbumClick = { album, artist ->
                            navController.navigate(Routes.album(album, artist))
                        }
                    )
                }

                composable(Routes.LIBRARY) {
                    LibraryScreen(
                        playlists = playlists,
                        songs = songs,
                        albums = albums,
                        artists = artists,
                        songSortOrder = songSortOrder,
                        onSongSortChange = { songSortOrder = it },
                        currentSongId = playbackState.currentSongId,
                        onSongClick = { idx ->
                            playbackController.playSongs(songs, idx, rootPath)
                        },
                        onAlbumClick = { album, artist ->
                            navController.navigate(Routes.album(album, artist))
                        },
                        onArtistClick = { name -> navController.navigate(Routes.artist(name)) },
                        onPlaylistClick = { id -> navController.navigate(Routes.playlist(id)) }
                    )
                }

                composable(Routes.SETTINGS) {
                    SettingsScreen(
                        folderPath = rootPath,
                        songCount = visibleCount,
                        isScanning = isScanning,
                        scanProgress = scanProgress,
                        lastScanResult = lastScanResult,
                        onRescan = { startScan(rootPath) },
                        onChangeFolder = { showPicker = true },
                        onBack = { navController.popBackStack() }
                    )
                }

                composable(
                    route = Routes.ALBUM,
                    arguments = listOf(
                        navArgument("album") { type = NavType.StringType },
                        navArgument("artist") { type = NavType.StringType }
                    )
                ) { entry ->
                    val album = Uri.decode(entry.arguments?.getString("album").orEmpty())
                    val artist = Uri.decode(entry.arguments?.getString("artist").orEmpty())
                    val albumSongs by remember(album, artist) {
                        dao.observeAlbumSongs(album, artist)
                    }.collectAsState(initial = emptyList())
                    val coverPath = albumSongs.firstOrNull { it.coverPath != null }?.coverPath

                    CollectionDetailScreen(
                        title = album,
                        subtitle = "$artist • ${albumSongs.size} songs",
                        coverPath = coverPath,
                        songs = albumSongs,
                        currentSongId = playbackState.currentSongId,
                        onBack = { navController.popBackStack() },
                        onPlayAll = { playbackController.playSongs(albumSongs, 0, rootPath) },
                        onShufflePlay = {
                            playbackController.playSongs(albumSongs.shuffled(), 0, rootPath)
                        },
                        onSongClick = { idx ->
                            playbackController.playSongs(albumSongs, idx, rootPath)
                        }
                    )
                }

                composable(
                    route = Routes.PLAYLIST,
                    arguments = listOf(navArgument("id") { type = NavType.StringType })
                ) { entry ->
                    val id = Uri.decode(entry.arguments?.getString("id").orEmpty())
                    val playlist by remember(id) { dao.observePlaylist(id) }.collectAsState(initial = null)
                    val playlistSongs by remember(id) {
                        dao.observePlaylistSongs(id)
                    }.collectAsState(initial = emptyList())

                    CollectionDetailScreen(
                        title = playlist?.name ?: "Playlist",
                        subtitle = "${playlistSongs.size} songs",
                        coverPath = playlist?.coverPath ?: playlistSongs.firstOrNull { it.coverPath != null }?.coverPath,
                        songs = playlistSongs,
                        currentSongId = playbackState.currentSongId,
                        onBack = { navController.popBackStack() },
                        onPlayAll = { playbackController.playSongs(playlistSongs, 0, rootPath) },
                        onShufflePlay = {
                            playbackController.playSongs(playlistSongs.shuffled(), 0, rootPath)
                        },
                        onSongClick = { idx ->
                            playbackController.playSongs(playlistSongs, idx, rootPath)
                        }
                    )
                }

                composable(
                    route = Routes.ARTIST,
                    arguments = listOf(navArgument("name") { type = NavType.StringType })
                ) { entry ->
                    val name = Uri.decode(entry.arguments?.getString("name").orEmpty())
                    val artistEntity by remember(name) { dao.observeArtist(name) }.collectAsState(initial = null)
                    val artistSongs by remember(name) { dao.observeArtistSongs(name) }.collectAsState(initial = emptyList())

                    ArtistDetailScreen(
                        artistName = name,
                        artist = artistEntity,
                        songs = artistSongs,
                        allArtistsByName = artistsByName,
                        currentSongId = playbackState.currentSongId,
                        onBack = { navController.popBackStack() },
                        onPlayAll = { playbackController.playSongs(artistSongs, 0, rootPath) },
                        onShufflePlay = {
                            playbackController.playSongs(artistSongs.shuffled(), 0, rootPath)
                        },
                        onSongClick = { idx ->
                            playbackController.playSongs(artistSongs, idx, rootPath)
                        },
                        onRelatedArtistClick = { relName ->
                            navController.navigate(Routes.artist(relName))
                        }
                    )
                }
            }
        }

        if (showFullPlayer && playbackState.currentSongId != null) {
            BackHandler { showFullPlayer = false }
            FullPlayerScreen(
                state = playbackState,
                onTogglePlayPause = { playbackController.togglePlayPause() },
                onSeekTo = { playbackController.seekTo(it) },
                onSkipNext = { playbackController.skipNext() },
                onSkipPrevious = { playbackController.skipPrevious() },
                onClose = { showFullPlayer = false }
            )
        }
    }
}

@Composable
private fun PermissionScreen(
    onGrantClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = "All files access needed",
            style = MaterialTheme.typography.headlineSmall
        )
        Spacer(Modifier.height(12.dp))
        Text(
            text = "Downtify needs access to read .mp3, .lrc, .m3u, and .metadata files from your SD card.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(20.dp))
        Button(onClick = onGrantClick) {
            Text("Allow access")
        }
    }
}
