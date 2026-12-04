package com.metrolist.android.radio

import com.metrolist.android.radio.model.RadioSortMode
import com.metrolist.android.radio.model.RadioStation
import com.metrolist.android.radio.model.isRadioSongId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RadioPlaylistParserTest {
    @Test
    fun m3uExtractsFirstHttpStreamUrl() {
        val m3u =
            """
            #EXTM3U
            #EXTINF:-1,Flaix FM
            https://streaming.example.com/flaixfm.aac
            https://backup.example.com/flaixfm.mp3
            """.trimIndent()

        val resolved = RadioPlaylistParser.parsePlaylistStreamUrl(m3u, "https://example.com/listen.m3u")
        assertEquals("https://streaming.example.com/flaixfm.aac", resolved)
    }

    @Test
    fun plsExtractsFileEntry() {
        val pls =
            """
            [playlist]
            NumberOfEntries=1
            File1=http://radio.example.org:8000/stream
            Title1=Test Station
            Length1=-1
            """.trimIndent()

        val resolved = RadioPlaylistParser.parsePlaylistStreamUrl(pls, "https://example.com/listen.pls")
        assertEquals("http://radio.example.org:8000/stream", resolved)
    }

    @Test
    fun hlsMasterPlaylistPreservesOriginalM3u8Url() {
        val hls =
            """
            #EXTM3U
            #EXT-X-VERSION:3
            #EXT-X-STREAM-INF:BANDWIDTH=128000
            chunklist_b128000.m3u8
            """.trimIndent()

        val url = "https://cdn.example.com/live/master.m3u8"
        val resolved = RadioPlaylistParser.parsePlaylistStreamUrl(hls, url)
        assertEquals(url, resolved)
        assertTrue(RadioPlaylistParser.isHlsUrl(url))
    }

    @Test
    fun emptyOrCommentOnlyPlaylistReturnsNull() {
        val invalid = "#EXTM3U\n# just a comment\n"
        assertNull(RadioPlaylistParser.parsePlaylistStreamUrl(invalid, "https://example.com/bad.m3u"))
    }

    @Test
    fun xspfExtractsLocationAndValidatesStrictHttpUrls() {
        val xspf =
            """
            <?xml version="1.0" encoding="UTF-8"?>
            <playlist version="1"><trackList><track><location>https://stream.example.net/live.mp3</location></track></trackList></playlist>
            """.trimIndent()
        assertEquals(
            "https://stream.example.net/live.mp3",
            RadioPlaylistParser.parsePlaylistStreamUrl(xspf, "https://example.com/listen.xspf"),
        )
        assertTrue(RadioPlaylistParser.isPlaylistCandidateUrl("https://example.com/listen.xspf?token=1"))
        assertFalse(RadioPlaylistParser.isHttpUrl("https://"))
        assertFalse(RadioPlaylistParser.isHttpUrl("https://bad host/stream"))
        assertTrue(RadioPlaylistParser.isHttpUrl("https://radio.example.com/live.aac"))
    }

    @Test
    fun stationMetadataAndSongMappingAreConsistent() {
        val station =
            RadioStation(
                stationUuid = "abc-123",
                name = "France Info",
                streamUrl = "https://icecast.radiofrance.fr/franceinfo-midfi.aac",
                country = "France",
                codec = "aac",
                bitrate = 192,
            )

        assertEquals("France · AAC · 192 kbps", station.formatMetadataLine())
        val song = station.toSongItem("Live")
        assertEquals("radio_abc-123", song.id)
        assertTrue(isRadioSongId(song.id))
        assertFalse(isRadioSongId("local_123"))
        assertFalse(song.isLocal)
        assertEquals("https://icecast.radiofrance.fr/franceinfo-midfi.aac", song.endpointParams)
        assertEquals(RadioSortMode.NAME, RadioSortMode.MY_ORDER.next())
        assertEquals(RadioSortMode.MY_ORDER, RadioSortMode.RECENT.next())
    }
}
