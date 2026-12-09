package com.visorcraft.ghostgalleon.display

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SecondaryRotationMirrorTest {

    @Test
    fun `sugar quirk mirrors even when the panels already match`() {
        val ids = SecondaryRotationMirror.displayIds(
            quirk = true,
            learned = false,
            primaryRotation = UpsideDownLayout.ROTATION_90,
            secondary = listOf(1 to UpsideDownLayout.ROTATION_90),
        )
        assertEquals(listOf(1), ids)
    }

    @Test
    fun `a stuck opposite landscape teaches the device to mirror`() {
        assertTrue(
            SecondaryRotationMirror.oppositeLandscape(
                UpsideDownLayout.ROTATION_270,
                UpsideDownLayout.ROTATION_90,
            ),
        )
        assertFalse(
            SecondaryRotationMirror.oppositeLandscape(
                UpsideDownLayout.ROTATION_90,
                UpsideDownLayout.ROTATION_90,
            ),
        )
        val first = SecondaryRotationMirror.displayIds(
            quirk = false,
            learned = false,
            primaryRotation = UpsideDownLayout.ROTATION_270,
            secondary = listOf(1 to UpsideDownLayout.ROTATION_90),
        )
        assertEquals(listOf(1), first)
        val later = SecondaryRotationMirror.displayIds(
            quirk = false,
            learned = true,
            primaryRotation = UpsideDownLayout.ROTATION_90,
            secondary = listOf(1 to UpsideDownLayout.ROTATION_90),
        )
        assertEquals(listOf(1), later)
    }

    @Test
    fun `matching generic dual is left alone`() {
        val ids = SecondaryRotationMirror.displayIds(
            quirk = false,
            learned = false,
            primaryRotation = UpsideDownLayout.ROTATION_90,
            secondary = listOf(1 to UpsideDownLayout.ROTATION_90),
        )
        assertEquals(emptyList<Int>(), ids)
    }

    @Test
    fun `no sensor reading is not a target`() {
        assertNull(SecondaryRotationMirror.target(null))
        assertNull(SecondaryRotationMirror.target(UpsideDownLayout.ROTATION_180))
        assertEquals(UpsideDownLayout.ROTATION_270, SecondaryRotationMirror.target(UpsideDownLayout.ROTATION_270))
        assertEquals(
            emptyList<Int>(),
            SecondaryRotationMirror.displayIds(
                quirk = true,
                learned = false,
                primaryRotation = 9,
                secondary = listOf(1 to UpsideDownLayout.ROTATION_90),
            ),
        )
    }
}
