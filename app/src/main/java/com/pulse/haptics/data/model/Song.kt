package com.pulse.haptics.data.model

/**
 * A track discovered under the user's chosen music folder (SAF tree).
 * [id] is a stable hash of the document URI, used as the haptic-cache key.
 */
data class Song(
    val id: String,
    val uri: String,
    val title: String,
    val artist: String,
    val durationMs: Long,
    val sizeBytes: Long,
    val lastModified: Long,
)
