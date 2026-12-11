package com.multirun.bubble

import android.app.Activity
import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.text.InputFilter
import android.text.InputType
import android.view.Gravity
import android.view.ViewGroup
import android.view.WindowManager
import android.view.inputmethod.EditorInfo
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView

class RenameActivity : Activity() {
    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()

    private fun rounded(color: Int, r: Int): GradientDrawable =
        GradientDrawable().apply {
            cornerRadius = dp(r).toFloat()
            setColor(color)
        }

    private fun accent(user: Int): Int = when (user) {
        0 -> 0xFF4285F4.toInt()
        1 -> 0xFF34A853.toInt()
        2 -> 0xFFFB8C00.toInt()
        3 -> 0xFFAB47BC.toInt()
        else -> 0xFF00ACC1.toInt()
    }

    private fun txt(text: String, size: Float, color: Int, bold: Boolean = false): TextView =
        TextView(this).apply {
            this.text = text
            textSize = size
            setTextColor(color)
            if (bold) setTypeface(typeface, Typeface.BOLD)
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.setBackgroundDrawable(ColorDrawable(0xB3000000.toInt()))
        window.setSoftInputMode(
            WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE or WindowManager.LayoutParams.SOFT_INPUT_ADJUST_PAN
        )
        val user = intent.getIntExtra("user", 0)
        val key = "uname_" + user
        val prefs = getSharedPreferences("bubble", Context.MODE_PRIVATE)

        val root = FrameLayout(this)
        root.setOnClickListener { finish() }

        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(18), dp(20), dp(16))
            background = rounded(0xFF1E2430.toInt(), 22)
            isClickable = true
        }
        card.addView(txt("Name for User " + user, 18f, Color.WHITE, true))
        card.addView(txt("Shown in the bubble panel (up to 20 letters)", 12f, 0xFF9AA0A6.toInt()).apply {
            setPadding(0, dp(2), 0, dp(12))
        })

        val edit = EditText(this).apply {
            setText(prefs.getString(key, "") ?: "")
            hint = "User " + user
            setHintTextColor(0xFF7F8794.toInt())
            setTextColor(Color.WHITE)
            textSize = 16f
            inputType = InputType.TYPE_CLASS_TEXT
            imeOptions = EditorInfo.IME_ACTION_DONE
            setSingleLine(true)
            filters = arrayOf<InputFilter>(InputFilter.LengthFilter(20))
            background = rounded(0xFF2B3342.toInt(), 12)
            setPadding(dp(14), dp(12), dp(14), dp(12))
            setSelection(text.length)
        }
        card.addView(edit)

        fun save() {
            val n = edit.text.toString().trim()
            val ed = prefs.edit()
            if (n.isEmpty()) ed.remove(key) else ed.putString(key, n)
            ed.apply()
            finish()
        }

        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.END or Gravity.CENTER_VERTICAL
            setPadding(0, dp(16), 0, 0)
        }
        val reset = txt("Reset", 14f, 0xFF9AA0A6.toInt(), true).apply {
            setPadding(dp(14), dp(10), dp(14), dp(10))
            setOnClickListener {
                prefs.edit().remove(key).apply()
                finish()
            }
        }
        val cancel = txt("Cancel", 14f, Color.WHITE, true).apply {
            setPadding(dp(14), dp(10), dp(14), dp(10))
            setOnClickListener { finish() }
        }
        val saveBtn = txt("Save", 14f, Color.WHITE, true).apply {
            gravity = Gravity.CENTER
            setPadding(dp(22), dp(10), dp(22), dp(10))
            background = rounded(accent(user), 20)
            setOnClickListener { save() }
        }
        row.addView(reset)
        row.addView(cancel)
        row.addView(saveBtn)
        card.addView(row)

        edit.setOnEditorActionListener { _, id, _ ->
            if (id == EditorInfo.IME_ACTION_DONE) {
                save()
                true
            } else {
                false
            }
        }

        root.addView(
            card,
            FrameLayout.LayoutParams((resources.displayMetrics.widthPixels * 0.88).toInt(), ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER)
        )
        setContentView(root)
        edit.requestFocus()
    }
}
