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
        private const val HOLD_DURATION_MS = 800L
        private const val ACTION_ACCESSIBILITY_DETAILS_SETTINGS =
            "android.settings.ACCESSIBILITY_DETAILS_SETTINGS"
        var instance: SwitchAccessService? = null
            private set
    }

    private val handler = Handler(Looper.getMainLooper())
    private var holdKeyCode: Int? = null
    private var holdTriggered = false
    private var holdRunnable: Runnable? = null

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
    }

    override fun onDestroy() {
        cancelHold()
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

        return try {
            val intent = Intent(ACTION_ACCESSIBILITY_DETAILS_SETTINGS).apply {
                putExtra(Intent.EXTRA_COMPONENT_NAME, component.flattenToString())
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            startActivity(intent)
            handler.postDelayed({ findAndClickToggle(0) }, 700L)
            true
        } catch (error: Exception) {
            toast("Could not open the selected screen reader settings")
            openScreenReaderSettings()
            false
        }
    }

    private fun findAndClickToggle(attempt: Int) {
        val root = rootInActiveWindow
        if (root == null || root.packageName?.contains("settings") != true) {
            if (attempt < 4) {
                handler.postDelayed({ findAndClickToggle(attempt + 1) }, 350L)
            } else {
                toast("Screen reader settings did not open")
            }
            return
        }

        val switches = mutableListOf<AccessibilityNodeInfo>()
        collectSwitches(root, switches)
        if (switches.isEmpty()) {
            if (attempt < 4) {
                handler.postDelayed({ findAndClickToggle(attempt + 1) }, 350L)
            } else {
                toast("Could not find the screen reader switch")
            }
            return
        }

        val target = switches.firstOrNull {
            it.viewIdResourceName?.endsWith("switch_widget") == true
        } ?: switches.first()
        val wasChecked = target.isChecked
        if (!target.performAction(AccessibilityNodeInfo.ACTION_CLICK)) {
            toast("Could not press the screen reader switch")
            return
        }

        toast(if (wasChecked) "Turning screen reader off" else "Turning screen reader on")
        handler.postDelayed({ clickAllowIfNeeded() }, 700L)
        handler.postDelayed({ closeSettings() }, 1800L)
    }

    private fun collectSwitches(node: AccessibilityNodeInfo, output: MutableList<AccessibilityNodeInfo>) {
        val className = node.className?.toString().orEmpty()
        if (node.isCheckable && (className.contains("Switch") || className.contains("CheckBox"))) {
            output.add(node)
        }
        for (i in 0 until node.childCount) {
            node.getChild(i)?.let { collectSwitches(it, output) }
        }
    }

    private fun clickAllowIfNeeded() {
        val root = rootInActiveWindow ?: return
        val positive = root.findAccessibilityNodeInfosByViewId("android:id/button1").firstOrNull()
            ?: root.findAccessibilityNodeInfosByText("Allow").firstOrNull()
            ?: root.findAccessibilityNodeInfosByText("OK").firstOrNull()
            ?: root.findAccessibilityNodeInfosByText("Yes").firstOrNull()
        positive?.performAction(AccessibilityNodeInfo.ACTION_CLICK)
    }

    private fun closeSettings() {
        performGlobalAction(GLOBAL_ACTION_BACK)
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
