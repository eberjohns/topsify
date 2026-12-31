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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SpeedPickerDialog(
    currentSpeed: Float,
    onSelectSpeed: (Float) -> Unit,
    onDismiss: () -> Unit
) {
    val speeds = listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 2.0f)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF1E1E1E),
        contentColor = Color.White
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 24.dp)
        ) {
            Text(
                text = "Playback speed",
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp)
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
            speeds.forEach { speed ->
                val isSelected = kotlin.math.abs(speed - currentSpeed) < 0.01f
                ListItem(
                    headlineContent = {
                        Text(
                            text = "${speed}x",
                            color = if (isSelected) MaterialTheme.colorScheme.primary else Color.White
                        )
                    },
                    trailingContent = if (isSelected) {
                        {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    } else null,
                    colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                    modifier = Modifier.clickable {
                        onSelectSpeed(speed)
                        onDismiss()
                    }
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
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

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF1E1E1E),
        contentColor = Color.White
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp)
        ) {
            Text(
                text = "Equalizer",
                style = MaterialTheme.typography.titleLarge
            )
            Spacer(Modifier.height(12.dp))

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

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Enable equalizer", style = MaterialTheme.typography.bodyLarge)
                    Switch(
                        checked = enabled,
                        onCheckedChange = {
                            enabled = it
                            runCatching { eq.enabled = it }
                        }
                    )
                }

                if (presets.isNotEmpty()) {
                    Spacer(Modifier.height(10.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        itemsIndexed(presets) { idx, name ->
                            val selected = currentPreset == idx
                            FilterChip(
                                selected = selected,
                                onClick = {
                                    currentPreset = idx
                                    runCatching {
                                        eq.enabled = true
                                        enabled = true
                                        eq.usePreset(idx.toShort())
                                        bandVersion++
                                    }
                                },
                                label = { Text(name) },
                                shape = RoundedCornerShape(20.dp),
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primary,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                                    containerColor = MaterialTheme.colorScheme.surfaceVariant,
                                    labelColor = Color.White
                                ),
                                border = null
                            )
                        }
                    }
                }

                Spacer(Modifier.height(12.dp))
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
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(0.22f)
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
                            modifier = Modifier.weight(0.78f)
                        )
                    }
                }
            }
        }
    }
}
