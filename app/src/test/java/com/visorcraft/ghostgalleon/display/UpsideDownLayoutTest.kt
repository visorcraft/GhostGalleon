package com.visorcraft.ghostgalleon.display

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UpsideDownLayoutTest {

    private fun dual(): ResolvedTopology = DisplayTopology.resolve(
        DisplayReadings(
            displays = listOf(
                DisplayInfo(0, 2160, 1080, 320, isDefault = true, name = "top"),
                DisplayInfo(1, 1240, 1080, 320, isDefault = false, name = "bottom"),
            ),
            manufacturer = "ONEXSUGAR",
            model = "SUGAR 1",
        ),
        DeviceProfileCatalog.ONEX_SUGAR,
    )

    @Test
    fun `upright landscape keeps the bottom panel interactive`() {
        val base = dual()
        val out = UpsideDownLayout.apply(base, reversed = false)
        assertEquals(1, out.primaryDisplayId)
        assertEquals(0, out.companionDisplayId)
        assertEquals(1, out.secondaryHomeDisplayId)
    }

    @Test
    fun `upside down swaps interactive onto the panel that is now at the bottom`() {
        val base = dual()
        val out = UpsideDownLayout.apply(base, reversed = true)
        assertEquals(0, out.primaryDisplayId)
        assertEquals(1, out.companionDisplayId)
        assertEquals(1, out.launchDisplayId)
        // SECONDARY_HOME stays on the non-default panel.
        assertEquals(base.secondaryHomeDisplayId, out.secondaryHomeDisplayId)
        assertTrue(out.reason.contains("upside-down"))
    }

    @Test
    fun `single display is not swapped`() {
        val single = DisplayTopology.resolve(
            DisplayReadings(listOf(DisplayInfo(0, 2160, 1080, 320, isDefault = true))),
            DeviceProfileCatalog.SINGLE,
        )
        assertEquals(single, UpsideDownLayout.apply(single, reversed = true))
    }

    @Test
    fun `rotation 270 and 180 are reversed, 0 and 90 are not`() {
        assertFalse(UpsideDownLayout.reversed(UpsideDownLayout.ROTATION_0))
        assertFalse(UpsideDownLayout.reversed(UpsideDownLayout.ROTATION_90))
        assertTrue(UpsideDownLayout.reversed(UpsideDownLayout.ROTATION_180))
        assertTrue(UpsideDownLayout.reversed(UpsideDownLayout.ROTATION_270))
    }

    @Test
    fun `flat device does not change the last decision`() {
        assertNull(UpsideDownLayout.reversedFromDegrees(UpsideDownLayout.ORIENTATION_UNKNOWN))
    }

    @Test
    fun `sensor 270 turns the lower panel over even if display rotation is stale`() {
        assertTrue(
            UpsideDownLayout.reversedNow(
                UpsideDownLayout.ROTATION_90,
                UpsideDownLayout.ROTATION_270,
            ),
        )
        assertFalse(
            UpsideDownLayout.reversedNow(
                UpsideDownLayout.ROTATION_270,
                UpsideDownLayout.ROTATION_90,
            ),
        )
        assertTrue(UpsideDownLayout.reversedNow(UpsideDownLayout.ROTATION_270, null))
        assertFalse(UpsideDownLayout.reversedNow(UpsideDownLayout.ROTATION_90, null))
    }

    @Test
    fun `secondary panel copies the default display direction`() {
        assertEquals(
            ActivityOrientation.SENSOR_LANDSCAPE,
            UpsideDownLayout.panelOrientation(
                ActivityOrientation.SENSOR_LANDSCAPE,
                onDefaultDisplay = true,
                reversed = true,
            ),
        )
        assertEquals(
            ActivityOrientation.LANDSCAPE,
            UpsideDownLayout.panelOrientation(
                ActivityOrientation.SENSOR_LANDSCAPE,
                onDefaultDisplay = false,
                reversed = false,
            ),
        )
        assertEquals(
            ActivityOrientation.REVERSE_LANDSCAPE,
            UpsideDownLayout.panelOrientation(
                ActivityOrientation.SENSOR_LANDSCAPE,
                onDefaultDisplay = false,
                reversed = true,
            ),
        )
        assertEquals(
            ActivityOrientation.LANDSCAPE,
            UpsideDownLayout.panelOrientation(
                ActivityOrientation.LANDSCAPE,
                onDefaultDisplay = false,
                reversed = true,
            ),
        )
    }

    @Test
    fun `degree headings bucket to reverse only for upside down`() {
        assertEquals(false, UpsideDownLayout.reversedFromDegrees(0))
        assertEquals(false, UpsideDownLayout.reversedFromDegrees(90))
        assertEquals(true, UpsideDownLayout.reversedFromDegrees(180))
        assertEquals(true, UpsideDownLayout.reversedFromDegrees(270))
        assertEquals(false, UpsideDownLayout.reversedFromDegrees(20))
        assertEquals(true, UpsideDownLayout.reversedFromDegrees(200))
    }
}
