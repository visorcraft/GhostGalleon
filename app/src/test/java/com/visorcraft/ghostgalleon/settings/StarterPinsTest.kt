package com.visorcraft.ghostgalleon.settings

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class StarterPinsTest {

    @Test
    fun `fresh Sugar 1 LineageOS install seeds first row of grid and leaves dock blank`() {
        val installed = setOf(
            "com.visorcraft.sugar1toolbox",
            "com.android.vending",
            "com.android.settings",
            "org.lineageos.jelly",
            "com.topjohnwu.magisk",
            "com.android.calculator2",
        )
        assertTrue(StarterPins.shouldSeed(Settings.DEFAULT, hadSavedSettings = false, userUnlocked = true))

        val seeded = StarterPins.apply(Settings.DEFAULT, installed)
        assertTrue(seeded.starterPinsSeeded)
        assertEquals(GridSlots.DEFAULT_COUNT, seeded.gridSlots.size)
        assertEquals("com.visorcraft.sugar1toolbox", seeded.gridSlots[0])
        assertEquals("com.android.vending", seeded.gridSlots[1])
        assertEquals("com.android.settings", seeded.gridSlots[2])
        assertEquals("org.lineageos.jelly", seeded.gridSlots[3])
        assertEquals("com.topjohnwu.magisk", seeded.gridSlots[4])
        for (i in 5 until seeded.gridSlots.size) {
            assertNull("slot $i should remain blank", seeded.gridSlots[i])
        }
        assertTrue(seeded.dockSlots.all { it == null })
        // Once seeded, shouldSeed never fires again even if user removes all icons.
        assertFalse(
            StarterPins.shouldSeed(
                seeded.copy(gridSlots = GridSlots.blank()),
                hadSavedSettings = false,
                userUnlocked = true,
            ),
        )
    }

    @Test
    fun `browser slot picks highest-priority installed browser without duplicates`() {
        val installed = setOf(
            "com.android.settings",
            "org.lineageos.jelly",
            "com.brave.browser",
            "com.android.chrome",
        )
        assertEquals(
            listOf("com.android.settings", "com.brave.browser"),
            StarterPins.resolvePackages(installed),
        )
    }

    @Test
    fun `missing optional apps are skipped with no gaps between remaining pins`() {
        val installed = setOf(
            "com.android.vending",
            "com.android.settings",
            "com.android.chrome",
        )
        val seeded = StarterPins.apply(Settings.DEFAULT, installed)
        assertEquals("com.android.vending", seeded.gridSlots[0])
        assertEquals("com.android.settings", seeded.gridSlots[1])
        assertEquals("com.android.chrome", seeded.gridSlots[2])
        assertNull(seeded.gridSlots[3])
        assertTrue(seeded.starterPinsSeeded)
    }

    @Test
    fun `no matching apps still marks starterPinsSeeded`() {
        val seeded = StarterPins.apply(Settings.DEFAULT, emptySet())
        assertTrue(seeded.starterPinsSeeded)
        assertTrue(seeded.gridSlots.all { it == null })
    }

    @Test
    fun `existing install with saved settings file is never seeded`() {
        assertFalse(StarterPins.shouldSeed(Settings.DEFAULT, hadSavedSettings = true, userUnlocked = true))
    }

    @Test
    fun `direct boot locked storage defers seeding`() {
        assertFalse(StarterPins.shouldSeed(Settings.DEFAULT, hadSavedSettings = false, userUnlocked = false))
    }

    @Test
    fun `already seeded or user-customized settings are never seeded`() {
        assertFalse(
            StarterPins.shouldSeed(
                Settings.DEFAULT.copy(starterPinsSeeded = true),
                hadSavedSettings = false,
            ),
        )
        assertFalse(
            StarterPins.shouldSeed(
                Settings.DEFAULT.copy(layoutSeeded = true),
                hadSavedSettings = false,
            ),
        )
        assertFalse(
            StarterPins.shouldSeed(
                Settings.DEFAULT.copy(gridSlots = GridSlots.fill(GridSlots.blank(), 0, "com.example.game")),
                hadSavedSettings = false,
            ),
        )
        assertFalse(
            StarterPins.shouldSeed(
                Settings.DEFAULT.copy(dockSlots = DockSlots.compact(listOf("com.example.game"))),
                hadSavedSettings = false,
            ),
        )
        assertFalse(
            StarterPins.shouldSeed(
                Settings.DEFAULT.copy(folders = mapOf("f1" to FolderSpec("f1", "RPGs", emptyList()))),
                hadSavedSettings = false,
            ),
        )
        assertFalse(
            StarterPins.shouldSeed(
                Settings.DEFAULT.copy(romTreeUris = listOf("content://roms")),
                hadSavedSettings = false,
            ),
        )
    }

    @Test
    fun `Sugar profile sets deviceProfileId onex-sugar and enables status pill`() {
        val installed = setOf(
            "com.visorcraft.sugar1toolbox",
            "com.android.vending",
            "com.android.settings",
            "org.lineageos.jelly",
            "com.topjohnwu.magisk",
        )
        val seededSugar = StarterPins.apply(
            Settings.DEFAULT,
            installed,
            matchedProfileId = com.visorcraft.ghostgalleon.display.DeviceProfileCatalog.ONEX_SUGAR.id,
        )
        assertEquals("onex-sugar", seededSugar.deviceProfileId)
        assertTrue(seededSugar.browseChrome.deckStatusPill)
        assertFalse(seededSugar.browseChrome.resumeChip)

        // Non-Sugar hardware keeps Auto profile and default minimal chrome.
        val seededOther = StarterPins.apply(
            Settings.DEFAULT,
            installed,
            matchedProfileId = com.visorcraft.ghostgalleon.display.DeviceProfileCatalog.GENERIC_DUAL.id,
        )
        assertEquals("auto", seededOther.deviceProfileId)
        assertFalse(seededOther.browseChrome.deckStatusPill)
    }
}
