package com.danielealbano.androidremotecontrolmcp.services.power

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject

/** Opens the direct battery-optimization exemption dialog, with OEM settings fallbacks. */
class FossBatteryOptimizationManagerImpl
    @Inject
    constructor(
        @param:ApplicationContext private val context: Context,
    ) : BatteryOptimizationManager {
        override fun isIgnoringBatteryOptimizations(): Boolean = context.isIgnoringBatteryOptimizations()

        override fun requestExemption() {
            val packageUri = Uri.parse("package:${context.packageName}")
            val directPrompt =
                Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, packageUri)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            if (runCatching { context.startActivity(directPrompt) }.isSuccess) return

            val appDetails =
                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, packageUri)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            if (runCatching { context.startActivity(appDetails) }.isSuccess) return

            runCatching {
                context.startActivity(
                    Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                )
            }
        }
    }
