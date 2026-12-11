package com.visorcraft.ghostgalleon.ui

import android.app.role.RoleManager
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import com.visorcraft.ghostgalleon.BuildConfig
import com.visorcraft.ghostgalleon.R
import android.text.InputType
import android.view.HapticFeedbackConstants
import android.view.InputDevice
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.view.inputmethod.InputMethodManager
import android.widget.FrameLayout
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import android.widget.LinearLayout
import com.visorcraft.ghostgalleon.GhostGalleonApp
import com.visorcraft.ghostgalleon.audio.SoundCue
import com.visorcraft.ghostgalleon.display.CompanionHeroStyle
import com.visorcraft.ghostgalleon.display.CrossDisplayFocusBridge
import com.visorcraft.ghostgalleon.display.CrossDisplayFocusPolicy
import com.visorcraft.ghostgalleon.display.LayoutMetricsResolver
import com.visorcraft.ghostgalleon.display.currentDisplayId
import com.visorcraft.ghostgalleon.display.SurfaceMode
import com.visorcraft.ghostgalleon.input.InputOwner
import com.visorcraft.ghostgalleon.input.InputOwnerPolicy
import com.visorcraft.ghostgalleon.input.KeyMap
import com.visorcraft.ghostgalleon.input.NavRepeater
import com.visorcraft.ghostgalleon.library.AppLibrary
import com.visorcraft.ghostgalleon.library.PackageManagerAppsSource
import com.visorcraft.ghostgalleon.library.SetupNeeds
import com.visorcraft.ghostgalleon.sensor.OrientationController
import com.visorcraft.ghostgalleon.settings.Action
import com.visorcraft.ghostgalleon.settings.Settings
import com.visorcraft.ghostgalleon.settings.SlotKey
import com.visorcraft.ghostgalleon.state.DeckState
import com.visorcraft.ghostgalleon.state.UIMode
import com.visorcraft.ghostgalleon.rom.HandoffPrep
import com.visorcraft.ghostgalleon.rom.LaunchReason
import com.visorcraft.ghostgalleon.rom.RaStatus
import com.visorcraft.ghostgalleon.rom.SessionHandoff
import com.visorcraft.ghostgalleon.rom.SessionRing
import com.visorcraft.ghostgalleon.rom.SwitchToResult
import com.visorcraft.ghostgalleon.rom.isInstalled
import com.visorcraft.ghostgalleon.ui.deck.AppIconLoader
import com.visorcraft.ghostgalleon.ui.deck.AppPicker
import com.visorcraft.ghostgalleon.ui.deck.DeckOverlays
import com.visorcraft.ghostgalleon.ui.deck.CompanionPanel
import com.visorcraft.ghostgalleon.ui.deck.Deck
import com.visorcraft.ghostgalleon.ui.deck.GameDeck
import com.visorcraft.ghostgalleon.ui.deck.GridDeck
import com.visorcraft.ghostgalleon.ui.deck.OverlayAudioLogic
import com.visorcraft.ghostgalleon.ui.deck.QuickPanel
import com.visorcraft.ghostgalleon.ui.deck.SessionSwitcherView
import com.visorcraft.ghostgalleon.ui.deck.launchOnOtherDisplay
import com.visorcraft.ghostgalleon.ui.deck.launchSlotKey
import com.visorcraft.ghostgalleon.ui.settings.SettingsActivity
import com.visorcraft.ghostgalleon.ui.settings.SetupCard

