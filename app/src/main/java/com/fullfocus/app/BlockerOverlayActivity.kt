package com.fullfocus.app

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.fullfocus.app.data.AppRepository
import com.fullfocus.app.data.FullFocusRepository
import com.fullfocus.app.ui.screens.HardBlockOverlayScreen
import com.fullfocus.app.ui.screens.MindfulPauseOverlayScreen
import com.fullfocus.app.ui.theme.FullFocusTheme

class BlockerOverlayActivity : ComponentActivity() {

    private lateinit var repository: FullFocusRepository
    private lateinit var appRepository: AppRepository

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        repository = FullFocusRepository.getInstance(applicationContext)
        appRepository = AppRepository(applicationContext)

        // Pressing Back always returns calmly to FullFocus Home rather than leaking back to the blocked app
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                returnToLauncherHome()
            }
        })

        renderFromIntent(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        renderFromIntent(intent)
    }

    private fun renderFromIntent(intent: Intent) {
        val mode = intent.getStringExtra(EXTRA_MODE) ?: MODE_HARD_BLOCK
        val targetPackage = intent.getStringExtra(EXTRA_PACKAGE).orEmpty()
        val appName = if (targetPackage.isNotBlank()) appRepository.getAppLabel(targetPackage) else "Aplicativo"
        val currentState = repository.currentState
        val todayIntentions = repository.getTodayIntentions()

        setContent {
            FullFocusTheme(themeMode = currentState.themeMode) {
                if (mode == MODE_MINDFUL_PAUSE) {
                    val pauseSeconds = intent.getIntExtra(EXTRA_PAUSE_SECONDS, currentState.mindfulPauseSeconds)
                    val sessionExpired = intent.getBooleanExtra(EXTRA_SESSION_EXPIRED, false)
                    MindfulPauseOverlayScreen(
                        appName = appName,
                        pauseSeconds = pauseSeconds,
                        sessionExpired = sessionExpired,
                        todayIntentions = todayIntentions,
                        onTurnBackToFocus = {
                            repository.recordMindfulTurnBack()
                            returnToLauncherHome()
                        },
                        onContinueForMinutes = { minutes ->
                            if (targetPackage.isNotBlank()) {
                                repository.grantTemporarySession(targetPackage, minutes)
                                appRepository.launchApp(targetPackage)
                            }
                            finish()
                        }
                    )
                } else {
                    val reasonTitle = intent.getStringExtra(EXTRA_REASON_TITLE) ?: "Modo Foco Ativo"
                    val reasonSubtitle = intent.getStringExtra(EXTRA_REASON_SUBTITLE)
                        ?: "Este aplicativo está bloqueado durante sua sessão de foco."
                    val remainingMs = intent.getLongExtra(EXTRA_REMAINING_MS, 0L)
                    val strictMode = intent.getBooleanExtra(EXTRA_STRICT_MODE, false)
                    val allowChallenge = intent.getBooleanExtra(EXTRA_ALLOW_CHALLENGE, true)

                    HardBlockOverlayScreen(
                        appName = appName,
                        reasonTitle = reasonTitle,
                        reasonSubtitle = reasonSubtitle,
                        initialRemainingMs = remainingMs,
                        strictMode = strictMode,
                        allowEmergencyChallenge = allowChallenge,
                        todayIntentions = todayIntentions,
                        onReturnToFocus = { returnToLauncherHome() },
                        onEmergencyUnlock = {
                            repository.stopFocusSession(forceEmergency = true)
                            if (targetPackage.isNotBlank()) {
                                appRepository.launchApp(targetPackage)
                            }
                            finish()
                        }
                    )
                }
            }
        }
    }

    private fun returnToLauncherHome() {
        val homeIntent = Intent(this, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        }
        startActivity(homeIntent)
        finish()
    }

    companion object {
        private const val EXTRA_MODE = "extra_mode"
        private const val EXTRA_PACKAGE = "extra_package"
        private const val EXTRA_REASON_TITLE = "extra_reason_title"
        private const val EXTRA_REASON_SUBTITLE = "extra_reason_subtitle"
        private const val EXTRA_REMAINING_MS = "extra_remaining_ms"
        private const val EXTRA_STRICT_MODE = "extra_strict_mode"
        private const val EXTRA_ALLOW_CHALLENGE = "extra_allow_challenge"
        private const val EXTRA_PAUSE_SECONDS = "extra_pause_seconds"
        private const val EXTRA_SESSION_EXPIRED = "extra_session_expired"

        private const val MODE_HARD_BLOCK = "hard_block"
        private const val MODE_MINDFUL_PAUSE = "mindful_pause"

        fun createHardBlockIntent(
            context: Context,
            blockedPackage: String,
            reasonTitle: String,
            reasonSubtitle: String,
            remainingMs: Long,
            strictMode: Boolean,
            allowEmergencyChallenge: Boolean
        ): Intent = Intent(context, BlockerOverlayActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            putExtra(EXTRA_MODE, MODE_HARD_BLOCK)
            putExtra(EXTRA_PACKAGE, blockedPackage)
            putExtra(EXTRA_REASON_TITLE, reasonTitle)
            putExtra(EXTRA_REASON_SUBTITLE, reasonSubtitle)
            putExtra(EXTRA_REMAINING_MS, remainingMs)
            putExtra(EXTRA_STRICT_MODE, strictMode)
            putExtra(EXTRA_ALLOW_CHALLENGE, allowEmergencyChallenge)
        }

        fun createMindfulPauseIntent(
            context: Context,
            targetPackage: String,
            pauseSeconds: Int,
            sessionExpired: Boolean
        ): Intent = Intent(context, BlockerOverlayActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            putExtra(EXTRA_MODE, MODE_MINDFUL_PAUSE)
            putExtra(EXTRA_PACKAGE, targetPackage)
            putExtra(EXTRA_PAUSE_SECONDS, pauseSeconds)
            putExtra(EXTRA_SESSION_EXPIRED, sessionExpired)
        }
    }
}
