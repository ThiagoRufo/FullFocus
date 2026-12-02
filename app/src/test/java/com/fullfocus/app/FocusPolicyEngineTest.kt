package com.fullfocus.app

import com.fullfocus.app.domain.FocusPolicyEngine
import com.fullfocus.app.domain.InterceptionDecision
import com.fullfocus.app.model.DailyStatsRecord
import com.fullfocus.app.model.FocusPhase
import com.fullfocus.app.model.FocusProfile
import com.fullfocus.app.model.FocusProfileMode
import com.fullfocus.app.model.FocusSchedule
import com.fullfocus.app.model.FocusSessionState
import com.fullfocus.app.model.GrayscaleMode
import com.fullfocus.app.model.NotificationFilterMode
import com.fullfocus.app.model.PersistedState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneOffset

class FocusPolicyEngineTest {

    private val utc = ZoneOffset.UTC

    @Test
    fun blocklistProfileBlocksSelectedAppsAndAllowsWorkApps() {
        val now = 1_700_000_000_000L
        val workProfile = FocusProfile(
            id = "work",
            name = "Trabalho",
            description = "Block social & games",
            mode = FocusProfileMode.BLOCKLIST,
            packages = setOf("com.instagram.android", "com.google.android.youtube")
        )
        val state = PersistedState(
            focusProfiles = listOf(workProfile),
            focusSession = FocusSessionState(
                phase = FocusPhase.FOCUS,
                profileId = "work",
                startTimeMs = now - 60_000L,
                endTimeMs = now + 600_000L,
                strictMode = true
            )
        )

        val igDecision = FocusPolicyEngine.evaluateAppLaunch("com.instagram.android", state, now, utc)
        assertTrue(igDecision is InterceptionDecision.HardBlock)
        assertTrue((igDecision as InterceptionDecision.HardBlock).strictMode)

        val slackDecision = FocusPolicyEngine.evaluateAppLaunch("com.Slack", state, now, utc)
        assertEquals(InterceptionDecision.Allow, slackDecision)
    }

    @Test
    fun allowlistProfileBlocksEverythingExceptAllowedAndSystemEssentials() {
        val now = 1_700_000_000_000L
        val studyProfile = FocusProfile(
            id = "study",
            name = "Estudos",
            description = "Allow only Notion & PDF",
            mode = FocusProfileMode.ALLOWLIST,
            packages = setOf("notion.id", "com.adobe.reader")
        )
        val state = PersistedState(
            focusProfiles = listOf(studyProfile),
            focusSession = FocusSessionState(
                phase = FocusPhase.POMODORO_WORK,
                profileId = "study",
                startTimeMs = now - 60_000L,
                endTimeMs = now + 1_200_000L
            )
        )

        assertEquals(InterceptionDecision.Allow, FocusPolicyEngine.evaluateAppLaunch("notion.id", state, now, utc))
        assertEquals(InterceptionDecision.Allow, FocusPolicyEngine.evaluateAppLaunch("com.google.android.dialer", state, now, utc))
        assertEquals(InterceptionDecision.Allow, FocusPolicyEngine.evaluateAppLaunch("com.google.android.deskclock", state, now, utc))

        val whatsappDecision = FocusPolicyEngine.evaluateAppLaunch("com.whatsapp", state, now, utc)
        assertTrue(whatsappDecision is InterceptionDecision.HardBlock)
    }

    @Test
    fun dailyBudgetBlocksAppOnceExhaustedEvenOutsideFocusMode() {
        val now = 1_700_000_000_000L
        val state = PersistedState(
            dailyBudgetsMinutes = mapOf("com.instagram.android" to 20)
        )

        // 15 min used -> allowed
        val underBudget = FocusPolicyEngine.evaluateAppLaunch(
            packageName = "com.instagram.android",
            state = state,
            nowMs = now,
            zoneId = utc,
            todayUsageMsByPackage = mapOf("com.instagram.android" to 15 * 60_000L)
        )
        assertEquals(InterceptionDecision.Allow, underBudget)

        // 20 min used -> hard blocked until midnight
        val exhausted = FocusPolicyEngine.evaluateAppLaunch(
            packageName = "com.instagram.android",
            state = state,
            nowMs = now,
            zoneId = utc,
            todayUsageMsByPackage = mapOf("com.instagram.android" to 20 * 60_000L)
        )
        assertTrue(exhausted is InterceptionDecision.HardBlock)
        assertEquals("Orçamento Diário Atingido", (exhausted as InterceptionDecision.HardBlock).reasonTitle)
        assertTrue(exhausted.remainingMs > 0L)
    }

    @Test
    fun grayscalePolicyRespondsToAllFourModes() {
        val now = 1_700_000_000_000L
        val base = PersistedState(
            distractingPackages = setOf("com.instagram.android"),
            focusSession = FocusSessionState(phase = FocusPhase.IDLE)
        )

        assertFalse(FocusPolicyEngine.shouldGrayscaleBeEnabled("com.instagram.android", base.copy(grayscaleMode = GrayscaleMode.OFF), now, utc))
        assertTrue(FocusPolicyEngine.shouldGrayscaleBeEnabled("com.fullfocus.app", base.copy(grayscaleMode = GrayscaleMode.ALWAYS), now, utc))

        val onDistracting = base.copy(grayscaleMode = GrayscaleMode.ON_DISTRACTING_APPS)
        assertTrue(FocusPolicyEngine.shouldGrayscaleBeEnabled("com.instagram.android", onDistracting, now, utc))
        assertFalse(FocusPolicyEngine.shouldGrayscaleBeEnabled("com.google.android.keep", onDistracting, now, utc))

        val duringFocus = base.copy(
            grayscaleMode = GrayscaleMode.DURING_FOCUS_MODE,
            focusSession = FocusSessionState(phase = FocusPhase.FOCUS, startTimeMs = now - 1000L, endTimeMs = now + 60_000L)
        )
        assertTrue(FocusPolicyEngine.shouldGrayscaleBeEnabled("com.google.android.keep", duringFocus, now, utc))
    }

