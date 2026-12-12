package com.multirun.bubble

import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.Drawable
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.Switch
import top.niunaijun.blackbox.BlackBoxCore

fun BubbleService.separator(): View = View(this).apply {
    setBackgroundColor(0x66FFFFFF)
    layoutParams = LinearLayout.LayoutParams(MATCH, dp(2)).apply { setMargins(0, dp(10), 0, dp(2)) }
}

fun BubbleService.userHeader(user: Int, runningCount: Int): View {
    val h = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        setPadding(dp(4), dp(12), dp(4), dp(4))
        setOnClickListener { renameUser(user) }
    }
    val dot = View(this).apply {
        background = rounded(accent(user), 5)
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

fun BubbleService.iconFor(info: ApplicationInfo, name: String, user: Int): View {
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

fun BubbleService.appRow(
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

fun BubbleService.transpText(p: Int): String =
    "Bubble transparency  " + p + "%" + (if (p > 90) "  (max 90 so you can find it)" else "")

fun BubbleService.showPanel() {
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
                tLabel.text = transpText(p)
                applyAlpha()
            }
            override fun onStartTrackingTouch(s: SeekBar?) {}
            override fun onStopTrackingTouch(s: SeekBar?) {
                getSharedPreferences("bubble", Context.MODE_PRIVATE).edit().putInt("transp", transp).apply()
            }
        })
    }
    val autoRow = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        setPadding(0, dp(8), 0, 0)
    }
    autoRow.addView(txt("Auto-dim the bubble", 14f, TXT).apply {
        layoutParams = LinearLayout.LayoutParams(0, WRAP, 1f)
    })
    autoRow.addView(Switch(this).apply {
        isChecked = autoDim
        setOnCheckedChangeListener { _, on ->
            autoDim = on
            getSharedPreferences("bubble", Context.MODE_PRIVATE).edit().putBoolean("autodim", on).apply()
            wake()
        }
    })
    settingsBox.addView(tLabel)
    settingsBox.addView(bar)
    settingsBox.addView(autoRow)
    settingsBox.addView(pill("View last crash log", 0x22FFFFFF, TXT) { hidePanel(); showCrashLog() }.apply {
        layoutParams = LinearLayout.LayoutParams(MATCH, WRAP).apply { topMargin = dp(10) }
    })
    settingsHead.setOnClickListener {
        settingsOpen = !settingsOpen
        settingsBox.visibility = if (settingsOpen) View.VISIBLE else View.GONE
        settingsHead.text = if (settingsOpen) "\u2699  Settings  \u25B4" else "\u2699  Settings  \u25BE"
        fitPanel()
    }
    cardView.addView(settingsHead)
    cardView.addView(settingsBox)

    val body = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
    var shown = 0
    var groups = 0
    for (user in 0..9) {
        val apps = try { BlackBoxCore.get().getInstalledApplications(0, user) } catch (t: Throwable) { null }
        if (apps == null || apps.isEmpty()) continue
        if (groups > 0) body.addView(separator())
        groups++
        body.addView(userHeader(user, running.count { it.user == user }))
        for (info in apps) {
            shown++
            val pkg = info.packageName
            val name = try { info.loadLabel(packageManager).toString() } catch (t: Throwable) { pkg }
            val run = findRunning(running, user, name)
            val isCur = run != null && cur != null && run === cur
            val open: () -> Unit = { try { BlackBoxCore.get().launchApk(pkg, user) } catch (t: Throwable) {} }
            body.addView(appRow(info, name, user, run, isCur, {
                hidePanel()
                if (!isCur) {
                    if (run != null) {
                        try { run.task.moveToFront() } catch (t: Throwable) { open() }
                    } else {
                        open()
                    }
                }
            }, {
                if (run != null) closeApp(run, pkg, user)
            }))
        }
    }
    if (shown == 0) {
        body.addView(txt("No cloned apps yet", 14f, SUB).apply { setPadding(dp(4), dp(16), dp(4), dp(16)) })
    }
    val scroll = ScrollView(this).apply {
        addView(body)
        isVerticalScrollBarEnabled = false
        layoutParams = LinearLayout.LayoutParams(MATCH, 0, 1f)
    }
    cardView.addView(scroll)

    val foot = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        setPadding(0, dp(12), 0, 0)
    }
    val hide = pill("Hide bubble", 0x22FFFFFF, TXT) { hidePanel(); stopSelf() }
    hide.layoutParams = LinearLayout.LayoutParams(0, WRAP, 1f).apply { rightMargin = dp(6) }
    val close = pill("Close", 0xFF4285F4.toInt(), Color.WHITE) { hidePanel() }
    close.layoutParams = LinearLayout.LayoutParams(0, WRAP, 1f).apply { leftMargin = dp(6) }
    foot.addView(hide)
    foot.addView(close)
    cardView.addView(foot)

    cardView.setOnTouchListener { _, e ->
        if (e.action == MotionEvent.ACTION_OUTSIDE) hidePanel()
        false
    }

    val lp = WindowManager.LayoutParams(
        width, WRAP, overlayType(),
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
            WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
            WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH,
        PixelFormat.TRANSLUCENT
    ).apply { gravity = Gravity.CENTER }
    card = cardView
    panelLp = lp
    panelMaxH = maxH
    fitPanel()
    panel = cardView
    cardView.alpha = 0f
    wm.addView(cardView, lp)
    cardView.animate().alpha(1f).setDuration(140).start()
}
