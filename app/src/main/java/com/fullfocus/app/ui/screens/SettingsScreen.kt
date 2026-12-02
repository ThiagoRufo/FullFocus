package com.fullfocus.app.ui.screens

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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.fullfocus.app.model.GrayscaleMode
import com.fullfocus.app.model.InstalledApp
import com.fullfocus.app.model.PersistedState
import com.fullfocus.app.model.ShortFormBlockConfig
import com.fullfocus.app.model.ThemeMode
import com.fullfocus.app.ui.components.MinimalCard
import com.fullfocus.app.ui.components.MinimalChip
import com.fullfocus.app.ui.components.MinimalDivider
import com.fullfocus.app.ui.components.MinimalOutlinedButton
import com.fullfocus.app.ui.components.MinimalSectionHeader
import com.fullfocus.app.ui.components.MinimalToggleRow
import com.fullfocus.app.ui.theme.LocalFullFocusColors
import com.fullfocus.app.util.GrayscaleController
import com.fullfocus.app.util.PermissionUtils
import com.fullfocus.app.util.PermissionsHealth

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    state: PersistedState,
    installedApps: List<InstalledApp>,
    permissionsHealth: PermissionsHealth,
    onSelectTheme: (ThemeMode) -> Unit,
    onSelectMindfulPauseSeconds: (Int) -> Unit,
    onUpdateStrictPreferences: (Boolean?, Boolean?, Boolean?) -> Unit,
    onUpdateShortFormConfig: ((ShortFormBlockConfig) -> ShortFormBlockConfig) -> Unit,
    onSelectGrayscaleMode: (GrayscaleMode) -> Unit,
    onToggleGrayscalePreview: () -> Unit,
    onToggleDistracting: (String) -> Unit,
    onToggleMindfulPause: (String) -> Unit,
    onSetDailyBudgetMinutes: (String, Int) -> Unit,
    onRequestPostNotifications: () -> Unit,
    onClose: () -> Unit
) {
    val colors = LocalFullFocusColors.current
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    var showBulkAppPicker by remember { mutableStateOf(false) }
    var copiedAdbFeedback by remember { mutableStateOf(false) }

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
                text = "← Voltar",
                style = MaterialTheme.typography.labelMedium,
                color = colors.textSecondary,
                modifier = Modifier
                    .clickable(onClick = onClose)
                    .padding(vertical = 6.dp)
            )
            Text(
                text = "AJUSTES DO FULLFOCUS",
                style = MaterialTheme.typography.labelMedium,
                color = colors.textMuted
            )
        }

        Spacer(modifier = Modifier.height(14.dp))
        MinimalDivider()
        Spacer(modifier = Modifier.height(14.dp))

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            // 1. Minimalist Theme Selector
            MinimalSectionHeader(title = "Aparência Minimalista")
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                ThemeMode.entries.forEach { mode ->
                    val selected = state.themeMode == mode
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
                            .clickable { onSelectTheme(mode) }
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = mode.label,
                                style = MaterialTheme.typography.bodyLarge.copy(
                                    fontWeight = if (selected) FontWeight.Medium else FontWeight.Normal
                                ),
                                color = colors.textPrimary
                            )
                            Text(
                                text = mode.subtitle,
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.textSecondary
                            )
                        }
                        Text(
                            text = if (selected) "ativo" else "",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.textPrimary
                        )
                    }
                }
            }

            // 2. Surgical Short-Form Blocker (Reels / Shorts / Explore)
            MinimalSectionHeader(title = "Bloqueio Cirúrgico (Reels / Shorts)")
            MinimalCard {
                Column {
                    Text(
                        text = "Bloqueia apenas abas de vídeos curtos e rolagem infinita, mantendo DMs, busca e vídeos longos liberados.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textSecondary
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    MinimalToggleRow(
                        title = "Instagram Reels",
                        subtitle = "Mantém Direct (DMs) e perfil liberados",
                        checked = state.shortFormConfig.blockInstagramReels,
                        onCheckedChange = { enabled ->
                            onUpdateShortFormConfig { it.copy(blockInstagramReels = enabled) }
                        }
                    )
                    MinimalDivider()
                    MinimalToggleRow(
                        title = "Instagram Explorar",
                        subtitle = "Bloqueia a grade de descoberta infinita",
                        checked = state.shortFormConfig.blockInstagramExplore,
                        onCheckedChange = { enabled ->
                            onUpdateShortFormConfig { it.copy(blockInstagramExplore = enabled) }
                        }
                    )
                    MinimalDivider()
                    MinimalToggleRow(
                        title = "YouTube Shorts",
                        subtitle = "Mantém vídeos normais, aulas e busca liberados",
                        checked = state.shortFormConfig.blockYouTubeShorts,
                        onCheckedChange = { enabled ->
                            onUpdateShortFormConfig { it.copy(blockYouTubeShorts = enabled) }
                        }
                    )
                    MinimalDivider()
                    MinimalToggleRow(
                        title = "Facebook Reels",
                        subtitle = "Bloqueia vídeos curtos dentro do Facebook",
                        checked = state.shortFormConfig.blockFacebookReels,
                        onCheckedChange = { enabled ->
                            onUpdateShortFormConfig { it.copy(blockFacebookReels = enabled) }
                        }
                    )
                    MinimalDivider()
                    MinimalToggleRow(
                        title = "TikTok Feed",
                        subtitle = "Bloqueia o feed vertical ao abrir o TikTok",
                        checked = state.shortFormConfig.blockTikTokFeed,
                        onCheckedChange = { enabled ->
                            onUpdateShortFormConfig { it.copy(blockTikTokFeed = enabled) }
                        }
                    )
                }
            }

            // 3. Automatic Monochrome / Grayscale Mode
            MinimalSectionHeader(
                title = "Escala de Cinza Automática (Monochrome)",
                trailing = if (permissionsHealth.hasWriteSecureSettings) "ADB/Shizuku ativo" else "configurar"
            )
            MinimalCard {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        GrayscaleMode.entries.forEach { mode ->
                            MinimalChip(
                                text = mode.shortLabel,
                                selected = state.grayscaleMode == mode,
                                onClick = { onSelectGrayscaleMode(mode) }
                            )
                        }
                    }

                    Text(
                        text = state.grayscaleMode.description,
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textSecondary
                    )

                    MinimalDivider()

                    if (permissionsHealth.hasWriteSecureSettings) {
                        Text(
                            text = "● Permissão WRITE_SECURE_SETTINGS ativa — a tela muda automaticamente para preto e branco conforme a regra escolhida.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.textPrimary
                        )
                        MinimalOutlinedButton(
                            text = "Alternar Preto e Branco agora (teste)",
                            onClick = onToggleGrayscalePreview,
                            modifier = Modifier.fillMaxWidth()
                        )
                    } else {
                        Text(
                            text = "Para alternar escala de cinza automaticamente ao abrir apps distrativos, conceda a permissão uma única vez via ADB ou Shizuku:",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.textSecondary
                        )
                        Text(
                            text = GrayscaleController.ADB_GRANT_COMMAND,
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                            color = colors.textPrimary,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(colors.surfaceElevated)
                                .padding(10.dp)
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            MinimalOutlinedButton(
                                text = if (copiedAdbFeedback) "Comando copiado!" else "Copiar comando ADB",
                                onClick = {
                                    clipboard.setText(AnnotatedString(GrayscaleController.ADB_GRANT_COMMAND))
                                    copiedAdbFeedback = true
                                },
                                modifier = Modifier.weight(1f)
                            )
                            MinimalOutlinedButton(
                                text = "Bem-Estar Digital",
                                onClick = { GrayscaleController.openDigitalWellbeingOrColorSettings(context) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            // 4. Permissions Setup Checklist
            MinimalSectionHeader(title = "Permissões do Sistema")
            MinimalCard {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    PermissionRow(
                        title = "Launcher Padrão",
                        subtitle = "Ativa o design minimalista sempre que desbloquear o celular",
                        granted = permissionsHealth.isDefaultLauncher,
                        onAction = { PermissionUtils.openHomeLauncherSettings(context) }
                    )
                    MinimalDivider()
                    PermissionRow(
                        title = "Serviço de Acessibilidade",
                        subtitle = "Bloqueio em tempo real, Reels/Shorts cirúrgico e Pausa Consciente",
                        granted = permissionsHealth.isAccessibilityEnabled,
                        onAction = { PermissionUtils.openAccessibilitySettings(context) }
                    )
                    MinimalDivider()
                    PermissionRow(
                        title = "Acesso ao Uso",
                        subtitle = "Orçamento diário por app e relatório minimalista de tempo de tela",
                        granted = permissionsHealth.hasUsageStatsAccess,
                        onAction = { PermissionUtils.openUsageAccessSettings(context) }
                    )
                    MinimalDivider()
                    PermissionRow(
                        title = "Filtro de Notificações",
                        subtitle = "Segura alertas de apps distrativos no resumo silencioso",
                        granted = permissionsHealth.isNotificationListenerEnabled,
                        onAction = { PermissionUtils.openNotificationListenerSettings(context) }
                    )
                    if (!permissionsHealth.hasPostNotificationsPermission) {
                        MinimalDivider()
                        PermissionRow(
                            title = "Notificações do FullFocus",
                            subtitle = "Necessário para exibir controles das ondas de foco em segundo plano",
                            granted = false,
                            onAction = onRequestPostNotifications
                        )
                    }
                }
            }

            // 5. Mindful Pause, Daily Budgets & Distracting Apps
            MinimalSectionHeader(title = "Pausa Consciente & Orçamentos Diários")
            MinimalCard {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = "Duração da respiração antes de abrir apps",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textSecondary
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(5, 8, 10, 15).forEach { sec ->
                            MinimalChip(
                                text = "${sec}s",
                                selected = state.mindfulPauseSeconds == sec,
                                onClick = { onSelectMindfulPauseSeconds(sec) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                    MinimalDivider()
                    MinimalOutlinedButton(
                        text = "Gerenciar distrativos (${state.distractingPackages.size}) e limites (${state.dailyBudgetsMinutes.size})",
                        onClick = { showBulkAppPicker = true },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            // 6. Strict Mode Preferences
            MinimalSectionHeader(title = "Modo Estrito")
            MinimalCard {
                Column {
                    MinimalToggleRow(
                        title = "Proteger Configurações do Android",
                        subtitle = "Bloqueia acesso às Configurações enquanto uma sessão estrita estiver ativa",
                        checked = state.focusSession.blockSettingsInStrictMode,
                        onCheckedChange = { onUpdateStrictPreferences(it, null, null) }
                    )
                    MinimalDivider()
                    MinimalToggleRow(
                        title = "Permitir desafio de emergência",
                        subtitle = "Exige digitar uma frase consciente para encerrar o Modo Estrito antes do prazo",
                        checked = state.focusSession.allowEmergencyChallenge,
                        onCheckedChange = { onUpdateStrictPreferences(null, it, null) }
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }

    if (showBulkAppPicker) {
        BulkDistractingAppsDialog(
            installedApps = installedApps,
            distractingPackages = state.distractingPackages,
            mindfulPausePackages = state.mindfulPausePackages,
            dailyBudgetsMinutes = state.dailyBudgetsMinutes,
            onToggleDistracting = onToggleDistracting,
            onToggleMindfulPause = onToggleMindfulPause,
            onSetDailyBudgetMinutes = onSetDailyBudgetMinutes,
            onDismiss = { showBulkAppPicker = false }
        )
    }
}

@Composable
private fun PermissionRow(
    title: String,
    subtitle: String,
    granted: Boolean,
    onAction: () -> Unit
) {
    val colors = LocalFullFocusColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onAction),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                color = colors.textPrimary
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textSecondary
            )
        }
        Spacer(modifier = Modifier.padding(horizontal = 6.dp))
        Text(
            text = if (granted) "● ativo" else "ativar →",
            style = MaterialTheme.typography.labelMedium,
            color = if (granted) colors.textMuted else colors.textPrimary
        )
    }
}

@Composable
private fun BulkDistractingAppsDialog(
    installedApps: List<InstalledApp>,
    distractingPackages: Set<String>,
    mindfulPausePackages: Set<String>,
    dailyBudgetsMinutes: Map<String, Int>,
    onToggleDistracting: (String) -> Unit,
    onToggleMindfulPause: (String) -> Unit,
    onSetDailyBudgetMinutes: (String, Int) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = LocalFullFocusColors.current
    val budgetSteps = listOf(0, 15, 20, 30, 60)

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.surface,
        titleContentColor = colors.textPrimary,
        textContentColor = colors.textSecondary,
        title = { Text("Distrativos, Pausa & Orçamento", style = MaterialTheme.typography.titleMedium) },
        text = {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(400.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(installedApps, key = { it.packageName }) { app ->
                    val isDistracting = app.packageName in distractingPackages
                    val isMindful = app.packageName in mindfulPausePackages
                    val budget = dailyBudgetsMinutes[app.packageName] ?: 0
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = app.label,
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.textPrimary,
                            modifier = Modifier.weight(1f)
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            MinimalChip(
                                text = "Foco",
                                selected = isDistracting,
                                onClick = { onToggleDistracting(app.packageName) }
                            )
                            MinimalChip(
                                text = "Pausa",
                                selected = isMindful,
                                onClick = { onToggleMindfulPause(app.packageName) }
                            )
                            MinimalChip(
                                text = if (budget == 0) "∞" else "${budget}m",
                                selected = budget > 0,
                                onClick = {
                                    val idx = budgetSteps.indexOf(budget)
                                    val next = budgetSteps[(idx + 1) % budgetSteps.size]
                                    onSetDailyBudgetMinutes(app.packageName, next)
                                }
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Concluir", color = colors.textPrimary)
            }
        }
    )
}