abstract class BaseDeckActivity : AppCompatActivity() {

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(applyThemeFontScale(newBase))
    }

    companion object {
        /** Logcat tag for full-paint diagnostics (`adb logcat -s GGPaint`). */
        const val PAINT_TAG = "GGPaint"
    }

    protected val app: GhostGalleonApp get() = application as GhostGalleonApp
    protected val deckState: DeckState get() = app.deckState
    protected val settings: Settings get() = app.settings

    private val stateListener = DeckState.DeckStateListener { onDeckStateChanged() }

    // Selection-only changes update the already-built views in place;
    // everything else (mode, display, settings) keeps the full rebuild.
    private fun onDeckStateChanged() {
        // Never re-enter setContentView while a full paint is in progress —
        // that left both physical panels pure black. Queue a deferred paint
        // instead of dropping the mutation (browse chips / SETTINGS must land).
        if (rendering) {
            scheduleDeferredFullRender(0L, "nested-state ${deckState.lastChange}")
            return
        }
        val change = deckState.lastChange
        if (change == DeckState.Change.SELECTION && ::currentDeck.isInitialized) {
            val role = DisplayRole.roleFor(currentDisplayId() ?: 0, deckState)
            val content = findViewById<ViewGroup>(android.R.id.content)
            val updated = when (role) {
                DisplayRole.PRIMARY -> {
                    val deckOk = currentDeck.updateSelection()
                    // Dual primary never hosts TOP_STRIP / hero — skip the
                    // companion tree walk on every D-pad tick.
                    if (app.displayConfig.mode != SurfaceMode.SINGLE) {
                        deckOk
                    } else {
                        val panelUpdated = content != null && content.childCount > 0 &&
                            CompanionPanel.updateSelection(
                                content, this, deckState, appLibrary,
                                app.romEntries, settings,
                            )
                        val stripPresent = content != null &&
                            content.findViewWithTag<View>(CompanionPanel.TAG_TOP_STRIP) != null
                        when {
                            stripPresent && !panelUpdated -> false
                            stripPresent -> deckOk && panelUpdated
                            else -> deckOk
                        }
                    }
                }
                // Full dual-screen companion is NOT the TOP_STRIP; in-place
                // hero update is enough — do not fall through to full rebuild
                // when panelUpdated is true.
                DisplayRole.COMPANION -> content != null && content.childCount > 0 &&
                    CompanionPanel.updateSelection(
                        content, this, deckState, appLibrary, app.romEntries, settings,
                    )
            }
            if (updated) return
        }
        // Browse chips: never dual full tear-down.
        // - Companion: selection chrome only
        // - Primary GameDeck: in-place carousel + chip chrome (no setContentView)
        if (change == DeckState.Change.BROWSE && ::currentDeck.isInitialized) {
            val role = DisplayRole.roleFor(currentDisplayId() ?: 0, deckState)
            when (role) {
                DisplayRole.COMPANION -> {
                    val content = findViewById<ViewGroup>(android.R.id.content)
                    if (content != null && content.childCount > 0) {
                        CompanionPanel.updateSelection(
                            content, this, deckState, appLibrary, app.romEntries, settings)
                    }
                    return
                }
                DisplayRole.PRIMARY -> {
                    if (currentDeck.applyBrowseChange()) {
                        // Keep TOP_STRIP in sync on single-display only.
                        if (app.displayConfig.mode == SurfaceMode.SINGLE) {
                            val content = findViewById<ViewGroup>(android.R.id.content)
                            if (content != null && content.childCount > 0) {
                                CompanionPanel.updateSelection(
                                    content, this, deckState, appLibrary,
                                    app.romEntries, settings,
                                )
                            }
                        }
                        return
                    }
                }
            }
        }
        // Chrome-only settings (browse flags, card size): prefer in-place.
        // Structural status-pill / resume toggles already use full SETTINGS
        // notify from Settings (allowsInPlaceChromeUpdate). SELECTION must
        // never require a resume chip to exist — content often omits it.
        if (change == DeckState.Change.CHROME && ::currentDeck.isInitialized) {
            val role = DisplayRole.roleFor(currentDisplayId() ?: 0, deckState)
            when (role) {
                DisplayRole.COMPANION -> {
                    val content = findViewById<ViewGroup>(android.R.id.content)
                    if (content != null && content.childCount > 0 &&
                        CompanionPanel.updateSelection(
                            content, this, deckState, appLibrary, app.romEntries, settings,
                        )
                    ) {
                        return
                    }
                    // Hero shape mismatch → full rebuild below.
                }
                DisplayRole.PRIMARY -> {
                    if (currentDeck.applyChromeChange()) {
                        return
                    }
                    // Structural failure (pill mismatch / etc.) → full rebuild.
                }
            }
        }
        renderFromState("state $change")
    }

    /** Re-arm KEEP HUD clock after a full rebuild (clock may have just appeared). */
    protected open fun onContentRebuilt() {}

    private val hostTimeoutHandler = Handler(Looper.getMainLooper())
    private val hostTimeoutRunnable = Runnable {
        app.releaseHost()
        applyPlayHostFocusLock()
    }
    /** True when this window is the KEEP play host (may claim pad on touch). */
    private var playHostTouchClaimEnabled = false
    /** Seat/Helper chrome hit on the current ACTION_DOWN (cleared after dispatch). */
    private var lastDownIsSeatChrome = false
    private var lastFocusLock: Boolean? = null
    private var lastInputOwner: InputOwner? = null
    private var lastPlayHostAllowed: Boolean? = null

    /**
     * Apply or clear [WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE] so the KEEP
     * game keeps the pad while the play host stays touchable. Never sets
     * FLAG_NOT_TOUCHABLE.
     */
    internal fun applyPlayHostFocusLock() {
        val surface = app.sessionSurface
        val dual = app.displayConfig.mode == SurfaceMode.DUAL
        val allowed = PlayHostPolicy.playHostAllowed(
            dualMode = dual,
            policy = surface?.policy,
            greedy = surface?.greedy == true,
            hostDisplayId = currentDisplayId(),
            launchDisplayId = surface?.launchDisplayId,
        )
        val base = InputOwnerPolicy.inputOwner(
            dualMode = dual,
            policy = surface?.policy,
            greedy = surface?.greedy == true,
            playHostAllowed = allowed,
        )
        val owner = InputOwnerPolicy.effectiveOwner(base, app.hostClaimed)
        val role = DisplayRole.roleFor(currentDisplayId() ?: 0, deckState)
        val lock = InputOwnerPolicy.shouldSetNotFocusableFlag(
            lock = InputOwnerPolicy.focusLockAllowed(owner, allowed),
            isCompanionRole = role == DisplayRole.COMPANION,
            sdkInt = Build.VERSION.SDK_INT,
        )
        val w = window ?: return
        // Surface is not part of applyIsNoop; refresh even when lock/owner/allowed
        // are unchanged so leave-SEAT/HELPER re-arms HUD claims and enter disarms.
        playHostTouchClaimEnabled = HostSurfacePolicy.playHostTouchClaimEnabled(
            allowed,
            app.hostSurface,
        )
        if (InputOwnerPolicy.applyIsNoop(
                lastFocusLock, lastInputOwner, lastPlayHostAllowed,
                lock, owner, allowed,
            )
        ) {
            return
        }
        lastFocusLock = lock
        lastInputOwner = owner
        lastPlayHostAllowed = allowed
        val params = w.attributes
        if (lock) {
            params.flags = params.flags or WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
        } else {
            params.flags = params.flags and WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE.inv()
        }
        w.attributes = params
        val content = findViewById<View>(android.R.id.content)
        if (allowed) {
            content?.setOnTouchListener { _, event ->
                if (event.actionMasked == MotionEvent.ACTION_DOWN &&
                    playHostTouchClaimEnabled &&
                    HostSurfacePolicy.shouldClaimPlayHostTouch(
                        playHostAllowed = true,
                        hostSurface = app.hostSurface,
                        downTargetIsSeatChrome = CompanionPanel.isNoClaimChromeHit(
                            w.decorView,
                            event,
                        ),
                    )
                ) {
                    app.claimHost()
                    applyPlayHostFocusLock()
                }
                false
            }
        } else {
            content?.setOnTouchListener(null)
        }
        CompanionPanel.bindOwnerHint(w.decorView, owner)
        if (owner == InputOwner.HOST) armHostTimeout() else disarmHostTimeout()
        Log.i("GGInput", "owner=$owner host=${javaClass.simpleName} lock=$lock")
    }

    private fun armHostTimeout() {
        hostTimeoutHandler.removeCallbacks(hostTimeoutRunnable)
        hostTimeoutHandler.postDelayed(
            hostTimeoutRunnable,
            settings.inputHostTimeoutMs.toLong(),
        )
    }

    private fun disarmHostTimeout() {
        hostTimeoutHandler.removeCallbacks(hostTimeoutRunnable)
    }

    private var rendering: Boolean = false
    /** True while [renderFromState] is inside setContentView. Oracle skips these ticks. */
    protected val isFullRenderInFlight: Boolean get() = rendering
    private var lastFullRenderUptimeMs: Long = 0L
    private var fullRenderCount: Int = 0
    // When allowFullRender coalesces/blocks a SETTINGS rebuild, retry after
    // the gap so browse chips (All / platform) never leave a stale carousel.
    private var pendingFullRender: Boolean = false
    private val paintHandler = Handler(Looper.getMainLooper())
    private val deferredPaintRunnable = Runnable {
        if (!pendingFullRender) return@Runnable
        pendingFullRender = false
        if (!isFinishing && !isDestroyed) {
            renderFromState("deferred")
        }
    }

    private val orientationController by lazy { OrientationController(this) { settings } }

    /** Match this panel to the default display's landscape direction. */
    internal fun applyPanelOrientation() {
        orientationController.start()
    }

    // Unified hold-to-repeat for NAV actions: Android does not auto-repeat
    // gamepad buttons, so both the key path (onPress on ACTION_DOWN,
    // onRelease on ACTION_UP) and the stick path (hysteresis edges below)
    // drive this engine, which routes repeats into handleAction.
    private val navRepeater by lazy {
        NavRepeater(NavRepeater.HandlerScheduler(Handler(Looper.getMainLooper()))) {
            handleAction(it)
        }
    }

    /**
     * Live hold-repeat streak (`0` on fresh press/tap, `1+` during held repeats)
     * for deck navigation velocity/pitch shaping.
     */
    fun currentNavRepeatStreak(action: Action? = null): Int =
        if (action != null) navRepeater.streakFor(action) else navRepeater.repeatStreak

    /**
     * Transfers Android input focus across the dual-screen boundary when a
     * fresh vertical navigation press hits the top edge of the lower panel or
     * the bottom edge of the upper panel while another app owns the adjacent
     * display.
     */
    fun tryCrossDisplayFocus(action: Action, repeatStreak: Int): Boolean {
        val topo = app.displayConfig
        val thisDisplay = currentDisplayId()
        val otherResumed = app.liveDeckActivities().any { other ->
            other !== this &&
                other.currentDisplayId() != thisDisplay &&
                other.lifecycle.currentState.isAtLeast(androidx.lifecycle.Lifecycle.State.RESUMED)
        }
        val target = CrossDisplayFocusPolicy.targetDisplayForBoundary(
            mode = topo.mode,
            currentDisplayId = thisDisplay,
            secondaryHomeDisplayId = topo.secondaryHomeDisplayId,
            allDisplayIds = topo.allIds,
            action = action,
            repeatStreak = repeatStreak,
            otherDisplayHasResumedDeck = otherResumed,
        ) ?: return false
        navRepeater.cancelAll()
        resetAxisEngagement()
        CrossDisplayFocusBridge.requestFocusOnDisplay(applicationContext, target)
        return true
    }

    // True after onStop until the next onResume. Used to distinguish
    // "still on home" HOME redelivery (open drawer) from returning from
    // another app (land on grid). Does NOT force a UI rebuild by itself.
    private var stoppedSinceResume: Boolean = false

    /** Whether this activity left the foreground since the last resume. */
    protected fun leftHomeSinceResume(): Boolean = stoppedSinceResume

    // Content epoch applied by the last renderFromState(). Resume rebuilds
    // only when settings/ROMs changed while we were backgrounded — not on
    // every SECONDARY_HOME flash from Quickstep.
    private var appliedContentEpoch: Int = -1

    // Display we last painted for. Multi-display setLaunchDisplayId often
    // leaves displayId wrong/null in onCreate; painting then produces a live
    // view tree with a pure-black hardware buffer on the real panel.
    private var paintedForDisplayId: Int? = null

    // Swipe-up / re-HOME drawer: launch any app or ROM without reloading
    // the deck. Separate from the per-slot "Add to grid/dock" pickers.
    private var appDrawer: AppPicker? = null

    // Select-button Quick Panel overlay (Wi‑Fi / Continue / theme / …).
    private var quickPanel: QuickPanel? = null

    // Open drawer on next resume (set when a discarded SECONDARY_HOME
    // duplicate asks the surviving companion to show the drawer).
    private var pendingAppDrawer: Boolean = false

    // Subclasses (CompanionActivity) can skip the initial render when they
    // are about to finish immediately as a duplicate SECONDARY_HOME.
    protected open fun shouldRenderOnCreate(): Boolean = true

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Opaque window so a dual-display HOME transition cannot peek the
        // system/Quickstep wallpaper (robot-with-box) through Ghost Galleon.
        window.setBackgroundDrawable(ColorDrawable(0xFF000000.toInt()))
        if (this is MainActivity) maybeSeedLayout()
        // Only paint in onCreate when this window already has a real display
        // id (Main on default display usually does). Companion launched with
        // setLaunchDisplayId often still reports display 0/null here — painting
        // then blacks the secondary panel. onResume / onAttachedToWindow paint.
        val displayId = currentDisplayId()
        if (shouldRenderOnCreate() && displayId != null) {
            if (DualPaintPolicy.holdFirstPaintUntilReady(app.romIndexReady)) {
                setContentView(buildColdStartHoldView())
                app.whenRomIndexReady {
                    if (!isFinishing && !isDestroyed) {
                        renderFromState("library-ready")
                    }
                }
            } else {
                renderFromState("onCreate d=$displayId")
            }
        }
    }

    private fun buildColdStartHoldView(): View {
        val dm = resources.displayMetrics
        val panelHeightDp = dm.heightPixels / dm.density
        val holdMetrics = com.visorcraft.ghostgalleon.ui.deck.CompanionChromeErgonomics
            .coldStartMetrics(panelHeightDp)
        val holdRoot = FrameLayout(this).apply {
            setBackgroundColor(0xFF000000.toInt())
            contentDescription = getString(R.string.app_name)
        }
        val haloSize = dp(holdMetrics.haloSizeDp)
        val halo = View(this).apply {
            background = android.graphics.drawable.GradientDrawable().apply {
                gradientType = android.graphics.drawable.GradientDrawable.RADIAL_GRADIENT
                colors = intArrayOf(
                    com.visorcraft.ghostgalleon.ui.deck.CompanionChromeErgonomics
                        .coldStartGlowColor(settings.accentColor),
                    Color.TRANSPARENT,
                )
                setGradientCenter(0.5f, 0.5f)
                gradientRadius = haloSize * 0.5f
            }
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        }
        holdRoot.addView(
            halo,
            FrameLayout.LayoutParams(
                haloSize,
                haloSize,
                android.view.Gravity.CENTER,
            ),
        )
        val crestSize = dp(holdMetrics.crestSizeDp)
        val animEnabled = android.animation.ValueAnimator.areAnimatorsEnabled()
        val crest = android.widget.ImageView(this).apply {
            setImageResource(R.drawable.ic_brand_ship)
            scaleType = android.widget.ImageView.ScaleType.FIT_CENTER
            alpha = if (animEnabled) {
                com.visorcraft.ghostgalleon.ui.deck.CompanionChromeErgonomics.COLD_START_ALPHA_MIN
            } else {
                com.visorcraft.ghostgalleon.ui.deck.CompanionChromeErgonomics.COLD_START_ALPHA_STATIC
            }
            val mono = android.graphics.ColorMatrix().apply { setSaturation(0f) }
            colorFilter = android.graphics.ColorMatrixColorFilter(mono)
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        }
        holdRoot.addView(
            crest,
            FrameLayout.LayoutParams(
                crestSize,
                crestSize,
                android.view.Gravity.CENTER,
            ),
        )
        val breatheDuration = com.visorcraft.ghostgalleon.ui.deck.MotionPolicy.effectiveDurationMs(
            com.visorcraft.ghostgalleon.ui.deck.CompanionChromeErgonomics.COLD_START_BREATHE_MS,
            animEnabled,
        )
        if (breatheDuration > 0L) {
            val breathe = android.animation.ValueAnimator.ofFloat(0f, 1f).apply {
                duration = breatheDuration
                repeatCount = android.animation.ValueAnimator.INFINITE
                repeatMode = android.animation.ValueAnimator.REVERSE
                interpolator = android.view.animation.AccelerateDecelerateInterpolator()
                addUpdateListener { anim ->
                    val f = anim.animatedValue as Float
                    val aMin = com.visorcraft.ghostgalleon.ui.deck.CompanionChromeErgonomics
                        .COLD_START_ALPHA_MIN
                    val aMax = com.visorcraft.ghostgalleon.ui.deck.CompanionChromeErgonomics
                        .COLD_START_ALPHA_MAX
                    val sMin = com.visorcraft.ghostgalleon.ui.deck.CompanionChromeErgonomics
                        .COLD_START_SCALE_MIN
                    val sMax = com.visorcraft.ghostgalleon.ui.deck.CompanionChromeErgonomics
                        .COLD_START_SCALE_MAX
                    crest.alpha = aMin + (aMax - aMin) * f
                    val scale = sMin + (sMax - sMin) * f
                    crest.scaleX = scale
                    crest.scaleY = scale
                    halo.alpha = 0.65f + 0.35f * f
                }
            }
            holdRoot.addOnAttachStateChangeListener(object : View.OnAttachStateChangeListener {
                override fun onViewAttachedToWindow(v: View) {
                    if (!breathe.isStarted) breathe.start()
                }

                override fun onViewDetachedFromWindow(v: View) {
                    breathe.removeAllUpdateListeners()
                    breathe.cancel()
                }
            })
        }
        return holdRoot
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        val d = currentDisplayId()
        if (shouldRenderOnCreate() &&
            !isFinishing &&
            DualPaintPolicy.needsPaintForDisplay(
                hasPainted = ::currentDeck.isInitialized,
                paintedDisplayId = paintedForDisplayId,
                currentDisplayId = d,
                appliedEpoch = appliedContentEpoch,
                contentEpoch = app.contentEpoch,
            )
        ) {
            renderFromState("attached display=$d")
        }
    }

    override fun onStop() {
        stoppedSinceResume = true
        super.onStop()
    }

    override fun onResume() {
        super.onResume()
        if (isFinishing || isDestroyed) return
        hideStatusBar(window)
        deckState.addListener(stateListener)
        // Rebuild when: never painted, library/settings epoch changed, OR we
        // are now on a different display than last paint (multi-display attach).
        val d = currentDisplayId()
        if (DualPaintPolicy.needsPaintForDisplay(
                hasPainted = ::currentDeck.isInitialized,
                paintedDisplayId = paintedForDisplayId,
                currentDisplayId = d,
                appliedEpoch = appliedContentEpoch,
                contentEpoch = app.contentEpoch,
            )
        ) {
            closeAppDrawer()
            closeQuickPanel()
            renderFromState("resume d=$d epoch=${app.contentEpoch}")
        }
        stoppedSinceResume = false
        applyPanelOrientation()
        // Quiet rescan / RA network intentionally NOT on resume: both caused
        // contentEpoch / selection notify storms that left physical panels
        // pure black (view tree alive, buffer never presented).
        if (pendingAppDrawer) {
            pendingAppDrawer = false
            openAppDrawer()
        }
    }

    override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
        if (ev.actionMasked == MotionEvent.ACTION_DOWN) {
            lastDownIsSeatChrome = if (playHostTouchClaimEnabled) {
                CompanionPanel.isNoClaimChromeHit(window?.decorView, ev)
            } else {
                false
            }
        }
        val handled = super.dispatchTouchEvent(ev)
        if (ev.actionMasked == MotionEvent.ACTION_DOWN) {
            lastDownIsSeatChrome = false
        }
        return handled
    }

    override fun onUserInteraction() {
        super.onUserInteraction()
        // Play-host touches (incl. HUD chips) claim HOST; seat/helper chrome
        // do not. Keys only reach us after claim (focus-lock drops them while GAME).
        if (!HostSurfacePolicy.shouldClaimPlayHostTouch(
                playHostAllowed = playHostTouchClaimEnabled,
                hostSurface = app.hostSurface,
                downTargetIsSeatChrome = lastDownIsSeatChrome,
            )
        ) {
            return
        }
        if (!app.hostClaimed) {
            app.claimHost()
            applyPlayHostFocusLock()
        } else {
            armHostTimeout()
        }
    }

    override fun onPause() {
        // A held direction whose key-up gets lost (focus change, activity
        // switch) must not repeat forever.
        navRepeater.cancelAll()
        resetAxisEngagement()
        orientationController.stop()
        deckState.removeListener(stateListener)
        disarmHostTimeout()
        // Debounced settings may still be in flight — flush before we
        // background so process death cannot drop a favorite/dock edit.
        app.flushSettingsNow()
        super.onPause()
    }

    /** True while the swipe-up all-apps drawer is showing on this activity. */
    fun isAppDrawerOpen(): Boolean = appDrawer != null

    /**
     * Feed a key/stick action into this activity's all-apps drawer.
     * Returns false when this activity is not hosting an open drawer.
     */
    fun routeAppDrawerAction(action: Action): Boolean {
        val drawer = appDrawer ?: return false
        drawer.handleAction(action)
        return true
    }

    /**
     * Resolve the open all-apps drawer across both deck activities.
     * Input can land on either display (topResumed is often Main while the
     * PRIMARY-role Companion hosts the drawer); never gate on isPrimary.
     */
    private fun routeOpenAppDrawerAction(action: Action): Boolean {
        if (routeAppDrawerAction(action)) return true
        for (other in app.liveDeckActivities()) {
            if (other !== this && other.routeAppDrawerAction(action)) return true
        }
        return false
    }

    /**
     * Request the all-apps drawer from a HOME / SECONDARY_HOME redelivery.
     * Debounced: a single swipe often fires multiple intents; only the first
     * in a short window counts. A later deliberate request toggles closed.
     * Safe across activity instances (pending open until resumed).
     *
     * @param allowToggle when false (absorb / system storm), only open — never
     * close. OEM SECONDARY_HOME storms were open/close glitching the modal.
     */
    fun requestAppDrawer(allowToggle: Boolean = true) {
        // Absorb path must never call this with intent to open (see DualPaintPolicy).
        val now = SystemClock.uptimeMillis()
        val within = DualPaintPolicy.withinDebounce(
            now, app.lastDrawerRequestUptimeMs, DualPaintPolicy.DRAWER_DEBOUNCE_MS,
        )
        val primary = when (
            DisplayRole.roleFor(currentDisplayId() ?: 0, deckState)
        ) {
            DisplayRole.PRIMARY -> this
            DisplayRole.COMPANION ->
                app.primaryDeckActivity()?.takeIf { it !== this } ?: return
        }
        when (DualPaintPolicy.drawerAction(within, primary.isAppDrawerOpen(), allowToggle)) {
            DualPaintPolicy.DrawerAction.NONE -> return
            DualPaintPolicy.DrawerAction.CLOSE -> {
                app.lastDrawerRequestUptimeMs = now
                primary.closeAppDrawer()
            }
            DualPaintPolicy.DrawerAction.OPEN -> {
                app.lastDrawerRequestUptimeMs = now
                primary.pendingAppDrawer = true
                if (primary.lifecycle.currentState.isAtLeast(
                        androidx.lifecycle.Lifecycle.State.RESUMED,
                    )
                ) {
                    primary.pendingAppDrawer = false
                    primary.openAppDrawer()
                }
            }
        }
    }

    /**
     * Re-paint only when this window has no content children. Does not run
     * during [rendering] and is not called on every resume (that thrashed
     * Vulkan buffers into permanent pure black).
     */
    fun ensureDeckPainted() {
        if (isFinishing || isDestroyed || rendering) return
        val content = findViewById<ViewGroup>(android.R.id.content) ?: return
        if (!::currentDeck.isInitialized || content.childCount == 0) {
            renderFromState("ensure empty")
        }
    }

    /**
     * Open the launch drawer (apps + ROMs) if not already open.
     * Forwards to the interactive PRIMARY deck when this activity is the
     * hero panel (primaryDisplay on the other screen).
     */
    fun openAppDrawer() {
        val role = DisplayRole.roleFor(currentDisplayId() ?: 0, deckState)
        if (role != DisplayRole.PRIMARY) {
            app.primaryDeckActivity()?.takeIf { it !== this }?.openAppDrawer()
            return
        }
        // Idempotent: multi-intent delivery must not toggle closed.
        if (appDrawer != null) return
        if (!::currentDeck.isInitialized) {
            pendingAppDrawer = true
            return
        }

        val apps = appLibrary.visible(settings)
        // Reuse cached empty-query rows when contentEpoch/apps/hidden unchanged.
        val cached = app.drawerPickerItems(apps)
        val picker = AppPicker(
            this,
            settings.accentColor,
            apps,
            app.romEntries,
            appIconLoader,
            title = getString(R.string.deck_all_apps),
            autoShowKeyboard = false,
            heightFraction = 0.88f,
            prebuiltItems = cached,
            emitPickConfirmSound = false,
            onPick = { key ->
                closeAppDrawer()
                launchSlotKey(this, deckState, app.romEntries, key)
            },
            onHide = { packageName ->
                closeAppDrawer()
                DeckOverlays.hideApp(this, packageName)
            },
            onClose = { closeAppDrawer() },
        )
        appDrawer = picker
        val content = findViewById<ViewGroup>(android.R.id.content)
        content.addView(
            picker.view,
            FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT,
            ),
        )
    }

    fun closeAppDrawer() {
        val drawer = appDrawer ?: return
        val content = findViewById<ViewGroup>(android.R.id.content)
        content.removeView(drawer.view)
        getSystemService(InputMethodManager::class.java)
            ?.hideSoftInputFromWindow(content.windowToken, 0)
        appDrawer = null
        pendingAppDrawer = false
    }

    // A finish() triggered by an internal redirect (CompanionActivity
    // relaunching itself onto display 1) is not the user leaving home; it
    // must not cascade into killing every other Ghost Galleon activity.
    protected open fun skipExitCascade(): Boolean = false

    override fun onDestroy() {
        disarmHostTimeout()
        if (isFinishing && !isChangingConfigurations && !skipExitCascade()) {
            app.requestExitAll(this)
        }
        super.onDestroy()
    }

    protected val appLibrary: AppLibrary by lazy { app.appLibrary() }

    protected val appIconLoader: AppIconLoader by lazy { AppIconLoader.shared(this) }

    private lateinit var currentDeck: Deck

    private fun usesTopStrip(): Boolean {
        val topo = app.displayConfig
        if (topo.mode != SurfaceMode.SINGLE) return false
        val dm = resources.displayMetrics
        val metrics = LayoutMetricsResolver.fromWindow(
            windowWidthPx = dm.widthPixels,
            windowHeightPx = dm.heightPixels,
            densityDpi = dm.densityDpi,
            topologyMode = topo.mode,
            isCompanionRole = false,
        )
        return metrics.companionHeroStyle == CompanionHeroStyle.TOP_STRIP
    }

    protected open fun deckForMode(): Deck {
        val showStatusPill = !usesTopStrip()
        return when (deckState.mode) {
            UIMode.GRID -> GridDeck(
                this, deckState, settings, appLibrary, appIconLoader, app.romEntries,
                showStatusPill = showStatusPill,
            )
            UIMode.GAME -> GameDeck(
                this, deckState, settings, appLibrary, appIconLoader, app.romEntries,
                showStatusPill = showStatusPill,
            )
        }
    }

    // SAF tree picker for first-run setup (same grant model as Settings).
    private val setupRomFolderPicker =
        registerForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri: Uri? ->
            if (uri == null) return@registerForActivityResult
            runCatching {
                contentResolver.takePersistableUriPermission(
                    uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val trees = app.settings.romTreeUris
            if (uri.toString() !in trees) {
                app.updateSettings(app.settings.copy(romTreeUris = trees + uri.toString()))
            }
            Toast.makeText(this, R.string.deck_add_rom_folder_done, Toast.LENGTH_SHORT).show()
            // Settings update rebuilds decks; re-evaluate setup (may hide).
            refreshSetupOverlay()
        }

    protected open fun renderFromState(reason: String = "unspecified") {
        if (isFinishing || isDestroyed) return
        val now = SystemClock.uptimeMillis()
        val hasPainted = ::currentDeck.isInitialized
        val deferMs = DualPaintPolicy.deferredFullRenderDelayMs(
            rendering = rendering,
            hasPainted = hasPainted,
            nowUptimeMs = now,
            lastFullRenderUptimeMs = lastFullRenderUptimeMs,
        )
        if (deferMs != null) {
            if (BuildConfig.DEBUG && rendering) {
                Log.e(PAINT_TAG, "BLOCKED nested full render reason=$reason " +
                    "count=$fullRenderCount ${javaClass.simpleName}")
                // Debug-only hard signal: nested setContentView is how both
                // panels went pure black. Never crash release.
                check(!rendering) {
                    "GGPaint nested renderFromState ($reason) — dual paint invariant"
                }
            }
            // Do not drop SETTINGS / browse-chip rebuilds permanently.
            scheduleDeferredFullRender(deferMs, reason)
            return
        }
        pendingFullRender = false
        paintHandler.removeCallbacks(deferredPaintRunnable)
        rendering = true
        lastFullRenderUptimeMs = now
        fullRenderCount++
        val displayId = currentDisplayId()
        val role = DisplayRole.roleFor(displayId ?: 0, deckState)
        Log.i(
            PAINT_TAG,
            "FULL #$fullRenderCount reason=$reason role=$role " +
                "d=$displayId epoch=${app.contentEpoch} " +
                "act=${javaClass.simpleName}",
        )
        try {
            // Rebuilding the content view detaches any activity-level overlay.
            appDrawer = null
            quickPanel = null
            detachSessionSwitcher(this)
            // setContentView destroys the setup view; clear host + global flag so
            // we never leave input blocked when setup is no longer shown.
            setupOverlay = null
            app.setupBlockingInput = false
            currentDeck = deckForMode()
            val root = when (role) {
                DisplayRole.PRIMARY -> primaryContentWithOptionalHeroStrip()
                DisplayRole.COMPANION ->
                    CompanionPanel.build(
                        this, deckState, appLibrary, app.romEntries, settings)
            }
            // Opaque root — never rely on transparent window format alone.
            if (root.background == null) {
                root.setBackgroundColor(0xFF000000.toInt())
            }
            setContentView(root)
            if (com.visorcraft.ghostgalleon.ui.deck.CompanionChromeErgonomics
                    .shouldFadeFirstLibraryPaint(
                        reason = reason,
                        animatorsEnabled = android.animation.ValueAnimator.areAnimatorsEnabled(),
                    )
            ) {
                root.alpha = com.visorcraft.ghostgalleon.ui.deck.CompanionChromeErgonomics
                    .FIRST_LIBRARY_PAINT_START_ALPHA
                root.addOnAttachStateChangeListener(object : View.OnAttachStateChangeListener {
                    override fun onViewAttachedToWindow(v: View) {}
                    override fun onViewDetachedFromWindow(v: View) {
                        v.animate().cancel()
                        v.alpha = 1f
                    }
                })
                root.animate()
                    .alpha(1f)
                    .setDuration(
                        com.visorcraft.ghostgalleon.ui.deck.CompanionChromeErgonomics
                            .FIRST_LIBRARY_PAINT_FADE_MS,
                    )
                    .setInterpolator(android.view.animation.DecelerateInterpolator())
                    .start()
            }
            CompanionPanel.applyPostureChip(root, app)
            // New view tree: listener + owner hint must be rebound.
            lastFocusLock = null
            lastInputOwner = null
            lastPlayHostAllowed = null
            // Force a present after attach; some Sugar paths left READY_TO_SHOW
            // with an all-black buffer until the next frame was requested.
            root.post {
                root.invalidate()
                root.requestLayout()
            }
            appliedContentEpoch = app.contentEpoch
            paintedForDisplayId = displayId
            if (role == DisplayRole.PRIMARY) maybeShowSetup()
            onContentRebuilt()
        } finally {
            rendering = false
        }
    }

    private fun scheduleDeferredFullRender(delayMs: Long, reason: String) {
        pendingFullRender = true
        paintHandler.removeCallbacks(deferredPaintRunnable)
        val wait = delayMs.coerceAtLeast(0L)
        Log.i(
            PAINT_TAG,
            "DEFER ${wait}ms reason=$reason count=$fullRenderCount " +
                "act=${javaClass.simpleName}",
        )
        if (wait == 0L) {
            paintHandler.post(deferredPaintRunnable)
        } else {
            paintHandler.postDelayed(deferredPaintRunnable, wait)
        }
    }

    /**
     * Interactive deck, optionally topped with a selection hero strip when
     * topology is SINGLE and [LayoutMetricsResolver] selects TOP_STRIP.
     */
    private fun primaryContentWithOptionalHeroStrip(): View {
        val deckView = currentDeck.primaryView(this)
        if (!usesTopStrip()) {
            return deckView
        }
        val density = resources.displayMetrics.density
        // Compact strip: art + 3 text lines; never the full dual CompanionPanel
        // (whose banner alone is heightPixels*2/5 and would clip name/play).
        val stripHeight = (
            com.visorcraft.ghostgalleon.rom.SelectionStrip.STRIP_HEIGHT_DP * density
            ).toInt()
        val column = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.BLACK)
        }
        val strip = CompanionPanel.buildTopStrip(
            this, deckState, appLibrary, app.romEntries, settings,
        )
        column.addView(
            strip,
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                stripHeight,
            ),
        )
        column.addView(
            deckView,
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                0,
                1f,
            ),
        )
        return column
    }

    fun openQuickPanel() {
        val role = DisplayRole.roleFor(currentDisplayId() ?: 0, deckState)
        if (role != DisplayRole.PRIMARY) {
            app.primaryDeckActivity()?.takeIf { it !== this }?.openQuickPanel()
            return
        }
        if (quickPanel != null) {
            closeQuickPanel(playCloseSound = true)
            return
        }
        if (!::currentDeck.isInitialized) return
        closeAppDrawer()
        val content = findViewById<ViewGroup>(android.R.id.content) ?: return
        val panel = QuickPanel(this, deckState, app.romEntries) { closeQuickPanel() }
        quickPanel = panel
        content.addView(
            panel.view,
            FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT,
            ),
        )
        app.playSfx(SoundCue.MODAL_OPEN)
    }

    fun closeQuickPanel(playCloseSound: Boolean = false) {
        val panel = quickPanel ?: return
        findViewById<ViewGroup>(android.R.id.content)?.removeView(panel.view)
        quickPanel = null
        if (playCloseSound) {
            app.playSfx(SoundCue.MODAL_CLOSE)
        }
    }

    /** Feed an action into this activity's open quick panel (cross-display). */
    fun routeQuickPanelAction(action: Action): Boolean {
        val panel = quickPanel ?: return false
        if (action == Action.OPEN_QUICK_PANEL) {
            closeQuickPanel(playCloseSound = true)
            return true
        }
        panel.handleAction(action)
        return true
    }

    private var setupOverlay: SetupCard? = null

    private fun setupSnapshot(): SetupNeeds.Snapshot {
        val installed = { pkg: String -> packageManager.isInstalled(pkg) }
        return SetupCard.snapshot(app, installed)
    }

    private fun maybeShowSetup() {
        val snap = setupSnapshot()
        if (!SetupNeeds.shouldShow(snap)) {
            // Configured or dismissed: never leave blocking stuck.
            app.setupBlockingInput = false
            setupOverlay = null
            return
        }
        val content = findViewById<ViewGroup>(android.R.id.content) ?: return
        // Replace any stale overlay (e.g. after checklist refresh).
        setupOverlay?.let { content.removeView(it.view) }
        val card = SetupCard(
            this,
            settings.accentColor,
            snap,
            onAddRomFolder = { setupRomFolderPicker.launch(null) },
            onSgdbKey = { showSetupSgdbKeyDialog() },
            onGetEmulator = { showSetupGetEmulatorDialog() },
            onOpenSettings = {
                launchOnOtherDisplay(
                    this, deckState, Intent(this, SettingsActivity::class.java))
            },
            onEnableCompanionChrome = {
                val live = app.settings
                val chrome = live.browseChrome.copy(
                    resumeChip = true,
                    deckStatusPill = true,
                )
                app.updateSettings(
                    live.copy(
                        browseChrome = chrome,
                        chromeDiscoverDismissed = true,
                        // Keep library setup dismissed when enabling chrome mid-setup.
                        setupDismissed = live.setupDismissed ||
                            live.romTreeUris.isNotEmpty() ||
                            app.romEntries.isNotEmpty(),
                    ),
                    chromeOnly = false,
                )
                app.playSfx(OverlayAudioLogic.setupDismissCue(completed = true))
                dismissSetup()
            },
            onDismiss = {
                val live = app.settings
                val chromeOnly = SetupNeeds.isChromeDiscoverOnly(snap)
                app.updateSettings(
                    if (chromeOnly) {
                        live.copy(chromeDiscoverDismissed = true)
                    } else {
                        live.copy(setupDismissed = true)
                    },
                    notify = false,
                )
                app.playSfx(OverlayAudioLogic.setupDismissCue(completed = false))
                dismissSetup()
            },
        )
        setupOverlay = card
        app.setupBlockingInput = true
        content.addView(
            card.view,
            FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT,
            ),
        )
    }

    /** Rebuild or dismiss setup after a grant / key save without full deck flash when possible. */
    private fun refreshSetupOverlay() {
        val snap = setupSnapshot()
        if (!SetupNeeds.shouldShow(snap)) {
            if (setupOverlay != null) {
                app.playSfx(OverlayAudioLogic.setupDismissCue(completed = true))
            }
            dismissSetup()
            return
        }
        // Still needed: repaint checklist on the primary content root.
        maybeShowSetup()
    }

    private fun showSetupGetEmulatorDialog() {
        val offers = com.visorcraft.ghostgalleon.rom.PlayerInstall.missingPrimaries(
            installed = { packageManager.isInstalled(it) },
        )
        if (offers.isEmpty()) {
            Toast.makeText(this, R.string.setup_no_missing_players, Toast.LENGTH_SHORT).show()
            return
        }
        val labels = offers.map { it.displayName }.toTypedArray()
        DeckDialogs.chooseItem(
            context = this,
            titleRes = R.string.setup_get_emulator_title,
            items = labels,
        ) { which ->
            if (which in offers.indices) openPlayerStore(offers[which].packageName)
        }
    }

    private fun openPlayerStore(packageName: String) {
        val market = Intent(
            Intent.ACTION_VIEW,
            Uri.parse(com.visorcraft.ghostgalleon.rom.PlayerInstall.marketUri(packageName)),
        )
        val launched = runCatching { startActivity(market) }.isSuccess
        if (!launched) {
            val web = Intent(
                Intent.ACTION_VIEW,
                Uri.parse(com.visorcraft.ghostgalleon.rom.PlayerInstall.webStoreUri(packageName)),
            )
            runCatching { startActivity(web) }.onFailure {
                Toast.makeText(this, R.string.deck_unavailable, Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun showSetupSgdbKeyDialog() {
        DeckDialogs.promptText(
            context = this,
            titleRes = R.string.settings_sgdb_api_key,
            initialText = app.settings.sgdbApiKey ?: "",
            hintRes = R.string.settings_api_key_hint,
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD,
            positiveRes = R.string.action_save,
        ) { raw ->
            val key = raw.trim().ifEmpty { null }
            // notify=false: avoid full deck rebuild; refresh setup card only.
            app.updateSettings(app.settings.copy(sgdbApiKey = key), notify = false)
            refreshSetupOverlay()
        }
    }

    private fun dismissSetup() {
        val overlay = setupOverlay
        if (overlay != null) {
            findViewById<ViewGroup>(android.R.id.content)?.removeView(overlay.view)
        }
        setupOverlay = null
        app.setupBlockingInput = false
    }

    /** Cross-activity dismiss when BACK lands on the non-host display. */
    fun dismissSetupPublic() {
        dismissSetup()
    }

    /** Feed a gamepad action into this activity's open setup card (cross-display). */
    fun routeSetupAction(action: Action): Boolean {
        val overlay = setupOverlay ?: return false
        overlay.handleAction(action)
        when (action) {
            Action.NAV_UP, Action.NAV_DOWN, Action.PAGE_PREV, Action.PAGE_NEXT, Action.CONFIRM ->
                haptic(HapticFeedbackConstants.KEYBOARD_TAP)
            else -> {}
        }
        return true
    }

    private fun routeSessionSwitcherAction(action: Action): Boolean {
        if (SessionSwitcherView.overlay(window.decorView) != null) {
            SessionSwitcherView.handleAction(window.decorView, action)
            return true
        }
        for (other in app.liveDeckActivities()) {
            if (other === this) continue
            val root = other.window.decorView
            if (SessionSwitcherView.overlay(root) != null) {
                SessionSwitcherView.handleAction(root, action)
                return true
            }
        }
        return false
    }

    protected open fun handleAction(action: Action): Boolean {
        // First-run setup: primary hosts the card; input may land elsewhere.
        if (setupOverlay != null) {
            return routeSetupAction(action)
        }
        if (app.setupBlockingInput) {
            val host = app.primaryDeckActivity()?.takeIf { it !== this }
            if (host != null && host.setupOverlay != null) {
                host.runOnUiThread { host.routeSetupAction(action) }
                return true
            }
            if (action == Action.BACK) {
                val snap = setupSnapshot()
                val live = app.settings
                app.updateSettings(
                    if (SetupNeeds.isChromeDiscoverOnly(snap)) {
                        live.copy(chromeDiscoverDismissed = true)
                    } else {
                        live.copy(setupDismissed = true)
                    },
                    notify = false,
                )
                app.playSfx(OverlayAudioLogic.setupDismissCue(completed = false))
                dismissSetup()
                host?.runOnUiThread { host.dismissSetupPublic() }
            }
            return true
        }
        if (routeSessionSwitcherAction(action)) {
            when (action) {
                Action.NAV_UP, Action.NAV_DOWN, Action.CONFIRM ->
                    haptic(HapticFeedbackConstants.KEYBOARD_TAP)
                else -> {}
            }
            return true
        }
        // Quick Panel on this or the other display (global input).
        if (quickPanel != null) {
            if (action == Action.OPEN_QUICK_PANEL) {
                closeQuickPanel(playCloseSound = true)
                return true
            }
            quickPanel!!.handleAction(action)
            when (action) {
                Action.NAV_UP, Action.NAV_DOWN, Action.NAV_LEFT, Action.NAV_RIGHT,
                Action.CONFIRM ->
                    haptic(HapticFeedbackConstants.KEYBOARD_TAP)
                else -> {}
            }
            return true
        }
        for (other in app.liveDeckActivities()) {
            if (other !== this && other.quickPanel != null) {
                other.routeQuickPanelAction(action)
                return true
            }
        }
        if (action == Action.OPEN_QUICK_PANEL) {
            openQuickPanel()
            return true
        }
        // Swipe-up drawer must eat input before the deck. Host may be the
        // other display's activity (global input); still consume here.
        if (routeOpenAppDrawerAction(action)) {
            when (action) {
                Action.NAV_UP, Action.NAV_DOWN, Action.NAV_LEFT, Action.NAV_RIGHT,
                Action.PAGE_PREV, Action.PAGE_NEXT, Action.CONFIRM ->
                    haptic(HapticFeedbackConstants.KEYBOARD_TAP)
                else -> {}
            }
            return true
        }
        if (!::currentDeck.isInitialized) return true
        val handled = currentDeck.handleAction(action)
        // Central haptics hook (settings.haptics): one subtle KEYBOARD_TAP
        // per consumed action — selection moves (NAV + page flips, hold
        // repeats included) and CONFIRM launches/picks. Modals route through
        // the same deck handleAction, so their moves/choices tap too.
        if (handled) {
            when (action) {
                Action.NAV_UP, Action.NAV_DOWN, Action.NAV_LEFT, Action.NAV_RIGHT,
                Action.PAGE_PREV, Action.PAGE_NEXT, Action.CONFIRM ->
                    haptic(HapticFeedbackConstants.KEYBOARD_TAP)
                else -> {}
            }
        }
        return handled
    }

    // settings.haptics master switch, FLAG_IGNORE_GLOBAL_SETTING so the
    // launcher's own setting works regardless of the OS touch-feedback
    // toggle. Subtle single taps only.
    @Suppress("DEPRECATION") // Launcher setting intentionally overrides OS touch feedback.
    private fun haptic(feedbackConstant: Int) {
        if (!settings.haptics) return
        findViewById<View>(android.R.id.content)
            ?.performHapticFeedback(
                feedbackConstant, HapticFeedbackConstants.FLAG_IGNORE_GLOBAL_SETTING)
    }

    // SAF image picker for per-app custom icons (grid slot menu). Lives on
    // the activity so it is registered exactly once; the deck hands over the
    // target package per pick. The read grant is persisted, same model as
    // the wallpaper and ROM tree grants.
    private var pendingIconPick: ((Uri) -> Unit)? = null
    private val customIconPicker =
        registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
            val callback = pendingIconPick
            pendingIconPick = null
            if (uri != null && callback != null) {
                runCatching {
                    contentResolver.takePersistableUriPermission(
                        uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                callback(uri)
            }
        }

    fun requestCustomIcon(onPicked: (Uri) -> Unit) {
        pendingIconPick = onPicked
        customIconPicker.launch(arrayOf("image/*"))
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (event.action == KeyEvent.ACTION_DOWN) {
            return routeKeyDown(event.keyCode, event.repeatCount) { super.dispatchKeyEvent(event) }
        }
        return super.dispatchKeyEvent(event)
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean =
        routeKeyDown(keyCode, event.repeatCount) { super.onKeyDown(keyCode, event) }

    override fun onKeyUp(keyCode: Int, event: KeyEvent): Boolean =
        when (val action = KeyMap.resolve(keyCode, settings)) {
            Action.NAV_UP, Action.NAV_DOWN, Action.NAV_LEFT, Action.NAV_RIGHT -> {
                navRepeater.onRelease(action)
                true
            }
            else -> super.onKeyUp(keyCode, event)
        }

    // Stick hysteresis: a direction engages at |axis| >= ENGAGE and stays
    // engaged until |axis| < RELEASE, so wobble around one threshold can no
    // longer machine-gun fake edges. HAT axes take priority over AXIS_X/Y
    // (checked first, as before). Engagement edges drive the same
    // NavRepeater as held keys; the engine owns all repeat timing.
    private class AxisDirection(
        val axis: Int,
        val negative: Boolean,
        val action: Action,
        var engaged: Boolean = false,
    )

    private val axisDirections = listOf(
        AxisDirection(MotionEvent.AXIS_HAT_X, negative = true, Action.NAV_LEFT),
        AxisDirection(MotionEvent.AXIS_HAT_X, negative = false, Action.NAV_RIGHT),
        AxisDirection(MotionEvent.AXIS_HAT_Y, negative = true, Action.NAV_UP),
        AxisDirection(MotionEvent.AXIS_HAT_Y, negative = false, Action.NAV_DOWN),
        AxisDirection(MotionEvent.AXIS_X, negative = true, Action.NAV_LEFT),
        AxisDirection(MotionEvent.AXIS_X, negative = false, Action.NAV_RIGHT),
        AxisDirection(MotionEvent.AXIS_Y, negative = true, Action.NAV_UP),
        AxisDirection(MotionEvent.AXIS_Y, negative = false, Action.NAV_DOWN),
    )

    private fun resetAxisEngagement() {
        axisDirections.forEach { it.engaged = false }
    }

    override fun onGenericMotionEvent(event: MotionEvent): Boolean {
        if (event.action != MotionEvent.ACTION_MOVE ||
            event.source and InputDevice.SOURCE_JOYSTICK != InputDevice.SOURCE_JOYSTICK
        ) {
            return super.onGenericMotionEvent(event)
        }
        val release = com.visorcraft.ghostgalleon.input.StickThresholds.release(
            settings.stickDeadzone,
        )
        val engage = com.visorcraft.ghostgalleon.input.StickThresholds.engage(
            settings.stickDeadzone,
        )
        for (dir in axisDirections) {
            val raw = event.getAxisValue(dir.axis)
            val deflection = if (dir.negative) -raw else raw
            if (dir.engaged && deflection < release) {
                dir.engaged = false
                navRepeater.onRelease(dir.action)
            } else if (!dir.engaged && deflection >= engage) {
                dir.engaged = true
                navRepeater.onPress(dir.action)
            }
        }
        return true
    }

    private fun maybeSeedLayout() {
        val s = app.settings
        if (s.layoutSeeded) return
        val dm = resources.displayMetrics
        val mode = app.displayConfig.mode
        val next = if (
            com.visorcraft.ghostgalleon.display.LayoutSeed.shouldApplySuggestions(
                s.layoutSeeded,
                mode,
                com.visorcraft.ghostgalleon.display.LayoutSeed.stillFactoryLayout(s),
            )
        ) {
            val metrics = com.visorcraft.ghostgalleon.display.LayoutMetricsResolver.fromWindow(
                dm.widthPixels,
                dm.heightPixels,
                dm.densityDpi,
                mode,
                isCompanionRole = false,
            )
            com.visorcraft.ghostgalleon.display.LayoutSeed.apply(s, metrics)
        } else {
            com.visorcraft.ghostgalleon.display.LayoutSeed.markSeeded(s)
        }
        if (next != s) app.updateSettings(next, notify = false)
    }

    protected fun isHomeRole(): Boolean =
        Build.VERSION.SDK_INT >= 29 &&
            getSystemService(RoleManager::class.java)?.isRoleHeld(RoleManager.ROLE_HOME) == true

    private inline fun routeKeyDown(
        keyCode: Int,
        repeatCount: Int,
        fallThrough: () -> Boolean,
    ): Boolean = when (val action = KeyMap.resolve(keyCode, settings)) {
        Action.NONE -> fallThrough()
        Action.NAV_UP, Action.NAV_DOWN, Action.NAV_LEFT, Action.NAV_RIGHT -> {
            // The repeater owns NAV repeats: the first key-down starts it;
            // platform-injected repeats (repeatCount > 0) are swallowed so
            // keyboard input cannot double-move.
            if (repeatCount == 0) navRepeater.onPress(action)
            true
        }
        Action.SWAP_SCREENS -> {
            if (repeatCount == 0) {
                haptic(HapticFeedbackConstants.KEYBOARD_TAP)
                // Prefer topology swap (rebuilds both roles). Always recreate
                // Companion after a dual swap so a pure-black secondary buffer
                // clears without system Force Stop (policy + dual-paint docs).
                val swapped = app.swapInteractiveDisplay()
                val main = this as? MainActivity
                    ?: app.liveDeckActivities().filterIsInstance<MainActivity>()
                        .firstOrNull()
                val canRestartCompanion = DualPaintPolicy.allowCompanionRestartDuringSwap(
                    dualMode = app.displayConfig.mode == SurfaceMode.DUAL,
                    policy = app.sessionSurface?.policy,
                    greedy = app.sessionSurface?.greedy == true,
                    secondaryHomeDisplayId = app.displayConfig.secondaryHomeDisplayId,
                    launchDisplayId = app.sessionSurface?.launchDisplayId,
                ) && main != null
                val refusedByYield = !canRestartCompanion && DualPaintPolicy.sessionOwnsCompanionDisplay(
                    app.sessionSurface?.policy,
                    app.sessionSurface?.greedy == true,
                )
                app.playSfx(
                    OverlayAudioLogic.swapCueFor(
                        swapped = swapped,
                        companionRestarted = canRestartCompanion,
                        refusedByYield = refusedByYield,
                    ),
                )
                if (canRestartCompanion) {
                    main!!.restartCompanionPanel(
                        if (swapped) "swap-recover" else "swap-recover-fallback",
                    )
                    if (!swapped) {
                        Toast.makeText(
                            this,
                            R.string.deck_restart_bottom_panel,
                            Toast.LENGTH_SHORT,
                        ).show()
                    }
                } else if (refusedByYield) {
                    Toast.makeText(
                        this,
                        R.string.session_yields_both_screens,
                        Toast.LENGTH_SHORT,
                    ).show()
                } else if (!swapped) {
                    Toast.makeText(
                        this,
                        getString(R.string.deck_only_one_display),
                        Toast.LENGTH_SHORT,
                    ).show()
                }
                // Play host moves with the swap — drop HOST claim and re-apply
                // flags on every live deck (not only the activity that handled SWAP).
                app.releaseHost()
                app.liveDeckActivities().forEach { it.applyPlayHostFocusLock() }
            }
            true
        }
        Action.CLAIM_HOST -> {
            if (repeatCount == 0) {
                app.claimHost()
                applyPlayHostFocusLock()
            }
            true
        }
        Action.RELEASE_HOST -> {
            if (repeatCount == 0) {
                app.releaseHost()
                applyPlayHostFocusLock()
            }
            true
        }
        Action.TOGGLE_MODE -> {
            if (repeatCount == 0) {
                haptic(HapticFeedbackConstants.KEYBOARD_TAP)
                app.playSfx(SoundCue.MODE_TOGGLE)
                deckState.toggleMode()
                app.updateSettings(app.settings.copy(defaultMode = deckState.mode))
            }
            true
        }
        Action.OPEN_SETTINGS -> {
            if (repeatCount == 0) {
                app.playSfx(SoundCue.MODAL_OPEN)
                // Settings opens on the display NOT hosting the interactive
                // deck, so the deck stays fully visible and interactive.
                launchOnOtherDisplay(
                    this, deckState, Intent(this, SettingsActivity::class.java))
            }
            true
        }
        Action.OPEN_QUICK_PANEL -> {
            if (repeatCount == 0) {
                haptic(HapticFeedbackConstants.KEYBOARD_TAP)
                handleAction(action)
            }
            true
        }
        Action.TOGGLE_PLAY_HUD -> {
            if (repeatCount == 0) {
                val surface = app.sessionSurface
                val allowed = PlayHostPolicy.playHostAllowed(
                    dualMode = app.displayConfig.mode == SurfaceMode.DUAL,
                    policy = surface?.policy,
                    greedy = surface?.greedy == true,
                    hostDisplayId = currentDisplayId(),
                    launchDisplayId = surface?.launchDisplayId,
                )
                if (allowed) {
                    app.playHudExpanded = !app.playHudExpanded
                    CompanionPanel.applyPlayHudExpanded(
                        root = window.decorView,
                        expanded = app.playHudExpanded,
                        accentColor = app.settings.accentColor,
                        animate = true,
                    )
                }
            }
            true
        }
        Action.TOGGLE_SEAT -> {
            if (repeatCount == 0) {
                CompanionPanel.toggleSeat(app)
            }
            true
        }
        Action.OPEN_SESSION_SWITCHER -> {
            if (repeatCount == 0) {
                haptic(HapticFeedbackConstants.KEYBOARD_TAP)
                openSessionSwitcher(this)
            }
            true
        }
        Action.BACK -> when {
            // Decks get BACK first: an open picker/menu or an active tile
            // move consumes it (close/cancel). Otherwise the home-role
            // consume and the non-home fall-through behave as before.
            handleAction(action) -> true
            isHomeRole() -> true
            else -> fallThrough()
        }
        else -> handleAction(action) || fallThrough()
    }

}

/**
 * Session switcher host: tagged play-HUD overlay, else [android.R.id.content]
 * (same parent as Quick Panel). Never [android.view.Window.getDecorView] —
 * that survives [setContentView] and leaves an orphan overlay.
 */
internal fun sessionSwitcherHost(activity: AppCompatActivity): ViewGroup? {
    val content = activity.findViewById<ViewGroup>(android.R.id.content)
    CompanionPanel.sessionSwitcherHost(content ?: activity.window?.decorView ?: return null)
        ?.let { return it }
    return content
}

/** Drop any switcher on content, the tagged host, or a leftover decor child. */
internal fun detachSessionSwitcher(activity: AppCompatActivity) {
    val content = activity.findViewById<ViewGroup>(android.R.id.content)
    val decor = activity.window?.decorView
    if (content != null) {
        CompanionPanel.detachSessionSwitcher(content)
        SessionSwitcherView.detach(content)
    }
    if (decor != null) {
        CompanionPanel.detachSessionSwitcher(decor)
        (decor as? ViewGroup)?.let { SessionSwitcherView.detach(it) }
    }
}

/**
 * Open the session switcher on [activity] when idle or this activity is the
 * KEEP play host. Yield / greedy toast and return; SINGLE is a no-op.
 */
internal fun openSessionSwitcher(activity: AppCompatActivity) {
    val app = activity.application as? GhostGalleonApp ?: return
    val surface = app.sessionSurface
    if (DualPaintPolicy.sessionOwnsCompanionDisplay(
            surface?.policy,
            surface?.greedy == true,
        )
    ) {
        app.playSfx(SoundCue.ERROR_DENY)
        Toast.makeText(
            activity,
            R.string.session_yields_both_screens,
            Toast.LENGTH_SHORT,
        ).show()
        return
    }
    val dual = app.displayConfig.mode == SurfaceMode.DUAL
    val allowed = dual && (
        surface == null || PlayHostPolicy.playHostAllowed(
            dualMode = dual,
            policy = surface.policy,
            greedy = surface.greedy,
            hostDisplayId = activity.currentDisplayId(),
            launchDisplayId = surface.launchDisplayId,
        )
    )
    if (!allowed) return
    // Resolve host first; only claim when switcher chrome can attach.
    val host = sessionSwitcherHost(activity) ?: return
    app.claimHost()
    app.liveDeckActivities().forEach { it.applyPlayHostFocusLock() }
    fun releaseSwitcherHost() {
        app.releaseHost()
        app.liveDeckActivities().forEach { it.applyPlayHostFocusLock() }
    }
    fun attach(initial: Boolean = false) {
        SessionSwitcherView.attach(
            host,
            app.settings.sessionRing,
            onPick = { target ->
                val current = app.sessionSurface
                val plan = SessionHandoff.plan(
                    current,
                    target,
                    app.settings.raNetworkCommands,
                    app.settings.raHandoffSave,
                )
                when (plan.result) {
                    SwitchToResult.NO_OP -> {
                        app.playSfx(SoundCue.MODAL_CLOSE)
                        SessionSwitcherView.detach(host)
                        releaseSwitcherHost()
                    }
                    SwitchToResult.REFUSE_YIELD -> {
                        app.playSfx(SoundCue.ERROR_DENY)
                        Toast.makeText(
                            activity,
                            R.string.session_yields_both_screens,
                            Toast.LENGTH_SHORT,
                        ).show()
                        SessionSwitcherView.detach(host)
                        releaseSwitcherHost()
                    }
                    SwitchToResult.LAUNCH -> {
                        // Leave claim until beginSession resets hostClaimed.
                        SessionSwitcherView.detach(host)
                        val finish = {
                            launchSlotKey(
                                activity,
                                app.deckState,
                                app.romEntries,
                                target.key,
                                playerId = target.playerId,
                                reason = LaunchReason.SWITCHER,
                            )
                        }
                        if (plan.prep != HandoffPrep.RA_PAUSE_SAVE) {
                            finish()
                        } else {
                            val launched = java.util.concurrent.atomic.AtomicBoolean(false)
                            val mainHandler = Handler(Looper.getMainLooper())
                            fun finishOnce() {
                                if (launched.compareAndSet(false, true)) finish()
                            }
                            val budget = Runnable {
                                Log.i(
                                    "GGHandoff",
                                    "prep budget ms=${SessionHandoff.PREP_BUDGET_MS}",
                                )
                                finishOnce()
                            }
                            mainHandler.postDelayed(budget, SessionHandoff.PREP_BUDGET_MS)
                            val started = SystemClock.elapsedRealtime()
                            val enqueued = app.enqueueRaUdp(
                                work = { client ->
                                    val port = app.settings.raNetworkCmdPort
                                    val status = client.status(port)
                                    if (status == RaStatus.PLAYING) client.pauseToggle(port)
                                    client.saveState(port)
                                },
                                onMain = {
                                    mainHandler.removeCallbacks(budget)
                                    val used = SystemClock.elapsedRealtime() - started
                                    Log.i("GGHandoff", "prep ms=$used")
                                    finishOnce()
                                },
                            )
                            if (!enqueued) {
                                mainHandler.removeCallbacks(budget)
                                finishOnce()
                            }
                        }
                    }
                }
            },
            onRemove = { key ->
                val isActive = key == app.openSession?.key || key == app.sessionSurface?.key
                if (isActive) {
                    SessionSwitcherView.detach(host)
                    releaseSwitcherHost()
                    app.clearOpenSession()
                } else {
                    app.updateSettings(
                        app.settings.copy(
                            sessionRing = SessionRing.remove(app.settings.sessionRing, key),
                        ),
                        notify = false,
                    )
                    attach(initial = false)
                }
            },
            onClose = {
                app.playSfx(SoundCue.MODAL_CLOSE)
                SessionSwitcherView.detach(host)
                releaseSwitcherHost()
            },
        )
        if (initial) {
            app.playSfx(SoundCue.MODAL_OPEN)
        }
    }
    attach(initial = true)
}

/** Apply the active theme's fontScale to this activity's configuration. */
internal fun applyThemeFontScale(base: Context): Context {
    val app = base.applicationContext as? GhostGalleonApp ?: return base
    val extra = com.visorcraft.ghostgalleon.settings.ThemePack.resolve(app.settings).fontScale
    if (extra == 1f) return base
    val cfg = Configuration(base.resources.configuration)
    cfg.fontScale = (cfg.fontScale * extra).coerceIn(0.85f, 1.4f)
    return base.createConfigurationContext(cfg)
}
