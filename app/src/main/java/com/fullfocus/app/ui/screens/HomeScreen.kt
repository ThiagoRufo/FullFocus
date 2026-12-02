package com.fullfocus.app.ui.screens

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fullfocus.app.domain.FocusPolicyEngine
import com.fullfocus.app.model.AudioPlaybackState
import com.fullfocus.app.model.DailyIntention
import com.fullfocus.app.model.FocusPhase
import com.fullfocus.app.model.InstalledApp
import com.fullfocus.app.model.PersistedState
import com.fullfocus.app.ui.components.MinimalDivider
import com.fullfocus.app.ui.components.MinimalSectionHeader
import com.fullfocus.app.ui.theme.LocalFullFocusColors
import com.fullfocus.app.util.PermissionsHealth
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun HomeScreen(
    state: PersistedState,
    installedApps: List<InstalledApp>,
    audioState: AudioPlaybackState,
    todayUsageByPackageMs: Map<String, Long>,
    nowMs: Long,
    batteryPercent: Int,
    permissionsHealth: PermissionsHealth,
    onOpenApp: (String) -> Unit,
    onToggleIntentionDone: (String) -> Unit,
    onSaveIntention: (String?, String) -> Unit,
    onDeleteIntention: (String) -> Unit,
    onNavigateToFocusHub: (Int) -> Unit,
    onNavigateToAppDrawer: () -> Unit,
    onOpenSettings: () -> Unit,
    onToggleAudio: () -> Unit
) {
    val colors = LocalFullFocusColors.current
    val localePtBr = remember { Locale("pt", "BR") }
    val zonedNow = remember(nowMs / 1000L) {
        Instant.ofEpochMilli(nowMs).atZone(ZoneId.systemDefault())
    }
    val timeText = remember(zonedNow.hour, zonedNow.minute) {
        zonedNow.format(DateTimeFormatter.ofPattern("HH:mm", localePtBr))
    }
    val dateText = remember(zonedNow.dayOfYear) {
        zonedNow.format(DateTimeFormatter.ofPattern("EEE, d MMM", localePtBr))
            .replaceFirstChar { it.uppercase() }
    }

    val todayKey = FocusPolicyEngine.todayDateKey(nowMs)
    val todayIntentions = remember(state.dailyIntentions, todayKey) {
        state.dailyIntentions.filter { it.dateKey == todayKey || it.dateKey.isBlank() }.take(3)
    }

    val appMap = remember(installedApps) { installedApps.associateBy { it.packageName } }
    val favoriteApps = remember(state.favoritePackages, appMap) {
        state.favoritePackages.mapNotNull { appMap[it] }
    }

    val activeSchedule = remember(state.schedules, nowMs / 30_000L) {
        FocusPolicyEngine.findActiveSchedule(state.schedules, nowMs)
    }
    val isManualActive = state.focusSession.isRunningAnyPhase && state.focusSession.endTimeMs > nowMs
    val isBlockingNow = FocusPolicyEngine.isFocusCurrentlyBlocking(state, nowMs)
    val activeProfile = FocusPolicyEngine.activeFocusProfile(state, nowMs)

    var editingIntention by remember { mutableStateOf<DailyIntention?>(null) }
    var showAddIntentionDialog by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .pointerInput(Unit) {
                var totalDrag = 0f
                detectVerticalDragGestures(
                    onDragEnd = {
                        if (totalDrag < -110f) {
                            onNavigateToAppDrawer()
                        }
                        totalDrag = 0f
                    },
                    onVerticalDrag = { _, dragAmount ->
                        totalDrag += dragAmount
                    }
                )
            }
            .padding(horizontal = 24.dp, vertical = 16.dp)
    ) {
        // Top Minimal Status Strip
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "$dateText  ·  $batteryPercent%",
                style = MaterialTheme.typography.labelMedium,
                color = colors.textSecondary
            )

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (state.filteredNotifications.isNotEmpty()) {
                    Text(
                        text = "${state.filteredNotifications.size} retidas",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.textSecondary,
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .border(0.5.dp, colors.border, RoundedCornerShape(6.dp))
                            .clickable { onNavigateToFocusHub(2) }
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }

                if (!permissionsHealth.allCoreGranted) {
                    Text(
                        text = "Configurar",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.textPrimary,
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .border(0.75.dp, colors.textSecondary, RoundedCornerShape(6.dp))
                            .clickable(onClick = onOpenSettings)
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(22.dp))

        // Large Minimalist Clock
        Text(
            text = timeText,
            style = MaterialTheme.typography.displayLarge,
            color = colors.textPrimary
        )

        Spacer(modifier = Modifier.height(14.dp))

        // Focus Profile Status Indicator + Active Audio Pill
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val focusBannerText = when {
                isManualActive -> {
                    val rem = FocusPolicyEngine.formatDurationMs(state.focusSession.endTimeMs - nowMs)
                    val profileName = activeProfile?.name?.uppercase() ?: "FOCO"
                    val prefix = when (state.focusSession.phase) {
                        FocusPhase.POMODORO_WORK -> "POMODORO · $profileName"
                        FocusPhase.POMODORO_BREAK -> "PAUSA"
                        else -> profileName
                    }
                    val strictTag = if (state.focusSession.strictMode && state.focusSession.isActive) " · ESTRITO" else ""
                    "● $prefix · $rem$strictTag"
                }
                activeSchedule != null -> {
                    val rem = FocusPolicyEngine.formatDurationMs(
                        FocusPolicyEngine.remainingScheduleMs(activeSchedule, nowMs)
                    )
                    "● ${activeSchedule.name.uppercase()} · $rem"
                }
                else -> {
                    val selectedProfile = FocusPolicyEngine.resolveProfile(state, state.selectedProfileId)
                    "○ Iniciar Foco (${selectedProfile?.name ?: "Trabalho"})"
                }
            }

            Box(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (isBlockingNow) colors.accent else colors.surface)
                    .border(0.75.dp, if (isBlockingNow) colors.accent else colors.border, RoundedCornerShape(8.dp))
                    .clickable { onNavigateToFocusHub(0) }
                    .padding(horizontal = 12.dp, vertical = 8.dp)
            ) {
                Text(
                    text = focusBannerText,
                    style = MaterialTheme.typography.labelMedium,
                    color = if (isBlockingNow) colors.onAccent else colors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (audioState.isPlaying) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(colors.surface)
                        .border(0.75.dp, colors.border, RoundedCornerShape(8.dp))
                        .combinedClickable(
                            onClick = { onNavigateToFocusHub(1) },
                            onLongClick = onToggleAudio
                        )
                        .padding(horizontal = 10.dp, vertical = 8.dp)
                ) {
                    Text(
                        text = "≈ ${audioState.mix.waveType.frequencyTag}",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.textPrimary,
                        maxLines = 1
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(24.dp))

        // Main Scrollable Middle: Top 3 Intentions + Pinned Text-Only Favorites
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                MinimalSectionHeader(
                    title = "Top 3 Intenções de Hoje",
                    modifier = Modifier.weight(1f)
                )
                if (todayIntentions.size < 3) {
                    Text(
                        text = "+ adicionar",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.textSecondary,
                        modifier = Modifier
                            .clickable { showAddIntentionDialog = true }
                            .padding(horizontal = 6.dp, vertical = 4.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            if (todayIntentions.isEmpty()) {
                Text(
                    text = "Defina até 3 prioridades para manter o foco hoje.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textMuted,
                    modifier = Modifier
                        .clickable { showAddIntentionDialog = true }
                        .padding(vertical = 6.dp)
                )
            } else {
                todayIntentions.forEach { intention ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .combinedClickable(
                                onClick = { onToggleIntentionDone(intention.id) },
                                onLongClick = { editingIntention = intention }
                            )
                            .padding(vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(14.dp)
                                .clip(CircleShape)
                                .background(if (intention.isDone) colors.accent else colors.background)
                                .border(1.dp, if (intention.isDone) colors.accent else colors.textSecondary, CircleShape)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = intention.text,
                            style = MaterialTheme.typography.bodyLarge.copy(
                                textDecoration = if (intention.isDone) TextDecoration.LineThrough else TextDecoration.None
                            ),
                            color = if (intention.isDone) colors.textMuted else colors.textPrimary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(22.dp))
            MinimalDivider()
            Spacer(modifier = Modifier.height(22.dp))

            MinimalSectionHeader(
                title = "Favoritos",
                trailing = if (favoriteApps.isEmpty()) "segure um app na lista →" else null
            )

            Spacer(modifier = Modifier.height(10.dp))

            if (favoriteApps.isEmpty()) {
                Text(
                    text = "Deslize para a esquerda ou para cima para escolher seus apps essenciais.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textMuted,
                    modifier = Modifier
                        .clickable(onClick = onNavigateToAppDrawer)
                        .padding(vertical = 8.dp)
                )
            } else {
                favoriteApps.forEach { app ->
                    val isBlockedByFocus = FocusPolicyEngine.isPackageCurrentlyBlockedByFocus(app.packageName, state, nowMs)
                    val budgetMin = state.dailyBudgetsMinutes[app.packageName] ?: 0
                    val usedMin = ((todayUsageByPackageMs[app.packageName] ?: 0L) / 60_000L).toInt()
                    val budgetExhausted = budgetMin > 0 && usedMin >= budgetMin
                    val grantExpiry = state.temporaryGrants[app.packageName]
                    val remainingGrantMin = if (grantExpiry != null && grantExpiry > nowMs) {
                        ((grantExpiry - nowMs) / 60_000L).toInt().coerceAtLeast(1)
                    } else null

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onOpenApp(app.packageName) }
                            .padding(vertical = 11.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = app.label,
                            style = MaterialTheme.typography.headlineMedium.copy(
                                fontSize = 22.sp,
                                fontWeight = FontWeight.Light
                            ),
                            color = if (isBlockedByFocus || budgetExhausted) colors.textMuted else colors.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )

                        when {
                            isBlockedByFocus -> {
                                Text("bloqueado", style = MaterialTheme.typography.labelSmall, color = colors.textMuted)
                            }
                            budgetExhausted -> {
                                Text("limite atingido", style = MaterialTheme.typography.labelSmall, color = colors.textMuted)
                            }
                            remainingGrantMin != null -> {
                                Text("${remainingGrantMin}m", style = MaterialTheme.typography.labelSmall, color = colors.textSecondary)
                            }
                            budgetMin > 0 -> {
                                Text("${usedMin}/${budgetMin}m", style = MaterialTheme.typography.labelSmall, color = colors.textMuted)
                            }
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))
        MinimalDivider()
        Spacer(modifier = Modifier.height(12.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "← Foco & Ondas",
                style = MaterialTheme.typography.labelMedium,
                color = colors.textSecondary,
                modifier = Modifier
                    .clickable { onNavigateToFocusHub(0) }
                    .padding(vertical = 6.dp)
            )
            Text(
                text = "Ajustes",
                style = MaterialTheme.typography.labelMedium,
                color = colors.textMuted,
                modifier = Modifier
                    .clickable(onClick = onOpenSettings)
                    .padding(horizontal = 10.dp, vertical = 6.dp)
            )
            Text(
                text = "Apps →",
                style = MaterialTheme.typography.labelMedium,
                color = colors.textSecondary,
                modifier = Modifier
                    .clickable(onClick = onNavigateToAppDrawer)
                    .padding(vertical = 6.dp)
            )
        }
    }

    if (showAddIntentionDialog || editingIntention != null) {
        IntentionDialog(
            existing = editingIntention,
            onDismiss = {
                showAddIntentionDialog = false
                editingIntention = null
            },
            onSave = { text ->
                onSaveIntention(editingIntention?.id, text)
                showAddIntentionDialog = false
                editingIntention = null
            },
            onDelete = editingIntention?.let { item ->
                {
                    onDeleteIntention(item.id)
                    editingIntention = null
                }
            }
        )
    }
}

@Composable
private fun IntentionDialog(
    existing: DailyIntention?,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit,
    onDelete: (() -> Unit)?
) {
    val colors = LocalFullFocusColors.current
    var text by remember(existing) { mutableStateOf(existing?.text.orEmpty()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.surface,
        titleContentColor = colors.textPrimary,
        textContentColor = colors.textSecondary,
        title = {
            Text(
                text = if (existing == null) "Nova Intenção" else "Editar Intenção",
                style = MaterialTheme.typography.titleMedium
            )
        },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { if (it.length <= 80) text = it },
                placeholder = { Text("Ex: Concluir relatório sem olhar redes", color = colors.textMuted) },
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
                onClick = { if (text.isNotBlank()) onSave(text) },
                enabled = text.isNotBlank()
            ) {
                Text("Salvar", color = colors.textPrimary)
            }
        },
        dismissButton = {
            Row {
                if (onDelete != null) {
                    TextButton(onClick = onDelete) {
                        Text("Excluir", color = colors.textMuted)
                    }
                }
                TextButton(onClick = onDismiss) {
                    Text("Cancelar", color = colors.textSecondary)
                }
            }
        }
    )
}
