package co.tusome.cbe

import android.app.Application
import co.tusome.cbe.platform.AppContextHolder

class TusomeApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        AppContextHolder.applicationContext = this
    }
}
