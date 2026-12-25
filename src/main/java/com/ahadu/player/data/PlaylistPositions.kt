package com.ahadu.player.data

/** Maps a row on screen (hidden items left out) to its index in the stored playlist, or -1. */
fun fullPlaylistIndex(ids: List<String>, hidden: Set<String>, visibleIndex: Int): Int =
    ids.indices.filterNot { ids[it] in hidden }.getOrElse(visibleIndex) { -1 }
