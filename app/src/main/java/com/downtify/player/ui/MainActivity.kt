package com.downtify.player.ui

import android.Manifest
import android.content.Intent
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
import com.downtify.player.data.BackupManager
import com.downtify.player.data.LibraryRepository
import com.downtify.player.data.RecentSearchItem
import com.downtify.player.data.RecentSearchType
import com.downtify.player.data.SettingsStore
import com.downtify.player.data.db.DowntifyDatabase
import com.downtify.player.data.db.SongEntity
import com.downtify.player.data.scan.LibraryScanner
import com.downtify.player.data.scan.ScanProgress
import com.downtify.player.data.scan.ScanResult
import com.downtify.player.data.scan.StorageHelper
import com.downtify.player.playback.PlaybackController
import com.downtify.player.ui.components.AddToPlaylistDialog
import com.downtify.player.ui.components.ConfirmDeleteDialog
import com.downtify.player.ui.components.PlaylistNameDialog
import com.downtify.player.ui.components.SongActionsSheet
import com.downtify.player.ui.detail.ArtistDetailScreen
import com.downtify.player.ui.detail.CollectionDetailScreen
import com.downtify.player.ui.detail.MultiSelectSongsScreen
import com.downtify.player.ui.detail.PlaylistDetailScreen
import com.downtify.player.ui.home.HomeScreen
import com.downtify.player.ui.library.LibraryScreen
import com.downtify.player.ui.library.SongSortOrder
import com.downtify.player.ui.player.EqualizerDialog
import com.downtify.player.ui.player.FullPlayerScreen
import com.downtify.player.ui.player.MiniPlayer
import com.downtify.player.ui.player.QueueSheet
import com.downtify.player.ui.player.SleepTimerDialog
import com.downtify.player.ui.player.SpeedPickerDialog
import com.downtify.player.ui.search.SearchScreen
import com.downtify.player.ui.settings.SettingsScreen
import com.downtify.player.ui.stats.StatsScreen
import com.downtify.player.ui.theme.AccentPreset
import com.downtify.player.ui.theme.DowntifyTheme
import kotlinx.coroutines.launch
import java.io.File

class MainActivity : ComponentActivity() {
    private lateinit var playbackController: PlaybackController
    private var rescanRequestId by androidx.compose.runtime.mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (intent?.action == ACTION_RESCAN) {
            rescanRequestId++
        }
        val db = DowntifyDatabase.getInstance(applicationContext)
        val settings = SettingsStore(applicationContext)
        val scanner = LibraryScanner(db.dao())
        val repository = LibraryRepository(db.dao())
        playbackController = PlaybackController(applicationContext, db.dao(), settings)

