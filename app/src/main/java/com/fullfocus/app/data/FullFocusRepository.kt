package com.fullfocus.app.data

import android.content.Context
import android.content.SharedPreferences
import com.fullfocus.app.domain.FocusPolicyEngine
import com.fullfocus.app.model.DailyIntention
import com.fullfocus.app.model.DailyStatsRecord
import com.fullfocus.app.model.FilteredNotificationItem
import com.fullfocus.app.model.FocusPhase
import com.fullfocus.app.model.FocusProfile
import com.fullfocus.app.model.FocusSchedule
import com.fullfocus.app.model.FocusSessionState
import com.fullfocus.app.model.GrayscaleMode
import com.fullfocus.app.model.InstalledApp
import com.fullfocus.app.model.NotificationFilterMode
import com.fullfocus.app.model.PersistedState
import com.fullfocus.app.model.ShortFormBlockConfig
import com.fullfocus.app.model.SoundMixConfig
import com.fullfocus.app.model.SoundPreset
import com.fullfocus.app.model.ThemeMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.util.UUID

enum class SessionTransitionEvent {
    NONE,
    FOCUS_COMPLETED,
    POMODORO_WORK_COMPLETED,
    POMODORO_BREAK_COMPLETED
}

class FullFocusRepository private constructor(context: Context) {

    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private val lock = Any()
    private val _state = MutableStateFlow(loadState())
    val state: StateFlow<PersistedState> = _state.asStateFlow()

    val currentState: PersistedState
        get() = _state.value

    private fun loadState(): PersistedState {
        val raw = prefs.getString(KEY_STATE, null) ?: return PersistedState()
        return runCatching { json.decodeFromString<PersistedState>(raw) }
            .getOrElse { PersistedState() }
    }

    private fun updateState(transform: (PersistedState) -> PersistedState) {
        synchronized(lock) {
            val updated = transform(_state.value)
            _state.value = updated
            val serialized = json.encodeToString(updated)
            prefs.edit().putString(KEY_STATE, serialized).apply()
        }
    }

    fun initializeDefaultsIfNeeded(installedApps: List<InstalledApp>) {
        if (_state.value.initializedDefaults || installedApps.isEmpty()) return

        val installedPackages = installedApps.map { it.packageName }.toSet()
        val detectedDistracting = installedPackages.intersect(PersistedState.knownDistractingPackages)
        val detectedStudyApps = installedPackages.intersect(PersistedState.knownStudyAppPackages)

        val preferredFavoriteCandidates = listOf(
            "com.google.android.dialer",
            "com.samsung.android.dialer",
            "com.android.dialer",
            "com.whatsapp",
            "com.google.android.apps.messaging",
            "com.google.android.calendar",
            "com.google.android.keep",
            "com.android.camera",
            "com.google.android.GoogleCamera",
            "com.sec.android.app.camera",
            "com.android.chrome"
        )
        val defaultFavorites = preferredFavoriteCandidates
            .filter { it in installedPackages && it !in detectedDistracting }
            .distinct()
            .take(5)
            .ifEmpty {
                installedApps
                    .filter { it.packageName !in detectedDistracting }
                    .take(4)
                    .map { it.packageName }
            }

        val today = FocusPolicyEngine.todayDateKey()
        val starterIntentions = listOf(
            DailyIntention(id = "intent_1", text = "Definir prioridade #1 do dia", isDone = false, dateKey = today),
            DailyIntention(id = "intent_2", text = "Fazer um bloco de foco sem distrações", isDone = false, dateKey = today)
        )

        updateState { current ->
            if (current.initializedDefaults) current
            else current.copy(
                favoritePackages = defaultFavorites,
                distractingPackages = detectedDistracting,
                mindfulPausePackages = detectedDistracting,
                focusProfiles = PersistedState.defaultProfiles(
                    distractingPackages = detectedDistracting,
                    studyAllowedPackages = detectedStudyApps
                ),
                dailyIntentions = current.dailyIntentions.ifEmpty { starterIntentions },
                initializedDefaults = true
            )
        }
    }

