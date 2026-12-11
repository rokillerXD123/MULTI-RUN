package com.multirun.bubble

import android.app.ActivityManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.TextView
import top.niunaijun.blackbox.BlackBoxCore

class BubbleService : Service() {
    private class Running(val user: Int, val label: String, val task: ActivityManager.AppTask, val index: Int)

    private lateinit var wm: WindowManager
    private var bubble: TextView? = null
    private var bubbleBg: GradientDrawable? = null
    private var panel: View? = null
    private var ramView: TextView? = null
    private var transp = 0
    private var autoDim = true
    private var dimmed = false
    private lateinit var bubbleLp: WindowManager.LayoutParams
    private val handler = Handler(Looper.getMainLooper())
    private val tick = object : Runnable {
        override fun run() {
            updateBubble()
            updateRam()
            handler.postDelayed(this, 1500)
        }
    }
    private val dimRunnable = Runnable {
        if (autoDim && panel == null) {
            dimmed = true
            applyAlpha()
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        startAsForeground()
        return START_STICKY
    }

    override fun onCreate() {
        super.onCreate()
        wm = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        val prefs = getSharedPreferences("bubble", Context.MODE_PRIVATE)
        transp = prefs.getInt("transp", 0)
        autoDim = prefs.getBoolean("autodim", true)
        startAsForeground()
        showBubble()
        handler.post(tick)
    }

    override fun onDestroy() {
        hidePanel()
        handler.removeCallbacksAndMessages(null)
        bubble?.let { try { wm.removeView(it) } catch (e: Exception) {} }
        bubble = null
        super.onDestroy()
    }

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()

    private fun overlayType(): Int =
        if (Build.VERSION.SDK_INT >= 26) WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        else WindowManager.LayoutParams.TYPE_PHONE

    private fun baseAlpha(): Float = 1f - minOf(transp, 90) / 100f

    private fun applyAlpha() {
        bubble?.alpha = if (dimmed) minOf(baseAlpha(), 0.3f) else baseAlpha()
    }

    private fun wake() {
        dimmed = false
        applyAlpha()
        handler.removeCallbacks(dimRunnable)
        if (autoDim) handler.postDelayed(dimRunnable, 3000)
    }

    private fun startAsForeground() {
        val chId = "multirun_bubble"
        if (Build.VERSION.SDK_INT >= 26) {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            nm.createNotificationChannel(NotificationChannel(chId, "Multi Run bubble", NotificationManager.IMPORTANCE_LOW))
        }
        val b = if (Build.VERSION.SDK_INT >= 26) Notification.Builder(this, chId) else Notification.Builder(this)
        val n = b.setContentTitle("Multi Run bubble is on")
            .setContentText("Tap the floating icon to switch apps")
            .setSmallIcon(android.R.drawable.ic_menu_view)
            .build()
        startForeground(4711, n)
    }

    private fun userColor(user: Int): Int = when (user) {
        0 -> 0xCC1565C0.toInt()
        1 -> 0xCC2E7D32.toInt()
        2 -> 0xCCEF6C00.toInt()
        else -> 0xCC6A1B9A.toInt()
    }

    private fun userTitle(user: Int): String {
        val n = getSharedPreferences("bubble", Context.MODE_PRIVATE).getString("uname_" + user, null)
        return if (n.isNullOrBlank()) "User " + user else "User " + user + " \u00B7 " + n
    }

    private fun taskLabel(t: ActivityManager.AppTask): String {
        return try {
            val info = t.taskInfo
            val td = info.javaClass.getField("taskDescription").get(info) ?: return ""
            (td.javaClass.getMethod("getLabel").invoke(td) as? String) ?: ""
        } catch (e: Throwable) {
            ""
        }
    }

    private fun runningTasks(): List<Running> {
        val out = ArrayList<Running>()
        if (Build.VERSION.SDK_INT < 28) return out
        val am = getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val tasks = try { am.appTasks } catch (t: Throwable) { return out }
        val re = Regex("^\\[B(\\d+)\\]\\s*(.*)$")
        for ((i, t) in tasks.withIndex()) {
            val m = re.find(taskLabel(t)) ?: continue
            out.add(Running(m.groupValues[1].toInt(), m.groupValues[2], t, i))
        }
        return out
    }

    private fun findRunning(list: List<Running>, user: Int, name: String): Running? =
        list.firstOrNull {
            it.user == user && it.label.isNotEmpty() &&
                (it.label.equals(name, true) || it.label.contains(name, true) || name.contains(it.label, true))
        }

    private fun updateBubble() {
        val tv = bubble ?: return
        val cur = runningTasks().firstOrNull { it.index == 0 }
        if (cur != null) {
            tv.text = "U" + cur.user
            bubbleBg?.setColor(userColor(cur.user))
        } else {
            tv.text = "M"
            bubbleBg?.setColor(0xCC455A64.toInt())
        }
    }

    private fun updateRam() {
        val tv = ramView ?: return
        val am = getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val mi = ActivityManager.MemoryInfo()
        am.getMemoryInfo(mi)
        val freeMb = mi.availMem / 1048576
        val total = mi.totalMem.toDouble()
        val totalGb = total / 1073741824.0
        val frac = if (total > 0) mi.availMem / total else 1.0
        val pct = Math.round(frac * 100).toInt()
        tv.text = "RAM free: " + freeMb + " MB (" + pct + "%) of " + String.format("%.1f", totalGb) + " GB" +
            (if (mi.lowMemory) "  (LOW!)" else "")
        val color = when {
            mi.lowMemory || frac < 0.10 -> 0xFFC62828.toInt()
            frac < 0.20 -> 0xFFEF6C00.toInt()
            else -> 0xFF2E7D32.toInt()
        }
        tv.setTextColor(color)
    }

    private fun showBubble() {
        val size = dp(48)
        val bg = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(0xCC455A64.toInt())
            setStroke(dp(2), Color.WHITE)
        }
        bubbleBg = bg
        val tv = TextView(this).apply {
            text = "M"
            setTextColor(Color.WHITE)
            textSize = 17f
            gravity = Gravity.CENTER
            setTypeface(typeface, Typeface.BOLD)
            background = bg
        }
        bubbleLp = WindowManager.LayoutParams(
            size, size, overlayType(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        ).apply { gravity = Gravity.TOP or Gravity.START; x = dp(8); y = dp(200) }
        var sx = 0
        var sy = 0
        var tx = 0f
        var ty = 0f
        var moved = false
        tv.setOnTouchListener { _, e ->
            when (e.action) {
                MotionEvent.ACTION_DOWN -> {
                    sx = bubbleLp.x; sy = bubbleLp.y; tx = e.rawX; ty = e.rawY; moved = false
                    wake()
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = e.rawX - tx
                    val dy = e.rawY - ty
                    if (Math.abs(dx) > dp(6) || Math.abs(dy) > dp(6)) moved = true
                    if (moved) {
                        handler.removeCallbacks(dimRunnable)
                        bubbleLp.x = sx + dx.toInt()
                        bubbleLp.y = sy + dy.toInt()
                        wm.updateViewLayout(tv, bubbleLp)
                    }
                    true
                }
                MotionEvent.ACTION_UP -> {
                    if (!moved) togglePanel() else wake()
                    true
                }
                else -> false
            }
        }
        bubble = tv
        wm.addView(tv, bubbleLp)
        wake()
    }

    private fun row(label: String, current: Boolean = false, onTap: () -> Unit): TextView = TextView(this).apply {
        text = label
        textSize = 16f
        setTextColor(Color.BLACK)
        setPadding(dp(8), dp(12), dp(8), dp(12))
        if (current) {
            setBackgroundColor(0x33000000)
            setTypeface(typeface, Typeface.BOLD)
        }
        setOnClickListener { onTap() }
    }

    private fun divider(): View = View(this).apply {
        setBackgroundColor(0xFF616161.toInt())
        layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(2)).apply {
            setMargins(0, dp(10), 0, dp(6))
        }
    }

