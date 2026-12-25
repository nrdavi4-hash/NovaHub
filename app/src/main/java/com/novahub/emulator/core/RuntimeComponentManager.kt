package com.novahub.emulator.core

import android.content.Context
import android.net.Uri
import com.novahub.emulator.model.ComponentCategory
import com.novahub.emulator.model.RuntimeComponent
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL

/**
 * Tracks installed modular runtime packages (Wine/Proton, Box64, FEX-Emu, DXVK, VKD3D-Proton, Turnip, RootFS).
 * Supports both importing local archives (.wcp, .tar.gz, .zip) and downloading official open-source releases.
 */
class RuntimeComponentManager(private val context: Context) {

    private val runtimeRoot: File = File(context.filesDir, "runtime").apply { mkdirs() }
    private val stateFile: File = File(context.filesDir, "components_state.json")

    fun getCatalogWithState(): List<RuntimeComponent> {
        val stateMap = loadStateMap()
        return defaultCatalog().map { item ->
            val st = stateMap[item.id]
            val localDir = File(runtimeRoot, item.id)
            val hasFiles = localDir.exists() && (localDir.listFiles()?.isNotEmpty() == true)
            item.copy(
                isInstalled = st?.optBoolean("installed", hasFiles) ?: hasFiles,
                isActive = st?.optBoolean("active", false) ?: false,
                localPath = if (hasFiles) localDir.absolutePath else ""
            )
        }
    }

    fun isEngineReadyForNativeExecution(): Boolean {
        val items = getCatalogWithState()
        val hasWine = items.any { it.category == ComponentCategory.WINE && it.isInstalled }
        val hasTranslator = items.any { it.category == ComponentCategory.TRANSLATOR && it.isInstalled }
        return hasWine && hasTranslator
    }

    fun getInstalledRuntimeDir(componentId: String): File = File(runtimeRoot, componentId)

    suspend fun importLocalArchive(componentId: String, fileName: String, uri: Uri): ArchiveExtractor.ExtractResult =
        withContext(Dispatchers.IO) {
            val dest = File(runtimeRoot, componentId).apply { mkdirs() }
            val result = context.contentResolver.openInputStream(uri)?.use { stream ->
                ArchiveExtractor.extract(fileName, stream, dest)
            } ?: ArchiveExtractor.ExtractResult(false, 0, 0L, "Não foi possível abrir o arquivo selecionado.")

            if (result.success) {
                markInstalled(componentId, active = true)
            }
            result
        }

    suspend fun downloadComponent(
        component: RuntimeComponent,
        onProgress: (Float, String) -> Unit
    ): ArchiveExtractor.ExtractResult = withContext(Dispatchers.IO) {
        if (!isDirectTrustedArchiveUrl(component.sourceUrl)) {
            return@withContext ArchiveExtractor.ExtractResult(
                false, 0, 0L,
                "A origem configurada é uma página de releases, não um arquivo de pacote direto. Abra a release oficial e importe o arquivo .zip, .tar.gz, .tgz, .tar ou .wcp."
            )
        }
        val tmpFile = File(context.cacheDir, "${component.id}.pkg")
        runCatching {
            onProgress(0.05f, "Conectando ao repositório oficial...")
            val conn = (URL(component.sourceUrl).openConnection() as HttpURLConnection).apply {
                connectTimeout = 15000
                readTimeout = 30000
                instanceFollowRedirects = true
                setRequestProperty("User-Agent", "NovaHub-Android/1.0")
            }
            if (conn.responseCode !in 200..299) {
                conn.disconnect()
                return@withContext ArchiveExtractor.ExtractResult(false, 0, 0L, "Servidor retornou HTTP ${conn.responseCode}. Importe o pacote manualmente.")
            }
            if (!isDirectTrustedArchiveUrl(conn.url.toString())) {
                conn.disconnect()
                return@withContext ArchiveExtractor.ExtractResult(false, 0, 0L, "Redirecionamento para origem não confiável ou arquivo não suportado.")
            }
            val total = conn.contentLengthLong.takeIf { it > 0 } ?: (component.sizeMb * 1024L * 1024L)
            if (total > MAX_PACKAGE_BYTES) {
                conn.disconnect()
                return@withContext ArchiveExtractor.ExtractResult(false, 0, 0L, "Pacote excede o limite de 2 GiB.")
            }
            var downloaded = 0L
            conn.inputStream.use { input ->
                FileOutputStream(tmpFile).use { out ->
                    val buf = ByteArray(16384)
                    while (true) {
                        val n = input.read(buf)
                        if (n <= 0) break
                        downloaded += n
                        if (downloaded > MAX_PACKAGE_BYTES) throw IllegalStateException("Pacote excede o limite de 2 GiB.")
                        out.write(buf, 0, n)
                        val p = (downloaded.toFloat() / total.toFloat()).coerceIn(0.05f, 0.85f)
                        onProgress(p, "Baixando ${downloaded / (1024 * 1024)} MB...")
                    }
                }
            }
            onProgress(0.9f, "Extraindo pacote...")
            val fileName = conn.url.path.substringAfterLast('/').ifEmpty { "${component.id}.tar.gz" }
            val dest = File(runtimeRoot, component.id).apply { mkdirs() }
            val extractResult = tmpFile.inputStream().use { ArchiveExtractor.extract(fileName, it, dest) }
            tmpFile.delete()
            if (extractResult.success) {
                markInstalled(component.id, active = true)
                onProgress(1f, "Instalado!")
            }
            extractResult
        }.getOrElse { ex ->
            tmpFile.delete()
            ArchiveExtractor.ExtractResult(
                false, 0, 0L,
                "Download indisponível (${ex.message ?: "sem rede"}). Use 'Importar Pacote'."
            )
        }
    }

