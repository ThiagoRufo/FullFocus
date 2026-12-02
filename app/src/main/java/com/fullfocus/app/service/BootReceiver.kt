package com.fullfocus.app.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.fullfocus.app.data.FullFocusRepository

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action == Intent.ACTION_BOOT_COMPLETED) {
            val repo = FullFocusRepository.getInstance(context)
            repo.checkAndAdvanceSession()
            repo.pruneExpiredGrants()
        }
    }
}
