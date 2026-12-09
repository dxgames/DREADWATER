package com.example.browser

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

object IndexUpdateChecker {

    suspend fun fetchIndexSignature(targetUrl: String = GameUrlPolicy.TARGET_URL): String? =
        withContext(Dispatchers.IO) {
            var connection: HttpURLConnection? = null
            try {
                val url = URL(targetUrl)
                connection = (url.openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    instanceFollowRedirects = true
                    useCaches = false
                    connectTimeout = 6000
                    readTimeout = 6000
                    setRequestProperty("Cache-Control", "no-cache, no-store, must-revalidate")
                    setRequestProperty("Pragma", "no-cache")
                    setRequestProperty("Expires", "0")
                }

                val code = connection.responseCode
                if (code !in 200..299) return@withContext null

                val bodyBytes = connection.inputStream.use { it.readBytes() }
                val digest = MessageDigest.getInstance("SHA-256").digest(bodyBytes)
                digest.joinToString("") { "%02x".format(it) }
            } catch (_: Exception) {
                null
            } finally {
                connection?.disconnect()
            }
        }
}
