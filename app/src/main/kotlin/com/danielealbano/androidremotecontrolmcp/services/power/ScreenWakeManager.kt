package com.danielealbano.androidremotecontrolmcp.services.power

import android.app.KeyguardManager
import android.content.Context
import android.os.PowerManager
import android.util.Log
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import javax.inject.Inject
import javax.inject.Singleton

/** Checks display interactivity and keyguard state, and wakes the device screen on demand. */
interface ScreenWakeManager {
    /** Returns true when the device screen is currently interactive (awake). */
    fun isScreenInteractive(): Boolean

    /** Returns true when the keyguard (lock screen) is currently showing. */
    fun isKeyguardLocked(): Boolean

    /** Returns true when the keyguard requires a PIN, pattern, password, or biometric. */
    fun isKeyguardSecure(): Boolean

    /** Attempts to wake the device display; returns true if interactive afterwards. */
    suspend fun wakeScreen(): Boolean
}

@Singleton
class ScreenWakeManagerImpl
    @Inject
    constructor(
        @param:ApplicationContext private val context: Context,
    ) : ScreenWakeManager {
        private fun powerManager(): PowerManager? = context.getSystemService(PowerManager::class.java)

        private fun keyguardManager(): KeyguardManager? = context.getSystemService(KeyguardManager::class.java)

        override fun isScreenInteractive(): Boolean = powerManager()?.isInteractive == true

        override fun isKeyguardLocked(): Boolean = keyguardManager()?.isKeyguardLocked == true

        override fun isKeyguardSecure(): Boolean = keyguardManager()?.isKeyguardSecure == true

        @Suppress("DEPRECATION")
        override suspend fun wakeScreen(): Boolean {
            val pm = powerManager()
            return when {
                pm == null -> false
                pm.isInteractive -> true
                else -> acquireWakeScreenLock(pm)
            }
        }

        @Suppress("DEPRECATION")
        private suspend fun acquireWakeScreenLock(pm: PowerManager): Boolean {
            val wakeLock =
                pm.newWakeLock(
                    PowerManager.SCREEN_BRIGHT_WAKE_LOCK or
                        PowerManager.ACQUIRE_CAUSES_WAKEUP or
                        PowerManager.ON_AFTER_RELEASE,
                    SCREEN_WAKE_TAG,
                )
            return try {
                wakeLock.acquire(WAKE_TIMEOUT_MS)
                awaitInteractive(pm)
            } catch (e: CancellationException) {
                throw e
            } catch (
                @Suppress("TooGenericExceptionCaught") e: Exception,
            ) {
                Log.w(TAG, "Failed to wake screen", e)
                false
            } finally {
                if (wakeLock.isHeld) {
                    runCatching { wakeLock.release() }
                }
            }
        }

        private suspend fun awaitInteractive(pm: PowerManager): Boolean {
            var remaining = WAKE_POLL_ATTEMPTS
            while (!pm.isInteractive && remaining > 0) {
                delay(WAKE_POLL_INTERVAL_MS)
                remaining--
            }
            return pm.isInteractive
        }

        private companion object {
            const val TAG = "MCP:ScreenWake"
            const val SCREEN_WAKE_TAG = "AndroidRemoteControlMcp:ScreenWake"
            const val WAKE_TIMEOUT_MS = 3_000L
            const val WAKE_POLL_ATTEMPTS = 12
            const val WAKE_POLL_INTERVAL_MS = 50L
        }
    }
