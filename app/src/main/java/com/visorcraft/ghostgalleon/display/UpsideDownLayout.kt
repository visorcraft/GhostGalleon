package com.visorcraft.ghostgalleon.display

/**
 * Dual-screen top/bottom when the device is turned upside down.
 *
 * Display 0 is the physical top panel and display 1 the bottom in the
 * normal landscape (rotation 90). Rotation 180 and 270 put that top panel
 * at the bottom. Swap interactive vs hero so each surface stays on the
 * panel that is physically up or down. Single-display is unchanged.
 * The swap is not a user pin: turning the device back restores the base
 * topology, including a manual pin.
 */
object UpsideDownLayout {

    /** [android.view.Surface] rotation values, kept as ints so tests stay Android-free. */
    const val ROTATION_0 = 0
    const val ROTATION_90 = 1
    const val ROTATION_180 = 2
    const val ROTATION_270 = 3

    /** OrientationEventListener.ORIENTATION_UNKNOWN. Flat: do not change the last decision. */
    const val ORIENTATION_UNKNOWN = -1

    fun reversed(rotation: Int): Boolean =
        rotation == ROTATION_180 || rotation == ROTATION_270

    /**
     * The device-orientation sensor is what the top panel is actually
     * following. [displayRotation] from [android.view.Display.getRotation]
     * can stay at 90 after the top panel has turned to 270, which left the
     * lower panel upside down. A sensor reading wins. Display rotation is
     * only the fallback before the first sensor event.
     */
    fun reversedNow(displayRotation: Int, deviceOrientation: Int?): Boolean {
        val sensor = deviceOrientation
        if (sensor != null && sensor in ROTATION_0..ROTATION_270) return reversed(sensor)
        return reversed(displayRotation)
    }

    /**
     * @return true/false when [orientationDegrees] is a real heading,
     * null when the device is flat and the previous decision should stick.
     */
    fun reversedFromDegrees(orientationDegrees: Int): Boolean? {
        if (orientationDegrees == ORIENTATION_UNKNOWN) return null
        val normalized = ((orientationDegrees % 360) + 360) % 360
        val quadrant = ((normalized + 45) / 90) % 4
        return quadrant == 2 || quadrant == 3
    }

    fun apply(base: ResolvedTopology, reversed: Boolean): ResolvedTopology {
        if (!reversed || base.mode != SurfaceMode.DUAL) return base
        val swapped = DisplayTopology.swap(base)
        return swapped.copy(reason = base.reason + " upside-down")
    }

    /**
     * The default display follows [ActivityOrientation.SENSOR_LANDSCAPE].
     * A second internal panel on this handheld has no orientation sensor
     * (`sensor=-2`), so SENSOR_LANDSCAPE sticks at landscape and the picture
     * stays upside down after the device is turned over. Pin that panel to
     * landscape or reverse landscape to match [reversed]. A locked landscape
     * policy is left alone.
     */
    fun panelOrientation(
        base: ActivityOrientation,
        onDefaultDisplay: Boolean,
        reversed: Boolean,
    ): ActivityOrientation {
        if (base != ActivityOrientation.SENSOR_LANDSCAPE || onDefaultDisplay) return base
        return if (reversed) ActivityOrientation.REVERSE_LANDSCAPE else ActivityOrientation.LANDSCAPE
    }
}
