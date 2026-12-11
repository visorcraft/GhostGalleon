package com.visorcraft.ghostgalleon.display

import com.visorcraft.ghostgalleon.settings.Action

/**
 * Pure policy for moving Android input focus across the physical boundary
 * between the top (default) and bottom (secondary) panels on dual-screen
 * handhelds when navigation hits the top or bottom edge of a deck.
 *
 * Host-tested; contains no Android types.
 */
object CrossDisplayFocusPolicy {

    /**
     * Returns the target display ID to focus, or `null` when input should stay
     * on the current display.
     *
     * Rules:
     * - DUAL mode only.
     * - Fresh press only (`repeatStreak == 0`) so holding a direction to scroll
     *   fast to the edge never overshoots into the adjacent screen.
     * - Only when another app owns the adjacent display (`!otherDisplayHasResumedDeck`):
     *   when Ghost Galleon already owns both displays, the companion panel is a
     *   non-selectable mirror and global input already drives the deck.
     * - Pressing `NAV_UP` from the bottom/secondary panel targets the top panel;
     *   pressing `NAV_DOWN` from the top panel targets the bottom/secondary panel.
     */
    fun targetDisplayForBoundary(
        mode: SurfaceMode,
        currentDisplayId: Int?,
        secondaryHomeDisplayId: Int?,
        allDisplayIds: List<Int>,
        action: Action,
        repeatStreak: Int,
        otherDisplayHasResumedDeck: Boolean,
    ): Int? {
        if (mode != SurfaceMode.DUAL) return null
        if (repeatStreak != 0) return null
        if (otherDisplayHasResumedDeck) return null
        val bottomId = secondaryHomeDisplayId ?: return null
        val topId = allDisplayIds.firstOrNull { it != bottomId } ?: return null
        val current = currentDisplayId ?: return null
        return when {
            current == bottomId && action == Action.NAV_UP -> topId
            current == topId && action == Action.NAV_DOWN -> bottomId
            else -> null
        }
    }
}
