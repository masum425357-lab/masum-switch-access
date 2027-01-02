package com.masum.switchaccess

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.content.ComponentName
import android.content.Intent
import android.graphics.Path
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.KeyEvent
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityManager
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.Toast

class SwitchAccessService : AccessibilityService() {
    companion object {
        private const val HOLD_DURATION_MS = 3000L
        private const val TOGGLE_PAGE_DELAY_MS = 700L
        private const val TOGGLE_RETRY_DELAY_MS = 500L
        private const val TOGGLE_MAX_RETRIES = 6
        var instance: SwitchAccessService? = null
            private set
    }

    private val handler = Handler(Looper.getMainLooper())
    private var holdKeyCode: Int? = null
    private var holdTriggered = false
    private var holdRunnable: Runnable? = null
    private var pendingToggleComponent: ComponentName? = null
    private var toggleRetryCount = 0

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
    }

    override fun onDestroy() {
        cancelHold()
        pendingToggleComponent = null
        if (instance === this) instance = null
        super.onDestroy()
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) = Unit
    override fun onInterrupt() = Unit

    override fun onKeyEvent(event: KeyEvent): Boolean {
        if (!KeyMappingStore.isEnabled(this)) return false
        val action = KeyMappingStore.actionForKey(this, event.keyCode) ?: return false
        if (action == KeyMappingStore.Action.ACCESSIBILITY_BUTTON) {
            return handleHoldAction(event) { triggerAccessibilityButton() }
        }
        if (action == KeyMappingStore.Action.TOGGLE_SCREEN_READER) {
            return handlePassThroughHold(event) { toggleSelectedScreenReader() }
        }
        if (event.action != KeyEvent.ACTION_DOWN) return false
        return when (action) {
            KeyMappingStore.Action.NEXT_ITEM -> event.repeatCount > 0 || navigate(true)
            KeyMappingStore.Action.PREVIOUS_ITEM -> event.repeatCount > 0 || navigate(false)
            KeyMappingStore.Action.SCROLL_DOWN, KeyMappingStore.Action.SCROLL_FORWARD -> scroll(true)
            KeyMappingStore.Action.SCROLL_BACKWARD -> scroll(false)
            KeyMappingStore.Action.CLICK -> clickFocused()
            KeyMappingStore.Action.SCREEN_READER_SETTINGS -> openScreenReaderSettings()
            KeyMappingStore.Action.ACCESSIBILITY_BUTTON,
            KeyMappingStore.Action.TOGGLE_SCREEN_READER -> false
        }
    }

    private fun navigate(forward: Boolean): Boolean {
        val manager = getSystemService(AccessibilityManager::class.java)
        if (manager?.isTouchExplorationEnabled == true) {
            val metrics = resources.displayMetrics
            val left = metrics.widthPixels * 0.30f
            val right = metrics.widthPixels * 0.70f
            val y = metrics.heightPixels * 0.50f
            val path = Path().apply {
                moveTo(if (forward) right else left, y)
                lineTo(if (forward) left else right, y)
            }
            val gesture = GestureDescription.Builder()
                .addStroke(GestureDescription.StrokeDescription(path, 0L, 160L))
                .build()
            if (dispatchGesture(gesture, null, null)) return true
        }
        val root = rootInActiveWindow ?: return false
        val nodes = mutableListOf<AccessibilityNodeInfo>()
        collectFocusable(root, nodes)
        if (nodes.isEmpty()) return false
        val current = nodes.indexOfFirst { it.isAccessibilityFocused }
        val next = when {
            current < 0 -> if (forward) 0 else nodes.lastIndex
            forward -> (current + 1) % nodes.size
            else -> (current - 1 + nodes.size) % nodes.size
        }
        return nodes[next].performAction(AccessibilityNodeInfo.ACTION_ACCESSIBILITY_FOCUS)
    }

    private fun handleHoldAction(event: KeyEvent, onTrigger: () -> Boolean): Boolean {
        when (event.action) {
            KeyEvent.ACTION_DOWN -> {
                if (holdKeyCode != event.keyCode) {
                    cancelHold()
                    holdKeyCode = event.keyCode
                    holdRunnable = Runnable {
                        if (!holdTriggered) {
                            holdTriggered = true
                            onTrigger()
                        }
                    }.also { handler.postDelayed(it, HOLD_DURATION_MS) }
                }
                return true
            }
            KeyEvent.ACTION_UP -> {
                if (holdKeyCode == event.keyCode) cancelHold()
                return true
            }
        }
        return false
    }

    private fun handlePassThroughHold(event: KeyEvent, onTrigger: () -> Boolean): Boolean {
        when (event.action) {
            KeyEvent.ACTION_DOWN -> {
                if (holdKeyCode != event.keyCode) {
                    cancelHold()
                    holdKeyCode = event.keyCode
                    holdRunnable = Runnable {
                        if (!holdTriggered) {
                            holdTriggered = true
                            onTrigger()
                        }
                    }.also { handler.postDelayed(it, HOLD_DURATION_MS) }
                }
                return false
            }
            KeyEvent.ACTION_UP -> {
                if (holdKeyCode == event.keyCode) cancelHold()
                return false
            }
        }
        return false
    }

    private fun cancelHold() {
        holdRunnable?.let(handler::removeCallbacks)
        holdRunnable = null
        holdKeyCode = null
        holdTriggered = false
    }

    private fun triggerAccessibilityButton(): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            if (performGlobalAction(GLOBAL_ACTION_ACCESSIBILITY_SHORTCUT)) return true
        }
        return openScreenReaderSettings()
    }

    private fun toggleSelectedScreenReader(): Boolean {
        val selected = KeyMappingStore.getSelectedScreenReader(this)
        if (selected.isNullOrBlank()) {
            toast("Select a screen reader in Settings first")
            return false
        }
        val component = ComponentName.unflattenFromString(selected)
        if (component == null) {
            toast("The selected screen reader is invalid")
            return false
        }

        val serviceInfo = try {
            packageManager.getServiceInfo(component, 0)
        } catch (error: Exception) {
            toast("The selected screen reader is not installed")
            return false
        }
        val label = serviceInfo.loadLabel(packageManager).toString()
        pendingToggleComponent = component
        toggleRetryCount = 0

        val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Intent(Settings.ACTION_ACCESSIBILITY_DETAILS_SETTINGS).apply {
                putExtra(Intent.EXTRA_COMPONENT_NAME, component.flattenToString())
            }
        } else {
            Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
        }
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

        return try {
            startActivity(intent)
            handler.postDelayed(
                { findAndClickAccessibilityToggle(component, label) },
                TOGGLE_PAGE_DELAY_MS
            )
            true
        } catch (error: Exception) {
            pendingToggleComponent = null
            toast("Could not open the screen reader settings")
            false
        }
    }

    private fun findAndClickAccessibilityToggle(component: ComponentName, label: String) {
        if (pendingToggleComponent != component) return

        val root = rootInActiveWindow
        if (root == null || !root.packageName.toString().contains("settings")) {
            retryToggle(component, label)
            return
        }

        val switches = mutableListOf<AccessibilityNodeInfo>()
        collectAccessibilityToggles(root, switches)
        if (switches.isEmpty()) {
            retryToggle(component, label)
            return
        }

        val matched = switches.firstOrNull { nodeMentionsText(it, label) }
        val toggle = matched ?: switches.singleOrNull()
        if (toggle == null) {
            pendingToggleComponent = null
            toast("Could not identify the screen reader switch")
            return
        }

        val clicked = toggle.performAction(AccessibilityNodeInfo.ACTION_CLICK) ||
            (toggle.parent?.performAction(AccessibilityNodeInfo.ACTION_CLICK) == true)
        pendingToggleComponent = null

        if (clicked) {
            toast("$label toggled. Confirm the Android prompt if shown")
        } else {
            toast("Could not press the screen reader switch")
        }
    }

    private fun retryToggle(component: ComponentName, label: String) {
        if (pendingToggleComponent != component) return
        if (toggleRetryCount >= TOGGLE_MAX_RETRIES) {
            pendingToggleComponent = null
            toast("Could not find the screen reader switch")
            return
        }
        toggleRetryCount++
        handler.postDelayed(
            { findAndClickAccessibilityToggle(component, label) },
            TOGGLE_RETRY_DELAY_MS
        )
    }

    private fun collectAccessibilityToggles(
        node: AccessibilityNodeInfo,
        output: MutableList<AccessibilityNodeInfo>
    ) {
        val className = node.className?.toString().orEmpty()
        val viewId = node.viewIdResourceName.orEmpty()
        val looksLikeToggle = node.isCheckable ||
            className.endsWith("Switch") ||
            className.endsWith("ToggleButton") ||
            viewId.endsWith("switch_widget") ||
            viewId.endsWith("toggle_switch")
        if (node.isVisibleToUser && looksLikeToggle) output.add(node)
        for (index in 0 until node.childCount) {
            val child = node.getChild(index) ?: continue
            collectAccessibilityToggles(child, output)
        }
    }

    private fun nodeMentionsText(node: AccessibilityNodeInfo, label: String): Boolean {
        var current: AccessibilityNodeInfo? = node
        repeat(3) {
            val text = current?.text?.toString().orEmpty()
            val description = current?.contentDescription?.toString().orEmpty()
            if (text.contains(label, ignoreCase = true) ||
                description.contains(label, ignoreCase = true)
            ) {
                return true
            }
            current = current?.parent
        }
        return false
    }

    private fun openScreenReaderSettings(): Boolean {
        startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        return true
    }

    private fun clickFocused(): Boolean {
        val node = findFocus(AccessibilityNodeInfo.FOCUS_ACCESSIBILITY) ?: rootInActiveWindow ?: return false
        return node.performAction(AccessibilityNodeInfo.ACTION_CLICK)
    }

    private fun scroll(forward: Boolean): Boolean {
        val root = rootInActiveWindow ?: return false
        val target = findScrollable(root) ?: findFocus(AccessibilityNodeInfo.FOCUS_ACCESSIBILITY)
        val action = if (forward) AccessibilityNodeInfo.ACTION_SCROLL_FORWARD else AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD
        return target?.performAction(action) ?: false
    }

    private fun findScrollable(node: AccessibilityNodeInfo): AccessibilityNodeInfo? {
        if (node.isScrollable) return node
        for (i in 0 until node.childCount) {
            val child = node.getChild(i) ?: continue
            findScrollable(child)?.let { return it }
        }
        return null
    }

    private fun collectFocusable(node: AccessibilityNodeInfo, output: MutableList<AccessibilityNodeInfo>) {
        if (node.isVisibleToUser && (node.isFocusable || node.isClickable || node.isAccessibilityFocused)) output.add(node)
        for (i in 0 until node.childCount) {
            node.getChild(i)?.let { collectFocusable(it, output) }
        }
    }

    private fun toast(message: String) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
    }
}
