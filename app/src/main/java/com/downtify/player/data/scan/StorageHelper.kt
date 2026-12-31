package com.downtify.player.data.scan

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.storage.StorageManager
import android.provider.Settings
import androidx.core.content.ContextCompat
import java.io.File

data class StorageVolumeInfo(
    val label: String,
    val rootDir: File,
    val isRemovable: Boolean
)

object StorageHelper {

    fun hasStoragePermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            Environment.isExternalStorageManager()
        } else {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.READ_EXTERNAL_STORAGE
            ) == PackageManager.PERMISSION_GRANTED
        }
    }

    fun createAllFilesAccessIntent(context: Context): Intent {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            Intent(
                Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
                Uri.parse("package:${context.packageName}")
            )
        } else {
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = Uri.parse("package:${context.packageName}")
            }
        }
    }

    fun listStorageVolumes(context: Context): List<StorageVolumeInfo> {
        val result = mutableListOf<StorageVolumeInfo>()
        val storageManager = context.getSystemService(Context.STORAGE_SERVICE) as StorageManager

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            for (volume in storageManager.storageVolumes) {
                val dir = volume.directory ?: continue
                if (!dir.exists() || !dir.canRead()) continue
                val desc = volume.getDescription(context).orEmpty().ifBlank {
                    if (volume.isRemovable) "SD card" else "Internal storage"
                }
                val label = if (volume.isRemovable && !desc.contains("SD", ignoreCase = true)) {
                    "$desc (SD card)"
                } else {
                    desc
                }
                result.add(
                    StorageVolumeInfo(
                        label = label,
                        rootDir = dir,
                        isRemovable = volume.isRemovable
                    )
                )
            }
        } else {
            val dirs = ContextCompat.getExternalFilesDirs(context, null)
            dirs.forEachIndexed { index, appDir ->
                if (appDir == null) return@forEachIndexed
                val path = appDir.absolutePath
                val androidIdx = path.indexOf("/Android/")
                val root = if (androidIdx > 0) File(path.substring(0, androidIdx)) else appDir
                if (root.exists() && root.canRead()) {
                    val isRemovable = index > 0
                    result.add(
                        StorageVolumeInfo(
                            label = if (isRemovable) "SD card" else "Internal storage",
                            rootDir = root,
                            isRemovable = isRemovable
                        )
                    )
                }
            }
        }

        return result.distinctBy { it.rootDir.absolutePath }
    }

    fun findVolumeRootForPath(context: Context, path: String): File {
        val volumes = listStorageVolumes(context)
        val match = volumes
            .filter { path.startsWith(it.rootDir.absolutePath) }
            .maxByOrNull { it.rootDir.absolutePath.length }
        return match?.rootDir ?: File(path).parentFile ?: File(path)
    }
}
