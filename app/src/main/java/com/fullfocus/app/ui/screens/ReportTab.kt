package com.fullfocus.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.fullfocus.app.data.DailyUsageSummary
import com.fullfocus.app.domain.FocusPolicyEngine
import com.fullfocus.app.model.DailyStatsRecord
import com.fullfocus.app.model.PersistedState
import com.fullfocus.app.ui.components.MinimalCard
import com.fullfocus.app.ui.components.MinimalDivider
import com.fullfocus.app.ui.components.MinimalOutlinedButton
import com.fullfocus.app.ui.components.MinimalSectionHeader
import com.fullfocus.app.ui.theme.LocalFullFocusColors
import com.fullfocus.app.util.PermissionUtils

@Composable
fun ReportTab(
    state: PersistedState,
    usageSummary: DailyUsageSummary,
    nowMs: Long,
    onRefreshUsage: () -> Unit
) {
    val colors = LocalFullFocusColors.current
    val context = LocalContext.current
    val todayKey = FocusPolicyEngine.todayDateKey(nowMs)
    val todayStats = state.dailyStatsHistory[todayKey] ?: DailyStatsRecord(todayKey)
    val streak = remember(state.dailyStatsHistory, todayKey) {
        FocusPolicyEngine.calculateFocusStreak(state.dailyStatsHistory, nowMs)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        MinimalSectionHeader(title = "Estatísticas de Foco Hoje")

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            StatTile(
                value = "${todayStats.focusMinutes}m",
                label = "Tempo focado",
                modifier = Modifier.weight(1f)
            )
            StatTile(
                value = "${todayStats.blockedAttempts}",
                label = "Bloqueios hoje",
                modifier = Modifier.weight(1f)
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            StatTile(
                value = "${todayStats.mindfulTurnBacks}",
                label = "Impulsos vencidos",
                modifier = Modifier.weight(1f)
            )
            StatTile(
                value = "${streak}d",
                label = "Sequência ativa",
                modifier = Modifier.weight(1f)
            )
        }

        Spacer(modifier = Modifier.height(4.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            MinimalSectionHeader(
                title = "Tempo de Tela & Orçamentos",
                modifier = Modifier.weight(1f)
            )
            Text(
                text = "atualizar",
                style = MaterialTheme.typography.labelSmall,
                color = colors.textSecondary,
                modifier = Modifier.clickable(onClick = onRefreshUsage)
            )
        }

        if (!usageSummary.hasPermission) {
            MinimalCard {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Acesso ao Uso necessário",
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.textPrimary
                    )
                    Text(
                        text = "Conceda acesso às estatísticas de uso para visualizar seu tempo de tela e ativar o Orçamento Diário por aplicativo.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textSecondary
                    )
                    MinimalOutlinedButton(
                        text = "Conceder Acesso ao Uso",
                        onClick = { PermissionUtils.openUsageAccessSettings(context) },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        } else {
            MinimalCard {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text("TOTAL DE TELA", style = MaterialTheme.typography.labelSmall, color = colors.textMuted)
                            Text(
                                text = formatHoursMinutes(usageSummary.totalScreenTimeMs),
                                style = MaterialTheme.typography.headlineMedium,
                                color = colors.textPrimary
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text("EM DISTRATIVOS", style = MaterialTheme.typography.labelSmall, color = colors.textMuted)
                            Text(
                                text = formatHoursMinutes(usageSummary.distractingScreenTimeMs),
                                style = MaterialTheme.typography.headlineMedium,
                                color = colors.textSecondary
                            )
                        }
                    }

                    MinimalDivider()

                    if (usageSummary.topApps.isEmpty()) {
                        Text(
                            text = "Nenhum uso significativo registrado hoje ainda.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.textMuted
                        )
                    } else {
                        val maxMs = usageSummary.topApps.first().totalTimeMs.coerceAtLeast(1L)
                        usageSummary.topApps.forEach { app ->
                            val budgetMs = app.dailyBudgetMinutes * 60_000L
                            val fraction = if (budgetMs > 0L) {
                                (app.totalTimeMs.toFloat() / budgetMs.toFloat()).coerceIn(0.04f, 1f)
                            } else {
                                (app.totalTimeMs.toFloat() / maxMs.toFloat()).coerceIn(0.04f, 1f)
                            }
                            val timeLabel = if (app.dailyBudgetMinutes > 0) {
                                "${formatHoursMinutes(app.totalTimeMs)} / ${app.dailyBudgetMinutes}m"
                            } else {
                                formatHoursMinutes(app.totalTimeMs)
                            }

                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = if (app.isDistracting) "${app.appName} · distrativo" else app.appName,
                                        style = MaterialTheme.typography.bodyMedium.copy(
                                            fontWeight = if (app.isDistracting || app.dailyBudgetMinutes > 0) FontWeight.Medium else FontWeight.Normal
                                        ),
                                        color = colors.textPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Text(
                                        text = timeLabel,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = colors.textSecondary
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(3.dp)
                                        .clip(RoundedCornerShape(2.dp))
                                        .background(colors.border)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth(fraction)
                                            .height(3.dp)
                                            .clip(RoundedCornerShape(2.dp))
                                            .background(if (app.isDistracting || app.dailyBudgetMinutes > 0) colors.accent else colors.textSecondary)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))
    }
}

@Composable
private fun StatTile(
    value: String,
    label: String,
    modifier: Modifier = Modifier
) {
    val colors = LocalFullFocusColors.current
    MinimalCard(modifier = modifier) {
        Column {
            Text(
                text = value,
                style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Light),
                color = colors.textPrimary
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = colors.textMuted
            )
        }
    }
}

private fun formatHoursMinutes(ms: Long): String {
    val totalMinutes = (ms / 60_000L).coerceAtLeast(0L)
    val h = totalMinutes / 60
    val m = totalMinutes % 60
    return when {
        h > 0 && m > 0 -> "${h}h ${m}m"
        h > 0 -> "${h}h"
        else -> "${m}m"
    }
}
