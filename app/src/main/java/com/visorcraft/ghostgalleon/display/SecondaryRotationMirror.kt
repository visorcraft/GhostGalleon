package com.visorcraft.ghostgalleon.display

/**
 * Panels that have no orientation sensor stay on one landscape while the
 * top panel turns over. Lock those panels to the top panel's device-orientation
 * sensor so both flip together.
 *
 * One X Sugar always does this (`mirror_primary_rotation`). Any other device
 * does it after a secondary panel is seen stuck on the opposite landscape
 * from that sensor.
 */
object SecondaryRotationMirror {

    const val QUIRK = "mirror_primary_rotation"

    /** Only the two landscapes the top panel actually uses. 0 and 180 are noise. */
    fun target(deviceOrientation: Int?): Int? = when (deviceOrientation) {
        UpsideDownLayout.ROTATION_90, UpsideDownLayout.ROTATION_270 -> deviceOrientation
        else -> null
    }

    fun oppositeLandscape(primary: Int, secondary: Int): Boolean {
        val primaryLandscape = primary == UpsideDownLayout.ROTATION_90 ||
            primary == UpsideDownLayout.ROTATION_270
        val secondaryLandscape = secondary == UpsideDownLayout.ROTATION_90 ||
            secondary == UpsideDownLayout.ROTATION_270
        return primaryLandscape && secondaryLandscape && primary != secondary
    }

    /**
     * @param secondary id to that panel's current rotation
     * @param learned true after a previous opposite-landscape mismatch
     */
    fun displayIds(
        quirk: Boolean,
        learned: Boolean,
        primaryRotation: Int,
        secondary: List<Pair<Int, Int>>,
    ): List<Int> {
        if (target(primaryRotation) == null) return emptyList()
        if (secondary.isEmpty()) return emptyList()
        if (quirk || learned) return secondary.map { it.first }
        val stuck = secondary.any { (_, rotation) -> oppositeLandscape(primaryRotation, rotation) }
        return if (stuck) secondary.map { it.first } else emptyList()
    }
}
