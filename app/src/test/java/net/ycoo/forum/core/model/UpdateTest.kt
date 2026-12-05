package net.ycoo.forum.core.model

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdateTest {

    @Test
    fun `major bump is newer`() {
        assertTrue(isNewerVersion("1.0.0", "0.9.9"))
    }

    @Test
    fun `minor compares numerically not lexically`() {
        assertTrue(isNewerVersion("0.10.0", "0.9.0"))
        assertFalse(isNewerVersion("0.9.0", "0.10.0"))
    }

    @Test
    fun `v prefix and suffix are ignored`() {
        assertTrue(isNewerVersion("v0.36.0", "0.35.0"))
        assertTrue(isNewerVersion("0.36.0-beta", "0.35.9"))
    }

    @Test
    fun `same version is not newer`() {
        assertFalse(isNewerVersion("0.35.0", "0.35.0"))
        assertFalse(isNewerVersion("v0.35.0", "0.35.0"))
    }

    @Test
    fun `shorter version treated as missing zeros`() {
        assertFalse(isNewerVersion("0.35", "0.35.0"))
        assertTrue(isNewerVersion("0.36", "0.35.9"))
    }
}
