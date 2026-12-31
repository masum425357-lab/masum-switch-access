package com.masum.switchaccess

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.view.KeyEvent
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast

class SettingsActivity : Activity() {

    private lateinit var statusText: TextView
    private val actionButtons = mutableMapOf<KeyMappingStore.Action, Button>()
    private var capturingAction: KeyMappingStore.Action? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(buildUi())
    }

    override fun onResume() {
        super.onResume()
        refreshButtons()
        refreshStatus()
    }

    private fun buildUi(): ScrollView {
        val scroll = ScrollView(this)
        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(24), dp(32), dp(24), dp(32))
        }
        scroll.addView(container)

        val title = TextView(this).apply {
            text = "Button Settings"
            textSize = 24f
            gravity = Gravity.CENTER
        }
        container.addView(title)

        statusText = TextView(this).apply {
            textSize = 15f
            gravity = Gravity.CENTER
            setPadding(0, dp(12), 0, dp(20))
        }
        container.addView(statusText)

        val settingsButton = Button(this).apply {
            text = "Open Accessibility Settings"
            setOnClickListener {
                startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
            }
        }
        container.addView(settingsButton, fullWidthParams())

        val instructions = TextView(this).apply {
            text = "Tap an action, then press the physical button you want to use."
            textSize = 15f
            setPadding(0, dp(20), 0, dp(12))
        }
        container.addView(instructions)

        KeyMappingStore.Action.entries.forEach { action ->
            val button = Button(this).apply {
                setOnClickListener { beginCapture(action) }
            }
            actionButtons[action] = button
            container.addView(button, fullWidthParams())
        }

        val clearButton = Button(this).apply {
            text = "Clear all mappings"
            setOnClickListener {
                KeyMappingStore.Action.entries.forEach { action ->
                    KeyMappingStore.setKey(this@SettingsActivity, action, 0)
                }
                refreshButtons()
            }
        }
        container.addView(clearButton, fullWidthParams())

        val note = TextView(this).apply {
            text = "Power, Home, Back and Recents may be reserved by Android and cannot always be remapped."
            textSize = 13f
            setPadding(0, dp(20), 0, 0)
        }
        container.addView(note)

        return scroll
    }

    private fun beginCapture(action: KeyMappingStore.Action) {
        capturingAction = action
        statusText.text = "Press a physical button for: ${action.label}"
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        val action = capturingAction
        if (action != null && event.action == KeyEvent.ACTION_DOWN) {
            KeyMappingStore.setKey(this, action, event.keyCode)
            capturingAction = null
            Toast.makeText(
                this,
                "${action.label} = ${KeyMappingStore.keyLabel(event.keyCode)}",
                Toast.LENGTH_SHORT
            ).show()
            refreshButtons()
            refreshStatus()
            return true
        }
        return super.dispatchKeyEvent(event)
    }

    private fun refreshButtons() {
        actionButtons.forEach { (action, button) ->
            val key = KeyMappingStore.getKey(this, action)
            button.text = "${action.label}: ${KeyMappingStore.keyLabel(key)}"
        }
    }

    private fun refreshStatus() {
        val serviceOn = SwitchAccessService.instance != null
        statusText.text = if (serviceOn) {
            "Accessibility service: ON"
        } else {
            "Accessibility service: OFF — enable it in Android Settings"
        }
    }

    private fun fullWidthParams(): LinearLayout.LayoutParams =
        LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply { setMargins(0, dp(6), 0, dp(6)) }

    private fun dp(value: Int): Int =
        (value * resources.displayMetrics.density).toInt()
}
