package com.commutecheck.app

import android.app.Application
import com.commutecheck.app.domain.CarConnectionMonitor
import com.commutecheck.app.service.CarConnectionPeriodicWorker

class CommuteApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        CarConnectionMonitor.start(this)
        // Safety net for wireless Android Auto, where no power event exists.
        CarConnectionPeriodicWorker.schedule(this)
    }
}
