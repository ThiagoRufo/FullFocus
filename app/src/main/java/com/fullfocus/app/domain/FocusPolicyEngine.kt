package com.fullfocus.app.domain

import com.fullfocus.app.model.FocusPhase
import com.fullfocus.app.model.FocusProfile
import com.fullfocus.app.model.FocusProfileMode
import com.fullfocus.app.model.FocusSchedule
import com.fullfocus.app.model.GrayscaleMode
import com.fullfocus.app.model.NotificationFilterMode
import com.fullfocus.app.model.PersistedState
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

sealed class InterceptionDecision {
    data object Allow : InterceptionDecision()

    data class HardBlock(
        val reasonTitle: String,
        val reasonSubtitle: String,
        val remainingMs: Long,
        val strictMode: Boolean,
        val allowEmergencyChallenge: Boolean
    ) : InterceptionDecision()

    data class MindfulPause(
        val pauseSeconds: Int,
        val expiredPreviousGrant: Boolean = false
    ) : InterceptionDecision()
}

object FocusPolicyEngine {

    /** Essential system packages (phone, emergency, alarms, keyboard, launcher) never blocked even in ALLOWLIST profiles */
    val systemWhitelistedPackages = setOf(
        "com.fullfocus.app",
        "com.android.systemui",
        "com.android.dialer",
        "com.google.android.dialer",
        "com.samsung.android.dialer",
        "com.android.phone",
        "com.android.server.telecom",
        "com.android.emergency",
        "com.android.deskclock",
        "com.google.android.deskclock",
        "com.sec.android.app.clockpackage",
        "com.google.android.inputmethod.latin",
        "com.samsung.android.honeyboard",
        "com.android.permissioncontroller",
        "com.google.android.permissioncontroller"
    )

    private val settingsPackages = setOf(
        "com.android.settings",
        "com.samsung.android.settings"
    )

    const val EMERGENCY_CHALLENGE_PHRASE = "Eu escolho interromper meu foco de forma consciente"

    fun todayDateKey(nowMs: Long = System.currentTimeMillis(), zoneId: ZoneId = ZoneId.systemDefault()): String {
        val date = Instant.ofEpochMilli(nowMs).atZone(zoneId).toLocalDate()
        return date.format(DateTimeFormatter.ISO_LOCAL_DATE)
    }

    fun msUntilMidnight(nowMs: Long = System.currentTimeMillis(), zoneId: ZoneId = ZoneId.systemDefault()): Long {
        val zoned = Instant.ofEpochMilli(nowMs).atZone(zoneId)
        val nextMidnight = zoned.toLocalDate().plusDays(1).atStartOfDay(zoneId).toInstant().toEpochMilli()
        return (nextMidnight - nowMs).coerceAtLeast(0L)
    }

    fun isScheduleActiveAt(schedule: FocusSchedule, dateTime: LocalDateTime): Boolean {
        if (!schedule.enabled || schedule.daysOfWeek.isEmpty()) return false

        val startMinutes = schedule.startHour * 60 + schedule.startMinute
        val endMinutes = schedule.endHour * 60 + schedule.endMinute
        val nowMinutes = dateTime.hour * 60 + dateTime.minute
        val currentDay = dateTime.dayOfWeek.value // 1=Mon .. 7=Sun

        if (startMinutes == endMinutes) {
            return currentDay in schedule.daysOfWeek
        }

        return if (startMinutes < endMinutes) {
            currentDay in schedule.daysOfWeek && nowMinutes in startMinutes until endMinutes
        } else {
            val previousDay = dateTime.dayOfWeek.minus(1).value
            (currentDay in schedule.daysOfWeek && nowMinutes >= startMinutes) ||
                (previousDay in schedule.daysOfWeek && nowMinutes < endMinutes)
        }
    }

    fun findActiveSchedule(
        schedules: List<FocusSchedule>,
        nowMs: Long = System.currentTimeMillis(),
        zoneId: ZoneId = ZoneId.systemDefault()
    ): FocusSchedule? {
        val dateTime = Instant.ofEpochMilli(nowMs).atZone(zoneId).toLocalDateTime()
        return schedules.firstOrNull { isScheduleActiveAt(it, dateTime) }
    }

