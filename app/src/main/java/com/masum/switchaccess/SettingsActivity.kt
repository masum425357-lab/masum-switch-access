package com.masum.switchaccess

import android.Manifest
import android.app.Activity
import android.content.ComponentName
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.view.KeyEvent
import android.view.accessibility.AccessibilityManager
import android.view.accessibility.AccessibilityServiceInfo
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast

class SettingsActivity : Activity() {

    private lateinit var statusText: TextView
    private lateinit var captureHintText: TextView
    private lateinit var readerStatusText: TextView
    private lateinit var readerListContainer: LinearLayout
    private val actionButtons = mutableMapOf<KeyMappingStore.Action, Button>()
    private lateinit var saveButton: Button
    private lateinit var cancelButton: Button

    private var capturingAction: KeyMappingStore.Action? = null
    private var pendingKeyCode = 0

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(buildUi())
        loadScreenReaders()
    }

    override fun onResume() {
        super.onResume()
        refreshButtons()
        refreshStatus()
        refreshCaptureState()
        loadScreenReaders()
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

        val readerTitle = TextView(this).apply {
            text = "Screen reader"
            textSize = 20f
            gravity = Gravity.CENTER
            setPadding(0, dp(8), 0, dp(8))
        }
        container.addView(readerTitle)

        readerStatusText = TextView(this).apply {
            textSize = 14f
            gravity = Gravity.CENTER
            setPadding(0, 0, 0, dp(10))
        }
        container.addView(readerStatusText)

        readerListContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }
        container.addView(readerListContainer)

        val refreshReadersButton = Button(this).apply {
            text = "Refresh screen reader list"
            setOnClickListener { loadScreenReaders() }
        }
        container.addView(refreshReadersButton, fullWidthParams())

        val settingsButton = Button(this).apply {
            text = "Open Accessibility Settings"
            setOnClickListener {
                startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
            }
        }
        container.addView(settingsButton, fullWidthParams())

        val instructions = TextView(this).apply {
            text = "Tap an action, press the physical button, then press Save to keep it."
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

        captureHintText = TextView(this).apply {
            textSize = 15f
            gravity = Gravity.CENTER
            setPadding(0, dp(10), 0, dp(10))
        }
        container.addView(captureHintText, fullWidthParams())

        saveButton = Button(this).apply {
            text = "Save captured button"
            setOnClickListener { saveCapture() }
        }
        container.addView(saveButton, fullWidthParams())

        cancelButton = Button(this).apply {
            text = "Cancel capture"
            setOnClickListener { cancelCapture() }
        }
        container.addView(cancelButton, fullWidthParams())

        val clearButton = Button(this).apply {
            text = "Clear all mappings"
            setOnClickListener {
                KeyMappingStore.Action.entries.forEach { action ->
                    KeyMappingStore.setKey(this@SettingsActivity, action, 0)
                }
                capturingAction = null
                pendingKeyCode = 0
                refreshButtons()
                refreshCaptureState()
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

    private fun loadScreenReaders() {
        if (!::readerListContainer.isInitialized || !::readerStatusText.isInitialized) return
        readerListContainer.removeAllViews()

        val permissionGranted = checkSelfPermission(Manifest.permission.WRITE_SECURE_SETTINGS) ==
            PackageManager.PERMISSION_GRANTED
        readerStatusText.text = if (permissionGranted) {
            "Direct toggle is ready."
        } else {
            "Direct toggle needs one-time ADB permission:\n" +
                "adb shell pm grant $packageName android.permission.WRITE_SECURE_SETTINGS"
        }

        val manager = getSystemService(AccessibilityManager::class.java)
        val readers = manager?.getInstalledAccessibilityServiceList().orEmpty()
            .filter {
                (it.feedbackType and AccessibilityServiceInfo.FEEDBACK_SPOKEN) != 0
            }
            .mapNotNull { info ->
                val serviceInfo = info.resolveInfo?.serviceInfo ?: return@mapNotNull null
                if (serviceInfo.packageName == packageName) return@mapNotNull null
                val label = serviceInfo.loadLabel(packageManager).toString()
                val component = ComponentName(serviceInfo.packageName, serviceInfo.name)
                    .flattenToString()
                label to component
            }
            .distinctBy { it.second }
            .sortedBy { it.first.lowercase() }

        if (readers.isEmpty()) {
            val empty = TextView(this).apply {
                text = "No screen readers found. Install one, then refresh this list."
                textSize = 14f
                setPadding(0, dp(8), 0, dp(8))
            }
            readerListContainer.addView(empty)
            return
        }

        val selected = KeyMappingStore.getSelectedScreenReader(this)
        readers.forEach { (label, component) ->
            val button = Button(this).apply {
                text = if (component == selected) "\u2713 $label" else label
                setOnClickListener {
                    KeyMappingStore.setSelectedScreenReader(this@SettingsActivity, component)
                    loadScreenReaders()
                    Toast.makeText(
                        this@SettingsActivity,
                        "$label selected for the toggle button",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
            readerListContainer.addView(button, fullWidthParams())
        }
    }

    private fun beginCapture(action: KeyMappingStore.Action) {
        capturingAction = action
        pendingKeyCode = 0
        refreshCaptureState()
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        val action = capturingAction
        if (action != null && event.action == KeyEvent.ACTION_DOWN) {
            pendingKeyCode = event.keyCode
            refreshCaptureState()
            return true
        }
        return super.dispatchKeyEvent(event)
    }

    private fun saveCapture() {
        if (pendingKeyCode == 0) {
            Toast.makeText(this, "Press a switch first, then Save", Toast.LENGTH_SHORT).show()
            return
        }
        val action = capturingAction
        if (action == null) {
            Toast.makeText(this, "Tap an action first", Toast.LENGTH_SHORT).show()
            return
        }
        KeyMappingStore.setKey(this, action, pendingKeyCode)
        Toast.makeText(
            this,
            "${action.label} = ${KeyMappingStore.keyLabel(pendingKeyCode)}",
            Toast.LENGTH_SHORT
        ).show()
        capturingAction = null
        pendingKeyCode = 0
        refreshButtons()
        refreshCaptureState()
    }

    private fun cancelCapture() {
        capturingAction = null
        pendingKeyCode = 0
        refreshButtons()
        refreshCaptureState()
    }

    private fun refreshCaptureState() {
        if (!::saveButton.isInitialized || !::captureHintText.isInitialized) return
        val action = capturingAction
        when {
            action == null -> {
                captureHintText.text = ""
                saveButton.isEnabled = false
                cancelButton.isEnabled = false
            }
            pendingKeyCode == 0 -> {
                captureHintText.text = "Press the physical button for: ${action.label}"
                saveButton.isEnabled = false
                cancelButton.isEnabled = true
            }
            else -> {
                captureHintText.text =
                    "Captured: ${KeyMappingStore.keyLabel(pendingKeyCode)} \u2014 press Save to keep it"
                saveButton.isEnabled = true
                cancelButton.isEnabled = true
            }
        }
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
            "Accessibility service: OFF \u2014 enable it in Android Settings"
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
