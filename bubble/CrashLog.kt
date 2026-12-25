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
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private var crashView: View? = null
private var marker: String? = null

/** One memory sample written by KeepAliveService, e.g. "MultiRunMem: free=812 threshold=190 low=false". */
private val MEM_SAMPLE = Regex("""MultiRunMem.*free=(\d+) threshold=(\d+) low=(\w+)""")

private fun collapse(lines: List<String>): List<String> {
    val out = ArrayList<String>()
    var last = ""
    var count = 0
    for (l in lines) {
        val k = if (l.length > 19) l.substring(19) else l
        if (k == last) {
            count++
        } else {
            if (count > 1) out.add("    ... repeated " + count + " times")
            out.add(l)
            last = k
            count = 1
        }
    }
    if (count > 1) out.add("    ... repeated " + count + " times")
    return out
}

/** For every "App Died" line, report the last memory sample taken before it. */
private fun memoryAtDeaths(lines: List<String>): List<String> {
    var free = -1L
    var threshold = 0L
    val out = ArrayList<String>()
    for (l in lines) {
        val m = MEM_SAMPLE.find(l)
        if (m != null) {
            free = m.groupValues[1].toLong()
            threshold = m.groupValues[2].toLong()
        } else if (free >= 0 && l.contains("BProcessManager") && l.contains("App Died")) {
            val time = if (l.length >= 14) l.substring(6, 14) else "?"
            val pkg = l.substringAfter("App Died: ", "?")
            out.add("  " + time + "  " + pkg + "   free " + free + " MB, headroom " + (free - threshold) + " MB")
        }
    }
    return out
}

fun BubbleService.readCrashLog(): String {
    val cmd: Array<String> = if (marker != null) {
        arrayOf("logcat", "-d", "-v", "time", "-T", marker!!)
    } else {
        arrayOf("logcat", "-d", "-v", "time", "-t", "8000")
    }
    val lines: List<String> = try {
        val p = Runtime.getRuntime().exec(cmd)
        p.inputStream.bufferedReader().readLines()
    } catch (t: Throwable) {
        return "Could not read the log: " + t
    }
    val fac = lines.filter { it.contains("MultiRunFactory") && !it.contains("bind passthrough") && !it.contains("webview folder slot") }
    val engineStarts = fac.count { it.contains("proc=com.multirun.app:black") }
    val assigns = fac.count { it.contains("assign ") }
    val stale = fac.count { it.contains("dropped stale") }
    val skipped = fac.count { it.contains("skipped: engine still holds") }
    val guards = fac.count { it.contains("guard: refused") }
    val timeline = lines.filter {
        (it.contains("MultiRunFactory") && (it.contains("assign ") || it.contains("pid=") || it.contains("dropped stale") ||
            it.contains("skipped:") || it.contains("guard"))) ||
            (it.contains("BProcessManager") && (it.contains("App Died") || it.contains("initProcess"))) ||
            it.contains("FATAL EXCEPTION")
    }
    val facText = if (timeline.isEmpty()) {
        "FIX CHECK: nothing recorded since Start fresh\n\n"
    } else {
        "FIX CHECK: engine started " + engineStarts + "x, slot assignments " + assigns +
            ", stale dropped " + stale + ", slots skipped " + skipped + ", guard refusals " + guards + "\n\n" +
            "TIMELINE (App Died with no FATAL EXCEPTION just before it = Android probably closed it):\n" +
            timeline.takeLast(50).joinToString("\n") + "\n\n"
    }
    val deaths = memoryAtDeaths(lines)
    val memText = if (deaths.isEmpty()) {
        ""
    } else {
        "MEMORY WHEN APPS DIED (headroom = free memory minus the level where Android starts closing apps; " +
            "near 0 or negative = Android ran out of memory, large = something else closed the app):\n" +
            deaths.takeLast(25).joinToString("\n") + "\n\n"
    }
    var idx = -1
    for (i in lines.indices) {
        val l = lines[i]
        if (l.contains("FATAL EXCEPTION") || l.contains("Fatal signal")) idx = i
    }
    val head = if (marker != null) "Showing only what happened after you tapped Start fresh.\n\n" else "Showing the recent log. Tap Start fresh, then open the app, then Refresh.\n\n"
    if (idx >= 0) {
        val from = maxOf(0, idx - 2)
        val to = minOf(lines.size, idx + 30)
        return head + facText + memText + "CRASH FOUND:\n" + collapse(lines.subList(from, to)).joinToString("\n")
    }
    val errs = lines.filter { (it.contains(" E/") || it.contains(" F/")) && !it.contains("MultiRunFactory") }
    if (errs.isEmpty()) return head + facText + memText + "No error lines found."
    val shown = collapse(errs).takeLast(20)
    return head + facText + memText + "No crash found. Last distinct error lines:\n\n" + shown.joinToString("\n")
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
    cardView.addView(txt("Crash log", 16f, TXT, true))
    cardView.addView(txt("1) Tap Start fresh  2) Open the app that fails  3) Open this screen, tap Refresh, then Copy.", 11f, SUB).apply {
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

    fun btn(label: String, fill: Int, tap: () -> Unit): TextView {
        val b = pill(label, fill, Color.WHITE, tap)
        b.layoutParams = LinearLayout.LayoutParams(0, WRAP, 1f).apply { setMargins(dp(3), 0, dp(3), 0) }
        return b
    }
    val row1 = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        setPadding(0, dp(10), 0, 0)
    }
    row1.addView(btn("Start fresh", 0xFFFB8C00.toInt()) {
        marker = SimpleDateFormat("MM-dd HH:mm:ss.SSS", Locale.US).format(Date())
        logText = readCrashLog()
        logView.text = logText
        Toast.makeText(this, "Marked. Now open the app, then come back and tap Refresh.", Toast.LENGTH_LONG).show()
        hideCrashLog()
    })
    row1.addView(btn("Refresh", 0x33FFFFFF) {
        logText = readCrashLog()
        logView.text = logText
        scroll.scrollTo(0, 0)
    })
    cardView.addView(row1)
    val row2 = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        setPadding(0, dp(6), 0, 0)
    }
    row2.addView(btn("Copy", 0xFF34A853.toInt()) {
        val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText("Multi Run crash log", logText))
        Toast.makeText(this, "Copied", Toast.LENGTH_SHORT).show()
    })
    row2.addView(btn("Close", 0xFF4285F4.toInt()) { hideCrashLog() })
    cardView.addView(row2)

    val lp = WindowManager.LayoutParams(
        width, height, overlayType(),
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
        PixelFormat.TRANSLUCENT
    ).apply { gravity = Gravity.CENTER }
    crashView = cardView
    wm.addView(cardView, lp)
}
