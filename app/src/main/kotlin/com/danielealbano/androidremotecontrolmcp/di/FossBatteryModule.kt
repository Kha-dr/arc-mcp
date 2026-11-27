package com.danielealbano.androidremotecontrolmcp.di

import com.danielealbano.androidremotecontrolmcp.services.power.BatteryOptimizationManager
import com.danielealbano.androidremotecontrolmcp.services.power.FossBatteryOptimizationManagerImpl
import com.danielealbano.androidremotecontrolmcp.services.power.ScreenWakeManager
import com.danielealbano.androidremotecontrolmcp.services.power.ScreenWakeManagerImpl
import com.danielealbano.androidremotecontrolmcp.services.power.ServerWakeLockManager
import com.danielealbano.androidremotecontrolmcp.services.power.ServerWakeLockManagerImpl
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

/** Binds power, battery-optimization, and wake-lock managers. */
@Module
@InstallIn(SingletonComponent::class)
abstract class FossBatteryModule {
    @Binds
    @Singleton
    abstract fun bindBatteryOptimizationManager(impl: FossBatteryOptimizationManagerImpl): BatteryOptimizationManager

    @Binds
    @Singleton
    abstract fun bindServerWakeLockManager(impl: ServerWakeLockManagerImpl): ServerWakeLockManager

    @Binds
    @Singleton
    abstract fun bindScreenWakeManager(impl: ScreenWakeManagerImpl): ScreenWakeManager
}
