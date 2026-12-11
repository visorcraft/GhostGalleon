package com.visorcraft.ghostgalleon.settings

import com.visorcraft.ghostgalleon.audio.SoundPackId
import com.visorcraft.ghostgalleon.input.SeatAnchor
import com.visorcraft.ghostgalleon.rom.SessionRingEntry
import com.visorcraft.ghostgalleon.rom.StagePlot
import com.visorcraft.ghostgalleon.state.UIMode

data class Settings(
    /** Legacy store field. Visual theme is [themePackId] / [ThemePack]. */
    val theme: String = "dark",
    val accentColor: Int = 0xFF3F51B5.toInt(),
    /** Legacy store field. Deck fill is [wallpaperUri] or platform tint. */
    val background: String = "solid",
    val gridColumns: Int = 5,
    val iconSizeDp: Int = 72,
    /** Game Mode carousel card size (dp). User-adjustable in Settings. */
    val cardSizeDp: Int = 200,
    val defaultMode: UIMode = UIMode.GRID,
    val primaryDisplay: Int = 1,
    val gyroEnabled: Boolean = true,
    val angleLock: Boolean = false,
    val haptics: Boolean = true,
    val showHints: Boolean = true,
    val showLabels: Boolean = true,
    // Grid scroll axis: "vertical" (default) or "horizontal" (3DS-style
    // left-to-right page flipping).
    val gridDirection: String = "vertical",
    // SAF-persisted image URI drawn dimmed behind the grid; null = black.
    val wallpaperUri: String? = null,
    // SAF tree grants for ROM folders (persistable read permission held per
    // entry); scanned by RomScanner.
    val romTreeUris: List<String> = emptyList(),
    // SteamGridDB API key for the optional "download missing artwork"
    // scraper (Settings → Library); null = not set, scraper row disabled.
    val sgdbApiKey: String? = null,
    // Auto-growing dock (schema v6): canonical in-memory form is CAPACITY
    // (9) entries — filled keys in slot order first, trailing nulls. The
    // store persists only the filled keys; the bar renders
    // DockSlots.visibleCount slots (max(4, min(filled+1, 9))), empty slots
    // showing as "+" placeholders that open the picker. v4/v5 fixed-slot
    // lists and v3 dockPackages migrate via DockSlots.compact.
    val dockSlots: List<String?> = DockSlots.blank(),
    // Curated grid: ordered fixed-size slots, null = blank. The grid shows
    // exactly these slots, never the full installed-app list.
    val gridSlots: List<String?> = GridSlots.blank(),
    val hiddenPackages: Set<String> = emptySet(),
    // User-hidden ROM entry ids (not Switch dedupe). Hidden from carousel /
    // picker / platform chips; grid/dock slots still resolve and launch.
    // Within schema v8 (optional field; no bump).
    val hiddenRomIds: Set<String> = emptySet(),
    // Per-app display overrides, keyed by package name. customNames replaces
    // the label everywhere labels resolve (grid/picker/carousel/hero);
    // customIcons holds a SAF-persisted image URI rendered instead of the
    // package icon. Both added within schema v3, no bump.
    val customNames: Map<String, String> = emptyMap(),
    val customIcons: Map<String, String> = emptyMap(),
    /**
     * Per-ROM display names keyed by [com.visorcraft.ghostgalleon.rom.RomEntry.id].
     * Within schema v8; absent on disk → empty.
     */
    val romNames: Map<String, String> = emptyMap(),
    // Android KeyEvent keyCode -> Action
    val keyMap: Map<Int, Action> = DEFAULT_KEY_MAP,
    // --- schema v5: library browse / play / collections / players / art ---
    // Slot keys (package or "rom:<id>") -> last launch epoch ms.
    val lastLaunchedMs: Map<String, Long> = emptyMap(),
    /**
     * User dismissed the companion Resume chip (swipe). Stays hidden until the
     * next real launch ([GhostGalleonApp.noteLaunch] clears it). Recents /
     * lastLaunchedMs are not wiped. Within schema v8; optional on disk.
     */
    val hideResumeChip: Boolean = false,
    // Slot keys -> accumulated playtime ms across sessions.
    val playtimeMs: Map<String, Long> = emptyMap(),
    // platformId -> preferred PlayerTemplate.id
    val defaultPlayers: Map<String, String> = emptyMap(),
    // romId -> SAF image URI override (wins over scanner artUri)
    val artOverrides: Map<String, String> = emptyMap(),
    // Slot keys marked favorite
    val favorites: Set<String> = emptySet(),
    // Named collections: name -> ordered slot keys
    val collections: Map<String, List<String>> = emptyMap(),
    // First-run / empty-library setup card dismissed (within schema v6).
    val setupDismissed: Boolean = false,
    /**
     * One-time Resume + status-pill discover card dismissed (within schema v8,
     * optional; no bump).
     */
    val chromeDiscoverDismissed: Boolean = false,
    /** SteamGridDB scrape: Wi‑Fi only (refuse metered/cellular). Default on. */
    val scrapeWifiOnly: Boolean = true,
    /**
     * Pause SGDB scrape at or below this battery percent when not charging.
     * 0 disables. Default 15.
     */
    val scrapePauseBelowBattery: Int = 15,
    // --- schema v7: companion roles, profiles, folders, themes, RA ---
    // Companion panel role: HERO | NOW_PLAYING | PERF_HUD | PINNED_APP
    val companionRole: String = CompanionRole.HERO.name,
    val companionPinnedPackage: String? = null,
    // rom entry id → PlayerTemplate.id override
    val romProfiles: Map<String, String> = emptyMap(),
    // folder id → FolderSpec (name + ordered member keys)
    val folders: Map<String, FolderSpec> = emptyMap(),
    // Built-in theme pack id (ghost | threeds | oled | neon) or custom id
    val themePackId: String = ThemePack.GHOST.id,
    // Optional imported theme JSON; when valid, overrides built-in tokens
    val themeCustomJson: String? = null,
    // Optional RetroAchievements API key + username (like sgdbApiKey)
    val raApiKey: String? = null,
    val raUsername: String? = null,
    // --- schema v8: portable display topology ---
    // Device profile catalog id: auto | onex-sugar | generic-dual | single
    val deviceProfileId: String = "auto",
    // Interactive display: auto | default | secondary | id:<n>
    val interactiveDisplayMode: String = "auto",
    // Orientation: auto | sensor_landscape | lock_landscape
    val orientationMode: String = "auto",
    // Sticky pin after manual swap; null = follow profile/auto
    val userPinnedPrimaryId: Int? = null,
    /**
     * Optional Game Mode / Quick Panel / deck chrome. Absent on disk → [BrowseChrome.MINIMAL]
     * (within schema v8; no bump). Power users enable extras in Settings → Display & Grid.
     */
    val browseChrome: BrowseChrome = BrowseChrome.MINIMAL,
    /**
     * Recent library search queries (newest first). Long-press Search / Search
     * dialog history. Absent on disk → empty (within schema v8; no bump).
     */
    val searchHistory: List<String> = emptyList(),
    /**
     * Analog stick deadzone percent (20–80). Release = n/100; engage = n+20.
     * Within schema v8; absent on disk → 50 (legacy 0.50 / 0.70).
     */
    val stickDeadzone: Int = 50,
    /**
     * True after first-run layout seeding (or dual-display skip). Within
     * schema v8; absent on disk → false.
     */
    val layoutSeeded: Boolean = false,
    /**
     * True after first-run starter grid pin seeding. Within schema v11
     * (additive, optional on disk; absent → false).
     */
    val starterPinsSeeded: Boolean = false,
    // --- schema v9: session ring + black-companion detect + RA network cmds ---
    val sessionRing: List<SessionRingEntry> = emptyList(),
    val detectBlackCompanion: Boolean = true,
    val raNetworkCommands: Boolean = false,
    val raNetworkCmdPort: Int = 55355,
    // --- schema v10: owned-surface input host, stage plots, yield, RAM lenses ---
    val inputHostTimeoutMs: Int = 8000,
    val inputAssistEnabled: Boolean = false,
    val raHandoffSave: Boolean = true,
    val stagePlots: Map<String, StagePlot> = emptyMap(),
    val packageYield: Map<String, Boolean> = emptyMap(),
    val winlatorCockpit: Boolean = true,
    val ramLensesEnabled: Boolean = false,
    val ramLensPackUri: String? = null,
    val stackClones: Boolean = false,
    // --- schema v11: play-host depth (trackers, cinema, theater, seat, ferry, posture, helper, warm) ---
    val ramTrackersEnabled: Boolean = true,
    val raCinemaEnabled: Boolean = false,
    val raCinemaIntervalMs: Int = 60_000,
    val raTheaterEnabled: Boolean = false,
    val raTheaterPollMs: Int = 60_000,
    val raSecondSeat: Boolean = false,
    val raSeatAnchors: List<SeatAnchor> = emptyList(),
    val saveFerryEnabled: Boolean = true,
    val postureAware: Boolean = true,
    val postureSuggestYield: Boolean = false,
    val playHostHelperPackage: String? = null,
    val romHelpers: Map<String, String> = emptyMap(),
    val warmResumeEnabled: Boolean = true,
    val warmResumeLoad: Boolean = false,
    // --- within schema v11: additive audio & soundscape fields (optional on disk) ---
    val soundEnabled: Boolean = true,
    val soundPack: String = SoundPackId.AUTO.id,
    val sfxVolume: Int = 75,
    val ambientEnabled: Boolean = false,
    val ambientVolume: Int = 35,
    val bootChimeEnabled: Boolean = true,
    val raAchievementChime: Boolean = true,
    val videoPreviewAudio: Boolean = false,
    val audioRespectMusic: Boolean = true,
    val audioRespectRinger: Boolean = true,
    val customSoundPackUri: String = "",
    val schemaVersion: Int = 11,
) {
    companion object {
        val DEFAULT_KEY_MAP: Map<Int, Action> = mapOf(
            19 to Action.NAV_UP,       // KEYCODE_DPAD_UP
            20 to Action.NAV_DOWN,     // KEYCODE_DPAD_DOWN
            21 to Action.NAV_LEFT,     // KEYCODE_DPAD_LEFT
            22 to Action.NAV_RIGHT,    // KEYCODE_DPAD_RIGHT
            23 to Action.CONFIRM,      // KEYCODE_DPAD_CENTER
            66 to Action.CONFIRM,      // KEYCODE_ENTER
            96 to Action.CONFIRM,      // KEYCODE_BUTTON_A
            4 to Action.BACK,          // KEYCODE_BACK
            97 to Action.BACK,         // KEYCODE_BUTTON_B
            99 to Action.SWAP_SCREENS, // KEYCODE_BUTTON_X
            100 to Action.TOGGLE_MODE, // KEYCODE_BUTTON_Y
            108 to Action.OPEN_SETTINGS, // KEYCODE_BUTTON_START
            102 to Action.PAGE_PREV,   // KEYCODE_BUTTON_L1
            103 to Action.PAGE_NEXT,   // KEYCODE_BUTTON_R1
            109 to Action.OPEN_QUICK_PANEL, // KEYCODE_BUTTON_SELECT
            104 to Action.SEARCH_LIBRARY, // KEYCODE_BUTTON_L2
            105 to Action.TOGGLE_FAVORITE, // KEYCODE_BUTTON_R2
            106 to Action.SHOW_DETAILS, // KEYCODE_BUTTON_THUMBL
        )
        val DEFAULT = Settings()
    }
}
