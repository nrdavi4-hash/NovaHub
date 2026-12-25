package com.novahub.emulator.core

import android.view.Surface

/**
 * JNI access to NovaHub's bundled native core.
 *
 * The native library inspects PE files and can draw a diagnostic frame into
 * an Android Surface. It does not provide Wine/Box64 game execution.
 */
object NativeEngine {
    private val libraryLoaded: Boolean = runCatching {
        System.loadLibrary("novahub_native")
        true
    }.getOrDefault(false)

    data class Status(
        val available: Boolean,
        val name: String,
        val version: Int,
        val peInspector: Boolean,
        val windowsRuntimeInstalled: Boolean
    )

    fun isAvailable(): Boolean = libraryLoaded

    fun status(): Status {
        if (!libraryLoaded) {
            return Status(false, "NovaHub Native Core", 1, false, false)
        }
        return runCatching {
            val json = org.json.JSONObject(nativeGetEngineInfo())
            Status(
                available = true,
                name = json.optString("name", "NovaHub Native Core"),
                version = json.optInt("version", 1),
                peInspector = json.optBoolean("peInspector", false),
                windowsRuntimeInstalled = json.optBoolean("windowsRuntimeInstalled", false)
            )
        }.getOrElse {
            Status(true, "NovaHub Native Core", 1, true, false)
        }
    }

    /**
     * Returns PE inspection JSON when the native library is present.
     * Null means callers should use the existing Kotlin PE analyzer fallback.
     */
    fun inspectExecutable(path: String): String? {
        if (!libraryLoaded || path.isBlank()) return null
        return runCatching { nativeInspectExecutable(path) }.getOrNull()
    }

    /** Draws one diagnostic frame while the supplied Android Surface is valid. */
    fun renderSurface(surface: Surface): Boolean {
        if (!libraryLoaded || !surface.isValid) return false
        return runCatching { nativeRenderSurface(surface) }.getOrDefault(false)
    }

    private external fun nativeInspectExecutable(path: String): String
    private external fun nativeGetEngineInfo(): String
    private external fun nativeRenderSurface(surface: Surface): Boolean
}
