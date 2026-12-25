package com.novahub.emulator.data

import android.content.Context
import com.novahub.emulator.model.*
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * Local JSON persistence for the game library, per-game optimization profiles, and favorites.
 */
class GameLibraryRepository(private val context: Context) {

    private val libraryFile: File = File(context.filesDir, "game_library.json")

    fun loadGames(): List<GameEntry> {
        if (!libraryFile.exists()) {
            val seed = curatedShowcaseGames()
            saveGames(seed)
            return seed
        }
        return runCatching {
            val arr = JSONArray(libraryFile.readText())
            buildList {
                for (i in 0 until arr.length()) {
                    add(decodeGame(arr.getJSONObject(i)))
                }
            }
        }.getOrElse { curatedShowcaseGames() }
    }

    fun saveGames(games: List<GameEntry>) {
        val arr = JSONArray()
        games.forEach { arr.put(encodeGame(it)) }
        libraryFile.writeText(arr.toString(2))
    }

    private fun encodeGame(g: GameEntry): JSONObject {
        val cfg = g.config
        val cfgJson = JSONObject()
            .put("resolution", cfg.resolution)
            .put("fpsLimit", cfg.fpsLimit)
            .put("fsrEnabled", cfg.fsrEnabled)
            .put("fsrSharpness", cfg.fsrSharpness)
            .put("frameGenEnabled", cfg.frameGenEnabled)
            .put("translator", cfg.translator.name)
            .put("wineRuntime", cfg.wineRuntime.name)
            .put("graphicsWrapper", cfg.graphicsWrapper.name)
            .put("gpuDriver", cfg.gpuDriver.name)
            .put("dynarecPreset", cfg.dynarecPreset.name)
            .put("esyncEnabled", cfg.esyncEnabled)
            .put("fsyncEnabled", cfg.fsyncEnabled)
            .put("dxvkAsync", cfg.dxvkAsync)
            .put("shaderCacheEnabled", cfg.shaderCacheEnabled)
            .put("customEnvVars", cfg.customEnvVars)
            .put("launchArgs", cfg.launchArgs)
            .put("virtualControlsEnabled", cfg.virtualControlsEnabled)
            .put("hudEnabled", cfg.hudEnabled)
            .put("profileMode", cfg.profileMode.name)
            .put("containerId", cfg.containerId)

        return JSONObject()
            .put("id", g.id)
            .put("title", g.title)
            .put("executablePath", g.executablePath)
            .put("platform", g.platform.name)
            .put("genre", g.genre)
            .put("sizeMb", g.sizeMb)
            .put("steamAppId", g.steamAppId ?: "")
            .put("coverUrl", g.coverUrl ?: "")
            .put("accentHex", g.accentHex)
            .put("secondaryHex", g.secondaryHex)
            .put("compatibility", g.compatibility.name)
            .put("compatibilityScore", g.compatibilityScore)
            .put("lastPlayedEpochMs", g.lastPlayedEpochMs)
            .put("playTimeMinutes", g.playTimeMinutes)
            .put("isFavorite", g.isFavorite)
            .put("isDemoEntry", g.isDemoEntry)
            .put("peSummary", g.peSummary)
            .put("config", cfgJson)
    }

