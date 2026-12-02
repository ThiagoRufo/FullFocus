package com.fullfocus.app.ui.screens

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.fullfocus.app.domain.FocusPolicyEngine
import com.fullfocus.app.model.DailyIntention
import com.fullfocus.app.ui.components.MinimalCard
import com.fullfocus.app.ui.components.MinimalOutlinedButton
import com.fullfocus.app.ui.components.MinimalPrimaryButton
import com.fullfocus.app.ui.theme.LocalFullFocusColors
import kotlinx.coroutines.delay

@Composable
fun HardBlockOverlayScreen(
    appName: String,
    reasonTitle: String,
    reasonSubtitle: String,
    initialRemainingMs: Long,
    strictMode: Boolean,
    allowEmergencyChallenge: Boolean,
    todayIntentions: List<DailyIntention>,
    onReturnToFocus: () -> Unit,
    onEmergencyUnlock: () -> Unit
) {
    val colors = LocalFullFocusColors.current
    var remainingMs by remember { mutableLongStateOf(initialRemainingMs) }
    var showEmergencyDialog by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        while (remainingMs > 0L) {
            delay(1_000L)
            remainingMs = (remainingMs - 1_000L).coerceAtLeast(0L)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 28.dp, vertical = 24.dp),
        verticalArrangement = Arrangement.SpaceBetween,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = reasonTitle.uppercase(),
            style = MaterialTheme.typography.labelMedium,
            color = colors.textMuted
        )

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = appName,
                style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Light),
                color = colors.textSecondary,
                textAlign = TextAlign.Center
            )

            Text(
                text = "Bloqueado pelo seu foco",
                style = MaterialTheme.typography.headlineMedium,
                color = colors.textPrimary,
                textAlign = TextAlign.Center
            )

            Text(
                text = reasonSubtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textSecondary,
                textAlign = TextAlign.Center
            )

            if (remainingMs > 0L) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = FocusPolicyEngine.formatDurationMs(remainingMs),
                    style = MaterialTheme.typography.displayMedium,
                    color = colors.textPrimary
                )
                Text(
                    text = if (strictMode) "restantes · Modo Estrito" else "restantes",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.textMuted
                )
            }

            if (todayIntentions.isNotEmpty()) {
                Spacer(modifier = Modifier.height(10.dp))
                IntentionsReminderCard(intentions = todayIntentions)
            }
        }

        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            MinimalPrimaryButton(
                text = "Voltar ao Foco",
                onClick = onReturnToFocus,
                modifier = Modifier.fillMaxWidth()
            )
            if (strictMode && allowEmergencyChallenge) {
                MinimalOutlinedButton(
                    text = "Saída de emergência (desafio)",
                    onClick = { showEmergencyDialog = true },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }

    if (showEmergencyDialog) {
        StrictModeEmergencyDialog(
            onDismiss = { showEmergencyDialog = false },
            onConfirmedExit = {
                showEmergencyDialog = false
                onEmergencyUnlock()
            }
        )
    }
}

@Composable
fun MindfulPauseOverlayScreen(
    appName: String,
    pauseSeconds: Int,
    sessionExpired: Boolean,
    todayIntentions: List<DailyIntention>,
    onTurnBackToFocus: () -> Unit,
    onContinueForMinutes: (Int) -> Unit
) {
    val colors = LocalFullFocusColors.current
    var secondsLeft by remember { mutableIntStateOf(pauseSeconds.coerceAtLeast(3)) }

    LaunchedEffect(Unit) {
        while (secondsLeft > 0) {
            delay(1_000L)
            secondsLeft--
        }
    }

    val infiniteTransition = rememberInfiniteTransition(label = "breath")
    val breathScale by infiniteTransition.animateFloat(
        initialValue = 0.62f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "breathScale"
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 28.dp, vertical = 24.dp),
        verticalArrangement = Arrangement.SpaceBetween,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = if (sessionExpired) "TEMPO DE SESSÃO ENCERRADO" else "PAUSA CONSCIENTE",
            style = MaterialTheme.typography.labelMedium,
            color = colors.textMuted
        )

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Breathing monochrome ring
            Box(
                modifier = Modifier.size(140.dp),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val outerRadius = (size.minDimension / 2f) * breathScale
                    drawCircle(
                        color = colors.border,
                        radius = size.minDimension / 2f,
                        style = Stroke(width = 1.5f)
                    )
                    drawCircle(
                        color = colors.accent.copy(alpha = 0.85f),
                        radius = outerRadius,
                        style = Stroke(width = 2.5f)
                    )
                }
                Text(
                    text = if (secondsLeft > 0) "$secondsLeft" else "○",
                    style = MaterialTheme.typography.displayMedium,
                    color = colors.textPrimary
                )
            }

            Text(
                text = if (sessionExpired) {
                    "Seu tempo no $appName acabou."
                } else {
                    "Respire fundo. Você precisa mesmo abrir $appName agora?"
                },
                style = MaterialTheme.typography.headlineMedium,
                color = colors.textPrimary,
                textAlign = TextAlign.Center
            )

            if (todayIntentions.isNotEmpty()) {
                IntentionsReminderCard(intentions = todayIntentions)
            }
        }

        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            MinimalPrimaryButton(
                text = "Fechar e voltar ao foco",
                onClick = onTurnBackToFocus,
                modifier = Modifier.fillMaxWidth()
            )

            if (secondsLeft > 0) {
                Text(
                    text = "Aguarde ${secondsLeft}s para escolher um limite de uso...",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.textMuted
                )
            } else {
                Text(
                    text = "Ou abrir com limite de tempo:",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.textSecondary
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(3, 5, 10, 15).forEach { mins ->
                        MinimalOutlinedButton(
                            text = "${mins}m",
                            onClick = { onContinueForMinutes(mins) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun IntentionsReminderCard(intentions: List<DailyIntention>) {
    val colors = LocalFullFocusColors.current
    val pending = intentions.filterNot { it.isDone }.ifEmpty { intentions }
    MinimalCard {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = "SUAS PRIORIDADES DE HOJE",
                style = MaterialTheme.typography.labelSmall,
                color = colors.textMuted
            )
            pending.take(3).forEach { item ->
                Text(
                    text = "${if (item.isDone) "●" else "○"}  ${item.text}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (item.isDone) colors.textMuted else colors.textPrimary
                )
            }
        }
    }
}
