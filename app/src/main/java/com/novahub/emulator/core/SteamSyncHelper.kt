package com.novahub.emulator.core

import com.novahub.emulator.model.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.util.UUID

/**
 * Syncs public Steam metadata & cover art by AppID using the public Steam Store API
 * (no login/credentials required) and parses local Steam appmanifest_*.acf files.
 */
object SteamSyncHelper {

    data class SteamAppMetadata(
        val appId: String,
        val title: String,
        val genre: String,
        val coverUrl: String,
        val headerUrl: String,
        val shortDescription: String
    )

    suspend fun fetchPublicAppMetadata(appIdRaw: String): SteamAppMetadata? = withContext(Dispatchers.IO) {
        val appId = appIdRaw.trim().filter { it.isDigit() }
        if (appId.isEmpty()) return@withContext null

        val coverUrl = "https://cdn.cloudflare.steamstatic.com/steam/apps/$appId/library_600x900.jpg"
        val headerUrl = "https://cdn.cloudflare.steamstatic.com/steam/apps/$appId/header.jpg"

        runCatching {
            val url = URL("https://store.steampowered.com/api/appdetails?appids=$appId&l=brazilian")
            val conn = (url.openConnection() as HttpURLConnection).apply {
                connectTimeout = 8000
                readTimeout = 8000
                setRequestProperty("User-Agent", "NovaHub-Android/1.0")
            }
            if (conn.responseCode !in 200..299) return@withContext null
            val body = conn.inputStream.bufferedReader().readText()
            val root = JSONObject(body).optJSONObject(appId) ?: return@withContext null
            if (!root.optBoolean("success", false)) return@withContext null
            val data = root.optJSONObject("data") ?: return@withContext null
            val title = data.optString("name", "Steam App $appId")
            val genresArr = data.optJSONArray("genres")
            val genre = genresArr?.optJSONObject(0)?.optString("description") ?: "Steam PC"
            val desc = data.optString("short_description", "")
            SteamAppMetadata(
                appId = appId,
                title = title,
                genre = genre,
                coverUrl = coverUrl,
                headerUrl = data.optString("header_image", headerUrl),
                shortDescription = desc
            )
        }.getOrNull()
    }

    fun parseLocalAcf(file: File): GameEntry? {
        return runCatching {
            val text = file.readText()
            val appId = Regex("\"appid\"\\s+\"(\\d+)\"").find(text)?.groupValues?.get(1) ?: return null
            val name = Regex("\"name\"\\s+\"([^\"]+)\"").find(text)?.groupValues?.get(1) ?: "Steam Game $appId"
            val installDir = Regex("\"installdir\"\\s+\"([^\"]+)\"").find(text)?.groupValues?.get(1) ?: name
            val sizeBytes = Regex("\"SizeOnDisk\"\\s+\"(\\d+)\"").find(text)?.groupValues?.get(1)?.toLongOrNull() ?: 0L

            GameEntry(
                id = "steam-$appId-${UUID.randomUUID().toString().take(4)}",
                title = name,
                executablePath = File(file.parentFile, "common/$installDir").absolutePath,
                platform = GamePlatform.STEAM,
                genre = "Steam PC",
                sizeMb = (sizeBytes / (1024L * 1024L)).toInt(),
                steamAppId = appId,
                coverUrl = "https://cdn.cloudflare.steamstatic.com/steam/apps/$appId/library_600x900.jpg",
                accentHex = 0xFF00B0FF,
                secondaryHex = 0xFF1DE9B6,
                compatibility = CompatibilityTier.PLAYABLE,
                compatibilityScore = 88,
                peSummary = "Importado via Steam manifest (AppID $appId)."
            )
        }.getOrNull()
    }
}
