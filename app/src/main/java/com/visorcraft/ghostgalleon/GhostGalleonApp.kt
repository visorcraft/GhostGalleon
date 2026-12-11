package com.visorcraft.ghostgalleon

import android.app.Activity
import android.app.Application
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.view.OrientationEventListener
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import com.visorcraft.ghostgalleon.art.HttpSgdbTransport
import com.visorcraft.ghostgalleon.art.ScrapeJob
import com.visorcraft.ghostgalleon.art.SgdbScraper
import com.visorcraft.ghostgalleon.audio.AmbientConfig
import com.visorcraft.ghostgalleon.audio.AmbientEngine
import com.visorcraft.ghostgalleon.audio.AmbientRuntimeState
import com.visorcraft.ghostgalleon.audio.AudioHapticCohesion
import com.visorcraft.ghostgalleon.audio.AudioLifecycleEvents
import com.visorcraft.ghostgalleon.audio.AudioPolicy
import com.visorcraft.ghostgalleon.audio.BootChimeGate
import com.visorcraft.ghostgalleon.audio.SoundCue
import com.visorcraft.ghostgalleon.audio.SoundEngine
import com.visorcraft.ghostgalleon.audio.SoundEngineConfig
import com.visorcraft.ghostgalleon.audio.SoundEngineLogic
import com.visorcraft.ghostgalleon.audio.SoundPackId
import com.visorcraft.ghostgalleon.audio.SoundRuntimeState
import com.visorcraft.ghostgalleon.audio.VideoPreviewAudioTracker
import com.visorcraft.ghostgalleon.library.DrawerListCache
import com.visorcraft.ghostgalleon.library.DrawerListKey
import com.visorcraft.ghostgalleon.library.OpenSession
import com.visorcraft.ghostgalleon.library.PlayStats
import com.visorcraft.ghostgalleon.library.RaFetcher
import com.visorcraft.ghostgalleon.library.RaProgress
import com.visorcraft.ghostgalleon.library.RaProgressGate
import com.visorcraft.ghostgalleon.library.RaTheater
import com.visorcraft.ghostgalleon.library.RaTheaterSnap
import com.visorcraft.ghostgalleon.library.RetroAchievements
import com.visorcraft.ghostgalleon.library.SessionMath
import com.visorcraft.ghostgalleon.library.SessionTracker
import com.visorcraft.ghostgalleon.display.AndroidDisplayProbe
import com.visorcraft.ghostgalleon.display.DevicePosture
import com.visorcraft.ghostgalleon.display.DeviceProfileCatalog
import com.visorcraft.ghostgalleon.display.DisplayReadings
import com.visorcraft.ghostgalleon.display.DisplayTopology
import com.visorcraft.ghostgalleon.display.DisplayUserRotation
import com.visorcraft.ghostgalleon.display.SecondaryRotationMirror
import com.visorcraft.ghostgalleon.display.UpsideDownLayout
import com.visorcraft.ghostgalleon.display.PostureEffect
import com.visorcraft.ghostgalleon.display.PosturePolicy
import com.visorcraft.ghostgalleon.display.ResolvedTopology
import com.visorcraft.ghostgalleon.display.SurfaceMode
import com.visorcraft.ghostgalleon.input.InputAssistPolicy
import com.visorcraft.ghostgalleon.input.InputAssistService
import com.visorcraft.ghostgalleon.input.SecondSeatPolicy
import com.visorcraft.ghostgalleon.rom.CinemaFrame
import com.visorcraft.ghostgalleon.rom.CinemaPolicy
import com.visorcraft.ghostgalleon.rom.LaunchReason
import com.visorcraft.ghostgalleon.rom.LensCatalog
import com.visorcraft.ghostgalleon.rom.LensSpec
import com.visorcraft.ghostgalleon.rom.PlatformPackStore
import com.visorcraft.ghostgalleon.rom.Platforms
import com.visorcraft.ghostgalleon.rom.PlayerResolver
import com.visorcraft.ghostgalleon.rom.RaCommandClient
import com.visorcraft.ghostgalleon.rom.RaStatus
import com.visorcraft.ghostgalleon.rom.RaUdpTransport
import com.visorcraft.ghostgalleon.rom.RemountPolicy
import com.visorcraft.ghostgalleon.rom.RomEntry
import com.visorcraft.ghostgalleon.rom.RomLibrary
import com.visorcraft.ghostgalleon.rom.RomProfiles
import com.visorcraft.ghostgalleon.rom.SessionHandoff
import com.visorcraft.ghostgalleon.rom.SessionPolicy
import com.visorcraft.ghostgalleon.rom.SessionRing
import com.visorcraft.ghostgalleon.rom.SessionRingEntry
import com.visorcraft.ghostgalleon.rom.SessionSurface
import com.visorcraft.ghostgalleon.rom.WarmResumePolicy
import com.visorcraft.ghostgalleon.rom.clearInstalledPackageCache
import com.visorcraft.ghostgalleon.rom.isInstalled
import com.visorcraft.ghostgalleon.settings.DataMigrator
import com.visorcraft.ghostgalleon.settings.Settings
import com.visorcraft.ghostgalleon.settings.SettingsStore
import com.visorcraft.ghostgalleon.settings.SlotKey
import com.visorcraft.ghostgalleon.settings.ThemePack
import com.visorcraft.ghostgalleon.state.DeckState
import com.visorcraft.ghostgalleon.ui.BaseDeckActivity
import com.visorcraft.ghostgalleon.ui.CompanionActivity
import com.visorcraft.ghostgalleon.ui.ControllerLabActivity
import com.visorcraft.ghostgalleon.ui.settings.SettingsActivity
import com.visorcraft.ghostgalleon.display.currentDisplayId
import com.visorcraft.ghostgalleon.ui.DisplayRole
import com.visorcraft.ghostgalleon.ui.DualPaintPolicy
import com.visorcraft.ghostgalleon.ui.HostSurface
import com.visorcraft.ghostgalleon.ui.PlayHostPolicy
import com.visorcraft.ghostgalleon.ui.deck.CompanionPanel
import com.visorcraft.ghostgalleon.ui.deck.PickerItem
import com.visorcraft.ghostgalleon.ui.deck.PickerItems
import com.visorcraft.ghostgalleon.library.AppEntry
import com.visorcraft.ghostgalleon.library.AppLibrary
import com.visorcraft.ghostgalleon.library.LibraryBrowse
import com.visorcraft.ghostgalleon.library.PackageManagerAppsSource
import android.hardware.display.DisplayManager
import android.net.Uri
import android.provider.DocumentsContract
import android.util.Log
import androidx.documentfile.provider.DocumentFile
import com.visorcraft.ghostgalleon.rom.ArcadeTitles
import com.visorcraft.ghostgalleon.rom.FerryOffer
import com.visorcraft.ghostgalleon.rom.FerryRefuse
import com.visorcraft.ghostgalleon.rom.SaveDoc
import com.visorcraft.ghostgalleon.rom.SaveFerry
import com.visorcraft.ghostgalleon.rom.StoragePaths
import com.visorcraft.ghostgalleon.rom.RomIdentities
import com.visorcraft.ghostgalleon.rom.RomIdentity
import com.visorcraft.ghostgalleon.rom.RomIdentityStore
import com.visorcraft.ghostgalleon.rom.VitaSfo
import com.visorcraft.ghostgalleon.rom.VitaTitles
import com.visorcraft.ghostgalleon.rom.VitaVpk
import org.json.JSONObject
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.io.RandomAccessFile
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference

class GhostGalleonApp : Application() {

    lateinit var deckState: DeckState
        private set

    lateinit var settings: Settings
        private set

    /**
     * Last resolved display topology (SINGLE/DUAL roles + launch id).
     * Refreshed via [refreshDisplayConfig]; safe default until first probe.
     */
    @Volatile
    var displayConfig: ResolvedTopology = ResolvedTopology(
        mode = SurfaceMode.SINGLE,
        primaryDisplayId = 0,
        companionDisplayId = null,
        launchDisplayId = 0,
        allIds = listOf(0),
        reason = "uninitialized",
    )

    /** True while the device is upside down. Flat readings do not clear it. */
    @Volatile
    private var upsideDown: Boolean = false

    /**
     * Latest [Sensor.TYPE_DEVICE_ORIENTATION] value (0..3), the same sensor
     * the top panel follows. Null until the first reading.
     */
    @Volatile
    private var deviceOrientation: Int? = null

    private var displayRefreshQueued = false

    /** Secondary panel was seen stuck on the opposite landscape. */
    @Volatile
    private var mirrorLearned = false

    @Volatile
    private var lastMirrorKey: String? = null

    private val mirrorExecutor = Executors.newSingleThreadExecutor()

    /**
     * Combined upside-down bit: display rotation 180/270, or the listener
     * when the window manager has not turned yet. Read by
     * [com.visorcraft.ghostgalleon.sensor.OrientationController].
     */
    @Volatile
    var layoutReversed: Boolean = false
        private set

    private var displayRefreshDepth = 0

    private var lastDisplayRefreshUptimeMs: Long = 0L
    private var displayListenerRegistered = false

    val settingsStore: SettingsStore by lazy {
        SettingsStore(File(filesDir, "settings.json"))
    }

    /**
     * Probe displays, match profile, resolve topology, align DeckState.
     * Debounced when [debounce] is true (resume path).
     */
    fun refreshDisplayConfig(debounce: Boolean = false): ResolvedTopology {
        if (displayRefreshDepth > 0) {
            displayRefreshQueued = true
            return displayConfig
        }
        val now = android.os.SystemClock.uptimeMillis()
        if (debounce && now - lastDisplayRefreshUptimeMs < 500L) {
            return displayConfig
        }
        lastDisplayRefreshUptimeMs = now
        displayRefreshDepth++
        try {
            val readings = AndroidDisplayProbe.read(this)
            val profile = DeviceProfileCatalog.effective(settings.deviceProfileId, readings)
            val base = DisplayTopology.resolve(
                readings = readings,
                profile = profile,
                interactiveDisplayMode = settings.interactiveDisplayMode,
                userPinnedPrimaryId = settings.userPinnedPrimaryId,
            )
            // Match the lower panel to the top panel's actual rotation.
            // The listener must not disagree with a landscape the top is
            // already showing.
            val reversed = UpsideDownLayout.reversedNow(readings.rotation, deviceOrientation)
            Log.w(
                GG_ORIENT,
                "rot=${readings.rotation} sensor=$deviceOrientation reversed=$reversed",
            )
            val topo = UpsideDownLayout.apply(base, reversed)
            displayConfig = topo
            layoutReversed = reversed
            if (::deckState.isInitialized && topo.primaryDisplayId in topo.allIds) {
                deckState.setPrimaryDisplayId(topo.primaryDisplayId)
            }
            // Secondary panel has no orientation sensor. Pin it after the role
            // update so a rotation does not re-enter this method.
            liveDeckActivities().forEach { it.applyPanelOrientation() }
            mirrorSecondaryRotation(readings)
            return topo
        } finally {
            displayRefreshDepth--
            if (displayRefreshDepth == 0 && displayRefreshQueued) {
                displayRefreshQueued = false
                mainHandler.post { refreshDisplayConfig() }
            }
        }
    }

    /**
     * Topology-aware swap + sticky pin so Auto refresh does not undo it.
     * @return true when a dual-display swap occurred; false on single-display
     * (honest no-op — callers may toast).
     */
    fun swapInteractiveDisplay(): Boolean {
        val oriented = refreshDisplayConfig()
        if (oriented.mode != SurfaceMode.DUAL) return false
        val other = oriented.allIds.firstOrNull { it != deckState.primaryDisplayId }
            ?: return false
        val reversed = UpsideDownLayout.reversedNow(
            AndroidDisplayProbe.read(this).rotation,
            deviceOrientation,
        )
        // The stored pin is the upright assignment. While upside down the
        // visible primary is that pin swapped, so pinning the current visible
        // primary makes the next upside-down pass show the other panel.
        val uprightPin = if (reversed) deckState.primaryDisplayId else other
        settings = settings.copy(userPinnedPrimaryId = uprightPin)
        scheduleSettingsSave(settings)
        refreshDisplayConfig()
        return true
    }

    /**
     * Lock sensorless secondary panels to the top panel's device-orientation
     * sensor. One X Sugar always. Other devices only after the secondary
     * panel is seen stuck on the opposite landscape.
     */
    private fun mirrorSecondaryRotation(readings: DisplayReadings) {
        val primary = SecondaryRotationMirror.target(deviceOrientation) ?: return
        val profile = DeviceProfileCatalog.effective(settings.deviceProfileId, readings)
        val quirk = SecondaryRotationMirror.QUIRK in profile.quirks
        val dm = getSystemService(android.hardware.display.DisplayManager::class.java) ?: return
        val secondary = readings.displays
            .filter { !it.isPrivate && !it.isDefault && it.widthPx > 0 }
            .map { info ->
                info.id to (dm.getDisplay(info.id)?.rotation ?: UpsideDownLayout.ROTATION_0)
            }
        if (!quirk && !mirrorLearned &&
            secondary.any { (_, rotation) ->
                SecondaryRotationMirror.oppositeLandscape(primary, rotation)
            }
        ) {
            mirrorLearned = true
        }
        val ids = SecondaryRotationMirror.displayIds(
            quirk = quirk,
            learned = mirrorLearned,
            primaryRotation = primary,
            secondary = secondary,
        )
        if (ids.isEmpty()) return
        val key = "$primary:${ids.joinToString(",")}"
        if (key == lastMirrorKey) return
        lastMirrorKey = key
        mirrorExecutor.execute {
            for (id in ids) {
                val result = DisplayUserRotation.lock(id, primary)
                Log.w(GG_ORIENT, "mirror display=$id rotation=$primary $result")
            }
        }
    }

    private fun registerDisplayListener() {
        if (displayListenerRegistered) return
        displayListenerRegistered = true
        val dm = getSystemService(DisplayManager::class.java) ?: return
        dm.registerDisplayListener(object : DisplayManager.DisplayListener {
            override fun onDisplayAdded(displayId: Int) {
                Handler(Looper.getMainLooper()).post { refreshDisplayConfig() }
            }
            override fun onDisplayRemoved(displayId: Int) {
                Handler(Looper.getMainLooper()).post { refreshDisplayConfig() }
            }
            override fun onDisplayChanged(displayId: Int) {
                Handler(Looper.getMainLooper()).post { refreshDisplayConfig() }
            }
        }, Handler(Looper.getMainLooper()))
    }

    /**
     * [Sensor.TYPE_HINGE_ANGLE] is 36 on API 30+. Missing sensor stays
     * [DevicePosture.UNKNOWN]. No DeviceStateManager OEM ids in v1.
     */
    private fun registerUpsideDownListener() {
        val sm = getSystemService(SensorManager::class.java)
        // Same sensor WindowOrientationListener uses for the top panel.
        val device = sm?.getDefaultSensor(TYPE_DEVICE_ORIENTATION)
            ?: sm?.getSensorList(TYPE_DEVICE_ORIENTATION)?.firstOrNull()
        if (sm != null && device != null) {
            sm.registerListener(object : SensorEventListener {
                override fun onSensorChanged(event: SensorEvent) {
                    val value = event.values.firstOrNull()?.toInt() ?: return
                    if (value !in 0..3 || value == deviceOrientation) return
                    deviceOrientation = value
                    upsideDown = UpsideDownLayout.reversed(value)
                    refreshDisplayConfig()
                }
                override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
            }, device, SensorManager.SENSOR_DELAY_NORMAL, mainHandler)
            return
        }
        val listener = object : OrientationEventListener(this) {
            override fun onOrientationChanged(orientation: Int) {
                val reversed = UpsideDownLayout.reversedFromDegrees(orientation) ?: return
                if (reversed == upsideDown) return
                upsideDown = reversed
                mainHandler.post { refreshDisplayConfig() }
            }
        }
        if (listener.canDetectOrientation()) listener.enable()
    }