    @Test
    fun overnightScheduleWorksAcrossMidnight() {
        val sleepSchedule = FocusSchedule(
            id = "sleep",
            name = "Sono",
            profileId = "sleep",
            startHour = 22,
            startMinute = 30,
            endHour = 7,
            endMinute = 0,
            daysOfWeek = setOf(1, 2, 3, 4, 5),
            enabled = true,
            strictMode = true
        )

        assertTrue(FocusPolicyEngine.isScheduleActiveAt(sleepSchedule, LocalDateTime.of(2026, 12, 7, 23, 0)))
        assertTrue(FocusPolicyEngine.isScheduleActiveAt(sleepSchedule, LocalDateTime.of(2026, 12, 8, 6, 15)))
        assertTrue(FocusPolicyEngine.isScheduleActiveAt(sleepSchedule, LocalDateTime.of(2026, 12, 12, 6, 15)))
        assertFalse(FocusPolicyEngine.isScheduleActiveAt(sleepSchedule, LocalDateTime.of(2026, 12, 12, 23, 0)))
        assertFalse(FocusPolicyEngine.isScheduleActiveAt(sleepSchedule, LocalDateTime.of(2026, 12, 8, 14, 0)))
    }

    @Test
    fun mindfulPauseRespectsTemporaryGrantsAndDetectsExpiry() {
        val now = 1_700_000_000_000L
        val baseState = PersistedState(
            mindfulPausePackages = setOf("com.instagram.android"),
            mindfulPauseSeconds = 8
        )

        val first = FocusPolicyEngine.evaluateAppLaunch("com.instagram.android", baseState, now, utc)
        assertTrue(first is InterceptionDecision.MindfulPause)
        assertFalse((first as InterceptionDecision.MindfulPause).expiredPreviousGrant)

        val grantedState = baseState.copy(temporaryGrants = mapOf("com.instagram.android" to now + 300_000L))
        assertEquals(
            InterceptionDecision.Allow,
            FocusPolicyEngine.evaluateAppLaunch("com.instagram.android", grantedState, now, utc)
        )

        val expiredState = baseState.copy(temporaryGrants = mapOf("com.instagram.android" to now - 1_000L))
        val expired = FocusPolicyEngine.evaluateAppLaunch("com.instagram.android", expiredState, now, utc)
        assertTrue(expired is InterceptionDecision.MindfulPause)
        assertTrue((expired as InterceptionDecision.MindfulPause).expiredPreviousGrant)
    }

    @Test
    fun strictModeBlocksSettingsOnlyWhenConfigured() {
        val now = 1_700_000_000_000L
        val strictProtected = PersistedState(
            focusSession = FocusSessionState(
                phase = FocusPhase.POMODORO_WORK,
                startTimeMs = now - 10_000L,
                endTimeMs = now + 1_200_000L,
                strictMode = true,
                blockSettingsInStrictMode = true
            )
        )
        val decision = FocusPolicyEngine.evaluateAppLaunch("com.android.settings", strictProtected, now, utc)
        assertTrue(decision is InterceptionDecision.HardBlock)

        val strictUnprotected = strictProtected.copy(
            focusSession = strictProtected.focusSession.copy(blockSettingsInStrictMode = false)
        )
        assertEquals(
            InterceptionDecision.Allow,
            FocusPolicyEngine.evaluateAppLaunch("com.android.settings", strictUnprotected, now, utc)
        )
    }

    @Test
    fun notificationFilterFollowsSelectedMode() {
        val now = 1_700_000_000_000L
        val idleState = PersistedState(
            distractingPackages = setOf("com.instagram.android"),
            notificationFilterMode = NotificationFilterMode.FOCUS_ONLY
        )
        assertFalse(FocusPolicyEngine.shouldFilterNotification("com.instagram.android", idleState, now, utc))

        val alwaysState = idleState.copy(notificationFilterMode = NotificationFilterMode.ALWAYS_DISTRACTING)
        assertTrue(FocusPolicyEngine.shouldFilterNotification("com.instagram.android", alwaysState, now, utc))
        assertFalse(FocusPolicyEngine.shouldFilterNotification("com.whatsapp", alwaysState, now, utc))
    }

    @Test
    fun focusStreakCountsConsecutiveDays() {
        val nowMs = LocalDateTime.of(2026, 12, 10, 10, 0).toInstant(utc).toEpochMilli()
        val history = mapOf(
            "2026-12-10" to DailyStatsRecord("2026-12-10", focusMinutes = 25),
            "2026-12-09" to DailyStatsRecord("2026-12-09", blockedAttempts = 3),
            "2026-12-08" to DailyStatsRecord("2026-12-08", mindfulTurnBacks = 2),
            "2026-12-06" to DailyStatsRecord("2026-12-06", focusMinutes = 50)
        )
        assertEquals(3, FocusPolicyEngine.calculateFocusStreak(history, nowMs, utc))
    }
}
