package com.downtify.player.ui.player

import android.media.audiofx.Equalizer
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@Composable
fun SpeedPickerDialog(
    currentSpeed: Float,
    onSelectSpeed: (Float) -> Unit,
    onDismiss: () -> Unit
) {
    val speeds = listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 2.0f)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Playback speed") },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                speeds.forEach { speed ->
                    val isSelected = kotlin.math.abs(speed - currentSpeed) < 0.01f
                    ListItem(
                        headlineContent = {
                            Text(
                                text = "${speed}x",
                                color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                            )
                        },
                        modifier = Modifier.clickable {
                            onSelectSpeed(speed)
                            onDismiss()
                        }
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}

@Composable
fun EqualizerDialog(
    audioSessionId: Int,
    onDismiss: () -> Unit
) {
    val eq = remember(audioSessionId) {
        if (audioSessionId == 0) null
        else runCatching { Equalizer(0, audioSessionId) }.getOrNull()
    }

    DisposableEffect(eq) {
        onDispose {
            runCatching { eq?.release() }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Equalizer") },
        text = {
            if (eq == null) {
                Text(
                    text = "Start playing a song to adjust the equalizer.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                var enabled by remember(eq) { mutableStateOf(eq.enabled) }
                val numBands = remember(eq) { eq.numberOfBands.toInt() }
                val minLevel = remember(eq) { eq.bandLevelRange[0].toFloat() }
                val maxLevel = remember(eq) { eq.bandLevelRange[1].toFloat() }
                val presets = remember(eq) {
                    (0 until eq.numberOfPresets.toInt()).map { eq.getPresetName(it.toShort()) }
                }
                var currentPreset by remember(eq) { mutableIntStateOf(eq.currentPreset.toInt()) }
                var bandVersion by remember { mutableIntStateOf(0) }

                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Enable", style = MaterialTheme.typography.bodyLarge)
                        Switch(
                            checked = enabled,
                            onCheckedChange = {
                                enabled = it
                                runCatching { eq.enabled = it }
                            }
                        )
                    }

                    if (presets.isNotEmpty()) {
                        Spacer(Modifier.height(8.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            itemsIndexed(presets) { idx, name ->
                                FilterChip(
                                    selected = currentPreset == idx,
                                    onClick = {
                                        currentPreset = idx
                                        runCatching {
                                            eq.enabled = true
                                            enabled = true
                                            eq.usePreset(idx.toShort())
                                            bandVersion++
                                        }
                                    },
                                    label = { Text(name) }
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(8.dp))
                    for (band in 0 until numBands) {
                        val freqHz = eq.getCenterFreq(band.toShort()) / 1000
                        val level = remember(band, bandVersion) {
                            eq.getBandLevel(band.toShort()).toFloat()
                        }
                        var sliderVal by remember(band, bandVersion) { mutableStateOf(level) }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (freqHz >= 1000) "${freqHz / 1000}kHz" else "${freqHz}Hz",
                                style = MaterialTheme.typography.labelSmall,
                                modifier = Modifier.weight(0.25f)
                            )
                            Slider(
                                value = sliderVal,
                                onValueChange = { v ->
                                    sliderVal = v
                                    runCatching {
                                        eq.enabled = true
                                        enabled = true
                                        eq.setBandLevel(band.toShort(), v.toInt().toShort())
                                    }
                                },
                                valueRange = minLevel..maxLevel,
                                modifier = Modifier.weight(0.75f)
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Done") }
        }
    )
}