    private fun userHeader(user: Int): TextView = TextView(this).apply {
        text = userTitle(user) + "   \u270E"
        textSize = 14f
        setTextColor(Color.WHITE)
        setTypeface(typeface, Typeface.BOLD)
        setPadding(dp(10), dp(8), dp(10), dp(8))
        background = GradientDrawable().apply {
            cornerRadius = dp(8).toFloat()
            setColor(userColor(user))
        }
        setOnClickListener { renameUser(user) }
    }

    private fun renameUser(user: Int) {
        hidePanel()
        val i = Intent(this, RenameActivity::class.java)
        i.putExtra("user", user)
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        try { startActivity(i) } catch (t: Throwable) {}
    }

    private fun appRow(title: String, current: Boolean, run: Running?, pkg: String, user: Int, onTap: () -> Unit): View {
        val line = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val main = row(title, current, onTap)
        main.layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        line.addView(main)
        if (run != null) {
            val x = TextView(this).apply {
                this.text = "\u2715"
                textSize = 18f
                setTextColor(0xFFC62828.toInt())
                gravity = Gravity.CENTER
                setPadding(dp(14), dp(12), dp(14), dp(12))
                setOnClickListener { closeApp(run, pkg, user) }
            }
            line.addView(x)
        }
        return line
    }