    fun setThemeMode(mode: ThemeMode) {
        updateState { it.copy(themeMode = mode) }
    }

    // --- Top 3 Daily Intentions ---

    fun getTodayIntentions(): List<DailyIntention> {
        val today = FocusPolicyEngine.todayDateKey()
        return _state.value.dailyIntentions.filter { it.dateKey == today || it.dateKey.isBlank() }.take(3)
    }

    fun upsertIntention(id: String?, text: String) {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return
        val today = FocusPolicyEngine.todayDateKey()
        updateState { current ->
            val todayList = current.dailyIntentions
                .filter { it.dateKey == today || it.dateKey.isBlank() }
                .toMutableList()
            if (id != null) {
                val idx = todayList.indexOfFirst { it.id == id }
                if (idx >= 0) {
                    todayList[idx] = todayList[idx].copy(text = trimmed, dateKey = today)
                }
            } else if (todayList.size < 3) {
                todayList.add(DailyIntention(id = UUID.randomUUID().toString(), text = trimmed, dateKey = today))
            }
            current.copy(dailyIntentions = todayList)
        }
    }

    fun toggleIntentionDone(id: String) {
        val today = FocusPolicyEngine.todayDateKey()
        updateState { current ->
            var becameDone = false
            val updatedList = current.dailyIntentions.map { item ->
                if (item.id == id) {
                    becameDone = !item.isDone
                    item.copy(isDone = !item.isDone, dateKey = today)
                } else item
            }
            val stats = current.dailyStatsHistory[today] ?: DailyStatsRecord(today)
            val newCompleted = (stats.completedIntentions + if (becameDone) 1 else -1).coerceAtLeast(0)
            current.copy(
                dailyIntentions = updatedList,
                dailyStatsHistory = current.dailyStatsHistory + (today to stats.copy(completedIntentions = newCompleted))
            )
        }
    }

    fun removeIntention(id: String) {
        updateState { current ->
            current.copy(dailyIntentions = current.dailyIntentions.filterNot { it.id == id })
        }
    }

    // --- App Rules (Favorites, Distracting, Mindful Pause, Daily Budgets) ---

    fun toggleFavorite(packageName: String) {
        updateState { current ->
            val updated = if (packageName in current.favoritePackages) {
                current.favoritePackages - packageName
            } else {
                (current.favoritePackages + packageName).take(8)
            }
            current.copy(favoritePackages = updated)
        }
    }

    fun toggleDistracting(packageName: String) {
        updateState { current ->
            val updated = if (packageName in current.distractingPackages) {
                current.distractingPackages - packageName
            } else {
                current.distractingPackages + packageName
            }
            // Keep default "work" blocklist profile synced if user hasn't cleared it
            val updatedProfiles = current.focusProfiles.map { profile ->
                if (profile.id == "work" && profile.mode == com.fullfocus.app.model.FocusProfileMode.BLOCKLIST) {
                    val nextPkgs = if (packageName in updated) profile.packages + packageName else profile.packages - packageName
                    profile.copy(packages = nextPkgs)
                } else profile
            }
            current.copy(distractingPackages = updated, focusProfiles = updatedProfiles)
        }
    }

    fun toggleMindfulPause(packageName: String) {
        updateState { current ->
            val updated = if (packageName in current.mindfulPausePackages) {
                current.mindfulPausePackages - packageName
            } else {
                current.mindfulPausePackages + packageName
            }
            current.copy(mindfulPausePackages = updated)
        }
    }

    fun setMindfulPauseSeconds(seconds: Int) {
        updateState { it.copy(mindfulPauseSeconds = seconds.coerceIn(3, 30)) }
    }

    fun setDailyBudgetMinutes(packageName: String, minutes: Int) {
        updateState { current ->
            val next = if (minutes <= 0) {
                current.dailyBudgetsMinutes - packageName
            } else {
                current.dailyBudgetsMinutes + (packageName to minutes.coerceIn(1, 360))
            }
            current.copy(dailyBudgetsMinutes = next)
        }
    }

