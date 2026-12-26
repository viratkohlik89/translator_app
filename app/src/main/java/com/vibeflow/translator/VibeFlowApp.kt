package com.vibeflow.translator

import android.app.Application
import com.vibeflow.translator.di.AppContainer
import com.vibeflow.translator.service.BubbleNotificationHelper

class VibeFlowApp : Application() {

    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        BubbleNotificationHelper.createNotificationChannel(this)
    }
}