    private fun closeApp(run: Running, pkg: String, user: Int) {
        try { run.task.finishAndRemoveTask() } catch (t: Throwable) {}
        try {
            val core = BlackBoxCore.get()
            core.javaClass.getMethod("stopPackage", String::class.java, Integer.TYPE).invoke(core, pkg, user)
        } catch (t: Throwable) {}
        hidePanel()
        handler.postDelayed({ if (panel == null && bubble != null) showPanel() }, 600)
    }

    private fun togglePanel() {
        if (panel != null) hidePanel() else showPanel()
    }

    private fun hidePanel() {
        val had = panel != null
        panel?.let { try { wm.removeView(it) } catch (e: Exception) {} }
        panel = null
        ramView = null
        if (had && bubble != null) wake()
    }

    private fun transpText(p: Int): String =
        "Bubble transparency: " + p + "%" + (if (p > 90) " (limit 90%, so you can still see it)" else "")

    private fun showPanel() {
        wake()
        val running = runningTasks()
        val cur = running.firstOrNull { it.index == 0 }
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(12), dp(12), dp(12), dp(12))
        }
        val header = if (cur != null) "You are in: " + userTitle(cur.user) + " \u2192 " + cur.label else "Switch to:"
        box.addView(TextView(this).apply { text = header; textSize = 13f; setTextColor(Color.GRAY) })

        val ram = TextView(this).apply {
            textSize = 14f
            setTypeface(typeface, Typeface.BOLD)
            setPadding(0, dp(6), 0, 0)
        }
        ramView = ram
        updateRam()
        box.addView(ram)

        val label = TextView(this).apply {
            text = transpText(transp)
            textSize = 13f
            setTextColor(Color.GRAY)
            setPadding(0, dp(10), 0, 0)
        }
        val bar = SeekBar(this).apply {
            max = 100
            progress = transp
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(s: SeekBar?, p: Int, fromUser: Boolean) {
                    transp = p
                    label.text = transpText(p)
                    applyAlpha()
                }
                override fun onStartTrackingTouch(s: SeekBar?) {}
                override fun onStopTrackingTouch(s: SeekBar?) {
                    getSharedPreferences("bubble", Context.MODE_PRIVATE).edit().putInt("transp", transp).apply()
                }
            })
        }
        box.addView(label)
        box.addView(bar)
        box.addView(row("Auto-dim: " + (if (autoDim) "ON" else "OFF") + "  (tap to change)") {
            autoDim = !autoDim
            getSharedPreferences("bubble", Context.MODE_PRIVATE).edit().putBoolean("autodim", autoDim).apply()
            hidePanel()
        })

        var count = 0
        var groups = 0
        for (user in 0..9) {
            val apps = try { BlackBoxCore.get().getInstalledApplications(0, user) } catch (t: Throwable) { null }
            if (apps == null || apps.isEmpty()) continue
            if (groups > 0) box.addView(divider())
            groups++
            box.addView(userHeader(user))
            for (info in apps) {
                count++
                val pkg = info.packageName
                val name = try { info.loadLabel(packageManager).toString() } catch (t: Throwable) { pkg }
                val run = findRunning(running, user, name)
                val isCur = run != null && cur != null && run === cur
                val title = (if (isCur) "\u25B6 " else "") + name + (if (run != null) "  \u2022" else "")
                val open: () -> Unit = { try { BlackBoxCore.get().launchApk(pkg, user) } catch (t: Throwable) {} }
                box.addView(appRow(title, isCur, run, pkg, user) {
                    hidePanel()
                    if (!isCur) {
                        if (run != null) {
                            try { run.task.moveToFront() } catch (t: Throwable) { open() }
                        } else {
                            open()
                        }
                    }
                })
            }
        }
        if (count == 0) box.addView(row("No cloned apps yet") {})
        box.addView(divider())
        box.addView(row("Close") { hidePanel() })
        box.addView(row("Hide bubble") { hidePanel(); stopSelf() })

        val root = ScrollView(this).apply {
            addView(box)
            background = GradientDrawable().apply {
                cornerRadius = dp(16).toFloat()
                setColor(0xF2FFFFFF.toInt())
            }
            setOnTouchListener { _, e ->
                if (e.action == MotionEvent.ACTION_OUTSIDE) hidePanel()
                false
            }
        }
        val dm = resources.displayMetrics
        val lp = WindowManager.LayoutParams(
            (dm.widthPixels * 0.8).toInt(),
            if (count > 3) (dm.heightPixels * 0.72).toInt() else WindowManager.LayoutParams.WRAP_CONTENT,
            overlayType(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH,
            PixelFormat.TRANSLUCENT
        ).apply { gravity = Gravity.CENTER }
        panel = root
        wm.addView(root, lp)
    }
}
