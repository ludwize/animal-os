package com.ludwize.animalcare

import android.app.Application
import com.ludwize.animalcare.data.Backup
import com.ludwize.animalcare.data.Prefs
import com.ludwize.animalcare.data.Store
import com.ludwize.animalcare.remind.Scheduler
import com.ludwize.animalcare.update.SelfUpdate

class App : Application() {
    override fun onCreate() {
        super.onCreate()
        Prefs.init(this)
        Store.init(this)
        Prefs.resolveMode(Store.db.value)
        SelfUpdate.init(this)
        Scheduler.createChannel(this)
        Scheduler.reschedule(this)
        Backup.schedule(this)
    }
}
