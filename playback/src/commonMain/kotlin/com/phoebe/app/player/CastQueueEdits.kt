package com.phoebe.app.player

import com.phoebe.app.domain.Track

/** A queue after an Up Next edit, with the playing song's index in it. */
data class EditedQueue(val queue: List<Track>, val currentIndex: Int)

/*
 * Up Next edits applied to a queue the app does not play itself (a Cast device's copy).
 * Indexes passed to the move/remove edits count from the first song after the current one,
 * matching what the queue UI shows. Each returns null when the edit changes nothing.
 */

fun moveUpNextIn(queue: List<Track>, currentIndex: Int, fromIndex: Int, toIndex: Int): EditedQueue? {
    val base = currentIndex + 1
    val upNextSize = queue.size - base
    if (currentIndex < -1 || fromIndex !in 0 until upNextSize) return null
    val target = toIndex.coerceIn(0, upNextSize - 1)
    if (target == fromIndex) return null
    val edited = queue.toMutableList()
    val moved = edited.removeAt(base + fromIndex)
    edited.add(base + target, moved)
    return EditedQueue(edited, currentIndex)
}

fun removeUpNextIn(queue: List<Track>, currentIndex: Int, index: Int): EditedQueue? {
    val base = currentIndex + 1
    if (currentIndex < -1 || index !in 0 until (queue.size - base)) return null
    return EditedQueue(queue.toMutableList().also { it.removeAt(base + index) }, currentIndex)
}

/** Put [track] right after the current song, dropping any other copy of it from the queue. */
fun addToUpNextIn(queue: List<Track>, currentIndex: Int, track: Track): EditedQueue? {
    val current = queue.getOrNull(currentIndex) ?: return null
    if (current.id == track.id) return null
    val deduped = queue.filterNot { it.id == track.id }
    val newCurrent = deduped.indexOfFirst { it.id == current.id }
    val edited = deduped.toMutableList().also { it.add(newCurrent + 1, track) }
    return EditedQueue(edited, newCurrent)
}

/** Append the [tracks] not already queued. */
fun appendToQueueIn(queue: List<Track>, currentIndex: Int, tracks: List<Track>): EditedQueue? {
    val existingIds = queue.mapTo(mutableSetOf()) { it.id }
    val additions = tracks.filter { existingIds.add(it.id) }
    if (additions.isEmpty()) return null
    return EditedQueue(queue + additions, currentIndex)
}

/**
 * The receiver-side change that turns a Cast receiver's queue into an edited app queue without
 * touching the items up to the playing one, so the song keeps playing: drop [removeItemIds] and
 * append [insertTracks]. Afterwards the receiver holds [windowTracks], starting at app index
 * [windowStartIndex].
 */
data class ReceiverUpNextEdit(
    val windowStartIndex: Int,
    val windowTracks: List<Track>,
    val removeItemIds: List<Int>,
    val insertTracks: List<Track>,
) {
    val changesReceiver: Boolean get() = removeItemIds.isNotEmpty() || insertTracks.isNotEmpty()
}

/**
 * Plan the receiver edit, or return null when the receiver can't be edited in place and the
 * queue must be reloaded: the receiver doesn't line up with [windowTracks], or the edit changed
 * the songs before the playing one that the receiver still holds.
 *
 * [receiverItemIds] are the receiver's queue item ids, one per entry of [windowTracks], and
 * [receiverCurrentIndex] is the playing item's position among them. Only songs the receiver
 * doesn't already hold in the same order are sent, and at most [maxTailItems] songs are kept
 * after the playing one; the rest load as a new window when the receiver gets there.
 */
fun planReceiverUpNextEdit(
    windowTracks: List<Track>,
    receiverItemIds: List<Int>,
    receiverCurrentIndex: Int,
    queue: List<Track>,
    currentIndex: Int,
    maxTailItems: Int,
): ReceiverUpNextEdit? {
    if (receiverItemIds.size != windowTracks.size) return null
    if (receiverCurrentIndex !in windowTracks.indices || currentIndex !in queue.indices) return null
    val windowStart = currentIndex - receiverCurrentIndex
    if (windowStart < 0) return null
    val head = windowTracks.subList(0, receiverCurrentIndex + 1)
    if (queue.subList(windowStart, currentIndex + 1).map { it.id } != head.map { it.id }) return null
    val oldTail = windowTracks.subList(receiverCurrentIndex + 1, windowTracks.size)
    val newTail = queue.subList(currentIndex + 1, queue.size).take(maxTailItems.coerceAtLeast(1))
    var shared = 0
    while (shared < oldTail.size && shared < newTail.size && oldTail[shared].id == newTail[shared].id) {
        shared++
    }
    return ReceiverUpNextEdit(
        windowStartIndex = windowStart,
        windowTracks = head + newTail,
        removeItemIds = receiverItemIds.subList(receiverCurrentIndex + 1 + shared, receiverItemIds.size).toList(),
        insertTracks = newTail.drop(shared),
    )
}
