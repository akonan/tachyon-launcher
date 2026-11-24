package io.github.akonan.tachyon.core.testing

import io.github.akonan.tachyon.core.platform.AppEntry
import io.github.akonan.tachyon.core.platform.ShortcutEntry
import kotlin.random.Random

/**
 * Deterministic realistic data for tests, JMH and on-device perf tests: the owner's real apps
 * plus generated ones up to [appCount], and [shortcutCount] shortcuts. Unused in production
 * code paths (R8 removes it from release APKs).
 */
object SyntheticCatalog {
    val REAL_APPS = listOf(
        AppEntry("com.google.android.youtube", "com.google.android.youtube.HomeActivity", "YouTube"),
        AppEntry("com.t3tools.t3code", "com.t3tools.t3code.MainActivity", "T3 Code"),
        AppEntry("com.agilebits.onepassword", "com.agilebits.onepassword.Launcher", "1Password"),
        AppEntry("app.moshi.android", "app.moshi.android.MainActivity", "Moshi"),
        AppEntry("md.obsidian", "md.obsidian.MainActivity", "Obsidian"),
        AppEntry("com.tailscale.ipn", "com.tailscale.ipn.MainActivity", "Tailscale"),
        AppEntry("com.wispr.flow", "com.wispr.flow.MainActivity", "Wispr Flow"),
        AppEntry("com.audiobookshelf.app", "com.audiobookshelf.app.MainActivity", "Audiobookshelf"),
        AppEntry("org.koreader.launcher", "org.koreader.launcher.MainActivity", "KOReader"),
        AppEntry("com.amazon.kindle", "com.amazon.kindle.UpgradePage", "Kindle"),
        AppEntry("com.termux", "com.termux.app.TermuxActivity", "Termux"),
        AppEntry("com.android.chrome", "com.google.android.apps.chrome.Main", "Chrome"),
        AppEntry("com.google.android.gm", "com.google.android.gm.ConversationListActivityGmail", "Gmail"),
        AppEntry("com.google.android.calendar", "com.android.calendar.AllInOneActivity", "Calendar"),
        AppEntry("com.android.settings", "com.android.settings.Settings", "Settings"),
        AppEntry("com.spotify.music", "com.spotify.music.MainActivity", "Spotify"),
        AppEntry("com.whatsapp", "com.whatsapp.Main", "WhatsApp"),
        AppEntry("org.telegram.messenger", "org.telegram.ui.LaunchActivity", "Telegram"),
        AppEntry("com.slack", "com.slack.app.HomeActivity", "Slack"),
        AppEntry("fi.hsl.app", "fi.hsl.app.MainActivity", "HSL"),
        AppEntry("fi.yle.areena", "fi.yle.areena.MainActivity", "Yle Areena"),
        AppEntry("com.onyx.kreader", "com.onyx.kreader.Main", "NeoReader"),
        AppEntry("com.google.android.apps.maps", "com.google.android.maps.MapsActivity", "Maps"),
        AppEntry("com.google.android.apps.photos", "com.google.android.apps.photos.home.HomeActivity", "Photos"),
        AppEntry("com.ticktick.task", "com.ticktick.task.MainActivity", "TickTick"),
        AppEntry("com.github.android", "com.github.android.MainActivity", "GitHub"),
        AppEntry("com.netflix.mediaclient", "com.netflix.mediaclient.Main", "Netflix"),
        AppEntry("com.android.camera2", "com.android.camera.CameraLauncher", "Camera"),
        AppEntry("com.android.deskclock", "com.android.deskclock.DeskClock", "Clock"),
        AppEntry("com.example.cafe", "com.example.cafe.Main", "Café Crème"),
    )

    private val WORDS = listOf(
        "note", "mail", "music", "photo", "video", "chat", "map", "book", "read", "news", "bank",
        "fit", "health", "sleep", "timer", "notes", "drive", "cloud", "scan", "pay", "wallet",
        "shop", "food", "taxi", "train", "weather", "radio", "pod", "cast", "code", "term", "shell",
        "vpn", "secure", "files", "docs", "sheet", "slide", "draw", "paint", "game", "chess",
        "puzzle", "word", "dict", "learn", "lang", "translate", "voice", "record", "camera", "clock",
    )
    private val SHORTCUT_LABELS = listOf(
        "New note", "Append to inbox", "Search", "New message", "Compose", "Scan document",
        "Start timer", "Open recent", "New task", "Quick capture", "Daily note", "Play", "Downloads",
        "Settings", "Share", "New tab", "Incognito tab", "Navigate home", "Voice search", "Favorites",
    )

    fun apps(count: Int = 300, seed: Int = 42): List<AppEntry> {
        val r = Random(seed)
        val out = ArrayList<AppEntry>(count)
        out.addAll(REAL_APPS.take(count))
        var n = 0
        while (out.size < count) {
            val words = 1 + r.nextInt(3)
            val label = (0 until words).joinToString(if (r.nextInt(4) == 0) "" else " ") {
                WORDS[r.nextInt(WORDS.size)].replaceFirstChar { c -> c.uppercase() }
            } + if (r.nextInt(6) == 0) " ${r.nextInt(10)}" else ""
            val pkg = "com.synthetic.app$n"
            out.add(AppEntry(pkg, "$pkg.MainActivity", label))
            n++
        }
        return out
    }

    fun shortcuts(apps: List<AppEntry>, count: Int = 1000, seed: Int = 7): List<ShortcutEntry> {
        val r = Random(seed)
        val out = ArrayList<ShortcutEntry>(count)
        out.add(ShortcutEntry("md.obsidian", "new-note", "New note"))
        out.add(ShortcutEntry("md.obsidian", "append-inbox", "Append to inbox"))
        var k = 0
        while (out.size < count) {
            val app = apps[r.nextInt(apps.size)]
            if (app.packageName == "md.obsidian") continue
            out.add(ShortcutEntry(app.packageName, "s$k", SHORTCUT_LABELS[r.nextInt(SHORTCUT_LABELS.size)]))
            k++
        }
        return out
    }
}
