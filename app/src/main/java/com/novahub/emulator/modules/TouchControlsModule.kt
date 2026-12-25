package com.novahub.emulator.modules

import android.content.Context
import com.novahub.emulator.core.ControllerManager
import com.novahub.emulator.model.ConnectedController
import com.novahub.emulator.model.VirtualControlItem

/** Shared access to touchscreen layouts and Android gamepad discovery. */
class TouchControlsModule(private val context: Context) {
    fun connectedControllers(): List<ConnectedController> =
        ControllerManager.listConnectedControllers()

    fun layout(): List<VirtualControlItem> = ControllerManager.loadLayout(context)

    fun saveLayout(items: List<VirtualControlItem>) {
        ControllerManager.saveLayout(context, items)
    }

    fun resetLayout(): List<VirtualControlItem> =
        ControllerManager.defaultLayout().also { ControllerManager.saveLayout(context, it) }

    fun opacity(): Float = ControllerManager.loadOpacity(context)

    fun setOpacity(value: Float) = ControllerManager.saveOpacity(context, value)
}
