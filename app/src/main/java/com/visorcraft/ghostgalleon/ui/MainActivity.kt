package com.visorcraft.ghostgalleon.ui

import android.app.ActivityOptions
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import android.view.Display
import com.visorcraft.ghostgalleon.display.AndroidDisplayProbe
import com.visorcraft.ghostgalleon.display.SurfaceMode
import com.visorcraft.ghostgalleon.display.currentDisplayId
import com.visorcraft.ghostgalleon.display.rehomeTarget
import com.visorcraft.ghostgalleon.rom.SessionPolicy
import com.visorcraft.ghostgalleon.settings.CompanionRole

class MainActivity : BaseDeckActivity() {

    private var lastHealUptimeMs: Long = 0L
    private val mainHandler = Handler(Looper.getMainLooper())
    private val playHudHandler = Handler(Looper.getMainLooper())
    private val playHudTick = object : Runnable {
        override fun run() {
            val delay = tickPlayHudClock(hudRoot(), app, this@MainActivity)
            if (delay != null) playHudHandler.postDelayed(this, delay)
        }
    }
    private val oracle = PixelOracle(this) { isFullRenderInFlight }
    private var bootChimeScheduled: Boolean = false
    private var rehomeTargetOnDestroy: Int? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Android starts an activity on the display of the launcher that
        // started it, so a tap on the lower panel's launcher puts this one on
        // the second display. The dual layout needs it on the default display
        // and cannot recover from anywhere else, so move before doing anything.
        if (beginRehomeToDefaultDisplay()) return
        launchCompanionIfPresent()
    }

    /**
     * Start moving to the default display, returning true when this instance is
     * on its way out and must do nothing else.
     *
     * This activity is `singleInstance`, so a second `startActivity` would be
     * routed back to this very instance and the requested display ignored —
     * finishing it here and starting again immediately destroys the only
     * instance and leaves nothing behind. The relaunch therefore waits for
     * [onDestroy], by which time this instance really is gone.
     */
    private fun beginRehomeToDefaultDisplay(): Boolean {
        val target = rehomeTarget(
            currentDisplayId = currentDisplayId(),
            defaultDisplayId = Display.DEFAULT_DISPLAY,
            alreadyAttempted = intent?.getBooleanExtra(EXTRA_REHOMED, false) == true,
            defaultDisplayPresent = AndroidDisplayProbe.hasDisplay(this, Display.DEFAULT_DISPLAY),
        ) ?: return false
        rehomeTargetOnDestroy = target
        finish()
        return true
    }

    /**
     * Relaunch on the default display now that this instance is gone. The
     * relaunch carries a marker so a move that lands wrong cannot turn into a
     * loop; the second attempt leaves the activity where it is.
     */
    private fun relaunchOnDefaultDisplay(target: Int) {
        val next = Intent(this, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            .putExtra(EXTRA_REHOMED, true)
        val options = ActivityOptions.makeBasic().setLaunchDisplayId(target)
        try {
            applicationContext.startActivity(next, options.toBundle())
        } catch (e: Exception) {
            Log.w(PAINT_TAG, "could not move to the default display", e)
        }
    }

    override fun onResume() {
        // Capture before super clears the flag at end of BaseDeckActivity.onResume.
        val returningFromElsewhere = leftHomeSinceResume()
        super.onResume()
        if (isHomeRole()) {
            com.visorcraft.ghostgalleon.ui.deck.HomeWallpaper.applyWindowFallback(this)
            app.maybeSealHomeWallpaper()
        }
        app.refreshDisplayConfig(debounce = true)
        val surface = app.sessionSurface
        val pinReady = app.settings.companionRole == CompanionRole.PINNED_APP.name &&
            !app.settings.companionPinnedPackage.isNullOrBlank()
        // Mark before resumeCompanionAction so KEEP+stolen becomes RESTART.
        maybeMarkGreedyIfStolen(returningFromElsewhere)
        val action = DualPaintPolicy.resumeCompanionAction(
            dualMode = app.displayConfig.mode == SurfaceMode.DUAL,
            returningFromElsewhere = returningFromElsewhere,
            policy = surface?.policy,
            greedy = app.sessionSurface?.greedy == true,
            pinReady = pinReady,
        )
        when (action) {
            DualPaintPolicy.ResumeCompanionAction.NONE -> { }
            DualPaintPolicy.ResumeCompanionAction.HEAL_IF_MISSING ->
                healCompanionIfMissing(returningFromElsewhere)
            DualPaintPolicy.ResumeCompanionAction.RESTART ->
                restartCompanionPanel(
                    if (surface?.policy == SessionPolicy.YIELD_BOTH) "return-from-yield"
                    else "return-from-app",
                )
        }
        if (returningFromElsewhere) {
            // After the action so YIELD return still sees the policy.
            // Playtime stays on endOpenSession / noteReturnToLauncher.
            app.onLaunchDisplayReturned(
                returningFromElsewhere = true,
                returningDisplayId = currentDisplayId(),
            )
        }
        armPlayHudTick()
        oracle.start()
        applyPlayHostFocusLock()
    }

    override fun onContentRebuilt() {
        armPlayHudTick()
        oracle.start()
        applyPlayHostFocusLock()
        if (!bootChimeScheduled) {
            bootChimeScheduled = true
            hudRoot().post {
                if (!isFinishing && !isDestroyed) {
                    app.tryPlayBootChimeOnce(isMainActivity = true)
                }
            }
        }
    }

    private fun armPlayHudTick() {
        playHudHandler.removeCallbacks(playHudTick)
        if (!PlayHostPolicy.playHudTickShouldArm(app.openSession != null)) return
        playHudHandler.post(playHudTick)
    }

    private fun hudRoot(): android.view.View =
        findViewById(android.R.id.content) ?: window.decorView

    override fun onPause() {
        playHudHandler.removeCallbacks(playHudTick)
        oracle.stop()
        super.onPause()
    }

    override fun onDestroy() {
        playHudHandler.removeCallbacks(playHudTick)
        oracle.stop()
        super.onDestroy()
        val target = rehomeTargetOnDestroy ?: return
        rehomeTargetOnDestroy = null
        relaunchOnDefaultDisplay(target)
    }

    override fun onNewIntent(intent: Intent?) {
        super.onNewIntent(intent)
        val returningFromElsewhere = leftHomeSinceResume()
        // Heal only when policy says HEAL_IF_MISSING. A HOME return is
        // onNewIntent then onResume; consuming allowHeal here would reject
        // onResume's RESTART (YIELD / greedy KEEP / no-session).
        // Already-resumed HOME redelivery never re-fires onResume.
        val surface = app.sessionSurface
        val pinReady = app.settings.companionRole == CompanionRole.PINNED_APP.name &&
            !app.settings.companionPinnedPackage.isNullOrBlank()
        // Same mark as onResume so HOME (onNewIntent then onResume) does not
        // treat stolen KEEP as HEAL_IF_MISSING and consume the RESTART debounce.
        maybeMarkGreedyIfStolen(returningFromElsewhere)
        val action = DualPaintPolicy.resumeCompanionAction(
            dualMode = app.displayConfig.mode == SurfaceMode.DUAL,
            returningFromElsewhere = returningFromElsewhere,
            policy = surface?.policy,
            greedy = app.sessionSurface?.greedy == true,
            pinReady = pinReady,
        )
        if (action == DualPaintPolicy.ResumeCompanionAction.HEAL_IF_MISSING) {
            healCompanionIfMissing(returningFromElsewhere)
        }
        // Still on home (never onStop'd): swipe-up / re-HOME opens all-apps.
        if (!returningFromElsewhere) {
            requestAppDrawer(allowToggle = true)
        }
    }

    /**
     * KEEP return with companion missing / not STARTED on the secondary
     * target: process-only greedy flag. Does not write Settings.
     */
    private fun maybeMarkGreedyIfStolen(returningFromElsewhere: Boolean) {
        val surface = app.sessionSurface ?: return
        if (surface.greedy) return
        if (!DualPaintPolicy.shouldMarkGreedy(
                policy = surface.policy,
                returningFromElsewhere = returningFromElsewhere,
                companionHealthy = companionHealthyOnSecondary(),
            )
        ) return
        app.markSessionGreedy()
        Log.i("GGSession", "greedy package=${surface.packageName} player=${surface.playerId}")
    }

    private fun companionHealthyOnSecondary(): Boolean {
        val topo = app.displayConfig
        if (topo.mode != SurfaceMode.DUAL) return true
        val target = topo.secondaryHomeDisplayId
            ?: topo.allIds.firstOrNull { it != (currentDisplayId() ?: -1) }
            ?: return false
        val live = app.liveCompanions().filter { !it.isFinishing }
        val seat = app.companionSeatHolder()
        return live.any { it.isHealthyCompanion(target) } ||
            seat?.isHealthyCompanion(target) == true
    }

    private fun healCompanionIfMissing(returningFromElsewhere: Boolean) {
        // YIELD or open greedy KEEP owns both panels until HOME return.
        if (DualPaintPolicy.sessionOwnsCompanionDisplay(
                app.sessionSurface?.policy,
                app.sessionSurface?.greedy == true,
            ) && !returningFromElsewhere
        ) {
            return
        }
        if (!isHomeRole()) return
        val now = SystemClock.uptimeMillis()
        if (!DualPaintPolicy.allowHeal(now, lastHealUptimeMs)) return
        lastHealUptimeMs = now

        val topo = app.refreshDisplayConfig(debounce = true)
        if (topo.mode != SurfaceMode.DUAL) return
        val target = topo.secondaryHomeDisplayId
            ?: topo.allIds.firstOrNull { it != (currentDisplayId() ?: -1) }
            ?: return
        // KEEP game owns the launch display; do not spawn Companion on it.
        if (!returningFromElsewhere &&
            DualPaintPolicy.keepHealBlocked(
                app.sessionSurface?.policy,
                target,
                app.sessionSurface?.launchDisplayId,
            )
        ) {
            return
        }
        val live = app.liveCompanions().filter { !it.isFinishing }
        val seat = app.companionSeatHolder()
        // Only a STARTED peer on the secondary target counts as healthy.
        // Seat claim alone is not enough — a stuck READY_TO_SHOW window
        // (surface never presented) left the secondary panel pure black while
        // heal thought a companion was already live.
        val healthyOnTarget = live.any { it.isHealthyCompanion(target) } ||
            seat?.isHealthyCompanion(target) == true
        val anyPeerClaiming = live.any {
            it.currentDisplayId() == target || it.isHealthyCompanion(target)
        } || seat != null
        when (
            DualPaintPolicy.companionHealAction(
                dualMode = true,
                anyPeerClaiming = anyPeerClaiming,
                healthyOnTarget = healthyOnTarget,
            )
        ) {
            DualPaintPolicy.HealAction.NONE -> return
            DualPaintPolicy.HealAction.LAUNCH ->
                launchCompanionIfPresent(returningFromElsewhere)
            DualPaintPolicy.HealAction.RESTART -> {
                // Peer exists but never reached STARTED on target — recreate.
                // (Inline: restartCompanionPanel would re-check heal debounce we
                // just consumed.)
                Log.i(PAINT_TAG, "restartCompanion reason=heal-unhealthy")
                live.forEach { it.closeQuietly() }
                seat?.takeIf { !it.isFinishing }?.closeQuietly()
                mainHandler.postDelayed({
                    if (!isFinishing && !isDestroyed) {
                        launchCompanionIfPresent(returningFromElsewhere)
                    }
                }, 180L)
            }
        }
    }

    /**
     * Close every Companion and launch a fresh one on the secondary target.
     * Recovery for pure-black secondary panels without system Force Stop.
     * Debounced with the same heal window so storms cannot thrash paint.
     */
    fun restartCompanionPanel(reason: String) {
        if (!isHomeRole()) return
        val now = SystemClock.uptimeMillis()
        if (!DualPaintPolicy.allowHeal(now, lastHealUptimeMs)) return
        lastHealUptimeMs = now
        val topo = app.refreshDisplayConfig(debounce = true)
        if (topo.mode != SurfaceMode.DUAL) return
        val secondaryHomeId = topo.secondaryHomeDisplayId
            ?: topo.allIds.firstOrNull { it != (currentDisplayId() ?: -1) }
        if (DualPaintPolicy.keepHealBlocked(
                app.sessionSurface?.policy,
                secondaryHomeId,
                app.sessionSurface?.launchDisplayId,
            )
        ) {
            return
        }
        Log.i(PAINT_TAG, "restartCompanion reason=$reason")
        app.liveCompanions().toList().forEach { it.closeQuietly() }
        // Let finish() detach before launching a peer on the same display.
        mainHandler.postDelayed({
            if (!isFinishing && !isDestroyed) launchCompanionIfPresent()
        }, 180L)
    }

    private fun launchCompanionIfPresent(returningFromElsewhere: Boolean = false) {
        // YIELD or open greedy KEEP owns both panels; do not steal one.
        if (DualPaintPolicy.sessionOwnsCompanionDisplay(
                app.sessionSurface?.policy,
                app.sessionSurface?.greedy == true,
            )
        ) return
        val topo = app.refreshDisplayConfig()
        if (topo.mode != SurfaceMode.DUAL) return
        val secondaryHomeId = topo.secondaryHomeDisplayId
            ?: topo.allIds.firstOrNull { it != (currentDisplayId() ?: -1) }
            ?: return
        if (!AndroidDisplayProbe.hasDisplay(this, secondaryHomeId)) return
        // KEEP: never startActivity on the recorded launch display.
        if (!returningFromElsewhere &&
            DualPaintPolicy.keepHealBlocked(
                app.sessionSurface?.policy,
                secondaryHomeId,
                app.sessionSurface?.launchDisplayId,
            )
        ) {
            return
        }
        if (companionHealthyOnSecondary()) return
        // Claim the display's SECONDARY_HOME task when Ghost Galleon is HOME so
        // CompanionActivity replaces SecondaryDisplayLauncher cleanly instead of
        // stacking type=standard tasks on top of Quickstep.
        val intent = if (isHomeRole()) {
            Intent(Intent.ACTION_MAIN)
                .addCategory(Intent.CATEGORY_SECONDARY_HOME)
                .setClass(this, CompanionActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        } else {
            Intent(this, CompanionActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val options = ActivityOptions.makeBasic().setLaunchDisplayId(secondaryHomeId)
        startActivity(intent, options.toBundle())
    }

    private companion object {
        const val EXTRA_REHOMED = "com.visorcraft.ghostgalleon.REHOMED"
    }
}
