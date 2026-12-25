package com.novahub.emulator.core

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.view.InputDevice
import com.novahub.emulator.model.ConnectedController
import com.novahub.emulator.model.VirtualControlItem
import org.json.JSONArray
import org.json.JSONObject

/**
 * Detects real USB/Bluetooth controllers (Xbox, DualSense, GameSir, etc.),
 * triggers rumble diagnostics, and persists customizable virtual gamepad layouts.
 */
object ControllerManager {

    private const val PREF_NAME = "novahub_controls"
    private const val KEY_LAYOUT = "virtual_layout_v1"
    private const val KEY_OPACITY = "virtual_opacity"

    fun listConnectedControllers(): List<ConnectedController> {
        val result = mutableListOf<ConnectedController>()
        for (id in InputDevice.getDeviceIds()) {
            val device = InputDevice.getDevice(id) ?: continue
            val sources = device.sources
            val isGamepad = (sources and InputDevice.SOURCE_GAMEPAD) == InputDevice.SOURCE_GAMEPAD
            val isJoystick = (sources and InputDevice.SOURCE_JOYSTICK) == InputDevice.SOURCE_JOYSTICK
            if (!isGamepad && !isJoystick) continue
            val hasVib = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                device.vibratorManager.defaultVibrator.hasVibrator()
            } else {
                @Suppress("DEPRECATION")
                device.vibrator.hasVibrator()
            }
            result.add(
                ConnectedController(
                    deviceId = device.id,
                    name = device.name,
                    vendorId = device.vendorId,
                    productId = device.productId,
                    isGamepad = isGamepad,
                    isJoystick = isJoystick,
                    hasVibrator = hasVib,
                    descriptor = device.descriptor.take(12)
                )
            )
        }
        return result
    }

    fun triggerRumbleTest(context: Context, durationMs: Long = 220L) {
        val vibrator: Vibrator? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val vm = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
            vm?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
        if (vibrator?.hasVibrator() == true) {
            vibrator.vibrate(VibrationEffect.createOneShot(durationMs, VibrationEffect.DEFAULT_AMPLITUDE))
        }
    }

    fun defaultLayout(): List<VirtualControlItem> = listOf(
        VirtualControlItem("l2", "L2", 0.08f, 0.17f, 1.0f, "SHOULDER"),
        VirtualControlItem("l1", "L1", 0.18f, 0.17f, 1.0f, "SHOULDER"),
        VirtualControlItem("r1", "R1", 0.82f, 0.17f, 1.0f, "SHOULDER"),
        VirtualControlItem("r2", "R2", 0.92f, 0.17f, 1.0f, "SHOULDER"),
        VirtualControlItem("dpad", "D-PAD", 0.13f, 0.56f, 1.0f, "DPAD"),
        VirtualControlItem("stick_l", "LS", 0.25f, 0.78f, 1.0f, "STICK_L"),
        VirtualControlItem("stick_r", "RS", 0.74f, 0.78f, 1.0f, "STICK_R"),
        VirtualControlItem("btn_y", "Y", 0.86f, 0.44f, 1.0f, "BTN"),
        VirtualControlItem("btn_x", "X", 0.79f, 0.56f, 1.0f, "BTN"),
        VirtualControlItem("btn_b", "B", 0.93f, 0.56f, 1.0f, "BTN"),
        VirtualControlItem("btn_a", "A", 0.86f, 0.68f, 1.0f, "BTN"),
        VirtualControlItem("select", "SEL", 0.42f, 0.88f, 0.9f, "SYSTEM"),
        VirtualControlItem("start", "START", 0.58f, 0.88f, 0.9f, "SYSTEM")
    )

    fun loadLayout(context: Context): List<VirtualControlItem> {
        val prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        val raw = prefs.getString(KEY_LAYOUT, null) ?: return defaultLayout()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    add(
                        VirtualControlItem(
                            id = o.getString("id"),
                            label = o.getString("label"),
                            xFraction = o.getDouble("x").toFloat().coerceIn(0.05f, 0.95f),
                            yFraction = o.getDouble("y").toFloat().coerceIn(0.08f, 0.92f),
                            scale = o.optDouble("scale", 1.0).toFloat().coerceIn(0.6f, 1.5f),
                            kind = o.getString("kind")
                        )
                    )
                }
            }.ifEmpty { defaultLayout() }
        }.getOrDefault(defaultLayout())
    }

    fun saveLayout(context: Context, items: List<VirtualControlItem>) {
        val arr = JSONArray()
        items.forEach { item ->
            arr.put(
                JSONObject()
                    .put("id", item.id)
                    .put("label", item.label)
                    .put("x", item.xFraction.toDouble())
                    .put("y", item.yFraction.toDouble())
                    .put("scale", item.scale.toDouble())
                    .put("kind", item.kind)
            )
        }
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_LAYOUT, arr.toString())
            .apply()
    }

    fun loadOpacity(context: Context): Float =
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .getFloat(KEY_OPACITY, 0.72f)

    fun saveOpacity(context: Context, opacity: Float) {
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .edit()
            .putFloat(KEY_OPACITY, opacity.coerceIn(0.25f, 1.0f))
            .apply()
    }
}
