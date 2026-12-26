package com.ahadu.player.cast

/** Result of parsing one HTTP byte-range request. */
internal sealed interface HttpByteRange {
    data object Full : HttpByteRange
    data object Unsatisfiable : HttpByteRange
    data class Partial(val start: Long, val end: Long) : HttpByteRange
}

/** Parses a single bytes range. Multiple ranges are intentionally rejected. */
internal fun parseHttpByteRange(header: String?, totalSize: Long): HttpByteRange {
    if (header.isNullOrBlank()) return HttpByteRange.Full
    // A range can't be validated when the source provider doesn't report a size.
    if (totalSize < 0L) return HttpByteRange.Full
    if (totalSize == 0L) return HttpByteRange.Unsatisfiable

    val value = header.trim()
    if (!value.startsWith("bytes=", ignoreCase = true)) return HttpByteRange.Unsatisfiable
    val spec = value.substringAfter('=', "").trim()
    if (spec.isEmpty() || ',' in spec) return HttpByteRange.Unsatisfiable
    val dash = spec.indexOf('-')
    if (dash < 0 || spec.indexOf('-', dash + 1) >= 0) return HttpByteRange.Unsatisfiable

    val first = spec.substring(0, dash).trim()
    val last = spec.substring(dash + 1).trim()
    if (first.isEmpty() && last.isEmpty()) return HttpByteRange.Unsatisfiable

    if (first.isEmpty()) {
        val suffixLength = last.toLongOrNull()?.takeIf { it > 0L }
            ?: return HttpByteRange.Unsatisfiable
        val start = (totalSize - suffixLength).coerceAtLeast(0L)
        return HttpByteRange.Partial(start, totalSize - 1L)
    }

    val start = first.toLongOrNull()?.takeIf { it >= 0L }
        ?: return HttpByteRange.Unsatisfiable
    if (start >= totalSize) return HttpByteRange.Unsatisfiable
    val end = if (last.isEmpty()) {
        totalSize - 1L
    } else {
        last.toLongOrNull()?.takeIf { it >= 0L }
            ?: return HttpByteRange.Unsatisfiable
    }
    if (end < start) return HttpByteRange.Unsatisfiable
    return HttpByteRange.Partial(start, end.coerceAtMost(totalSize - 1L))
}
