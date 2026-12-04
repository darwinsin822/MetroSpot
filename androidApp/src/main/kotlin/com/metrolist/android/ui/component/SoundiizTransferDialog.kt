/**
 * MetroSpot Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.android.ui.component

import android.content.Context
import android.widget.Toast
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import com.metrolist.shared.discord.openDiscordUrl
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.cancel
import com.metrolist.shared.generated.resources.soundiiz_external_dialog_body
import com.metrolist.shared.generated.resources.soundiiz_external_dialog_title
import com.metrolist.shared.generated.resources.soundiiz_no_browser_error
import com.metrolist.shared.generated.resources.soundiiz_open_external
import com.metrolist.shared.generated.resources.soundiiz_use_spotify_url
import com.metrolist.shared.ui.icons.MetrolistIcons
import org.jetbrains.compose.resources.stringResource

const val SOUNDIIZ_WEBAPP_URL = "https://soundiiz.com/webapp/playlists"

/**
 * Opens Soundiiz in a Chrome Custom Tab (with ACTION_VIEW browser fallback)
 * matching Deezer's external transfer flow for Spotify and other services.
 */
fun openSoundiizExternal(
    context: Context,
    noBrowserMessage: String,
    url: String = SOUNDIIZ_WEBAPP_URL,
) {
    runCatching {
        context.openDiscordUrl(url)
    }.onFailure {
        Toast.makeText(context, noBrowserMessage, Toast.LENGTH_SHORT).show()
    }
}

@Composable
fun SoundiizTransferDialog(
    isVisible: Boolean,
    onDismiss: () -> Unit,
    onOpenSpotifyMigrate: (() -> Unit)? = null,
) {
    if (!isVisible) return
    val context = LocalContext.current
    val noBrowserMessage = stringResource(Res.string.soundiiz_no_browser_error)

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = MetrolistIcons.Outlined.Sync,
                contentDescription = null,
            )
        },
        title = {
            Text(text = stringResource(Res.string.soundiiz_external_dialog_title))
        },
        text = {
            Text(
                text = stringResource(Res.string.soundiiz_external_dialog_body),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onDismiss()
                    openSoundiizExternal(context, noBrowserMessage)
                },
            ) {
                Text(stringResource(Res.string.soundiiz_open_external))
            }
        },
        dismissButton = {
            if (onOpenSpotifyMigrate != null) {
                TextButton(
                    onClick = {
                        onDismiss()
                        onOpenSpotifyMigrate()
                    },
                ) {
                    Text(stringResource(Res.string.soundiiz_use_spotify_url))
                }
            } else {
                TextButton(onClick = onDismiss) {
                    Text(stringResource(Res.string.cancel))
                }
            }
        },
    )
}
