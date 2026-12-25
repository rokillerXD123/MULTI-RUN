package com.multirun.bubble

import android.app.ActivityManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.util.Log

/**
 * Runs in the engine process (":black") as a foreground service, so Android keeps that process alive.
 * It also writes a memory sample to the log every 2 seconds (tag "MultiRunMem"); the crash-log
 * screen uses these samples to show how much memory was free when an app died.
 */
class KeepAliveService : Service() {
    private val handler = Handler(Looper.getMainLooper())

    private val sampler = object : Runnable {
        override fun run() {
            try {
                val am = getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
                val mi = ActivityManager.MemoryInfo()
                am.getMemoryInfo(mi)
                Log.i(
                    "MultiRunMem",
                    "free=" + (mi.availMem / 1048576) + " threshold=" + (mi.threshold / 1048576) + " low=" + mi.lowMemory
                )
            } catch (t: Throwable) {
            }
            handler.postDelayed(this, 2000)
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        goForeground()
        handler.post(sampler)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        goForeground()
        return START_STICKY
    }

    override fun onDestroy() {
        handler.removeCallbacks(sampler)
        super.onDestroy()
    }

    private fun goForeground() {
        try {
            val chId = "multirun_engine"
            if (Build.VERSION.SDK_INT >= 26) {
                val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                nm.createNotificationChannel(NotificationChannel(chId, "Multi Run engine", NotificationManager.IMPORTANCE_MIN))
            }
            val b = if (Build.VERSION.SDK_INT >= 26) Notification.Builder(this, chId) else Notification.Builder(this)
            val n = b.setContentTitle("Multi Run engine is running")
                .setContentText("Keeps your cloned apps fast")
                .setSmallIcon(android.R.drawable.ic_menu_info_details)
                .build()
            startForeground(4712, n)
        } catch (t: Throwable) {
        }
    }
}
