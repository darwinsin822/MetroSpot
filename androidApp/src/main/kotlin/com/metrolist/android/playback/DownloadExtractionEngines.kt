/*
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.android.playback

import android.content.Context
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.youtube.playback.PlaybackResource
import dev.ffmpegkit_maintained.ytdlp.YtDlp
import dev.ffmpegkit_maintained.ytdlp.YtDlpRequest
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import org.schabi.newpipe.extractor.NewPipe
import org.schabi.newpipe.extractor.downloader.Downloader
import org.schabi.newpipe.extractor.downloader.Request as ExtractorRequest
import org.schabi.newpipe.extractor.downloader.Response as ExtractorResponse
import org.schabi.newpipe.extractor.stream.StreamInfo
import java.io.IOException
import java.util.concurrent.TimeUnit
import java.util.concurrent.TimeoutException
import java.util.concurrent.atomic.AtomicLong
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runInterruptible
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext

/**
 * Last-resort extractors used only for an explicit download. Playback keeps using the app's normal
 * resolver. Every method performs one extraction attempt and returns only an HTTPS media URL.
 */
internal object DownloadExtractionEngines {
    private val initLock = Any()
    private val attemptSequence = AtomicLong(0L)
    private val fallbackSemaphore = Semaphore(1)
    @Volatile private var newPipeInitialized = false
    @Volatile private var ytDlpInitialized = false
    private val client =
        OkHttpClient.Builder()
            .retryOnConnectionFailure(true)
            .callTimeout(45, TimeUnit.SECONDS)
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .build()

    suspend fun ytDlp(
        context: Context,
        song: SongItem,
    ): PlaybackResource =
        fallbackSemaphore.withPermit {
            withContext(Dispatchers.IO) {
                val videoUrl = youtubeUrl(song.id)
                ensureYtDlpInitialized(context)
                val taskId = "metrospot-download-${song.id}-${attemptSequence.incrementAndGet()}"
                val request =
                    YtDlpRequest(videoUrl)
                        .addOption("-f", "bestaudio[protocol^=http]/bestaudio")
                        .addOption("-g")
                        .addOption("--no-playlist")
                        .addOption("--no-warnings")
                        .addOption("--retries", "2")
                        .addOption("--extractor-retries", "2")
                        .addOption("--fragment-retries", "1")
                val future =
                    try {
                        YtDlp.executeAsync(taskId, request, null)
                    } catch (linkage: LinkageError) {
                        throw IOException("yt-dlp native runtime is unavailable", linkage)
                    }
                try {
                    val result = runInterruptible { future.get(YTDLP_TIMEOUT_SECONDS, TimeUnit.SECONDS) }
                    check(result.isSuccess) { result.errorOutput.ifBlank { "yt-dlp extraction failed" } }
                    result.output.lineSequence()
                        .map(String::trim)
                        .firstOrNull(::isHttpsUrl)
                        ?.let { directResource(song.id, it, "yt-dlp") }
                        ?: error("yt-dlp did not return an HTTPS audio URL")
                } catch (timeout: TimeoutException) {
                    YtDlp.requestCancel(taskId)
                    future.cancel(true)
                    throw IOException("yt-dlp extraction timed out", timeout)
                } catch (cancelled: CancellationException) {
                    YtDlp.requestCancel(taskId)
                    future.cancel(true)
                    throw cancelled
                } catch (linkage: LinkageError) {
                    YtDlp.requestCancel(taskId)
                    future.cancel(true)
                    throw IOException("yt-dlp native runtime is unavailable", linkage)
                }
            }
        }

    suspend fun newPipe(song: SongItem): PlaybackResource =
        fallbackSemaphore.withPermit {
            withContext(Dispatchers.IO) {
                ensureNewPipeInitialized()
                val info = StreamInfo.getInfo(NewPipe.getService("YouTube"), youtubeUrl(song.id))
                val audio =
                    info.audioStreams
                        .asSequence()
                        .filter { stream -> isHttpsUrl(stream.content) || isHttpsUrl(stream.url) }
                        .maxByOrNull { it.averageBitrate }
                        ?: error("NewPipe found no HTTPS audio stream")
                val streamUrl =
                    audio.content?.takeIf(::isHttpsUrl)
                        ?: audio.url?.takeIf(::isHttpsUrl)
                        ?: error("NewPipe found no HTTPS audio stream")
                directResource(song.id, streamUrl, "NewPipe")
            }
        }