    fun remainingScheduleMs(
        schedule: FocusSchedule,
        nowMs: Long = System.currentTimeMillis(),
        zoneId: ZoneId = ZoneId.systemDefault()
    ): Long {
        val zonedNow = Instant.ofEpochMilli(nowMs).atZone(zoneId)
        val startMinutes = schedule.startHour * 60 + schedule.startMinute
        val endMinutes = schedule.endHour * 60 + schedule.endMinute
        val nowMinutes = zonedNow.hour * 60 + zonedNow.minute

        val targetDate = if (startMinutes < endMinutes) {
            zonedNow.toLocalDate()
        } else {
            if (nowMinutes >= startMinutes) zonedNow.toLocalDate().plusDays(1) else zonedNow.toLocalDate()
        }

        val endDateTime = targetDate.atTime(schedule.endHour, schedule.endMinute)
        val endInstant = endDateTime.atZone(zoneId).toInstant().toEpochMilli()
        return (endInstant - nowMs).coerceAtLeast(0L)
    }

    fun resolveProfile(state: PersistedState, profileId: String): FocusProfile? {
        return state.focusProfiles.firstOrNull { it.id == profileId }
            ?: state.focusProfiles.firstOrNull()
    }

    fun isPackageBlockedByProfile(
        packageName: String,
        profile: FocusProfile?,
        fallbackDistractingPackages: Set<String>
    ): Boolean {
        if (packageName in systemWhitelistedPackages) return false
        if (profile == null) return packageName in fallbackDistractingPackages

        return when (profile.mode) {
            FocusProfileMode.BLOCKLIST -> {
                val effectiveList = profile.packages.ifEmpty { fallbackDistractingPackages }
                packageName in effectiveList
            }
            FocusProfileMode.ALLOWLIST -> {
                // Settings are handled separately by strict-mode setting so user isn't unexpectedly locked out
                if (packageName in settingsPackages) false
                else packageName !in profile.packages
            }
        }
    }

    fun isFocusCurrentlyBlocking(
        state: PersistedState,
        nowMs: Long = System.currentTimeMillis(),
        zoneId: ZoneId = ZoneId.systemDefault()
    ): Boolean {
        val manualActive = state.focusSession.isActive && state.focusSession.endTimeMs > nowMs
        if (manualActive) return true
        return findActiveSchedule(state.schedules, nowMs, zoneId) != null
    }

    fun activeFocusProfile(
        state: PersistedState,
        nowMs: Long = System.currentTimeMillis(),
        zoneId: ZoneId = ZoneId.systemDefault()
    ): FocusProfile? {
        val manualActive = state.focusSession.isActive && state.focusSession.endTimeMs > nowMs
        if (manualActive) return resolveProfile(state, state.focusSession.profileId)
        val activeSchedule = findActiveSchedule(state.schedules, nowMs, zoneId)
        if (activeSchedule != null) return resolveProfile(state, activeSchedule.profileId)
        return null
    }

    fun isPackageCurrentlyBlockedByFocus(
        packageName: String,
        state: PersistedState,
        nowMs: Long = System.currentTimeMillis(),
        zoneId: ZoneId = ZoneId.systemDefault()
    ): Boolean {
        if (!isFocusCurrentlyBlocking(state, nowMs, zoneId)) return false
        val profile = activeFocusProfile(state, nowMs, zoneId)
        return isPackageBlockedByProfile(packageName, profile, state.distractingPackages)
    }

