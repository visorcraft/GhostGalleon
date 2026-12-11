package com.visorcraft.ghostgalleon.rom

import com.visorcraft.ghostgalleon.settings.Settings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SessionEndPolicyTest {

    private val selfPkg = "com.visorcraft.ghostgalleon"

    @Test
    fun `killTargetPackage prefers live surface package then ring then app key`() {
        assertEquals(
            "org.dolphinemu.dolphinemu",
            SessionEndPolicy.killTargetPackage(
                surfacePackage = "org.dolphinemu.dolphinemu",
                openSessionKey = "rom:gc:metroid.rvz",
                ringPackage = "com.retroarch.aarch64",
                selfPackage = selfPkg,
            ),
        )
        assertEquals(
            "com.retroarch.aarch64",
            SessionEndPolicy.killTargetPackage(
                surfacePackage = null,
                openSessionKey = "rom:snes:chrono.sfc",
                ringPackage = "com.retroarch.aarch64",
                selfPackage = selfPkg,
            ),
        )
        assertEquals(
            "com.adrenotools.driverdownloader",
            SessionEndPolicy.killTargetPackage(
                surfacePackage = null,
                openSessionKey = "com.adrenotools.driverdownloader",
                ringPackage = null,
                selfPackage = selfPkg,
            ),
        )
        // ROM key without surface or ring package cannot guess an Android package.
        assertNull(
            SessionEndPolicy.killTargetPackage(
                surfacePackage = null,
                openSessionKey = "rom:snes:chrono.sfc",
                ringPackage = null,
                selfPackage = selfPkg,
            ),
        )
    }

    @Test
    fun `killTargetPackage never targets self or core system packages`() {
        assertNull(SessionEndPolicy.killTargetPackage(selfPkg, selfPkg, selfPkg, selfPkg))
        assertNull(SessionEndPolicy.killTargetPackage("android", null, null, selfPkg))
        assertNull(SessionEndPolicy.killTargetPackage("com.android.systemui", null, null, selfPkg))
        assertNull(SessionEndPolicy.killTargetPackage("  ", null, null, selfPkg))
    }

    @Test
    fun `shouldReclaimLaunchDisplay requires dual mode and launch display id`() {
        assertTrue(SessionEndPolicy.shouldReclaimLaunchDisplay(dualMode = true, launchDisplayId = 0))
        assertTrue(SessionEndPolicy.shouldReclaimLaunchDisplay(dualMode = true, launchDisplayId = 1))
        assertFalse(SessionEndPolicy.shouldReclaimLaunchDisplay(dualMode = false, launchDisplayId = 0))
        assertFalse(SessionEndPolicy.shouldReclaimLaunchDisplay(dualMode = true, launchDisplayId = null))
    }

    @Test
    fun `applyEndedSessionSettings drops ended key from ring and hides resume chip`() {
        val e1 = SessionRingEntry(
            key = "com.adrenotools.driverdownloader",
            playerId = null,
            packageName = "com.adrenotools.driverdownloader",
            policy = SessionPolicy.KEEP_COMPANION,
            launchedAtMs = 100L,
            title = "Adreno Driver Downloader",
        )
        val e2 = SessionRingEntry(
            key = "com.visorcraft.sugar1toolbox",
            playerId = null,
            packageName = "com.visorcraft.sugar1toolbox",
            policy = SessionPolicy.KEEP_COMPANION,
            launchedAtMs = 200L,
            title = "Sugar 1 Toolbox",
        )
        val initial = Settings.DEFAULT.copy(
            sessionRing = listOf(e2, e1),
            hideResumeChip = false,
            playtimeMs = mapOf(e1.key to 1000L),
        )
        val updatedPlaytime = mapOf(e1.key to 5000L)
        val next = SessionEndPolicy.applyEndedSessionSettings(
            settings = initial,
            endedKey = e1.key,
            updatedPlaytimeMs = updatedPlaytime,
        )
        assertEquals(listOf(e2), next.sessionRing)
        assertTrue(next.hideResumeChip)
        assertEquals(updatedPlaytime, next.playtimeMs)
    }

    @Test
    fun `resumableKeys only surfaces actively running surface excluding current selection`() {
        assertEquals(emptyList<String>(), SessionEndPolicy.resumableKeys(null, null))
        assertEquals(emptyList<String>(), SessionEndPolicy.resumableKeys("  ", null))
        assertEquals(
            listOf("com.visorcraft.sugar1toolbox"),
            SessionEndPolicy.resumableKeys(
                activeSurfaceKey = "com.visorcraft.sugar1toolbox",
                excludeKey = "com.android.settings",
            ),
        )
        assertEquals(
            emptyList<String>(),
            SessionEndPolicy.resumableKeys(
                activeSurfaceKey = "com.android.settings",
                excludeKey = "com.android.settings",
            ),
        )
    }

    @Test
    fun `shouldClearSurfaceOnReturn clears on matching launch display or YIELD_BOTH`() {
        assertTrue(
            SessionEndPolicy.shouldClearSurfaceOnReturn(
                returningFromElsewhere = true,
                returningDisplayId = 1,
                surfaceLaunchDisplayId = 1,
                policy = SessionPolicy.KEEP_COMPANION,
            ),
        )
        assertTrue(
            SessionEndPolicy.shouldClearSurfaceOnReturn(
                returningFromElsewhere = true,
                returningDisplayId = 0,
                surfaceLaunchDisplayId = 0,
                policy = SessionPolicy.KEEP_COMPANION,
            ),
        )
        assertFalse(
            SessionEndPolicy.shouldClearSurfaceOnReturn(
                returningFromElsewhere = true,
                returningDisplayId = 0,
                surfaceLaunchDisplayId = 1,
                policy = SessionPolicy.KEEP_COMPANION,
            ),
        )
        assertTrue(
            SessionEndPolicy.shouldClearSurfaceOnReturn(
                returningFromElsewhere = true,
                returningDisplayId = 0,
                surfaceLaunchDisplayId = 1,
                policy = SessionPolicy.YIELD_BOTH,
            ),
        )
        assertFalse(
            SessionEndPolicy.shouldClearSurfaceOnReturn(
                returningFromElsewhere = false,
                returningDisplayId = 1,
                surfaceLaunchDisplayId = 1,
                policy = SessionPolicy.KEEP_COMPANION,
            ),
        )
        assertFalse(
            SessionEndPolicy.shouldClearSurfaceOnReturn(
                returningFromElsewhere = true,
                returningDisplayId = 1,
                surfaceLaunchDisplayId = 1,
                policy = null,
            ),
        )
    }
}
