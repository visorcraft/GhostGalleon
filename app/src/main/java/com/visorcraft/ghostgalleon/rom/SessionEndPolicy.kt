package com.visorcraft.ghostgalleon.rom

import com.visorcraft.ghostgalleon.settings.Settings
import com.visorcraft.ghostgalleon.settings.SlotKey

/**
 * Pure policy for explicit "End session" teardown. Host-tested; no Android APIs.
 *
 * Ending a session must clear the active session card, remove the ended title
 * from the session ring, suppress the immediate Resume chip for that session,
 * reclaim the launch display in dual-screen mode so the ended app leaves the
 * foreground, and resolve the safe package name for best-effort background
 * process teardown.
 */
object SessionEndPolicy {

    private val PROTECTED_PACKAGES = setOf(
        "android",
        "com.android.systemui",
    )

    /**
     * Resolve the Android package to stop after ending a session, or null when
     * no safe non-system target exists.
     */
    fun killTargetPackage(
        surfacePackage: String?,
        openSessionKey: String?,
        ringPackage: String?,
        selfPackage: String,
    ): String? {
        val candidate = surfacePackage?.trim()?.takeIf { it.isNotEmpty() }
            ?: ringPackage?.trim()?.takeIf { it.isNotEmpty() }
            ?: openSessionKey?.trim()?.takeIf { it.isNotEmpty() && !SlotKey.isRom(it) }
            ?: return null
        if (candidate == selfPackage || candidate in PROTECTED_PACKAGES) return null
        return candidate
    }

    /** True when dual-screen teardown should bring Ghost Galleon back onto [launchDisplayId]. */
    fun shouldReclaimLaunchDisplay(
        dualMode: Boolean,
        launchDisplayId: Int?,
    ): Boolean = dualMode && launchDisplayId != null

    /**
     * Settings mutation for an explicit user "End session":
     * - commits updated playtime
     * - removes [endedKey] from [Settings.sessionRing]
     * - hides the companion Resume chip until the next real launch so the
     *   dismissed title does not immediately reappear as "Resume <title>"
     */
    fun applyEndedSessionSettings(
        settings: Settings,
        endedKey: String?,
        updatedPlaytimeMs: Map<String, Long>,
    ): Settings {
        val nextRing = if (endedKey != null) {
            SessionRing.remove(settings.sessionRing, endedKey)
        } else {
            settings.sessionRing
        }
        return settings.copy(
            playtimeMs = updatedPlaytimeMs,
            sessionRing = nextRing,
            hideResumeChip = true,
        )
    }

    /**
     * Surface only an app/game that is genuinely active on the launch display
     * right now (never offering "Resume <app>" for stopped, exited, or
     * historical apps).
     */
    fun resumableKeys(
        activeSurfaceKey: String?,
        excludeKey: String?,
    ): List<String> {
        val k = activeSurfaceKey?.trim()?.takeIf { it.isNotEmpty() } ?: return emptyList()
        return if (k == excludeKey) emptyList() else listOf(k)
    }

    /**
     * Clear [SessionSurface] when a deck activity returns from another app on
     * the display that hosted the active session (or on any display for
     * [SessionPolicy.YIELD_BOTH]), so Play HUD and live Resume chips tear down
     * immediately after backing out of an app on either Display #0 or Display #1.
     */
    fun shouldClearSurfaceOnReturn(
        returningFromElsewhere: Boolean,
        returningDisplayId: Int?,
        surfaceLaunchDisplayId: Int?,
        policy: SessionPolicy?,
    ): Boolean {
        if (!returningFromElsewhere || policy == null) return false
        if (policy == SessionPolicy.YIELD_BOTH) return true
        return returningDisplayId == null ||
            surfaceLaunchDisplayId == null ||
            returningDisplayId == surfaceLaunchDisplayId
    }
}
