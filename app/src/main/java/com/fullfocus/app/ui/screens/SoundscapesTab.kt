package com.fullfocus.app.ui.screens

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.fullfocus.app.domain.FocusPolicyEngine
import com.fullfocus.app.model.AudioPlaybackState
import com.fullfocus.app.model.BrainwaveType
import com.fullfocus.app.model.SoundMixConfig
import com.fullfocus.app.model.SoundPreset
import com.fullfocus.app.ui.components.MinimalCard
import com.fullfocus.app.ui.components.MinimalChip
import com.fullfocus.app.ui.components.MinimalDivider
import com.fullfocus.app.ui.components.MinimalOutlinedButton
import com.fullfocus.app.ui.components.MinimalPrimaryButton
import com.fullfocus.app.ui.components.MinimalSectionHeader
import com.fullfocus.app.ui.theme.LocalFullFocusColors
import kotlin.math.PI
import kotlin.math.sin

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SoundscapesTab(
    audioState: AudioPlaybackState,
    presets: List<SoundPreset>,
    pomodoroChimeEnabled: Boolean,
    onSelectPreset: (SoundPreset) -> Unit,
    onUpdateMix: (SoundMixConfig) -> Unit,
    onSaveCustomPreset: (String) -> Unit,
    onDeleteCustomPreset: (String) -> Unit,
    onSelectDuration: (Int) -> Unit,
    onVolumeChange: (Float) -> Unit,
    onTogglePlay: () -> Unit,
    onTestZenChime: () -> Unit
) {
    val colors = LocalFullFocusColors.current
    val mix = audioState.mix
    var showSavePresetDialog by remember { mutableStateOf(false) }

    val infiniteTransition = rememberInfiniteTransition(label = "wave")
    val wavePhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "phase"
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Active Multi-Layer Player Card
        MinimalCard {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "MIXADOR DE ONDAS DE FOCO",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.textMuted
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = audioState.activePresetName,
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.textPrimary
                        )
                    }
                    Text(
                        text = mix.waveType.frequencyTag,
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.textSecondary
                    )
                }

                // Dual-layer animated monochrome wave visualizer
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp)
                ) {
                    val midY = size.height / 2f
                    val baseAmp = if (audioState.isPlaying) size.height * 0.34f else 2f
                    val freq = when (mix.waveType) {
                        BrainwaveType.GAMMA_40HZ -> 5.4f
                        BrainwaveType.BETA_16HZ, BrainwaveType.ISOCHRONIC_18HZ -> 3.6f
                        BrainwaveType.ALPHA_10HZ -> 2.3f
                        else -> 1.5f
                    }
                    val steps = 72
                    val primaryPath = Path()
                    val secondaryPath = Path()
                    for (i in 0..steps) {
                        val t = i.toFloat() / steps
                        val x = t * size.width
                        val env = sin(t * PI).toFloat()
                        val y1 = midY + sin(t * freq * 2f * PI.toFloat() + if (audioState.isPlaying) wavePhase else 0f) * baseAmp * env
                        val y2 = midY + sin(t * (freq * 0.6f) * 2f * PI.toFloat() - if (audioState.isPlaying) wavePhase * 0.7f else 0f) * (baseAmp * 0.55f) * env
                        if (i == 0) {
                            primaryPath.moveTo(x, y1)
                            secondaryPath.moveTo(x, y2)
                        } else {
                            primaryPath.lineTo(x, y1)
                            secondaryPath.lineTo(x, y2)
                        }
                    }
                    drawPath(
                        path = secondaryPath,
                        color = colors.textMuted.copy(alpha = 0.5f),
                        style = Stroke(width = 1.4f)
                    )
                    drawPath(
                        path = primaryPath,
                        color = if (audioState.isPlaying) colors.accent else colors.textMuted,
                        style = Stroke(width = 2.2f)
                    )
                }

                if (mix.waveType.requiresHeadphones && mix.waveLevel > 0.05f) {
                    Text(
                        text = "Use fones de ouvido para o efeito binaural estéreo (ou escolha Isocrônico para alto-falante).",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.textMuted
                    )
                }

                val durationStatus = when {
                    audioState.isPlaying && audioState.durationMinutes == 0 -> "Reproduzindo continuamente (∞)"
                    audioState.isPlaying -> "Restam ${FocusPolicyEngine.formatDurationMs(audioState.remainingSeconds * 1000L)}"
                    audioState.durationMinutes == 0 -> "Modo contínuo sem interrupções"
                    else -> "Duração: ${formatDurationOption(audioState.durationMinutes)}"
                }
                Text(
                    text = durationStatus,
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.textPrimary
                )

                MinimalPrimaryButton(
                    text = if (audioState.isPlaying) "Pausar Ondas" else "Iniciar Ondas de Foco",
                    onClick = onTogglePlay,
                    modifier = Modifier.fillMaxWidth()
                )

                Text(
                    text = "Duração contínua (síntese estéreo sem cortes)",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.textMuted
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(30, 60, 120, 240, 480, 0).forEach { mins ->
                        MinimalChip(
                            text = formatDurationOption(mins),
                            selected = audioState.durationMinutes == mins,
                            onClick = { onSelectDuration(mins) }
                        )
                    }
                }

                MixerSliderRow(
                    label = "Volume Geral",
                    value = audioState.masterVolume,
                    onValueChange = onVolumeChange
                )
            }
        }

        // Free 5-Layer Mixer Card
        MinimalCard {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    MinimalSectionHeader(title = "Mixagem Livre de Camadas", modifier = Modifier.weight(1f))
                    Text(
                        text = "+ salvar preset",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.textPrimary,
                        modifier = Modifier
                            .clickable { showSavePresetDialog = true }
                            .padding(horizontal = 4.dp, vertical = 2.dp)
                    )
                }

                Text(
                    text = "Frequência cerebral",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.textMuted
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    BrainwaveType.entries.forEach { wave ->
                        MinimalChip(
                            text = wave.label,
                            selected = mix.waveType == wave,
                            onClick = {
                                val nextLevel = if (wave == BrainwaveType.NONE) 0f else mix.waveLevel.coerceAtLeast(0.45f)
                                onUpdateMix(mix.copy(waveType = wave, waveLevel = nextLevel))
                            }
                        )
                    }
                }

                if (mix.waveType != BrainwaveType.NONE) {
                    MixerSliderRow(
                        label = "Intensidade da Onda (${mix.waveType.frequencyTag})",
                        value = mix.waveLevel,
                        onValueChange = { onUpdateMix(mix.copy(waveLevel = it)) }
                    )
                }

                MixerSliderRow(
                    label = "Chuva Minimalista",
                    value = mix.rainLevel,
                    onValueChange = { onUpdateMix(mix.copy(rainLevel = it)) }
                )

                MixerSliderRow(
                    label = "Ruído Marrom (Grave · TDAH)",
                    value = mix.brownNoiseLevel,
                    onValueChange = { onUpdateMix(mix.copy(brownNoiseLevel = it)) }
                )

                MixerSliderRow(
                    label = "Ruído Rosa (Natural)",
                    value = mix.pinkNoiseLevel,
                    onValueChange = { onUpdateMix(mix.copy(pinkNoiseLevel = it)) }
                )

                MixerSliderRow(
                    label = "Pad Harmônico (Drone)",
                    value = mix.droneLevel,
                    onValueChange = { onUpdateMix(mix.copy(droneLevel = it)) }
                )

                MinimalDivider()

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Sino Zen Pomodoro",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.textPrimary
                        )
                        Text(
                            text = if (pomodoroChimeEnabled) "Toca suavemente ao fim do foco" else "Desativado",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.textMuted
                        )
                    }
                    MinimalOutlinedButton(
                        text = "Ouvir sino",
                        onClick = onTestZenChime
                    )
                }
            }
        }

        // Saved & Curated Presets Catalog
        MinimalSectionHeader(
            title = "Presets Favoritos",
            trailing = "${presets.size} mixes"
        )

        presets.forEach { preset ->
            val selected = preset.id == audioState.activePresetId
            val shape = RoundedCornerShape(10.dp)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(shape)
                    .background(if (selected) colors.surfaceElevated else colors.surface)
                    .border(
                        width = if (selected) 1.dp else 0.5.dp,
                        color = if (selected) colors.accent else colors.border,
                        shape = shape
                    )
                    .clickable { onSelectPreset(preset) }
                    .padding(14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = preset.name,
                            style = MaterialTheme.typography.bodyLarge.copy(
                                fontWeight = if (selected) FontWeight.Medium else FontWeight.Normal
                            ),
                            color = colors.textPrimary
                        )
                        if (preset.isCustom) {
                            Text("meu", style = MaterialTheme.typography.labelSmall, color = colors.textMuted)
                        }
                        if (selected && audioState.isPlaying) {
                            Text("●", style = MaterialTheme.typography.labelSmall, color = colors.accent)
                        }
                    }
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = preset.subtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textSecondary
                    )
                }
                if (preset.isCustom) {
                    Text(
                        text = "excluir",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.textMuted,
                        modifier = Modifier
                            .clickable { onDeleteCustomPreset(preset.id) }
                            .padding(start = 10.dp, top = 4.dp, bottom = 4.dp)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))
    }

    if (showSavePresetDialog) {
        SavePresetDialog(
            onDismiss = { showSavePresetDialog = false },
            onSave = { name ->
                onSaveCustomPreset(name)
                showSavePresetDialog = false
            }
        )
    }
}

