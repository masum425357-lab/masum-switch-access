package com.masum.switchaccess

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Switch
import android.widget.TextView

class MainActivity : Activity() {

    private lateinit var statusText: TextView
    private lateinit var enableSwitch: Switch

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(buildUi())
    }

    override fun onResume() {
        super.onResume()
        refresh()
    }

    private fun buildUi(): ScrollView {
        val scroll = ScrollView(this)
        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(24), dp(40), dp(24), dp(32))
        }
        scroll.addView(container)

        val title = TextView(this).apply {
            text = "Masum Switch Access"
            textSize = 26f
            gravity = Gravity.CENTER
        }
        container.addView(title)

        statusText = TextView(this).apply {
            textSize = 15f
            gravity = Gravity.CENTER
            setPadding(0, dp(12), 0, dp(24))
        }
        container.addView(statusText)

        enableSwitch = Switch(this).apply {
            text = "Switch Access"
            textSize = 18f
            setOnCheckedChangeListener { _, isChecked ->
                KeyMappingStore.setEnabled(this@MainActivity, isChecked)
                refreshStatus()
            }
        }
        container.addView(enableSwitch, fullWidthParams())

        val settingsButton = Button(this).apply {
            text = "Settings"
            setOnClickListener {
                startActivity(Intent(this@MainActivity, SettingsActivity::class.java))
            }
        }
        container.addView(settingsButton, fullWidthParams())

        val note = TextView(this).apply {
            text = "Turn Switch Access on or off here. Open Settings to assign physical buttons."
            textSize = 14f
            setPadding(0, dp(24), 0, 0)
        }
        container.addView(note)

        return scroll
    }

    private fun refresh() {
        enableSwitch.isChecked = KeyMappingStore.isEnabled(this)
        refreshStatus()
    }

    private fun refreshStatus() {
        statusText.text = if (KeyMappingStore.isEnabled(this)) {
            "Switch Access: ON"
        } else {
            "Switch Access: OFF"
        }
    }

    private fun fullWidthParams(): LinearLayout.LayoutParams =
        LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply { setMargins(0, dp(8), 0, dp(8)) }

    private fun dp(value: Int): Int =
        (value * resources.displayMetrics.density).toInt()
}
