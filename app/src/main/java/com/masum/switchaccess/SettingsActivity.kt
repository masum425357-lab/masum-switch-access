package com.masum.switchaccess

import android.accessibilityservice.AccessibilityServiceInfo
import android.app.Activity
import android.content.ComponentName
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.text.InputType
import android.view.Gravity
import android.view.KeyEvent
import android.view.accessibility.AccessibilityManager
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast

class SettingsActivity : Activity() {

    private lateinit var statusText: TextView
    private lateinit var captureHintText: TextView
    private lateinit var readerInput: EditText
    private lateinit var readerListContainer: LinearLayout
    private val actionButtons = mutableMapOf<KeyMappingStore.Action, Button>()
    private lateinit var saveButton: Button
    private lateinit var cancelButton: Button

    private var capturingAction: KeyMappingStore.Action? = null
    private var pendingKeyCode = 0
    private var pendingReader: String? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        pendingReader = KeyMappingStore.getSelectedScreenReader(this)
        setContentView(buildUi())
        loadScreenReaders()
    }

    override fun onResume() {
        super.onResume()
        if (pendingReader == null) {
            pendingReader = KeyMappingStore.getSelectedScreenReader(this)
        }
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
            text = "Choose screen reader"
            textSize = 20f
            gravity = Gravity.CENTER
            setPadding(0, dp(8), 0, dp(8))
        }
        container.addView(readerTitle)

        val readerInstructions = TextView(this).apply {
            text = "Tap the box below and press the physical button you want to use. Then choose a screen reader and save."
            textSize = 14f
            gravity = Gravity.CENTER
            setPadding(0, 0, 0, dp(8))
        }
        container.addView(readerInstructions)

        readerInput = EditText(this).apply {
            hint = "Tap here, then press your button"
            textSize = 16f
            gravity = Gravity.CENTER
            isSingleLine = true
            inputType = InputType.TYPE_NULL
            setShowSoftInputOnFocus(false)
            setOnClickListener { beginCapture(KeyMappingStore.Action.TOGGLE_SCREEN_READER) }
            setOnFocusChangeListener { _, hasFocus ->
                if (hasFocus) beginCapture(KeyMappingStore.Action.TOGGLE_SCREEN_READER)
            }
        }
        container.addView(readerInput, fullWidthParams())

        readerListContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }
        container.addView(readerListContainer)

        val saveReaderButton = Button(this).apply {
            text = "Save screen reader button"
            setOnClickListener { saveScreenReaderSetting() }
        }
        container.addView(saveReaderButton, fullWidthParams())

        val settingsButton = Button(this).apply {
            text = "Open Accessibility Settings"
            setOnClickListener {
                startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
            }
        }
        container.addView(settingsButton, fullWidthParams())

        val otherTitle = TextView(this).apply {
            text = "Other button actions"
            textSize = 20f
            gravity = Gravity.CENTER
            setPadding(0, dp(24), 0, dp(8))
        }
        container.addView(otherTitle)

        val instructions = TextView(this).apply {
            text = "Tap an action, press the physical button, then press Save to keep it."
            textSize = 15f
            setPadding(0, dp(8), 0, dp(12))
        }
        container.addView(instructions)

        KeyMappingStore.Action.entries
            .filter { it != KeyMappingStore.Action.TOGGLE_SCREEN_READER }
            .forEach { action ->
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
        if (!::readerListContainer.isInitialized) return
        readerListContainer.removeAllViews()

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
                text = "No screen readers found. Install one, then reopen this screen."
                textSize = 14f
                gravity = Gravity.CENTER
                setPadding(0, dp(8), 0, dp(8))
            }
            readerListContainer.addView(empty)
            return
        }

        readers.forEach { (label, component) ->
            val button = Button(this).apply {
                text = if (component == pendingReader) "\u2713 $label" else label
                setOnClickListener {
                    pendingReader = component
                    loadScreenReaders()
                    Toast.makeText(
                        this@SettingsActivity,
                        "$label selected. Press Save to keep it.",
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

    private fun saveScreenReaderSetting() {
        if (pendingKeyCode == 0) {
            Toast.makeText(this, "Press your physical button in the box first", Toast.LENGTH_SHORT).show()
            return
        }
        val reader = pendingReader
            ?: KeyMappingStore.getSelectedScreenReader(this)
        if (reader.isNullOrBlank()) {
            Toast.makeText(this, "Choose a screen reader first", Toast.LENGTH_SHORT).show()
            return
        }
        KeyMappingStore.setSelectedScreenReader(this, reader)
        KeyMappingStore.setKey(this, KeyMappingStore.Action.TOGGLE_SCREEN_READER, pendingKeyCode)
        pendingReader = reader
        capturingAction = null
        pendingKeyCode = 0
        refreshButtons()
        refreshCaptureState()
        loadScreenReaders()
        Toast.makeText(this, "Screen reader button saved", Toast.LENGTH_SHORT).show()
    }

    private fun saveCapture() {
        val action = capturingAction
        if (action == KeyMappingStore.Action.TOGGLE_SCREEN_READER) {
            saveScreenReaderSetting()
            return
        }
        if (pendingKeyCode == 0) {
            Toast.makeText(this, "Press a switch first, then Save", Toast.LENGTH_SHORT).show()
            return
        }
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
        refreshReaderInput()
    }

    private fun refreshReaderInput() {
        if (!::readerInput.isInitialized) return
        val label = when {
            capturingAction == KeyMappingStore.Action.TOGGLE_SCREEN_READER && pendingKeyCode != 0 ->
                KeyMappingStore.keyLabel(pendingKeyCode)
            capturingAction == KeyMappingStore.Action.TOGGLE_SCREEN_READER ->
                "Press your button..."
            else -> KeyMappingStore.keyLabel(
                KeyMappingStore.getKey(this, KeyMappingStore.Action.TOGGLE_SCREEN_READER)
            )
        }
        if (readerInput.text.toString() != label) {
            readerInput.setText(label)
            readerInput.setSelection(label.length)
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
