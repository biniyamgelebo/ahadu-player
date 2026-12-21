package com.zemen.player

import com.zemen.player.data.VersionCompare
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VersionCompareTest {

    @Test
    fun `detects a newer major version`() {
        assertTrue(VersionCompare.isNewer("2.0.0", "1.9.9"))
    }

    @Test
    fun `detects a newer minor version`() {
        assertTrue(VersionCompare.isNewer("1.6.0", "1.5.0"))
    }

    @Test
    fun `ignores a v prefix`() {
        assertTrue(VersionCompare.isNewer("v1.5.1", "1.5.0"))
    }

    @Test
    fun `the same version is not newer`() {
        assertFalse(VersionCompare.isNewer("1.5.0", "1.5.0"))
    }

    @Test
    fun `an older version is not newer`() {
        assertFalse(VersionCompare.isNewer("1.4.9", "1.5.0"))
    }

    @Test
    fun `compares numerically instead of lexically`() {
        assertTrue(VersionCompare.isNewer("1.10.0", "1.9.0"))
    }
}
