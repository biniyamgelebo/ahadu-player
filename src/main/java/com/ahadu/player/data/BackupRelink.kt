package com.ahadu.player.data

/** Points device files from a backup at the matching files on this phone, by name and length. */
fun relinkBackup(payload: BackupPayload, library: List<MediaTrack>): BackupPayload {
    val byId = library.associateBy { it.id }
    val byName = library.groupBy { it.restoreDisplayName }

    fun match(old: MediaTrack): MediaTrack {
        val name = old.restoreDisplayName
        if (!old.uri.startsWith("content://media/") || name == null) return old
        if (byId[old.id]?.restoreDisplayName == name) return old
        val found = byName[name].orEmpty().filter { new ->
            val a = old.durationMs
            val b = new.durationMs
            a == null || b == null || kotlin.math.abs(a - b) < 2_000
        }
        return found.firstOrNull { it.folder == old.folder } ?: found.singleOrNull() ?: old
    }

    val known = payload.playlists.values.flatten() + payload.favoriteTracks + payload.history
    val moved = known.associate { it.id to match(it).id }
    return payload.copy(
        playlists = payload.playlists.mapValues { (_, tracks) -> tracks.map(::match) },
        favoriteIds = payload.favoriteIds.map { moved[it] ?: it }.toSet(),
        favoriteTracks = payload.favoriteTracks.map(::match),
        history = payload.history.map(::match),
        positions = payload.positions.mapKeys { (id, _) -> moved[id] ?: id },
    )
}
