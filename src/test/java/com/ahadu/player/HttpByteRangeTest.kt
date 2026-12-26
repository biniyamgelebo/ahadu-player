package com.ahadu.player

import com.ahadu.player.cast.HttpByteRange
import com.ahadu.player.cast.parseHttpByteRange
import org.junit.Assert.assertEquals
import org.junit.Test

class HttpByteRangeTest {
    @Test fun parsesClosedAndOpenEndedRanges() {
        assertEquals(HttpByteRange.Partial(10, 19), parseHttpByteRange("bytes=10-19", 100))
        assertEquals(HttpByteRange.Partial(10, 99), parseHttpByteRange("bytes=10-", 100))
        assertEquals(HttpByteRange.Partial(90, 99), parseHttpByteRange("bytes=-10", 100))
    }

    @Test fun clampsRangeEndAndSuffixToAvailableBytes() {
        assertEquals(HttpByteRange.Partial(90, 99), parseHttpByteRange("bytes=90-500", 100))
        assertEquals(HttpByteRange.Partial(0, 99), parseHttpByteRange("bytes=-500", 100))
    }

    @Test fun rejectsInvalidOrUnsatisfiableRanges() {
        listOf("bytes=100-", "bytes=10-9", "bytes=-0", "bytes=abc-def", "bytes=1-2,4-5")
            .forEach { assertEquals(it, HttpByteRange.Unsatisfiable, parseHttpByteRange(it, 100)) }
        assertEquals(HttpByteRange.Unsatisfiable, parseHttpByteRange("bytes=0-", 0))
    }

    @Test fun ignoresRangeWhenSizeIsUnknown() {
        assertEquals(HttpByteRange.Full, parseHttpByteRange("bytes=10-19", -1))
    }
}
