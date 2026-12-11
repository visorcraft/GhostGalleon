package com.visorcraft.ghostgalleon.settings

/**
 * First-run starter pins for the curated Home grid.
 *
 * Seeds up to one full 5-column starter row on a brand-new install (no prior
 * settings file on disk, unlocked user storage, not yet seeded, and no
 * user-configured slots, folders, or ROM trees). Each slot picks the first
 * installed package from its priority-ordered group, so device-specific apps
 * (Sugar 1 Toolbox) and optional apps (Play Store, Magisk) are silently
 * skipped when absent.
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
     * Fill leading grid slots with installed starter apps and stamp
     * [Settings.starterPinsSeeded] so later removals or edits stay respected.
     */
    fun apply(
        s: Settings,
        installedPackages: Set<String>,
        slotGroups: List<List<String>> = DEFAULT_SLOT_GROUPS,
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
        return s.copy(
            gridSlots = slots,
            starterPinsSeeded = true,
        )
    }
}
