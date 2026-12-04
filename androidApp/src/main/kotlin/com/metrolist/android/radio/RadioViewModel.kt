/**
 * MetroSpot Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.android.radio

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.metrolist.android.radio.model.RadioFacetOption
import com.metrolist.android.radio.model.RadioSortMode
import com.metrolist.android.radio.model.RadioStation
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class RadioUiState(
    val savedStations: List<RadioStation> = emptyList(),
    val sortedSavedStations: List<RadioStation> = emptyList(),
    val recentStations: List<RadioStation> = emptyList(),
    val sortMode: RadioSortMode = RadioSortMode.MY_ORDER,
    val exploreStations: List<RadioStation> = emptyList(),
    val countries: List<RadioFacetOption> = emptyList(),
    val tags: List<RadioFacetOption> = emptyList(),
    val languages: List<RadioFacetOption> = emptyList(),
    val searchQuery: String = "",
    val selectedCountry: String? = null,
    val selectedTag: String? = null,
    val selectedLanguage: String? = null,
    val isLoadingExplore: Boolean = false,
    val isLoadingMore: Boolean = false,
    val exploreError: Boolean = false,
    val hasMore: Boolean = true,
) {
    val savedUuids: Set<String>
        get() = savedStations.mapTo(HashSet()) { it.stationUuid }
}

class RadioViewModel(
    private val api: RadioBrowserApi,
    private val repository: RadioRepository,
) : ViewModel() {
    private data class ExploreSlice(
        val exploreStations: List<RadioStation> = emptyList(),
        val countries: List<RadioFacetOption> = emptyList(),
        val tags: List<RadioFacetOption> = emptyList(),
        val languages: List<RadioFacetOption> = emptyList(),
        val searchQuery: String = "",
        val selectedCountry: String? = null,
        val selectedTag: String? = null,
        val selectedLanguage: String? = null,
        val isLoadingExplore: Boolean = false,
        val isLoadingMore: Boolean = false,
        val exploreError: Boolean = false,
        val hasMore: Boolean = true,
        val nextOffset: Int = 0,
    )

    private val exploreState = MutableStateFlow(ExploreSlice())
    private var initialLoadTriggered = false
    private var exploreJob: Job? = null
    private var loadMoreJob: Job? = null
    private var searchDebounceJob: Job? = null

    val uiState: StateFlow<RadioUiState> =
        combine(
            repository.savedStations,
            repository.recentStations,
            repository.sortMode,
            exploreState,
        ) { saved, recent, sortMode, explore ->
            RadioUiState(
                savedStations = saved,
                sortedSavedStations = repository.sortedSavedStations(saved, sortMode),
                recentStations = recent,
                sortMode = sortMode,
                exploreStations = explore.exploreStations,
                countries = explore.countries,
                tags = explore.tags,
                languages = explore.languages,
                searchQuery = explore.searchQuery,
                selectedCountry = explore.selectedCountry,
                selectedTag = explore.selectedTag,
                selectedLanguage = explore.selectedLanguage,
                isLoadingExplore = explore.isLoadingExplore,
                isLoadingMore = explore.isLoadingMore,
                exploreError = explore.exploreError,
                hasMore = explore.hasMore,
            )
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue =
                RadioUiState(
                    savedStations = repository.savedStations.value,
                    sortedSavedStations = repository.sortedSavedStations(),
                    recentStations = repository.recentStations.value,
                    sortMode = repository.sortMode.value,
                ),
        )

    fun ensureLoaded() {
        if (initialLoadTriggered) return
        initialLoadTriggered = true
        loadExplore(reset = true)
        loadFacets()
    }

    fun refresh(onDone: () -> Unit = {}) {
        searchDebounceJob?.cancel()
        loadExplore(reset = true, onDone = onDone)
        val current = exploreState.value
        if (current.countries.isEmpty() || current.tags.isEmpty() || current.languages.isEmpty()) {
            loadFacets()
        }
    }

    fun onSearchQueryChange(query: String) {
        exploreState.value = exploreState.value.copy(searchQuery = query)
        searchDebounceJob?.cancel()
        searchDebounceJob =
            viewModelScope.launch {
                delay(350L)
                loadExplore(reset = true)
            }
    }

    fun selectCountry(country: String?) {
        if (exploreState.value.selectedCountry == country) return
        searchDebounceJob?.cancel()
        exploreState.value = exploreState.value.copy(selectedCountry = country)
        loadExplore(reset = true)
    }

    fun selectTag(tag: String?) {
        if (exploreState.value.selectedTag == tag) return
        searchDebounceJob?.cancel()
        exploreState.value = exploreState.value.copy(selectedTag = tag)
        loadExplore(reset = true)
    }

    fun selectLanguage(language: String?) {
        if (exploreState.value.selectedLanguage == language) return
        searchDebounceJob?.cancel()
        exploreState.value = exploreState.value.copy(selectedLanguage = language)
        loadExplore(reset = true)
    }

    fun loadMore() {
        val current = exploreState.value
        if (current.isLoadingExplore || current.isLoadingMore || !current.hasMore) return
        loadExplore(reset = false)
    }

    fun cycleSortMode() {
        repository.cycleSortMode()
    }

    fun toggleSaved(station: RadioStation): Boolean = repository.toggleSaved(station)

    fun addCustomStation(
        name: String,
        streamUrl: String,
        country: String,
        genre: String,
    ): RadioStation = repository.addCustomStation(name = name, streamUrl = streamUrl, country = country, genre = genre)

    fun recordStationPlayed(station: RadioStation) {
        repository.recordPlayed(station)
        viewModelScope.launch {
            api.registerStationClick(station.stationUuid)
        }
    }

    fun findStationBySongId(songId: String?): RadioStation? = songId?.let(repository::findStationBySongId)

    private fun loadFacets() {
        viewModelScope.launch {
            val countries = runCatching { api.fetchCountries() }.getOrDefault(emptyList())
            val tags = runCatching { api.fetchTags() }.getOrDefault(emptyList())
            val languages = runCatching { api.fetchLanguages() }.getOrDefault(emptyList())
            exploreState.value =
                exploreState.value.copy(
                    countries = countries,
                    tags = tags,
                    languages = languages,
                )
        }
    }

    private fun loadExplore(
        reset: Boolean,
        onDone: () -> Unit = {},
    ) {
        if (reset) {
            exploreJob?.cancel()
            loadMoreJob?.cancel()
            val previous = exploreState.value
            exploreState.value =
                previous.copy(
                    isLoadingExplore = true,
                    isLoadingMore = false,
                    exploreError = false,
                    hasMore = true,
                    nextOffset = 0,
                )
            exploreJob =
                viewModelScope.launch {
                    val snapshot = exploreState.value
                    try {
                        val stations =
                            api.searchStations(
                                query = snapshot.searchQuery,
                                country = snapshot.selectedCountry,
                                tag = snapshot.selectedTag,
                                language = snapshot.selectedLanguage,
                                offset = 0,
                                limit = RadioBrowserApi.PAGE_SIZE,
                            )
                        repository.cacheKnownStations(stations)
                        exploreState.value =
                            exploreState.value.copy(
                                exploreStations = stations,
                                isLoadingExplore = false,
                                exploreError = false,
                                hasMore = stations.size >= RadioBrowserApi.PAGE_SIZE,
                                nextOffset = RadioBrowserApi.PAGE_SIZE,
                            )
                    } catch (e: CancellationException) {
                        throw e
                    } catch (_: Exception) {
                        exploreState.value =
                            exploreState.value.copy(
                                isLoadingExplore = false,
                                exploreError = true,
                            )
                    } finally {
                        onDone()
                    }
                }
        } else {
            val snapshot = exploreState.value
            val offset = snapshot.nextOffset
            exploreState.value = snapshot.copy(isLoadingMore = true)
            loadMoreJob =
                viewModelScope.launch {
                    try {
                        val more =
                            api.searchStations(
                                query = snapshot.searchQuery,
                                country = snapshot.selectedCountry,
                                tag = snapshot.selectedTag,
                                language = snapshot.selectedLanguage,
                                offset = offset,
                                limit = RadioBrowserApi.PAGE_SIZE,
                            )
                        repository.cacheKnownStations(more)
                        val merged = (exploreState.value.exploreStations + more).distinctBy { it.stationUuid }
                        exploreState.value =
                            exploreState.value.copy(
                                exploreStations = merged,
                                isLoadingMore = false,
                                hasMore = more.size >= RadioBrowserApi.PAGE_SIZE,
                                nextOffset = offset + RadioBrowserApi.PAGE_SIZE,
                            )
                    } catch (e: CancellationException) {
                        throw e
                    } catch (_: Exception) {
                        exploreState.value =
                            exploreState.value.copy(
                                isLoadingMore = false,
                            )
                    }
                }
        }
    }
}