    fun grantTemporarySession(packageName: String, minutes: Int) {
        val expiry = System.currentTimeMillis() + minutes * 60_000L
        updateState { current ->
            current.copy(temporaryGrants = current.temporaryGrants + (packageName to expiry))
        }
    }

    fun revokeTemporaryGrant(packageName: String) {
        updateState { current ->
            current.copy(temporaryGrants = current.temporaryGrants - packageName)
        }
    }

    fun pruneExpiredGrants(nowMs: Long = System.currentTimeMillis()) {
        val activeGrants = _state.value.temporaryGrants.filterValues { it > nowMs }
        if (activeGrants.size != _state.value.temporaryGrants.size) {
            updateState { it.copy(temporaryGrants = activeGrants) }
        }
    }

    // --- Surgical Short-Form Blocker & Grayscale ---

    fun updateShortFormConfig(transform: (ShortFormBlockConfig) -> ShortFormBlockConfig) {
        updateState { current -> current.copy(shortFormConfig = transform(current.shortFormConfig)) }
    }

    fun setGrayscaleMode(mode: GrayscaleMode) {
        updateState { it.copy(grayscaleMode = mode) }
    }

    // --- Focus Profiles ---

    fun selectFocusProfile(profileId: String) {
        updateState { current ->
            if (current.focusProfiles.any { it.id == profileId }) {
                current.copy(selectedProfileId = profileId)
            } else current
        }
    }

    fun saveFocusProfile(profile: FocusProfile) {
        updateState { current ->
            val exists = current.focusProfiles.any { it.id == profile.id }
            val updated = if (exists) {
                current.focusProfiles.map { if (it.id == profile.id) profile else it }
            } else {
                current.focusProfiles + profile
            }
            current.copy(focusProfiles = updated)
        }
    }

    fun deleteFocusProfile(profileId: String) {
        updateState { current ->
            if (current.focusProfiles.size <= 1) return@updateState current
            val remaining = current.focusProfiles.filterNot { it.id == profileId }
            val nextSelected = if (current.selectedProfileId == profileId) remaining.first().id else current.selectedProfileId
            current.copy(
                focusProfiles = remaining,
                selectedProfileId = nextSelected
            )
        }
    }

    // --- Focus & Pomodoro Sessions ---

    fun startFocusSession(
        phase: FocusPhase,
        profileId: String,
        durationMinutes: Int,
        breakDurationMinutes: Int = 5,
        strictMode: Boolean,
        blockSettingsInStrictMode: Boolean,
        allowEmergencyChallenge: Boolean,
        autoPlayAudio: Boolean
    ) {
        val now = System.currentTimeMillis()
        val end = now + durationMinutes * 60_000L
        updateState { current ->
            current.copy(
                selectedProfileId = profileId,
                focusSession = FocusSessionState(
                    phase = phase,
                    profileId = profileId,
                    startTimeMs = now,
                    endTimeMs = end,
                    workDurationMinutes = if (phase == FocusPhase.POMODORO_WORK) durationMinutes else current.focusSession.workDurationMinutes,
                    breakDurationMinutes = breakDurationMinutes,
                    completedPomodoros = current.focusSession.completedPomodoros,
                    strictMode = strictMode,
                    blockSettingsInStrictMode = blockSettingsInStrictMode,
                    allowEmergencyChallenge = allowEmergencyChallenge,
                    autoPlayAudio = autoPlayAudio
                )
            )
        }
    }

    fun updateStrictPreferences(
        blockSettingsInStrictMode: Boolean? = null,
        allowEmergencyChallenge: Boolean? = null,
        autoPlayAudio: Boolean? = null
    ) {
        updateState { current ->
            val s = current.focusSession
            current.copy(
                focusSession = s.copy(
                    blockSettingsInStrictMode = blockSettingsInStrictMode ?: s.blockSettingsInStrictMode,
                    allowEmergencyChallenge = allowEmergencyChallenge ?: s.allowEmergencyChallenge,
                    autoPlayAudio = autoPlayAudio ?: s.autoPlayAudio
                )
            )
        }
    }

