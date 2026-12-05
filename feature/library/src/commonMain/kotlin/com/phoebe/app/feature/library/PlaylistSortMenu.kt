package com.phoebe.app.feature.library

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.phoebe.app.domain.PlaylistSortBy
import com.phoebe.app.ui.LocalPlaylistActions
import com.phoebe.app.ui.PhoebeIcon
import com.phoebe.app.ui.PhoebeIconView
import com.phoebe.app.ui.PhoebeUi
import com.phoebe.app.ui.phoebeClickable

/** Sort and order entries for the Playlists screen, for an overflow menu that already exists. */
@Composable
fun PlaylistSortMenuItems(onDismiss: () -> Unit) {
    val playlistActions = LocalPlaylistActions.current
    val sort = playlistActions.sort
    PlaylistSortBy.entries.forEach { key ->
        DropdownMenuItem(
            text = {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (key == sort.sortBy) {
                        PhoebeIconView(PhoebeIcon.Check, tint = PhoebeUi.accentLight, modifier = Modifier.size(14.dp))
                    } else {
                        Spacer(Modifier.size(14.dp))
                    }
                    Text("Sort: ${key.label}")
                }
            },
            onClick = {
                playlistActions.onSortBy(key)
                onDismiss()
            },
        )
    }
    OrderMenuItem(
        label = "Ascending",
        selected = sort.ascending,
        onClick = {
            playlistActions.onSortAscending(true)
            onDismiss()
        },
    )
    OrderMenuItem(
        label = "Descending",
        selected = !sort.ascending,
        onClick = {
            playlistActions.onSortAscending(false)
            onDismiss()
        },
    )
}

/** A "..." button that opens [PlaylistSortMenuItems], for the desktop Playlists header. */
@Composable
fun PlaylistSortMenuButton(modifier: Modifier = Modifier) {
    var expanded by remember { mutableStateOf(false) }
    Box(modifier) {
        Box(
            Modifier
                .size(36.dp)
                .clip(RoundedCornerShape(8.dp))
                .phoebeClickable { expanded = true }
                .semantics { contentDescription = "Sort playlists" },
            contentAlignment = Alignment.Center,
        ) {
            PhoebeIconView(PhoebeIcon.More, tint = PhoebeUi.mutedText, modifier = Modifier.size(18.dp))
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            PlaylistSortMenuItems(onDismiss = { expanded = false })
        }
    }
}
