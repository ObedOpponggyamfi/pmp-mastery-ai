package com.pmpmastery.ai.app

import android.app.Application
import com.pmpmastery.ai.core.data.Backup

class PmpApp : Application() {
    lateinit var container: AppContainer; private set
    override fun onCreate() { super.onCreate(); Backup.applyPending(this); container = AppContainer(this); container.start() }
}
