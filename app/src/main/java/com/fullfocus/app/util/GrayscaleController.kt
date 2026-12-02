package com.fullfocus.app.util

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.provider.Settings
import androidx.core.content.ContextCompat

/**
 * Manages hardware-level Android Monochrome / Grayscale via standard Accessibility Daltonizer
 * Secure Settings (when user grants WRITE_SECURE_SETTINGS via ADB or Shizuku), with a clean
 * fallback deep-link to Digital Wellbeing / Color Correction settings.
 */
object GrayscaleController {

    private const val SETTING_DALTONIZER_ENABLED = "accessibility_display_daltonizer_enabled"
    private const val SETTING_DALTONIZER_MODE = "accessibility_display_daltonizer"
    private const val DALTONIZER_MONOCHROMACY = 0

    const val ADB_GRANT_COMMAND =
        "adb shell pm grant com.fullfocus.app android.permission.WRITE_SECURE_SETTINGS"

    fun hasWriteSecureSettingsPermission(context: Context): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.WRITE_SECURE_SETTINGS
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun isGrayscaleCurrentlyEnabled(context: Context): Boolean {
        return runCatching {
            val enabled = Settings.Secure.getInt(context.contentResolver, SETTING_DALTONIZER_ENABLED, 0)
            val mode = Settings.Secure.getInt(context.contentResolver, SETTING_DALTONIZER_MODE, -1)
            enabled == 1 && mode == DALTONIZER_MONOCHROMACY
        }.getOrDefault(false)
    }

    fun setGrayscaleEnabled(context: Context, enabled: Boolean): Boolean {
        if (!hasWriteSecureSettingsPermission(context)) return false
        return runCatching {
            val resolver = context.contentResolver
            if (enabled) {
                Settings.Secure.putInt(resolver, SETTING_DALTONIZER_MODE, DALTONIZER_MONOCHROMACY)
                Settings.Secure.putInt(resolver, SETTING_DALTONIZER_ENABLED, 1)
            } else {
                Settings.Secure.putInt(resolver, SETTING_DALTONIZER_ENABLED, 0)
            }
            true
        }.getOrDefault(false)
    }

    /**
     * Opens Digital Wellbeing (Bedtime / Grayscale) if installed, otherwise opens
     * Android Accessibility Display / Color Correction settings.
     */
    fun openDigitalWellbeingOrColorSettings(context: Context) {
        val candidates = listOf(
            // Google Digital Wellbeing
            Intent().setClassName(
                "com.google.android.apps.wellbeing",
                "com.google.android.apps.wellbeing.settings.TopLevelSettingsActivity"
            ),
            // Samsung Digital Wellbeing
            Intent().setClassName(
                "com.samsung.android.forest",
                "com.samsung.android.forest.home.HomeActivity"
            ),
            // Android Accessibility Color/Vision settings
            Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
        )

        for (intent in candidates) {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            val opened = runCatching {
                context.startActivity(intent)
                true
            }.getOrDefault(false)
            if (opened) return
        }
    }
}