    fun setActiveComponent(componentId: String) {
        val catalog = defaultCatalog()
        val target = catalog.firstOrNull { it.id == componentId } ?: return
        val map = loadStateMap()
        catalog.filter { it.category == target.category }.forEach { sibling ->
            val obj = map[sibling.id] ?: JSONObject()
            obj.put("active", sibling.id == componentId)
            map[sibling.id] = obj
        }
        saveStateMap(map)
    }

    fun removeComponent(componentId: String) {
        File(runtimeRoot, componentId).deleteRecursively()
        val map = loadStateMap()
        map.remove(componentId)
        saveStateMap(map)
    }

    private fun markInstalled(componentId: String, active: Boolean) {
        val map = loadStateMap()
        val target = defaultCatalog().firstOrNull { it.id == componentId }
        if (active && target != null) {
            defaultCatalog().filter { it.category == target.category }.forEach { sibling ->
                val obj = map[sibling.id] ?: JSONObject()
                obj.put("active", sibling.id == componentId)
                map[sibling.id] = obj
            }
        }
        val current = map[componentId] ?: JSONObject()
        current.put("installed", true)
        current.put("active", active)
        map[componentId] = current
        saveStateMap(map)
    }

    private fun loadStateMap(): MutableMap<String, JSONObject> {
        val result = mutableMapOf<String, JSONObject>()
        if (!stateFile.exists()) return result
        runCatching {
            val arr = JSONArray(stateFile.readText())
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                result[obj.getString("id")] = obj
            }
        }
        return result
    }

    private fun saveStateMap(map: Map<String, JSONObject>) {
        val arr = JSONArray()
        map.forEach { (id, obj) ->
            obj.put("id", id)
            arr.put(obj)
        }
        stateFile.writeText(arr.toString(2))
    }


    private fun isDirectTrustedArchiveUrl(raw: String): Boolean {
        return runCatching {
            val url = URL(raw)
            val host = url.host.lowercase()
            val trustedHost = host == "github.com" ||
                host == "release-assets.githubusercontent.com" ||
                host.endsWith(".githubusercontent.com")
            val path = url.path.lowercase()
            val archive = listOf(".zip", ".tar.gz", ".tgz", ".tar", ".wcp").any { path.endsWith(it) }
            url.protocol == "https" && trustedHost && archive
        }.getOrDefault(false)
    }

    private companion object {
        const val MAX_PACKAGE_BYTES = 2L * 1024L * 1024L * 1024L
    }

    private fun defaultCatalog(): List<RuntimeComponent> = listOf(
        RuntimeComponent(
            id = "proton-10-arm64ec",
            name = "Proton 10 ARM64EC",
            version = "10.0-ec1",
            category = ComponentCategory.WINE,
            sizeMb = 340,
            description = "Camada Wine/Proton otimizada para ARM64EC com suporte moderno a jogos 64-bit e Steam.",
            sourceUrl = "https://github.com/ValveSoftware/Proton/releases"
        ),
        RuntimeComponent(
            id = "wine-10-wow64",
            name = "Wine 10.0 WoW64",
            version = "10.0",
            category = ComponentCategory.WINE,
            sizeMb = 290,
            description = "Excelente para títulos 32-bit/64-bit clássicos e jogos indie leves.",
            sourceUrl = "https://github.com/Kron4ek/Wine-Builds/releases"
        ),
        RuntimeComponent(
            id = "fex-emu-2601",
            name = "FEX-Emu",
            version = "2601",
            category = ComponentCategory.TRANSLATOR,
            sizeMb = 48,
            description = "Tradutor x86/x86-64 para ARM64 de baixa latência, ideal com Proton ARM64EC.",
            sourceUrl = "https://github.com/FEX-Emu/FEX/releases"
        ),
        RuntimeComponent(
            id = "box64-036",
            name = "Box64 Dynarec",
            version = "0.36.0",
            category = ComponentCategory.TRANSLATOR,
            sizeMb = 18,
            description = "Tradutor dinâmico x86_64 consolidado com presets SAFE/BALANCED/PERFORMANCE.",
            sourceUrl = "https://github.com/ptitSeb/box64/releases"
        ),
        RuntimeComponent(
            id = "dxvk-241",
            name = "DXVK",
            version = "2.4.1",
            category = ComponentCategory.DX_WRAPPER,
            sizeMb = 22,
            description = "Traduz DirectX 8/9/10/11 diretamente para Vulkan com cache de shaders.",
            sourceUrl = "https://github.com/doitsujin/dxvk/releases"
        ),
        RuntimeComponent(
            id = "vkd3d-213",
            name = "VKD3D-Proton",
            version = "2.13",
            category = ComponentCategory.DX_WRAPPER,
            sizeMb = 16,
            description = "Traduz DirectX 12 para Vulkan para jogos modernos e Unreal Engine 5.",
            sourceUrl = "https://github.com/HansKristian-Work/vkd3d-proton/releases"
        ),
        RuntimeComponent(
            id = "turnip-25",
            name = "Mesa Turnip Vulkan",
            version = "25.0.0",
            category = ComponentCategory.GPU_DRIVER,
            sizeMb = 12,
            description = "Driver Vulkan open-source de alto desempenho para GPUs Qualcomm Adreno.",
            sourceUrl = "https://github.com/K11MCH1/AdrenoToolsDrivers/releases"
        ),
        RuntimeComponent(
            id = "rootfs-ubuntu-arm64",
            name = "Linux RootFS Base (ARM64)",
            version = "24.04-slim",
            category = ComponentCategory.ROOTFS,
            sizeMb = 210,
            description = "Sistema base Linux + glibc + bibliotecas de áudio Pulse/ALSA e X11.",
            sourceUrl = "https://github.com/termux/proot-distro/releases"
        )
    )
}
