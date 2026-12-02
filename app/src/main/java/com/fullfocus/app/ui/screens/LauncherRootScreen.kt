package com.fullfocus.app.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.fullfocus.app.ui.viewmodel.MainViewModel
import kotlinx.coroutines.launch

@Composable
fun LauncherRootScreen(
    viewModel: MainViewModel,
    onRequestPostNotifications: () -> Unit
) {
    val state by viewModel.state.collectAsState()
    val installedApps by viewModel.installedApps.collectAsState()
    val audioState by viewModel.audioState.collectAsState()
    val nowMs by viewModel.nowMs.collectAsState()
    val batteryPercent by viewModel.batteryPercent.collectAsState()
    val permissionsHealth by viewModel.permissionsHealth.collectAsState()
    val usageSummary by viewModel.usageSummary.collectAsState()

    val pagerState = rememberPagerState(initialPage = 1, pageCount = { 3 })
    val scope = rememberCoroutineScope()

    var focusHubTab by remember { mutableIntStateOf(0) }
    var showSettings by remember { mutableStateOf(false) }

    BackHandler(enabled = true) {
        when {
            showSettings -> showSettings = false
            pagerState.currentPage != 1 -> scope.launch { pagerState.animateScrollToPage(1) }
            else -> Unit
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        if (showSettings) {
            SettingsScreen(
                state = state,
                installedApps = installedApps,
                permissionsHealth = permissionsHealth,
                onSelectTheme = viewModel::setThemeMode,
                onSelectMindfulPauseSeconds = viewModel::setMindfulPauseSeconds,
                onUpdateStrictPreferences = viewModel::updateStrictPreferences,
                onUpdateShortFormConfig = viewModel::updateShortFormConfig,
                onSelectGrayscaleMode = viewModel::setGrayscaleMode,
                onToggleGrayscalePreview = { viewModel.toggleGrayscalePreviewNow() },
                onToggleDistracting = viewModel::toggleDistracting,
                onToggleMindfulPause = viewModel::toggleMindfulPause,
                onSetDailyBudgetMinutes = viewModel::setDailyBudgetMinutes,
                onRequestPostNotifications = onRequestPostNotifications,
                onClose = {
                    showSettings = false
                    viewModel.refreshPermissionsAndUsage()
                }
            )
        } else {
            HorizontalPager(
                state = pagerState,
                modifier = Modifier.fillMaxSize()
            ) { page ->
                when (page) {
                    0 -> FocusHubScreen(
                        selectedTab = focusHubTab,
                        onSelectTab = { tab ->
                            focusHubTab = tab
                            if (tab == 3) viewModel.refreshPermissionsAndUsage()
                        },
                        state = state,
                        installedApps = installedApps,
                        audioState = audioState,
                        usageSummary = usageSummary,
                        permissionsHealth = permissionsHealth,
                        nowMs = nowMs,
                        onSelectProfile = viewModel::selectFocusProfile,
                        onSaveProfile = viewModel::saveFocusProfile,
                        onDeleteProfile = viewModel::deleteFocusProfile,
                        onStartFocus = viewModel::startFocus,
                        onStopFocus = viewModel::stopFocus,
                        onSetPomodoroChimeEnabled = viewModel::setPomodoroChimeEnabled,
                        onTestZenChime = viewModel::testZenChime,
                        onToggleSchedule = viewModel::toggleSchedule,
                        onSaveSchedule = viewModel::saveSchedule,
                        onDeleteSchedule = viewModel::deleteSchedule,
                        onSelectSoundPreset = viewModel::selectSoundPreset,
                        onUpdateSoundMix = viewModel::updateSoundMix,
                        onSaveCustomPreset = viewModel::saveCurrentMixAsPreset,
                        onDeleteCustomPreset = viewModel::deleteCustomSoundPreset,
                        onSelectSoundDuration = viewModel::selectSoundDuration,
                        onUpdateSoundVolume = viewModel::updateSoundVolume,
                        onToggleAudio = viewModel::toggleAudioPlayback,
                        onSetNotificationFilterMode = viewModel::setNotificationFilterMode,
                        onOpenApp = viewModel::openAppRespectingPolicy,
                        onDismissNotification = viewModel::dismissNotification,
                        onClearAllNotifications = viewModel::clearAllNotifications,
                        onRefreshUsage = viewModel::refreshPermissionsAndUsage,
                        onOpenSettings = { showSettings = true },
                        onBackToHome = { scope.launch { pagerState.animateScrollToPage(1) } }
                    )

                    1 -> HomeScreen(
                        state = state,
                        installedApps = installedApps,
                        audioState = audioState,
                        todayUsageByPackageMs = usageSummary.usageByPackageMs,
                        nowMs = nowMs,
                        batteryPercent = batteryPercent,
                        permissionsHealth = permissionsHealth,
                        onOpenApp = viewModel::openAppRespectingPolicy,
                        onToggleIntentionDone = viewModel::toggleIntentionDone,
                        onSaveIntention = viewModel::addOrEditIntention,
                        onDeleteIntention = viewModel::removeIntention,
                        onNavigateToFocusHub = { tabIndex ->
                            focusHubTab = tabIndex
                            scope.launch { pagerState.animateScrollToPage(0) }
                        },
                        onNavigateToAppDrawer = {
                            scope.launch { pagerState.animateScrollToPage(2) }
                        },
                        onOpenSettings = { showSettings = true },
                        onToggleAudio = viewModel::toggleAudioPlayback
                    )

                    2 -> AppDrawerScreen(
                        state = state,
                        installedApps = installedApps,
                        todayUsageByPackageMs = usageSummary.usageByPackageMs,
                        nowMs = nowMs,
                        onOpenApp = viewModel::openAppRespectingPolicy,
                        onToggleFavorite = viewModel::toggleFavorite,
                        onToggleDistracting = viewModel::toggleDistracting,
                        onToggleMindfulPause = viewModel::toggleMindfulPause,
                        onSetDailyBudgetMinutes = viewModel::setDailyBudgetMinutes,
                        onBackToHome = { scope.launch { pagerState.animateScrollToPage(1) } }
                    )
                }
            }
        }
    }
}
