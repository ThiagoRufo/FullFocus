package com.fullfocus.app.service

import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.fullfocus.app.data.FullFocusRepository
import com.fullfocus.app.domain.FocusPolicyEngine
import com.fullfocus.app.model.FocusPhase

/**
 * Android Quick Settings Tile allowing 1-tap toggle of the selected Focus Profile
 * directly from the system notification shade.
 */
class FocusQuickTileService : TileService() {

    override fun onStartListening() {
        super.onStartListening()
        refreshTile()
    }

    override fun onClick() {
        super.onClick()
        val repo = FullFocusRepository.getInstance(applicationContext)
        val now = System.currentTimeMillis()
        repo.checkAndAdvanceSession(now)
        val state = repo.currentState

        val isActive = state.focusSession.isActive && state.focusSession.endTimeMs > now
        if (isActive) {
            if (!state.focusSession.strictMode) {
                repo.stopFocusSession(forceEmergency = false)
            }
        } else {
            val profile = FocusPolicyEngine.resolveProfile(state, state.selectedProfileId)
            val duration = profile?.defaultDurationMinutes?.coerceAtLeast(15)
                ?: state.focusSession.workDurationMinutes.coerceAtLeast(25)

            repo.startFocusSession(
                phase = FocusPhase.FOCUS,
                profileId = profile?.id ?: state.selectedProfileId,
                durationMinutes = duration,
                breakDurationMinutes = state.focusSession.breakDurationMinutes,
                strictMode = profile?.defaultStrictMode ?: state.focusSession.strictMode,
                blockSettingsInStrictMode = state.focusSession.blockSettingsInStrictMode,
                allowEmergencyChallenge = state.focusSession.allowEmergencyChallenge,
                autoPlayAudio = state.focusSession.autoPlayAudio
            )
            if (state.focusSession.autoPlayAudio) {
                val preset = state.soundPresets.firstOrNull { it.id == (profile?.defaultSoundPresetId ?: state.activeSoundPresetId) }
                FocusAudioService.start(
                    context = applicationContext,
                    mix = preset?.mix ?: state.activeSoundMix,
                    presetId = preset?.id ?: state.activeSoundPresetId,
                    presetName = preset?.name ?: "Mix de Foco",
                    durationMinutes = duration,
                    volume = state.soundVolume
                )
            }
        }
        refreshTile()
    }

    private fun refreshTile() {
        val tile = qsTile ?: return
        val repo = FullFocusRepository.getInstance(applicationContext)
        val now = System.currentTimeMillis()
        val state = repo.currentState
        val blocking = FocusPolicyEngine.isFocusCurrentlyBlocking(state, now)
        val activeProfile = FocusPolicyEngine.activeFocusProfile(state, now)

        tile.state = if (blocking) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        tile.label = activeProfile?.let { "Foco · ${it.name}" } ?: "FullFocus"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            tile.subtitle = when {
                state.focusSession.isActive && state.focusSession.endTimeMs > now -> {
                    val rem = FocusPolicyEngine.formatDurationMs(state.focusSession.endTimeMs - now)
                    if (state.focusSession.strictMode) "$rem · Estrito" else rem
                }
                blocking -> "Agendamento ativo"
                else -> "Tocar para focar"
            }
        }
        tile.updateTile()
    }
}
