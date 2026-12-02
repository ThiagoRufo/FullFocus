package com.fullfocus.app.ui.screens

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fullfocus.app.domain.FocusPolicyEngine
import com.fullfocus.app.model.InstalledApp
import com.fullfocus.app.model.PersistedState
import com.fullfocus.app.ui.components.MinimalChip
import com.fullfocus.app.ui.components.MinimalDivider
import com.fullfocus.app.ui.components.MinimalToggleRow
import com.fullfocus.app.ui.theme.LocalFullFocusColors
import com.fullfocus.app.util.PermissionUtils
import kotlinx.coroutines.launch

private enum class AppDrawerFilter(val label: String) {
    ALL("Todos"),
    DISTRACTING("Distrativos"),
    BUDGET("Com Limite"),
    MINDFUL("Pausa")
}

@OptIn(ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
@Composable
fun AppDrawerScreen(
    state: PersistedState,
    installedApps: List<InstalledApp>,
    todayUsageByPackageMs: Map<String, Long>,
    nowMs: Long,
    onOpenApp: (String) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onToggleDistracting: (String) -> Unit,
    onToggleMindfulPause: (String) -> Unit,
    onSetDailyBudgetMinutes: (String, Int) -> Unit,
    onBackToHome: () -> Unit
) {
    val colors = LocalFullFocusColors.current
    val context = LocalContext.current
    val listState = rememberLazyListState()
    val coroutineScope = rememberCoroutineScope()

    var query by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf(AppDrawerFilter.ALL) }
    var selectedAppForOptions by remember { mutableStateOf<InstalledApp?>(null) }

    val filteredApps = remember(
        installedApps,
        query,
        filter,
        state.distractingPackages,
        state.mindfulPausePackages,
        state.dailyBudgetsMinutes
    ) {
        installedApps.filter { app ->
            val matchesQuery = query.isBlank() || app.label.contains(query.trim(), ignoreCase = true)
            val matchesFilter = when (filter) {
                AppDrawerFilter.ALL -> true
                AppDrawerFilter.DISTRACTING -> app.packageName in state.distractingPackages
                AppDrawerFilter.BUDGET -> (state.dailyBudgetsMinutes[app.packageName] ?: 0) > 0
                AppDrawerFilter.MINDFUL -> app.packageName in state.mindfulPausePackages
            }
            matchesQuery && matchesFilter
        }
    }

    val alphabet = remember(filteredApps) {
        filteredApps
            .mapNotNull { it.label.firstOrNull()?.uppercaseChar() }
            .distinct()
            .sorted()
    }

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
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "← Início",
                style = MaterialTheme.typography.labelMedium,
                color = colors.textSecondary,
                modifier = Modifier
                    .clickable(onClick = onBackToHome)
                    .padding(vertical = 6.dp)
            )
            Text(
                text = "${filteredApps.size} aplicativos",
                style = MaterialTheme.typography.labelSmall,
                color = colors.textMuted
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(colors.surface)
                .border(0.75.dp, colors.border, RoundedCornerShape(10.dp))
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(modifier = Modifier.weight(1f)) {
                if (query.isEmpty()) {
                    Text(
                        text = "Buscar aplicativo...",
                        style = MaterialTheme.typography.bodyLarge,
                        color = colors.textMuted
                    )
                }
                BasicTextField(
                    value = query,
                    onValueChange = { query = it },
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyLarge.copy(color = colors.textPrimary),
                    cursorBrush = SolidColor(colors.accent),
                    modifier = Modifier.fillMaxWidth()
                )
            }
            if (query.isNotEmpty()) {
                Text(
                    text = "limpar",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.textSecondary,
                    modifier = Modifier
                        .clickable { query = "" }
                        .padding(start = 8.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            AppDrawerFilter.entries.forEach { item ->
                MinimalChip(
                    text = item.label,
                    selected = filter == item,
                    onClick = { filter = item }
                )
            }
        }

        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = "Segure um app para definir orçamento diário, favoritar ou configurar Pausa Consciente.",
            style = MaterialTheme.typography.labelSmall,
            color = colors.textMuted
        )
        Spacer(modifier = Modifier.height(10.dp))
        MinimalDivider()

        Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
            if (filteredApps.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Nenhum aplicativo encontrado.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textMuted
                    )
                }
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.weight(1f).fillMaxHeight()
                ) {
                    items(filteredApps, key = { it.packageName }) { app ->
                        val isFavorite = app.packageName in state.favoritePackages
                        val isDistracting = app.packageName in state.distractingPackages
                        val isMindful = app.packageName in state.mindfulPausePackages
                        val blockedRightNow = FocusPolicyEngine.isPackageCurrentlyBlockedByFocus(app.packageName, state, nowMs)
                        val budgetMin = state.dailyBudgetsMinutes[app.packageName] ?: 0
                        val usedMin = ((todayUsageByPackageMs[app.packageName] ?: 0L) / 60_000L).toInt()
                        val budgetExhausted = budgetMin > 0 && usedMin >= budgetMin

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .combinedClickable(
                                    onClick = { onOpenApp(app.packageName) },
                                    onLongClick = { selectedAppForOptions = app }
                                )
                                .padding(vertical = 13.dp, horizontal = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = app.label,
                                style = MaterialTheme.typography.bodyLarge.copy(
                                    fontSize = 18.sp,
                                    fontWeight = if (isFavorite) FontWeight.Normal else FontWeight.Light
                                ),
                                color = if (blockedRightNow || budgetExhausted) colors.textMuted else colors.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )

                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (isFavorite) {
                                    Text("★", style = MaterialTheme.typography.labelSmall, color = colors.textPrimary)
                                }
                                if (budgetMin > 0) {
                                    Text(
                                        text = if (budgetExhausted) "0m" else "${usedMin}/${budgetMin}m",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (budgetExhausted) colors.textMuted else colors.textPrimary
                                    )
                                }
                                if (isDistracting) {
                                    Text(
                                        text = if (blockedRightNow) "bloq" else "foco",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = colors.textMuted
                                    )
                                }
                                if (isMindful) {
                                    Text("pausa", style = MaterialTheme.typography.labelSmall, color = colors.textSecondary)
                                }
                                Text(
                                    text = "···",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = colors.textMuted,
                                    modifier = Modifier
                                        .clickable { selectedAppForOptions = app }
                                        .padding(horizontal = 4.dp)
                                )
                            }
                        }
                    }
                }

                if (alphabet.size > 4) {
                    Spacer(modifier = Modifier.width(6.dp))
                    Column(
                        modifier = Modifier
                            .fillMaxHeight()
                            .padding(vertical = 4.dp),
                        verticalArrangement = Arrangement.SpaceEvenly,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        alphabet.forEach { letter ->
                            Text(
                                text = letter.toString(),
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.textMuted,
                                modifier = Modifier
                                    .clickable {
                                        val index = filteredApps.indexOfFirst {
                                            it.label.firstOrNull()?.uppercaseChar() == letter
                                        }
                                        if (index >= 0) {
                                            coroutineScope.launch { listState.scrollToItem(index) }
                                        }
                                    }
                                    .padding(horizontal = 4.dp, vertical = 1.dp)
                            )
                        }
                    }
                }
            }
        }
    }

    selectedAppForOptions?.let { app ->
        val isFav = app.packageName in state.favoritePackages
        val isDistracting = app.packageName in state.distractingPackages
        val isMindful = app.packageName in state.mindfulPausePackages
        val currentBudget = state.dailyBudgetsMinutes[app.packageName] ?: 0

        AlertDialog(
            onDismissRequest = { selectedAppForOptions = null },
            containerColor = colors.surface,
            titleContentColor = colors.textPrimary,
            textContentColor = colors.textSecondary,
            title = {
                Text(text = app.label, style = MaterialTheme.typography.titleMedium)
            },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    MinimalToggleRow(
                        title = "Fixar na tela inicial",
                        subtitle = "Exibir na lista de favoritos (máx. 8)",
                        checked = isFav,
                        onCheckedChange = { onToggleFavorite(app.packageName) }
                    )
                    MinimalDivider()
                    MinimalToggleRow(
                        title = "App distrativo (Modo Foco)",
                        subtitle = "Bloqueia no perfil Trabalho, filtra avisos e ativa escala de cinza",
                        checked = isDistracting,
                        onCheckedChange = { onToggleDistracting(app.packageName) }
                    )
                    MinimalDivider()
                    MinimalToggleRow(
                        title = "Pausa Consciente",
                        subtitle = "Tela de respiração + limite de minutos por sessão",
                        checked = isMindful,
                        onCheckedChange = { onToggleMindfulPause(app.packageName) }
                    )
                    MinimalDivider()

                    Text(
                        text = "Orçamento diário (bloqueia pelo resto do dia ao atingir)",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textPrimary
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf(0, 10, 15, 20, 30, 45, 60).forEach { mins ->
                            MinimalChip(
                                text = if (mins == 0) "Sem limite" else "${mins}m/dia",
                                selected = currentBudget == mins,
                                onClick = { onSetDailyBudgetMinutes(app.packageName, mins) }
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Informações do app no sistema →",
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.textSecondary,
                        modifier = Modifier
                            .clickable {
                                selectedAppForOptions = null
                                PermissionUtils.openAppDetails(context, app.packageName)
                            }
                            .padding(vertical = 6.dp)
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { selectedAppForOptions = null }) {
                    Text("Fechar", color = colors.textPrimary)
                }
            }
        )
    }
}
