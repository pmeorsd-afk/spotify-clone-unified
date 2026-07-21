package com.metrolist.flac

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.net.HttpURLConnection
import java.net.URL
import javax.inject.Inject
import javax.inject.Singleton

@Serializable
data class SonglinkResponse(
    val entityUniqueId: String? = null,
    val userCountry: String? = null
)

@Singleton
class FlacAudioResolver @Inject constructor() {

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    private val userAgent =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/125.0.0.0 Safari/537.36"

    suspend fun resolveFlacStreamUrl(spotifyTrackId: String): String? = withContext(Dispatchers.IO) {
        try {
            val apiUrl = "https://api.song.link/v1-alpha.1/linksBySpotifyId?id=$spotifyTrackId&userCountry=US"
            val conn = URL(apiUrl).openConnection() as HttpURLConnection
            conn.requestMethod = "GET"
            conn.setRequestProperty("User-Agent", userAgent)
            conn.connectTimeout = 8000
            conn.readTimeout = 8000

            if (conn.responseCode != 200) {
                return@withContext null
            }

            val body = conn.inputStream.bufferedReader().use { it.readText() }
            val root = json.parseToJsonElement(body).jsonObject

            val linksByPlatform = root["linksByPlatform"]?.jsonObject
            val tidalObj = linksByPlatform?.get("tidal")?.jsonObject
            val tidalUrl = tidalObj?.get("url")?.jsonPrimitive?.content

            if (!tidalUrl.isNullOrEmpty()) {
                val trackIdMatch = Regex("""track/(\d+)""").find(tidalUrl)
                val tidalTrackId = trackIdMatch?.groupValues?.get(1)
                if (tidalTrackId != null) {
                    val communityUrl = "https://api.spotiflac.com/api/dl?id=$tidalTrackId&quality=LOSSLESS"
                    val dlConn = URL(communityUrl).openConnection() as HttpURLConnection
                    dlConn.requestMethod = "GET"
                    dlConn.setRequestProperty("User-Agent", userAgent)
                    dlConn.connectTimeout = 5000
                    dlConn.readTimeout = 5000

                    if (dlConn.responseCode == 200) {
                        val dlBody = dlConn.inputStream.bufferedReader().use { it.readText() }
                        val dlRoot = json.parseToJsonElement(dlBody).jsonObject
                        val streamUrl = dlRoot["url"]?.jsonPrimitive?.content
                        if (!streamUrl.isNullOrEmpty()) {
                            return@withContext streamUrl
                        }
                    }
                }
            }
            null
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }
}
