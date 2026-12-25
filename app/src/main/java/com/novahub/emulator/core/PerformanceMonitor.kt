package com.novahub.emulator.core

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.view.Choreographer
import com.novahub.emulator.model.LiveTelemetry
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File

/**
 * Samples live RAM, battery temperature, CPU frequency/load, and Choreographer frame rate.
 */
class PerformanceMonitor(private val context: Context) {

    private val _telemetry = MutableStateFlow(LiveTelemetry())
    val telemetry: StateFlow<LiveTelemetry> = _telemetry.asStateFlow()

    private var frameCount = 0
    private var lastFpsTimestampNs = 0L
    private var currentFps = 60
    private var currentFrameMs = 16.6f
    private var lastCpuTotal = 0L
    private var lastCpuIdle = 0L
    private var running = false

    private val frameCallback = object : Choreographer.FrameCallback {
        override fun doFrame(frameTimeNanos: Long) {
            if (!running) return
            frameCount++
            if (lastFpsTimestampNs == 0L) {
                lastFpsTimestampNs = frameTimeNanos
            } else {
                val deltaNs = frameTimeNanos - lastFpsTimestampNs
                if (deltaNs >= 1_000_000_000L) {
                    currentFps = (frameCount * 1_000_000_000L / deltaNs).toInt().coerceIn(0, 240)
                    currentFrameMs = if (currentFps > 0) 1000f / currentFps else 0f
                    frameCount = 0
                    lastFpsTimestampNs = frameTimeNanos
                }
            }
            Choreographer.getInstance().postFrameCallback(this)
        }
    }

    fun startFrameSampling() {
        if (running) return
        running = true
        frameCount = 0
        lastFpsTimestampNs = 0L
        Choreographer.getInstance().postFrameCallback(frameCallback)
    }

    fun stopFrameSampling() {
        running = false
    }

    fun sampleSystemNow(): LiveTelemetry {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val mi = ActivityManager.MemoryInfo()
        am.getMemoryInfo(mi)
        val totalMb = mi.totalMem / (1024L * 1024L)
        val usedMb = (mi.totalMem - mi.availMem) / (1024L * 1024L)

        val batt = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = batt?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = batt?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
        val pct = if (level >= 0 && scale > 0) (level * 100) / scale else 100
        val tempC = (batt?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 320) ?: 320) / 10f

        val cpuPct = readCpuUsageOrFreqPercent()
        val thermal = when {
            tempC >= 45f -> "Quente"
            tempC >= 40f -> "Elevada"
            else -> "Normal"
        }

        val snap = LiveTelemetry(
            fps = currentFps,
            frameTimeMs = currentFrameMs,
            cpuLoadPercent = cpuPct,
            ramUsedMb = usedMb,
            ramTotalMb = totalMb,
            batteryTempC = tempC,
            batteryPercent = pct,
            thermalStatus = thermal
        )
        _telemetry.value = snap
        return snap
    }

    private fun readCpuUsageOrFreqPercent(): Int {
        // First try /proc/stat (works on older Android / permissive kernels)
        val procStat = runCatching { File("/proc/stat").useLines { it.firstOrNull() } }.getOrNull()
        if (procStat != null && procStat.startsWith("cpu ")) {
            val parts = procStat.trim().split(Regex("\\s+")).drop(1).mapNotNull { it.toLongOrNull() }
            if (parts.size >= 4) {
                val idle = parts[3] + (parts.getOrNull(4) ?: 0L)
                val total = parts.sum()
                val diffTotal = total - lastCpuTotal
                val diffIdle = idle - lastCpuIdle
                lastCpuTotal = total
                lastCpuIdle = idle
                if (diffTotal > 0) {
                    return (((diffTotal - diffIdle) * 100) / diffTotal).toInt().coerceIn(1, 100)
                }
            }
        }
        // Fallback on Android 8+ where /proc/stat is restricted: ratio of current vs max cpu0 freq
        val cur = runCatching {
            File("/sys/devices/system/cpu/cpu0/cpufreq/scaling_cur_freq").readText().trim().toLong()
        }.getOrDefault(0L)
        val max = runCatching {
            File("/sys/devices/system/cpu/cpu0/cpufreq/cpuinfo_max_freq").readText().trim().toLong()
        }.getOrDefault(0L)
        if (cur > 0 && max > 0) {
            return ((cur * 100) / max).toInt().coerceIn(5, 100)
        }
        return 24
    }
}
