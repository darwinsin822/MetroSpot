/**
 * MetroSpot Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.android.radio.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.metrolist.android.radio.RadioPlaylistParser
import com.metrolist.android.radio.RadioUiState
import com.metrolist.android.radio.model.RadioFacetOption
import com.metrolist.android.radio.model.RadioSortMode
import com.metrolist.android.radio.model.RadioStation
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.cancel
import com.metrolist.shared.generated.resources.radio_add_custom
import com.metrolist.shared.generated.resources.radio_add_station
import com.metrolist.shared.generated.resources.radio_all_countries
import com.metrolist.shared.generated.resources.radio_all_genres
import com.metrolist.shared.generated.resources.radio_all_languages
import com.metrolist.shared.generated.resources.radio_country_optional
import com.metrolist.shared.generated.resources.radio_empty_explore
import com.metrolist.shared.generated.resources.radio_empty_saved
import com.metrolist.shared.generated.resources.radio_explore_stations
import com.metrolist.shared.generated.resources.radio_filter_country
import com.metrolist.shared.generated.resources.radio_filter_genre
import com.metrolist.shared.generated.resources.radio_filter_language
import com.metrolist.shared.generated.resources.radio_genre_optional
import com.metrolist.shared.generated.resources.radio_invalid_url
import com.metrolist.shared.generated.resources.radio_keep_listening
import com.metrolist.shared.generated.resources.radio_load_error
import com.metrolist.shared.generated.resources.radio_load_more
import com.metrolist.shared.generated.resources.radio_my_order
import com.metrolist.shared.generated.resources.radio_now_playing
import com.metrolist.shared.generated.resources.radio_remove_station
import com.metrolist.shared.generated.resources.radio_retry
import com.metrolist.shared.generated.resources.radio_save_station
import com.metrolist.shared.generated.resources.radio_search_hint
import com.metrolist.shared.generated.resources.radio_sort_name
import com.metrolist.shared.generated.resources.radio_sort_recent
import com.metrolist.shared.generated.resources.radio_station_name
import com.metrolist.shared.generated.resources.radio_stream_url
import com.metrolist.shared.generated.resources.radio_your_stations
import com.metrolist.shared.ui.icons.MetrolistIcons
import org.jetbrains.compose.resources.stringResource

fun LazyListScope.radioHubItems(
    uiState: RadioUiState,
    currentSongId: String?,
    activeRadioStation: RadioStation?,
    onPlayStation: (station: RadioStation, queueStations: List<RadioStation>, index: Int) -> Unit,
    onToggleSave: (RadioStation) -> Unit,
    onCycleSortMode: () -> Unit,
    onOpenAddCustomDialog: () -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onSelectCountry: (String?) -> Unit,
    onSelectTag: (String?) -> Unit,
    onSelectLanguage: (String?) -> Unit,
    onLoadMore: () -> Unit,
    onRetryExplore: () -> Unit,
) {
    if (activeRadioStation != null) {
        item(key = "radio_now_playing") {
            RadioNowPlayingBanner(
                station = activeRadioStation,
                isSaved = activeRadioStation.stationUuid in uiState.savedUuids,
                onClick = { onPlayStation(activeRadioStation, listOf(activeRadioStation), 0) },
                onToggleSave = { onToggleSave(activeRadioStation) },
            )
        }
    }

    item(key = "radio_your_stations_header") {
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp)
                    .padding(top = 10.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = stringResource(Res.string.radio_your_stations),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                val sortLabel =
                    when (uiState.sortMode) {
                        RadioSortMode.MY_ORDER -> stringResource(Res.string.radio_my_order)
                        RadioSortMode.NAME -> stringResource(Res.string.radio_sort_name)
                        RadioSortMode.RECENT -> stringResource(Res.string.radio_sort_recent)
                    }
                Text(
                    text = sortLabel,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier =
                        Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .clickable(onClick = onCycleSortMode)
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                )
                IconButton(
                    onClick = onOpenAddCustomDialog,
                    modifier = Modifier.size(36.dp),
                ) {
                    Icon(
                        imageVector = MetrolistIcons.Filled.Add,
                        contentDescription = stringResource(Res.string.radio_add_custom),
                        tint = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
        }
    }

    item(key = "radio_your_stations_row") {
        val savedStations = uiState.sortedSavedStations
        if (savedStations.isEmpty()) {
            Box(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 6.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerLow)
                        .border(
                            width = 1.dp,
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                            shape = RoundedCornerShape(16.dp),
                        ).clickable(onClick = onOpenAddCustomDialog)
                        .padding(horizontal = 16.dp, vertical = 18.dp),
                contentAlignment = Alignment.CenterStart,
            ) {
                Text(
                    text = stringResource(Res.string.radio_empty_saved),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 18.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                itemsIndexed(
                    items = savedStations,
                    key = { _, station -> "saved_${station.stationUuid}" },
                ) { index, station ->
                    RadioStationTileCard(
                        station = station,
                        artworkSize = 96.dp,
                        isPlaying = currentSongId == station.songId,
                        onClick = { onPlayStation(station, savedStations, index) },
                    )
                }
            }
        }
    }

    if (uiState.recentStations.isNotEmpty()) {
        item(key = "radio_continue_listening_header") {
            Text(
                text = stringResource(Res.string.radio_keep_listening),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(horizontal = 18.dp).padding(top = 14.dp, bottom = 6.dp),
            )
        }

        item(key = "radio_continue_listening_row") {
            val recent = uiState.recentStations
            LazyRow(
                contentPadding = PaddingValues(horizontal = 18.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                itemsIndexed(
                    items = recent,
                    key = { _, station -> "recent_${station.stationUuid}" },
                ) { index, station ->
                    RadioStationTileCard(
                        station = station,
                        artworkSize = 84.dp,
                        isPlaying = currentSongId == station.songId,
                        onClick = { onPlayStation(station, recent, index) },
                    )
                }
            }
        }
    }

    item(key = "radio_explore_header") {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(top = 16.dp),
        ) {
            Text(
                text = stringResource(Res.string.radio_explore_stations),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(horizontal = 18.dp, vertical = 4.dp),
            )
            OutlinedTextField(
                value = uiState.searchQuery,
                onValueChange = onSearchQueryChange,
                singleLine = true,
                placeholder = {
                    Text(
                        text = stringResource(Res.string.radio_search_hint),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = MetrolistIcons.Filled.Search,
                        contentDescription = null,
                    )
                },
                trailingIcon = {
                    if (uiState.searchQuery.isNotEmpty()) {
                        IconButton(onClick = { onSearchQueryChange("") }) {
                            Icon(
                                imageVector = MetrolistIcons.Filled.Close,
                                contentDescription = stringResource(Res.string.cancel),
                            )
                        }
                    }
                },
                shape = RoundedCornerShape(14.dp),
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 6.dp),
            )
            RadioExploreFilterRow(
                selectedCountry = uiState.selectedCountry,
                selectedTag = uiState.selectedTag,
                selectedLanguage = uiState.selectedLanguage,
                countries = uiState.countries,
                tags = uiState.tags,
                languages = uiState.languages,
                onSelectCountry = onSelectCountry,
                onSelectTag = onSelectTag,
                onSelectLanguage = onSelectLanguage,
            )
        }
    }

    when {
        uiState.isLoadingExplore && uiState.exploreStations.isEmpty() -> {
            item(key = "radio_explore_loading") {
                Box(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .padding(vertical = 36.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator()
                }
            }
        }

        uiState.exploreError && uiState.exploreStations.isEmpty() -> {
            item(key = "radio_explore_error") {
                Column(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 24.dp, vertical = 28.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = stringResource(Res.string.radio_load_error),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    OutlinedButton(onClick = onRetryExplore) {
                        Text(text = stringResource(Res.string.radio_retry))
                    }
                }
            }
        }

        uiState.exploreStations.isEmpty() -> {
            item(key = "radio_explore_empty") {
                Box(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .padding(vertical = 32.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = stringResource(Res.string.radio_empty_explore),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        else -> {
            if (uiState.exploreError) {
                item(key = "radio_explore_stale_error") {
                    Row(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 18.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = stringResource(Res.string.radio_load_error),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier.weight(1f).padding(end = 8.dp),
                        )
                        TextButton(onClick = onRetryExplore) {
                            Text(text = stringResource(Res.string.radio_retry))
                        }
                    }
                }
            }
            val stations = uiState.exploreStations
            itemsIndexed(
                items = stations,
                key = { _, station -> "explore_${station.stationUuid}" },
            ) { index, station ->
                val saved = station.stationUuid in uiState.savedUuids
                RadioExploreStationRow(
                    station = station,
                    isSaved = saved,
                    isPlaying = currentSongId == station.songId,
                    onPlay = { onPlayStation(station, stations, index) },
                    onToggleSave = { onToggleSave(station) },
                )
            }

            if (uiState.hasMore) {
                item(key = "radio_explore_load_more") {
                    Box(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .padding(vertical = 14.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (uiState.isLoadingMore) {
                            CircularProgressIndicator(modifier = Modifier.size(28.dp), strokeWidth = 2.5.dp)
                        } else {
                            OutlinedButton(onClick = onLoadMore) {
                                Text(text = stringResource(Res.string.radio_load_more))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RadioNowPlayingBanner(
    station: RadioStation,
    isSaved: Boolean,
    onClick: () -> Unit,
    onToggleSave: () -> Unit,
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick)
                .padding(horizontal = 18.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = stringResource(Res.string.radio_now_playing, station.name),
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.primary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f).padding(end = 8.dp),
        )
        IconButton(
            onClick = onToggleSave,
            modifier = Modifier.size(32.dp),
        ) {
            Icon(
                imageVector = if (isSaved) BookmarkFilledIcon else BookmarkOutlineIcon,
                contentDescription = stringResource(if (isSaved) Res.string.radio_remove_station else Res.string.radio_save_station),
                tint = if (isSaved) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@Composable
private fun RadioStationTileCard(
    station: RadioStation,
    artworkSize: Dp,
    isPlaying: Boolean,
    onClick: () -> Unit,
) {
    Column(
        modifier =
            Modifier
                .width(artworkSize)
                .clip(RoundedCornerShape(14.dp))
                .clickable(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        RadioStationArtwork(
            faviconUrl = station.favicon,
            size = artworkSize,
            cornerRadius = 14.dp,
            highlighted = isPlaying,
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = station.name,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = if (isPlaying) FontWeight.SemiBold else FontWeight.Medium,
            color = if (isPlaying) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun RadioExploreFilterRow(
    selectedCountry: String?,
    selectedTag: String?,
    selectedLanguage: String?,
    countries: List<RadioFacetOption>,
    tags: List<RadioFacetOption>,
    languages: List<RadioFacetOption>,
    onSelectCountry: (String?) -> Unit,
    onSelectTag: (String?) -> Unit,
    onSelectLanguage: (String?) -> Unit,
) {
    val allCountries = stringResource(Res.string.radio_all_countries)
    val allGenres = stringResource(Res.string.radio_all_genres)
    val allLanguages = stringResource(Res.string.radio_all_languages)

    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioFacetDropdownChip(
            label = stringResource(Res.string.radio_filter_country, selectedCountry ?: allCountries),
            selectedValue = selectedCountry,
            allLabel = allCountries,
            options = countries,
            onSelect = onSelectCountry,
        )
        RadioFacetDropdownChip(
            label = stringResource(Res.string.radio_filter_genre, selectedTag ?: allGenres),
            selectedValue = selectedTag,
            allLabel = allGenres,
            options = tags,
            onSelect = onSelectTag,
        )
        RadioFacetDropdownChip(
            label = stringResource(Res.string.radio_filter_language, selectedLanguage ?: allLanguages),
            selectedValue = selectedLanguage,
            allLabel = allLanguages,
            options = languages,
            onSelect = onSelectLanguage,
        )
    }
}

@Composable
private fun RadioFacetDropdownChip(
    label: String,
    selectedValue: String?,
    allLabel: String,
    options: List<RadioFacetOption>,
    onSelect: (String?) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    val active = selectedValue != null
    Box {
        Surface(
            onClick = { expanded = true },
            shape = RoundedCornerShape(10.dp),
            color =
                if (active) {
                    MaterialTheme.colorScheme.primaryContainer
                } else {
                    MaterialTheme.colorScheme.surfaceContainerLow
                },
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    color =
                        if (active) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                    maxLines = 1,
                )
                Icon(
                    imageVector = MetrolistIcons.Outlined.KeyboardArrowDown,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                    tint =
                        if (active) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                )
            }
        }
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            modifier = Modifier.heightIn(max = 360.dp),
        ) {
            DropdownMenuItem(
                text = { Text(allLabel, fontWeight = if (selectedValue == null) FontWeight.SemiBold else FontWeight.Normal) },
                onClick = {
                    expanded = false
                    onSelect(null)
                },
            )
            options.forEach { option ->
                val isCurrent = option.name.equals(selectedValue, ignoreCase = true)
                DropdownMenuItem(
                    text = {
                        Text(
                            text = "${option.name} (${option.stationCount})",
                            fontWeight = if (isCurrent) FontWeight.SemiBold else FontWeight.Normal,
                            color = if (isCurrent) MaterialTheme.colorScheme.primary else Color.Unspecified,
                        )
                    },
                    onClick = {
                        expanded = false
                        onSelect(option.name)
                    },
                )
            }
        }
    }
}

@Composable
private fun RadioExploreStationRow(
    station: RadioStation,
    isSaved: Boolean,
    isPlaying: Boolean,
    onPlay: () -> Unit,
    onToggleSave: () -> Unit,
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .clickable(onClick = onPlay)
                .padding(horizontal = 18.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        RadioStationArtwork(
            faviconUrl = station.favicon,
            size = 52.dp,
            cornerRadius = 12.dp,
            highlighted = isPlaying,
        )
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = station.name,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = if (isPlaying) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            val subtitle = station.formatMetadataLine()
            if (subtitle.isNotBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        IconButton(onClick = onToggleSave) {
            Icon(
                imageVector = if (isSaved) MetrolistIcons.Filled.Check else MetrolistIcons.Filled.Add,
                contentDescription = stringResource(if (isSaved) Res.string.radio_remove_station else Res.string.radio_save_station),
                tint = if (isSaved) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun RadioStationArtwork(
    faviconUrl: String,
    size: Dp,
    cornerRadius: Dp,
    highlighted: Boolean,
) {
    val shape = RoundedCornerShape(cornerRadius)
    val borderModifier =
        if (highlighted) {
            Modifier.border(width = 2.dp, color = MaterialTheme.colorScheme.primary, shape = shape)
        } else {
            Modifier
        }
    Box(
        modifier =
            Modifier
                .size(size)
                .clip(shape)
                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                .then(borderModifier),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = MetrolistIcons.Outlined.Radio,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
            modifier = Modifier.size(size * 0.45f),
        )
        if (faviconUrl.isNotBlank()) {
            AsyncImage(
                model = faviconUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

@Composable
fun AddCustomRadioStationDialog(
    onDismiss: () -> Unit,
    onAdd: (name: String, streamUrl: String, country: String, genre: String) -> Unit,
) {
    var name by remember { mutableStateOf("") }
    var streamUrl by remember { mutableStateOf("") }
    var country by remember { mutableStateOf("") }
    var genre by remember { mutableStateOf("") }
    var showInvalidUrl by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(text = stringResource(Res.string.radio_add_custom)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(stringResource(Res.string.radio_station_name)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = streamUrl,
                    onValueChange = {
                        streamUrl = it
                        showInvalidUrl = false
                    },
                    label = { Text(stringResource(Res.string.radio_stream_url)) },
                    singleLine = true,
                    isError = showInvalidUrl,
                    supportingText =
                        if (showInvalidUrl) {
                            { Text(stringResource(Res.string.radio_invalid_url)) }
                        } else {
                            null
                        },
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = country,
                    onValueChange = { country = it },
                    label = { Text(stringResource(Res.string.radio_country_optional)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = genre,
                    onValueChange = { genre = it },
                    label = { Text(stringResource(Res.string.radio_genre_optional)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(Res.string.cancel))
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val trimmedUrl = streamUrl.trim()
                    if (!RadioPlaylistParser.isHttpUrl(trimmedUrl)) {
                        showInvalidUrl = true
                        return@TextButton
                    }
                    val stationName = name.trim().ifBlank { trimmedUrl.substringAfter("://").substringBefore('/') }
                    onAdd(stationName, trimmedUrl, country.trim(), genre.trim())
                },
            ) {
                Text(stringResource(Res.string.radio_add_station))
            }
        },
    )
}

private val BookmarkFilledIcon: ImageVector by lazy {
    ImageVector.Builder(
        name = "BookmarkFilled",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
    ).apply {
        path(fill = SolidColor(Color.Black)) {
            moveTo(17f, 3f)
            horizontalLineTo(7f)
            curveTo(5.9f, 3f, 5f, 3.9f, 5f, 5f)
            verticalLineTo(21f)
            lineTo(12f, 18f)
            lineTo(19f, 21f)
            verticalLineTo(5f)
            curveTo(19f, 3.9f, 18.1f, 3f, 17f, 3f)
            close()
        }
    }.build()
}

private val BookmarkOutlineIcon: ImageVector by lazy {
    ImageVector.Builder(
        name = "BookmarkOutline",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
    ).apply {
        path(fill = SolidColor(Color.Black)) {
            moveTo(17f, 3f)
            horizontalLineTo(7f)
            curveTo(5.9f, 3f, 5f, 3.9f, 5f, 5f)
            verticalLineTo(21f)
            lineTo(12f, 18f)
            lineTo(19f, 21f)
            verticalLineTo(5f)
            curveTo(19f, 3.9f, 18.1f, 3f, 17f, 3f)
            close()
            moveTo(17f, 18f)
            lineTo(12f, 15.82f)
            lineTo(7f, 18f)
            verticalLineTo(5f)
            horizontalLineTo(17f)
            verticalLineTo(18f)
            close()
        }
    }.build()
}
