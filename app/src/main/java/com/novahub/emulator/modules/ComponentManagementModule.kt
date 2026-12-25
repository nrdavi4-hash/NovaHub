package com.novahub.emulator.modules

import com.novahub.emulator.core.RuntimeComponentManager
import com.novahub.emulator.model.ComponentCategory
import com.novahub.emulator.model.RuntimeComponent

/** Safe facade over the existing component catalog and installation manager. */
class ComponentManagementModule(private val manager: RuntimeComponentManager) {
    fun catalog(): List<RuntimeComponent> = manager.getCatalogWithState()

    fun byCategory(category: ComponentCategory): List<RuntimeComponent> =
        catalog().filter { it.category == category }

    fun installed(): List<RuntimeComponent> = catalog().filter { it.isInstalled }

    /** Presence check only; it does not certify that runtime binaries can execute on Android. */
    fun enginePrerequisitesPresent(): Boolean = manager.isEngineReadyForNativeExecution()

    fun activate(componentId: String) = manager.setActiveComponent(componentId)

    fun remove(componentId: String) = manager.removeComponent(componentId)
}