    fun evaluateAppLaunch(
        packageName: String,
        state: PersistedState,
        nowMs: Long = System.currentTimeMillis(),
        zoneId: ZoneId = ZoneId.systemDefault(),
        todayUsageMsByPackage: Map<String, Long> = emptyMap()
    ): InterceptionDecision {
        if (packageName.isBlank() || packageName in systemWhitelistedPackages) {
            return InterceptionDecision.Allow
        }

        val manualSessionActive = state.focusSession.isActive && state.focusSession.endTimeMs > nowMs
        val activeSchedule = findActiveSchedule(state.schedules, nowMs, zoneId)

        // 0. Optional strict-mode protection against opening Android Settings to bypass blocking
        if (packageName in settingsPackages &&
            manualSessionActive &&
            state.focusSession.strictMode &&
            state.focusSession.blockSettingsInStrictMode
        ) {
            return InterceptionDecision.HardBlock(
                reasonTitle = "Modo Estrito Ativo",
                reasonSubtitle = "As Configurações estão protegidas até o término da sessão de foco.",
                remainingMs = (state.focusSession.endTimeMs - nowMs).coerceAtLeast(0L),
                strictMode = true,
                allowEmergencyChallenge = state.focusSession.allowEmergencyChallenge
            )
        }

        // 1. Active manual Focus / Pomodoro work session (respects selected FocusProfile!)
        if (manualSessionActive) {
            val profile = resolveProfile(state, state.focusSession.profileId)
            if (isPackageBlockedByProfile(packageName, profile, state.distractingPackages)) {
                val profileName = profile?.name ?: "Foco"
                val phaseLabel = if (state.focusSession.phase == FocusPhase.POMODORO_WORK) {
                    "Pomodoro · $profileName"
                } else {
                    "Perfil $profileName Ativo"
                }
                val subtitle = if (profile?.mode == FocusProfileMode.ALLOWLIST) {
                    "No perfil $profileName apenas aplicativos essenciais autorizados podem ser abertos."
                } else {
                    "Este aplicativo está bloqueado no perfil $profileName para proteger sua concentração."
                }
                return InterceptionDecision.HardBlock(
                    reasonTitle = phaseLabel,
                    reasonSubtitle = subtitle,
                    remainingMs = (state.focusSession.endTimeMs - nowMs).coerceAtLeast(0L),
                    strictMode = state.focusSession.strictMode,
                    allowEmergencyChallenge = state.focusSession.allowEmergencyChallenge
                )
            }
        }

        // 2. Active scheduled Focus (respects schedule's linked FocusProfile!)
        if (activeSchedule != null) {
            val profile = resolveProfile(state, activeSchedule.profileId)
            if (isPackageBlockedByProfile(packageName, profile, state.distractingPackages)) {
                val profileTag = profile?.name?.let { " · Perfil $it" }.orEmpty()
                return InterceptionDecision.HardBlock(
                    reasonTitle = "Agendamento: ${activeSchedule.name}",
                    reasonSubtitle = "Bloqueio automático ativo$profileTag neste horário programado.",
                    remainingMs = remainingScheduleMs(activeSchedule, nowMs, zoneId),
                    strictMode = activeSchedule.strictMode,
                    allowEmergencyChallenge = state.focusSession.allowEmergencyChallenge
                )
            }
        }

        // 3. Per-App Daily Time Budget check (blocks for the rest of the day once exhausted)
        val dailyBudgetMin = state.dailyBudgetsMinutes[packageName] ?: 0
        if (dailyBudgetMin > 0) {
            val usedMs = todayUsageMsByPackage[packageName] ?: 0L
            val budgetMs = dailyBudgetMin * 60_000L
            if (usedMs >= budgetMs) {
                return InterceptionDecision.HardBlock(
                    reasonTitle = "Orçamento Diário Atingido",
                    reasonSubtitle = "Você atingiu o limite de $dailyBudgetMin min hoje para este aplicativo. O acesso renova à meia-noite.",
                    remainingMs = msUntilMidnight(nowMs, zoneId),
                    strictMode = true,
                    allowEmergencyChallenge = false
                )
            }
        }

        // 4. Mindful Pause + Session Time Limit check
        val requiresMindfulPause = packageName in state.mindfulPausePackages
        if (requiresMindfulPause) {
            val grantExpiry = state.temporaryGrants[packageName]
            if (grantExpiry != null && grantExpiry > nowMs) {
                return InterceptionDecision.Allow
            }
            return InterceptionDecision.MindfulPause(
                pauseSeconds = state.mindfulPauseSeconds.coerceIn(3, 30),
                expiredPreviousGrant = grantExpiry != null && grantExpiry <= nowMs
            )
        }

        return InterceptionDecision.Allow
    }