    fun setPomodoroChimeEnabled(enabled: Boolean) {
        updateState { it.copy(pomodoroChimeEnabled = enabled) }
    }

    fun checkAndAdvanceSession(nowMs: Long = System.currentTimeMillis()): SessionTransitionEvent {
        val session = _state.value.focusSession
        if (!session.isRunningAnyPhase || session.endTimeMs > nowMs) return SessionTransitionEvent.NONE

        val elapsedMinutes = ((session.endTimeMs - session.startTimeMs) / 60_000L).toInt().coerceAtLeast(1)
        return when (session.phase) {
            FocusPhase.FOCUS -> {
                recordFocusMinutes(elapsedMinutes)
                updateState { current ->
                    current.copy(focusSession = current.focusSession.copy(phase = FocusPhase.IDLE, startTimeMs = 0L, endTimeMs = 0L))
                }
                SessionTransitionEvent.FOCUS_COMPLETED
            }
            FocusPhase.POMODORO_WORK -> {
                recordFocusMinutes(elapsedMinutes)
                val breakEnd = nowMs + session.breakDurationMinutes * 60_000L
                updateState { current ->
                    current.copy(
                        focusSession = current.focusSession.copy(
                            phase = FocusPhase.POMODORO_BREAK,
                            startTimeMs = nowMs,
                            endTimeMs = breakEnd,
                            completedPomodoros = current.focusSession.completedPomodoros + 1
                        )
                    )
                }
                SessionTransitionEvent.POMODORO_WORK_COMPLETED
            }
            FocusPhase.POMODORO_BREAK -> {
                updateState { current ->
                    current.copy(focusSession = current.focusSession.copy(phase = FocusPhase.IDLE, startTimeMs = 0L, endTimeMs = 0L))
                }
                SessionTransitionEvent.POMODORO_BREAK_COMPLETED
            }
            FocusPhase.IDLE -> SessionTransitionEvent.NONE
        }
    }

    fun stopFocusSession(forceEmergency: Boolean = false) {
        val session = _state.value.focusSession
        if (!session.isRunningAnyPhase) return
        if (session.strictMode && session.isActive && !forceEmergency) return

        val now = System.currentTimeMillis()
        if (session.isActive && session.startTimeMs > 0L) {
            val minutesFocused = ((now - session.startTimeMs) / 60_000L).toInt()
            if (minutesFocused > 0) {
                recordFocusMinutes(minutesFocused)
            }
        }
        updateState { current ->
            current.copy(
                focusSession = current.focusSession.copy(
                    phase = FocusPhase.IDLE,
                    startTimeMs = 0L,
                    endTimeMs = 0L
                )
            )
        }
    }

    // --- Schedules ---

    fun toggleScheduleEnabled(scheduleId: String) {
        updateState { current ->
            current.copy(
                schedules = current.schedules.map {
                    if (it.id == scheduleId) it.copy(enabled = !it.enabled) else it
                }
            )
        }
    }

    fun saveSchedule(schedule: FocusSchedule) {
        updateState { current ->
            val exists = current.schedules.any { it.id == schedule.id }
            val updated = if (exists) {
                current.schedules.map { if (it.id == schedule.id) schedule else it }
            } else {
                current.schedules + schedule
            }
            current.copy(schedules = updated)
        }
    }

    fun deleteSchedule(scheduleId: String) {
        updateState { current ->
            current.copy(schedules = current.schedules.filterNot { it.id == scheduleId })
        }
    }

    // --- Notification Filter Digest ---

    fun setNotificationFilterMode(mode: NotificationFilterMode) {
        updateState { it.copy(notificationFilterMode = mode) }
    }

    fun addFilteredNotification(item: FilteredNotificationItem) {
        updateState { current ->
            val updated = (listOf(item) + current.filteredNotifications)
                .distinctBy { "${it.packageName}|${it.title}|${it.text}|${it.timestampMs / 3000}" }
                .take(100)
            current.copy(filteredNotifications = updated)
        }
    }

