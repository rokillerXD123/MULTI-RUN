package com.multirun.bubble

import android.app.Activity
import android.app.AlertDialog
import android.content.Context
import android.os.Bundle
import android.text.InputFilter
import android.text.InputType
import android.view.WindowManager
import android.widget.EditText

class RenameActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val user = intent.getIntExtra("user", 0)
        val prefs = getSharedPreferences("bubble", Context.MODE_PRIVATE)
        val edit = EditText(this).apply {
            setText(prefs.getString("uname_" + user, "") ?: "")
            hint = "User " + user
            inputType = InputType.TYPE_CLASS_TEXT
            setSingleLine(true)
            filters = arrayOf<InputFilter>(InputFilter.LengthFilter(20))
            setSelection(text.length)
        }
        val dialog = AlertDialog.Builder(this)
            .setTitle("Name for User " + user)
            .setView(edit)
            .setPositiveButton("Save") { _, _ ->
                val n = edit.text.toString().trim()
                val ed = prefs.edit()
                if (n.isEmpty()) ed.remove("uname_" + user) else ed.putString("uname_" + user, n)
                ed.apply()
            }
            .setNegativeButton("Cancel", null)
            .setNeutralButton("Reset") { _, _ -> prefs.edit().remove("uname_" + user).apply() }
            .create()
        dialog.setOnDismissListener { finish() }
        dialog.window?.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_VISIBLE)
        dialog.show()
    }
}
