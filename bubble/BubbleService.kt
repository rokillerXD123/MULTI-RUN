package com.multirun.bubble

import android.app.ActivityManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.Drawable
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
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.Switch
import android.widget.TextView
import top.niunaijun.blackbox.BlackBoxCore

class BubbleService : Service() {
    private class Running(val user: Int, val label: String, val task: ActivityManager.AppTask, val index: Int)

    private val MATCH = ViewGroup.LayoutParams.MATCH_PARENT
    private val WRAP = ViewGroup.LayoutParams.WRAP_CONTENT
    private val PANEL_BG = 0xF2161B22.toInt()
    private val ROW_BG = 0x1AFFFFFF
    private val TXT = 0xFFF1F3F4.toInt()
    private val SUB = 0xFF9AA0A6.toInt()
    private val NEUTRAL = 0xFF455A64.toInt()

    private lateinit var wm: WindowManager
    private var bubble: TextView? = null
    private var bubbleBg: GradientDrawable? = null
    private var panel: View? = null
    private var card: LinearLayout? = null
    private var panelLp: WindowManager.LayoutParams? = null
    private var panelMaxH = 0
    private var ramText: TextView? = null
    private var ramFill: View? = null
    private var ramRest: View? = null
    private var transp = 0
    private var autoDim = true
    private var dimmed = false
    private var settingsOpen = false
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

    // ---------- helpers ----------

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()

    private fun overlayType(): Int =
        if (Build.VERSION.SDK_INT >= 26) WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        else WindowManager.LayoutParams.TYPE_PHONE

    private fun rounded(color: Int, r: Int, stroke: Int = 0, strokeW: Int = 0): GradientDrawable =
        GradientDrawable().apply {
            cornerRadius = dp(r).toFloat()
            setColor(color)
            if (strokeW > 0) setStroke(dp(strokeW), stroke)
        }

    private fun withAlpha(color: Int, a: Int): Int = (color and 0x00FFFFFF) or (a shl 24)

    private fun txt(text: String, size: Float, color: Int, bold: Boolean = false): TextView =
        TextView(this).apply {
            this.text = text
            textSize = size
            setTextColor(color)
            if (bold) setTypeface(typeface, Typeface.BOLD)
        }

    private fun pill(label: String, fill: Int, textColor: Int, onTap: () -> Unit): TextView =
        txt(label, 14f, textColor, true).apply {
            gravity = Gravity.CENTER
            setPadding(dp(16), dp(11), dp(16), dp(11))
            background = rounded(fill, 22)
            setOnClickListener { onTap() }
        }

    private fun accent(user: Int): Int = when (user) {
        0 -> 0xFF4285F4.toInt()
        1 -> 0xFF34A853.toInt()
        2 -> 0xFFFB8C00.toInt()
        3 -> 0xFFAB47BC.toInt()
        else -> 0xFF00ACC1.toInt()
    }

    private fun userTitle(user: Int): String {
        val n = getSharedPreferences("bubble", Context.MODE_PRIVATE).getString("uname_" + user, null)
        return if (n.isNullOrBlank()) "User " + user else "User " + user + " \u00B7 " + n
    }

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

    // ---------- running tasks ----------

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

    // ---------- bubble ----------