        setContent {
            val accentName by settings.accentPreset.collectAsState(initial = null)
            val accentPreset = remember(accentName) { AccentPreset.fromName(accentName) }
            DowntifyTheme(accentPreset = accentPreset) {
                DowntifyRoot(
                    db = db,
                    settings = settings,
                    scanner = scanner,
                    repository = repository,
                    playbackController = playbackController,
                    accentPreset = accentPreset,
                    rescanRequestId = rescanRequestId
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (intent.action == ACTION_RESCAN) {
            rescanRequestId++
        }
    }

    override fun onDestroy() {
        playbackController.release()
        super.onDestroy()
    }

    companion object {
        const val ACTION_RESCAN = "com.downtify.player.ACTION_RESCAN"
    }
}

private object Routes {
    const val HOME = "home"
    const val SEARCH = "search"
    const val LIBRARY = "library"
    const val SETTINGS = "settings"
    const val STATS = "stats"
    const val LIKED = "liked"
    const val ALBUM = "album/{album}/{artist}"
    const val ARTIST = "artist/{name}"
    const val PLAYLIST = "playlist/{id}"
    const val PICK_SONGS = "pick_songs/{playlistId}"

    fun album(album: String, artist: String) = "album/${Uri.encode(album)}/${Uri.encode(artist)}"
    fun artist(name: String) = "artist/${Uri.encode(name)}"
    fun playlist(id: String) = "playlist/${Uri.encode(id)}"
    fun pickSongs(playlistId: String) = "pick_songs/${Uri.encode(playlistId)}"
}

@Composable
private fun DowntifyRoot(
    db: DowntifyDatabase,
    settings: SettingsStore,
    scanner: LibraryScanner,
    repository: LibraryRepository,
    playbackController: PlaybackController,
    accentPreset: AccentPreset,
    rescanRequestId: Int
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

    LaunchedEffect(rescanRequestId, hasPermission, folderPath) {
        val path = folderPath
        if (rescanRequestId > 0 && hasPermission && path != null) {
            startScan(path)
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
    val backupManager = remember(dao) { BackupManager(dao) }
    val backupFile = remember(rootPath) {
        val volRoot = StorageHelper.findVolumeRootForPath(context, rootPath)
        backupManager.resolveBackupFile(volRoot)
    }
    fun autoExportBackup() {
        scope.launch { backupManager.exportTo(backupFile) }
    }
    LaunchedEffect(rootPath) {
        playbackController.restoreIfNeeded(rootPath)
    }
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route

    val playlists by dao.observePlaylists().collectAsState(initial = emptyList())
    val rawTrackCovers by dao.observeAllPlaylistTrackCovers().collectAsState(initial = emptyList())
    val playlistTrackCovers = remember(rawTrackCovers) {
        rawTrackCovers.groupBy({ it.playlistId }, { it.coverPath })
    }
    val albums by dao.observeAlbums().collectAsState(initial = emptyList())
    val artists by dao.observeArtists().collectAsState(initial = emptyList())
    val artistsByName = remember(artists) { artists.associateBy { it.name } }
    val likedSongIdList by dao.observeLikedSongIds().collectAsState(initial = emptyList())
    val likedSongIds = remember(likedSongIdList) { likedSongIdList.toSet() }
    val likedCount by dao.observeLikedSongCount().collectAsState(initial = 0)
    val likedSongs by dao.observeLikedSongs().collectAsState(initial = emptyList())
    val recentlyPlayed by dao.observeRecentlyPlayedSongs(15).collectAsState(initial = emptyList())
    val recentSearches by settings.recentSearches.collectAsState(initial = emptyList())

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

    // Global action sheet / playlist dialogs state
    var actionSong by remember { mutableStateOf<SongEntity?>(null) }
    var actionPlaylistContext by remember { mutableStateOf<Pair<String, Int>?>(null) }
    var pendingPlaylistSongIds by remember { mutableStateOf<List<String>?>(null) }
    var showCreatePlaylistDialog by remember { mutableStateOf(false) }
    var createWithSongIds by remember { mutableStateOf<List<String>>(emptyList()) }
    var renamePlaylistTarget by remember { mutableStateOf<Pair<String, String>?>(null) }
    var deletePlaylistTarget by remember { mutableStateOf<Pair<String, String>?>(null) }
    var showQueueSheet by remember { mutableStateOf(false) }
    var showSleepTimerDialog by remember { mutableStateOf(false) }
    var showSpeedDialog by remember { mutableStateOf(false) }
    var showEqualizerDialog by remember { mutableStateOf(false) }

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
                        likedCount = likedCount,
                        recentlyPlayed = recentlyPlayed,
                        playlists = playlists,
                        playlistTrackCovers = playlistTrackCovers,
                        albums = albums,
                        storageUnavailable = lastScanResult is ScanResult.StorageUnavailable,
                        onOpenStats = { navController.navigate(Routes.STATS) },
                        onOpenSettings = { navController.navigate(Routes.SETTINGS) },
                        onOpenLikedSongs = { navController.navigate(Routes.LIKED) },
                        onPlayRecentSong = { list, idx ->
                            playbackController.playSongs(list, idx, rootPath)
                        },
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
                        recentSearches = recentSearches,
                        onRecentClick = { recent ->
                            when (recent.type) {
                                RecentSearchType.SONG -> {
                                    val found = songs.find { it.id == recent.id }
                                    if (found != null) {
                                        playbackController.playSongs(listOf(found), 0, rootPath)
                                    }
                                }
                                RecentSearchType.ARTIST -> {
                                    navController.navigate(Routes.artist(recent.id))
                                }
                                RecentSearchType.ALBUM -> {
                                    val albumName = recent.id.substringBefore('\u0000')
                                    navController.navigate(Routes.album(albumName, recent.extra))
                                }
                            }
                        },
                        onRemoveRecent = { item ->
                            scope.launch { settings.removeRecentSearch(item) }
                        },
                        onClearRecents = {
                            scope.launch { settings.clearRecentSearches() }
                        },
                        matchedSongs = searchedSongs,
                        matchedArtists = matchedArtists,
                        matchedAlbums = matchedAlbums,
                        currentSongId = playbackState.currentSongId,
                        onSongClick = { list, idx ->
                            val song = list[idx]
                            scope.launch {
                                settings.addRecentSearch(
                                    RecentSearchItem(
                                        type = RecentSearchType.SONG,
                                        id = song.id,
                                        title = song.title,
                                        subtitle = "Song • ${song.primaryArtist}",
                                        coverPath = song.coverPath
                                    )
                                )
                            }
                            playbackController.playSongs(list, idx, rootPath)
                        },
                        onSongMoreClick = { song ->
                            actionPlaylistContext = null
                            actionSong = song
                        },
                        onArtistClick = { artist ->
                            scope.launch {
                                settings.addRecentSearch(
                                    RecentSearchItem(
                                        type = RecentSearchType.ARTIST,
                                        id = artist.name,
                                        title = artist.name,
                                        subtitle = "Artist",
                                        coverPath = artist.imagePath
                                    )
                                )
                            }
                            navController.navigate(Routes.artist(artist.name))
                        },
                        onAlbumClick = { album ->
                            scope.launch {
                                settings.addRecentSearch(
                                    RecentSearchItem(
                                        type = RecentSearchType.ALBUM,
                                        id = "${album.album}\u0000${album.primaryArtist}",
                                        title = album.album,
                                        subtitle = "Album • ${album.primaryArtist}",
                                        coverPath = album.coverPath,
                                        extra = album.primaryArtist
                                    )
                                )
                            }
                            navController.navigate(Routes.album(album.album, album.primaryArtist))
                        }
                    )
                }

                composable(Routes.LIBRARY) {
                    LibraryScreen(
                        likedCount = likedCount,
                        playlists = playlists,
                        playlistTrackCovers = playlistTrackCovers,
                        songs = songs,
                        albums = albums,
                        artists = artists,
                        songSortOrder = songSortOrder,
                        onSongSortChange = { songSortOrder = it },
                        currentSongId = playbackState.currentSongId,
                        onCreatePlaylist = {
                            createWithSongIds = emptyList()
                            showCreatePlaylistDialog = true
                        },
                        onLikedSongsClick = { navController.navigate(Routes.LIKED) },
                        onSongClick = { idx ->
                            playbackController.playSongs(songs, idx, rootPath)
                        },
                        onSongMoreClick = { song ->
                            actionPlaylistContext = null
                            actionSong = song
                        },
                        onAddManyToPlaylist = { ids ->
                            pendingPlaylistSongIds = ids
                        },
                        onAlbumClick = { album, artist ->
                            navController.navigate(Routes.album(album, artist))
                        },
                        onArtistClick = { name -> navController.navigate(Routes.artist(name)) },
                        onPlaylistClick = { id -> navController.navigate(Routes.playlist(id)) }
                    )
                }

                composable(Routes.LIKED) {
                    CollectionDetailScreen(
                        title = "Liked Songs",
                        subtitle = "${likedSongs.size} songs • Newest first",
                        coverPath = likedSongs.firstOrNull { it.coverPath != null }?.coverPath,
                        songs = likedSongs,
                        currentSongId = playbackState.currentSongId,
                        onBack = { navController.popBackStack() },
                        onPlayAll = { playbackController.playSongs(likedSongs, 0, rootPath) },
                        onShufflePlay = {
                            playbackController.playSongs(likedSongs, 0, rootPath, shuffled = true)
                        },
                        onSongClick = { idx ->
                            playbackController.playSongs(likedSongs, idx, rootPath)
                        },
                        onSongMoreClick = { song ->
                            actionPlaylistContext = null
                            actionSong = song
                        }
                    )
                }

                composable(Routes.STATS) {
                    val totalPlays by dao.observeTotalPlaysCount().collectAsState(initial = 0)
                    val totalPlayedMs by dao.observeTotalPlayedMs().collectAsState(initial = 0L)
                    val topSongs by dao.observeTopPlayedSongs(10).collectAsState(initial = emptyList())
                    val topArtists by dao.observeTopPlayedArtists(10).collectAsState(initial = emptyList())

                    StatsScreen(
                        totalPlays = totalPlays,
                        totalPlayedMs = totalPlayedMs,
                        topSongs = topSongs,
                        topArtists = topArtists,
                        onExportCsv = {
                            scope.launch {
                                val csvFile = File(backupFile.parentFile, "listening_history.csv")
                                val count = backupManager.exportListeningHistoryCsv(csvFile)
                                snackbarHostState.showSnackbar("Exported $count plays to ${csvFile.name}")
                            }
                        },
                        onBack = { navController.popBackStack() }
                    )
                }

                composable(Routes.SETTINGS) {
                    SettingsScreen(
                        folderPath = rootPath,
                        backupPath = backupFile.absolutePath,
                        songCount = visibleCount,
                        currentAccent = accentPreset,
                        onSelectAccent = { preset ->
                            scope.launch { settings.setAccentPreset(preset.name) }
                        },
                        isScanning = isScanning,
                        scanProgress = scanProgress,
                        lastScanResult = lastScanResult,
                        onRescan = { startScan(rootPath) },
                        onChangeFolder = { showPicker = true },
                        onExportBackup = {
                            scope.launch {
                                val ok = backupManager.exportTo(backupFile)
                                snackbarHostState.showSnackbar(
                                    if (ok) "Backup exported" else "Export failed"
                                )
                            }
                        },
                        onImportBackup = {
                            scope.launch {
                                val imported = backupManager.importFrom(backupFile)
                                snackbarHostState.showSnackbar(
                                    if (imported != null) {
                                        "Restored ${imported.likes.size} likes and ${imported.playlists.size} playlists"
                                    } else {
                                        "Backup file not found or invalid"
                                    }
                                )
                            }
                        },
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
                            playbackController.playSongs(albumSongs, 0, rootPath, shuffled = true)
                        },
                        onSongClick = { idx ->
                            playbackController.playSongs(albumSongs, idx, rootPath)
                        },
                        onSongMoreClick = { song ->
                            actionPlaylistContext = null
                            actionSong = song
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

                    PlaylistDetailScreen(
                        playlist = playlist,
                        songs = playlistSongs,
                        currentSongId = playbackState.currentSongId,
                        onBack = { navController.popBackStack() },
                        onPlayAll = { playbackController.playSongs(playlistSongs, 0, rootPath) },
                        onShufflePlay = {
                            playbackController.playSongs(playlistSongs, 0, rootPath, shuffled = true)
                        },
                        onSongClick = { idx ->
                            playbackController.playSongs(playlistSongs, idx, rootPath)
                        },
                        onSongMoreClick = { idx, song ->
                            actionPlaylistContext = if (playlist?.source == com.downtify.player.data.db.PlaylistSource.USER) {
                                id to idx
                            } else null
                            actionSong = song
                        },
                        onRenameClick = {
                            playlist?.let { renamePlaylistTarget = it.id to it.name }
                        },
                        onDeleteClick = {
                            playlist?.let { deletePlaylistTarget = it.id to it.name }
                        },
                        onAddSongsClick = {
                            navController.navigate(Routes.pickSongs(id))
                        },
                        onCopyM3uClick = {
                            val pl = playlist ?: return@PlaylistDetailScreen
                            scope.launch {
                                val newId = repository.copyM3uPlaylistToUser(pl.id, pl.name)
                                autoExportBackup()
                                snackbarHostState.showSnackbar("Copied to \"${pl.name} (Copy)\"")
                                navController.navigate(Routes.playlist(newId))
                            }
                        },
                        onReorderSongs = { newOrder ->
                            scope.launch {
                                repository.reorderPlaylistSongs(id, newOrder)
                                autoExportBackup()
                            }
                        }
                    )
                }

                composable(
                    route = Routes.PICK_SONGS,
                    arguments = listOf(navArgument("playlistId") { type = NavType.StringType })
                ) { entry ->
                    val playlistId = Uri.decode(entry.arguments?.getString("playlistId").orEmpty())
                    MultiSelectSongsScreen(
                        allSongs = songs,
                        onConfirm = { pickedIds ->
                            scope.launch {
                                repository.addSongsToPlaylist(playlistId, pickedIds)
                                autoExportBackup()
                                navController.popBackStack()
                            }
                        },
                        onBack = { navController.popBackStack() }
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
                            playbackController.playSongs(artistSongs, 0, rootPath, shuffled = true)
                        },
                        onSongClick = { idx ->
                            playbackController.playSongs(artistSongs, idx, rootPath)
                        },
                        onSongMoreClick = { song ->
                            actionPlaylistContext = null
                            actionSong = song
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
            val currentId = playbackState.currentSongId!!
            FullPlayerScreen(
                state = playbackState,
                isLiked = currentId in likedSongIds,
                onToggleLike = {
                    scope.launch {
                        repository.toggleLike(currentId, currentId in likedSongIds)
                        autoExportBackup()
                    }
                },
                onAddToPlaylist = {
                    pendingPlaylistSongIds = listOf(currentId)
                },
                onTogglePlayPause = { playbackController.togglePlayPause() },
                onSeekTo = { playbackController.seekTo(it) },
                onSkipNext = { playbackController.skipNext() },
                onSkipPrevious = { playbackController.skipPrevious() },
                onToggleShuffle = { playbackController.toggleShuffle() },
                onCycleRepeat = { playbackController.cycleRepeatMode() },
                onOpenQueue = { showQueueSheet = true },
                onOpenSleepTimer = { showSleepTimerDialog = true },
                onOpenSpeedPicker = { showSpeedDialog = true },
                onOpenEqualizer = { showEqualizerDialog = true },
                onClose = { showFullPlayer = false }
            )
        }

        if (showQueueSheet) {
            QueueSheet(
                queue = playbackState.queue,
                currentIndex = playbackState.currentIndex,
                onPlayIndex = { playbackController.playQueueIndex(it) },
                onRemoveIndex = { playbackController.removeFromQueue(it) },
                onMoveItem = { from, to -> playbackController.moveQueueItem(from, to) },
                onDismiss = { showQueueSheet = false }
            )
        }

        if (showSleepTimerDialog) {
            SleepTimerDialog(
                remainingMs = playbackState.sleepTimerRemainingMs,
                onSelectMinutes = { playbackController.setSleepTimerMinutes(it) },
                onDismiss = { showSleepTimerDialog = false }
            )
        }

        if (showSpeedDialog) {
            SpeedPickerDialog(
                currentSpeed = playbackState.playbackSpeed,
                onSelectSpeed = { playbackController.setPlaybackSpeed(it) },
                onDismiss = { showSpeedDialog = false }
            )
        }

        if (showEqualizerDialog) {
            EqualizerDialog(
                audioSessionId = playbackState.audioSessionId,
                onDismiss = { showEqualizerDialog = false }
            )
        }

        actionSong?.let { song ->
            val playlistCtx = actionPlaylistContext
            SongActionsSheet(
                song = song,
                isLiked = song.id in likedSongIds,
                canRemoveFromPlaylist = playlistCtx != null,
                onDismiss = { actionSong = null },
                onToggleLike = {
                    scope.launch {
                        repository.toggleLike(song.id, song.id in likedSongIds)
                        autoExportBackup()
                    }
                },
                onAddToPlaylist = {
                    pendingPlaylistSongIds = listOf(song.id)
                },
                onPlayNext = {
                    playbackController.playNext(song, rootPath)
                    scope.launch {
                        snackbarHostState.showSnackbar("Playing \"${song.title}\" next")
                    }
                },
                onAddToQueue = {
                    playbackController.addToQueue(song, rootPath)
                    scope.launch {
                        snackbarHostState.showSnackbar("Added \"${song.title}\" to queue")
                    }
                },
                onGoToAlbum = {
                    navController.navigate(Routes.album(song.album, song.primaryArtist))
                },
                onGoToArtist = {
                    navController.navigate(Routes.artist(song.primaryArtist))
                },
                onRemoveFromPlaylist = if (playlistCtx != null) {
                    {
                        scope.launch {
                            repository.removeSongFromPlaylist(playlistCtx.first, playlistCtx.second)
                            autoExportBackup()
                        }
                    }
                } else null
            )
        }

        pendingPlaylistSongIds?.let { ids ->
            AddToPlaylistDialog(
                playlists = playlists,
                songCount = ids.size,
                onDismiss = { pendingPlaylistSongIds = null },
                onSelectPlaylist = { playlistId ->
                    scope.launch {
                        repository.addSongsToPlaylist(playlistId, ids)
                        autoExportBackup()
                        snackbarHostState.showSnackbar("Added ${ids.size} song(s) to playlist")
                    }
                },
                onCreateNew = {
                    createWithSongIds = ids
                    showCreatePlaylistDialog = true
                }
            )
        }

        if (showCreatePlaylistDialog) {
            PlaylistNameDialog(
                title = "New playlist",
                confirmLabel = "Create",
                onDismiss = { showCreatePlaylistDialog = false },
                onConfirm = { name ->
                    val initialIds = createWithSongIds
                    createWithSongIds = emptyList()
                    scope.launch {
                        repository.createUserPlaylist(name, initialIds)
                        autoExportBackup()
                        snackbarHostState.showSnackbar("Created \"$name\"")
                    }
                }
            )
        }

        renamePlaylistTarget?.let { (id, currentName) ->
            PlaylistNameDialog(
                title = "Rename playlist",
                initialName = currentName,
                confirmLabel = "Save",
                onDismiss = { renamePlaylistTarget = null },
                onConfirm = { newName ->
                    scope.launch {
                        repository.renameUserPlaylist(id, newName)
                        autoExportBackup()
                    }
                }
            )
        }

        deletePlaylistTarget?.let { (id, name) ->
            ConfirmDeleteDialog(
                playlistName = name,
                onDismiss = { deletePlaylistTarget = null },
                onConfirm = {
                    scope.launch {
                        repository.deleteUserPlaylist(id)
                        autoExportBackup()
                        navController.popBackStack()
                    }
                }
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
