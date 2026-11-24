package io.github.akonan.tachyon.core.config

import io.github.akonan.tachyon.core.action.Action
import io.github.akonan.tachyon.core.action.Gesture
import io.github.akonan.tachyon.core.action.HardwareKey

/** Fully parsed and validated launcher configuration. Immutable; replaced wholesale on reload. */
data class LauncherConfig(
    val version: Int,
    val home: HomeConfig,
    val search: SearchConfig,
    val gestures: Map<Gesture, Action>,
    val keys: Map<HardwareKey, Action>,
    val modes: List<ModeConfig>,
    /** Mode active on first run (state remembers later switches). */
    val defaultMode: String?,
    /** Custom actions shown in search with type label "Action". */
    val actions: List<CustomAction>,
    /** Custom commands shown under ">" with type label "Command". */
    val commands: List<CustomAction>,
    /** Include the built-in command list (reload, refresh, lock, ...) under ">". */
    val builtinCommands: Boolean,
    /** Include the system settings catalog in search. */
    val settings: Boolean,
    val dashboard: DashboardConfig,
    /**
     * Raw Android keycodes bound in `keys` (`"code:287": action`), for keys without a name such
     * as the Palma smart key; find the code with the Key tester (`> keys`).
     */
    val keyCodes: Map<Int, Action> = emptyMap(),
    /** Keycodes treated as the smart key (`keys.smartKeyCodes`); they use smartKey/smartKeyLong. */
    val smartKeyCodes: Set<Int> = emptySet(),
    /** E-ink repaint policy (`eink`): damage, coalescing, tap guard. */
    val eink: EinkConfig = EinkConfig(),
    /** Boox sleep-screen dashboard (`lockscreen`); off by default. */
    val lockscreen: LockscreenConfig = LockscreenConfig(),
) {
    fun mode(id: String?): ModeConfig? = if (id == null) null else modes.firstOrNull { it.id == id }

    /** Custom action or command by id (target of [Action.Ref]). */
    fun customAction(id: String): CustomAction? =
        actions.firstOrNull { it.id == id } ?: commands.firstOrNull { it.id == id }
}

enum class Alignment { LEFT, CENTER, RIGHT }

data class HomeConfig(
    val showDate: Boolean,
    val showClock: Boolean,
    val showBattery: Boolean,
    /** Show the Android status/notification bar on Home. */
    val showStatusBar: Boolean,
    val alignment: Alignment,
    val bold: Boolean,
    /** java.time pattern for the date line, e.g. "EEE d MMMM". */
    val dateFormat: String,
    val clock24h: Boolean,
    /** Hint line under the search bar; null hides it. */
    val hint: String?,
    val pins: List<PinSpec>,
    /**
     * How the launcher window is drawn (`home.renderer`). [Renderer.WINDOW] is the default;
     * the legacy boolean `home.softwareRendering` maps true -> LAYER, false -> GPU.
     * See [Renderer] and docs/performance.md for the measurements behind each mode.
     */
    val renderer: Renderer = Renderer.WINDOW,
    /**
     * HOME pressed while Home is already showing (no query, nothing selected) opens search with
     * the keyboard (`home.homeOpensSearch`); a second HOME closes it again.
     */
    val homeOpensSearch: Boolean = true,
    /**
     * HOME without the system transition (`home.jumpCut`). Only acts when Tachyon is the device's
     * digital assistant app, on an LCD panel, with system animations on; see LauncherActivity.adoptJumpCut.
     */
    val jumpCut: Boolean = true,
    /** Colours (`home.theme`): light (default), dark, or system (follow the phone's dark theme). */
    val theme: Theme = Theme.LIGHT,
    /** What the volume keys do while they are bound to a selection move (`home.volumeKeys`); see [VolumeKeys]. */
    val volumeKeys: VolumeKeys = VolumeKeys.AUTO,
) {
    /** Legacy view of [renderer]: anything but GPU draws on the CPU. */
    val softwareRendering: Boolean get() = renderer != Renderer.GPU
}

/**
 * Rendering mode of the launcher window. Switching to or from [WINDOW] recreates the activity.
 * - [WINDOW] (default): a software window (no RenderThread, no EGL context, no GPU textures).
 *   On the swiftshader emulator: cold start 143 vs 258 ms (layer) vs 518 ms (gpu), HOME resume
 *   17.5 vs 19.7 ms, keystroke to posted frame about 15 vs 17.5 ms, and one thread of CPU work
 *   per frame instead of two. Macrobenchmark frame metrics cannot see this mode (no RenderThread).
 * - [LAYER]: hardware window, root view in a CPU (software) layer that is uploaded as one texture
 *   per frame. Avoids GPU text/shader setup on the first frame (460 -> 220 ms on the emulator).
 * - [GPU]: plain hardware rendering (display lists, GPU glyph cache).
 */