    private fun updateBubble() {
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

    private fun showBubble() {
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

    // ---------- RAM ----------

    private fun updateRam() {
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

    // ---------- panel ----------

    private fun togglePanel() {
        if (panel != null) hidePanel() else showPanel()
    }

    private fun hidePanel() {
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

    private fun fitPanel() {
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

    private fun renameUser(user: Int) {
        hidePanel()
        val i = Intent(this, RenameActivity::class.java)
        i.putExtra("user", user)
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        try { startActivity(i) } catch (t: Throwable) {}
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

    private fun separator(): View = View(this).apply {
        setBackgroundColor(0x66FFFFFF)
        layoutParams = LinearLayout.LayoutParams(MATCH, dp(2)).apply { setMargins(0, dp(10), 0, dp(2)) }
    }

    private fun userHeader(user: Int, runningCount: Int): View {
        val h = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(4), dp(12), dp(4), dp(4))
            setOnClickListener { renameUser(user) }
        }
        val dot = View(this).apply {
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(accent(user))
            }
            layoutParams = LinearLayout.LayoutParams(dp(10), dp(10)).apply { rightMargin = dp(8) }
        }
        val name = txt(userTitle(user), 14f, TXT, true).apply {
            layoutParams = LinearLayout.LayoutParams(0, WRAP, 1f)
        }
        h.addView(dot)
        h.addView(name)
        if (runningCount > 0) {
            h.addView(txt(runningCount.toString() + " running", 11f, 0xFF34A853.toInt()).apply {
                setPadding(0, 0, dp(10), 0)
            })
        }
        h.addView(txt("\u270E", 15f, SUB))
        return h
    }

    private fun iconFor(info: ApplicationInfo, name: String, user: Int): View {
        val size = dp(38)
        val d: Drawable? = try { info.loadIcon(packageManager) } catch (t: Throwable) { null }
        if (d != null) {
            return ImageView(this).apply {
                setImageDrawable(d)
                layoutParams = LinearLayout.LayoutParams(size, size)
            }
        }
        return txt(name.take(1).uppercase(), 16f, Color.WHITE, true).apply {
            gravity = Gravity.CENTER
            background = rounded(accent(user), 19)
            layoutParams = LinearLayout.LayoutParams(size, size)
        }
    }

    private fun appRow(
        info: ApplicationInfo, name: String, user: Int, run: Running?, isCur: Boolean,
        onTap: () -> Unit, onClose: () -> Unit
    ): View {
        val line = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(8), dp(8), dp(8), dp(8))
            background = if (isCur) rounded(withAlpha(accent(user), 0x40), 12, accent(user), 2) else rounded(ROW_BG, 12)
            layoutParams = LinearLayout.LayoutParams(MATCH, WRAP).apply { setMargins(0, dp(4), 0, 0) }
            setOnClickListener { onTap() }
        }
        line.addView(iconFor(info, name, user))
        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, WRAP, 1f).apply { leftMargin = dp(10) }
        }
        col.addView(txt(name, 15f, TXT, isCur))
        if (isCur) {
            col.addView(txt("You are here", 11f, accent(user), true))
        } else if (run != null) {
            col.addView(txt("\u25CF Running", 11f, 0xFF34A853.toInt()))
        } else {
            col.addView(txt("Tap to open", 11f, SUB))
        }
        line.addView(col)
        if (run != null) {
            val x = txt("\u2715", 15f, 0xFFEA4335.toInt(), true).apply {
                gravity = Gravity.CENTER
                setPadding(dp(13), dp(8), dp(13), dp(8))
                background = rounded(0x22EA4335, 16)
                layoutParams = LinearLayout.LayoutParams(WRAP, WRAP).apply { leftMargin = dp(8) }
                setOnClickListener { onClose() }
            }
            line.addView(x)
        }
        return line
    }

    private fun transpText(p: Int): String =
        "Bubble transparency  " + p + "%" + (if (p > 90) "  (max 90 so you can find it)" else "")

    private fun showPanel() {
        wake()
        bubble?.visibility = View.INVISIBLE
        val running = runningTasks()
        val cur = running.firstOrNull { it.index == 0 }
        val dm = resources.displayMetrics
        val width = (dm.widthPixels * 0.9).toInt()
        val maxH = (dm.heightPixels * 0.82).toInt()

        val cardView = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = rounded(PANEL_BG, 22, 0x33FFFFFF, 1)
            setPadding(dp(14), dp(12), dp(14), dp(12))
        }

        // header
        val head = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val titleCol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, WRAP, 1f)
        }
        titleCol.addView(txt("Multi Run", 18f, TXT, true))
        val sub = if (cur != null) userTitle(cur.user) + "  \u203A  " + cur.label else "No clone in front"
        titleCol.addView(txt(sub, 12f, if (cur != null) accent(cur.user) else SUB))
        head.addView(titleCol)
        head.addView(txt("\u2715", 18f, SUB).apply {
            setPadding(dp(14), dp(6), dp(4), dp(6))
            setOnClickListener { hidePanel() }
        })
        cardView.addView(head)

        // RAM card
        val ramBox = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(12), dp(10), dp(12), dp(10))
            background = rounded(ROW_BG, 12)
            layoutParams = LinearLayout.LayoutParams(MATCH, WRAP).apply { setMargins(0, dp(10), 0, 0) }
        }
        val rt = txt("", 13f, TXT, true)
        val track = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            background = rounded(0x33FFFFFF, 3)
            layoutParams = LinearLayout.LayoutParams(MATCH, dp(6)).apply { setMargins(0, dp(8), 0, 0) }
        }
        val fillV = View(this).apply { layoutParams = LinearLayout.LayoutParams(0, MATCH, 50f) }
        val restV = View(this).apply { layoutParams = LinearLayout.LayoutParams(0, MATCH, 50f) }
        track.addView(fillV)
        track.addView(restV)
        ramBox.addView(rt)
        ramBox.addView(track)
        ramText = rt
        ramFill = fillV
        ramRest = restV
        cardView.addView(ramBox)
        updateRam()

        // settings (folded)
        val settingsHead = txt(
            if (settingsOpen) "\u2699  Settings  \u25B4" else "\u2699  Settings  \u25BE", 13f, SUB, true
        ).apply { setPadding(dp(4), dp(10), dp(4), dp(4)) }
        val settingsBox = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(12), dp(8), dp(12), dp(10))
            background = rounded(ROW_BG, 12)
            visibility = if (settingsOpen) View.VISIBLE else View.GONE
        }
        val tLabel = txt(transpText(transp), 12f, SUB)
        val bar = SeekBar(this).apply {
            max = 100
            progress = transp
            try {
                progressTintList = ColorStateList.valueOf(0xFF4285F4.toInt())
                thumbTintList = ColorStateList.valueOf(0xFF4285F4.toInt())
            } catch (t: Throwable) {}
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(s: SeekBar?, p: Int, fromUser: Boolean) {
                    transp = p
                    tLabel.text = transpTex
