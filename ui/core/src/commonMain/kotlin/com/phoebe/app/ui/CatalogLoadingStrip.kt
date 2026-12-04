package com.phoebe.app.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp

@Composable
fun CatalogLoadingStrip(modifier: Modifier = Modifier) {
    val hasContent = LocalCatalogHasContent.current
    val syncState = LocalCatalogSyncState.current
    val message = syncState.message ?: if (hasContent) "Syncing..." else "Loading your library..."
    val detail = syncState.detail
    val progress = syncState.progress
    val animatedProgress by animateFloatAsState(
        targetValue = progress?.coerceIn(0f, 1f) ?: 0f,
        animationSpec = tween(durationMillis = 400, easing = FastOutSlowInEasing),
        label = "catalog-sync-progress",
    )
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (progress != null) {
            LinearProgressIndicator(
                progress = { animatedProgress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(3.dp)
                    .clip(RoundedCornerShape(999.dp)),
                color = PhoebeUi.accentLight,
                trackColor = PhoebeUi.progressTrack,
            )
        } else {
            LinearProgressIndicator(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(3.dp)
                    .clip(RoundedCornerShape(999.dp)),
                color = PhoebeUi.accentLight,
                trackColor = PhoebeUi.progressTrack,
            )
        }
        MessageAndDetailLine {
            AnimatedContent(
                targetState = syncState.phase to message,
                transitionSpec = {
                    fadeIn(tween(180)) togetherWith fadeOut(tween(120))
                },
                label = "catalog-sync-message",
            ) { (_, animatedMessage) ->
                Text(
                    animatedMessage,
                    color = PhoebeUi.mutedText,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 0.06.em,
                )
            }
            AnimatedVisibility(
                visible = !detail.isNullOrBlank(),
                enter = fadeIn(tween(180)),
                exit = fadeOut(tween(120)),
            ) {
                Text(
                    detail.orEmpty(),
                    color = PhoebeUi.mutedText.copy(alpha = 0.85f),
                    fontSize = 10.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/**
 * The message and the detail (e.g. "168 / 830 albums"): on one line, the detail at the right
 * end, when both fit; otherwise the detail goes on its own line under the message.
 */
@Composable
private fun MessageAndDetailLine(content: @Composable () -> Unit) {
    Layout(content = content, modifier = Modifier.fillMaxWidth()) { measurables, constraints ->
        val width = constraints.maxWidth
        val loose = constraints.copy(minWidth = 0, minHeight = 0)
        // AnimatedVisibility emits nothing once the detail is fully hidden.
        val message = measurables[0].measure(loose)
        val detail = measurables.getOrNull(1)?.measure(loose)
        if (detail == null || detail.width == 0 || detail.height == 0) {
            layout(width, message.height) { message.placeRelative(0, 0) }
        } else if (message.width + DetailGap.roundToPx() + detail.width <= width) {
            val height = maxOf(message.height, detail.height)
            layout(width, height) {
                message.placeRelative(0, (height - message.height) / 2)
                detail.placeRelative(width - detail.width, (height - detail.height) / 2)
            }
        } else {
            val lineGap = DetailLineGap.roundToPx()
            layout(width, message.height + lineGap + detail.height) {
                message.placeRelative(0, 0)
                detail.placeRelative(0, message.height + lineGap)
            }
        }
    }
}

private val DetailGap = 12.dp
private val DetailLineGap = 8.dp