    fun dismissFilteredNotification(id: String) {
        updateState { current ->
            current.copy(filteredNotifications = current.filteredNotifications.filterNot { it.id == id })
        }
    }

    fun clearAllFilteredNotifications() {
        updateState { it.copy(filteredNotifications = emptyList()) }
    }

    // --- Audio Mixer & Custom Presets ---

    fun saveAudioState(
        mix: SoundMixConfig? = null,
        presetId: String? = null,
        durationMinutes: Int? = null,
        volume: Float? = null
    ) {
        updateState { current ->
            current.copy(
                activeSoundMix = mix ?: current.activeSoundMix,
                activeSoundPresetId = presetId ?: current.activeSoundPresetId,
                selectedSoundDurationMinutes = durationMinutes ?: current.selectedSoundDurationMinutes,
                soundVolume = volume ?: current.soundVolume
            )
        }
    }

    fun saveCustomSoundPreset(name: String, mix: SoundMixConfig): SoundPreset {
        val subtitle = buildList {
            if (mix.rainLevel > 0.05f) add("Chuva")
            if (mix.brownNoiseLevel > 0.05f) add("Marrom")
            if (mix.pinkNoiseLevel > 0.05f) add("Rosa")
            if (mix.droneLevel > 0.05f) add("Pad")
            if (mix.waveType != com.fullfocus.app.model.BrainwaveType.NONE && mix.waveLevel > 0.05f) {
                add("${mix.waveType.label} (${mix.waveType.frequencyTag})")
            }
        }.joinToString(" + ").ifEmpty { "Mix personalizado" }

        val preset = SoundPreset(
            id = "custom_${UUID.randomUUID()}",
            name = name.trim(),
            subtitle = subtitle,
            mix = mix,
            isCustom = true
        )
        updateState { current ->
            current.copy(
                soundPresets = listOf(preset) + current.soundPresets,
                activeSoundPresetId = preset.id,
                activeSoundMix = mix
            )
        }
        return preset
    }

    fun deleteCustomSoundPreset(presetId: String) {
        updateState { current ->
            val updated = current.soundPresets.filterNot { it.id == presetId && it.isCustom }
            val nextId = if (current.activeSoundPresetId == presetId) {
                updated.firstOrNull()?.id ?: ""
            } else current.activeSoundPresetId
            current.copy(soundPresets = updated, activeSoundPresetId = nextId)
        }
    }

    // --- Daily Focus Statistics ---

    fun recordFocusMinutes(minutes: Int) {
        if (minutes <= 0) return
        val today = FocusPolicyEngine.todayDateKey()
        updateState { current ->
            val rec = current.dailyStatsHistory[today] ?: DailyStatsRecord(today)
            current.copy(
                dailyStatsHistory = current.dailyStatsHistory + (today to rec.copy(focusMinutes = rec.focusMinutes + minutes))
            )
        }
    }

    fun recordBlockedAttempt() {
        val today = FocusPolicyEngine.todayDateKey()
        updateState { current ->
            val rec = current.dailyStatsHistory[today] ?: DailyStatsRecord(today)
            current.copy(
                dailyStatsHistory = current.dailyStatsHistory + (today to rec.copy(blockedAttempts = rec.blockedAttempts + 1))
            )
        }
    }

    fun recordMindfulTurnBack() {
        val today = FocusPolicyEngine.todayDateKey()
        updateState { current ->
            val rec = current.dailyStatsHistory[today] ?: DailyStatsRecord(today)
            current.copy(
                dailyStatsHistory = current.dailyStatsHistory + (today to rec.copy(mindfulTurnBacks = rec.mindfulTurnBacks + 1))
            )
        }
    }

    companion object {
        private const val PREFS_NAME = "fullfocus_prefs_v2"
        private const val KEY_STATE = "persisted_state_json"

        @Volatile
        private var instance: FullFocusRepository? = null

        fun getInstance(context: Context): FullFocusRepository {
            return instance ?: synchronized(this) {
                instance ?: FullFocusRepository(context).also { instance = it }
            }
        }
    }
}
