package com.masum.switchaccess

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.KeyEvent
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo

class SwitchAccessService : AccessibilityService() {

    companion object {
        private const val HOLD_DURATION_MS = 800L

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
            return handleHoldAction(event)
        }

        if (event.action != KeyEvent.ACTION_DOWN) return false

        return when (action) {
            KeyMappingStore.Action.NEXT_ITEM -> moveFocus(true)
            KeyMappingStore.Action.PREVIOUS_ITEM -> moveFocus(false)
            KeyMappingStore.Action.SCROLL_DOWN -> scroll(true)
            KeyMappingStore.Action.SCROLL_FORWARD -> scroll(true)
            KeyMappingStore.Action.SCROLL_BACKWARD -> scroll(false)
            KeyMappingStore.Action.CLICK -> clickFocused()
            KeyMappingStore.Action.SCREEN_READER_SETTINGS -> openScreenReaderSettings()
            KeyMappingStore.Action.ACCESSIBILITY_BUTTON -> false
        }
    }

    private fun handleHoldAction(event: KeyEvent): Boolean {
        when (event.action) {
            KeyEvent.ACTION_DOWN -> {
                if (holdKeyCode != event.keyCode) {
                    cancelHold()
                    holdKeyCode = event.keyCode
                    holdTriggered = false
                    holdRunnable = Runnable {
                        if (!holdTriggered) {
                            holdTriggered = true
                            triggerAccessibilityButton()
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

    private fun cancelHold() {
        holdRunnable?.let(handler::removeCallbacks)
        holdRunnable = null
        holdKeyCode = null
        holdTriggered = false
    }

    private fun triggerAccessibilityButton(): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            return performGlobalAction(GLOBAL_ACTION_ACCESSIBILITY_BUTTON)
        }
        openScreenReaderSettings()
        return true
    }

    private fun openScreenReaderSettings(): Boolean {
        val intent = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        startActivity(intent)
        return true
    }

    private fun moveFocus(forward: Boolean): Boolean {
        val root = rootInActiveWindow ?: return false
        val nodes = mutableListOf<AccessibilityNodeInfo>()
        collectFocusable(root, nodes)
        if (nodes.isEmpty()) return false

        val current = findFocus(AccessibilityNodeInfo.FOCUS_ACCESSIBILITY)
        val currentIndex = if (current == null) -1 else nodes.indexOfFirst {
            it.sourceNodeId == current.sourceNodeId
        }

        val nextIndex = when {
            currentIndex == -1 && forward -> 0
            currentIndex == -1 -> nodes.lastIndex
            forward -> (currentIndex + 1) % nodes.size
            else -> (currentIndex - 1 + nodes.size) % nodes.size
        }

        return nodes[nextIndex].performAction(AccessibilityNodeInfo.ACTION_ACCESSIBILITY_FOCUS)
    }

    private fun clickFocused(): Boolean {
        val node = findFocus(AccessibilityNodeInfo.FOCUS_ACCESSIBILITY)
            ?: rootInActiveWindow
            ?: return false
        return node.performAction(AccessibilityNodeInfo.ACTION_CLICK)
    }

    private fun scroll(forward: Boolean): Boolean {
        val root = rootInActiveWindow ?: return false
        val target = findScrollable(root) ?: findFocus(AccessibilityNodeInfo.FOCUS_ACCESSIBILITY)
        val action = if (forward) {
            AccessibilityNodeInfo.ACTION_SCROLL_FORWARD
        } else {
            AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD
        }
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

    private fun collectFocusable(
        node: AccessibilityNodeInfo,
        output: MutableList<AccessibilityNodeInfo>
    ) {
        if (node.isFocusable || node.isClickable) output.add(node)
        for (i in 0 until node.childCount) {
            node.getChild(i)?.let { collectFocusable(it, output) }
        }
    }
}
