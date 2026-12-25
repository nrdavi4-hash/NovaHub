package com.novahub.emulator.core

import android.content.Context
import com.novahub.emulator.model.ContainerInfo
import com.novahub.emulator.model.WineRuntime
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

/**
 * Manages real Wine/Proton container directories (drive_c, dosdevices, user.reg, container.json)
 * inside app internal storage so imported runtimes can execute Windows .exe titles cleanly.
 */
class ContainerManager(private val context: Context) {

    private val containersRoot: File = File(context.filesDir, "containers").apply { mkdirs() }
    private val metaFile: File = File(context.filesDir, "containers_meta.json")

    fun ensureDefaultContainers(): List<ContainerInfo> {
        val existing = listContainers()
        if (existing.isNotEmpty()) return existing

        val defaults = listOf(
            createContainer(
                name = "Proton 10 • Jogos AAA",
                runtime = WineRuntime.PROTON_ARM64EC,
                arch = "ARM64EC",
                windowsVersion = "win10",
                forcedId = "default-proton10"
            ),
            createContainer(
                name = "Wine 10 • Indies & DX9",
                runtime = WineRuntime.WINE_10,
                arch = "WoW64",
                windowsVersion = "win10",
                forcedId = "default-wine10"
            )
        )
        return defaults
    }

    fun listContainers(): List<ContainerInfo> {
        if (!metaFile.exists()) return emptyList()
        return runCatching {
            val arr = JSONArray(metaFile.readText())
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    val path = o.getString("prefixPath")
                    val dir = File(path)
                    add(
                        ContainerInfo(
                            id = o.getString("id"),
                            name = o.getString("name"),
                            wineRuntime = WineRuntime.entries.firstOrNull { it.name == o.optString("wineRuntime") }
                                ?: WineRuntime.PROTON_ARM64EC,
                            architecture = o.optString("architecture", "ARM64EC"),
                            createdAtMs = o.optLong("createdAtMs", System.currentTimeMillis()),
                            prefixPath = path,
                            sizeMb = computeFolderSizeMb(dir),
                            isReady = File(dir, "drive_c").exists(),
                            windowsVersion = o.optString("windowsVersion", "win10")
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    fun createContainer(
        name: String,
        runtime: WineRuntime,
        arch: String = "ARM64EC",
        windowsVersion: String = "win10",
        forcedId: String? = null
    ): ContainerInfo {
        val id = forcedId ?: "c-${UUID.randomUUID().toString().take(8)}"
        val prefix = File(containersRoot, id)
        initializeWinePrefix(prefix, windowsVersion)

        val info = ContainerInfo(
            id = id,
            name = name.trim().ifEmpty { "Container ${runtime.label}" },
            wineRuntime = runtime,
            architecture = arch,
            createdAtMs = System.currentTimeMillis(),
            prefixPath = prefix.absolutePath,
            sizeMb = computeFolderSizeMb(prefix),
            isReady = true,
            windowsVersion = windowsVersion
        )

        val all = listContainers().filterNot { it.id == id } + info
        saveAll(all)
        return info
    }

    fun deleteContainer(id: String) {
        val target = File(containersRoot, id)
        if (target.exists()) target.deleteRecursively()
        saveAll(listContainers().filterNot { it.id == id })
    }

    private fun initializeWinePrefix(prefix: File, windowsVersion: String) {
        val dirs = listOf(
            "drive_c/windows/system32",
            "drive_c/windows/syswow64",
            "drive_c/Program Files",
            "drive_c/Program Files (x86)",
            "drive_c/users/gamer/Desktop",
            "drive_c/users/gamer/Documents",
            "drive_c/users/gamer/AppData/Local",
            "drive_c/users/gamer/AppData/Roaming",
            "dosdevices",
            "shader_cache"
        )
        dirs.forEach { File(prefix, it).mkdirs() }

        val userReg = File(prefix, "user.reg")
        if (!userReg.exists()) {
            userReg.writeText(
                """
                WINE REGISTRY Version 2
                ;; NovaHub auto-generated container registry

                [Software\\Wine\\Direct3D]
                "csmt"=dword:00000001
                "renderer"="vulkan"
                "shader_backend"="glsl"

                [Software\\Wine\\Drivers]
                "Audio"="pulse"
                "Graphics"="x11"

                [Software\\Wine]
                "Version"="$windowsVersion"
                """.trimIndent()
            )
        }

        val manifest = File(prefix, "container.json")
        manifest.writeText(
            JSONObject()
                .put("version", 1)
                .put("windowsVersion", windowsVersion)
                .put("createdBy", "NovaHub")
                .toString(2)
        )
    }

    private fun saveAll(list: List<ContainerInfo>) {
        val arr = JSONArray()
        list.forEach { c ->
            arr.put(
                JSONObject()
                    .put("id", c.id)
                    .put("name", c.name)
                    .put("wineRuntime", c.wineRuntime.name)
                    .put("architecture", c.architecture)
                    .put("createdAtMs", c.createdAtMs)
                    .put("prefixPath", c.prefixPath)
                    .put("windowsVersion", c.windowsVersion)
            )
        }
        metaFile.writeText(arr.toString(2))
    }

    private fun computeFolderSizeMb(dir: File): Int {
        if (!dir.exists()) return 0
        var total = 0L
        dir.walkTopDown().maxDepth(4).forEach { if (it.isFile) total += it.length() }
        return maxOf(1, (total / (1024L * 1024L)).toInt())
    }
}
