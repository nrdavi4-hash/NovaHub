package com.novahub.emulator.modules

import com.novahub.emulator.core.PerformanceMonitor
import com.novahub.emulator.model.LiveTelemetry
import kotlinx.coroutines.flow.StateFlow

/**
 * Dashboard facade for system telemetry.
 * Choreographer FPS is app-frame cadence, not proof of a game's rendered FPS.
 */
class PerformanceDashboardModule(private val monitor: PerformanceMonitor) {
    val telemetry: StateFlow<LiveTelemetry> = monitor.telemetry

    fun sample(): LiveTelemetry = monitor.sampleSystemNow()

    fun startUiFrameSampling() = monitor.startFrameSampling()

    fun stopUiFrameSampling() = monitor.stopFrameSampling()
}
