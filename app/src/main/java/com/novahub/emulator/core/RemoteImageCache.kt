package com.novahub.emulator.core

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

/**
 * Lightweight coroutine Bitmap cache (memory + disk) for Steam cover images.
 */
object RemoteImageCache {

    private val memoryCache = LruCache<String, Bitmap>(24)

    suspend fun load(context: Context, urlString: String): Bitmap? = withContext(Dispatchers.IO) {
        if (urlString.isBlank()) return@withContext null
        memoryCache.get(urlString)?.let { return@withContext it }

        val key = sha1(urlString)
        val file = File(context.cacheDir, "$key.cover")
        if (file.exists() && file.length() > 0) {
            val bmp = BitmapFactory.decodeFile(file.absolutePath)
            if (bmp != null) {
                memoryCache.put(urlString, bmp)
                return@withContext bmp
            }
        }

        runCatching {
            val conn = (URL(urlString).openConnection() as HttpURLConnection).apply {
                connectTimeout = 6000
                readTimeout = 8000
                setRequestProperty("User-Agent", "NovaHub-Android/1.0")
            }
            if (conn.responseCode !in 200..299) return@withContext null
            val bytes = conn.inputStream.readBytes()
            val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: return@withContext null
            file.writeBytes(bytes)
            memoryCache.put(urlString, bmp)
            bmp
        }.getOrNull()
    }

    private fun sha1(input: String): String {
        val md = MessageDigest.getInstance("SHA-1")
        return md.digest(input.toByteArray()).joinToString("") { "%02x".format(it) }
    }
}
