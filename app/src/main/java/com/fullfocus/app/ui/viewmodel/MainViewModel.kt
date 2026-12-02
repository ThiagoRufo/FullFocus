package com.fullfocus.app.ui.viewmodel

import android.app.Application
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.fullfocus.app.BlockerOverlayActivity
import com.fullfocus.app.FullFocusApplication
import com.fullfocus.app.data.DailyUsageSummary
import com.fullfocus.app.data.SessionTransitionEvent
import com.fullfocus.app.domain.FocusPolicyEngine
import com.fullfocus.app.domain.InterceptionDecision
import com.fullfocus.app.model.AudioPlaybackState
import com.fullfocus.app.model.FocusPhase
import com.fullfocus.app.model.FocusProfile
import com.fullfocus.app.model.FocusSchedule
import com.fullfocus.app.model.GrayscaleMode
import com.fullfocus.app.model.InstalledApp
import com.fullfocus.app.model.NotificationFilterMode
import com.fullfocus.app.model.PersistedState
import com.fullfocus.app.model.ShortFormBlockConfig
import com.fullfocus.app.model.SoundMixConfig
import com.fullfocus.app.model.SoundPreset
import com.fullfocus.app.model.ThemeMode
import com.fullfocus.app.service.FocusAudioService
import com.fullfocus.app.util.GrayscaleController
import com.fullfocus.app.util.PermissionUtils
import com.fullfocus.app.util.PermissionsHealth
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as FullFocusApplication
    val repository = app.focusRepository
    val appRepository = app.appRepository
    private val usageStatsRepository = app.usageStatsRepository

    val state: StateFlow<PersistedState> = repository.state
    val installedApps: StateFlow<List<InstalledApp>> = appRepository.installedApps
    val audioState: StateFlow<AudioPlaybackState> = FocusAudioService.playbackState

    private val _nowMs = MutableStateFlow(System.currentTimeMillis())
    val nowMs: StateFlow<Long> = _nowMs.asStateFlow()

    private val _batteryPercent = MutableStateFlow(100)
    val batteryPercent: StateFlow<Int> = _batteryPercent.asStateFlow()

    private val _permissionsHealth = MutableStateFlow(PermissionUtils.checkAll(application))
    val permissionsHealth: StateFlow<PermissionsHealth> = _permissionsHealth.asStateFlow()

    private val _usageSummary = MutableStateFlow(DailyUsageSummary(hasPermission = false))
    val usageSummary: StateFlow<DailyUsageSummary> = _usageSummary.asStateFlow()

    init {
        refreshAll()
        syncAudioPreferencesToIdleState()
        startClockTicker()
    }

    private fun syncAudioPreferencesToIdleState() {
        val current = repository.currentState
        if (!FocusAudioService.playbackState.value.isPlaying) {
            val presetName = current.soundPresets
                .firstOrNull { it.id == current.activeSoundPresetId }
                ?.name ?: "Mix Personalizado"
            FocusAudioService.updateParams(
                context = app,
                mix = current.activeSoundMix,
                presetId = current.activeSoundPresetId,
                presetName = presetName,
                durationMinutes = current.selectedSoundDurationMinutes,
                volume = current.soundVolume
            )
        }
    }

    private fun startClockTicker() {
        viewModelScope.launch {
            while (isActive) {
                val now = System.currentTimeMillis()
                _nowMs.value = now
                val transition = repository.checkAndAdvanceSession(now)
                if ((transition == SessionTransitionEvent.POMODORO_WORK_COMPLETED ||
                        transition == SessionTransitionEvent.FOCUS_COMPLETED) &&
                    repository.currentState.pomodoroChimeEnabled
                ) {
                    FocusAudioService.playZenChime()
                }
                repository.pruneExpiredGrants(now)
                if ((now / 1000L) % 30L == 0L) {
                    _batteryPercent.value = readBatteryPercent()
                    syncGrayscaleIfPermitted()
                }
                delay(1_000L)
            }
        }
    }

    fun refreshAll() {
        viewModelScope.launch {
            val apps = appRepository.refreshInstalledApps()
            repository.initializeDefaultsIfNeeded(apps)
            refreshPermissionsAndUsage()
            _batteryPercent.value = readBatteryPercent()
        }
    }

    fun refreshPermissionsAndUsage() {
        _permissionsHealth.value = PermissionUtils.checkAll(app)
        viewModelScope.launch {
            val current = repository.currentState
            _usageSummary.value = usageStatsRepository.loadTodayUsage(
                distractingPackages = current.distractingPackages,
                dailyBudgetsMinutes = current.dailyBudgetsMinutes
            )
        }
    }

    private fun readBatteryPercent(): Int {
        val intent = app.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = intent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = intent?.getIntExtra(BatteryManager.EXTRA_SCALE, -1) ?: -1
        return if (level >= 0 && scale > 0) (level * 100) / scale else 100
    }

    private fun syncGrayscaleIfPermitted() {
        if (!GrayscaleController.hasWriteSecureSettingsPermission(app)) return
        val desired = FocusPolicyEngine.shouldGrayscaleBeEnabled(
            foregroundPackage = app.packageName,
            state = repository.currentState
        )
        GrayscaleController.setGrayscaleEnabled(app, desired)
    }

    fun openAppRespectingPolicy(packageName: String) {
        val now = System.currentTimeMillis()
        repository.checkAndAdvanceSession(now)
        val current = repository.currentState
        val usageMap = _usageSummary.value.usageByPackageMs.ifEmpty {
            usageStatsRepository.queryTodayUsageMapSync()
        }

        when (val decision = FocusPolicyEngine.evaluateAppLaunch(packageName, current, now, todayUsageMsByPackage = usageMap)) {
            InterceptionDecision.Allow -> {
                appRepository.launchApp(packageName)
            }
            is InterceptionDecision.HardBlock -> {
                repository.recordBlockedAttempt()
                val intent = BlockerOverlayActivity.createHardBlockIntent(
                    context = app,
                    blockedPackage = packageName,
                    reasonTitle = decision.reasonTitle,
                    reasonSubtitle = decision.reasonSubtitle,
                    remainingMs = decision.remainingMs,
                    strictMode = decision.strictMode,
                    allowEmergencyChallenge = decision.allowEmergencyChallenge
                )
                app.startActivity(intent)
            }
            is InterceptionDecision.MindfulPause -> {
                if (decision.expiredPreviousGrant) {
                    repository.revokeTemporaryGrant(packageName)
                }
                val intent = BlockerOverlayActivity.createMindfulPauseIntent(
                    context = app,
                    targetPackage = packageName,
                    pauseSeconds = decision.pauseSeconds,
                    sessionExpired = decision.expiredPreviousGrant
                )
                app.startActivity(intent)
            }
        }
    }

    // --- Intentions ---
    fun addOrEditIntention(id: String?, text: String) = repository.upsertIntention(id, text)
    fun toggleIntentionDone(id: String) = repository.toggleIntentionDone(id)
    fun removeIntention(id: String) = repository.removeIntention(id)

    // --- App Rules & Daily Budgets ---
    fun toggleFavorite(pkg: String) = repository.toggleFavorite(pkg)
    fun toggleDistracting(pkg: String) {
        repository.toggleDistracting(pkg)
        refreshPermissionsAndUsage()
    }
    fun toggleMindfulPause(pkg: String) = repository.toggleMindfulPause(pkg)
    fun setMindfulPauseSeconds(seconds: Int) = repository.setMindfulPauseSeconds(seconds)
    fun setDailyBudgetMinutes(pkg: String, minutes: Int) {
        repository.setDailyBudgetMinutes(pkg, minutes)
        refreshPermissionsAndUsage()
    }

    // --- Surgical Short-Form Blocker & Grayscale ---
    fun updateShortFormConfig(transform: (ShortFormBlockConfig) -> ShortFormBlockConfig) {
        repository.updateShortFormConfig(transform)
    }

    fun setGrayscaleMode(mode: GrayscaleMode) {
        repository.setGrayscaleMode(mode)
        if (GrayscaleController.hasWriteSecureSettingsPermission(app)) {
            val desired = FocusPolicyEngine.shouldGrayscaleBeEnabled(app.packageName, repository.currentState)
            GrayscaleController.setGrayscaleEnabled(app, desired)
        }
    }

    fun toggleGrayscalePreviewNow(): Boolean {
        val current = GrayscaleController.isGrayscaleCurrentlyEnabled(app)
        return GrayscaleController.setGrayscaleEnabled(app, !current)
    }

    // --- Focus Profiles ---
    fun selectFocusProfile(profileId: String) = repository.selectFocusProfile(profileId)
    fun saveFocusProfile(profile: FocusProfile) = repository.saveFocusProfile(profile)
    fun deleteFocusProfile(profileId: String) = repository.deleteFocusProfile(profileId)

    // --- Focus & Pomodoro ---
    fun startFocus(
        isPomodoro: Boolean,
        profileId: String,
        durationMinutes: Int,
        breakMinutes: Int,
        strictMode: Boolean,
        blockSettingsInStrict: Boolean,
        allowEmergencyChallenge: Boolean,
        autoPlayAudio: Boolean
    ) {
        repository.startFocusSession(
            phase = if (isPomodoro) FocusPhase.POMODORO_WORK else FocusPhase.FOCUS,
            profileId = profileId,
            durationMinutes = durationMinutes,
            breakDurationMinutes = breakMinutes,
            strictMode = strictMode,
            blockSettingsInStrictMode = blockSettingsInStrict,
            allowEmergencyChallenge = allowEmergencyChallenge,
            autoPlayAudio = autoPlayAudio
        )
        syncGrayscaleIfPermitted()

        if (autoPlayAudio && !audioState.value.isPlaying) {
            val s = repository.currentState
            val profile = FocusPolicyEngine.resolveProfile(s, profileId)
            val preferredPreset = profile?.defaultSoundPresetId?.let { pid ->
                s.soundPresets.firstOrNull { it.id == pid }
            }
            val mix = preferredPreset?.mix ?: s.activeSoundMix
            val presetId = preferredPreset?.id ?: s.activeSoundPresetId
            val presetName = preferredPreset?.name
                ?: s.soundPresets.firstOrNull { it.id == s.activeSoundPresetId }?.name
                ?: "Mix Personalizado"

            FocusAudioService.start(
                context = app,
                mix = mix,
                presetId = presetId,
                presetName = presetName,
                durationMinutes = durationMinutes,
                volume = s.soundVolume
            )
        }
    }

    fun stopFocus(forceEmergency: Boolean = false) {
        repository.stopFocusSession(forceEmergency = forceEmergency)
        syncGrayscaleIfPermitted()
    }

    fun updateStrictPreferences(
        blockSettingsInStrictMode: Boolean? = null,
        allowEmergencyChallenge: Boolean? = null,
        autoPlayAudio: Boolean? = null
    ) {
        repository.updateStrictPreferences(blockSettingsInStrictMode, allowEmergencyChallenge, autoPlayAudio)
    }

    fun setPomodoroChimeEnabled(enabled: Boolean) = repository.setPomodoroChimeEnabled(enabled)
    fun testZenChime() = FocusAudioService.playZenChime()

    // --- Schedules ---
    fun toggleSchedule(scheduleId: String) = repository.toggleScheduleEnabled(scheduleId)
    fun saveSchedule(schedule: FocusSchedule) = repository.saveSchedule(schedule)
    fun deleteSchedule(scheduleId: String) = repository.deleteSchedule(scheduleId)

    // --- Audio Mixer & Presets ---
    fun selectSoundPreset(preset: SoundPreset) {
        val current = audioState.value
        repository.saveAudioState(mix = preset.mix, presetId = preset.id)
        FocusAudioService.updateParams(
            context = app,
            mix = preset.mix,
            presetId = preset.id,
            presetName = preset.name,
            durationMinutes = current.durationMinutes,
            volume = current.masterVolume
        )
    }

    fun updateSoundMix(mix: SoundMixConfig) {
        val current = audioState.value
        repository.saveAudioState(mix = mix, presetId = "custom_live")
        FocusAudioService.updateParams(
            context = app,
            mix = mix,
            presetId = "custom_live",
            presetName = "Mix Personalizado",
            durationMinutes = current.durationMinutes,
            volume = current.masterVolume
        )
    }

    fun saveCurrentMixAsPreset(name: String) {
        val current = audioState.value
        val saved = repository.saveCustomSoundPreset(name, current.mix)
        FocusAudioService.updateParams(
            context = app,
            mix = saved.mix,
            presetId = saved.id,
            presetName = saved.name,
            durationMinutes = current.durationMinutes,
            volume = current.masterVolume
        )
    }

    fun deleteCustomSoundPreset(presetId: String) {
        repository.deleteCustomSoundPreset(presetId)
    }

    fun selectSoundDuration(minutes: Int) {
        val current = audioState.value
        repository.saveAudioState(durationMinutes = minutes)
        FocusAudioService.updateParams(
            context = app,
            mix = current.mix,
            presetId = current.activePresetId,
            presetName = current.activePresetName,
            durationMinutes = minutes,
            volume = current.masterVolume
        )
    }

    fun updateSoundVolume(volume: Float) {
        val current = audioState.value
        repository.saveAudioState(volume = volume)
        FocusAudioService.updateParams(
            context = app,
            mix = current.mix,
            presetId = current.activePresetId,
            presetName = current.activePresetName,
            durationMinutes = current.durationMinutes,
            volume = volume
        )
    }

    fun toggleAudioPlayback() {
        val current = audioState.value
        if (current.isPlaying) {
            FocusAudioService.stop(app)
        } else {
            FocusAudioService.start(
                context = app,
                mix = current.mix,
                presetId = current.activePresetId,
                presetName = current.activePresetName,
                durationMinutes = current.durationMinutes,
                volume = current.masterVolume
            )
        }
    }

    // --- Notifications & Theme ---
    fun setNotificationFilterMode(mode: NotificationFilterMode) = repository.setNotificationFilterMode(mode)
    fun dismissNotification(id: String) = repository.dismissFilteredNotification(id)
    fun clearAllNotifications() = repository.clearAllFilteredNotifications()
    fun setThemeMode(mode: ThemeMode) = repository.setThemeMode(mode)
}