    suspend fun cobalt(song: SongItem): PlaybackResource =
        fallbackSemaphore.withPermit {
            withContext(Dispatchers.IO) {
            val payload =
                JSONObject()
                    .put("url", youtubeUrl(song.id))
                    .put("downloadMode", "audio")
                    .put("audioFormat", "best")
                    .put("filenameStyle", "basic")
                    .toString()
            val request =
                Request.Builder()
                    .url(COBALT_API)
                    .header("Accept", "application/json")
                    .header("Origin", "https://cobalt.tools")
                    .header("Referer", "https://cobalt.tools/")
                    .post(payload.toRequestBody(JSON_MEDIA_TYPE))
                    .build()
            val body =
                runInterruptible {
                    client.newCall(request).execute().use { response ->
                        check(response.isSuccessful) { "Cobalt returned HTTP ${response.code}" }
                        response.body?.string().orEmpty()
                    }
                }
            val response = JSONObject(body)
            check(response.optString("status") in setOf("tunnel", "redirect")) {
                response.optString("text").ifBlank { "Cobalt did not return a direct audio URL" }
            }
            val url = response.optString("url")
            check(isHttpsUrl(url)) { "Cobalt did not return an HTTPS audio URL" }
            directResource(song.id, url, "Cobalt")
            }
        }

    private fun ensureYtDlpInitialized(context: Context) {
        if (ytDlpInitialized) return
        synchronized(initLock) {
            if (!ytDlpInitialized) {
                try {
                    YtDlp.init(context.applicationContext)
                } catch (linkage: LinkageError) {
                    throw IOException("yt-dlp native runtime is unavailable", linkage)
                }
                ytDlpInitialized = true
            }
        }
    }

    private fun ensureNewPipeInitialized() {
        if (newPipeInitialized) return
        synchronized(initLock) {
            if (!newPipeInitialized) {
                NewPipe.init(OkHttpExtractorDownloader(client))
                newPipeInitialized = true
            }
        }
    }

    private fun youtubeUrl(videoId: String): String {
        require(YOUTUBE_ID.matches(videoId)) { "Invalid YouTube video ID" }
        return "https://www.youtube.com/watch?v=$videoId"
    }

    private fun isHttpsUrl(url: String?): Boolean = url?.startsWith("https://", ignoreCase = true) == true

    private fun directResource(
        videoId: String,
        url: String,
        engine: String,
    ) = PlaybackResource(
        videoId = videoId,
        url = url,
        headers = emptyMap(),
        loudnessDb = null,
        expiresAt = null,
        clientName = engine,
        profileId = "download-$engine",
        requireBoundedRange = false,
    )

    private class OkHttpExtractorDownloader(
        private val client: OkHttpClient,
    ) : Downloader() {
        override fun execute(request: ExtractorRequest): ExtractorResponse {
            val builder = Request.Builder().url(request.url())
            request.headers().forEach { (name, values) -> values.forEach { builder.addHeader(name, it) } }
            val data = request.dataToSend()
            val requestBody =
                data?.toRequestBody(
                    request.headers().entries.firstOrNull { it.key.equals("Content-Type", ignoreCase = true) }
                        ?.value?.firstOrNull()?.toMediaType(),
                )
            builder.method(request.httpMethod(), requestBody)
            return client.newCall(builder.build()).execute().use { response ->
                ExtractorResponse(
                    response.code,
                    response.message,
                    response.headers.toMultimap(),
                    response.body?.string().orEmpty(),
                    response.request.url.toString(),
                )
            }
        }
    }

    private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
    private val YOUTUBE_ID = Regex("[A-Za-z0-9_-]{11}")
    private const val COBALT_API = "https://api.cobalt.tools/"
    private const val YTDLP_TIMEOUT_SECONDS = 45L
}

internal data class DownloadEngineAttempt<T : Any>(
    val engine: String,
    val resolve: suspend () -> T?,
)

internal class DownloadEngineChainException(
    val failedEngines: List<Pair<String, Throwable>>,
) : IOException(
        "All configured download engines failed",
        failedEngines.lastOrNull()?.second,
    )

/**
 * Attempts each configured engine once, in order. Cancellation and storage failures are terminal;
 * extraction/network/transfer failures allow the next engine to run.
 */
internal suspend fun <T : Any> downloadWithEngineChain(
    attempts: List<DownloadEngineAttempt<T>>,
    isCancelled: () -> Boolean = { false },
    onEngineStarted: suspend (String) -> Unit = {},
    onEngineFailed: suspend (String, Throwable) -> Unit = { _, _ -> },
    download: suspend (String, T) -> Unit,
): String {
    val failures = mutableListOf<Pair<String, Throwable>>()
    for (attempt in attempts) {
        if (isCancelled()) throw CancellationException("Download cancelled")
        onEngineStarted(attempt.engine)
        try {
            val resource = requireNotNull(attempt.resolve()) { "${attempt.engine} returned no audio stream" }
            download(attempt.engine, resource)
            return attempt.engine
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (failure: Exception) {
            if (isCancelled()) throw CancellationException("Download cancelled").also { it.initCause(failure) }
            val code = downloadFailureCode(failure)
            if (code == DownloadFailureCode.STORAGE_FULL || code == DownloadFailureCode.STORAGE_ACCESS) throw failure
            failures += attempt.engine to failure
            onEngineFailed(attempt.engine, failure)
        }
    }
    throw DownloadEngineChainException(failures)
}
