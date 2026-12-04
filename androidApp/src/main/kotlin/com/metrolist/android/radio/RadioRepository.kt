/**
 * MetroSpot Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.android.radio

import com.metrolist.android.radio.model.RadioSortMode
import com.metrolist.android.radio.model.RadioStation
import com.metrolist.shared.settings.Settings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import timber.log.Timber
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

class RadioRepository {
    private val json = Json { ignoreUnknownKeys = true }
    private val lock = Any()
    private val knownStations = ConcurrentHashMap<String, RadioStation>()

    private val _savedStations = MutableStateFlow(readStations(Settings.shared.savedRadioStationsJson))
    val savedStations: StateFlow<List<RadioStation>> = _savedStations.asStateFlow()

    private val _recentStations = MutableStateFlow(readStations(Settings.shared.recentRadioStationsJson))
    val recentStations: StateFlow<List<RadioStation>> = _recentStations.asStateFlow()

    private val _sortMode = MutableStateFlow(RadioSortMode.fromRaw(Settings.shared.radioSortMode))
    val sortMode: StateFlow<RadioSortMode> = _sortMode.asStateFlow()

    init {
        (_savedStations.value + _recentStations.value).forEach { station ->
            knownStations[station.stationUuid] = station
        }
    }

    fun cacheKnownStations(stations: Collection<RadioStation>) {
        stations.forEach { station ->
            knownStations[station.stationUuid] = station
        }
    }

    fun findStationBySongId(songId: String): RadioStation? {
        val uuid = songId.removePrefix("radio_")
        return _savedStations.value.firstOrNull { it.stationUuid == uuid }
            ?: _recentStations.value.firstOrNull { it.stationUuid == uuid }
            ?: knownStations[uuid]
    }

    fun sortedSavedStations(
        stations: List<RadioStation> = _savedStations.value,
        mode: RadioSortMode = _sortMode.value,
    ): List<RadioStation> =
        when (mode) {
            RadioSortMode.MY_ORDER -> stations
            RadioSortMode.NAME -> stations.sortedBy { it.name.lowercase() }
            RadioSortMode.RECENT -> {
                val recentTimestamps = _recentStations.value.associate { it.stationUuid to it.lastPlayedAt }
                stations.sortedByDescending { recentTimestamps[it.stationUuid] ?: it.addedAt }
            }
        }

    fun cycleSortMode(): RadioSortMode {
        val next = _sortMode.value.next()
        synchronized(lock) {
            Settings.shared.radioSortMode = next.rawValue
            _sortMode.value = next
        }
        return next
    }

    fun toggleSaved(station: RadioStation): Boolean =
        synchronized(lock) {
            knownStations[station.stationUuid] = station
            val current = _savedStations.value
            val exists = current.any { it.stationUuid == station.stationUuid }
            val updated =
                if (exists) {
                    current.filterNot { it.stationUuid == station.stationUuid }
                } else {
                    listOf(station.copy(addedAt = System.currentTimeMillis())) + current
                }
            _savedStations.value = updated
            Settings.shared.savedRadioStationsJson = json.encodeToString(updated)
            !exists
        }

    fun addCustomStation(
        name: String,
        streamUrl: String,
        country: String = "",
        genre: String = "",
    ): RadioStation {
        val now = System.currentTimeMillis()
        val station =
            RadioStation(
                stationUuid = "custom_${UUID.randomUUID()}",
                name = name.trim(),
                streamUrl = streamUrl.trim(),
                resolvedUrl = streamUrl.trim(),
                country = country.trim(),
                tags = genre.trim(),
                codec = if (streamUrl.contains(".m3u8", ignoreCase = true)) "HLS" else "",
                isHls = streamUrl.contains(".m3u8", ignoreCase = true),
                isCustom = true,
                addedAt = now,
            )
        synchronized(lock) {
            knownStations[station.stationUuid] = station
            val updated = listOf(station) + _savedStations.value
            _savedStations.value = updated
            Settings.shared.savedRadioStationsJson = json.encodeToString(updated)
        }
        return station
    }

    fun recordPlayed(station: RadioStation) {
        synchronized(lock) {
            val playedStation = station.copy(lastPlayedAt = System.currentTimeMillis())
            knownStations[playedStation.stationUuid] = playedStation
            val updated =
                (listOf(playedStation) + _recentStations.value.filterNot { it.stationUuid == playedStation.stationUuid })
                    .take(MAX_RECENT_STATIONS)
            _recentStations.value = updated
            Settings.shared.recentRadioStationsJson = json.encodeToString(updated)
        }
    }

    private fun readStations(rawJson: String): List<RadioStation> =
        if (rawJson.isBlank()) {
            emptyList()
        } else {
            try {
                json.decodeFromString<List<RadioStation>>(rawJson)
            } catch (e: Exception) {
                Timber.tag(TAG).w(e, "Failed to parse stored radio stations")
                emptyList()
            }
        }

    companion object {
        private const val TAG = "RadioRepository"
        private const val MAX_RECENT_STATIONS = 12
    }
}
