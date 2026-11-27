package com.danielealbano.androidremotecontrolmcp.services.power

import android.content.Context
import android.os.PowerManager
import android.util.Log
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/** Checks display interactivity and wakes the device screen on demand. */
interface ScreenWakeManager {
    /** Returns true when the device screen is currently interactive (awake). */
    fun isScreenInteractive(): Boolean

    /** Attempts to wake the device display; returns true if interactive afterwards. */
    fun wakeScreen(): Boolean
}

@Singleton
class ScreenWakeManagerImpl
    @Inject
    constructor(
        @param:ApplicationContext private val context: Context,
    ) : ScreenWakeManager {
        private fun powerManager(): PowerManager? = context.getSystemService(PowerManager::class.java)

        override fun isScreenInteractive(): Boolean = powerManager()?.isInteractive == true

        @Suppress("DEPRECATION")
        override fun wakeScreen(): Boolean {
            val pm = powerManager()
            return when {
                pm == null -> false
                pm.isInteractive -> true
                else -> acquireWakeScreenLock(pm)
            }
        }

        @Suppress("DEPRECATION")
        private fun acquireWakeScreenLock(pm: PowerManager): Boolean {
            val wakeLock =
                pm.newWakeLock(
                    PowerManager.SCREEN_BRIGHT_WAKE_LOCK or
                        PowerManager.ACQUIRE_CAUSES_WAKEUP or
                        PowerManager.ON_AFTER_RELEASE,
                    SCREEN_WAKE_TAG,
                )
            return runCatching {
                wakeLock.acquire(WAKE_TIMEOUT_MS)
                pm.isInteractive
            }.onFailure {
                Log.w(TAG, "Failed to wake screen", it)
            }.also {
                if (wakeLock.isHeld) {
                    runCatching { wakeLock.release() }
                }
            }.getOrDefault(false)
        }

        private companion object {
            const val TAG = "MCP:ScreenWake"
            const val SCREEN_WAKE_TAG = "AndroidRemoteControlMcp:ScreenWake"
            const val WAKE_TIMEOUT_MS = 3_000L
        }
    }
