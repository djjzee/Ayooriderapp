package com.jcdevstudio.ayooriderapp.core.network

import android.util.Base64
import com.jcdevstudio.ayooriderapp.core.config.AppEnvironment
import com.jcdevstudio.ayooriderapp.core.image.ImageUploadOptimizer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL

object ProfilePhotoClient {
    suspend fun upload(token: String, bytes: ByteArray, mimeType: String): String? = withContext(Dispatchers.IO) {
        val webp = ImageUploadOptimizer.toWebp(bytes, maxSide = 720, quality = 76)
        val jsonBody = JSONObject()
            .put("mime_type", "image/webp")
            .put("image_base64", Base64.encodeToString(webp, Base64.NO_WRAP))
            .toString().toByteArray(Charsets.UTF_8)

        var lastNetworkError: Exception? = null
        repeat(2) { attempt ->
            var connection: HttpURLConnection? = null
            try {
                connection = (URL(AppEnvironment.apiBaseUrl + "profile/photo.php").openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    connectTimeout = 30_000
                    readTimeout = 90_000
                    doOutput = true
                    useCaches = false
                    instanceFollowRedirects = true
                    setFixedLengthStreamingMode(jsonBody.size)
                    setRequestProperty("Accept", "application/json")
                    setRequestProperty("Authorization", "Bearer $token")
                    setRequestProperty("Content-Type", "application/json; charset=utf-8")
                    setRequestProperty("User-Agent", "AYOO-Rider-Android")
                }
                connection.outputStream.use { it.write(jsonBody); it.flush() }
                val code = connection.responseCode
                val stream = if (code in 200..299) connection.inputStream else connection.errorStream
                val raw = stream?.use { BufferedReader(InputStreamReader(it, Charsets.UTF_8)).readText() }.orEmpty().trim().removePrefix("\uFEFF")
                val first = raw.indexOf('{')
                val last = raw.lastIndexOf('}')
                val jsonText = if (first >= 0 && last > first) raw.substring(first, last + 1) else raw
                val json = try { JSONObject(jsonText) } catch (_: Exception) {
                    throw RiderApiException("Invalid live server response (HTTP $code).")
                }
                if (code !in 200..299 || !json.optBoolean("success")) {
                    throw RiderApiException(json.optString("message").takeIf { it.isNotBlank() } ?: "Unable to upload profile photo (HTTP $code).")
                }
                return@withContext json.optJSONObject("data")?.optString("profile_photo")?.takeIf { it.isNotBlank() && it != "null" }
            } catch (e: RiderApiException) {
                throw e
            } catch (e: Exception) {
                lastNetworkError = e
                if (attempt == 0) Thread.sleep(1200)
            } finally {
                connection?.disconnect()
            }
        }
        throw RiderApiException("Can't reach the AYOO live server to update your photo. Check your internet connection and try again.")
    }
}
