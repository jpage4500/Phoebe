package com.phoebe.app.data

import com.phoebe.app.domain.PlaylistPlayStats
import com.phoebe.app.domain.PlaylistSortBy
import com.phoebe.app.domain.PlaylistSortPreferences
import com.phoebe.app.platform.PhoebeLog
import com.phoebe.app.platform.PlatformStorage
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer

/**
 * The Playlists screen's sort choice, and how often each playlist was started in Phoebe (servers
 * don't report playlist plays). Both live in small JSON files, so the SQLite schema stays put.
 */
@SingleIn(AppScope::class)
@Inject
class PlaylistPreferencesRepository(
    private val storage: PlatformStorage,
) {
    private val json = PhoebeDataJson
    private val mutableSort = MutableStateFlow(PlaylistSortPreferences())
    val sort: StateFlow<PlaylistSortPreferences> = mutableSort.asStateFlow()

    private val mutablePlayStats = MutableStateFlow<Map<String, PlaylistPlayStats>>(emptyMap())
    val playStats: StateFlow<Map<String, PlaylistPlayStats>> = mutablePlayStats.asStateFlow()

    suspend fun restore() {
        withContext(Dispatchers.Default) {
            storage.readText(SortFile)?.let { raw ->
                runCatching { json.decodeFromString(PlaylistSortPreferences.serializer(), raw) }
                    .onSuccess { mutableSort.value = it }
                    .onFailure { PhoebeLog.d(Tag) { "Could not read playlist sort: ${it.message}" } }
            }
            storage.readText(PlayStatsFile)?.let { raw ->
                runCatching { json.decodeFromString(PlayStatsSerializer, raw) }
                    .onSuccess { mutablePlayStats.value = it }
                    .onFailure { PhoebeLog.d(Tag) { "Could not read playlist plays: ${it.message}" } }
            }
        }
    }

    /** Picking a new order starts in that order's natural direction (A-Z, newest or most first). */
    suspend fun setSortBy(sortBy: PlaylistSortBy) {
        val current = mutableSort.value
        if (current.sortBy == sortBy) return
        saveSort(PlaylistSortPreferences(sortBy = sortBy, ascending = sortBy.defaultAscending))
    }

    suspend fun setAscending(ascending: Boolean) {
        saveSort(mutableSort.value.copy(ascending = ascending))
    }

    /**
     * Counts a playlist start. Starting the same playlist again within [RepeatWindowMs] (tapping
     * a few of its songs in a row, say) only moves its last-played time, so it isn't counted twice.
     */
    suspend fun recordPlay(playlistId: String, nowMs: Long) {
        var next: Map<String, PlaylistPlayStats> = emptyMap()
        mutablePlayStats.update { stats ->
            val current = stats[playlistId] ?: PlaylistPlayStats()
            val repeat = current.lastPlayedMs > 0 && nowMs - current.lastPlayedMs in 0 until RepeatWindowMs
            val updated = PlaylistPlayStats(
                playCount = if (repeat) current.playCount.coerceAtLeast(1) else current.playCount + 1,
                lastPlayedMs = nowMs,
            )
            (stats + (playlistId to updated)).also { next = it }
        }
        withContext(Dispatchers.Default) {
            storage.writeText(PlayStatsFile, json.encodeToString(PlayStatsSerializer, next))
        }
    }

    fun resetInMemoryState() {
        mutableSort.value = PlaylistSortPreferences()
        mutablePlayStats.value = emptyMap()
    }

    private suspend fun saveSort(prefs: PlaylistSortPreferences) {
        mutableSort.value = prefs
        withContext(Dispatchers.Default) {
            storage.writeText(SortFile, json.encodeToString(PlaylistSortPreferences.serializer(), prefs))
        }
    }

    companion object {
        private const val Tag = "PlaylistPreferences"
        const val SortFile = "playlist_sort_prefs.json"
        const val PlayStatsFile = "playlist_play_stats.json"
        const val RepeatWindowMs = 30L * 60L * 1000L
        private val PlayStatsSerializer = MapSerializer(String.serializer(), PlaylistPlayStats.serializer())
    }
}
