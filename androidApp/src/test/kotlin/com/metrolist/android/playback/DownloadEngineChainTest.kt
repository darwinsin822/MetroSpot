/*
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.android.playback

import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class DownloadEngineChainTest {
    @Test
    fun enginesRunInOrderAndStopAfterFirstSuccessfulTransfer() =
        runTest {
            val called = mutableListOf<String>()
            val used =
                downloadWithEngineChain(
                    attempts =
                        listOf(
                            DownloadEngineAttempt("SABR") { called += "SABR"; throw IOException("offline") },
                            DownloadEngineAttempt("yt-dlp") { called += "yt-dlp"; "direct-url" },
                            DownloadEngineAttempt("NewPipe") { called += "NewPipe"; "unused" },
                        ),
                ) { _, resource ->
                    assertEquals("direct-url", resource)
                }

            assertEquals("yt-dlp", used)
            assertEquals(listOf("SABR", "yt-dlp"), called)
        }

    @Test
    fun eachEngineIsAttemptedOnlyOnce() =
        runTest {
            val calls = mutableMapOf<String, Int>()
            var caught: DownloadEngineChainException? = null
            try {
                downloadWithEngineChain(
                    attempts =
                        listOf("SABR", "yt-dlp", "NewPipe").map { engine ->
                            DownloadEngineAttempt(engine) {
                                calls[engine] = calls.getOrDefault(engine, 0) + 1
                                throw IOException("$engine unavailable")
                            }
                        },
                ) { _, _ -> }
            } catch (expected: DownloadEngineChainException) {
                caught = expected
            }
            val error = requireNotNull(caught) { "Expected all download engines to fail" }

            assertEquals(mapOf("SABR" to 1, "yt-dlp" to 1, "NewPipe" to 1), calls)
            assertEquals(listOf("SABR", "yt-dlp", "NewPipe"), error.failedEngines.map { it.first })
        }

    @Test
    fun cancellationStopsTheChainImmediately() =
        runTest {
            val called = mutableListOf<String>()
            var caught: CancellationException? = null
            try {
                downloadWithEngineChain(
                    attempts =
                        listOf(
                            DownloadEngineAttempt("SABR") { called += "SABR"; throw CancellationException("cancel") },
                            DownloadEngineAttempt("yt-dlp") { called += "yt-dlp"; "unused" },
                        ),
                ) { _, _ -> }
            } catch (expected: CancellationException) {
                caught = expected
            }
            assertEquals("cancel", caught?.message)
            assertEquals(listOf("SABR"), called)
        }

    @Test
    fun storageFailuresDoNotFallThroughToAnotherEngine() =
        runTest {
            val called = mutableListOf<String>()
            var caught: SecurityException? = null
            try {
                downloadWithEngineChain(
                    attempts =
                        listOf(
                            DownloadEngineAttempt("SABR") { "resource" },
                            DownloadEngineAttempt("yt-dlp") { called += "yt-dlp"; "unused" },
                        ),
                ) { _, _ -> throw SecurityException("storage denied") }
            } catch (expected: SecurityException) {
                caught = expected
            }
            assertEquals("storage denied", caught?.message)
            assertEquals(emptyList<String>(), called)
        }

    @Test
    fun transientFailureBackoffScalesBoundedlyAfterTwoFailures() {
        assertEquals(0L, transientFailureBackoffMs(0))
        assertEquals(0L, transientFailureBackoffMs(1))
        assertEquals(3_000L, transientFailureBackoffMs(2))
        assertEquals(6_000L, transientFailureBackoffMs(3))
        assertEquals(10_000L, transientFailureBackoffMs(4))
        assertEquals(15_000L, transientFailureBackoffMs(5))
        assertEquals(15_000L, transientFailureBackoffMs(20))
    }
}
