package com.fullfocus.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.fullfocus.app.data.DailyUsageSummary
import com.fullfocus.app.domain.FocusPolicyEngine
import com.fullfocus.app.model.AudioPlaybackState
import com.fullfocus.app.model.FocusPhase
import com.fullfocus.app.model.FocusProfile
import com.fullfocus.app.model.FocusProfileMode
import com.fullfocus.app.model.FocusSchedule
import com.fullfocus.app.model.InstalledApp
import com.fullfocus.app.model.NotificationFilterMode
import com.fullfocus.app.model.PersistedState
import com.fullfocus.app.model.SoundMixConfig
import com.fullfocus.app.model.SoundPreset
import com.fullfocus.app.ui.components.MinimalCard
import com.fullfocus.app.ui.components.MinimalChip
import com.fullfocus.app.ui.components.MinimalDivider
import com.fullfocus.app.ui.components.MinimalOutlinedButton
import com.fullfocus.app.ui.components.MinimalPrimaryButton
import com.fullfocus.app.ui.components.MinimalSectionHeader
import com.fullfocus.app.ui.components.MinimalToggleRow
import com.fullfocus.app.ui.theme.LocalFullFocusColors
import com.fullfocus.app.util.PermissionsHealth
import java.util.UUID

@Composable
fun FocusHubScreen(
    selectedTab: Int,
    onSelectTab: (Int) -> Unit,
    state: PersistedState,
    installedApps: List<InstalledApp>,
    audioState: AudioPlaybackState,
    usageSummary: DailyUsageSummary,
    permissionsHealth: PermissionsHealth,
    nowMs: Long,
    onSelectProfile: (String) -> Unit,
    onSaveProfile: (FocusProfile) -> Unit,
    onDeleteProfile: (String) -> Unit,
    onStartFocus: (Boolean, String, Int, Int, Boolean, Boolean, Boolean, Boolean) -> Unit,
    onStopFocus: (Boolean) -> Unit,
    onSetPomodoroChimeEnabled: (Boolean) -> Unit,
    onTestZenChime: () -> Unit,
    onToggleSchedule: (String) -> Unit,
    onSaveSchedule: (FocusSchedule) -> Unit,
    onDeleteSchedule: (String) -> Unit,
    onSelectSoundPreset: (SoundPreset) -> Unit,
    onUpdateSoundMix: (SoundMixConfig) -> Unit,
    onSaveCustomPreset: (String) -> Unit,
    onDeleteCustomPreset: (String) -> Unit,
    onSelectSoundDuration: (Int) -> Unit,
    onUpdateSoundVolume: (Float) -> Unit,
    onToggleAudio: () -> Unit,
    onSetNotificationFilterMode: (NotificationFilterMode) -> Unit,
    onOpenApp: (String) -> Unit,
    onDismissNotification: (String) -> Unit,
    onClearAllNotifications: () -> Unit,
    onRefreshUsage: () -> Unit,
    onOpenSettings: () -> Unit,
    onBackToHome: () -> Unit
) {
    val colors = LocalFullFocusColors.current
    val tabs = listOf("Foco", "Ondas", "Avisos", "Relatório")

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 20.dp, vertical = 14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "FULLFOCUS",
                style = MaterialTheme.typography.labelMedium,
                color = colors.textMuted
            )
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Text(
                    text = "Ajustes",
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.textMuted,
                    modifier = Modifier.clickable(onClick = onOpenSettings)
                )
                Text(
                    text = "Início →",
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.textSecondary,
                    modifier = Modifier.clickable(onClick = onBackToHome)
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            tabs.forEachIndexed { index, title ->
                val isSelected = selectedTab == index
                val suffix = when {
                    index == 1 && audioState.isPlaying -> " ·"
                    index == 2 && state.filteredNotifications.isNotEmpty() -> " (${state.filteredNotifications.size})"
                    else -> ""
                }
                Column(
                    modifier = Modifier
                        .clickable { onSelectTab(index) }
                        .padding(vertical = 6.dp, horizontal = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "$title$suffix",
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontWeight = if (isSelected) FontWeight.Medium else FontWeight.Normal
                        ),
                        color = if (isSelected) colors.textPrimary else colors.textMuted
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Box(
                        modifier = Modifier
                            .width(24.dp)
                            .height(1.5.dp)
                            .background(if (isSelected) colors.accent else colors.background)
                    )
                }
            }
        }

        MinimalDivider()
        Spacer(modifier = Modifier.height(14.dp))

        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            when (selectedTab) {
                0 -> FocusTimerAndSchedulesTab(
                    state = state,
                    installedApps = installedApps,
                    nowMs = nowMs,
                    onSelectProfile = onSelectProfile,
                    onSaveProfile = onSaveProfile,
                    onDeleteProfile = onDeleteProfile,
                    onStartFocus = onStartFocus,
                    onStopFocus = onStopFocus,
                    onSetPomodoroChimeEnabled = onSetPomodoroChimeEnabled,
                    onTestZenChime = onTestZenChime,
                    onToggleSchedule = onToggleSchedule,
                    onSaveSchedule = onSaveSchedule,
                    onDeleteSchedule = onDeleteSchedule
                )
                1 -> SoundscapesTab(
                    audioState = audioState,
                    presets = state.soundPresets,
                    pomodoroChimeEnabled = state.pomodoroChimeEnabled,
                    onSelectPreset = onSelectSoundPreset,
                    onUpdateMix = onUpdateSoundMix,
                    onSaveCustomPreset = onSaveCustomPreset,
                    onDeleteCustomPreset = onDeleteCustomPreset,
                    onSelectDuration = onSelectSoundDuration,
                    onVolumeChange = onUpdateSoundVolume,
                    onTogglePlay = onToggleAudio,
                    onTestZenChime = onTestZenChime
                )
                2 -> NotificationsTab(
                    state = state,
                    permissionsHealth = permissionsHealth,
                    onSetFilterMode = onSetNotificationFilterMode,
                    onOpenApp = onOpenApp,
                    onDismissItem = onDismissNotification,
                    onClearAll = onClearAllNotifications
                )
                3 -> ReportTab(
                    state = state,
                    usageSummary = usageSummary,
                    nowMs = nowMs,
                    onRefreshUsage = onRefreshUsage
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FocusTimerAndSchedulesTab(
    state: PersistedState,
    installedApps: List<InstalledApp>,
    nowMs: Long,
    onSelectProfile: (String) -> Unit,
    onSaveProfile: (FocusProfile) -> Unit,
    onDeleteProfile: (String) -> Unit,
    onStartFocus: (Boolean, String, Int, Int, Boolean, Boolean, Boolean, Boolean) -> Unit,
    onStopFocus: (Boolean) -> Unit,
    onSetPomodoroChimeEnabled: (Boolean) -> Unit,
    onTestZenChime: () -> Unit,
    onToggleSchedule: (String) -> Unit,
    onSaveSchedule: (FocusSchedule) -> Unit,
    onDeleteSchedule: (String) -> Unit
) {
    val colors = LocalFullFocusColors.current
    val session = state.focusSession
    val isManualRunning = session.isRunningAnyPhase && session.endTimeMs > nowMs
    val activeSchedule = remember(state.schedules, nowMs / 30_000L) {
        FocusPolicyEngine.findActiveSchedule(state.schedules, nowMs)
    }

    val selectedProfile = remember(state.focusProfiles, state.selectedProfileId) {
        FocusPolicyEngine.resolveProfile(state, state.selectedProfileId)
    }

    var isPomodoro by remember { mutableStateOf(true) }
    var selectedDuration by remember { mutableIntStateOf(selectedProfile?.defaultDurationMinutes ?: 25) }
    var selectedBreak by remember { mutableIntStateOf(5) }
    var strictMode by remember { mutableStateOf(selectedProfile?.defaultStrictMode ?: session.strictMode) }
    var autoPlayAudio by remember { mutableStateOf(session.autoPlayAudio) }

    LaunchedEffect(selectedProfile?.id) {
        selectedProfile?.let { p ->
            selectedDuration = p.defaultDurationMinutes.coerceIn(15, 120)
            strictMode = p.defaultStrictMode
        }
    }

    var showEmergencyDialog by remember { mutableStateOf(false) }
    var editingProfile by remember { mutableStateOf<FocusProfile?>(null) }
    var showNewProfileDialog by remember { mutableStateOf(false) }
    var editingSchedule by remember { mutableStateOf<FocusSchedule?>(null) }
    var showNewScheduleDialog by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Focus Profiles Selector Card
        MinimalCard {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    MinimalSectionHeader(title = "Perfil de Foco", modifier = Modifier.weight(1f))
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        if (selectedProfile != null) {
                            Text(
                                text = "editar",
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.textSecondary,
                                modifier = Modifier.clickable { editingProfile = selectedProfile }
                            )
                        }
                        Text(
                            text = "+ perfil",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.textPrimary,
                            modifier = Modifier.clickable { showNewProfileDialog = true }
                        )
                    }
                }

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    state.focusProfiles.forEach { profile ->
                        MinimalChip(
                            text = profile.name,
                            selected = profile.id == state.selectedProfileId,
                            onClick = { onSelectProfile(profile.id) }
                        )
                    }
                }

                selectedProfile?.let { profile ->
                    val ruleSummary = when (profile.mode) {
                        FocusProfileMode.BLOCKLIST -> {
                            val count = profile.packages.ifEmpty { state.distractingPackages }.size
                            "Lista de bloqueio · bloqueia $count apps selecionados"
                        }
                        FocusProfileMode.ALLOWLIST -> {
                            "Lista branca · libera apenas ${profile.packages.size} apps + ligações e alarme"
                        }
                    }
                    Text(
                        text = profile.description,
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textSecondary
                    )
                    Text(
                        text = ruleSummary,
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.textMuted
                    )
                }
            }
        }

        // Active Session Card or Quick Start Card
        MinimalCard {
            if (isManualRunning) {
                val remainingMs = (session.endTimeMs - nowMs).coerceAtLeast(0L)
                val runningProfile = FocusPolicyEngine.resolveProfile(state, session.profileId)
                val phaseTitle = when (session.phase) {
                    FocusPhase.POMODORO_WORK -> "Pomodoro · ${runningProfile?.name ?: "Foco"}"
                    FocusPhase.POMODORO_BREAK -> "Pomodoro · Pausa"
                    FocusPhase.FOCUS -> "Perfil ${runningProfile?.name ?: "Foco"} Ativo"
                    FocusPhase.IDLE -> ""
                }

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = phaseTitle.uppercase(),
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.textSecondary
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = FocusPolicyEngine.formatDurationMs(remainingMs),
                        style = MaterialTheme.typography.displayMedium,
                        color = colors.textPrimary
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = buildString {
                            append(
                                if (runningProfile?.mode == FocusProfileMode.ALLOWLIST) {
                                    "Apenas ${runningProfile.packages.size} apps liberados"
                                } else {
                                    "${runningProfile?.packages?.ifEmpty { state.distractingPackages }?.size ?: state.distractingPackages.size} apps bloqueados"
                                }
                            )
                            if (session.strictMode && session.isActive) append("  ·  Modo Estrito")
                            if (session.completedPomodoros > 0) append("  ·  ${session.completedPomodoros} ciclos")
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.textMuted
                    )
                    Spacer(modifier = Modifier.height(18.dp))

                    if (session.strictMode && session.isActive) {
                        Text(
                            text = "Modo Estrito ativo: encerramento rápido bloqueado.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.textSecondary
                        )
                        if (session.allowEmergencyChallenge) {
                            Spacer(modifier = Modifier.height(10.dp))
                            MinimalOutlinedButton(
                                text = "Saída de emergência (desafio)",
                                onClick = { showEmergencyDialog = true },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    } else {
                        MinimalOutlinedButton(
                            text = "Encerrar sessão",
                            onClick = { onStopFocus(false) },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    MinimalSectionHeader(
                        title = "Iniciar Sessão · ${selectedProfile?.name ?: "Foco"}"
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        MinimalChip(
                            text = "Pomodoro",
                            selected = isPomodoro,
                            onClick = {
                                isPomodoro = true
                                if (selectedDuration > 90) selectedDuration = 25
                            },
                            modifier = Modifier.weight(1f)
                        )
                        MinimalChip(
                            text = "Foco Contínuo",
                            selected = !isPomodoro,
                            onClick = { isPomodoro = false },
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Text(
                        text = "Duração do foco",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.textMuted
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(15, 25, 45, 50, 60, 90, 120).forEach { mins ->
                            MinimalChip(
                                text = if (mins >= 60 && mins % 60 == 0) "${mins / 60}h" else "${mins}m",
                                selected = selectedDuration == mins,
                                onClick = { selectedDuration = mins }
                            )
                        }
                    }

                    if (isPomodoro) {
                        Text(
                            text = "Pausa após o bloco",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.textMuted
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(5, 10, 15).forEach { brk ->
                                MinimalChip(
                                    text = "${brk}m pausa",
                                    selected = selectedBreak == brk,
                                    onClick = { selectedBreak = brk }
                                )
                            }
                        }
                    }

                    MinimalDivider()

                    MinimalToggleRow(
                        title = "Modo Estrito",
                        subtitle = "Impede cancelar o bloqueio impulsivamente antes do tempo",
                        checked = strictMode,
                        onCheckedChange = { strictMode = it }
                    )

                    MinimalToggleRow(
                        title = "Tocar ondas de foco ao iniciar",
                        subtitle = "Ativa a paisagem sonora recomendada para este perfil",
                        checked = autoPlayAudio,
                        onCheckedChange = { autoPlayAudio = it }
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        MinimalToggleRow(
                            title = "Sino Zen ao encerrar bloco",
                            subtitle = "Toque minimalista suave ao concluir Pomodoro/Foco",
                            checked = state.pomodoroChimeEnabled,
                            onCheckedChange = onSetPomodoroChimeEnabled,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = "testar",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.textSecondary,
                            modifier = Modifier
                                .clickable(onClick = onTestZenChime)
                                .padding(start = 8.dp, top = 6.dp, bottom = 6.dp)
                        )
                    }

                    MinimalPrimaryButton(
                        text = if (isPomodoro) {
                            "Iniciar Pomodoro · ${selectedProfile?.name ?: "Foco"} (${selectedDuration}m)"
                        } else {
                            "Ativar ${selectedProfile?.name ?: "Foco"} (${selectedDuration}m)"
                        },
                        onClick = {
                            onStartFocus(
                                isPomodoro,
                                selectedProfile?.id ?: state.selectedProfileId,
                                selectedDuration,
                                selectedBreak,
                                strictMode,
                                session.blockSettingsInStrictMode,
                                session.allowEmergencyChallenge,
                                autoPlayAudio
                            )
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        if (activeSchedule != null) {
            val schProfile = FocusPolicyEngine.resolveProfile(state, activeSchedule.profileId)
            MinimalCard {
                Column {
                    Text(
                        text = "AGENDAMENTO ATIVO AGORA",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.textMuted
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "${activeSchedule.name} · Perfil ${schProfile?.name ?: "Foco"} · até ${formatHm(activeSchedule.endHour, activeSchedule.endMinute)}",
                        style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                        color = colors.textPrimary
                    )
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            MinimalSectionHeader(
                title = "Agendamentos Automáticos",
                modifier = Modifier.weight(1f)
            )
            Text(
                text = "+ novo",
                style = MaterialTheme.typography.labelMedium,
                color = colors.textPrimary,
                modifier = Modifier
                    .clickable { showNewScheduleDialog = true }
                    .padding(horizontal = 6.dp, vertical = 4.dp)
            )
        }

        state.schedules.forEach { schedule ->
            val linkedProfile = FocusPolicyEngine.resolveProfile(state, schedule.profileId)
            MinimalCard {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { editingSchedule = schedule },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = schedule.name,
                            style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                            color = colors.textPrimary
                        )
                        Spacer(modifier = Modifier.height(3.dp))
                        val daysSummary = schedule.daysOfWeek.sorted().joinToString(" ") {
                            FocusPolicyEngine.formatDayLabel(it)
                        }
                        Text(
                            text = "${formatHm(schedule.startHour, schedule.startMinute)} – ${formatHm(schedule.endHour, schedule.endMinute)}  ·  $daysSummary",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.textSecondary
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = buildString {
                                append("Perfil: ${linkedProfile?.name ?: "Trabalho"}")
                                if (schedule.strictMode) append("  ·  Modo Estrito")
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.textMuted
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Switch(
                        checked = schedule.enabled,
                        onCheckedChange = { onToggleSchedule(schedule.id) },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = colors.onAccent,
                            checkedTrackColor = colors.accent,
                            uncheckedThumbColor = colors.textMuted,
                            uncheckedTrackColor = colors.surfaceElevated,
                            uncheckedBorderColor = colors.border
                        )
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))
    }

    if (showEmergencyDialog) {
        StrictModeEmergencyDialog(
            onDismiss = { showEmergencyDialog = false },
            onConfirmedExit = {
                showEmergencyDialog = false
                onStopFocus(true)
            }
        )
    }

    if (showNewProfileDialog || editingProfile != null) {
        FocusProfileEditorDialog(
            existing = editingProfile,
            installedApps = installedApps,
            canDelete = state.focusProfiles.size > 1 && editingProfile != null,
            onDismiss = {
                showNewProfileDialog = false
                editingProfile = null
            },
            onSave = { profile ->
                onSaveProfile(profile)
                onSelectProfile(profile.id)
                showNewProfileDialog = false
                editingProfile = null
            },
            onDelete = editingProfile?.let { p ->
                {
                    onDeleteProfile(p.id)
                    editingProfile = null
                }
            }
        )
    }

    if (showNewScheduleDialog || editingSchedule != null) {
        ScheduleEditorDialog(
            existing = editingSchedule,
            profiles = state.focusProfiles,
            onDismiss = {
                showNewScheduleDialog = false
                editingSchedule = null
            },
            onSave = { schedule ->
                onSaveSchedule(schedule)
                showNewScheduleDialog = false
                editingSchedule = null
            },
            onDelete = editingSchedule?.let { s ->
                {
                    onDeleteSchedule(s.id)
                    editingSchedule = null
                }
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FocusProfileEditorDialog(
    existing: FocusProfile?,
    installedApps: List<InstalledApp>,
    canDelete: Boolean,
    onDismiss: () -> Unit,
    onSave: (FocusProfile) -> Unit,
    onDelete: (() -> Unit)?
) {
    val colors = LocalFullFocusColors.current
    var name by remember(existing) { mutableStateOf(existing?.name ?: "Novo Perfil") }
    var mode by remember(existing) { mutableStateOf(existing?.mode ?: FocusProfileMode.BLOCKLIST) }
    var selectedPackages by remember(existing) { mutableStateOf(existing?.packages ?: emptySet()) }
    var defaultDuration by remember(existing) { mutableIntStateOf(existing?.defaultDurationMinutes ?: 45) }
    var defaultStrict by remember(existing) { mutableStateOf(existing?.defaultStrictMode ?: false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.surface,
        titleContentColor = colors.textPrimary,
        textContentColor = colors.textSecondary,
        title = {
            Text(
                text = if (existing == null) "Novo Perfil de Foco" else "Editar Perfil · ${existing.name}",
                style = MaterialTheme.typography.titleMedium
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { if (it.length <= 28) name = it },
                    label = { Text("Nome do perfil", color = colors.textMuted) },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = colors.accent,
                        unfocusedBorderColor = colors.border,
                        focusedTextColor = colors.textPrimary,
                        unfocusedTextColor = colors.textPrimary
                    ),
                    modifier = Modifier.fillMaxWidth()
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FocusProfileMode.entries.forEach { m ->
                        MinimalChip(
                            text = m.label,
                            selected = mode == m,
                            onClick = { mode = m },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                Text(
                    text = mode.description,
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.textSecondary
                )

                MinimalToggleRow(
                    title = "Modo Estrito padrão",
                    checked = defaultStrict,
                    onCheckedChange = { defaultStrict = it }
                )

                Text(
                    text = if (mode == FocusProfileMode.ALLOWLIST) {
                        "Apps PERMITIDOS neste perfil (${selectedPackages.size}):"
                    } else {
                        "Apps BLOQUEADOS neste perfil (${selectedPackages.size}):"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.textMuted
                )

                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(210.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(installedApps, key = { it.packageName }) { app ->
                        val checked = app.packageName in selectedPackages
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    selectedPackages = if (checked) {
                                        selectedPackages - app.packageName
                                    } else {
                                        selectedPackages + app.packageName
                                    }
                                }
                                .padding(vertical = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = app.label,
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (checked) colors.textPrimary else colors.textSecondary,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = if (checked) "●" else "○",
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (checked) colors.accent else colors.textMuted
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    if (name.isNotBlank()) {
                        val desc = if (mode == FocusProfileMode.ALLOWLIST) {
                            "Libera apenas ${selectedPackages.size} apps autorizados (+ ligações e alarme)."
                        } else {
                            "Bloqueia ${selectedPackages.size} apps selecionados durante o foco."
                        }
                        onSave(
                            FocusProfile(
                                id = existing?.id ?: "profile_${UUID.randomUUID()}",
                                name = name.trim(),
                                description = desc,
                                mode = mode,
                                packages = selectedPackages,
                                defaultDurationMinutes = defaultDuration,
                                defaultStrictMode = defaultStrict,
                                defaultSoundPresetId = existing?.defaultSoundPresetId
                            )
                        )
                    }
                },
                enabled = name.isNotBlank()
            ) {
                Text("Salvar", color = colors.textPrimary)
            }
        },
        dismissButton = {
            Row {
                if (canDelete && onDelete != null) {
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

@Composable
fun StrictModeEmergencyDialog(
    onDismiss: () -> Unit,
    onConfirmedExit: () -> Unit
) {
    val colors = LocalFullFocusColors.current
    var input by remember { mutableStateOf("") }
    val target = FocusPolicyEngine.EMERGENCY_CHALLENGE_PHRASE
    val matches = input.trim().equals(target, ignoreCase = false)

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.surface,
        titleContentColor = colors.textPrimary,
        textContentColor = colors.textSecondary,
        title = { Text("Desafio do Modo Estrito", style = MaterialTheme.typography.titleMedium) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Para interromper o Modo Estrito antes do prazo, digite exatamente a frase abaixo:",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textSecondary
                )
                Text(
                    text = "\"$target\"",
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                    color = colors.textPrimary,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(colors.surfaceElevated)
                        .padding(10.dp)
                )
                OutlinedTextField(
                    value = input,
                    onValueChange = { input = it },
                    placeholder = { Text("Digite a frase exata...", color = colors.textMuted) },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = colors.accent,
                        unfocusedBorderColor = colors.border,
                        focusedTextColor = colors.textPrimary,
                        unfocusedTextColor = colors.textPrimary,
                        cursorColor = colors.accent
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onConfirmedExit, enabled = matches) {
                Text("Desativar Foco", color = if (matches) colors.textPrimary else colors.textMuted)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Manter Foco", color = colors.textSecondary)
            }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ScheduleEditorDialog(
    existing: FocusSchedule?,
    profiles: List<FocusProfile>,
    onDismiss: () -> Unit,
    onSave: (FocusSchedule) -> Unit,
    onDelete: (() -> Unit)?
) {
    val colors = LocalFullFocusColors.current
    var name by remember(existing) { mutableStateOf(existing?.name ?: "Foco Programado") }
    var profileId by remember(existing) { mutableStateOf(existing?.profileId ?: profiles.firstOrNull()?.id ?: "work") }
    var startHour by remember(existing) { mutableIntStateOf(existing?.startHour ?: 9) }
    var startMinute by remember(existing) { mutableIntStateOf(existing?.startMinute ?: 0) }
    var endHour by remember(existing) { mutableIntStateOf(existing?.endHour ?: 12) }
    var endMinute by remember(existing) { mutableIntStateOf(existing?.endMinute ?: 0) }
    var days by remember(existing) { mutableStateOf(existing?.daysOfWeek ?: setOf(1, 2, 3, 4, 5)) }
    var strict by remember(existing) { mutableStateOf(existing?.strictMode ?: false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.surface,
        titleContentColor = colors.textPrimary,
        textContentColor = colors.textSecondary,
        title = {
            Text(
                text = if (existing == null) "Novo Agendamento" else "Editar Agendamento",
                style = MaterialTheme.typography.titleMedium
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { if (it.length <= 36) name = it },
                    label = { Text("Nome", color = colors.textMuted) },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = colors.accent,
                        unfocusedBorderColor = colors.border,
                        focusedTextColor = colors.textPrimary,
                        unfocusedTextColor = colors.textPrimary
                    ),
                    modifier = Modifier.fillMaxWidth()
                )

                Text("Perfil aplicado neste horário", style = MaterialTheme.typography.labelSmall, color = colors.textMuted)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    profiles.forEach { p ->
                        MinimalChip(
                            text = p.name,
                            selected = profileId == p.id,
                            onClick = { profileId = p.id }
                        )
                    }
                }

                TimeStepperRow(
                    label = "Início",
                    hour = startHour,
                    minute = startMinute,
                    onChange = { h, m -> startHour = h; startMinute = m }
                )

                TimeStepperRow(
                    label = "Término",
                    hour = endHour,
                    minute = endMinute,
                    onChange = { h, m -> endHour = h; endMinute = m }
                )

                Text("Dias da semana", style = MaterialTheme.typography.labelSmall, color = colors.textMuted)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    (1..7).forEach { day ->
                        MinimalChip(
                            text = FocusPolicyEngine.formatDayLabel(day),
                            selected = day in days,
                            onClick = {
                                days = if (day in days) days - day else days + day
                            }
                        )
                    }
                }

                MinimalToggleRow(
                    title = "Modo Estrito neste horário",
                    checked = strict,
                    onCheckedChange = { strict = it }
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    if (name.isNotBlank() && days.isNotEmpty()) {
                        onSave(
                            FocusSchedule(
                                id = existing?.id ?: UUID.randomUUID().toString(),
                                name = name.trim(),
                                profileId = profileId,
                                startHour = startHour,
                                startMinute = startMinute,
                                endHour = endHour,
                                endMinute = endMinute,
                                daysOfWeek = days,
                                enabled = existing?.enabled ?: true,
                                strictMode = strict
                            )
                        )
                    }
                },
                enabled = name.isNotBlank() && days.isNotEmpty()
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

@Composable
private fun TimeStepperRow(
    label: String,
    hour: Int,
    minute: Int,
    onChange: (Int, Int) -> Unit
) {
    val colors = LocalFullFocusColors.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = colors.textSecondary)
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            MinimalChip(text = "-30m", selected = false, onClick = {
                val total = (hour * 60 + minute - 30 + 1440) % 1440
                onChange(total / 60, total % 60)
            })
            Text(
                text = formatHm(hour, minute),
                style = MaterialTheme.typography.titleMedium,
                color = colors.textPrimary
            )
            MinimalChip(text = "+30m", selected = false, onClick = {
                val total = (hour * 60 + minute + 30) % 1440
                onChange(total / 60, total % 60)
            })
        }
    }
}

private fun formatHm(hour: Int, minute: Int): String = String.format("%02d:%02d", hour, minute)