    private fun decodeGame(o: JSONObject): GameEntry {
        val c = o.optJSONObject("config") ?: JSONObject()
        val cfg = GameProfileConfig(
            resolution = c.optString("resolution", "1280x720"),
            fpsLimit = c.optInt("fpsLimit", 60),
            fsrEnabled = c.optBoolean("fsrEnabled", true),
            fsrSharpness = c.optInt("fsrSharpness", 60),
            frameGenEnabled = c.optBoolean("frameGenEnabled", false),
            translator = enumOrDefault(c.optString("translator"), CpuTranslator.FEX),
            wineRuntime = enumOrDefault(c.optString("wineRuntime"), WineRuntime.PROTON_ARM64EC),
            graphicsWrapper = enumOrDefault(c.optString("graphicsWrapper"), GraphicsWrapper.DXVK_2_4),
            gpuDriver = enumOrDefault(c.optString("gpuDriver"), GpuDriver.TURNIP_25),
            dynarecPreset = enumOrDefault(c.optString("dynarecPreset"), DynarecPreset.BALANCED),
            esyncEnabled = c.optBoolean("esyncEnabled", true),
            fsyncEnabled = c.optBoolean("fsyncEnabled", false),
            dxvkAsync = c.optBoolean("dxvkAsync", true),
            shaderCacheEnabled = c.optBoolean("shaderCacheEnabled", true),
            customEnvVars = c.optString("customEnvVars", "WINEDEBUG=-all\nDXVK_HUD=fps,gpuload"),
            launchArgs = c.optString("launchArgs", ""),
            virtualControlsEnabled = c.optBoolean("virtualControlsEnabled", true),
            hudEnabled = c.optBoolean("hudEnabled", true),
            profileMode = enumOrDefault(c.optString("profileMode"), OptimizationProfile.BALANCED),
            containerId = c.optString("containerId", "default-proton10")
        )
        return GameEntry(
            id = o.getString("id"),
            title = o.getString("title"),
            executablePath = o.getString("executablePath"),
            platform = enumOrDefault(o.optString("platform"), GamePlatform.PC_EXE),
            genre = o.optString("genre", "Ação"),
            sizeMb = o.optInt("sizeMb", 0),
            steamAppId = o.optString("steamAppId").takeIf { it.isNotBlank() },
            coverUrl = o.optString("coverUrl").takeIf { it.isNotBlank() },
            accentHex = o.optLong("accentHex", 0xFF00E5FF),
            secondaryHex = o.optLong("secondaryHex", 0xFF7C4DFF),
            compatibility = enumOrDefault(o.optString("compatibility"), CompatibilityTier.PLAYABLE),
            compatibilityScore = o.optInt("compatibilityScore", 85),
            lastPlayedEpochMs = o.optLong("lastPlayedEpochMs", 0L),
            playTimeMinutes = o.optInt("playTimeMinutes", 0),
            isFavorite = o.optBoolean("isFavorite", false),
            isDemoEntry = o.optBoolean("isDemoEntry", false),
            peSummary = o.optString("peSummary", ""),
            config = cfg
        )
    }

    private inline fun <reified T : Enum<T>> enumOrDefault(name: String, default: T): T =
        enumValues<T>().firstOrNull { it.name == name } ?: default

