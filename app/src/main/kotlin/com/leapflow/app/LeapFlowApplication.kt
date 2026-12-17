package com.leapflow.app

import android.app.Application
import com.leapflow.app.core.data.LeapFlowStore

class LeapFlowApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        LeapFlowStore.initialize(this)
    }
}
