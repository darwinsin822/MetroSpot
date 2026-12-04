/**
 * MetroSpot Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.android.spotifyimport

import com.metrolist.shared.spotifyimport.SpotifyImportManager
import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull

@Serializable
data class SoundiizTrack(
    val title: String,
    val artists: List<String> = emptyList(),
)

@Serializable
data class SoundiizImportRequest(
    val title: String,
    val tracklist: List<SoundiizTrack>,
    val destination: String? = "ytmusic",
)

sealed interface SoundiizResult {
    data class Success(
        val nbTracks: Int,
        val shareUrl: String,
        val expiresAt: Long,
    ) : SoundiizResult

    data class Error(
        val message: String,
    ) : SoundiizResult
}

data class SoundiizPartLink(
    val title: String,
    val shareUrl: String,
    val expiresAt: Long,
    val trackCount: Int,
)

object SoundiizApi {
    private const val SOUNDIIZ_IMPORT_URL = "https://soundiiz.com/go/import-playlist"
    const val MAX_TRACKS_PER_IMPORT = 200

    private val client by lazy {
        HttpClient(OkHttp) {
            install(HttpTimeout) {
                requestTimeoutMillis = 30_000
                connectTimeoutMillis = 15_000
                socketTimeoutMillis = 30_000
            }
            engine {
                config {
                    followRedirects(true)
                    followSslRedirects(true)
                }
            }
        }
    }

    private val json by lazy {
        Json {
            ignoreUnknownKeys = true
            isLenient = true
            encodeDefaults = true
        }
    }

    fun chunkTracks(
        tracks: List<SpotifyImportManager.ImportTrack>,
        chunkSize: Int = MAX_TRACKS_PER_IMPORT,
    ): List<List<SpotifyImportManager.ImportTrack>> {
        if (tracks.isEmpty()) return emptyList()
        return tracks.chunked(chunkSize)
    }

    fun getPartTitle(
        baseTitle: String,
        partIndex: Int,
        totalParts: Int,
    ): String =
        if (totalParts > 1) {
            "$baseTitle (${partIndex + 1}/$totalParts)"
        } else {
            baseTitle
        }

    fun SpotifyImportManager.ImportTrack.toSoundiizTrack(): SoundiizTrack {
        val artistList =
            if (artist.isBlank()) {
                emptyList()
            } else {
                artist.split(",").map { it.trim() }.filter { it.isNotEmpty() }
            }
        return SoundiizTrack(
            title = title,
            artists = artistList,
        )
    }

    fun parseResponse(jsonString: String): SoundiizResult =
        try {
            val root = json.parseToJsonElement(jsonString).jsonObject
            val status = root["status"]?.jsonPrimitive?.contentOrNull
            if (status == "success") {
                val nbTracks = root["nbTracks"]?.jsonPrimitive?.intOrNull ?: 0
                val shareUrl = root["shareUrl"]?.jsonPrimitive?.contentOrNull.orEmpty()
                val expiresAt = root["expiresAt"]?.jsonPrimitive?.longOrNull ?: 0L
                if (shareUrl.isBlank()) {
                    SoundiizResult.Error("Soundiiz response incomplete: missing shareUrl")
                } else {
                    SoundiizResult.Success(
                        nbTracks = nbTracks,
                        shareUrl = shareUrl,
                        expiresAt = expiresAt,
                    )
                }
            } else {
                val message = root["message"]?.jsonPrimitive?.contentOrNull ?: "Soundiiz request failed"
                SoundiizResult.Error(message)
            }
        } catch (e: Exception) {
            SoundiizResult.Error("Failed to parse Soundiiz response: ${e.message}")
        }

    suspend fun postImport(
        title: String,
        tracks: List<SpotifyImportManager.ImportTrack>,
        destination: String? = "ytmusic",
    ): SoundiizResult =
        withContext(Dispatchers.IO) {
            val soundiizTracks = tracks.map { it.toSoundiizTrack() }
            val requestPayload =
                SoundiizImportRequest(
                    title = title,
                    tracklist = soundiizTracks,
                    destination = destination,
                )
            val bodyJson = json.encodeToString(requestPayload)

            var attempt = 0
            var lastError: String? = null

            while (attempt < 2) {
                attempt++
                try {
                    val response =
                        client.post(SOUNDIIZ_IMPORT_URL) {
                            header(HttpHeaders.ContentType, ContentType.Application.Json.toString())
                            header(HttpHeaders.UserAgent, "Mozilla/5.0 (Android; Mobile) MetroSpot/14.0.1")
                            header(HttpHeaders.Accept, ContentType.Application.Json.toString())
                            setBody(bodyJson)
                        }

                    if (response.status == HttpStatusCode.TooManyRequests) {
                        if (attempt < 2) {
                            delay(2500)
                            continue
                        } else {
                            return@withContext SoundiizResult.Error("Soundiiz rate limit exceeded (HTTP 429)")
                        }
                    }

                    return@withContext parseResponse(response.bodyAsText())
                } catch (e: Exception) {
                    lastError = e.message ?: e.javaClass.simpleName
                    if (attempt < 2) {
                        delay(1000)
                    }
                }
            }

            SoundiizResult.Error("Soundiiz connection error: ${lastError ?: "timeout"}")
        }
}
