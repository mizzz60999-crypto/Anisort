package com.example.ui.player

/**
 * Prevents premature "Watched" ticks during seeks, buffering frames, or short/invalid durations.
 * Pressing Next Episode must never call mark-watched directly.
 */
object WatchedGuard {
    const val MIN_VALID_DURATION_MS = 10_000L
    const val WATCHED_FRACTION = 0.85

    fun shouldAutoMarkWatched(
        positionMs: Long,
        durationMs: Long,
        isReadyOrPlaying: Boolean,
        isSeeking: Boolean
    ): Boolean {
        if (isSeeking || !isReadyOrPlaying) return false
        if (durationMs < MIN_VALID_DURATION_MS || positionMs <= 0L) return false
        val clampedPos = positionMs.coerceAtMost(durationMs)
        return (clampedPos.toDouble() / durationMs.toDouble()) >= WATCHED_FRACTION
    }

    fun shouldMarkWatchedOnEnd(durationMs: Long): Boolean {
        return durationMs >= MIN_VALID_DURATION_MS
    }
}
