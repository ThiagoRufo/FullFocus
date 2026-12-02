package com.fullfocus.app.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.fullfocus.app.model.NotificationFilterMode
import com.fullfocus.app.model.PersistedState
import com.fullfocus.app.ui.components.MinimalCard
import com.fullfocus.app.ui.components.MinimalChip
import com.fullfocus.app.ui.components.MinimalOutlinedButton
import com.fullfocus.app.ui.components.MinimalSectionHeader
import com.fullfocus.app.ui.theme.LocalFullFocusColors
import com.fullfocus.app.util.PermissionUtils
import com.fullfocus.app.util.PermissionsHealth
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@Composable
fun NotificationsTab(
    state: PersistedState,
    permissionsHealth: PermissionsHealth,
    onSetFilterMode: (NotificationFilterMode) -> Unit,
    onOpenApp: (String) -> Unit,
    onDismissItem: (String) -> Unit,
    onClearAll: () -> Unit
) {
    val colors = LocalFullFocusColors.current
    val context = LocalContext.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        if (!permissionsHealth.isNotificationListenerEnabled) {
            MinimalCard {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Permissão de Notificações pendente",
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.textPrimary
                    )
                    Text(
                        text = "Ative o acesso a notificações para que o FullFocus retenha alertas de redes sociais e jogos neste resumo silencioso.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textSecondary
                    )
                    MinimalOutlinedButton(
                        text = "Ativar Filtro de Notificações",
                        onClick = { PermissionUtils.openNotificationListenerSettings(context) },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        MinimalCard {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                MinimalSectionHeader(title = "Modo do Filtro")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    NotificationFilterMode.entries.forEach { mode ->
                        MinimalChip(
                            text = when (mode) {
                                NotificationFilterMode.OFF -> "Off"
                                NotificationFilterMode.FOCUS_ONLY -> "No Foco"
                                NotificationFilterMode.ALWAYS_DISTRACTING -> "Sempre"
                            },
                            selected = state.notificationFilterMode == mode,
                            onClick = { onSetFilterMode(mode) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                Text(
                    text = state.notificationFilterMode.description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textSecondary
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            MinimalSectionHeader(
                title = "Resumo Retido (${state.filteredNotifications.size})",
                modifier = Modifier.weight(1f)
            )
            if (state.filteredNotifications.isNotEmpty()) {
                Text(
                    text = "Limpar tudo",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.textSecondary,
                    modifier = Modifier
                        .clickable(onClick = onClearAll)
                        .padding(horizontal = 6.dp, vertical = 4.dp)
                )
            }
        }

        if (state.filteredNotifications.isEmpty()) {
            MinimalCard {
                Text(
                    text = "Nenhuma notificação retida no momento. Sua mente está livre de interrupções.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textMuted
                )
            }
        } else {
            state.filteredNotifications.forEach { item ->
                val timeFormatted = Instant.ofEpochMilli(item.timestampMs)
                    .atZone(ZoneId.systemDefault())
                    .format(DateTimeFormatter.ofPattern("HH:mm"))

                MinimalCard {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onOpenApp(item.packageName) },
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${item.appName}  ·  $timeFormatted",
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.textMuted
                            )
                            Text(
                                text = "dispensar",
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.textSecondary,
                                modifier = Modifier.clickable { onDismissItem(item.id) }
                            )
                        }
                        Text(
                            text = item.title,
                            style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                            color = colors.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = item.text,
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.textSecondary,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))
    }
}
