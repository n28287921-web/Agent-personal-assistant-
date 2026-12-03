package com.example.service

import android.accessibilityservice.AccessibilityService
import android.util.Log
import android.view.accessibility.AccessibilityEvent
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class AccessibilityContextSnapshot(
    val serviceConnected: Boolean = false,
    val activePackage: String = "None",
    val activeClassName: String = "",
    val lastUpdatedAt: Long = 0L
)

class AgentAccessibilityService : AccessibilityService() {

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
        _snapshot.value = _snapshot.value.copy(
            serviceConnected = true,
            lastUpdatedAt = System.currentTimeMillis()
        )
        Log.d(TAG, "AccessibilityService connected")
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null) return
        val pkg = event.packageName?.toString().orEmpty()
        val cls = event.className?.toString().orEmpty()
        if (pkg.isNotBlank()) {
            _snapshot.value = AccessibilityContextSnapshot(
                serviceConnected = true,
                activePackage = pkg,
                activeClassName = cls,
                lastUpdatedAt = System.currentTimeMillis()
            )
        }
    }

    override fun onInterrupt() {
        Log.w(TAG, "AccessibilityService interrupted")
    }

    override fun onDestroy() {
        super.onDestroy()
        if (instance === this) {
            instance = null
        }
        _snapshot.value = _snapshot.value.copy(serviceConnected = false)
    }

    companion object {
        private const val TAG = "AgentA11yService"
        @Volatile
        private var instance: AgentAccessibilityService? = null

        private val _snapshot = MutableStateFlow(AccessibilityContextSnapshot())
        val snapshot: StateFlow<AccessibilityContextSnapshot> = _snapshot.asStateFlow()

        fun performPermittedGlobalAction(globalAction: Int): Boolean {
            val service = instance ?: return false
            return service.performGlobalAction(globalAction)
        }
    }
}
