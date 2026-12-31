package online.fujinet.go.intv

import android.app.Application

class App : Application() {
    override fun onCreate() {
        super.onCreate()
        Session.init(this)
    }
}
