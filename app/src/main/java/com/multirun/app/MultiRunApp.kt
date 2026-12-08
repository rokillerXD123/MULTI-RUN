package com.multirun.app

import android.app.Application
import android.content.Context
import top.niunaijun.blackbox.BlackBoxCore
import top.niunaijun.blackbox.app.configuration.ClientConfiguration

class MultiRunApp : Application() {
    companion object { var initError: String? = null }

    override fun attachBaseContext(base: Context) {
        super.attachBaseContext(base)
        try {
            BlackBoxCore.get().doAttachBaseContext(base, object : ClientConfiguration() {
                override fun getHostPackageName(): String = base.packageName
            })
        } catch (t: Throwable) { initError = "attach: $t" }
    }

    override fun onCreate() {
        super.onCreate()
        try { BlackBoxCore.get().doCreate() } catch (t: Throwable) { initError = "create: $t" }
    }
}