enum class Renderer(val id: String) {
    WINDOW("window"), LAYER("layer"), GPU("gpu");

    companion object {
        fun of(id: String): Renderer? = entries.firstOrNull { it.id == id }
    }
}

/**
 * Colours of the launcher. [DARK] swaps ink and paper (white on true black); [SYSTEM] follows
 * the phone's dark theme setting. The lock-screen image is always black on white.
 */
enum class Theme(val id: String) {
    LIGHT("light"), DARK("dark"), SYSTEM("system");

    companion object {
        fun of(id: String): Theme? = entries.firstOrNull { it.id == id }
    }
}

/**
 * Volume keys bound to `selectNext`/`selectPrevious` (`home.volumeKeys`). Only the real volume
 * keys are affected; D-pad up/down always move. Other bindings always keep the key.
 * - [AUTO] (default): move the selection; change the volume when nothing can move, or while
 *   music plays or a call is on.
 * - [SELECT]: move the selection whenever something can move, even while audio plays (volume
 *   still changes when nothing can move, e.g. Home without pins).
 * - [VOLUME]: never move the selection; the keys always change the volume.
 */
enum class VolumeKeys(val id: String) {
    AUTO("auto"), SELECT("select"), VOLUME("volume");

    companion object {
        fun of(id: String): VolumeKeys? = entries.firstOrNull { it.id == id }
    }
}

/** A home pin: what to show and what to run. */
data class PinSpec(val label: String?, val action: Action)

data class SearchConfig(
    val autoShowKeyboard: Boolean,
    val maxResults: Int,
    /** Empty query shows recent apps. */
    val showRecents: Boolean,
    val recentCount: Int,
    val includeShortcuts: Boolean,
    /** Apps (by package) or item ids hidden from search. */
    val hidden: Set<String>,
    /** Prefix/word -> screen jumps (">" commands, "mode" modes, "dash" dashboard). */
    val jumps: Map<String, JumpTarget>,
    val frecencyHalfLifeDays: Double,
    /** Show the live calculator row when the query looks like math. */
    val calculator: Boolean,
    /**
     * Launch an app as soon as it is the only match (`search.autoLaunch`, Olauncher-style): the
     * query is plain text of at least [autoLaunchMinChars] letters/digits, exactly one item matches
     * and it is an app (never shortcuts, actions, commands, webhooks or settings).
     */
    val autoLaunch: Boolean = true,
    val autoLaunchMinChars: Int = 2,
    /** Rows offered when nothing matches (`search.fallbacks`), first one selected; run with {query}. */
    val fallbacks: List<Fallback> = emptyList(),
    /**
     * Pin the item last opened for exactly this query first (`search.learn`): typing "y" + Enter
     * keeps opening the same app regardless of frecency drift, until another item is picked for "y".
     */
    val learn: Boolean = true,
    /** After "keyword␣" the result list stays as it was; only the bar and the preview row repaint. */
    val freezeArgumentList: Boolean = true,
)

/** A fallback row: "<title>: <query>" running [action] with {query} = the typed text. */
data class Fallback(val title: String?, val action: Action)

/** How the launcher view reports changed pixels (`eink.damage`). */
enum class Damage(val id: String) {
    /** Diff what was drawn against the new state; invalidate only the changed rows/bar/header/hint. */
    REGIONS("regions"),
    /** Invalidate the whole view on every change (the original behaviour, kept for A/B). */
    FULL("full");

    companion object {
        fun of(id: String): Damage? = entries.firstOrNull { it.id == id }
    }
}

/**
 * What kind of display the launcher runs on (`eink.panel`). It decides the few behaviours that
 * are right on an LCD/OLED phone but could cost an extra panel update on e-ink:
 * the keyboard shown without its slide-in (one extra launcher frame with unchanged pixels) and the
 * shorter HOME transition of a wallpaper-showing window. [AUTO] means e-ink on Onyx/Boox hardware
 * and LCD everywhere else; on another e-ink device set `"eink"`.
 */
enum class Panel(val id: String) {
    AUTO("auto"), EINK("eink"), LCD("lcd");

    companion object {
        fun of(id: String): Panel? = entries.firstOrNull { it.id == id }
    }
}

/**
 * E-ink repaint policy. [coalesceMs] > 0: while the previous frame is younger than this, a new
 * state is not drawn at once but once when the window ends (typing bursts, held volume keys);
 * search still runs per keystroke. 0 = off. [launchTapGuardMs]: taps are ignored this long after
 * the launcher started an app (the panel still shows the old screen; a second tap would land on
 * the next row or in the opening app).
 */
