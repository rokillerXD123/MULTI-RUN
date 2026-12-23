package com.multirun.bubble

import android.app.Activity
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.Log
import top.niunaijun.blackbox.BlackBoxCore

class GhostActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val pkg = intent.getStringExtra("mr_pkg")
        val user = intent.getIntExtra("mr_user", 0)
        finish()
        if (pkg != null) {
            Handler(Looper.getMainLooper()).postDelayed({
                try {
                    Log.e("MultiRunFactory", "guard: relaunch " + pkg + " user=" + user)
                    BlackBoxCore.get().launchApk(pkg, user)
                } catch (t: Throwable) {
                    Log.e("MultiRunFactory", "guard: relaunch failed " + t)
                }
            }, 400)
        }
    }
}
