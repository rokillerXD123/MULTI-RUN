package com.multirun.bubble

import android.app.Application
import android.os.Build
import android.webkit.WebView
import androidx.core.app.CoreComponentFactory

class MultiRunFactory : CoreComponentFactory() {
    override fun instantiateApplication(cl: ClassLoader, className: String): Application {
        try {
            if (Build.VERSION.SDK_INT >= 28) {
                val proc = Application.getProcessName()
                if (proc != null && proc.contains(":")) {
                    WebView.setDataDirectorySuffix(proc.replace(Regex("[^A-Za-z0-9_.]"), "_"))
                }
            }
        } catch (t: Throwable) {
        }
        return super.instantiateApplication(cl, className)
    }
}
