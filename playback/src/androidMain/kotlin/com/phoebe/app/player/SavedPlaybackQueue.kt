package com.phoebe.app.player

import android.content.Context
import com.phoebe.app.domain.Track
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File

/** The queue, current song and playhead saved so they survive the app's process being killed. */
internal data class SavedPlaybackQueue(
    val tracks: List<Track>,
    val currentIndex: Int,
    val positionMs: Long,
)

@Serializable
private data class SavedQueueFile(
    /** Queue index of [tracks]' first entry; a long queue is saved as a window around the current song. */
    val offset: Int,
    val tracks: List<Track>,
)

/**
 * Most songs kept on disk. Library radio can queue the whole library, and every save rewrites the
 * file, so keep a window around the current song instead of all of it.
 */
internal const val SavedQueueMaxTracks = 1_500
private const val SavedQueueTracksBeforeCurrent = 100

/** The part of a [queueSize]-song queue to save while [currentIndex] plays. */
internal fun savedQueueWindow(
    queueSize: Int,
    currentIndex: Int,
    maxTracks: Int = SavedQueueMaxTracks,
): IntRange {
    if (queueSize <= maxTracks) return 0 until queueSize
    val start = (currentIndex - SavedQueueTracksBeforeCurrent)
        .coerceAtMost(queueSize - maxTracks)
        .coerceAtLeast(0)
    return start until start + maxTracks
}

/**
 * Where to resume within a saved window: the saved index when it still holds the saved song,
 * else that song wherever it is in the window. The queue and the playhead are written at
 * different times, so after a kill they can disagree; with the song gone, start the window's
 * nearest song from the top.
 */
internal fun resolveSavedPosition(
    trackIds: List<String>,
    offset: Int,
    savedIndex: Int,
    savedTrackId: String?,
    savedPositionMs: Long,
): Pair<Int, Long> {
    val relative = savedIndex - offset
    if (relative in trackIds.indices && (savedTrackId == null || trackIds[relative] == savedTrackId)) {
        return relative to savedPositionMs.coerceAtLeast(0L)
    }
    val found = savedTrackId?.let(trackIds::indexOf)?.takeIf { it >= 0 }
    if (found != null) return found to savedPositionMs.coerceAtLeast(0L)
    return relative.coerceIn(trackIds.indices) to 0L
}

/**
 * The queue goes in a file, rewritten only when the queue changes. The current song and playhead
 * change every few seconds, so they go in preferences, which are cheap to update.
 */
internal class SavedPlaybackQueueStore(context: Context) {
    private val file = File(context.filesDir, "playback_queue.json")
    private val prefs = context.getSharedPreferences("phoebe_playback_queue", Context.MODE_PRIVATE)

    fun load(): SavedPlaybackQueue? {
        if (!file.exists()) return null
        val saved = runCatching { json.decodeFromString(SavedQueueFile.serializer(), file.readText()) }
            .getOrNull()
            ?.takeIf { it.tracks.isNotEmpty() }
            ?: return null
        val (index, positionMs) = resolveSavedPosition(
            trackIds = saved.tracks.map { it.id },
            offset = saved.offset,
            savedIndex = prefs.getInt(KeyIndex, saved.offset),
            savedTrackId = prefs.getString(KeyTrackId, null),
            savedPositionMs = prefs.getLong(KeyPositionMs, 0L),
        )
        return SavedPlaybackQueue(saved.tracks, index, positionMs)
    }

    fun saveQueue(tracks: List<Track>, offset: Int) {
        val text = json.encodeToString(SavedQueueFile.serializer(), SavedQueueFile(offset, tracks))
        val temp = File(file.parentFile, "${file.name}.tmp")
        temp.writeText(text)
        if (!temp.renameTo(file)) {
            file.writeText(text)
            temp.delete()
        }
    }

    fun savePosition(index: Int, trackId: String, positionMs: Long) {
        prefs.edit()
            .putInt(KeyIndex, index)
            .putString(KeyTrackId, trackId)
            .putLong(KeyPositionMs, positionMs)
            .apply()
    }

    fun clear() {
        file.delete()
        prefs.edit().clear().apply()
    }

    private companion object {
        const val KeyIndex = "index"
        const val KeyTrackId = "track_id"
        const val KeyPositionMs = "position_ms"
        val json = Json {
            ignoreUnknownKeys = true
            explicitNulls = false
        }
    }
}
