/**
 * MetroSpot Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.android.radio.model

import com.metrolist.shared.model.ArtistTiny
import com.metrolist.shared.model.SongItem
import kotlinx.serialization.Serializable

const val RADIO_SONG_ID_PREFIX = "radio_"

fun isRadioSongId(songId: String?): Boolean = songId?.startsWith(RADIO_SONG_ID_PREFIX) == true

enum class RadioSortMode(val rawValue: Int) {
    MY_ORDER(0),
    NAME(1),
    RECENT(2),
    ;

    fun next(): RadioSortMode =
        when (this) {
            MY_ORDER -> NAME
            NAME -> RECENT
            RECENT -> MY_ORDER
        }

    companion object {
        fun fromRaw(rawValue: Int): RadioSortMode = entries.firstOrNull { it.rawValue == rawValue } ?: MY_ORDER
    }
}

@Serializable
data class RadioStation(
    val stationUuid: String,
    val name: String,
    val streamUrl: String,
    val resolvedUrl: String = "",
    val homepage: String = "",
    val favicon: String = "",
    val country: String = "",
    val state: String = "",
    val language: String = "",
    val tags: String = "",
    val codec: String = "",
    val bitrate: Int = 0,
    val votes: Int = 0,
    val isHls: Boolean = false,
    val isCustom: Boolean = false,
    val addedAt: Long = 0L,
    val lastPlayedAt: Long = 0L,
) {
    val songId: String
        get() = "$RADIO_SONG_ID_PREFIX$stationUuid"

    val effectiveUrl: String
        get() = resolvedUrl.ifBlank { streamUrl }

    fun formatMetadataLine(): String {
        val location =
            state.takeIf { it.isNotBlank() && !it.equals(country, ignoreCase = true) }
                ?.let { stateName ->
                    if (country.isNotBlank()) "$stateName · $country" else stateName
                }
                ?: country
        val bitrateLabel = if (bitrate > 0) "$bitrate kbps" else ""
        return listOf(location, codec.uppercase(), bitrateLabel)
            .filter { it.isNotBlank() }
            .joinToString(" · ")
    }

    fun toSongItem(liveLabel: String = "Live"): SongItem {
        val detail =
            listOf(liveLabel, country.takeIf { it.isNotBlank() })
                .filterNotNull()
                .joinToString(" · ")
                .ifBlank { liveLabel }
        return SongItem(
            id = songId,
            title = name,
            thumbnail = favicon.takeIf { it.isNotBlank() },
            artists = listOf(ArtistTiny(id = null, name = detail)),
            album = null,
            duration = null,
            endpointParams = effectiveUrl,
            isLocal = false,
        )
    }
}

data class RadioFacetOption(
    val name: String,
    val stationCount: Int,
)
