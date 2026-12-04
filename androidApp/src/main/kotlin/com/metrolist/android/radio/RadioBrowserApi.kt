/**
 * MetroSpot Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.android.radio

import com.metrolist.android.radio.model.RadioFacetOption
import com.metrolist.android.radio.model.RadioStation
import com.metrolist.shared.network.sharedOkHttpClient
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okio.Buffer
import timber.log.Timber
import java.io.IOException

object RadioPlaylistParser {
    private val PLS_FILE_LINE = Regex("^File\\d+\\s*=\\s*(.+)$", RegexOption.IGNORE_CASE)
    private val XSPF_LOCATION_TAG = Regex("<location>\\s*(https?://[^<\\s]+)\\s*</location>", RegexOption.IGNORE_CASE)

    fun isHlsUrl(
        url: String,
        hlsFlag: Int = 0,
    ): Boolean = hlsFlag == 1 || url.substringBefore('?').endsWith(".m3u8", ignoreCase = true)

    fun parsePlaylistStreamUrl(
        content: String,
        sourceUrl: String,
    ): String? {
        if (content.contains("#EXT-X-", ignoreCase = true)) {
            return sourceUrl
        }
        val lines = content.lineSequence().map { it.trim() }.filter { it.isNotEmpty() }.toList()
        if (lines.any { it.startsWith("[playlist]", ignoreCase = true) }) {
            for (line in lines) {
                val match = PLS_FILE_LINE.matchEntire(line) ?: continue
                val candidate = match.groupValues[1].trim()
                if (isHttpUrl(candidate)) return candidate
            }
        }
        if (content.contains("<location>", ignoreCase = true)) {
            val match = XSPF_LOCATION_TAG.find(content)
            val candidate = match?.groupValues?.get(1)?.trim()
            if (candidate != null && isHttpUrl(candidate)) return candidate
        }
        for (line in lines) {
            if (line.startsWith("#")) continue
            if (isHttpUrl(line)) return line
        }
        return null
    }

    fun isPlaylistCandidateUrl(url: String): Boolean {
        val path = url.substringBefore('?').substringBefore('#').lowercase()
        return path.endsWith(".m3u") || path.endsWith(".pls") || path.endsWith(".xspf")
    }

    fun isHttpUrl(url: String): Boolean = url.trim().toHttpUrlOrNull() != null
}

class RadioBrowserApi(
    private val client: OkHttpClient = sharedOkHttpClient,
) {
    private val json = Json { ignoreUnknownKeys = true }

    suspend fun searchStations(
        query: String = "",
        country: String? = null,
        tag: String? = null,
        language: String? = null,
        offset: Int = 0,
        limit: Int = PAGE_SIZE,
    ): List<RadioStation> =
        withContext(Dispatchers.IO) {
            val trimmedQuery = query.trim()
            val hasFilter =
                trimmedQuery.isNotBlank() ||
                    !country.isNullOrBlank() ||
                    !tag.isNullOrBlank() ||
                    !language.isNullOrBlank()
            val body =
                executeAcrossMirrors { baseUrl ->
                    val baseHttpUrl =
                        if (hasFilter) {
                            "$baseUrl/json/stations/search"
                        } else {
                            "$baseUrl/json/stations/topvote"
                        }.toHttpUrlOrNull() ?: error("Invalid radio mirror URL: $baseUrl")

                    val builder =
                        baseHttpUrl
                            .newBuilder()
                            .addQueryParameter("hidebroken", "true")
                            .addQueryParameter("limit", limit.toString())
                            .addQueryParameter("offset", offset.toString())

                    if (hasFilter) {
                        builder
                            .addQueryParameter("order", "votes")
                            .addQueryParameter("reverse", "true")
                        if (trimmedQuery.isNotBlank()) builder.addQueryParameter("name", trimmedQuery)
                        if (!country.isNullOrBlank()) {
                            builder
                                .addQueryParameter("country", country)
                                .addQueryParameter("countryExact", "true")
                        }
                        if (!tag.isNullOrBlank()) {
                            builder
                                .addQueryParameter("tag", tag)
                                .addQueryParameter("tagExact", "true")
                        }
                        if (!language.isNullOrBlank()) {
                            builder
                                .addQueryParameter("language", language)
                                .addQueryParameter("languageExact", "true")
                        }
                    }
                    builder.build().toString()
                }
            json
                .decodeFromString<List<RadioBrowserStationDto>>(body)
                .mapNotNull { it.toDomain() }
                .distinctBy { it.stationUuid }
        }

    suspend fun fetchCountries(limit: Int = 80): List<RadioFacetOption> =
        fetchFacetList(endpoint = "countries", limit = limit)

    suspend fun fetchTags(limit: Int = 80): List<RadioFacetOption> =
        fetchFacetList(endpoint = "tags", limit = limit)

    suspend fun fetchLanguages(limit: Int = 80): List<RadioFacetOption> =
        fetchFacetList(endpoint = "languages", limit = limit)

    suspend fun resolvePlayableStreamUrl(rawUrl: String): String =
        withContext(Dispatchers.IO) {
            if (!RadioPlaylistParser.isHttpUrl(rawUrl)) return@withContext rawUrl
            var currentUrl = rawUrl
            repeat(2) {
                if (!RadioPlaylistParser.isPlaylistCandidateUrl(currentUrl)) return@withContext currentUrl
                val resolved =
                    runCatching {
                        val request =
                            Request
                                .Builder()
                                .url(currentUrl)
                                .header("User-Agent", USER_AGENT)
                                .build()
                        client.newCall(request).execute().use { response ->
                            if (!response.isSuccessful) return@use currentUrl
                            val contentType = response.header("Content-Type").orEmpty().lowercase()
                            if (contentType.contains("mpegurl") && !currentUrl.endsWith(".m3u", ignoreCase = true)) {
                                return@use currentUrl
                            }
                            val buffer = Buffer()
                            response.body.source().read(buffer, 16_384L)
                            val text = buffer.readUtf8()
                            RadioPlaylistParser.parsePlaylistStreamUrl(text, currentUrl) ?: currentUrl
                        }
                    }.getOrDefault(currentUrl)
                if (resolved == currentUrl) return@withContext currentUrl
                currentUrl = resolved
            }
            currentUrl
        }

    suspend fun registerStationClick(stationUuid: String) {
        if (stationUuid.isBlank() || stationUuid.startsWith("custom_")) return
        withContext(Dispatchers.IO) {
            runCatching {
                executeAcrossMirrors { baseUrl -> "$baseUrl/json/url/$stationUuid" }
            }.onFailure { error ->
                Timber.tag(TAG).d(error, "radio click ping skipped uuid=%s", stationUuid)
            }
        }
    }

    private suspend fun fetchFacetList(
        endpoint: String,
        limit: Int,
    ): List<RadioFacetOption> =
        withContext(Dispatchers.IO) {
            val body =
                executeAcrossMirrors { baseUrl ->
                    "$baseUrl/json/$endpoint?order=stationcount&reverse=true&hidebroken=true&limit=$limit"
                }
            json
                .decodeFromString<List<RadioFacetDto>>(body)
                .filter { it.name.isNotBlank() && it.stationCount > 0 }
                .map { RadioFacetOption(name = it.name.trim(), stationCount = it.stationCount) }
                .distinctBy { it.name.lowercase() }
        }

    private fun executeAcrossMirrors(buildUrl: (String) -> String): String {
        var lastError: Throwable? = null
        for (mirror in MIRRORS) {
            val url = buildUrl(mirror)
            val request =
                Request
                    .Builder()
                    .url(url)
                    .header("User-Agent", USER_AGENT)
                    .build()
            try {
                client.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) {
                        throw IOException("HTTP ${response.code} from $mirror")
                    }
                    return response.body.string()
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                lastError = e
                Timber.tag(TAG).w(e, "radio mirror failed url=%s", url)
            }
        }
        throw lastError ?: IOException("All radio mirrors unreachable")
    }

    @Serializable
    private data class RadioBrowserStationDto(
        @SerialName("stationuuid") val stationUuid: String = "",
        val name: String = "",
        val url: String = "",
        @SerialName("url_resolved") val urlResolved: String = "",
        val homepage: String = "",
        val favicon: String = "",
        val country: String = "",
        val state: String = "",
        val language: String = "",
        val tags: String = "",
        val codec: String = "",
        val bitrate: Int = 0,
        val votes: Int = 0,
        val hls: Int = 0,
    ) {
        fun toDomain(): RadioStation? {
            val effective = urlResolved.ifBlank { url }.trim()
            if (stationUuid.isBlank() || name.isBlank() || !RadioPlaylistParser.isHttpUrl(effective)) {
                return null
            }
            return RadioStation(
                stationUuid = stationUuid,
                name = name.trim(),
                streamUrl = url.trim().ifBlank { effective },
                resolvedUrl = urlResolved.trim(),
                homepage = homepage.trim(),
                favicon = favicon.trim(),
                country = country.trim(),
                state = state.trim(),
                language = language.trim(),
                tags = tags.trim(),
                codec = codec.trim(),
                bitrate = bitrate.coerceAtLeast(0),
                votes = votes.coerceAtLeast(0),
                isHls = RadioPlaylistParser.isHlsUrl(effective, hls),
            )
        }
    }

    @Serializable
    private data class RadioFacetDto(
        val name: String = "",
        @SerialName("stationcount") val stationCount: Int = 0,
    )

    companion object {
        const val PAGE_SIZE = 40
        private const val TAG = "RadioBrowserApi"
        private const val USER_AGENT = "MetroSpot/14.0.2"
        private val MIRRORS =
            listOf(
                "https://de1.api.radio-browser.info",
                "https://fi1.api.radio-browser.info",
                "https://at1.api.radio-browser.info",
            )
    }
}
