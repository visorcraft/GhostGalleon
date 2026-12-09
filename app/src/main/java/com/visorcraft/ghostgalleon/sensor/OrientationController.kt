package com.visorcraft.ghostgalleon.sensor

import android.app.Activity
import android.content.pm.ActivityInfo
import android.util.Log
import android.view.Display
import com.visorcraft.ghostgalleon.GhostGalleonApp
import com.visorcraft.ghostgalleon.display.ActivityOrientation
import com.visorcraft.ghostgalleon.display.DeviceProfileCatalog
import com.visorcraft.ghostgalleon.display.OrientationPolicy
import com.visorcraft.ghostgalleon.display.SurfaceMode
import com.visorcraft.ghostgalleon.display.UpsideDownLayout
import com.visorcraft.ghostgalleon.display.currentDisplayId
import com.visorcraft.ghostgalleon.settings.Settings

class OrientationController(
    private val activity: Activity,
    private val settings: () -> Settings,
) {

    fun start() {
        val s = settings()
        val app = activity.application as? GhostGalleonApp
        val topo = app?.displayConfig
        val dual = topo?.mode == SurfaceMode.DUAL
        val profile = DeviceProfileCatalog.byId(s.deviceProfileId)
        val policy = OrientationPolicy.resolve(
            orientationMode = s.orientationMode,
            profileOrientation = profile.orientation,
            dual = dual,
            angleLock = s.angleLock,
            gyroEnabled = s.gyroEnabled,
        )
        // Null display id means the window is not attached yet. Leave the
        // sensor request in place; the next resume pins the secondary panel.
        val onDefault = activity.currentDisplayId()?.let { it == Display.DEFAULT_DISPLAY } ?: true
        val reversed = app?.layoutReversed == true
        val target = when (
            UpsideDownLayout.panelOrientation(policy, onDefault, reversed)
        ) {
            ActivityOrientation.LANDSCAPE -> ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
            ActivityOrientation.REVERSE_LANDSCAPE ->
                ActivityInfo.SCREEN_ORIENTATION_REVERSE_LANDSCAPE
            ActivityOrientation.SENSOR_LANDSCAPE ->
                ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        }
        if (activity.requestedOrientation != target) {
            Log.w(
                "GGOrient",
                "display=${activity.currentDisplayId()} onDefault=$onDefault reversed=$reversed -> $target",
            )
            activity.requestedOrientation = target
        }
    }

    fun stop() = Unit
}
