package com.velocity.launcher.data

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * Tells the home screen that something outside it (PinItemActivity) changed what it shows, here
 * the pinned shortcuts or the header widgets. The home only reloads when it changed something
 * itself, so without this signal a pin added over another app would stay hidden until the next
 * package event. Process wide, like the preferences it stands for.
 */
object HomeChanges {
    private val _revision = MutableStateFlow(0L)
    val revision: StateFlow<Long> = _revision.asStateFlow()

    fun notifyChanged() = _revision.update { it + 1 }
}
