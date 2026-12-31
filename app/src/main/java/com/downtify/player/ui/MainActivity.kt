package com.downtify.player.ui

import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.unit.dp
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
import com.downtify.player.ui.theme.DowntifyTheme
import kotlinx.coroutines.launch
import java.io.File

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val db = DowntifyDatabase.getInstance(applicationContext)
        val settings = SettingsStore(applicationContext)
        val scanner = LibraryScanner(db.dao())

        setContent {
            DowntifyTheme {
                Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
                    Milestone2Screen(
                        db = db,
                        settings = settings,
                        scanner = scanner,
                        modifier = Modifier.padding(innerPadding)
                    )
                }
            }
        }
    }
}

@Composable
private fun Milestone2Screen(
    db: DowntifyDatabase,
    settings: SettingsStore,
    scanner: LibraryScanner,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()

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

    val folderPath by settings.musicFolderPath.collectAsState(initial = null)
    val visibleCount by db.dao().observeVisibleSongCount().collectAsState(initial = 0)
    val songs by db.dao().observeVisibleSongs().collectAsState(initial = emptyList())

    var showPicker by remember { mutableStateOf(false) }
    var isScanning by remember { mutableStateOf(false) }
    var scanProgress by remember { mutableStateOf<ScanProgress?>(null) }
    var lastScanResult by remember { mutableStateOf<ScanResult?>(null) }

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
        PermissionScreen(
            onGrantClick = {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    context.startActivity(StorageHelper.createAllFilesAccessIntent(context))
                } else {
                    legacyPermissionLauncher.launch(Manifest.permission.READ_EXTERNAL_STORAGE)
                }
            },
            modifier = modifier
        )
        return
    }

    if (folderPath == null || showPicker) {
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
            modifier = modifier
        )
        return
    }

    LibraryStatusScreen(
        folderPath = folderPath!!,
        visibleCount = visibleCount,
        songs = songs,
        isScanning = isScanning,
        scanProgress = scanProgress,
        lastScanResult = lastScanResult,
        onRescan = { startScan(folderPath!!) },
        onChangeFolder = { showPicker = true },
        modifier = modifier
    )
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
private fun LibraryStatusScreen(
    folderPath: String,
    visibleCount: Int,
    songs: List<SongEntity>,
    isScanning: Boolean,
    scanProgress: ScanProgress?,
    lastScanResult: ScanResult?,
    onRescan: () -> Unit,
    onChangeFolder: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {
        Text(
            text = "Downtify Library",
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.primary
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = folderPath,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(12.dp))

        if (lastScanResult is ScanResult.StorageUnavailable) {
            Text(
                text = "SD card not available",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.error
            )
            Spacer(Modifier.height(8.dp))
        }

        Text(
            text = "Songs in library: $visibleCount",
            style = MaterialTheme.typography.titleLarge
        )

        if (lastScanResult is ScanResult.Success) {
            Text(
                text = "Audio files: ${lastScanResult.totalAudioFiles} • Duplicates hidden: ${lastScanResult.duplicatesHidden} • M3U playlists: ${lastScanResult.playlistsImported}",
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
                style = MaterialTheme.typography.bodyMedium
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

        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(enabled = !isScanning, onClick = onRescan) {
                Text(if (lastScanResult is ScanResult.StorageUnavailable) "Retry" else "Rescan")
            }
            OutlinedButton(enabled = !isScanning, onClick = onChangeFolder) {
                Text("Change folder")
            }
        }

        Spacer(Modifier.height(16.dp))
        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(songs, key = { it.id }) { song ->
                Column(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = song.title,
                        style = MaterialTheme.typography.bodyLarge
                    )
                    Text(
                        text = "${song.primaryArtist} • ${song.album}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}
