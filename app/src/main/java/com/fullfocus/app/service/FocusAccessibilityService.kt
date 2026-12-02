package com.fullfocus.app.service

import android.accessibilityservice.AccessibilityService
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import com.fullfocus.app.BlockerOverlayActivity
import com.fullfocus.app.data.AppRepository
import com.fullfocus.app.data.FullFocusRepository
import com.fullfocus.app.data.SessionTransitionEvent
import com.fullfocus.app.data.UsageStatsRepository
import com.fullfocus.app.domain.AccessibilityNodeSnapshot
import com.fullfocus.app.domain.FocusPolicyEngine
import com.fullfocus.app.domain.InterceptionDecision
import com.fullfocus.app.domain.ShortFormContentDetector
import com.fullfocus.app.util.GrayscaleController
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class FocusAccessibilityService : AccessibilityService() {

    private lateinit var repository: FullFocusRepository
    private lateinit var usageStatsRepository: UsageStatsRepository
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var monitorJob: Job? = null

    @Volatile
    private var currentForegroundPackage: String = ""

    @Volatile
    private var lastInterceptPkg: String = ""

    @Volatile
    private var lastInterceptAtMs: Long = 0L

    @Volatile
    private var lastSurgicalScanAtMs: Long = 0L

    @Volatile
    private var lastSurgicalBlockAtMs: Long = 0L

    @Volatile
    private var cachedTodayUsageMs: Map<String, Long> = emptyMap()

    @Volatile
    private var lastUsageRefreshAtMs: Long = 0L

    @Volatile
    private var lastAppliedGrayscale: Boolean? = null

    override fun onServiceConnected() {
        super.onServiceConnected()
        repository = FullFocusRepository.getInstance(applicationContext)
        usageStatsRepository = UsageStatsRepository(applicationContext, AppRepository(applicationContext))
        refreshUsageCacheIfStale(force = true)
        startBackgroundMonitor()
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null) return
        val pkg = event.packageName?.toString().orEmpty()
        if (pkg.isBlank()) return

        when (event.eventType) {
            AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED -> {
                currentForegroundPackage = pkg
                val intercepted = evaluateAndInterceptIfNeeded(pkg)
                syncGrayscaleState(pkg)
                if (!intercepted) {
                    inspectShortFormContentIfNeeded(pkg)
                }
            }

            AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED,
            AccessibilityEvent.TYPE_VIEW_SCROLLED -> {
                if (pkg == currentForegroundPackage &&
                    ShortFormContentDetector.shouldInspectPackage(pkg, repository.currentState.shortFormConfig)
                ) {
                    inspectShortFormContentIfNeeded(pkg)
                }
            }
        }
    }

    override fun onInterrupt() = Unit

    override fun onDestroy() {
        monitorJob?.cancel()
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun startBackgroundMonitor() {
        monitorJob?.cancel()
        monitorJob = serviceScope.launch {
            while (isActive) {
                delay(2_000L)
                val now = System.currentTimeMillis()
                val transition = repository.checkAndAdvanceSession(now)
                if (transition == SessionTransitionEvent.POMODORO_WORK_COMPLETED ||
                    transition == SessionTransitionEvent.FOCUS_COMPLETED
                ) {
                    if (repository.currentState.pomodoroChimeEnabled) {
                        FocusAudioService.playZenChime()
                    }
                }

                refreshUsageCacheIfStale(force = false)

                val pkg = currentForegroundPackage
                syncGrayscaleState(pkg)

                if (pkg.isNotBlank() && pkg != applicationContext.packageName) {
                    val state = repository.currentState
                    val hasExpiredGrant = state.temporaryGrants[pkg]?.let { it <= now } == true
                    val isBlockedByFocus = FocusPolicyEngine.isPackageCurrentlyBlockedByFocus(pkg, state, now)
                    val budgetMin = state.dailyBudgetsMinutes[pkg] ?: 0
                    val budgetExceeded = budgetMin > 0 && (cachedTodayUsageMs[pkg] ?: 0L) >= budgetMin * 60_000L

                    if (hasExpiredGrant || isBlockedByFocus || budgetExceeded) {
                        evaluateAndInterceptIfNeeded(pkg)
                    }
                }
            }
        }
    }

    private fun refreshUsageCacheIfStale(force: Boolean) {
        val now = System.currentTimeMillis()
        if (!force && now - lastUsageRefreshAtMs < 20_000L) return
        if (!force && repository.currentState.dailyBudgetsMinutes.isEmpty()) return
        lastUsageRefreshAtMs = now
        runCatching {
            cachedTodayUsageMs = usageStatsRepository.queryTodayUsageMapSync()
        }
    }

    private fun syncGrayscaleState(foregroundPkg: String) {
        if (!GrayscaleController.hasWriteSecureSettingsPermission(applicationContext)) return
        val desired = FocusPolicyEngine.shouldGrayscaleBeEnabled(
            foregroundPackage = foregroundPkg,
            state = repository.currentState
        )
        if (desired != lastAppliedGrayscale) {
            if (GrayscaleController.setGrayscaleEnabled(applicationContext, desired)) {
                lastAppliedGrayscale = desired
            }
        }
    }

    private fun inspectShortFormContentIfNeeded(packageName: String) {
        val state = repository.currentState
        if (!ShortFormContentDetector.shouldInspectPackage(packageName, state.shortFormConfig)) return

        val now = System.currentTimeMillis()
        if (now - lastSurgicalScanAtMs < 380L) return
        if (now - lastSurgicalBlockAtMs < 1_800L) return
        lastSurgicalScanAtMs = now

        val root = rootInActiveWindow ?: return
        val snapshots = collectBoundedNodeSnapshots(root, maxNodes = 85)
        val match = ShortFormContentDetector.detect(packageName, snapshots, state.shortFormConfig) ?: return

        lastSurgicalBlockAtMs = now
        repository.recordBlockedAttempt()

        // Navigate back out of the Reels/Shorts feed first so DMs/regular screen stays clean
        performGlobalAction(GLOBAL_ACTION_BACK)

        val intent = BlockerOverlayActivity.createHardBlockIntent(
            context = applicationContext,
            blockedPackage = match.packageName,
            reasonTitle = match.featureTitle,
            reasonSubtitle = match.featureSubtitle,
            remainingMs = 0L,
            strictMode = false,
            allowEmergencyChallenge = false
        )
        startActivity(intent)
    }

    private fun collectBoundedNodeSnapshots(
        root: AccessibilityNodeInfo,
        maxNodes: Int
    ): List<AccessibilityNodeSnapshot> {
        val result = ArrayList<AccessibilityNodeSnapshot>(maxNodes)
        val queue = ArrayDeque<AccessibilityNodeInfo>()
        queue.add(root)

        while (queue.isNotEmpty() && result.size < maxNodes) {
            val node = queue.removeFirst()
            result.add(
                AccessibilityNodeSnapshot(
                    viewIdResourceName = node.viewIdResourceName,
                    contentDescription = node.contentDescription?.toString(),
                    text = node.text?.toString(),
                    isSelected = node.isSelected
                )
            )
            val childCount = node.childCount
            for (i in 0 until childCount) {
                if (result.size + queue.size >= maxNodes) break
                node.getChild(i)?.let { queue.add(it) }
            }
        }
        return result
    }

    private fun evaluateAndInterceptIfNeeded(packageName: String): Boolean {
        if (packageName == applicationContext.packageName) return false

        val now = System.currentTimeMillis()
        repository.checkAndAdvanceSession(now)
        val state = repository.currentState

        if (packageName in state.dailyBudgetsMinutes) {
            refreshUsageCacheIfStale(force = false)
        }

        val decision = FocusPolicyEngine.evaluateAppLaunch(
            packageName = packageName,
            state = state,
            nowMs = now,
            todayUsageMsByPackage = cachedTodayUsageMs
        )

        if (decision is InterceptionDecision.Allow) return false

        if (packageName == lastInterceptPkg && now - lastInterceptAtMs < 1_500L) {
            return true
        }
        lastInterceptPkg = packageName
        lastInterceptAtMs = now

        when (decision) {
            is InterceptionDecision.HardBlock -> {
                repository.recordBlockedAttempt()
                val intent = BlockerOverlayActivity.createHardBlockIntent(
                    context = applicationContext,
                    blockedPackage = packageName,
                    reasonTitle = decision.reasonTitle,
                    reasonSubtitle = decision.reasonSubtitle,
                    remainingMs = decision.remainingMs,
                    strictMode = decision.strictMode,
                    allowEmergencyChallenge = decision.allowEmergencyChallenge
                )
                startActivity(intent)
            }

            is InterceptionDecision.MindfulPause -> {
                if (decision.expiredPreviousGrant) {
                    repository.revokeTemporaryGrant(packageName)
                }
                val intent = BlockerOverlayActivity.createMindfulPauseIntent(
                    context = applicationContext,
                    targetPackage = packageName,
                    pauseSeconds = decision.pauseSeconds,
                    sessionExpired = decision.expiredPreviousGrant
                )
                startActivity(intent)
            }

            InterceptionDecision.Allow -> return false
        }
        return true
    }
}