    private fun curatedShowcaseGames(): List<GameEntry> = listOf(
        GameEntry(
            id = "demo-hades2",
            title = "Hades II",
            executablePath = "/storage/emulated/0/Games/HadesII/Ship/Hades2.exe",
            platform = GamePlatform.STEAM,
            genre = "Roguelike • Ação",
            sizeMb = 6200,
            steamAppId = "1145350",
            coverUrl = "https://cdn.cloudflare.steamstatic.com/steam/apps/1145350/library_600x900.jpg",
            accentHex = 0xFF00E676,
            secondaryHex = 0xFF00897B,
            compatibility = CompatibilityTier.PERFECT,
            compatibilityScore = 97,
            lastPlayedEpochMs = System.currentTimeMillis() - 1000L * 60 * 35,
            playTimeMinutes = 148,
            isFavorite = true,
            isDemoEntry = true,
            peSummary = "PE32+ (64-bit) • x86_64 • DirectX 11 / Vulkan • Steamworks",
            config = GameProfileConfig(
                resolution = "1280x720",
                fpsLimit = 60,
                translator = CpuTranslator.FEX,
                wineRuntime = WineRuntime.PROTON_ARM64EC,
                graphicsWrapper = GraphicsWrapper.DXVK_2_4,
                dynarecPreset = DynarecPreset.PERFORMANCE
            )
        ),
        GameEntry(
            id = "demo-blasphemous2",
            title = "Blasphemous 2",
            executablePath = "/storage/emulated/0/Games/Blasphemous2/Blasphemous2.exe",
            platform = GamePlatform.PC_EXE,
            genre = "Metroidvania",
            sizeMb = 3100,
            steamAppId = "2114740",
            coverUrl = "https://cdn.cloudflare.steamstatic.com/steam/apps/2114740/library_600x900.jpg",
            accentHex = 0xFFFF6D00,
            secondaryHex = 0xFFD50000,
            compatibility = CompatibilityTier.PERFECT,
            compatibilityScore = 96,
            lastPlayedEpochMs = System.currentTimeMillis() - 1000L * 60 * 180,
            playTimeMinutes = 92,
            isFavorite = true,
            isDemoEntry = true,
            peSummary = "PE32+ (64-bit) • x86_64 • DirectX 11 • Unity",
            config = GameProfileConfig(
                resolution = "1280x720",
                fpsLimit = 60,
                translator = CpuTranslator.BOX64,
                wineRuntime = WineRuntime.WINE_10,
                graphicsWrapper = GraphicsWrapper.DXVK_2_4,
                dynarecPreset = DynarecPreset.BALANCED,
                containerId = "default-wine10"
            )
        ),
        GameEntry(
            id = "demo-gtav",
            title = "Grand Theft Auto V",
            executablePath = "/storage/emulated/0/Games/GTAV/GTA5.exe",
            platform = GamePlatform.PC_EXE,
            genre = "Mundo Aberto",
            sizeMb = 68400,
            steamAppId = "271590",
            coverUrl = "https://cdn.cloudflare.steamstatic.com/steam/apps/271590/library_600x900.jpg",
            accentHex = 0xFF00E5FF,
            secondaryHex = 0xFF2962FF,
            compatibility = CompatibilityTier.PLAYABLE,
            compatibilityScore = 82,
            playTimeMinutes = 45,
            isDemoEntry = true,
            peSummary = "PE32+ (64-bit) • x86_64 • DirectX 11 • Perfil Turbo recomendado",
            config = GameProfileConfig(
                resolution = "960x544",
                fpsLimit = 45,
                fsrEnabled = true,
                fsrSharpness = 75,
                translator = CpuTranslator.FEX,
                wineRuntime = WineRuntime.PROTON_ARM64EC,
                graphicsWrapper = GraphicsWrapper.DXVK_ASYNC,
                dynarecPreset = DynarecPreset.AGGRESSIVE,
                profileMode = OptimizationProfile.ULTRA_FPS
            )
        ),
        GameEntry(
            id = "demo-celeste",
            title = "Celeste",
            executablePath = "/storage/emulated/0/Games/Celeste/Celeste.exe",
            platform = GamePlatform.STEAM,
            genre = "Plataforma Indie",
            sizeMb = 1200,
            steamAppId = "504230",
            coverUrl = "https://cdn.cloudflare.steamstatic.com/steam/apps/504230/library_600x900.jpg",
            accentHex = 0xFFFF4081,
            secondaryHex = 0xFF7C4DFF,
            compatibility = CompatibilityTier.PERFECT,
            compatibilityScore = 99,
            playTimeMinutes = 63,
            isDemoEntry = true,
            peSummary = "PE32 (32-bit) • x86 • OpenGL / DirectX 9 • Super leve",
            config = GameProfileConfig(
                resolution = "1280x720",
                fpsLimit = 60,
                translator = CpuTranslator.BOX64,
                wineRuntime = WineRuntime.WINE_10,
                graphicsWrapper = GraphicsWrapper.WINED3D,
                dynarecPreset = DynarecPreset.SAFE,
                profileMode = OptimizationProfile.BATTERY,
                containerId = "default-wine10"
            )
        ),
        GameEntry(
            id = "demo-ori",
            title = "Ori and the Will of the Wisps",
            executablePath = "/storage/emulated/0/Games/OriWotW/oriwotw.exe",
            platform = GamePlatform.STEAM,
            genre = "Aventura",
            sizeMb = 11400,
            steamAppId = "1057090",
            coverUrl = "https://cdn.cloudflare.steamstatic.com/steam/apps/1057090/library_600x900.jpg",
            accentHex = 0xFF40C4FF,
            secondaryHex = 0xFF7C4DFF,
            compatibility = CompatibilityTier.PERFECT,
            compatibilityScore = 94,
            playTimeMinutes = 30,
            isDemoEntry = true,
            peSummary = "PE32+ (64-bit) • x86_64 • DirectX 11 • Unity",
            config = GameProfileConfig(
                resolution = "1280x720",
                fpsLimit = 60,
                translator = CpuTranslator.FEX,
                graphicsWrapper = GraphicsWrapper.DXVK_2_4
            )
        ),
        GameEntry(
            id = "demo-psp-gow",
            title = "Chains of Olympus (PSP)",
            executablePath = "/storage/emulated/0/ROMs/PSP/GodOfWar_CoO.iso",
            platform = GamePlatform.RETRO_PSP,
            genre = "Clássico • PSP",
            sizeMb = 1480,
            accentHex = 0xFFFFAB00,
            secondaryHex = 0xFFFF3D00,
            compatibility = CompatibilityTier.PERFECT,
            compatibilityScore = 98,
            playTimeMinutes = 25,
            isDemoEntry = true,
            peSummary = "ROM PSP (.ISO) • Integração Retro Hub",
            config = GameProfileConfig(resolution = "1280x720", fpsLimit = 60)
        )
    )
}