@Composable
private fun MixerSliderRow(
    label: String,
    value: Float,
    onValueChange: (Float) -> Unit
) {
    val colors = LocalFullFocusColors.current
    Column {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = colors.textSecondary)
            Text("${(value * 100).toInt()}%", style = MaterialTheme.typography.labelSmall, color = colors.textMuted)
        }
        Slider(
            value = value,
            onValueChange = onValueChange,
            colors = SliderDefaults.colors(
                thumbColor = colors.accent,
                activeTrackColor = colors.accent,
                inactiveTrackColor = colors.border
            )
        )
    }
}

@Composable
private fun SavePresetDialog(
    onDismiss: () -> Unit,
    onSave: (String) -> Unit
) {
    val colors = LocalFullFocusColors.current
    var name by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.surface,
        titleContentColor = colors.textPrimary,
        textContentColor = colors.textSecondary,
        title = { Text("Salvar Preset de Ondas", style = MaterialTheme.typography.titleMedium) },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { if (it.length <= 36) name = it },
                placeholder = { Text("Ex: Chuva + Marrom + Beta", color = colors.textMuted) },
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = colors.accent,
                    unfocusedBorderColor = colors.border,
                    focusedTextColor = colors.textPrimary,
                    unfocusedTextColor = colors.textPrimary,
                    cursorColor = colors.accent
                ),
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            TextButton(
                onClick = { if (name.isNotBlank()) onSave(name) },
                enabled = name.isNotBlank()
            ) {
                Text("Salvar", color = colors.textPrimary)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar", color = colors.textSecondary)
            }
        }
    )
}

private fun formatDurationOption(minutes: Int): String = when (minutes) {
    0 -> "∞ Contínuo"
    30 -> "30 min"
    60 -> "1 hora"
    else -> "${minutes / 60} horas"
}