data class EinkConfig(
    /**
     * FULL by default: on the emulator a partial dirty rectangle cut the damage by 63-85% but cost
     * about +7 ms main-thread time per frame outside onDraw (software surface lock/post), which
     * broke the keystroke budgets. REGIONS is kept for the A/B on the Palma (review spike A).
     */
    val damage: Damage = Damage.FULL,
    val coalesceMs: Int = 0,
    val launchTapGuardMs: Int = 500,
    /** See [Panel]; resolved by the app (`PanelKind`), never by the core. */
    val panel: Panel = Panel.AUTO,
)

enum class JumpTarget(val id: String) {
    COMMANDS("commands"), MODES("modes"), DASHBOARD("dashboard");

    companion object {
        fun fromId(id: String) = entries.firstOrNull { it.id.equals(id, ignoreCase = true) }
    }
}

/** A named preset. Pins/gestures override the base config while the mode is active. */
data class ModeConfig(
    val id: String,
    val name: String,
    /** Display lines for the Modes screen ("Front light" -> "Warm 30%"). */
    val summary: List<Pair<String, String>>,
    val pins: List<PinSpec>?,
    val gestures: Map<Gesture, Action>,
    /** Run when switching into the mode, after [settings]. */
    val onEnter: Action?,
    /**
     * Device settings applied on switch, in order (`wifi`, `bluetooth`, `frontLight`, `refresh`,
     * `notifications`). Values are strings ("off", "30", "warm 30", "silent"). Settings the app
     * cannot change are skipped and reported once per switch.
     */
    val settings: List<Pair<String, String>> = emptyList(),
)

/** A user-defined action or command. */
data class CustomAction(
    val id: String,
    val title: String,
    val subtitle: String?,
    /** Query keyword: "g" makes "g cats" run this action with {query}="cats". */
    val keyword: String?,
    /** Extra search terms that match exactly/as prefix with top priority. */
    val aliases: List<String>,
    val action: Action,
    /** Hide from search results (still reachable via keyword/ref/gesture). */
    val hidden: Boolean,
)

data class DashboardConfig(
    val countdownLabel: String,
    /** ISO date, e.g. 2026-12-15. */
    val countdownDate: String?,
    val stats: List<DashboardStat>,
    val remember: String,
    /** none | rings | waves | dots */
    val art: String,
    /** Optional endpoint (later); static sample data is used until then. */
    val endpoint: String?,
)

data class DashboardStat(val label: String, val today: Int, val week: Int)

/**
 * The lock-screen (Boox sleep screen) dashboard (`lockscreen`). The launcher renders the dashboard
 * to `Pictures/tachyon-lockscreen.png` and, on Onyx devices, points Boox's sleep screen at it.
 * Everything is off until [enabled]; `> Update lock screen` works regardless (explicit command).
 */
data class LockscreenConfig(
    /** Master switch for the automatic triggers (after unlock, awake cadence). */
    val enabled: Boolean = false,
    /** Publish shortly after an unlock, once the launcher is in front and idle. */
    val onUnlock: Boolean = true,
    /** Awake cadence in minutes (5..240); 0 turns the cadence off. */
    val intervalMinutes: Int = 15,
    /** Cadence window as minutes of the day; [hoursTo] is inclusive and may be earlier than [hoursFrom] (wraps past midnight). */
    val hoursFrom: Int = 9 * 60,
    val hoursTo: Int = 23 * 60,
    /** Phase 2 (`live`) is not built; only `off` is accepted. */
    val whileAsleep: String = "off",
    /** `lock` (07-lock-screen) or `dashboard` (06 layout plus a footer). */
    val layout: LockLayout = LockLayout.LOCK,
    /** Threshold the image to pure black and white. */
    val mono: Boolean = true,
    /** none | rings | waves | dots; null inherits `dashboard.art`. */
    val art: String? = null,
    /** Scheduled publishes are skipped below this battery level (unlock and manual still run). */
    val minBatteryPercent: Int = 15,
    /** Mockup units kept clear at the bottom for Boox's status bar. */
    val bottomInset: Int = 0,
    /** Delay after the resume frame before an unlock publish. */
    val settleMs: Int = 1500,
    /** Debug: print the render time in the footer (makes every tick a change). */
    val stampRenderTime: Boolean = false,
)

enum class LockLayout(val id: String) {
    LOCK("lock"), DASHBOARD("dashboard");

    companion object {
        fun of(id: String): LockLayout? = entries.firstOrNull { it.id == id }
    }
}

enum class Severity { ERROR, WARNING }

/** A problem found while loading config. [path] is JSONPath-like: `$.gestures.swipeLeft`. */
data class ConfigIssue(val path: String, val message: String, val severity: Severity = Severity.ERROR) {
    override fun toString() = "${severity.name.lowercase()}: $path: $message"
}
