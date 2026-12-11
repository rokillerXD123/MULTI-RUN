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
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.TextView
import top.niunaijun.blackbox.BlackBoxCore

class Running(val user: Int, val label: String, val task: ActivityManager.AppTask, val index: Int)

class BubbleService : Service() {
    val MATCH = ViewGroup.LayoutParams.MATCH_PARENT
    val WRAP = ViewGroup.LayoutParams.WRAP_CONTENT
    val PANEL_BG = 0xF2161B22.toInt()
    val ROW_BG = 0x1AFFFFFF
    val TXT = 0xFFF1F3F4.toInt()
    val SUB = 0xFF9AA0A6.toInt()
    val NEUTRAL = 0xFF455A64.toInt()

    lateinit var wm: WindowManager
    var bubble: TextView? = null
    var bubbleBg: GradientDrawable? = null
    var panel: View? = null
    var card: LinearLayout? = null
    var panelLp: WindowManager.LayoutParams? = null
    var panelMaxH = 0
    var ramText: TextView? = null
    var ramFill: View? = null
    var ramRest: View? = null
    var transp = 0
    var autoDim = true
    var dimmed = false
    var settingsOpen = false
    lateinit var bubbleLp: WindowManager.LayoutParams
    val handler = Handler(Looper.getMainLooper())

    val tick = object : Runnable {
        override fun run() {
            updateBubble()
            updateRam()
            handler.postDelayed(this, 1500)
        }
    }

    val dimRunnable = Runnable {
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

    fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()

    fun overlayType(): Int =
        if (Build.VERSION.SDK_INT >= 26) WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        else WindowManager.LayoutParams.TYPE_PHONE

    fun rounded(color: Int, r: Int, stroke: Int = 0, strokeW: Int = 0): GradientDrawable =
        GradientDrawable().apply {
            cornerRadius = dp(r).toFloat()
            setColor(color)
            if (strokeW > 0) setStroke(dp(strokeW), stroke)
        }

    fun withAlpha(color: Int, a: Int): Int = (color and 0x00FFFFFF) or (a shl 24)

    fun txt(text: String, size: Float, color: Int, bold: Boolean = false): TextView =
        TextView(this).apply {
            this.text = text
            textSize = size
            setTextColor(color)
            if (bold) setTypeface(typeface, Typeface.BOLD)
        }

    fun pill(label: String, fill: Int, textColor: Int, onTap: () -> Unit): TextView =
        txt(label, 14f, textColor, true).apply {
            gravity = Gravity.CENTER
            setPadding(dp(16), dp(11), dp(16), dp(11))
            background = rounded(fill, 22)
            setOnClickListener { onTap() }
        }

    fun accent(user: Int): Int = when (user) {
        0 -> 0xFF4285F4.toInt()
        1 -> 0xFF34A853.toInt()
        2 -> 0xFFFB8C00.toInt()
        3 -> 0xFFAB47BC.toInt()
        else -> 0xFF00ACC1.toInt()
    }

    fun userTitle(user: Int): String {
        val n = getSharedPreferences("bubble", Context.MODE_PRIVATE).getString("uname_" + user, null)
        return if (n.isNullOrBlank()) "User " + user else "User " + user + " \u00B7 " + n
    }

    fun baseAlpha(): Float = 1f - minOf(transp, 90) / 100f

    fun applyAlpha() {
        bubble?.alpha = if (dimmed) minOf(baseAlpha(), 0.3f) else baseAlpha()
    }

    fun wake() {
        dimmed = false
        applyAlpha()
        handler.removeCallbacks(dimRunnable)
        if (autoDim) handler.postDelayed(dimRunnable, 3000)
    }

    fun startAsForeground() {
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

    fun taskLabel(t: ActivityManager.AppTask): String {
        return try {
            val info = t.taskInfo
            val td = info.javaClass.getField("taskDescription").get(info) ?: return ""
            (td.javaClass.getMethod("getLabel").invoke(td) as? String) ?: ""
        } catch (e: Throwable) {
            ""
        }
    }

    fun runningTasks(): List<Running> {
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

    fun findRunning(list: List<Running>, user: Int, name: String): Running? =
        list.firstOrNull {
            it.user == user && it.label.isNotEmpty() &&
                (it.label.equals(name, true) || it.label.contains(name, true) || name.contains(it.label, true))
        }

    fun updateBubble() {
        val tv = bubble ?: return
        val cur = runningTasks().firstOrNull { it.index == 0 }
        if (cur != null) {
            tv.text = "U" + cur.user
            bubbleBg?.setColor(accent(cur.user))
        } else {
            tv.text = "M"
            bubbleBg?.setColor(NEUTRAL)
        }
    }

    fun showBubble() {
        val size = dp(48)
        val bg = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(NEUTRAL)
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

    fun updateRam() {
        val t = ramText ?: return
        val am = getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val mi = ActivityManager.MemoryInfo()
        am.getMemoryInfo(mi)
        val freeMb = mi.availMem / 1048576
        val total = mi.totalMem.toDouble()
        val totalGb = total / 1073741824.0
        val frac = if (total > 0) mi.availMem / total else 1.0
        val pct = Math.round(frac * 100).toInt()
        val color = when {
            mi.lowMemory || frac < 0.10 -> 0xFFEA4335.toInt()
            frac < 0.20 -> 0xFFFB8C00.toInt()
            else -> 0xFF34A853.toInt()
        }
        t.text = "RAM free  " + freeMb + " MB  (" + pct + "%)  of " + String.format("%.1f", totalGb) + " GB" +
            (if (mi.lowMemory) "  LOW" else "")
        t.setTextColor(color)
        val f = ramFill
        val r = ramRest
        if (f != null && r != null) {
            val used = (100 - pct).coerceIn(2, 98).toFloat()
            (f.layoutParams as LinearLayout.LayoutParams).weight = used
            (r.layoutParams as LinearLayout.LayoutParams).weight = 100f - used
            f.background = rounded(color, 3)
            f.requestLayout()
        }
    }

    fun togglePanel() {
        if (panel != null) hidePanel() else showPanel()
    }

    fun hidePanel() {
        val had = panel != null
        panel?.let { try { wm.removeView(it) } catch (e: Exception) {} }
        panel = null
        card = null
        panelLp = null
        ramText = null
        ramFill = null
        ramRest = null
        bubble?.visibility = View.VISIBLE
        if (had && bubble != null) wake()
    }

    fun fitPanel() {
        val c = card ?: return
        val lp = panelLp ?: return
        c.measure(
            View.MeasureSpec.makeMeasureSpec(lp.width, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(panelMaxH, View.MeasureSpec.AT_MOST)
        )
        lp.height = minOf(c.measuredHeight, panelMaxH)
        if (panel != null) {
            try { wm.updateViewLayout(c, lp) } catch (e: Exception) {}
        }
    }

    fun renameUser(user: Int) {
        hidePanel()
        val i = Intent(this, RenameActivity::class.java)
        i.putExtra("user", user)
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        try { startActivity(i) } catch (t: Throwable) {}
    }

    fun closeApp(run: Running, pkg: String, user: Int) {
        try { run.task.finishAndRemoveTask() } catch (t: Throwable) {}
        try {
            val core = BlackBoxCore.get()
            core.javaClass.getMethod("stopPackage", String::class.java, Integer.TYPE).invoke(core, pkg, user)
        } catch (t: Throwable) {}
        hidePanel()
        handler.postDelayed({ if (panel == null && bubble != null) showPanel() }, 600)
    }
}
