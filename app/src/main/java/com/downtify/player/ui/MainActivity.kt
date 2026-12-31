package com.downtify.player.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.downtify.player.data.SettingsStore
import com.downtify.player.data.db.DowntifyDatabase
import com.downtify.player.data.db.SongEntity
import com.downtify.player.data.scan.LibraryScanner
import com.downtify.player.data.scan.ScanProgress
import com.downtify.player.data.scan.ScanResult
import com.downtify.player.data.scan.StorageHelper
import com.downtify.player.playback.PlaybackController
import com.downtify.player.playback.PlaybackUiState
import com.downtify.player.ui.components.CoverArt
import com.downtify.player.ui.components.formatTimeMs
import com.downtify.player.ui.player.FullPlayerScreen
import com.downtify.player.ui.player.MiniPlayer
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
    ) { /* MediaSessionService works even if denied, notification just won't show */ }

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
    val visibleCount by db.dao().observeVisibleSongCount().collectAsState(initial = 0)
    val songs by db.dao().observeVisibleSongs().collectAsState(initial = emptyList())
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

    Box(modifier = Modifier.fillMaxSize()) {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            snackbarHost = { SnackbarHost(snackbarHostState) },
            bottomBar = {
                if (hasPermission && folderPath != null && !showPicker) {
                    MiniPlayer(
                        state = playbackState,
                        onTogglePlayPause = { playbackController.togglePlayPause() },
                        onSkipNext = { playbackController.skipNext() },
                        onOpenFullPlayer = { showFullPlayer = true }
                    )
                }
            }
        ) { innerPadding ->
            val contentModifier = Modifier.padding(innerPadding)

            if (!hasPermission) {
                PermissionScreen(
                    onGrantClick = {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                            context.startActivity(StorageHelper.createAllFilesAccessIntent(context))
                        } else {
                            legacyPermissionLauncher.launch(Manifest.permission.READ_EXTERNAL_STORAGE)
                        }
                    },
                    modifier = contentModifier
                )
            } else if (folderPath == null || showPicker) {
                val volumes = remember(hasPermission) { StorageHelper.listStorageVolumes(context) }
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
                    modifier = contentModifier
                )
            } else {
                LibrarySongListScreen(
                    folderPath = folderPath!!,
                    visibleCount = visibleCount,
                    songs = songs,
                    playbackState = playbackState,
                    isScanning = isScanning,
                    scanProgress = scanProgress,
                    lastScanResult = lastScanResult,
                    onSongClick = { index ->
                        playbackController.playSongs(songs, index, folderPath!!)
                    },
                    onRescan = { startScan(folderPath!!) },
                    onChangeFolder = { showPicker = true },
                    modifier = contentModifier
                )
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

@Composable
private fun LibrarySongListScreen(
    folderPath: String,
    visibleCount: Int,
    songs: List<SongEntity>,
    playbackState: PlaybackUiState,
    isScanning: Boolean,
    scanProgress: ScanProgress?,
    lastScanResult: ScanResult?,
    onSongClick: (Int) -> Unit,
    onRescan: () -> Unit,
    onChangeFolder: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        Text(
            text = "Downtify",
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.primary
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = "$visibleCount songs • $folderPath",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )

        if (lastScanResult is ScanResult.StorageUnavailable) {
            Spacer(Modifier.height(8.dp))
            Text(
                text = "SD card not available",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.error
            )
        }

        if (isScanning && scanProgress != null) {
            Spacer(Modifier.height(10.dp))
            Text(
                text = if (scanProgress.totalFiles > 0) {
                    "${scanProgress.phase} (${scanProgress.scannedFiles}/${scanProgress.totalFiles})"
                } else {
                    scanProgress.phase
                },
                style = MaterialTheme.typography.bodySmall
            )
            Spacer(Modifier.height(4.dp))
            if (scanProgress.totalFiles > 0) {
                LinearProgressIndicator(
                    progress = { scanProgress.scannedFiles.toFloat() / scanProgress.totalFiles },
                    modifier = Modifier.fillMaxWidth()
                )
            } else {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }
        }

        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(enabled = !isScanning, onClick = onRescan) {
                Text(if (lastScanResult is ScanResult.StorageUnavailable) "Retry" else "Rescan")
            }
            OutlinedButton(enabled = !isScanning, onClick = onChangeFolder) {
                Text("Change folder")
            }
        }

        Spacer(Modifier.height(12.dp))
        if (songs.isEmpty()) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = if (isScanning) "Scanning library..." else "No songs found yet",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                itemsIndexed(songs, key = { _, song -> song.id }) { index, song ->
                    val isCurrent = song.id == playbackState.currentSongId
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSongClick(index) }
                            .padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CoverArt(
                            coverPath = song.coverPath,
                            contentDescription = song.title,
                            modifier = Modifier.size(48.dp),
                            cornerRadius = 6.dp
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = song.title,
                                style = MaterialTheme.typography.bodyLarge,
                                color = if (isCurrent) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onBackground
                                },
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${song.primaryArtist} • ${song.album}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (song.durationMs > 0L) {
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = formatTimeMs(song.durationMs),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}