    private fun registerHingeSensor() {
        val sm = getSystemService(SensorManager::class.java) ?: return
        val hinge = sm.getDefaultSensor(TYPE_HINGE_ANGLE) ?: return
        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                val deg = event.values.firstOrNull() ?: return
                onHingeDegrees(deg)
            }
            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }
        // Buckets are CLOSED/TABLETOP/BOOK/FLAT — 5 Hz is enough.
        sm.registerListener(listener, hinge, SensorManager.SENSOR_DELAY_NORMAL, mainHandler)
    }

    private fun onHingeDegrees(deg: Float) {
        applyDevicePosture(PosturePolicy.fromSensors(deg, null))
    }

    private fun applyDevicePosture(posture: DevicePosture) {
        val previous = devicePosture
        if (posture == previous) return
        devicePosture = posture
        val surface = sessionSurface
        val sessionOwns = DualPaintPolicy.sessionOwnsCompanionDisplay(
            surface?.policy,
            surface?.greedy == true,
        )
        val keepRa = surface != null &&
            settings.raNetworkCommands &&
            SessionHandoff.isRaPlayer(surface.playerId, surface.packageName)
        val effect = PosturePolicy.effect(
            posture,
            previous,
            dualMode = displayConfig.mode == SurfaceMode.DUAL,
            sessionOwnsCompanion = sessionOwns,
            keepRaPlaying = keepRa,
            suggestYieldEnabled = settings.postureSuggestYield,
            postureAware = settings.postureAware,
        )
        Log.i("GGPosture", "posture=$posture effect=$effect")
        // FLAT→CLOSED returns PAUSE, not HIDE. Hide unless this edge is SHOW.
        postureYieldChipVisible =
            posture == DevicePosture.FLAT && effect == PostureEffect.SHOW_YIELD_CHIP
        refreshPostureChip()
        if (effect == PostureEffect.PAUSE_IF_PLAYING) {
            enqueuePosturePause()
        }
    }

    /** Yield already owns both screens — do not pause via this path. */
    private fun enqueuePosturePause() {
        val surface = sessionSurface ?: return
        if (DualPaintPolicy.sessionOwnsCompanionDisplay(surface.policy, surface.greedy)) {
            return
        }
        val port = settings.raNetworkCmdPort
        enqueueRaUdp(
            work = { client ->
                if (client.status(port) == RaStatus.PLAYING) client.pauseToggle(port)
            },
            onMain = {},
        )
    }

    fun dismissPostureYieldChip() {
        if (!postureYieldChipVisible) return
        postureYieldChipVisible = false
        refreshPostureChip()
    }

    fun refreshPostureChip() {
        liveDeckActivities().forEach { deck ->
            CompanionPanel.applyPostureChip(deck.window?.decorView, this)
        }
    }

    val romLibrary: RomLibrary by lazy {
        RomLibrary(File(filesDir, "rom_library.json"))
    }

    val romIdentityStore: RomIdentityStore by lazy {
        RomIdentityStore(File(filesDir, "rom_identity.json"))
    }

    val platformPackStore: PlatformPackStore by lazy {
        PlatformPackStore(File(filesDir, "platform_pack.json"))
    }

    val artCache: com.visorcraft.ghostgalleon.art.ArtCache by lazy {
        com.visorcraft.ghostgalleon.art.ArtCache(File(filesDir, "art"))
    }

    private val ambientEngineLock = Any()
    @Volatile
    private var _ambientEngine: AmbientEngine? = null
    private val bootChimeGate = BootChimeGate()
    private val videoPreviewAudioTracker = VideoPreviewAudioTracker()

    /** True while at least one Companion hero video preview is actively playing unmuted audio. */
    val isVideoPreviewUnmutedActive: Boolean
        get() = videoPreviewAudioTracker.isActive

    /**
     * App-scoped streaming ambient soundscape engine (`AudioTrack`, polite audio focus,
     * off-UI daemon thread). Survives `CompanionActivity` absorb/redirect/churn cleanly.
     */
    val ambientEngine: AmbientEngine
        get() = _ambientEngine ?: synchronized(ambientEngineLock) {
            _ambientEngine ?: AmbientEngine(
                context = this,
                configProvider = { buildAmbientConfig() },
            ).also { _ambientEngine = it }
        }

    /**
     * App-scoped UI/system SFX runtime (`SoundPool`, off-UI synthesis/load, never steals
     * audio focus). Survives `CompanionActivity` absorb/redirect/churn cleanly.
     */
    val soundEngine: SoundEngine by lazy {
        SoundEngine(
            context = this,
            configProvider = {
                if (::settings.isInitialized) {
                    val s = settings
                    SoundEngineConfig(
                        soundEnabled = s.soundEnabled,
                        sfxVolumePercent = s.sfxVolume,
                        soundPackId = SoundPackId.fromId(s.soundPack),
                        themePackId = s.themePackId,
                        respectRinger = s.audioRespectRinger,
                        respectMusic = s.audioRespectMusic,
                        bootChimeEnabled = s.bootChimeEnabled,
                        achievementChimeEnabled = s.raAchievementChime,
                        videoPreviewUnmuted = isVideoPreviewUnmutedActive,
                        customSoundPackUri = s.customSoundPackUri,
                    )
                } else {
                    SoundEngineConfig(themePackId = ThemePack.GHOST.id)
                }
            },
            runtimeStateProvider = {
                SoundRuntimeState(
                    activeAppActivityCount = activeAppActivityCount,
                    hasKeepSession = isKeepSessionActive,
                    screenOff = isDeviceScreenOff,
                )
            },
            isOwnAmbientPlaying = { _ambientEngine?.isPlaying == true },
        )
    }

    /**
     * Play a UI/system SFX cue via [soundEngine]. Non-blocking, focus-safe, and enforces
     * Companion Play-HUD quiet etiquette during active KEEP sessions (suppressing navigation
     * chatter while preserving intentional Play-HUD actions and `RA_ACHIEVEMENT` fanfare).
     */
    fun playSfx(
        cue: SoundCue,
        pan: Float = 0f,
        repeatStreak: Int = 0,
        pitchMul: Float = 1f,
        volumeMul: Float = 1f,
    ) {
        val effectiveCue = AudioHapticCohesion.resolveForPlayHud(
            cue = cue,
            keepSessionActive = isKeepSessionActive,
            playHudQuiet = true,
        ) ?: return
        soundEngine.play(
            cue = effectiveCue,
            pan = pan,
            repeatStreak = repeatStreak,
            pitchMul = pitchMul,
            volumeMul = volumeMul,
        )
    }

    /**
     * Process-once cold-start boot chime trigger. Invoked strictly from `MainActivity`'s
     * first real painted frame (never from `CompanionActivity` churn or cold-start hold view).
     */
    fun tryPlayBootChimeOnce(isMainActivity: Boolean): Boolean {
        val s = if (::settings.isInitialized) settings else return false
        val claimed = bootChimeGate.tryClaim(
            isMainActivity = isMainActivity,
            soundEnabled = s.soundEnabled,
            bootChimeEnabled = s.bootChimeEnabled,
            hasKeepSession = isKeepSessionActive,
            screenOff = isDeviceScreenOff,
            activeAppActivityCount = activeAppActivityCount,
        )
        if (!claimed) return false
        return soundEngine.requestBootChime()
    }

    /**
     * Resolves the calibrated opt-in video preview stereo gain (`0f` when disabled or suppressed
     * by ringer mode, external user music, active KEEP session, screen-off, or background state).
     * Masks our own [ambientEngine] and active video previews when probing `AudioManager.isMusicActive`.
     */
    fun resolveVideoPreviewTargetGain(): Float {
        val s = if (::settings.isInitialized) settings else return 0f
        if (!s.soundEnabled || !s.videoPreviewAudio || s.sfxVolume <= 0) return 0f
        if (activeAppActivityCount <= 0 || isDeviceScreenOff || isKeepSessionActive) return 0f

        val am = runCatching {
            getSystemService(android.media.AudioManager::class.java)
        }.getOrNull()
        val ringerState = if (s.audioRespectRinger && am != null) {
            val raw = runCatching { am.ringerMode }
                .getOrDefault(SoundEngineLogic.ANDROID_RINGER_MODE_NORMAL)
            SoundEngineLogic.mapRingerMode(raw)
        } else {
            AudioPolicy.RingerState.NORMAL
        }
        val externalMusicActive = if (s.audioRespectMusic && am != null) {
            val sysMusic = runCatching { am.isMusicActive }.getOrDefault(false)
            AudioLifecycleEvents.isExternalMusicActiveForVideoPreview(
                systemMusicActive = sysMusic,
                ownAmbientPlaying = _ambientEngine?.isPlaying == true,
                ownVideoPreviewUnmuted = isVideoPreviewUnmutedActive,
            )
        } else {
            false
        }

        return AudioLifecycleEvents.videoPreviewTargetGain(
            soundEnabled = s.soundEnabled,
            videoPreviewAudio = s.videoPreviewAudio,
            sfxVolumePercent = s.sfxVolume,
            activeAppActivityCount = activeAppActivityCount,
            screenOff = isDeviceScreenOff,
            hasKeepSession = isKeepSessionActive,
            respectRinger = s.audioRespectRinger,
            ringerState = ringerState,
            respectMusic = s.audioRespectMusic,
            externalMusicActive = externalMusicActive,
        )
    }

    /**
     * Reference-counted notification from [CompanionPanel] when an opt-in unmuted hero video
     * preview starts (`true`) or stops/detaches (`false`). Smoothly fades out [ambientEngine]
     * while active and restores it when the last unmuted preview ends.
     */
    fun setVideoPreviewUnmutedActive(active: Boolean) {
        val edgeChanged = if (active) {
            videoPreviewAudioTracker.acquire()
        } else {
            videoPreviewAudioTracker.release()
        }
        if (edgeChanged) {
            syncAmbientEngine()
        }
    }

    /** Synchronizes [ambientEngine] with live settings, foreground, sleep, KEEP, and video state. */
    fun syncAmbientEngine() {
        val cfg = buildAmbientConfig()
        val existing = _ambientEngine
        if (existing == null && (!cfg.enabled || !cfg.soundEnabled)) return
        val engine = existing ?: ambientEngine
        engine.sync(cfg, buildAmbientRuntimeState())
    }

    private fun buildAmbientConfig(): AmbientConfig = if (::settings.isInitialized) {
        val s = settings
        AmbientConfig(
            enabled = s.ambientEnabled,
            soundPackId = SoundPackId.fromId(s.soundPack),
            themePackId = s.themePackId,
            volumePercent = s.ambientVolume,
            respectMusic = s.audioRespectMusic,
            respectRinger = s.audioRespectRinger,
            soundEnabled = s.soundEnabled,
        )
    } else {
        AmbientConfig(themePackId = ThemePack.GHOST.id)
    }

    private fun buildAmbientRuntimeState(): AmbientRuntimeState = AmbientRuntimeState(
        activeAppActivityCount = activeAppActivityCount,
        hasKeepSession = isKeepSessionActive,
        screenOff = isDeviceScreenOff,
        videoPreviewUnmuted = isVideoPreviewUnmutedActive,
    )

    // App-scoped owner of the SteamGridDB batch scrape: a multi-thousand-ROM
    // job must survive the settings screen that started it. The executor and
    // cooperative cancel semantics stay in SgdbScraper; only the lifecycle
    // moved here. If the process dies the job dies with it - a re-run
    // resumes where cached art left off.
    val scrapeJob: ScrapeJob by lazy {
        ScrapeJob {
            SgdbScraper(
                artCache,
                HttpSgdbTransport(),
                skipMiss = { rom ->
                    val q = com.visorcraft.ghostgalleon.art.Sgdb.normalizeName(rom.name)
                    com.visorcraft.ghostgalleon.art.SgdbMissCache.shouldSkip(
                        sgdbMisses[rom.id],
                        q,
                        System.currentTimeMillis(),
                    )
                },
                onMiss = { id, query -> noteSgdbMiss(id, query) },
            )
        }.also { job ->
            job.addListener(object : ScrapeJob.Listener {
                override fun onProgress(done: Int, total: Int) {}
                override fun onFinished(summary: SgdbScraper.Summary) {
                    sgdbMissDebouncer.flushAsync()
                }
            })
        }
    }

    private val sgdbMissLock = Any()

    @Volatile
    private var sgdbMisses: Map<String, com.visorcraft.ghostgalleon.art.SgdbMissCache.Miss> =
        emptyMap()

    private val sgdbMissDebouncer by lazy {
        com.visorcraft.ghostgalleon.art.SgdbMissCache.Debouncer(
            debounceMs = com.visorcraft.ghostgalleon.art.SgdbMissCache.PERSIST_DEBOUNCE_MS,
            scheduleDelayed = { delayMs, runnable -> mainHandler.postDelayed(runnable, delayMs) },
            cancelDelayed = { runnable -> mainHandler.removeCallbacks(runnable) },
            dispatchIo = { runnable -> SETTINGS_IO.execute(runnable) },
            writeAction = { persistSgdbMissesNow() },
        )
    }

    private fun noteSgdbMiss(romId: String, query: String) {
        synchronized(sgdbMissLock) {
            sgdbMisses = com.visorcraft.ghostgalleon.art.SgdbMissCache.record(
                sgdbMisses, romId, query, System.currentTimeMillis(),
            )
        }
        sgdbMissDebouncer.markDirty()
    }

    private fun loadSgdbMissFile() {
        val file = File(filesDir, "sgdb_miss.json")
        if (!file.isFile) return
        runCatching {
            val root = JSONObject(file.readText())
            val next = mutableMapOf<String, com.visorcraft.ghostgalleon.art.SgdbMissCache.Miss>()
            val keys = root.keys()
            while (keys.hasNext()) {
                val id = keys.next()
                val o = root.optJSONObject(id) ?: continue
                val query = o.optString("query", "")
                val at = o.optLong("atMs", 0L)
                if (query.isNotBlank() && at > 0L) {
                    next[id] = com.visorcraft.ghostgalleon.art.SgdbMissCache.Miss(id, query, at)
                }
            }
            val pruned = com.visorcraft.ghostgalleon.art.SgdbMissCache.prune(
                next,
                System.currentTimeMillis(),
            )
            synchronized(sgdbMissLock) {
                if (sgdbMisses.isEmpty()) {
                    sgdbMisses = pruned
                } else {
                    val merged = HashMap<String, com.visorcraft.ghostgalleon.art.SgdbMissCache.Miss>(
                        pruned.size + sgdbMisses.size,
                    )
                    merged.putAll(pruned)
                    merged.putAll(sgdbMisses) // live writes win over cold-start disk load
                    sgdbMisses = merged
                }
            }
        }
    }

    private fun loadSgdbPicksFile() {
        val file = File(filesDir, "sgdb_picks.json")
        if (!file.isFile) return
        runCatching {
            val root = JSONObject(file.readText())
            val keys = root.keys()
            while (keys.hasNext()) {
                val id = keys.next()
                val gameId = root.optLong(id, 0L)
                // putIfAbsent so any live pick made before disk load completes is preserved.
                if (gameId > 0L) com.visorcraft.ghostgalleon.art.Sgdb.pickedGameIds.putIfAbsent(id, gameId)
            }
        }
    }

    private val arcadeTitlesLock = Any()
    @Volatile
    private var bundledArcadeTitlesLoaded: Boolean = false

    private fun ensureBundledArcadeTitlesLoaded() {
        if (bundledArcadeTitlesLoaded) return
        synchronized(arcadeTitlesLock) {
            if (bundledArcadeTitlesLoaded) return
            loadBundledArcadeTitles()
            bundledArcadeTitlesLoaded = true
        }
    }

    private fun loadBundledArcadeTitles() {
        runCatching {
            assets.open("arcade_titles.tsv.gz").use {
                com.visorcraft.ghostgalleon.rom.ArcadeTitles.loadBundledGzip(it)
            }
        }
    }

    private fun arcadeDatFile() = File(filesDir, "arcade_dat.json")

    private fun loadArcadeDatOverlay() {
        val file = arcadeDatFile()
        if (!file.isFile) return
        runCatching {
            val root = JSONObject(file.readText())
            val map = mutableMapOf<String, String>()
            val keys = root.keys()
            while (keys.hasNext()) {
                val id = keys.next()
                val title = root.optString(id, "")
                if (title.isNotBlank()) map[id] = title
            }
            com.visorcraft.ghostgalleon.rom.ArcadeTitles.installOverlay(map)
        }
    }

    fun importArcadeDat(xml: String): Int {
        ensureBundledArcadeTitlesLoaded()
        val parsed = com.visorcraft.ghostgalleon.rom.ArcadeDat.parse(xml)
        com.visorcraft.ghostgalleon.rom.ArcadeTitles.installOverlay(parsed)
        runCatching {
            val root = JSONObject()
            parsed.forEach { (k, v) -> root.put(k, v) }
            arcadeDatFile().writeText(root.toString())
        }
        rematchArcadeLibrary(onlyFallbackNames = false)
        return parsed.size
    }

    fun clearArcadeDat() {
        ensureBundledArcadeTitlesLoaded()
        com.visorcraft.ghostgalleon.rom.ArcadeTitles.installOverlay(emptyMap())
        arcadeDatFile().delete()
        rematchArcadeLibrary(onlyFallbackNames = false)
    }

    private fun rematchArcadeLibrary(onlyFallbackNames: Boolean = false) {
        val current = if (romEntries.isEmpty()) romLibrary.load() else romEntries
        val next = com.visorcraft.ghostgalleon.rom.ArcadeTitles.relabel(
            current,
            onlyFallbackNames = onlyFallbackNames,
        )
        if (next !== current) {
            romLibrary.save(next)
            publishRomEntries(next)
        }
    }

    /** Catalog parse + rematch after first paint. Publish only if names move. */
    private fun rematchArcadeLibraryOffPaint() {
        val current = romEntries
        val next = com.visorcraft.ghostgalleon.rom.ArcadeTitles.relabel(
            current,
            onlyFallbackNames = true,
        )
        if (next === current) return
        romLibrary.save(next)
        mainHandler.post {
            if (romEntries === current) publishRomEntries(next)
        }
    }

    fun arcadeDatCount(): Int =
        com.visorcraft.ghostgalleon.rom.ArcadeTitles.overlayCount()

    fun maybeSealHomeWallpaper() {
        val flag = File(filesDir, "home_wallpaper_sealed")
        if (flag.isFile) return
        if (com.visorcraft.ghostgalleon.ui.deck.HomeWallpaper.seal(this)) {
            runCatching { flag.writeText("1") }
        }
    }

    fun persistSgdbPicks() {
        SETTINGS_IO.execute {
            runCatching {
                val root = JSONObject()
                com.visorcraft.ghostgalleon.art.Sgdb.pickedGameIds.forEach { (id, gameId) ->
                    root.put(id, gameId)
                }
                File(filesDir, "sgdb_picks.json").writeText(root.toString())
            }
        }
    }

    private fun persistSgdbMissesNow() {
        val snapshot = synchronized(sgdbMissLock) { sgdbMisses }
        runCatching {
            com.visorcraft.ghostgalleon.art.SgdbMissCache.writeAtomic(
                File(filesDir, "sgdb_miss.json"),
                snapshot,
            )
        }
    }

    private class BrowseChipCacheEntry(
        val romsRef: List<RomEntry>,
        val key: com.visorcraft.ghostgalleon.library.LibraryBrowse.BrowseChipCacheKey,
        val snapshot: com.visorcraft.ghostgalleon.library.LibraryBrowse.BrowseChipSnapshot,
    )

    @Volatile
    private var browseChipCache: BrowseChipCacheEntry? = null

    fun browseChipSnapshot(
        roms: List<RomEntry>,
        settings: Settings,
        nowMs: Long,
    ): com.visorcraft.ghostgalleon.library.LibraryBrowse.BrowseChipSnapshot {
        val launchableOnly = settings.browseChrome.launchableOnly
        val launchableIds = launchablePlatformIds(launchableOnly)
        val key = com.visorcraft.ghostgalleon.library.LibraryBrowse.BrowseChipCacheKey(
            contentEpoch = contentEpoch,
            romCount = roms.size,
            launchableOnly = launchableOnly,
            launchablePlatformIds = launchableIds,
            lastLaunchedMs = settings.lastLaunchedMs,
            playtimeMs = settings.playtimeMs,
            hiddenRomIds = settings.hiddenRomIds,
            favorites = settings.favorites,
            collections = settings.collections,
            romNames = settings.romNames,
            customNames = settings.customNames,
            nowMinuteBucket = nowMs / 60_000L,
        )
        browseChipCache?.let { cached ->
            if (cached.romsRef === roms && cached.key == key) return cached.snapshot
        }
        val snap = com.visorcraft.ghostgalleon.library.LibraryBrowse.browseChipSnapshot(
            roms = roms,
            lastLaunchedMs = settings.lastLaunchedMs,
            playtimeMs = settings.playtimeMs,
            hiddenRomIds = settings.hiddenRomIds,
            nowMs = nowMs,
            launchablePlatformIds = launchableIds,
        )
        browseChipCache = BrowseChipCacheEntry(roms, key, snap)
        return snap
    }

    fun invalidateBrowseChipCache() {
        browseChipCache = null
    }

    // In-memory snapshot of the persisted ROM index, read by every deck.
    // Loaded once off the UI thread at boot (a full card index is thousands
    // of entries - JSON parse must not block first render); rescans publish
    // fresh snapshots via publishRomEntries().
    @Volatile
    var romEntries: List<RomEntry> = emptyList()
        private set

    /** O(1) ROM lookup by id; rebuilt with [romEntries]. */
    @Volatile
    var romById: Map<String, RomEntry> = emptyMap()
        private set

    /**
     * Content fingerprints beside [romEntries]. Filled on [ROM_IO] after
     * the path index is ready; never blocks first paint.
     */
    @Volatile
    var romIdentities: Map<String, RomIdentity> = emptyMap()
        private set

    // Honest open session (pause while launcher focused / device asleep).
    // Exposed for Now Playing companion UI.
    @Volatile
    var openSession: OpenSession? = null
        private set

    /**
     * Resumable session keys strictly backed by a live [sessionSurface], so
     * stopped, backed-out, or ended apps are never offered as "Resume <title>".
     */
    fun resumableSessionKeys(excludeKey: String? = null): List<String> =
        com.visorcraft.ghostgalleon.rom.SessionEndPolicy.resumableKeys(
            activeSurfaceKey = sessionSurface?.key,
            excludeKey = excludeKey,
        )

    fun hasResumableSession(excludeKey: String? = null): Boolean =
        resumableSessionKeys(excludeKey).isNotEmpty()

    // Process-only session surface beside playtime. Policy/player record;
    // OpenSession stays playtime-only.
    @Volatile
    var sessionSurface: SessionSurface? = null
        private set

    // Process-only KEEP play HUD chrome. Expanded shows the actions row.
    var playHudExpanded: Boolean = true

    // Process-only hinge bucket. Missing sensor stays UNKNOWN.
    var devicePosture: DevicePosture = DevicePosture.UNKNOWN
        private set

    // In-place FLAT chip. Never a session policy write.
    var postureYieldChipVisible: Boolean = false
        private set

    // Process-only RAM lens catalog (bundled assets + optional SAF pack).
    @Volatile
    var lenses: List<LensSpec> = emptyList()
        private set

    // Process-only: lenses that failed 3 times this process (no Settings write).
    @Volatile
    var lensDisabledThisProcess: Set<String> = emptySet()
        private set

    private val lensFailCounts = HashMap<String, Int>()

    /** True once [id] reaches 3 consecutive failures this process. */
    fun noteLensFailure(id: String): Boolean {
        if (id.isEmpty() || id in lensDisabledThisProcess) return true
        val n = (lensFailCounts[id] ?: 0) + 1
        lensFailCounts[id] = n
        if (n < 3) return false
        lensDisabledThisProcess = lensDisabledThisProcess + id
        return true
    }

    fun noteLensSuccess(id: String) {
        if (id.isEmpty()) return
        lensFailCounts.remove(id)
    }

    /**
     * Load bundled assets/lenses JSON plus optional [Settings.ramLensPackUri]
     * on a background thread. Invalid JSON is ignored. Does not notify decks.
     */
    fun reloadLenses() {
        if (!LensCatalog.shouldLoad(settings.ramLensesEnabled, settings.ramLensPackUri)) {
            lenses = emptyList()
            return
        }
        ROM_IO.execute {
            val loaded = ArrayList<LensSpec>()
            val names = runCatching {
                assets.list("lenses")?.filter { it.endsWith(".json", ignoreCase = true) }
            }.getOrNull().orEmpty()
            for (name in names) {
                val text = runCatching {
                    assets.open("lenses/$name").bufferedReader().use { it.readText() }
                }.getOrNull() ?: continue
                loaded.addAll(LensCatalog.parse(text))
            }
            val packUri = settings.ramLensPackUri
            if (!packUri.isNullOrBlank()) {
                val text = runCatching {
                    contentResolver.openInputStream(Uri.parse(packUri))
                        ?.bufferedReader()
                        ?.use { it.readText() }
                }.getOrNull()
                if (text != null) loaded.addAll(LensCatalog.parse(text))
            }
            lenses = loaded
        }
    }

    // Process-only pad owner flip (GAME ↔ HOST). Not persisted.
    var hostClaimed: Boolean = false
        private set

    // Process-only play-host chrome. Not persisted.
    var hostSurface: HostSurface = HostSurface.HUD

    // Process-only cinema ring. Not persisted.
    var cinemaFrames: List<CinemaFrame> = emptyList()
    var cinemaLastSlot: Int? = null
        set(value) {
            field = value
            if (value != null) {
                warmLastCinemaSlot = value
                (sessionSurface?.key ?: openSession?.key)?.let { warmCinemaKey = it }
            }
        }
    var cinemaLastCaptureMs: Long = 0L
    var cinemaPinnedSlot: Int? = null
        set(value) {
            field = value
            if (value != null) {
                warmCinemaPinnedSlot = value
                (sessionSurface?.key ?: openSession?.key)?.let { warmCinemaKey = it }
            }
        }

    // Process-only warm Continue. Survives cinema-ring clear. Not persisted.
    var warmLastProbeMs: Long = -WarmResumePolicy.PROBE_GAP_MS
        private set
    private var lastLaunchReason: LaunchReason = LaunchReason.OTHER
    private var pendingWarmSlot: Int? = null
    private var warmCinemaKey: String? = null
    private var warmCinemaPinnedSlot: Int? = null
    private var warmLastCinemaSlot: Int? = null
    private var lastUserSlotKey: String? = null
    private var lastUserSlot: Int? = null
    private var pendingWarmLoadKey: String? = null
    private var pendingWarmLoadSlot: Int? = null
    private val warmLoadRunnable = Runnable { runPendingWarmLoad() }

    // Process-only achievement theater. Not persisted.
    var theaterSnap: RaTheaterSnap? = null
    var theaterLastPollMs: Long = 0L
    var theaterAttempted: Set<String> = emptySet()
    var theaterRomId: String? = null
    var theaterTickerTitle: String? = null
    var theaterTickerId: Int? = null
    var theaterTickerUntilMs: Long = 0L

    fun claimHost() {
        hostClaimed = true
    }

    fun releaseHost() {
        hostClaimed = false
    }

    // True while optional InputAssistService is bound by the system.
    @Volatile
    var inputAssistConnected: Boolean = false

    // Bound assist instance for launch-display pointer inject (null when unbound).
    @Volatile
    var inputAssistService: InputAssistService? = null

    /**
     * Absolute pointer on the session launch display via assist gestures.
     * No-ops unless assist is connected, [InputAssistPolicy.mayInjectPointer]
     * is true, display-targeted gestures exist, and the session does not own
     * the companion display. Never targets the play-host display.
     */
    fun injectLaunchPointer(normX: Float, normY: Float, down: Boolean) {
        if (!InputAssistService.supportsDisplayGesture()) return
        val service = inputAssistService ?: return
        if (!inputAssistConnected) return
        val surface = sessionSurface ?: return
        val sessionOwns = DualPaintPolicy.sessionOwnsCompanionDisplay(
            surface.policy,
            surface.greedy,
        )
        if (sessionOwns) return
        val launchId = surface.launchDisplayId ?: return
        val dual = displayConfig.mode == SurfaceMode.DUAL
        val hostId = displayConfig.allIds.firstOrNull { it != launchId }
        val allowed = PlayHostPolicy.playHostAllowed(
            dualMode = dual,
            policy = surface.policy,
            greedy = surface.greedy,
            hostDisplayId = hostId,
            launchDisplayId = launchId,
        )
        if (!InputAssistPolicy.mayInjectPointer(
                assistConnected = true,
                playHostAllowed = allowed,
                sessionOwnsCompanion = false,
                playerId = surface.playerId,
            )
        ) return
        service.injectOnLaunchDisplay(normX, normY, down, launchId)
    }

    /**
     * Calibrated second-seat tap/hold on the session launch display.
     * Does not claim HOST. No-ops unless [InputAssistPolicy.mayInjectSeat]
     * and display-targeted gestures exist. Never targets the play host.
     */
    fun injectSeat(id: String, down: Boolean) {
        if (!InputAssistService.supportsDisplayGesture()) return
        val service = inputAssistService ?: return
        if (!inputAssistConnected) return
        val surface = sessionSurface ?: return
        val sessionOwns = DualPaintPolicy.sessionOwnsCompanionDisplay(
            surface.policy,
            surface.greedy,
        )
        if (sessionOwns) return
        val launchId = surface.launchDisplayId ?: return
        val dual = displayConfig.mode == SurfaceMode.DUAL
        val hostId = displayConfig.allIds.firstOrNull { it != launchId }
        val allowed = PlayHostPolicy.playHostAllowed(
            dualMode = dual,
            policy = surface.policy,
            greedy = surface.greedy,
            hostDisplayId = hostId,
            launchDisplayId = launchId,
        )
        if (!InputAssistPolicy.mayInjectSeat(
                assistConnected = true,
                playHostAllowed = allowed,
                sessionOwnsCompanion = false,
                playerIsRa = SessionHandoff.isRaPlayer(surface.playerId, surface.packageName),
                seatEnabled = settings.raSecondSeat,
            )
        ) return
        val anchor = SecondSeatPolicy.anchorsOrDefault(settings.raSeatAnchors)
            .firstOrNull { it.id == id }
            ?: return
        val size = service.launchDisplaySize(launchId) ?: return
        val (x, y) = SecondSeatPolicy.point(anchor, size.first, size.second)
        service.injectSeatTap(x, y, down, launchId)
    }

    /** In-place seat hint/cluster after assist bind or unbind. */
    fun refreshSeatChrome() {
        liveDeckActivities().forEach { deck ->
            CompanionPanel.applySeatChrome(deck.window?.decorView, this)
        }
    }

    // Process-only RetroArch UDP client. Transport stays out of RaCommand.kt.
    @Volatile
    var raCommandClient: RaCommandClient? = null
        private set
    private val raUdpOutstanding = AtomicBoolean(false)
    private val raUdpWorker = Executors.newSingleThreadExecutor { r ->
        Thread(r, "ra-udp").apply { isDaemon = true }
    }

    fun ensureRaCommandClient(): RaCommandClient {
        raCommandClient?.let { return it }
        synchronized(this) {
            raCommandClient?.let { return it }
            return RaCommandClient(RaUdpTransport()) {
                android.os.SystemClock.elapsedRealtime()
            }.also { raCommandClient = it }
        }
    }

    /**
     * Run RetroArch UDP on the dedicated worker. Drops if a datagram is
     * already in flight so Companion never queues overlapping bind/receive.
     * [onMain] always posts; it must only mutate views.
     */
    fun enqueueRaUdp(work: (RaCommandClient) -> Unit, onMain: () -> Unit): Boolean {
        if (!raUdpOutstanding.compareAndSet(false, true)) return false
        val client = ensureRaCommandClient()
        raUdpWorker.execute {
            try {
                work(client)
            } finally {
                mainHandler.post {
                    try {
                        onMain()
                    } finally {
                        raUdpOutstanding.set(false)
                    }
                }
            }
        }
        return true
    }

    // Optional RetroAchievements progress by ROM id (filled by network fetch).
    private val raCacheLock = Any()
    private var raCacheLoaded = false
    private val raClearedBeforeLoad = HashSet<String>()

    @Volatile
    private var raProgressByRomId: Map<String, com.visorcraft.ghostgalleon.library.RaProgress> =
        emptyMap()

    /** Cached RA progress for a ROM, or null when unknown / not fetched. */
    fun raProgressFor(romId: String): com.visorcraft.ghostgalleon.library.RaProgress? =
        raProgressByRomId[romId]

    fun putRaProgress(romId: String, progress: RaProgress) {
        val id = romId.trim()
        if (id.isEmpty()) return
        val shouldNotify = synchronized(raCacheLock) {
            val prev = raProgressByRomId[id]
            // Pure gate: no SETTINGS full-rebuild notify (black-screen thrash).
            when (RaProgressGate.notifyAfterStore(prev, progress)) {
                RaProgressGate.NotifyKind.NONE -> false
                RaProgressGate.NotifyKind.SELECTION_ONLY -> {
                    if (!raCacheLoaded) raClearedBeforeLoad.remove(id)
                    raProgressByRomId = raProgressByRomId + (id to progress)
                    true
                }
            }
        }
        if (shouldNotify) {
            persistRaCache()
            Handler(Looper.getMainLooper()).post {
                deckState.notifySelectionRefresh()
            }
        }
    }

    /** Parse and store RA progress JSON for [romId]; empty/malformed clears. */
    fun setRaProgress(romId: String, json: String?) {
        val id = romId.trim()
        if (id.isEmpty()) return
        val changed = synchronized(raCacheLock) {
            if (json.isNullOrBlank()) {
                if (!raCacheLoaded) raClearedBeforeLoad.add(id)
                if (id !in raProgressByRomId) return@synchronized false
                raProgressByRomId = raProgressByRomId - id
                true
            } else {
                val parsed = RetroAchievements.parseProgress(json)
                if (parsed.isEmpty) {
                    if (!raCacheLoaded) raClearedBeforeLoad.add(id)
                    if (id !in raProgressByRomId) return@synchronized false
                    raProgressByRomId = raProgressByRomId - id
                    true
                } else {
                    if (!raCacheLoaded) raClearedBeforeLoad.remove(id)
                    val next = raProgressByRomId + (id to parsed)
                    if (next == raProgressByRomId) return@synchronized false
                    raProgressByRomId = next
                    true
                }
            }
        }
        if (changed) {
            persistRaCache()
            Handler(Looper.getMainLooper()).post { deckState.notifySelectionRefresh() }
        }
    }

    /** Load optional filesDir/ra_cache.json: `{ "romId": {…progress…}, … }`. */
    private fun loadRaCacheFile() {
        val file = File(filesDir, "ra_cache.json")
        if (!file.isFile) {
            synchronized(raCacheLock) {
                raCacheLoaded = true
                raClearedBeforeLoad.clear()
            }
            return
        }
        val loaded = runCatching {
            val root = JSONObject(file.readText())
            val parsedMap = HashMap<String, com.visorcraft.ghostgalleon.library.RaProgress>()
            val keys = root.keys()
            while (keys.hasNext()) {
                val romId = keys.next()
                val progress = when (val value = root.opt(romId)) {
                    is JSONObject -> RetroAchievements.parseProgress(value)
                    is String -> RetroAchievements.parseProgress(value)
                    else -> continue
                }
                if (!progress.isEmpty) parsedMap[romId] = progress
            }
            parsedMap
        }.getOrNull()
        var mergedAny = false
        synchronized(raCacheLock) {
            if (loaded != null && loaded.isNotEmpty()) {
                val merged = HashMap<String, com.visorcraft.ghostgalleon.library.RaProgress>(
                    loaded.size + raProgressByRomId.size,
                )
                for ((romId, progress) in loaded) {
                    if (romId !in raClearedBeforeLoad) merged[romId] = progress
                }
                merged.putAll(raProgressByRomId) // live updates win over cold-start disk load
                if (merged != raProgressByRomId) {
                    raProgressByRomId = merged
                    mergedAny = true
                }
            }
            raCacheLoaded = true
            raClearedBeforeLoad.clear()
        }
        if (mergedAny) {
            mainHandler.post { deckState.notifySelectionRefresh() }
        }
    }

    /** Persist in-memory RA map so process death keeps last-known progress. */
    private fun persistRaCache() {
        RA_IO.execute {
            // Read snapshot on single-threaded RA_IO so any cold-start loadRaCacheFile()
            // queued ahead of this task has already merged disk entries before we write.
            val snapshot = raProgressByRomId
            runCatching {
                val root = JSONObject()
                snapshot.forEach { (romId, progress) ->
                    if (progress.isEmpty) return@forEach
                    root.put(
                        romId,
                        JSONObject()
                            .put("ID", progress.gameId ?: JSONObject.NULL)
                            .put("Title", progress.title ?: JSONObject.NULL)
                            .put("NumAwardedToUser", progress.numAwarded)
                            .put("NumAchievements", progress.numPossible)
                            .put("Score", progress.userScore ?: JSONObject.NULL)
                            .put("HardcoreMode", if (progress.hardcore) 1 else 0),
                    )
                }
                val file = File(filesDir, "ra_cache.json")
                val tmp = File(filesDir, "ra_cache.json.tmp")
                tmp.writeText(root.toString())
                if (!tmp.renameTo(file)) {
                    tmp.copyTo(file, overwrite = true)
                    tmp.delete()
                }
            }
        }
    }

    /**
     * Background RA fetch for [romId] when credentials are set. Uses cache
     * immediately; network updates overwrite + persist. Failures are silent.
     */
    fun requestRaProgress(romId: String, titleHint: String?, platformId: String? = null) {
        val user = settings.raUsername?.trim().orEmpty()
        val key = settings.raApiKey?.trim().orEmpty()
        if (!RaProgressGate.mayFetch(
                romId, user, key, raFetchInFlight, raFetchAttempted,
            )
        ) {
            return
        }
        startRaProgressFetch(romId.trim(), user, key, titleHint, platformId, theater = false)
    }

    /**
     * KEEP theater poll. One HTTP attempt per romId per process until
     * [RaTheater.pollDue]. Shares the RA in-flight set only; does not toast.
     */
    fun requestTheaterPoll(romId: String, titleHint: String?, platformId: String? = null) {
        val user = settings.raUsername?.trim().orEmpty()
        val key = settings.raApiKey?.trim().orEmpty()
        if (user.isEmpty() || key.isEmpty()) return
        val id = romId.trim()
        if (id.isEmpty()) return
        if (id in raFetchInFlight) return
        val now = android.os.SystemClock.elapsedRealtime()
        val last = if (theaterRomId == id) theaterLastPollMs else 0L
        val due = RaTheater.pollDue(last, now, settings.raTheaterPollMs.toLong())
        if (id in theaterAttempted && !due) return
        if (!due) return
        startRaProgressFetch(id, user, key, titleHint, platformId, theater = true)
    }

    fun theaterSnapFor(romId: String): RaTheaterSnap? =
        theaterSnap.takeIf { theaterRomId == romId }

    fun theaterBadgeKey(badgeName: String): String = "ra-badge-$badgeName"

    private fun startRaProgressFetch(
        id: String,
        user: String,
        key: String,
        titleHint: String?,
        platformId: String?,
        theater: Boolean,
    ) {
        raFetchInFlight = raFetchInFlight + id
        raFetchAttempted = RaProgressGate.nextBrowseAttempted(theater, id, raFetchAttempted)
        if (theater) theaterAttempted = theaterAttempted + id
        val cachedGameId = raProgressByRomId[id]?.gameId
            ?: theaterSnap?.takeIf { theaterRomId == id }?.progress?.gameId
        val platform = platformId ?: romById[id]?.platformId
        RA_IO.execute {
            val body = try {
                RaFetcher.fetchProgressJson(
                    username = user,
                    apiKey = key,
                    gameId = cachedGameId,
                    titleHint = titleHint,
                    platformId = platform,
                )
            } catch (_: Exception) {
                null
            }
            val snap = RaTheater.parse(body)
            Handler(Looper.getMainLooper()).post {
                raFetchInFlight = raFetchInFlight - id
                val stamp = android.os.SystemClock.elapsedRealtime()
                if (theater) {
                    if (sessionRomId() == id) {
                        applyTheaterSnap(id, snap, stamp, hadBody = body != null)
                    }
                } else if (body != null && sessionRomId() == id) {
                    applyTheaterSnap(id, snap, stamp, hadBody = true)
                }
                if (!snap.progress.isEmpty) putRaProgress(id, snap.progress)
            }
        }
    }

    private fun applyTheaterSnap(
        romId: String,
        snap: RaTheaterSnap,
        nowMs: Long,
        hadBody: Boolean,
    ) {
        if (theaterRomId != romId) {
            theaterRomId = romId
            theaterSnap = null
            theaterTickerTitle = null
            theaterTickerId = null
            theaterTickerUntilMs = 0L
        }
        theaterLastPollMs = nowMs
        theaterAttempted = theaterAttempted + romId
        if (!hadBody) return
        if (snap.progress.isEmpty && snap.nextLocked == null && snap.unlockedIds.isEmpty()) {
            return
        }
        val prev = theaterSnap
        if (prev != null &&
            prev.unlockedIds == snap.unlockedIds &&
            prev.nextLocked?.id == snap.nextLocked?.id &&
            prev.lastUnlock?.id == snap.lastUnlock?.id &&
            RaProgressGate.isSameProgress(prev.progress, snap.progress)
        ) {
            return
        }
        if (prev != null) {
            val newly = RaTheater.newlyUnlocked(prev.unlockedIds, snap.unlockedIds)
            if (newly.isNotEmpty()) {
                val unlockId = newly.first()
                theaterTickerId = unlockId
                theaterTickerTitle = snap.items.firstOrNull { it.id == unlockId }?.title
                    ?: snap.lastUnlock?.title
                theaterTickerUntilMs = nowMs + THEATER_TICKER_MS
                if (AudioLifecycleEvents.shouldPlayRaUnlockFanfare(
                        previousUnlockedIds = prev.unlockedIds,
                        currentUnlockedIds = snap.unlockedIds,
                        soundEnabled = settings.soundEnabled,
                        raAchievementChimeEnabled = settings.raAchievementChime,
                    )
                ) {
                    playSfx(SoundCue.RA_ACHIEVEMENT)
                }
            }
        }
        theaterSnap = snap
        prefetchTheaterBadges(snap)
    }

    private fun sessionRomId(): String? =
        sessionSurface?.key?.let { SlotKey.romId(it) }

    private fun prefetchTheaterBadges(snap: RaTheaterSnap) {
        val names = linkedSetOf<String>()
        snap.nextLocked?.badgeName?.let(names::add)
        snap.lastUnlock?.badgeName?.let(names::add)
        theaterTickerId?.let { id ->
            snap.items.firstOrNull { it.id == id }?.badgeName?.let(names::add)
        }
        for (name in names) {
            val key = theaterBadgeKey(name)
            if (artCache.diskHas(key)) continue
            RA_IO.execute {
                val bytes = fetchTheaterBadgeBytes(name) ?: return@execute
                if (bytes.isNotEmpty()) artCache.writeDiskBytes(key, bytes)
            }
        }
    }

    private fun fetchTheaterBadgeBytes(badgeName: String): ByteArray? {
        return try {
            val url = java.net.URL(
                "https://media.retroachievements.org/Badge/$badgeName.png",
            )
            val conn = (url.openConnection() as java.net.HttpURLConnection).apply {
                connectTimeout = 8_000
                readTimeout = 12_000
                requestMethod = "GET"
                instanceFollowRedirects = true
            }
            try {
                if (conn.responseCode !in 200..299) return null
                conn.inputStream.use { it.readBytes() }
            } finally {
                conn.disconnect()
            }
        } catch (_: Exception) {
            null
        }
    }

    @Volatile
    private var raFetchInFlight: Set<String> = emptySet()
    @Volatile
    private var raFetchAttempted: Set<String> = emptySet()

    // --- Remount / quiet resume rescan ------------------------------------
    @Volatile
    var lastHadUnreadableTree: Boolean = false
        private set
    @Volatile
    var hadSuccessfulScan: Boolean = false
        private set
    @Volatile
    private var quietRescanInFlight: Boolean = false
    private var lastQuietRescanUptimeMs: Long = 0L

    /**
     * Note the outcome of any rescan (Settings or quiet resume) for the
     * remount policy. Call from the main-thread rescan callback.
     */
    fun noteRescanOutcome(result: RomLibrary.RescanResult) {
        when (result) {
            is RomLibrary.RescanResult.Success -> {
                hadSuccessfulScan = true
                lastHadUnreadableTree = RemountPolicy.nextHadUnreadableFlag(
                    allUnreadable = false,
                    retainedUnreadableTreeCount = result.retainedUnreadableTrees,
                )
            }
            RomLibrary.RescanResult.Unreadable -> {
                lastHadUnreadableTree = RemountPolicy.nextHadUnreadableFlag(
                    allUnreadable = true,
                )
            }
        }
    }

    /**
     * If remount policy says so, start a quiet incremental rescan (no toast
     * unless the library was empty and we recover entries). Debounced so
     * dual-display resume does not double-scan.
     */
    fun maybeQuietRescanOnResume(context: android.content.Context) {
        if (quietRescanInFlight) return
        val now = android.os.SystemClock.uptimeMillis()
        if (now - lastQuietRescanUptimeMs < 8_000L) return
        if (!RemountPolicy.shouldQuietRescanOnResume(
                grantedTreeCount = settings.romTreeUris.size,
                libraryEntryCount = romEntries.size,
                lastHadUnreadableTree = lastHadUnreadableTree,
                hadSuccessfulScan = hadSuccessfulScan,
            )
        ) {
            return
        }
        lastQuietRescanUptimeMs = now
        quietRescanInFlight = true
        val beforeCount = romEntries.size
        try {
            romLibrary.rescan(context.applicationContext, settings, force = false) { result ->
                quietRescanInFlight = false
                noteRescanOutcome(result)
                if (result is RomLibrary.RescanResult.Success) {
                    publishRomEntries(result.entries)
                    // Only toast when we recovered from empty after remount.
                    if (beforeCount == 0 && result.entries.isNotEmpty()) {
                        android.widget.Toast.makeText(
                            context.applicationContext,
                            context.resources.getQuantityString(
                                R.plurals.count_roms_restored,
                                result.entries.size,
                                result.entries.size,
                            ),
                            android.widget.Toast.LENGTH_SHORT,
                        ).show()
                    }
                }
            }
        } catch (_: Exception) {
            quietRescanInFlight = false
        }
    }

    private var sessionAwaitingReturn: Boolean = false
    private var liveDeckCount: Int = 0
    // Tracked across BaseDeckActivity, SettingsActivity, and ControllerLabActivity
    // (separate from liveDeckCount so Settings audio auditions work while backgrounding
    // pauses audio only when every Ghost Galleon activity has stopped).
    private val startedAppActivities = mutableSetOf<Activity>()

    @Volatile
    var activeAppActivityCount: Int = 0
        private set

    /** True while any Ghost Galleon activity (deck, Settings, or Controller Lab) is started. */
    val isAnyAppActivityActive: Boolean
        get() = activeAppActivityCount > 0

    /** True while an external game/app session is open (e.g. KEEP Play HUD active). */
    val isKeepSessionActive: Boolean
        get() = openSession != null || sessionSurface != null

    @Volatile
    var isDeviceScreenOff: Boolean = false
        private set

    private fun isTrackedAppActivity(activity: Activity): Boolean =
        activity is BaseDeckActivity ||
            activity is SettingsActivity ||
            activity is ControllerLabActivity

    @Volatile
    var romIndexReady: Boolean = false
        private set

    private val romReadyWaiters = mutableListOf<() -> Unit>()

    fun whenRomIndexReady(block: () -> Unit) {
        if (romIndexReady) {
            block()
            return
        }
        synchronized(romReadyWaiters) { romReadyWaiters += block }
    }

    private fun markRomIndexReady() {
        romIndexReady = true
        val waiters = synchronized(romReadyWaiters) {
            val copy = romReadyWaiters.toList()
            romReadyWaiters.clear()
            copy
        }
        waiters.forEach { it.invoke() }
        maybeWarmIdle()
    }

    /** Load the persisted ROM index on this thread so first paint is honest. */
    private fun loadRomIndexBlocking() {
        val loaded = romLibrary.load()
        romEntries = loaded
        romById = loaded.associateBy { it.id }
        if (loaded.isNotEmpty()) hadSuccessfulScan = true
        markRomIndexReady()
    }

    private fun reloadRomEntries() {
        ROM_IO.execute {
            val loaded = romLibrary.load()
            val prev = romEntries
            romEntries = loaded
            romById = loaded.associateBy { it.id }
            Handler(Looper.getMainLooper()).post {
                if (loaded.isNotEmpty()) hadSuccessfulScan = true
                markRomIndexReady()
                if (prev.size != loaded.size || prev != loaded) {
                    contentEpoch++
                    invalidateDrawerListCache()
                    invalidateSortedPickerRomsCache()
                    invalidateBrowseChipCache()
                    deckState.notifyChanged()
                }
            }
        }
    }

    // Bumped when settings or the ROM index change so decks can skip a full
    // rebuild on resume when nothing actually changed (HOME / SECONDARY_HOME
    // redelivery used to flash-rebuild every swipe).
    var contentEpoch: Int = 0
        private set

    // Shared across Main + Companion: one swipe delivers intents to both.
    @Volatile
    var lastDrawerRequestUptimeMs: Long = 0L

    // First-run setup overlay is primary-hosted; block deck input globally
    // while it is showing (keys may land on the companion activity).
    @Volatile
    var setupBlockingInput: Boolean = false

    /**
     * Grid → Game Mode library bridge: when true, next GameDeck primaryView
     * opens the search dialog once (then clears the flag).
     */
    @Volatile
    var pendingLibrarySearch: Boolean = false

    // All-apps drawer list reuse: avoid rebuilding thousands of PickerItems
    // on every swipe when contentEpoch + apps/hidden sets are unchanged.
    @Volatile
    private var drawerListKey: DrawerListKey? = null
    @Volatile
    private var drawerListItems: List<PickerItem>? = null
    private val sortedPickerRomsCache = PickerItems.SortedRomsCache()

    /**
     * Epoch-keyed cached [PickerItems.sortedRoms] for current [romEntries].
     * Re-sorts only when [contentEpoch], [romEntries], or [hiddenRomIds] changes.
     */
    fun sortedPickerRoms(hiddenRomIds: Set<String> = settings.hiddenRomIds): List<RomEntry> =
        sortedPickerRomsCache.get(contentEpoch, romEntries, hiddenRomIds)

    fun invalidateSortedPickerRomsCache() {
        sortedPickerRomsCache.invalidate()
    }

    /**
     * Cached empty-query drawer rows for [apps] + current [romEntries].
     * Rebuilds only when [DrawerListCache.key] changes.
     */
    fun drawerPickerItems(apps: List<AppEntry>): List<PickerItem> {
        val current = DrawerListKey(
            contentEpoch = contentEpoch,
            romCount = romEntries.size,
            hiddenFingerprint = DrawerListCache.stableHash(settings.hiddenPackages),
            appsFingerprint = DrawerListCache.appsFingerprint(apps),
            hiddenRomsFingerprint = DrawerListCache.stableHash(settings.hiddenRomIds),
        )
        val cachedKey = drawerListKey
        val cachedItems = drawerListItems
        if (DrawerListCache.matches(cachedKey, current) && cachedItems != null) {
            return cachedItems
        }
        val built = PickerItems.build(
            apps, romEntries, "",
            hiddenRomIds = settings.hiddenRomIds,
            preSortedRoms = sortedPickerRoms(settings.hiddenRomIds),
        )
        drawerListKey = current
        drawerListItems = built
        return built
    }

    fun invalidateDrawerListCache() {
        drawerListKey = null
        drawerListItems = null
    }

    // A fresh scan result: swap the snapshot and rebuild the decks so the
    // picker/carousel/grid see the new entries immediately.
    fun publishRomEntries(entries: List<RomEntry>) {
        romEntries = entries
        romById = entries.associateBy { it.id }
        contentEpoch++
        invalidateDrawerListCache()
        invalidateSortedPickerRomsCache()
        invalidateBrowseChipCache()
        deckState.notifyChanged()
        if (RomIdentities.hasArcadeEntries(entries) && !bundledArcadeTitlesLoaded) {
            ROM_IO.execute {
                ensureBundledArcadeTitlesLoaded()
                loadArcadeDatOverlay()
                rematchArcadeLibraryOffPaint()
            }
        }
        // Explicit rescan retries previously failed ROM hashes.
        scheduleIdentityRefresh(entries, retryFailed = true)
    }

    private val identityRefreshGeneration = java.util.concurrent.atomic.AtomicLong(0L)
    @Volatile
    private var latestIdentitiesOnWorker: Map<String, RomIdentity> = emptyMap()

    /**
     * Compute missing [RomIdentity] rows on dedicated low-priority [IDENT_IO]
     * (never starving [ROM_IO] for Save Ferry / RAM Lenses / rescans),
     * checkpointing every ~100 newly hashed ROMs and skipping previously failed
     * rows on cold boots until a rescan or URI change occurs.
     */
    private fun scheduleIdentityRefresh(
        entries: List<RomEntry> = romEntries,
        retryFailed: Boolean = false,
    ) {
        val snapshot = entries
        val generation = identityRefreshGeneration.incrementAndGet()
        IDENT_IO.execute { refreshIdentities(snapshot, retryFailed, generation) }
    }

    private fun refreshIdentities(
        entries: List<RomEntry>,
        retryFailed: Boolean,
        generation: Long,
    ) {
        if (identityRefreshGeneration.get() != generation) return
        // Prefer the worker's latest map (captures checkpoints immediately even before
        // mainHandler posts land), then live romIdentities, then disk sidecar.
        val prior = latestIdentitiesOnWorker.ifEmpty { romIdentities }.ifEmpty {
            try {
                romIdentityStore.load()
            } catch (_: Exception) {
                emptyMap()
            }
        }
        val next = LinkedHashMap<String, RomIdentity>(entries.size.coerceAtLeast(prior.size))
        val pending = ArrayList<RomEntry>()
        var ready = 0
        var fail = 0
        // Pre-populate reusable prior rows first so every checkpoint save preserves the
        // complete known identity set even if the process dies mid-batch.
        for (entry in entries) {
            val kept = prior[entry.id]
            if (kept != null && RomIdentities.shouldReusePrior(kept, entry.uri, retryFailed)) {
                next[entry.id] = kept
                if (kept.ready) ready++ else fail++
            } else {
                pending.add(entry)
            }
        }

        var newlyComputed = 0
        var sinceLastCheckpoint = 0
        for (entry in pending) {
            if (identityRefreshGeneration.get() != generation) {
                if (sinceLastCheckpoint > 0) {
                    runCatching { romIdentityStore.save(next) }
                }
                latestIdentitiesOnWorker = HashMap(next)
                return
            }
            newlyComputed++
            val computed = try {
                computeIdentity(entry)
            } catch (_: Exception) {
                notReady(entry)
            }
            next[entry.id] = computed
            if (computed.ready) ready++ else fail++
            sinceLastCheckpoint++
            if (RomIdentities.shouldCheckpoint(sinceLastCheckpoint)) {
                runCatching { romIdentityStore.save(next) }
                sinceLastCheckpoint = 0
                val partialSnap = HashMap(next)
                latestIdentitiesOnWorker = partialSnap
                mainHandler.post {
                    if (identityRefreshGeneration.get() == generation) {
                        romIdentities = partialSnap
                    }
                }
            }
        }

        val quiet = RomIdentities.sidecarQuiet(prior.keys, next.keys, newlyComputed)
        if (!quiet) {
            if (sinceLastCheckpoint > 0 || prior.keys != next.keys) {
                try {
                    romIdentityStore.save(next)
                } catch (_: Exception) {
                    // Keep in-memory map even if disk write fails.
                }
            }
            Log.i(IDENT_TAG, "ready=$ready fail=$fail")
        }
        val finalSnap = next
        latestIdentitiesOnWorker = finalSnap
        mainHandler.post {
            if (identityRefreshGeneration.get() != generation) return@post
            val firstPaint = romIdentities.isEmpty() && finalSnap.isNotEmpty()
            romIdentities = finalSnap
            if (!quiet || firstPaint) {
                deckState.notifySelectionRefresh()
            }
        }
    }

    private fun notReady(entry: RomEntry, algo: String = RomIdentities.ALGO_SHA1_PAYLOAD): RomIdentity =
        RomIdentity(
            romId = entry.id,
            algo = algo,
            hash = null,
            headerTitle = null,
            groupId = null,
            discIndex = null,
            ready = false,
            sourceUri = entry.uri,
        )

    private fun computeIdentity(entry: RomEntry): RomIdentity {
        val size = romByteSize(entry)
        // Unknown SAF length must never chooseAlgo(0) → full-stream sha1 buffer.
        val algo = if (size == null || size < 0L) {
            when (entry.platformId) {
                "psvita", "vita" -> RomIdentities.ALGO_SFO_TITLE
                "arcade" -> RomIdentities.ALGO_DAT_CRC
                else -> RomIdentities.ALGO_SHA256_SAMPLE
            }
        } else {
            RomIdentities.chooseAlgo(size, entry.platformId)
        }
        return when (algo) {
            RomIdentities.ALGO_SFO_TITLE -> computeSfoTitle(entry)
            RomIdentities.ALGO_DAT_CRC -> computeDatCrc(entry)
            RomIdentities.ALGO_SHA256_SAMPLE -> computeSample(entry, size)
            else -> computeSha1Payload(entry)
        }
    }

    private fun computeSfoTitle(entry: RomEntry): RomIdentity {
        val algo = RomIdentities.ALGO_SFO_TITLE
        val fromId = entry.id.removePrefix("psvita:").substringBefore('/')
        if (VitaTitles.isTitleId(fromId)) {
            val id = fromId.uppercase()
            return RomIdentity(
                romId = entry.id,
                algo = algo,
                hash = id,
                headerTitle = entry.name,
                groupId = id,
                discIndex = null,
                ready = true,
                sourceUri = entry.uri,
            )
        }
        val info = readVitaSfo(entry) ?: return notReady(entry, algo)
        val titleId = info.titleId?.takeIf { it.isNotBlank() }
            ?: return notReady(entry, algo)
        return RomIdentity(
            romId = entry.id,
            algo = algo,
            hash = titleId,
            headerTitle = info.title ?: entry.name,
            groupId = titleId,
            discIndex = null,
            ready = true,
            sourceUri = entry.uri,
        )
    }

    private fun readVitaSfo(entry: RomEntry): VitaSfo.Info? {
        val name = entry.uri.substringAfterLast('/').substringBefore('?')
            .lowercase()
        val pathName = entry.path?.substringAfterLast('/')?.lowercase().orEmpty()
        val fileName = if (name.isNotEmpty()) name else pathName
        return runCatching {
            openRomStream(entry)?.use { stream ->
                when {
                    fileName.endsWith(".vpk") || fileName.endsWith(".zip") ->
                        VitaVpk.paramSfo(stream)?.let { VitaSfo.parse(it) }
                    fileName.equals("param.sfo", ignoreCase = true) ||
                        fileName.endsWith("param.sfo") ->
                        VitaSfo.parse(stream.readBytes())
                    else -> {
                        // Eboot / folder dumps: try whole stream as SFO, else VPK.
                        val bytes = stream.readBytes()
                        VitaSfo.parse(bytes)
                            ?: bytes.inputStream().use { VitaVpk.paramSfo(it)?.let { b -> VitaSfo.parse(b) } }
                    }
                }
            }
        }.getOrNull()
    }

    private fun computeDatCrc(entry: RomEntry): RomIdentity {
        ensureBundledArcadeTitlesLoaded()
        val algo = RomIdentities.ALGO_DAT_CRC
        val stem = ArcadeTitles.stemOf(entry).trim().lowercase()
        if (stem.isEmpty()) return notReady(entry, algo)
        // Zip short-name is the DAT key; CRC is not stored in our DAT parse.
        val title = ArcadeTitles.displayName(stem)
        return RomIdentity(
            romId = entry.id,
            algo = algo,
            hash = stem,
            headerTitle = title.takeIf { !it.equals(stem, ignoreCase = true) } ?: entry.name,
            groupId = stem,
            discIndex = null,
            ready = true,
            sourceUri = entry.uri,
        )
    }

    private fun computeSha1Payload(entry: RomEntry): RomIdentity {
        val algo = RomIdentities.ALGO_SHA1_PAYLOAD
        // 64 KiB streaming SHA-1 (strips 16-byte iNES header on chunk 0) — 64 KiB peak RAM
        // instead of allocating up to 64 MiB contiguous ByteArrays.
        val hash = runCatching {
            openRomStream(entry)?.use { RomIdentities.sha1Payload(it) }
        }.getOrNull() ?: return notReady(entry, algo)
        return RomIdentity(
            romId = entry.id,
            algo = algo,
            hash = hash,
            headerTitle = null,
            groupId = hash,
            discIndex = null,
            ready = true,
            sourceUri = entry.uri,
        )
    }

    private fun computeSample(entry: RomEntry, size: Long?): RomIdentity {
        val algo = RomIdentities.ALGO_SHA256_SAMPLE
        val total = size ?: return notReady(entry, algo)
        if (total <= 0L) return notReady(entry, algo)
        val chunks = readSampleChunks(entry, total) ?: return notReady(entry, algo)
        val hash = RomIdentities.sampleSha256(total, chunks.first, chunks.second, chunks.third)
        return RomIdentity(
            romId = entry.id,
            algo = algo,
            hash = hash,
            headerTitle = null,
            groupId = hash,
            discIndex = null,
            ready = true,
            sourceUri = entry.uri,
        )
    }

    private fun romByteSize(entry: RomEntry): Long? {
        entry.path?.let { p ->
            val f = File(p)
            if (f.isFile) {
                val n = f.length()
                if (n >= 0L) return n
            }
        }
        return runCatching {
            DocumentFile.fromSingleUri(this, Uri.parse(entry.uri))
                ?.length()
                ?.takeIf { it >= 0L }
        }.getOrNull()
    }

    private fun openRomStream(entry: RomEntry): InputStream? {
        entry.path?.let { p ->
            val f = File(p)
            if (f.isFile) return f.inputStream()
        }
        return runCatching {
            contentResolver.openInputStream(Uri.parse(entry.uri))
        }.getOrNull()
    }

    private fun readSampleChunks(
        entry: RomEntry,
        size: Long,
    ): Triple<ByteArray, ByteArray, ByteArray>? {
        val chunk = SAMPLE_CHUNK_BYTES
        val headLen = minOf(chunk.toLong(), size).toInt()
        val tailLen = minOf(chunk.toLong(), size).toInt()
        val midStart = ((size - chunk.toLong()).coerceAtLeast(0L) / 2L)
        val midLen = minOf(chunk.toLong(), (size - midStart).coerceAtLeast(0L)).toInt()
        entry.path?.let { p ->
            val f = File(p)
            if (f.isFile) {
                return runCatching {
                    RandomAccessFile(f, "r").use { raf ->
                        val head = ByteArray(headLen)
                        raf.seek(0L)
                        raf.readFully(head)
                        val mid = ByteArray(midLen)
                        if (midLen > 0) {
                            raf.seek(midStart)
                            raf.readFully(mid)
                        }
                        val tail = ByteArray(tailLen)
                        if (tailLen > 0) {
                            raf.seek((size - tailLen).coerceAtLeast(0L))
                            raf.readFully(tail)
                        }
                        Triple(head, mid, tail)
                    }
                }.getOrNull()
            }
        }
        val discardBuf = ByteArray(RomIdentities.STREAM_BUFFER_BYTES)
        return runCatching {
            openRomStream(entry)?.use { stream ->
                val head = stream.readNBytesCompat(headLen)
                if (head.size < headLen && size > headLen) return@use null
                val skipMid = midStart - headLen.toLong()
                if (skipMid > 0L) {
                    if (RomIdentities.skipFully(stream, skipMid, discardBuf) < skipMid) {
                        return@use null
                    }
                }
                val mid = if (midLen > 0 && midStart >= headLen) {
                    stream.readNBytesCompat(midLen)
                } else if (midLen > 0 && midStart < headLen) {
                    // Mid overlaps head on tiny files; re-open for exact windows.
                    return@use null
                } else {
                    ByteArray(0)
                }
                val afterMid = midStart + midLen
                val tailStart = (size - tailLen).coerceAtLeast(0L)
                val skipTail = tailStart - afterMid
                if (skipTail > 0L) {
                    if (RomIdentities.skipFully(stream, skipTail, discardBuf) < skipTail) {
                        return@use null
                    }
                }
                val tail = stream.readNBytesCompat(tailLen)
                Triple(head, mid, tail)
            }
        }.getOrNull() ?: runCatching {
            // Overlapping tiny windows: re-open cleanly using 64 KiB discard skip.
            val head = openRomStream(entry)?.use { it.readNBytesCompat(headLen) }
                ?: return null
            val mid = openRomStream(entry)?.use { s ->
                RomIdentities.skipFully(s, midStart, discardBuf)
                s.readNBytesCompat(midLen)
            } ?: return null
            val tail = openRomStream(entry)?.use { s ->
                RomIdentities.skipFully(s, (size - tailLen).coerceAtLeast(0L), discardBuf)
                s.readNBytesCompat(tailLen)
            } ?: return null
            Triple(head, mid, tail)
        }.getOrNull()
    }

    private fun InputStream.readNBytesCompat(n: Int): ByteArray {
        if (n <= 0) return ByteArray(0)
        val out = ByteArray(n)
        var off = 0
        while (off < n) {
            val r = read(out, off, n - off)
            if (r < 0) break
            off += r
        }
        return if (off == n) out else out.copyOf(off)
    }

    /**
     * Same-title dest is the open YIELD session. Do not write under a
     * running dual-surface player.
     */
    fun destIsOpenYield(destRomId: String): Boolean {
        val surface = sessionSurface ?: return false
        if (surface.policy != SessionPolicy.YIELD_BOTH) return false
        if (openSession == null) return false
        val destKey = SlotKey.rom(destRomId)
        return surface.key == destKey || surface.key == destRomId
    }

    /**
     * List source save/state docs then [SaveFerry.offers] on [ROM_IO].
     * Callback runs on the main thread. Empty when nothing is readable.
     */
    fun loadFerryOffers(
        from: RomEntry,
        to: RomEntry,
        refuse: FerryRefuse,
        onReady: (List<FerryOffer>) -> Unit,
    ) {
        ROM_IO.execute {
            val docs = listFerryDocs(from)
            val offers = SaveFerry.offers(from, to, docs, refuse)
            mainHandler.post { onReady(offers) }
        }
    }

    /**
     * Whether granted RA save/state trees have a classified doc for [from].
     * Callback runs on the main thread.
     */
    fun hasFerryDocs(from: RomEntry, onReady: (Boolean) -> Unit) {
        ROM_IO.execute {
            val found = listFerryDocs(from).isNotEmpty()
            mainHandler.post { onReady(found) }
        }
    }

    /**
     * Copy [offer] on [ROM_IO]. Write `toName` beside the source
     * (`fromUri` parent) as `*.tmp` then rename; in place when rename
     * is impossible.
     */
    fun ferryCopy(offer: FerryOffer) {
        ROM_IO.execute {
            val ok = runCatching { copyFerryOffer(offer) }.getOrDefault(false)
            if (!ok) {
                Log.w(FERRY_TAG, "unwritable dest ${offer.toName}")
            }
            mainHandler.post {
                android.widget.Toast.makeText(
                    this,
                    if (ok) R.string.settings_save_ferry else R.string.ferry_dest_unwritable,
                    android.widget.Toast.LENGTH_SHORT,
                ).show()
            }
        }
    }

    /**
     * Granted RA save/state trees only: KEEP extras EXTERNAL plus
     * RetroArch/saves and RetroArch/states. No whole-card scan.
     */
    private fun listFerryDocs(from: RomEntry): List<SaveDoc> {
        val stem = SaveFerry.stemOf(from)
        if (stem.isEmpty()) return emptyList()
        val out = ArrayList<SaveDoc>()
        val seen = HashSet<String>()
        val addDoc: (String, String) -> Unit = { uri, name ->
            if (SaveFerry.classifyName(name, stem) != null && seen.add(uri)) {
                out += SaveDoc(uri, name)
            }
        }
        raExternalDir()?.let { external ->
            collectFerryFiles(File(external, "saves"), addDoc, depth = 3)
            collectFerryFiles(File(external, "states"), addDoc, depth = 2)
        }
        for (treeUri in settings.romTreeUris) {
            listGrantedRaFolders(treeUri).forEach { folder ->
                collectFerryDocs(folder, addDoc, depth = 3)
            }
        }
        return out
    }

    private fun raExternalDir(): File? {
        val extras = Platforms.ALL.asSequence()
            .flatMap { it.players.asSequence() }
            .firstOrNull { it.id.startsWith("ra-") }
            ?.extras
        val external = extras?.get("EXTERNAL")?.trim().orEmpty()
        if (external.isEmpty()) return null
        return File(external)
    }

    private fun collectFerryFiles(
        dir: File,
        add: (String, String) -> Unit,
        depth: Int,
    ) {
        if (depth < 0 || !dir.isDirectory) return
        val children = dir.listFiles() ?: return
        for (child in children) {
            if (child.isDirectory) {
                collectFerryFiles(child, add, depth - 1)
            } else {
                add(Uri.fromFile(child).toString(), child.name)
            }
        }
    }

    private fun collectFerryDocs(
        dir: DocumentFile,
        add: (String, String) -> Unit,
        depth: Int,
    ) {
        if (depth < 0) return
        for (child in dir.listFiles()) {
            val name = child.name ?: continue
            when {
                child.isDirectory -> collectFerryDocs(child, add, depth - 1)
                child.isFile -> add(child.uri.toString(), name)
            }
        }
    }

    /** Saves/states folders under a granted RetroArch tree. Empty for ROM cards. */
    private fun listGrantedRaFolders(treeUri: String): List<DocumentFile> {
        val path = StoragePaths.documentId(treeUri)
            ?.substringAfter(':', "")
            ?.trim('/')
            .orEmpty()
        if (path.isEmpty()) return emptyList()
        val segs = path.split('/')
        val last = segs.last().lowercase()
        val raTree = segs.any { it.equals("RetroArch", ignoreCase = true) } ||
            path.contains("com.retroarch", ignoreCase = true)
        if (!raTree) return emptyList()
        val root = runCatching {
            DocumentFile.fromTreeUri(this, Uri.parse(treeUri))
        }.getOrNull() ?: return emptyList()
        return when (last) {
            "saves", "states" -> listOf(root)
            else -> root.listFiles().filter { child ->
                child.isDirectory &&
                    (child.name.equals("saves", ignoreCase = true) ||
                        child.name.equals("states", ignoreCase = true))
            }
        }
    }

    private fun copyFerryOffer(offer: FerryOffer): Boolean {
        openFerryInput(offer.fromUri)?.use { input ->
            val bytes = input.readBytes()
            return tryWriteBesideSource(offer.fromUri, offer.toName, bytes)
        }
        return false
    }

    private fun openFerryInput(fromUri: String): InputStream? {
        val uri = runCatching { Uri.parse(fromUri) }.getOrNull()
        if (uri != null && (uri.scheme == "file" || uri.scheme.isNullOrEmpty())) {
            val path = uri.path ?: fromUri
            val file = File(path)
            if (file.isFile) return runCatching { file.inputStream() }.getOrNull()
        }
        if (uri != null) {
            runCatching { contentResolver.openInputStream(uri) }.getOrNull()?.let { return it }
        }
        val file = File(fromUri)
        if (file.isFile) return runCatching { file.inputStream() }.getOrNull()
        return null
    }

    private fun tryWriteBesideSource(fromUri: String, destName: String, bytes: ByteArray): Boolean {
        fileParent(fromUri)?.let { parent ->
            if (runCatching { writeFerryFile(parent, destName, bytes) }.getOrDefault(false)) {
                return true
            }
        }
        safParent(fromUri)?.let { parent ->
            if (runCatching { writeFerryDocument(parent, destName, bytes) }.getOrDefault(false)) {
                return true
            }
        }
        return false
    }

    private fun fileParent(fromUri: String): File? {
        val uri = runCatching { Uri.parse(fromUri) }.getOrNull()
        val path = when {
            uri?.scheme == "file" -> uri.path
            uri?.scheme.isNullOrEmpty() -> fromUri
            else -> StoragePaths.filesystemPath(fromUri)
        } ?: return null
        val parent = File(path).parentFile ?: return null
        return parent.takeIf { it.isDirectory }
    }

    /** Tree-capable parent of [fromUri], or null when no grant covers it. */
    private fun safParent(fromUri: String): DocumentFile? {
        val uri = runCatching { Uri.parse(fromUri) }.getOrNull() ?: return null
        val docId = runCatching { DocumentsContract.getDocumentId(uri) }.getOrNull()
            ?: StoragePaths.documentId(fromUri)
            ?: return null
        val treeUri = settings.romTreeUris.firstOrNull { tree ->
            val treeId = treeDocumentId(tree) ?: return@firstOrNull false
            docId == treeId || docId.startsWith("$treeId/")
        } ?: return null
        val treeParsed = Uri.parse(treeUri)
        val treeId = treeDocumentId(treeUri) ?: return null
        val slash = docId.lastIndexOf('/')
        val parentId = if (slash <= 0 || docId == treeId) treeId else docId.substring(0, slash)
        val parentUri = DocumentsContract.buildDocumentUriUsingTree(treeParsed, parentId)
        runCatching { DocumentFile.fromTreeUri(this, parentUri)?.takeIf { it.isDirectory } }
            .getOrNull()
            ?.let { return it }
        return walkTreeTo(treeParsed, treeId, parentId)
    }

    private fun treeDocumentId(treeUri: String): String? =
        runCatching { DocumentsContract.getTreeDocumentId(Uri.parse(treeUri)) }.getOrNull()
            ?: StoragePaths.documentId(treeUri)

    private fun walkTreeTo(treeUri: Uri, treeId: String, parentId: String): DocumentFile? {
        val root = runCatching { DocumentFile.fromTreeUri(this, treeUri) }.getOrNull()
            ?: return null
        val relative = if (parentId == treeId) "" else parentId.removePrefix("$treeId/").trim('/')
        if (relative.isEmpty()) {
            return runCatching { root.takeIf { it.isDirectory } }.getOrNull()
        }
        var dir = root
        for (seg in relative.split('/')) {
            dir = runCatching { dir.findFile(seg)?.takeIf { it.isDirectory } }.getOrNull()
                ?: return null
        }
        return dir
    }

    private fun writeFerryFile(parent: File, destName: String, bytes: ByteArray): Boolean {
        if (!parent.isDirectory && !parent.mkdirs()) return false
        if (!parent.canWrite()) return false
        val dest = File(parent, destName)
        val tmp = File(parent, "$destName.tmp")
        return runCatching {
            tmp.outputStream().use { it.write(bytes) }
            if (tmp.renameTo(dest)) return@runCatching true
            if (dest.exists() && dest.delete() && tmp.renameTo(dest)) return@runCatching true
            dest.outputStream().use { it.write(bytes) }
            tmp.delete()
            true
        }.getOrElse {
            tmp.delete()
            false
        }
    }

    private fun writeFerryDocument(
        parent: DocumentFile,
        destName: String,
        bytes: ByteArray,
    ): Boolean {
        return runCatching {
            if (!parent.canWrite()) return@runCatching false
            val tmpName = "$destName.tmp"
            parent.findFile(tmpName)?.delete()
            val tmp = parent.createFile("application/octet-stream", tmpName)
                ?: return@runCatching writeFerryDocumentInPlace(parent, destName, bytes)
            if (!writeDocumentBytes(tmp, bytes)) {
                tmp.delete()
                return@runCatching writeFerryDocumentInPlace(parent, destName, bytes)
            }
            parent.findFile(destName)?.delete()
            if (tmp.renameTo(destName)) return@runCatching true
            tmp.delete()
            writeFerryDocumentInPlace(parent, destName, bytes)
        }.getOrDefault(false)
    }

    private fun writeFerryDocumentInPlace(
        parent: DocumentFile,
        destName: String,
        bytes: ByteArray,
    ): Boolean {
        val dest = parent.findFile(destName)
            ?: parent.createFile("application/octet-stream", destName)
            ?: return false
        return writeDocumentBytes(dest, bytes)
    }

    private fun writeDocumentBytes(doc: DocumentFile, bytes: ByteArray): Boolean {
        val stream: OutputStream = runCatching {
            contentResolver.openOutputStream(doc.uri, "w")
                ?: contentResolver.openOutputStream(doc.uri)
        }.getOrNull() ?: return false
        return stream.use { out ->
            runCatching {
                out.write(bytes)
                out.flush()
                true
            }.getOrDefault(false)
        }
    }

    /** O(1) ROM by id from the process snapshot (falls back to linear scan). */
    fun romEntry(id: String): RomEntry? =
        romById[id] ?: romEntries.firstOrNull { it.id == id }

    /**
     * Process-only launch reason + warm-load slot snapshot. Call immediately
     * before [noteLaunch] so cinema pin / last cinema / last user survive
     * the session teardown that [noteLaunch] performs.
     */
    fun noteLaunchReason(reason: LaunchReason, key: String) {
        lastLaunchReason = reason
        pendingWarmSlot = resolveWarmLoadSlot(key)
    }

    /** Last HUD user slot (1–8) for Continue load. Process-only. */
    fun noteUserSlot(slot: Int) {
        if (slot !in CinemaPolicy.USER_SLOTS) return
        lastUserSlot = slot
        lastUserSlotKey = sessionSurface?.key ?: openSession?.key
    }

    private fun lastCinemaFrameSlot(): Int? =
        cinemaFrames.maxByOrNull { it.savedAtMs }?.slot ?: cinemaLastSlot

    private fun resolveWarmLoadSlot(forKey: String): Int? {
        val current = sessionSurface?.key ?: openSession?.key
        val pin = (if (current == forKey) cinemaPinnedSlot else null)
            ?: warmCinemaPinnedSlot.takeIf { warmCinemaKey == forKey }
        val cinema = (if (current == forKey) lastCinemaFrameSlot() else null)
            ?: warmLastCinemaSlot.takeIf { warmCinemaKey == forKey }
        val user = lastUserSlot.takeIf { lastUserSlotKey == forKey }
        return WarmResumePolicy.loadSlot(pin, cinema, user)
    }

    private fun cancelWarmLoad() {
        mainHandler.removeCallbacks(warmLoadRunnable)
        pendingWarmLoadKey = null
        pendingWarmLoadSlot = null
    }

    private fun runPendingWarmLoad() {
        val key = pendingWarmLoadKey
        val slot = pendingWarmLoadSlot
        pendingWarmLoadKey = null
        pendingWarmLoadSlot = null
        if (key == null || slot == null) return
        val live = sessionSurface ?: return
        if (live.key != key) return
        if (live.policy == SessionPolicy.YIELD_BOTH ||
            DualPaintPolicy.sessionOwnsCompanionDisplay(live.policy, live.greedy)
        ) {
            return
        }
        val port = settings.raNetworkCmdPort
        Log.i("GGWarm", "load slot=$slot")
        enqueueRaUdp(
            work = { client -> client.loadStateSlot(port, slot) },
            onMain = {},
        )
    }

    private fun continueKey(): String? =
        LibraryBrowse.continueKey(
            settings.lastLaunchedMs.keys.toList(),
            settings.lastLaunchedMs,
        )

    private fun sessionIsOpen(): Boolean = openSession != null || sessionSurface != null

    private fun continuePlayerIsRa(key: String?): Boolean {
        if (key.isNullOrBlank()) return false
        if (!SlotKey.isRom(key)) {
            return SessionHandoff.isRaPlayer(null, key)
        }
        val id = SlotKey.romId(key) ?: return false
        val entry = romEntry(id) ?: return false
        val preferred = RomProfiles.preferredPlayerId(
            entry.id,
            settings.romProfiles,
            settings.defaultPlayers[entry.platformId],
        )
        val platform = Platforms.byId(entry.platformId) ?: return false
        val player = PlayerResolver.resolve(platform, preferred) { pkg ->
            packageManager.isInstalled(pkg)
        }
        return SessionHandoff.isRaPlayer(
            player?.id,
            player?.let { PlayerResolver.packageName(it) },
        )
    }

    private fun prefetchContinueArt() {
        if (!settings.warmResumeEnabled || sessionIsOpen()) return
        val key = continueKey() ?: return
        val id = SlotKey.romId(key) ?: return
        val rom = romEntry(id) ?: return
        val px = (settings.cardSizeDp * resources.displayMetrics.density)
            .toInt()
            .coerceAtLeast(1)
        artCache.prefetch(this, rom, px, artOverrides = settings.artOverrides)
    }

    private fun maybeWarmIdle() {
        prefetchContinueArt()
        val now = SystemClock.elapsedRealtime()
        val key = continueKey()
        if (!WarmResumePolicy.mayProbe(
                settings.warmResumeEnabled,
                sessionIsOpen(),
                key,
                continuePlayerIsRa(key),
                settings.raNetworkCommands,
                warmLastProbeMs,
                now,
            )
        ) {
            return
        }
        warmLastProbeMs = now
        val port = settings.raNetworkCmdPort
        Log.i("GGWarm", "probe")
        enqueueRaUdp(
            work = { client ->
                client.probe(port, now)
                if (client.isLinkUp()) client.status(port)
            },
            onMain = {},
        )
    }

    /** Stamp last-launched and open a play session for [key]. */
    fun noteLaunch(key: String, nowMs: Long = System.currentTimeMillis()) {
        endOpenSession(nowMs)
        openSession = SessionTracker.onLaunch(key, nowMs)
        syncAmbientEngine()
        val stamped = SessionMath.recordLaunch(
            PlayStats(
                lastLaunchedMs = settings.lastLaunchedMs,
                totalPlaytimeMs = settings.playtimeMs,
            ),
            key,
            nowMs,
        )
        updateSettings(
            settings.copy(
                lastLaunchedMs = stamped.lastLaunchedMs,
                playtimeMs = stamped.totalPlaytimeMs,
                // New launch re-enables the companion Resume chip.
                hideResumeChip = false,
            ),
            notify = false,
        )
        // Bump contentEpoch so a paused Companion activity on the launch display
        // rebuilds with the new session instead of keeping stale Now Playing chrome.
        contentEpoch++
        // Now Playing: companion should rebuild when session opens.
        Handler(Looper.getMainLooper()).post { deckState.notifyChanged() }
    }

    /**
     * User swiped the companion Resume chip away. Does **not** wipe recents;
     * only hides Resume until the next [noteLaunch]. One SETTINGS notify so
     * the chip drops without [updateSettings]'s setMode / contentEpoch path
     * (that full thrash contributed to pure-black dual panels).
     */
    fun dismissResumeChip() {
        if (settings.hideResumeChip) return
        settings = settings.copy(hideResumeChip = true)
        scheduleSettingsSave(settings)
        // SELECTION in-place: CompanionPanel.updateSelection / full path
        // re-reads hideResumeChip; avoid dual setContentView for one chip.
        Handler(Looper.getMainLooper()).post { deckState.notifySelectionRefresh() }
    }

    /** Accrue honest active playtime when returning to a deck activity. */
    fun noteReturnToLauncher(nowMs: Long = System.currentTimeMillis()) {
        val hadSession = openSession != null || sessionSurface != null
        endOpenSession(nowMs)
        if (!hadSession) return
        // Structural Now Playing / Play HUD teardown must bump contentEpoch and
        // trigger SETTINGS rebuild so paused panels never keep a stale Now Playing card.
        contentEpoch++
        Handler(Looper.getMainLooper()).post { deckState.notifyChanged() }
    }

    fun onSessionLauncherFocused(nowMs: Long = System.currentTimeMillis()) {
        val s = openSession ?: return
        applyOpenSession(SessionTracker.onLauncherFocused(s, nowMs))
    }

    fun onSessionLauncherUnfocused(nowMs: Long = System.currentTimeMillis()) {
        val s = openSession ?: return
        applyOpenSession(SessionTracker.onLauncherUnfocused(s, nowMs))
    }

    fun onSessionDeviceSleep(nowMs: Long = System.currentTimeMillis()) {
        val s = openSession ?: return
        applyOpenSession(SessionTracker.onDeviceSleep(s, nowMs))
    }

    fun onSessionDeviceWake(nowMs: Long = System.currentTimeMillis()) {
        val s = openSession ?: return
        applyOpenSession(SessionTracker.onDeviceWake(s, nowMs))
    }

    /** In-place HUD clock when pause/resume flips; no SETTINGS rebuild. */
    private fun applyOpenSession(next: OpenSession) {
        val prev = openSession
        openSession = next
        if (prev != null && prev.isActive != next.isActive) {
            deckState.notifySelectionRefresh()
        }
    }

    fun beginSession(surface: SessionSurface, nowMs: Long = System.currentTimeMillis()) {
        CompanionPanel.releaseHelperEmbeds(this)
        val reason = lastLaunchReason
        val slot = pendingWarmSlot
        lastLaunchReason = LaunchReason.OTHER
        pendingWarmSlot = null
        cancelWarmLoad()
        sessionSurface = surface
        syncAmbientEngine()
        hostClaimed = false
        hostSurface = HostSurface.HUD
        clearCinemaRing()
        val romName = SlotKey.romId(surface.key)?.let { romEntry(it)?.name }
        val appLabel = if (romName != null || SlotKey.isRom(surface.key)) {
            null
        } else {
            appLibrary().byPackage(settings)[surface.key]?.label
        }
        val title = SessionRing.titleFor(romName, appLabel, surface.key)
        val entry = SessionRingEntry(
            key = surface.key,
            playerId = surface.playerId,
            packageName = surface.packageName,
            policy = surface.policy,
            launchedAtMs = nowMs,
            title = title,
        )
        settings = settings.copy(sessionRing = SessionRing.push(settings.sessionRing, entry))
        scheduleSettingsSave(settings)
        if (surface.policy == SessionPolicy.YIELD_BOTH) {
            liveCompanions().forEach { it.closeQuietly() }
        } else {
            val sessionOwns = DualPaintPolicy.sessionOwnsCompanionDisplay(
                surface.policy,
                surface.greedy,
            )
            val playerIsRa = SessionHandoff.isRaPlayer(
                surface.playerId,
                surface.packageName,
            )
            if (WarmResumePolicy.mayAutoload(
                    settings.warmResumeLoad,
                    reason,
                    playerIsRa,
                    slot,
                    sessionOwns,
                ) && slot != null
            ) {
                pendingWarmLoadKey = surface.key
                pendingWarmLoadSlot = slot
                mainHandler.postDelayed(
                    warmLoadRunnable,
                    WarmResumePolicy.LOAD_BUDGET_MS,
                )
            }
        }
        // Ownership / surface change: re-apply FLAG_NOT_FOCUSABLE on every live deck
        // (companion stays resumed on secondary and would otherwise keep a stale flag).
        liveDeckActivities().forEach { it.applyPlayHostFocusLock() }
    }

    fun markSessionGreedy() {
        CompanionPanel.releaseHelperEmbeds(this)
        cancelWarmLoad()
        sessionSurface = sessionSurface?.copy(greedy = true)
        hostClaimed = false
        hostSurface = HostSurface.HUD
        clearCinemaRing()
        liveDeckActivities().forEach { it.applyPlayHostFocusLock() }
    }

    fun clearSessionSurface() {
        CompanionPanel.releaseHelperEmbeds(this)
        cancelWarmLoad()
        sessionSurface = null
        syncAmbientEngine()
        hostClaimed = false
        hostSurface = HostSurface.HUD
        clearCinemaRing()
        liveDeckActivities().forEach { it.applyPlayHostFocusLock() }
    }

    /**
     * Clear the active [sessionSurface] when either deck activity returns from
     * an external app on the session's launch display (or any display for
     * [SessionPolicy.YIELD_BOTH]), bumping [contentEpoch] and notifying the
     * sibling deck so Play HUD and live Resume chips tear down immediately.
     */
    fun onLaunchDisplayReturned(
        returningFromElsewhere: Boolean,
        returningDisplayId: Int?,
    ) {
        val surface = sessionSurface
        if (!com.visorcraft.ghostgalleon.rom.SessionEndPolicy.shouldClearSurfaceOnReturn(
                returningFromElsewhere = returningFromElsewhere,
                returningDisplayId = returningDisplayId,
                surfaceLaunchDisplayId = surface?.launchDisplayId,
                policy = surface?.policy,
            )
        ) {
            return
        }
        clearSessionSurface()
        contentEpoch++
        Handler(Looper.getMainLooper()).post { deckState.notifyChanged() }
    }

    private fun clearCinemaRing() {
        cinemaFrames = emptyList()
        cinemaLastSlot = null
        cinemaLastCaptureMs = 0L
        cinemaPinnedSlot = null
        clearTheaterState()
    }

    private fun clearTheaterState() {
        theaterSnap = null
        theaterRomId = null
        theaterLastPollMs = 0L
        theaterTickerTitle = null
        theaterTickerId = null
        theaterTickerUntilMs = 0L
    }

    private fun endOpenSession(nowMs: Long, explicitUserEnd: Boolean = false) {
        val s = openSession
        val endedKey = s?.key ?: sessionSurface?.key
        openSession = null
        sessionAwaitingReturn = false
        clearSessionSurface()
        if (s == null && !explicitUserEnd) return
        val updatedPlaytime = if (s != null) {
            val activeMs = SessionTracker.onReturn(s, nowMs)
            SessionTracker.commitPlaytime(
                PlayStats(
                    lastLaunchedMs = settings.lastLaunchedMs,
                    totalPlaytimeMs = settings.playtimeMs,
                ),
                s.key,
                activeMs,
            ).totalPlaytimeMs
        } else {
            settings.playtimeMs
        }
        val nextSettings = if (explicitUserEnd) {
            com.visorcraft.ghostgalleon.rom.SessionEndPolicy.applyEndedSessionSettings(
                settings = settings,
                endedKey = endedKey,
                updatedPlaytimeMs = updatedPlaytime,
            )
        } else {
            settings.copy(
                lastLaunchedMs = settings.lastLaunchedMs,
                playtimeMs = updatedPlaytime,
            )
        }
        updateSettings(nextSettings, notify = false)
    }

    // Live BaseDeckActivity instances, one per display task. The set is the
    // authority: an entry is removed in onActivityDestroyed before any
    // requestExitAll cascade runs, so reentrant finish() calls are no-ops.
    private val liveDeckActivities = mutableSetOf<BaseDeckActivity>()

    /**
     * Sole CompanionActivity allowed to paint / redirect. Claimed in
     * [CompanionActivity.onCreate] *before* lifecycle callbacks register the
     * instance — without this, SECONDARY_HOME MULTIPLE_TASK storms each miss
     * liveCompanions() and thrash the main thread (ANR + pure-black panels).
     */
    private val companionSeatLock = Any()
    @Volatile
    private var companionSeat: CompanionActivity? = null

    /**
     * @return true if [claimant] now holds the sole companion seat.
     * False → caller must absorb (finish without paint).
     */
    fun tryClaimCompanionSeat(claimant: CompanionActivity): Boolean {
        val displaced: CompanionActivity?
        synchronized(companionSeatLock) {
            val cur = companionSeat
            if (cur === claimant) return true
            if (cur != null && !cur.isFinishing && !cur.isDestroyed) {
                if (!com.visorcraft.ghostgalleon.ui.DualPaintPolicy.shouldPromoteSecondaryHomeSeat(
                        incomingIsSecondaryHome = claimant.isSecondaryHomeTask,
                        holderIsSecondaryHome = cur.isSecondaryHomeTask,
                    )
                ) {
                    return false
                }
                displaced = cur
            } else {
                displaced = null
            }
            companionSeat = claimant
        }
        displaced?.closeQuietly()
        return true
    }

    fun releaseCompanionSeat(claimant: CompanionActivity) {
        synchronized(companionSeatLock) {
            if (companionSeat === claimant) companionSeat = null
        }
    }

    /** Non-finishing seat holder, if any (may not yet be STARTED). */
    fun companionSeatHolder(): CompanionActivity? {
        val cur = companionSeat
        return if (cur != null && !cur.isFinishing && !cur.isDestroyed) cur else null
    }

    override fun onCreate() {
        super.onCreate()
        // Package-rename bridge: BlackPearl update with EXPORT_MIGRATE_ON_BOOT
        // dumps private data to external files; Ghost Galleon then imports
        // from migrate-import/ before the first settings load.
        if (BuildConfig.EXPORT_MIGRATE_ON_BOOT) {
            runCatching { DataMigrator.exportToExternal(this) }
        } else {
            runCatching { DataMigrator.tryImportFromExternal(this) }
        }
        val userUnlocked = runCatching {
            getSystemService(android.os.UserManager::class.java)?.isUserUnlocked ?: true
        }.getOrDefault(true)
        val hadSavedSettings = if (userUnlocked) settingsStore.exists() else true
        settings = settingsStore.load()
        if (com.visorcraft.ghostgalleon.settings.StarterPins.shouldSeed(
                settings,
                hadSavedSettings = hadSavedSettings,
                userUnlocked = userUnlocked,
            )
        ) {
            runCatching {
                val matchedProfileId = runCatching {
                    DeviceProfileCatalog.matchProfile(AndroidDisplayProbe.read(this))?.id
                }.getOrNull()
                val installed = appLibrary().all(settings).mapTo(HashSet()) { it.packageName }
                val seeded = com.visorcraft.ghostgalleon.settings.StarterPins.apply(
                    settings,
                    installed,
                    matchedProfileId = matchedProfileId,
                )
                if (seeded != settings) {
                    settings = seeded
                    settingsStore.save(seeded)
                }
            }
        }
        // Install any persisted platform pack before ROM scans / launches.
        runCatching {
            if (platformPackStore.loadIntoRegistry()) {
                launchablePlatformIdsCache = null
                clearInstalledPackageCache()
            }
        }
        deckState = DeckState()
        deckState.setMode(settings.defaultMode)
        // Cold-start sidecar caches stay off the main thread so first paint is never stalled;
        // single-threaded RA_IO / SETTINGS_IO serialize disk loads before any subsequent saves.
        RA_IO.execute { loadRaCacheFile() }
        SETTINGS_IO.execute {
            loadSgdbMissFile()
            loadSgdbPicksFile()
        }
        // Topology-driven primary (secondary prefer on Sugar Auto); not raw primaryDisplay.
        refreshDisplayConfig()
        registerDisplayListener()
        registerUpsideDownListener()
        registerHingeSensor()
        // Disk index before any deck paints or cold-start seed.
        loadRomIndexBlocking()
        // Cold-start hero seed: prefer Continue key when known, else slot 0.
        // Do not auto-launch — selection only so the companion shows the game.
        seedColdStartSelection()
        // PM query off the UI thread before decks paint.
        prewarmAppLibrary()
        // Off-UI SFX synthesis/cache check & SoundPool warm-up (never blocks first paint).
        soundEngine.warmUp()
        // Lazy 20k-title arcade TSV: decompress ONLY when arcade ROMs actually exist.
        val bootRoms = romEntries
        if (RomIdentities.hasArcadeEntries(bootRoms)) {
            ROM_IO.execute {
                ensureBundledArcadeTitlesLoaded()
                loadArcadeDatOverlay()
                rematchArcadeLibraryOffPaint()
            }
        }
        // Path index is already live; hashes run on dedicated low-priority IDENT_IO so
        // ROM_IO (Save Ferry / RAM Lenses / rescans) is never starved.
        scheduleIdentityRefresh(bootRoms, retryFailed = false)
        // Bundled + optional SAF lens pack; zero bundled games is fine.
        reloadLenses()
        registerPackageChangeReceiver()
        registerActivityLifecycleCallbacks(object : ActivityLifecycleCallbacks {
            override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) {
                if (activity is BaseDeckActivity) liveDeckActivities.add(activity)
            }

            override fun onActivityDestroyed(activity: Activity) {
                if (activity is BaseDeckActivity) liveDeckActivities.remove(activity)
                if (isTrackedAppActivity(activity) && startedAppActivities.remove(activity)) {
                    activeAppActivityCount = startedAppActivities.size
                    if (activeAppActivityCount == 0) {
                        soundEngine.onAppBackgrounded()
                    }
                    syncAmbientEngine()
                }
            }

            override fun onActivityStarted(activity: Activity) {
                if (isTrackedAppActivity(activity)) {
                    val wasBackgrounded = startedAppActivities.isEmpty()
                    startedAppActivities.add(activity)
                    activeAppActivityCount = startedAppActivities.size
                    if (wasBackgrounded && activeAppActivityCount > 0) {
                        soundEngine.onAppForegrounded()
                    }
                    syncAmbientEngine()
                }
                if (activity is BaseDeckActivity) {
                    liveDeckCount++
                    if (liveDeckCount == 1) {
                        maybeWarmIdle()
                        if (openSession != null) {
                            // Returning to launcher after all decks were stopped.
                            sessionAwaitingReturn = true
                        }
                    }
                }
            }
            override fun onActivityResumed(activity: Activity) {
                if (activity is BaseDeckActivity) {
                    onSessionLauncherFocused()
                    if (sessionAwaitingReturn && openSession != null) {
                        // Still in session but launcher is focused again:
                        // keep session open for Now Playing; only end when
                        // the user starts a new launch or we explicitly clear.
                        // Honest pause already applied via onSessionLauncherFocused.
                        sessionAwaitingReturn = false
                    }
                }
            }
            override fun onActivityPaused(activity: Activity) {}
            override fun onActivityStopped(activity: Activity) {
                if (activity is BaseDeckActivity) {
                    liveDeckCount = (liveDeckCount - 1).coerceAtLeast(0)
                    if (liveDeckCount == 0 && openSession != null) {
                        onSessionLauncherUnfocused()
                        sessionAwaitingReturn = true
                    }
                }
                if (isTrackedAppActivity(activity) && startedAppActivities.remove(activity)) {
                    activeAppActivityCount = startedAppActivities.size
                    if (activeAppActivityCount == 0) {
                        soundEngine.onAppBackgrounded()
                    }
                    syncAmbientEngine()
                }
            }
            override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) {}
        })
        // Honest sleep/wake: pair SCREEN_OFF with SCREEN_ON so pausedForSleep
        // cannot stick forever (TRIM_MEMORY_UI_HIDDEN is NOT screen-off).
        val screenFilter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_SCREEN_ON)
        }
        val screenReceiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) {
                when (intent?.action) {
                    Intent.ACTION_SCREEN_OFF -> {
                        isDeviceScreenOff = true
                        onSessionDeviceSleep()
                        soundEngine.onScreenOff()
                        _ambientEngine?.onScreenOff()
                    }
                    Intent.ACTION_SCREEN_ON -> {
                        isDeviceScreenOff = false
                        onSessionDeviceWake()
                        syncAmbientEngine()
                    }
                }
            }
        }
        if (Build.VERSION.SDK_INT >= 33) {
            registerReceiver(screenReceiver, screenFilter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            @Suppress("UnspecifiedRegisterReceiverFlag")
            registerReceiver(screenReceiver, screenFilter)
        }
    }

    /**
     * Explicitly end the open session: commit playtime, drop Now Playing /
     * session ring entry / immediate Resume chip, reclaim the launch display
     * if the app is still foreground on the other panel, and stop its
     * background process on a best-effort basis.
     */
    fun clearOpenSession(nowMs: Long = System.currentTimeMillis()) {
        val endedKey = openSession?.key ?: sessionSurface?.key
        val surfacePkg = sessionSurface?.packageName
        val launchDisplayId = sessionSurface?.launchDisplayId
        val ringPkg = endedKey?.let { key ->
            settings.sessionRing.firstOrNull { it.key == key }?.packageName
        }
        val targetPkg = com.visorcraft.ghostgalleon.rom.SessionEndPolicy.killTargetPackage(
            surfacePackage = surfacePkg,
            openSessionKey = endedKey,
            ringPackage = ringPkg,
            selfPackage = packageName,
        )
        val shouldReclaim = com.visorcraft.ghostgalleon.rom.SessionEndPolicy.shouldReclaimLaunchDisplay(
            dualMode = displayConfig.mode == SurfaceMode.DUAL,
            launchDisplayId = launchDisplayId,
        )
        endOpenSession(nowMs, explicitUserEnd = true)
        contentEpoch++
        deckState.notifyChanged()
        if (shouldReclaim && launchDisplayId != null) {
            reclaimLaunchDisplay(launchDisplayId)
            if (targetPkg != null) {
                mainHandler.postDelayed({ killBackgroundProcess(targetPkg) }, 250L)
            }
        } else if (targetPkg != null) {
            killBackgroundProcess(targetPkg)
        }
    }

    private fun reclaimLaunchDisplay(displayId: Int) {
        if (!AndroidDisplayProbe.hasDisplay(this, displayId)) return
        val holdsHome = Build.VERSION.SDK_INT >= 29 &&
            runCatching {
                getSystemService(android.app.role.RoleManager::class.java)
                    ?.isRoleHeld(android.app.role.RoleManager.ROLE_HOME) == true
            }.getOrDefault(false)
        val intent = if (displayId == android.view.Display.DEFAULT_DISPLAY) {
            Intent(this, com.visorcraft.ghostgalleon.ui.MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        } else if (holdsHome) {
            Intent(Intent.ACTION_MAIN)
                .addCategory(Intent.CATEGORY_SECONDARY_HOME)
                .setClass(this, CompanionActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        } else {
            Intent(this, CompanionActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val options = android.app.ActivityOptions.makeBasic().setLaunchDisplayId(displayId)
        val launcherCtx: android.content.Context =
            liveDeckActivities().firstOrNull { !it.isFinishing && !it.isDestroyed } ?: this
        runCatching { launcherCtx.startActivity(intent, options.toBundle()) }
    }

    private fun killBackgroundProcess(pkg: String) {
        runCatching {
            val am = getSystemService(android.app.ActivityManager::class.java)
            am?.killBackgroundProcesses(pkg)
        }
    }

    /**
     * Cold-start hero selection: first filled grid slot (curated home order),
     * not last-launched. Continue stays an explicit user action (chip / Quick
     * Panel). Never launches.
     */
    private fun seedColdStartSelection() {
        val key = com.visorcraft.ghostgalleon.library.LibraryBrowse.coldStartKey(
            gridSlots = settings.gridSlots,
            dockSlots = settings.dockSlots,
            lastLaunchedMs = settings.lastLaunchedMs,
        ) ?: return
        val idx = settings.gridSlots.indexOf(key)
        if (idx >= 0) deckState.selectSlot(idx, key)
        else deckState.select(key)
    }

    /** The currently live CompanionActivity, if any. */
    fun liveCompanion(): CompanionActivity? = liveCompanions().firstOrNull()

    /** All live CompanionActivity instances, oldest first. The ROM's
     *  SECONDARY_HOME starts can spawn duplicates despite singleInstance. */
    fun liveCompanions(): List<CompanionActivity> =
        liveDeckActivities.filterIsInstance<CompanionActivity>()

    /** Finish every other live deck activity; called when one deck exits. */
    fun requestExitAll(except: BaseDeckActivity) {
        flushSettingsBlocking()
        sgdbMissDebouncer.flushBlocking()
        val engineToRelease = synchronized(ambientEngineLock) {
            val cur = _ambientEngine
            _ambientEngine = null
            cur
        }
        engineToRelease?.release()
        videoPreviewAudioTracker.reset()
        liveDeckActivities.filter { it !== except && !it.isFinishing }
            .forEach { it.finish() }
    }

    /**
     * @param notify when true, notifies decks. [chromeOnly] uses
     * [DeckState.notifyChromeRefresh] (in-place rebind) instead of a full
     * SETTINGS dual rebuild — for browse chrome, card size, accent-only.
     */
    fun updateSettings(s: Settings, notify: Boolean = true, chromeOnly: Boolean = false) {
        val displayPolicyChanged =
            s.deviceProfileId != settings.deviceProfileId ||
                s.interactiveDisplayMode != settings.interactiveDisplayMode ||
                s.orientationMode != settings.orientationMode ||
                s.userPinnedPrimaryId != settings.userPinnedPrimaryId
        val modeChanged = s.defaultMode != settings.defaultMode
        val audioChanged = audioSettingsChanged(settings, s)
        val ambientChanged = ambientSettingsChanged(settings, s)
        val drawerRelevant = drawerRelevantSettingsChanged(settings, s)
        settings = s
        if (audioChanged) {
            soundEngine.syncWithSettings()
        }
        if (ambientChanged) {
            syncAmbientEngine()
        }
        // Debounced async persist — every favorite/dock/launch used to
        // block the main thread on pretty-printed JSON IO.
        scheduleSettingsSave(s)
        // contentEpoch + drawer cache only when app/ROM listing inputs change
        // (not on every chrome-only or favorite-adjacent write that doesn't
        // affect the all-apps drawer rows).
        if (drawerRelevant || (!chromeOnly && notify)) {
            contentEpoch++
            if (drawerRelevant) invalidateDrawerListCache()
            invalidateBrowseChipCache()
        }
        if (displayPolicyChanged) refreshDisplayConfig()
        if (notify) {
            if (chromeOnly && !modeChanged && !displayPolicyChanged) {
                deckState.notifyChromeRefresh()
            } else {
                deckState.setMode(s.defaultMode)
                deckState.notifyChanged()
            }
        }
    }

    /**
     * Fields that change all-apps drawer row membership or labels.
     * Pure relative compare — avoids thrashing DrawerListCache on chrome.
     */
    private fun drawerRelevantSettingsChanged(prev: Settings, next: Settings): Boolean =
        prev.hiddenPackages != next.hiddenPackages ||
            prev.hiddenRomIds != next.hiddenRomIds ||
            prev.customNames != next.customNames ||
            prev.romNames != next.romNames ||
            prev.customIcons != next.customIcons ||
            prev.romTreeUris != next.romTreeUris

    private fun audioSettingsChanged(prev: Settings, next: Settings): Boolean =
        prev.themePackId != next.themePackId ||
            prev.soundEnabled != next.soundEnabled ||
            prev.soundPack != next.soundPack ||
            prev.sfxVolume != next.sfxVolume ||
            prev.audioRespectMusic != next.audioRespectMusic ||
            prev.audioRespectRinger != next.audioRespectRinger ||
            prev.bootChimeEnabled != next.bootChimeEnabled ||
            prev.raAchievementChime != next.raAchievementChime ||
            prev.videoPreviewAudio != next.videoPreviewAudio ||
            prev.customSoundPackUri != next.customSoundPackUri

    private fun ambientSettingsChanged(prev: Settings, next: Settings): Boolean =
        prev.themePackId != next.themePackId ||
            prev.soundEnabled != next.soundEnabled ||
            prev.soundPack != next.soundPack ||
            prev.ambientEnabled != next.ambientEnabled ||
            prev.ambientVolume != next.ambientVolume ||
            prev.audioRespectMusic != next.audioRespectMusic ||
            prev.audioRespectRinger != next.audioRespectRinger

    /**
     * Shared installed-app catalog (PM query is expensive). Pre-warmed on a
     * background thread at process start; decks reuse this instance so the
     * first paint rarely blocks on queryIntentActivities.
     */
    fun appLibrary(): AppLibrary {
        sharedAppLibrary.get()?.let { return it }
        // Race: prewarm not finished — build once under lock and publish.
        synchronized(appLibraryLock) {
            sharedAppLibrary.get()?.let { return it }
            val lib = AppLibrary(PackageManagerAppsSource(packageManager, packageName))
            lib.warm()
            sharedAppLibrary.set(lib)
            return lib
        }
    }

    /** Drop app cache after install/uninstall (next [appLibrary] re-queries). */
    fun invalidateAppLibrary() {
        sharedAppLibrary.set(null)
        com.visorcraft.ghostgalleon.rom.clearInstalledPackageCache()
        launchablePlatformIdsCache = null
        invalidateDrawerListCache()
        invalidateBrowseChipCache()
    }

    /**
     * Cached result of launchable-only platform filter (package installs).
     * Cleared on [invalidateAppLibrary] / pack overlay change.
     */
    @Volatile
    private var launchablePlatformIdsCache: Set<String>? = null

    /** Platforms with at least one installed player; null when filter off. */
    fun launchablePlatformIds(launchableOnly: Boolean): Set<String>? {
        if (!launchableOnly) return null
        launchablePlatformIdsCache?.let { return it }
        val byPlatform = playerPackagesByPlatform()
        val installed = byPlatform.values.flatten()
            .filter { packageManager.isInstalled(it) }
            .toSet()
        val ids = com.visorcraft.ghostgalleon.library.LibraryBrowse.launchablePlatformIds(
            byPlatform,
            installed,
        )
        launchablePlatformIdsCache = ids
        return ids
    }

    private fun playerPackagesByPlatform(): Map<String, List<String>> {
        // Rebuild when pack overlay may have changed (cheap vs PM queries).
        return Platforms.ALL.associate { platform ->
            platform.id to platform.players.map {
                com.visorcraft.ghostgalleon.rom.PlayerResolver.packageName(it)
            }
        }
    }

    private val settingsFlushLock = Any()

    /**
     * Flush any debounced settings write without blocking the UI thread (call
     * from activity onPause). Cancels the debounce timer and dispatches an
     * immediate save onto single-threaded [SETTINGS_IO].
     */
    fun flushSettingsNow() {
        mainHandler.removeCallbacks(persistSettingsRunnable)
        // Nothing dirty: skip a full JSON rewrite on every pause / launch.
        if (pendingSettingsSave.get() == null) return
        SETTINGS_IO.execute { drainPendingSettingsSave() }
    }

    /**
     * Synchronous flush reserved for explicit process exit ([requestExitAll]).
     * Serialized with [SETTINGS_IO] via [settingsFlushLock] so a newer snapshot
     * can never be overwritten by an older queued flush.
     */
    private fun flushSettingsBlocking() {
        mainHandler.removeCallbacks(persistSettingsRunnable)
        drainPendingSettingsSave()
    }

    private fun drainPendingSettingsSave() {
        synchronized(settingsFlushLock) {
            val snapshot = pendingSettingsSave.getAndSet(null) ?: return
            runCatching { settingsStore.save(snapshot) }
        }
    }

    private fun scheduleSettingsSave(s: Settings) {
        pendingSettingsSave.set(s)
        mainHandler.removeCallbacks(persistSettingsRunnable)
        mainHandler.postDelayed(persistSettingsRunnable, SETTINGS_SAVE_DEBOUNCE_MS)
    }

    private val persistSettingsRunnable = Runnable {
        if (pendingSettingsSave.get() == null) return@Runnable
        SETTINGS_IO.execute { drainPendingSettingsSave() }
    }

    /** Interactive (PRIMARY-role) deck activity, if any is live. */
    fun primaryDeckActivity(): BaseDeckActivity? =
        liveDeckActivities.firstOrNull { activity ->
            !activity.isFinishing &&
                DisplayRole.roleFor(
                    activity.currentDisplayId() ?: -1,
                    deckState,
                ) == DisplayRole.PRIMARY
        }

    /** All live deck activities (Main + Companion). */
    fun liveDeckActivities(): List<BaseDeckActivity> =
        liveDeckActivities.filter { !it.isFinishing }

    private fun prewarmAppLibrary() {
        if (sharedAppLibrary.get() != null) return
        APP_IO.execute {
            runCatching {
                val lib = AppLibrary(PackageManagerAppsSource(packageManager, packageName))
                lib.warm()
                sharedAppLibrary.compareAndSet(null, lib)
            }
        }
    }

    private fun registerPackageChangeReceiver() {
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_PACKAGE_ADDED)
            addAction(Intent.ACTION_PACKAGE_REMOVED)
            addAction(Intent.ACTION_PACKAGE_REPLACED)
            addAction(Intent.ACTION_PACKAGE_CHANGED)
            addDataScheme("package")
        }
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) {
                val pkg = intent?.data?.schemeSpecificPart?.takeIf { it.isNotBlank() }
                com.visorcraft.ghostgalleon.ui.deck.AppIconLoader.invalidateShared(pkg)
                invalidateAppLibrary()
                prewarmAppLibrary()
            }
        }
        if (Build.VERSION.SDK_INT >= 33) {
            registerReceiver(receiver, filter, Context.RECEIVER_EXPORTED)
        } else {
            @Suppress("DEPRECATION")
            registerReceiver(receiver, filter)
        }
    }

    private val sharedAppLibrary = AtomicReference<AppLibrary?>(null)
    private val appLibraryLock = Any()
    private val pendingSettingsSave = AtomicReference<Settings?>(null)
    private val mainHandler = Handler(Looper.getMainLooper())

    private companion object {
        val ROM_IO = Executors.newSingleThreadExecutor()
        val IDENT_IO = Executors.newSingleThreadExecutor { runnable ->
            Thread(
                {
                    android.os.Process.setThreadPriority(
                        android.os.Process.THREAD_PRIORITY_BACKGROUND,
                    )
                    runnable.run()
                },
                "GG_IDENT_IO",
            ).apply { isDaemon = true }
        }
        val RA_IO = Executors.newSingleThreadExecutor()
        val APP_IO = Executors.newSingleThreadExecutor()
        val SETTINGS_IO = Executors.newSingleThreadExecutor()
        // Slightly longer debounce: bulk multi-select / favorite storms
        // coalesce into fewer disk writes without feeling laggy on pause flush.
        const val SETTINGS_SAVE_DEBOUNCE_MS = 180L
        /** [Sensor.TYPE_HINGE_ANGLE] (API 30+). */
        const val TYPE_HINGE_ANGLE = 36
        /** [Sensor.TYPE_DEVICE_ORIENTATION]. Same sensor the top panel follows. */
        const val TYPE_DEVICE_ORIENTATION = 27
        const val GG_ORIENT = "GGOrient"
        const val SAMPLE_CHUNK_BYTES = 64 * 1024
        const val IDENT_TAG = "GGIdent"
        const val FERRY_TAG = "GGFerry"
        const val THEATER_TICKER_MS = 4_000L
    }
}