    fun shouldGrayscaleBeEnabled(
        foregroundPackage: String,
        state: PersistedState,
        nowMs: Long = System.currentTimeMillis(),
        zoneId: ZoneId = ZoneId.systemDefault()
    ): Boolean {
        return when (state.grayscaleMode) {
            GrayscaleMode.OFF -> false
            GrayscaleMode.ALWAYS -> true
            GrayscaleMode.DURING_FOCUS_MODE -> isFocusCurrentlyBlocking(state, nowMs, zoneId)
            GrayscaleMode.ON_DISTRACTING_APPS -> {
                foregroundPackage.isNotBlank() &&
                    foregroundPackage !in systemWhitelistedPackages &&
                    (foregroundPackage in state.distractingPackages || foregroundPackage in state.mindfulPausePackages)
            }
        }
    }

    fun shouldFilterNotification(
        packageName: String,
        state: PersistedState,
        nowMs: Long = System.currentTimeMillis(),
        zoneId: ZoneId = ZoneId.systemDefault()
    ): Boolean {
        if (packageName in systemWhitelistedPackages) return false
        val isDistractingOrBlockedByProfile = packageName in state.distractingPackages ||
            isPackageCurrentlyBlockedByFocus(packageName, state, nowMs, zoneId)

        return when (state.notificationFilterMode) {
            NotificationFilterMode.OFF -> false
            NotificationFilterMode.ALWAYS_DISTRACTING -> packageName in state.distractingPackages
            NotificationFilterMode.FOCUS_ONLY -> isFocusCurrentlyBlocking(state, nowMs, zoneId) && isDistractingOrBlockedByProfile
        }
    }

    fun calculateFocusStreak(
        history: Map<String, com.fullfocus.app.model.DailyStatsRecord>,
        nowMs: Long = System.currentTimeMillis(),
        zoneId: ZoneId = ZoneId.systemDefault()
    ): Int {
        var date: LocalDate = Instant.ofEpochMilli(nowMs).atZone(zoneId).toLocalDate()
        var streak = 0

        val todayKey = date.format(DateTimeFormatter.ISO_LOCAL_DATE)
        val todayRecord = history[todayKey]
        if (todayRecord != null && (todayRecord.focusMinutes > 0 || todayRecord.blockedAttempts > 0 || todayRecord.mindfulTurnBacks > 0)) {
            streak++
            date = date.minusDays(1)
        } else {
            date = date.minusDays(1)
        }

        while (true) {
            val key = date.format(DateTimeFormatter.ISO_LOCAL_DATE)
            val rec = history[key]
            if (rec != null && (rec.focusMinutes > 0 || rec.blockedAttempts > 0 || rec.mindfulTurnBacks > 0)) {
                streak++
                date = date.minusDays(1)
            } else {
                break
            }
        }
        return streak
    }

    fun formatDayLabel(isoDay: Int): String = when (isoDay) {
        DayOfWeek.MONDAY.value -> "Seg"
        DayOfWeek.TUESDAY.value -> "Ter"
        DayOfWeek.WEDNESDAY.value -> "Qua"
        DayOfWeek.THURSDAY.value -> "Qui"
        DayOfWeek.FRIDAY.value -> "Sex"
        DayOfWeek.SATURDAY.value -> "Sáb"
        DayOfWeek.SUNDAY.value -> "Dom"
        else -> ""
    }

    fun formatDurationMs(ms: Long): String {
        val totalSeconds = (ms / 1000L).coerceAtLeast(0L)
        val hours = totalSeconds / 3600
        val minutes = (totalSeconds % 3600) / 60
        val seconds = totalSeconds % 60
        return if (hours > 0) {
            String.format("%d:%02d:%02d", hours, minutes, seconds)
        } else {
            String.format("%02d:%02d", minutes, seconds)
        }
    }
}
