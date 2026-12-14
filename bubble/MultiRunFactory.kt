package com.multirun.bubble

import android.app.Application
import android.os.Build
import android.os.SystemClock
import android.util.Log
import android.webkit.WebView
import androidx.core.app.CoreComponentFactory
import java.io.File

class MultiRunFactory : CoreComponentFactory() {
    override fun instantiateApplication(cl: ClassLoader, className: String): Application {
        var proc: String? = null
        try {
            if (Build.VERSION.SDK_INT >= 28) proc = Application.getProcessName()
        } catch (t: Throwable) {
        }
        if (proc == null) {
            try {
                proc = File("/proc/self/cmdline").readText().trim { it <= ' ' }
            } catch (t: Throwable) {
            }
        }
        var note = "none"
        try {
            if (Build.VERSION.SDK_INT >= 28 && proc != null && proc.contains(":")) {
                val suffix = proc.replace(Regex("[^A-Za-z0-9_]"), "_")
                WebView.setDataDirectorySuffix(suffix)
                note = "suffix=" + suffix
            } else {
                note = "no suffix (main process or unknown name)"
            }
        } catch (t: Throwable) {
            note = "failed: " + t
        }
        var sinceStart = -1L
        try {
            if (Build.VERSION.SDK_INT >= 24) {
                sinceStart = SystemClock.elapsedRealtime() - android.os.Process.getStartElapsedRealtime()
            }
        } catch (t: Throwable) {
        }
        Log.e("MultiRunFactory", "pid=" + android.os.Process.myPid() + " proc=" + proc + " " + note + " startup=" + sinceStart + "ms")
        return super.instantiateApplication(cl, className)
    }
}
