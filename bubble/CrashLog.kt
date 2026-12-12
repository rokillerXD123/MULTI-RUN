package com.multirun.bubble

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast

private var crashView: View? = null

fun BubbleService.readCrashLog(): String {
    val lines: List<String> = try {
        val p = Runtime.getRuntime().exec(arrayOf("logcat", "-d", "-v", "time", "-t", "5000"))
        p.inputStream.bufferedReader().readLines()
    } catch (t: Throwable) {
        return "Could not read the log: " + t
    }
    var idx = -1
    for (i in lines.indices) {
        val l = lines[i]
        if (l.contains("FATAL EXCEPTION") || l.contains("Fatal signal")) idx = i
    }
    if (idx >= 0) {
        val from = maxOf(0, idx - 2)
        val to = minOf(lines.size, idx + 45)
        return lines.subList(from, to).joinToString("\n")
    }
    val errs = lines.filter { it.contains(" E/") || it.contains(" F/") }
    return "No crash found in the log. Last error lines:\n\n" + errs.takeLast(40).joinToString("\n")
}

fun BubbleService.hideCrashLog() {
    crashView?.let { try { wm.removeView(it) } catch (e: Exception) {} }
    crashView = null
}

fun BubbleService.showCrashLog() {
    hideCrashLog()
    val dm = resources.displayMetrics
    val width = (dm.widthPixels * 0.94).toInt()
    val height = (dm.heightPixels * 0.8).toInt()
    var logText = readCrashLog()

    val cardView = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        background = rounded(PANEL_BG, 18, 0x33FFFFFF, 1)
        setPadding(dp(12), dp(12), dp(12), dp(12))
    }
    cardView.addView(txt("Last crash log", 16f, TXT, true))
    cardView.addView(txt("Open the app that crashed first, then open this screen. Tap Copy and paste it into the chat.", 11f, SUB).apply {
        setPadding(0, dp(2), 0, dp(8))
    })
    val logView = TextView(this).apply {
        this.text = logText
        textSize = 10f
        typeface = Typeface.MONOSPACE
        setTextColor(0xFFD7DBE0.toInt())
    }
    val scroll = ScrollView(this).apply {
        addView(logView)
        background = rounded(0x33000000, 10)
        setPadding(dp(8), dp(8), dp(8), dp(8))
        layoutParams = LinearLayout.LayoutParams(MATCH, 0, 1f)
    }
    cardView.addView(scroll)

    val row = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        setPadding(0, dp(10), 0, 0)
    }
    fun btn(label: String, fill: Int, tap: () -> Unit): TextView {
        val b = pill(label, fill, Color.WHITE, tap)
        b.layoutParams = LinearLayout.LayoutParams(0, WRAP, 1f).apply { setMargins(dp(3), 0, dp(3), 0) }
        return b
    }
    row.addView(btn("Refresh", 0x33FFFFFF) {
        logText = readCrashLog()
        logView.text = logText
        scroll.scrollTo(0, 0)
    })
    row.addView(btn("Copy", 0xFF34A853.toInt()) {
        val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText("Multi Run crash log", logText))
        Toast.makeText(this, "Copied", Toast.LENGTH_SHORT).show()
    })
    row.addView(btn("Close", 0xFF4285F4.toInt()) { hideCrashLog() })
    cardView.addView(row)

    val lp = WindowManager.LayoutParams(
        width, height, overlayType(),
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
        PixelFormat.TRANSLUCENT
    ).apply { gravity = Gravity.CENTER }
    crashView = cardView
    wm.addView(cardView, lp)
}
