package com.visorcraft.ghostgalleon.display

/**
 * Where [com.visorcraft.ghostgalleon.ui.MainActivity] must relaunch itself, or
 * null when it is already where the dual layout needs it.
 *
 * Android starts an activity on whichever display the launcher that started it
 * lives on, so tapping the icon on the lower panel's launcher puts MainActivity
 * on the second display. The dual layout cannot work from there: the companion
 * goes on the first non-default display, which is then the same one, and
 * stacking both activities leaves the other panel empty.
 *
 * Null when the current display is unknown, when it is already the default,
 * when a relaunch has already been attempted — so a move that lands wrong
 * cannot become a loop — or when the default display is not present.
 */
internal fun rehomeTarget(
    currentDisplayId: Int?,
    defaultDisplayId: Int,
    alreadyAttempted: Boolean,
    defaultDisplayPresent: Boolean,
): Int? = when {
    currentDisplayId == null -> null
    currentDisplayId == defaultDisplayId -> null
    alreadyAttempted -> null
    !defaultDisplayPresent -> null
    else -> defaultDisplayId
}
