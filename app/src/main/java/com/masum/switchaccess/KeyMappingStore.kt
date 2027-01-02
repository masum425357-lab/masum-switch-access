package com.masum.switchaccess

import android.content.Context
import android.view.KeyEvent

object KeyMappingStore {
    private const val PREFS = "key_mappings"
    private const val KEY_ENABLED = "switch_access_enabled"
    private const val KEY_SELECTED_SCREEN_READER = "selected_screen_reader"

    enum class Action(val label: String) {
        NEXT_ITEM("Next item"),
        PREVIOUS_ITEM("Previous item"),
        SCROLL_DOWN("Scroll down"),
        SCROLL_FORWARD("Scroll forward"),
        SCROLL_BACKWARD("Scroll up / backward"),
        CLICK("OK / Select"),
        TOGGLE_SCREEN_READER("Toggle selected screen reader (hold)"),
        ACCESSIBILITY_BUTTON("System accessibility shortcut (hold)"),
        SCREEN_READER_SETTINGS("Screen reader settings")
    }

    fun isEnabled(context: Context): Boolean =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getBoolean(KEY_ENABLED, true)

    fun setEnabled(context: Context, enabled: Boolean) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putBoolean(KEY_ENABLED, enabled).apply()
    }

    fun getKey(context: Context, action: Action): Int =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getInt(action.name, 0)

    fun setKey(context: Context, action: Action, keyCode: Int) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putInt(action.name, keyCode).apply()
    }

    fun actionForKey(context: Context, keyCode: Int): Action? =
        Action.entries.firstOrNull { getKey(context, it) == keyCode }

    fun getSelectedScreenReader(context: Context): String? =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY_SELECTED_SCREEN_READER, null)

    fun setSelectedScreenReader(context: Context, component: String?) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putString(KEY_SELECTED_SCREEN_READER, component).apply()
    }

    fun keyLabel(keyCode: Int): String =
        if (keyCode == 0) "Not set" else KeyEvent.keyCodeToString(keyCode)
}
