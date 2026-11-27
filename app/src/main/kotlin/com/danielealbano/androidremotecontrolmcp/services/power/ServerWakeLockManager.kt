package com.danielealbano.androidremotecontrolmcp.services.power

import android.annotation.SuppressLint
import android.content.Context
import android.net.wifi.WifiManager
import android.os.PowerManager
import android.util.Log
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/** Manages CPU and Wi-Fi locks held while the MCP server is running. */
interface ServerWakeLockManager {
    /** Acquires the partial wake lock and low-latency Wi-Fi lock if not already held. */
    fun acquire()

    /** Releases any held wake lock and Wi-Fi lock. */
    fun release()
}

@Singleton
class ServerWakeLockManagerImpl
    @Inject
    constructor(
        @param:ApplicationContext private val context: Context,
    ) : ServerWakeLockManager {
        private val lock = Any()
        private var wakeLock: PowerManager.WakeLock? = null
        private var wifiLock: WifiManager.WifiLock? = null

        @SuppressLint("WakelockTimeout")
        override fun acquire() {
            synchronized(lock) {
                runCatching {
                    val pm = context.getSystemService(PowerManager::class.java)
                    if (pm != null) {
                        val wl =
                            wakeLock
                                ?: pm
                                    .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, WAKE_LOCK_TAG)
                                    .apply { setReferenceCounted(false) }
                                    .also { wakeLock = it }
                        if (!wl.isHeld) {
                            wl.acquire()
                        }
                    }
                }.onFailure { Log.w(TAG, "Failed to acquire partial wake lock", it) }

                runCatching {
                    val wm = context.applicationContext.getSystemService(WifiManager::class.java)
                    if (wm != null) {
                        val wfl =
                            wifiLock
                                ?: wm
                                    .createWifiLock(WifiManager.WIFI_MODE_FULL_LOW_LATENCY, WIFI_LOCK_TAG)
                                    .apply { setReferenceCounted(false) }
                                    .also { wifiLock = it }
                        if (!wfl.isHeld) {
                            wfl.acquire()
                        }
                    }
                }.onFailure { Log.w(TAG, "Failed to acquire Wi-Fi lock", it) }
            }
        }

        override fun release() {
            synchronized(lock) {
                runCatching {
                    if (wakeLock?.isHeld == true) {
                        wakeLock?.release()
                    }
                }.onFailure { Log.w(TAG, "Failed to release partial wake lock", it) }

                runCatching {
                    if (wifiLock?.isHeld == true) {
                        wifiLock?.release()
                    }
                }.onFailure { Log.w(TAG, "Failed to release Wi-Fi lock", it) }
            }
        }

        private companion object {
            const val TAG = "MCP:ServerWakeLock"
            const val WAKE_LOCK_TAG = "AndroidRemoteControlMcp:ServerWakeLock"
            const val WIFI_LOCK_TAG = "AndroidRemoteControlMcp:ServerWifiLock"
        }
    }
