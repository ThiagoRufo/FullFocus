package com.fullfocus.app

import android.app.Application
import com.fullfocus.app.data.AppRepository
import com.fullfocus.app.data.FullFocusRepository
import com.fullfocus.app.data.UsageStatsRepository

class FullFocusApplication : Application() {

    lateinit var focusRepository: FullFocusRepository
        private set

    lateinit var appRepository: AppRepository
        private set

    lateinit var usageStatsRepository: UsageStatsRepository
        private set

    override fun onCreate() {
        super.onCreate()
        focusRepository = FullFocusRepository.getInstance(this)
        appRepository = AppRepository(this)
        usageStatsRepository = UsageStatsRepository(this, appRepository)
    }
}
