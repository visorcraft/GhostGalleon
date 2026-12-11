package com.visorcraft.ghostgalleon.display

import com.visorcraft.ghostgalleon.settings.Action
import com.visorcraft.ghostgalleon.ui.deck.GridNavigation
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CrossDisplayFocusPolicyTest {

    @Test
    fun navUpOnBottomDisplayTargetsTopDisplayWhenOtherAppIsForeground() {
        assertEquals(
            0,
            CrossDisplayFocusPolicy.targetDisplayForBoundary(
                mode = SurfaceMode.DUAL,
                currentDisplayId = 1,
                secondaryHomeDisplayId = 1,
                allDisplayIds = listOf(0, 1),
                action = Action.NAV_UP,
                repeatStreak = 0,
                otherDisplayHasResumedDeck = false,
            ),
        )
    }

    @Test
    fun navDownOnTopDisplayTargetsBottomDisplayWhenOtherAppIsForeground() {
        assertEquals(
            1,
            CrossDisplayFocusPolicy.targetDisplayForBoundary(
                mode = SurfaceMode.DUAL,
                currentDisplayId = 0,
                secondaryHomeDisplayId = 1,
                allDisplayIds = listOf(0, 1),
                action = Action.NAV_DOWN,
                repeatStreak = 0,
                otherDisplayHasResumedDeck = false,
            ),
        )
    }

    @Test
    fun heldRepeatNeverOvershootsAcrossDisplays() {
        assertNull(
            CrossDisplayFocusPolicy.targetDisplayForBoundary(
                mode = SurfaceMode.DUAL,
                currentDisplayId = 1,
                secondaryHomeDisplayId = 1,
                allDisplayIds = listOf(0, 1),
                action = Action.NAV_UP,
                repeatStreak = 1,
                otherDisplayHasResumedDeck = false,
            ),
        )
    }

    @Test
    fun staysOnCurrentDisplayWhenGhostGalleonOwnsBothDisplays() {
        assertNull(
            CrossDisplayFocusPolicy.targetDisplayForBoundary(
                mode = SurfaceMode.DUAL,
                currentDisplayId = 1,
                secondaryHomeDisplayId = 1,
                allDisplayIds = listOf(0, 1),
                action = Action.NAV_UP,
                repeatStreak = 0,
                otherDisplayHasResumedDeck = true,
            ),
        )
    }

    @Test
    fun wrongDirectionAndSingleModeReturnNull() {
        assertNull(
            CrossDisplayFocusPolicy.targetDisplayForBoundary(
                mode = SurfaceMode.DUAL,
                currentDisplayId = 1,
                secondaryHomeDisplayId = 1,
                allDisplayIds = listOf(0, 1),
                action = Action.NAV_DOWN,
                repeatStreak = 0,
                otherDisplayHasResumedDeck = false,
            ),
        )
        assertNull(
            CrossDisplayFocusPolicy.targetDisplayForBoundary(
                mode = SurfaceMode.DUAL,
                currentDisplayId = 0,
                secondaryHomeDisplayId = 1,
                allDisplayIds = listOf(0, 1),
                action = Action.NAV_UP,
                repeatStreak = 0,
                otherDisplayHasResumedDeck = false,
            ),
        )
        assertNull(
            CrossDisplayFocusPolicy.targetDisplayForBoundary(
                mode = SurfaceMode.SINGLE,
                currentDisplayId = 1,
                secondaryHomeDisplayId = 1,
                allDisplayIds = listOf(0, 1),
                action = Action.NAV_UP,
                repeatStreak = 0,
                otherDisplayHasResumedDeck = false,
            ),
        )
    }

    @Test
    fun gridNavigationTopRowMatchesEveryColumnOnTopRowOfAnyHorizontalPage() {
        val nav = GridNavigation(itemCount = 20, columns = 5, visibleRows = 2)
        // Page 0 top row (0..4): all columns are top row in both modes.
        for (slot in 0..4) {
            assertTrue("slot $slot vertical", nav.isTopRow(slot, pagedHorizontally = false))
            assertTrue("slot $slot horizontal", nav.isTopRow(slot, pagedHorizontally = true))
        }
        // Page 0 second row (5..9): not top row in either mode.
        for (slot in 5..9) {
            assertFalse("slot $slot vertical", nav.isTopRow(slot, pagedHorizontally = false))
            assertFalse("slot $slot horizontal", nav.isTopRow(slot, pagedHorizontally = true))
        }
        // Page 1 top row (10..14): top row in horizontal paged mode, not in vertical.
        for (slot in 10..14) {
            assertFalse("slot $slot vertical", nav.isTopRow(slot, pagedHorizontally = false))
            assertTrue("slot $slot horizontal", nav.isTopRow(slot, pagedHorizontally = true))
        }
    }
}
