package com.visorcraft.ghostgalleon.settings

import com.visorcraft.ghostgalleon.display.DeviceProfileCatalog

/**
 * First-run starter pins and device-profile polish for a brand-new install.
 *
 * Seeds up to one full 5-column starter row on the Home grid when no prior
 * settings file exists on disk, user storage is unlocked, neither starter pins
 * nor layout have been seeded, and no user-configured slots, folders, or ROM
 * trees exist. Each slot picks the first installed package from its
 * priority-ordered group, so device-specific apps (Sugar 1 Toolbox) and
 * optional apps (Play Store, Magisk) are silently skipped when absent.
 *
 * On OneXPlayer Sugar 1 hardware ([DeviceProfileCatalog.ONEX_SUGAR]), also
 * persists [Settings.deviceProfileId] = `"onex-sugar"` and enables the
 * compact battery/clock status pill so the dual-screen handheld experience is
 * ready out of the box.
 *
 * Pure; host-tested.
 */
object StarterPins {

    /**
     * Ordered starter slots. Each inner list is a priority-ordered fallback
     * group for a single tile (for example, pick one installed browser).
     */
    val DEFAULT_SLOT_GROUPS: List<List<String>> = listOf(
        listOf("com.visorcraft.sugar1toolbox"),
        listOf("com.android.vending"),
        listOf("com.android.settings"),
        listOf(
            "com.brave.browser",
            "com.android.chrome",
            "org.mozilla.firefox",
            "org.cromite.cromite",
            "com.kiwibrowser.browser",
            "com.duckduckgo.mobile.android",
            "org.lineageos.jelly",
            "com.android.browser",
        ),
        listOf("com.topjohnwu.magisk"),
    )

    /**
     * True only on a genuine first run: unlocked storage, no prior settings
     * file on disk, neither starter pins nor layout have been seeded, and the
     * user has no existing grid/dock pins, folders, or ROM trees.
     */
    fun shouldSeed(
        s: Settings,
        hadSavedSettings: Boolean,
        userUnlocked: Boolean = true,
    ): Boolean {
        if (!userUnlocked || hadSavedSettings) return false
        if (s.starterPinsSeeded || s.layoutSeeded) return false
        if (s.gridSlots.any { it != null }) return false
        if (s.dockSlots.any { it != null }) return false
        if (s.folders.isNotEmpty() || s.romTreeUris.isNotEmpty()) return false
        return true
    }

    /** Resolve installed starter packages in slot order, deduplicated. */
    fun resolvePackages(
        installedPackages: Set<String>,
        slotGroups: List<List<String>> = DEFAULT_SLOT_GROUPS,
    ): List<String> {
        val picked = mutableListOf<String>()
        val seen = HashSet<String>()
        for (group in slotGroups) {
            val match = group.firstOrNull { it in installedPackages && it !in seen }
            if (match != null) {
                picked.add(match)
                seen.add(match)
            }
        }
        return picked
    }

    /**
     * Fill leading grid slots with installed starter apps, persist the One X
     * Sugar profile + status pill when running on Sugar hardware, and stamp
     * [Settings.starterPinsSeeded] so later removals or edits stay respected.
     */
    fun apply(
        s: Settings,
        installedPackages: Set<String>,
        slotGroups: List<List<String>> = DEFAULT_SLOT_GROUPS,
        matchedProfileId: String? = null,
    ): Settings {
        val packages = resolvePackages(installedPackages, slotGroups)
        var slots = if (s.gridSlots.size >= GridSlots.DEFAULT_COUNT) {
            s.gridSlots
        } else {
            GridSlots.blank()
        }
        packages.forEachIndexed { idx, pkg ->
            slots = GridSlots.fill(slots, idx, pkg)
        }
        val isSugar = matchedProfileId == DeviceProfileCatalog.ONEX_SUGAR.id
        return s.copy(
            gridSlots = slots,
            deviceProfileId = if (isSugar) DeviceProfileCatalog.ONEX_SUGAR.id else s.deviceProfileId,
            browseChrome = if (isSugar) s.browseChrome.copy(deckStatusPill = true) else s.browseChrome,
            starterPinsSeeded = true,
        )
    }
}
