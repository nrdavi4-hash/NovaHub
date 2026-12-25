package com.novahub.emulator

import android.app.Application
import com.novahub.emulator.core.ContainerManager
import com.novahub.emulator.core.PerformanceMonitor
import com.novahub.emulator.core.RuntimeComponentManager
import com.novahub.emulator.data.GameLibraryRepository

class NovaHubApp : Application() {
    lateinit var libraryRepository: GameLibraryRepository
        private set
    lateinit var containerManager: ContainerManager
        private set
    lateinit var componentManager: RuntimeComponentManager
        private set
    lateinit var performanceMonitor: PerformanceMonitor
        private set

    override fun onCreate() {
        super.onCreate()
        libraryRepository = GameLibraryRepository(this)
        containerManager = ContainerManager(this)
        containerManager.ensureDefaultContainers()
        componentManager = RuntimeComponentManager(this)
        performanceMonitor = PerformanceMonitor(this)
    }
}
