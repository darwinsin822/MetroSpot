package com.metrolist.shared.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.action_download
import com.metrolist.shared.generated.resources.downloading
import com.metrolist.shared.generated.resources.remove_download
import com.metrolist.shared.ui.icons.MetrolistIcons
import org.jetbrains.compose.resources.stringResource

enum class MediaDownloadState {
    NOT_DOWNLOADED,
    DOWNLOADING,
    DOWNLOADED,
}

private val SpotifyGreen = Color(0xFF1ED760)
private val SpotifyDarkContent = Color(0xFF121212)

@Composable
fun SpotifyDownloadButton(
    downloadState: MediaDownloadState,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    size: Dp = 48.dp,
    iconSize: Dp = 22.dp,
) {
    val isCompleted = downloadState == MediaDownloadState.DOWNLOADED
    val isDownloading = downloadState == MediaDownloadState.DOWNLOADING

    val containerColor by animateColorAsState(
        targetValue = if (isCompleted) SpotifyGreen else MaterialTheme.colorScheme.surfaceVariant,
        label = "spotify_download_bg",
    )

    val contentColor by animateColorAsState(
        targetValue = if (isCompleted) SpotifyDarkContent else MaterialTheme.colorScheme.onSurfaceVariant,
        label = "spotify_download_fg",
    )

    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = CircleShape,
        color = containerColor,
        contentColor = contentColor,
        modifier = modifier.size(size),
    ) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center,
        ) {
            when {
                isCompleted -> {
                    Icon(
                        imageVector = MetrolistIcons.Outlined.Download,
                        contentDescription = stringResource(Res.string.remove_download),
                        tint = SpotifyDarkContent,
                        modifier = Modifier.size(iconSize),
                    )
                }

                isDownloading -> {
                    CircularProgressIndicator(
                        strokeWidth = 2.5.dp,
                        color = SpotifyGreen,
                        modifier = Modifier.size(iconSize + 6.dp),
                    )
                    Icon(
                        imageVector = MetrolistIcons.Outlined.Download,
                        contentDescription = stringResource(Res.string.downloading),
                        tint = SpotifyGreen,
                        modifier = Modifier.size((iconSize - 6.dp).coerceAtLeast(12.dp)),
                    )
                }

                else -> {
                    Icon(
                        imageVector = MetrolistIcons.Outlined.Download,
                        contentDescription = stringResource(Res.string.action_download),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(iconSize),
                    )
                }
            }
        }
    }
}
