package io.github.akonan.tachyon

import android.app.Instrumentation
import android.content.ComponentName
import android.content.Intent
import android.os.SystemClock
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.inputmethod.EditorInfo
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import android.os.Bundle
import android.text.InputType
import android.view.accessibility.AccessibilityNodeInfo
import io.github.akonan.tachyon.core.action.BuiltinCommand
import io.github.akonan.tachyon.core.platform.AppEntry
import io.github.akonan.tachyon.platform.AppGraph
import io.github.akonan.tachyon.core.search.Screen
import io.github.akonan.tachyon.ui.LauncherView
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/**
 * End-to-end tests of the launcher activity on a device/emulator (no Robolectric, no Espresso):
 * real views, real config loading and files, real key injection for volume keys. App launches
 * are recorded by [RecordingExecutor] instead of leaving the launcher.
 *
 * The user's config.json (if any) is backed up before each test and restored after.
 */
@RunWith(AndroidJUnit4::class)
class LauncherInstrumentedTest : LauncherHarness() {

    // ------------------------------------------------------------------ tests

    @Test
    fun homeRendersPinsInOrder() {
        val pins = main { view.pinLabels.toList() }
        assertEquals(listOf("YouTube", "T3 Code", "1Password", "Moshi", "Obsidian", "Tailscale", "Wispr Flow"), pins)
        assertEquals(LauncherView.Mode.HOME, main { view.mode })
        assertTrue(main { view.pinBold })
    }

    @Test
    fun swipesFireConfiguredActions() {
        // Default config: left = T3 Code, right = YouTube. Make both resolvable so the exact
        // package the gesture resolved to is what gets recorded.
        withApps(
            AppEntry("com.t3tools.t3code", "com.t3tools.t3code.MainActivity", "T3 Code"),
            AppEntry("com.google.android.youtube", "com.google.android.youtube.HomeActivity", "YouTube"),
        )
        val w = main { view.width.toFloat() }
        val y = main { view.height * 0.6f }
        recorder.calls.clear()
        swipe(w * 0.8f, w * 0.2f, y, y)
        assertEquals(listOf("launchApp:com.t3tools.t3code"), recorder.calls.filter { it.startsWith("launchApp") })
        recorder.calls.clear()
        swipe(w * 0.2f, w * 0.8f, y, y)
        assertEquals(listOf("launchApp:com.google.android.youtube"), recorder.calls.filter { it.startsWith("launchApp") })

        // Bindings are data: rebind to installed apps and check what actually runs.
        writeConfig(
            """{ "gestures": {
                 "swipeLeft": { "type": "launchApp", "package": "com.android.settings" },
                 "swipeRight": { "type": "launchApp", "label": "chrome" },
                 "swipeUp": "builtin:openSearch" } }""",
        )
        recorder.calls.clear()
        swipe(w * 0.8f, w * 0.2f, y, y)
        swipe(w * 0.2f, w * 0.8f, y, y)
        assertEquals(listOf("launchApp:com.android.settings", "launchApp:com.android.chrome"), recorder.calls.filter { it.startsWith("launchApp") })
        // Swipe up opens search.
        swipe(w / 2, w / 2, view.height * 0.8f, view.height * 0.3f)
        assertEquals(LauncherView.Mode.LIST, main { view.mode })
    }

    @Test
    fun fastFlickOpensSearchEarlyAndSlowDragDoesNot() {
        val d = main { view.resources.displayMetrics.density }
        val x = main { view.width / 2f }
        val y = main { view.height * 0.8f }
        // 40 dp upward in 20 ms (2000 dp/s): far below 12 % of the height, but an unmistakable flick.
        drag(x, y, y - 40 * d, ms = 20)
        assertEquals(LauncherView.Mode.LIST, main { view.mode })
        main { activity.handleBack() }
        assertEquals(LauncherView.Mode.HOME, main { view.mode })
        // The same 40 dp in 400 ms (100 dp/s) is a sloppy tap or a resting finger: nothing happens.
        drag(x, y, y - 40 * d, ms = 400, stepMs = 20)
        assertEquals(LauncherView.Mode.HOME, main { view.mode })
        // A slow drag still opens search once it has covered 12 % of the height (the old rule).
        drag(x, y, y - main { view.height } * 0.2f, ms = 600, stepMs = 20)
        assertEquals(LauncherView.Mode.LIST, main { view.mode })
        main { activity.handleBack() }
        // A fast movement shorter than the paging slop is not a swipe either.
        drag(x, y, y - 10 * d, ms = 8)
        assertEquals(LauncherView.Mode.HOME, main { view.mode })
    }

    @Test
    fun typingFindsBestMatchAndEnterLaunchesIt() {
        type("sett")
        assertEquals(LauncherView.Mode.LIST, main { view.mode })
        assertEquals("Settings", selectedTitle())
        assertEquals(0, main { view.selected }) // best match nearest the bar
        recorder.calls.clear()
        keyToActivity(KeyEvent.KEYCODE_ENTER)
        assertEquals(listOf("launchApp:com.android.settings"), recorder.calls.filter { it.startsWith("launchApp") })
    }

    @Test
    fun volumeKeysMoveSelection() {
        type("s")
        val n = main { view.rowCount }
        assertTrue("several results for 's'", n >= 3)
        assertEquals(0, main { view.selected })
        key(KeyEvent.KEYCODE_VOLUME_UP)
        assertEquals(1, main { view.selected })
        key(KeyEvent.KEYCODE_VOLUME_UP)
        assertEquals(2, main { view.selected })
        key(KeyEvent.KEYCODE_VOLUME_DOWN)
        assertEquals(1, main { view.selected })
        // Enter runs the selected (not the best) row.
        val title = selectedTitle()
        recorder.calls.clear()
        keyToActivity(KeyEvent.KEYCODE_ENTER)
        assertTrue("ran $title: ${recorder.calls} / ${main { view.status }}", recorder.calls.isNotEmpty() || main { view.status } != null || main { activity.state } != LauncherActivity.State.SEARCH)
    }

    @Test
    fun volumeKeysSelectPinsOnHome() {
        key(KeyEvent.KEYCODE_VOLUME_DOWN)
        assertEquals(6, main { view.pinSelected }) // bottom pin first (nearest the thumb)
        key(KeyEvent.KEYCODE_VOLUME_UP)
        assertEquals(5, main { view.pinSelected })
    }

    @Test
    fun backClearsSearchAndReturnsHome() {
        type("chr")
        assertEquals(LauncherActivity.State.SEARCH, main { activity.state })
        main { activity.handleBack() }
        assertEquals(LauncherActivity.State.HOME, main { activity.state })
        assertEquals("", main { view.editable.toString() })
        assertEquals(LauncherView.Mode.HOME, main { view.mode })
        // Actions -> back returns to the search it came from.
        type("chrome")
        main { activity.onActionsTap() }
        assertEquals(LauncherActivity.State.SHEET, main { activity.state })
        main { activity.handleBack() }
        assertEquals(LauncherActivity.State.SEARCH, main { activity.state })
        assertEquals("chrome", main { view.editable.toString() })
    }

    @Test
    fun calculatorRowIsLiveAndEnterCopies() {
        type("2*(3+4)")
        assertEquals("= 14", rows().first())
        assertEquals("COPY", main { view.rowVerb[0] })
        recorder.calls.clear()
        keyToActivity(KeyEvent.KEYCODE_ENTER)
        assertTrue(recorder.calls.toString(), recorder.calls.contains("copy:14"))
    }

    @Test
    fun keywordActionShowsPreviewRow() {
        type("agent hello there")
        assertEquals("Ask agent: hello there", rows().first())
    }

    @Test
    fun jumpsOpenCommandsModesDashboard() {
        type(">")
        assertEquals(Screen.COMMANDS, main { activity.searchScreen })
        assertEquals(LauncherView.Mode.SCREEN, main { view.mode })
        assertEquals("Full refresh", selectedTitle())
        assertEquals(listOf("Full refresh", "Refresh mode", "Front light", "Wi-Fi", "Bluetooth", "Timer", "Lock screen"), rows().take(7))
        type("blu")
        assertEquals("Bluetooth", rows().first())
        main { activity.handleBack() }
        // Word jumps are offered as the best row and open on Enter (typing can continue).
        type("mode")
        assertEquals(LauncherView.Mode.LIST, main { view.mode })
        assertEquals("Modes", selectedTitle())
        keyToActivity(KeyEvent.KEYCODE_ENTER)
        assertEquals(LauncherView.Mode.MODES, main { view.mode })
        assertEquals(3, main { view.cardTitles.size })
        main { activity.handleBack() }
        type("dash")
        assertEquals(LauncherView.Mode.LIST, main { view.mode })
        assertEquals("Dashboard", selectedTitle())
        keyToActivity(KeyEvent.KEYCODE_ENTER)
        assertEquals(LauncherView.Mode.DASH, main { view.mode })
    }

    @Test
    fun jumpWordPrefixKeepsSearching() {
        withApps(AppEntry("com.dashlane", "com.dashlane.Main", "Dashlane"))
        type("dash")
        assertTrue("keyboard still wanted", main { activity.imeWanted })
        type("l")
        assertEquals(LauncherView.Mode.LIST, main { view.mode })
        assertEquals("Dashlane", selectedTitle())
        main { activity.handleBack() }
        type("mode cod")
        assertEquals(LauncherView.Mode.LIST, main { view.mode })
        assertEquals("Daytime coding", selectedTitle())
    }

    @Test
    fun actionsPinAndUnpinPersistToConfigFile() {
        type("chrome")
        assertEquals("Chrome", selectedTitle())
        main { activity.onActionsTap() }
        assertEquals(LauncherView.Mode.SCREEN, main { view.mode })
        assertEquals("Chrome", main { view.screenTitle })
        assertEquals("Open", rows().first())
        assertEquals("Uninstall", rows().last()) // destructive action furthest from the thumb

        fun selectRow(title: String) {
            repeat(view.rowCount) {
                if (selectedTitle() == title) return
                key(KeyEvent.KEYCODE_VOLUME_UP)
            }
            assertEquals(title, selectedTitle())
        }

        val loads = main { activity.configLoads }
        selectRow("Pin to home")
        keyToActivity(KeyEvent.KEYCODE_ENTER)
        waitFor("pin written") { activity.configLoads > loads }
        assertTrue(configFile!!.readText().contains("\"package\": \"com.android.chrome\""))
        assertEquals("Chrome", main { activity.engine.homePins().last().label })
        assertTrue("row flips to Unpin", rows().contains("Unpin from home"))

        val loads2 = main { activity.configLoads }
        selectRow("Unpin from home")
        keyToActivity(KeyEvent.KEYCODE_ENTER)
        waitFor("unpin written") { activity.configLoads > loads2 }
        assertFalse(configFile!!.readText().contains("com.android.chrome"))
        assertEquals(7, main { activity.engine.homePins().size })

        // Survives a restart: the pin list comes from config.json on disk.
        main { activity.handleBack() }
        val loads3 = main { activity.configLoads }
        main { activity.onActionsTap() }
        selectRow("Pin to home")
        keyToActivity(KeyEvent.KEYCODE_ENTER)
        waitFor("pin written again") { activity.configLoads > loads3 }
        scenario.recreate()
        scenario.onActivity { activity = it }
        waitFor("pins after recreate") { activity.engine.homePins().any { it.label == "Chrome" } }
    }

    @Test
    fun badConfigShowsErrorRow() {
        writeConfig("{ \"home\": { \"pins\": [ }")
        // The bundled defaults keep working.
        assertEquals(7, main { activity.engine.homePins().size })
        type(">")
        val all = rows()
        assertTrue(all.toString(), all.any { it.startsWith("Config: 1 error") })
        main { activity.handleBack() }
        main { activity.uiBuiltin(BuiltinCommand.OPEN_SEARCH, null, null) }
        assertTrue(rows().toString(), rows().any { it.startsWith("Config:") })
    }

    @Test
    fun keyTesterLogsUnknownKeys() {
        key(KeyEvent.KEYCODE_F12) // an unbound key is remembered for the Key tester
        main { activity.uiBuiltin(BuiltinCommand.KEY_TESTER, null, null) }
        assertTrue(rows().toString(), rows().any { it == "F12 ${KeyEvent.KEYCODE_F12}" })
        key(KeyEvent.KEYCODE_VOLUME_UP) // inside the tester every key is logged, nothing runs
        assertTrue(rows().first().contains("VOLUME_UP"))
    }

    @Test
    fun modeSwitchAppliesPinsAndReportsSettings() {
        main { activity.uiBuiltin(BuiltinCommand.OPEN_MODES, null, null) }
        assertEquals(LauncherView.Mode.MODES, main { view.mode })
        val idx = main { view.cardTitles.indexOf("Daytime coding") }
        recorder.calls.clear()
        main { activity.onCardTap(idx) }
        assertEquals("coding", main { activity.engine.activeModeId })
        assertTrue(recorder.calls.contains("modeSettings:Daytime coding"))
        assertEquals(idx, main { view.cardActive })
        assertTrue(main { view.status ?: "" }.startsWith("Mode: Daytime coding"))
        main { activity.onCardTap(view.cardTitles.indexOf("Daily")) }
        assertEquals("daily", main { activity.engine.activeModeId })
    }

    // ------------------------------------------------------------------ lifecycle and failure paths

    private fun homeIntent() = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)

    private fun assertPristineHome(from: String) {
        assertEquals(from, LauncherActivity.State.HOME, main { activity.state })
        assertEquals(from, LauncherView.Mode.HOME, main { view.mode })
        assertEquals(from, "", main { view.editable.toString() })
        assertEquals(from, -1, main { view.pinSelected })
        assertEquals(from, null, main { view.status })
        assertFalse("$from: keyboard not wanted", main { activity.imeWanted })
    }

    @Test
    fun homeIntentResetsEveryState() {
        // Search with a query.
        type("chr")
        main { activity.deliverIntent(homeIntent()) }
        assertPristineHome("search")
        // Actions sheet.
        type("chrome")
        main { activity.onActionsTap() }
        assertEquals(LauncherActivity.State.SHEET, main { activity.state })
        main { activity.deliverIntent(homeIntent()) }
        assertPristineHome("sheet")
        // Commands, Modes, Dashboard.
        type(">")
        main { activity.deliverIntent(homeIntent()) }
        assertPristineHome("commands")
        main { activity.uiBuiltin(BuiltinCommand.OPEN_MODES, null, null) }
        main { activity.deliverIntent(homeIntent()) }
        assertPristineHome("modes")
        main { activity.uiBuiltin(BuiltinCommand.OPEN_DASHBOARD, null, null) }
        main { activity.deliverIntent(homeIntent()) }
        assertPristineHome("dashboard")
        // Selected pin + status line.
        key(KeyEvent.KEYCODE_VOLUME_DOWN)
        main { activity.showStatus("hello", false) }
        main { activity.deliverIntent(homeIntent()) }
        assertPristineHome("pin + status")
    }

    @Test
    fun homeRightAfterOpeningSearchLeavesNoKeyboard() {
        // Show requested, then HOME before the IME insets arrive (slow e-ink keyboard).
        main {
            activity.uiBuiltin(BuiltinCommand.OPEN_SEARCH, null, null)
            activity.deliverIntent(homeIntent())
        }
        SystemClock.sleep(1500)
        assertPristineHome("search then HOME")
        assertFalse("IME visible over Home", main { activity.imeShownNow })
        // And after a stop (another app in front): onStop resets to Home while invisible.
        type("set")
        instr.targetContext.startActivity(Intent(android.provider.Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        waitFor("launcher stopped", 10_000) { !activity.isStartedForTest }
        assertPristineHome("after onStop")
        instr.targetContext.startActivity(homeIntent().setComponent(ComponentName(instr.targetContext, LauncherActivity::class.java)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        waitFor("launcher back", 10_000) { activity.isStartedForTest }
    }

    @Test
    fun holdingEnterOpensActions() {
        type("sett")
        assertEquals("Settings", selectedTitle())
        recorder.calls.clear()
        main {
            val t = SystemClock.uptimeMillis()
            activity.dispatchKeyEvent(KeyEvent(t, t, KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_ENTER, 0))
            activity.dispatchKeyEvent(KeyEvent(t, t + 300, KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_ENTER, 1))
            activity.dispatchKeyEvent(KeyEvent(t, t + 600, KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_ENTER, 2))
            activity.dispatchKeyEvent(KeyEvent(t, t + 650, KeyEvent.ACTION_UP, KeyEvent.KEYCODE_ENTER, 0))
        }
        assertEquals(LauncherActivity.State.SHEET, main { activity.state })
        assertEquals("Settings", main { view.screenTitle })
        assertEquals("ACTIONS FOR", main { view.screenLabel })
        assertTrue("nothing launched: ${recorder.calls}", recorder.calls.none { it.startsWith("launchApp") })
    }

    @Test
    fun badDateFormatsNeverCrashHome() {
        writeConfig("""{ "home": { "dateFormat": "EEE d MMMM z" } }""")
        assertTrue(main { activity.engine.configIssues.none { it.path == "\$.home.dateFormat" } })
        writeConfig("""{ "home": { "dateFormat": "EEE {" } }""")
        assertTrue(main { activity.engine.configIssues.toString() }, main { activity.engine.configIssues.any { it.path == "\$.home.dateFormat" } })
        // The clock still formats (default pattern) and a restart with this config.json works.
        scenario.recreate()
        scenario.onActivity { activity = it }
        waitFor("restart") { activity.engine.configIssues.isNotEmpty() }
        assertEquals(LauncherView.Mode.HOME, main { view.mode })
    }

    @Test
    fun commandReceiverReloadsAndStoresSecrets() {
        configFile!!.writeText("""{ "home": { "hint": "from adb" } }""")
        val before = main { activity.configLoads }
        val ui = instr.uiAutomation
        fun shell(cmd: String) = ui.executeShellCommand(cmd).use { pfd ->
            android.os.ParcelFileDescriptor.AutoCloseInputStream(pfd).bufferedReader().readText()
        }
        shell("am broadcast -n io.github.akonan.tachyon/.platform.CommandReceiver -a io.github.akonan.tachyon.RELOAD_CONFIG")
        waitFor("reload via broadcast") { activity.configLoads > before }
        assertEquals("from adb", main { activity.engine.config.home.hint })
        shell("am broadcast -n io.github.akonan.tachyon/.platform.CommandReceiver -a io.github.akonan.tachyon.SET_SECRET --es name tachyon_test_secret --es value s3cr3t")
        waitFor("secret stored") { AppGraph.secrets.get("tachyon_test_secret") == "s3cr3t" }
        shell("am broadcast -n io.github.akonan.tachyon/.platform.CommandReceiver -a io.github.akonan.tachyon.REMOVE_SECRET --es name tachyon_test_secret")
        waitFor("secret removed") { AppGraph.secrets.get("tachyon_test_secret") == null }
    }

    @Test
    fun secretValueIsMaskedAndTypedInPasswordMode() {
        type("secret set tachyon_x")
        assertFalse(main { view.passwordInput })
        type(" hunter2") // password session from the space after the name, before the value
        SystemClock.sleep(100)
        assertTrue(main { view.maskFrom } > 0)
        assertTrue("password IME session", main { view.passwordInput })
        val info = EditorInfo()
        main { view.onCreateInputConnection(info) }
        // A password variation for the secret only, never VISIBLE_PASSWORD (it drops glide typing and voice input).
        assertEquals(InputType.TYPE_TEXT_VARIATION_PASSWORD, info.inputType and InputType.TYPE_MASK_VARIATION)
        val node = main { AccessibilityNodeInfo().also { view.onInitializeAccessibilityNodeInfo(it) } }
        assertFalse("a11y text masked: ${node.text}", node.text.toString().contains("hunter2"))
        assertFalse(rows().joinToString().contains("hunter2"))
        main { activity.handleBack() }
        assertFalse(main { view.passwordInput })
    }

    @Test
    fun accessibilitySetTextReachesTheSearch() {
        // Dictation through an accessibility service (Wispr Flow): the field is an editable node.
        val node = main { AccessibilityNodeInfo().also { view.onInitializeAccessibilityNodeInfo(it) } }
        assertTrue(node.isEditable)
        assertEquals("android.widget.EditText", node.className.toString())
        assertTrue(node.actionList.contains(AccessibilityNodeInfo.AccessibilityAction.ACTION_SET_TEXT))
        main {
            view.performAccessibilityAction(
                AccessibilityNodeInfo.ACTION_SET_TEXT,
                Bundle().apply { putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, "sett") },
            )
        }
        assertEquals(LauncherActivity.State.SEARCH, main { activity.state })
        assertEquals("Settings", selectedTitle())
        main {
            view.performAccessibilityAction(
                AccessibilityNodeInfo.ACTION_SET_TEXT,
                Bundle().apply { putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, "chrome") },
            )
        }
        assertEquals("chrome", main { view.editable.toString() })
        assertEquals("Chrome", selectedTitle())
    }

    @Test
    fun pinsBeyondTheScreenAreNeverSelectedAndUnresolvedPinsAreMarked() {
        val many = (1..14).joinToString(",") { """{ "label": "Pin $it" }""" }
        writeConfig("""{ "home": { "pins": [ { "label": "Settings", "package": "com.android.settings" }, $many ] } }""")
        val total = main { view.pinLabels.size }
        val visible = main { view.visiblePinCount }
        assertTrue("some pins do not fit ($visible of $total)", visible in 1 until total)
        key(KeyEvent.KEYCODE_VOLUME_DOWN)
        assertEquals(visible - 1, main { view.pinSelected })
        repeat(total + 2) { key(KeyEvent.KEYCODE_VOLUME_UP) }
        assertEquals(0, main { view.pinSelected })
        assertTrue("Settings resolves", main { view.pinResolved[0] })
        assertFalse("'Pin 1' matches no app", main { view.pinResolved[1] })
    }

    @Test
    fun dragScrollsLongListsByPage() {
        type(">")
        val n = main { view.rowCount }
        val visible = main { view.visibleRows }
        assertTrue("more commands ($n) than fit ($visible)", n > visible)
        val w = main { view.width.toFloat() }
        // Drag inside the drawn rows (the keyboard may cover the lower part of the screen).
        val ys = main { ArrayList<String>().also { view.describeLayout(it) } }.filter { it.startsWith("row ") }.map { it.split(' ')[3].toFloat() }
        val top = ys.min()
        val bottom = ys.max()
        swipe(w / 2, w / 2, top, bottom) // drag down on the rows: reveals the rows above
        val s1 = main { view.scroll }
        assertTrue("scrolled", s1 > 0)
        assertEquals(LauncherActivity.State.SEARCH, main { activity.state })
        swipe(w / 2, w / 2, bottom, top) // drag up: a page back toward the start
        val s2 = main { view.scroll }
        assertTrue("n=$n visible=$visible s1=$s1 s2=$s2", s2 < s1)
        repeat(n) { if (main { view.scroll } > 0) swipe(w / 2, w / 2, bottom, top) }
        assertEquals(0, main { view.scroll })
    }

    /** What ships: no pins and four lines of help, until there is a config file. */
    @Test
    fun firstRunShowsTipsUntilAConfigExists() {
        assertFalse("the example config has pins", main { view.showTips })
        TestHooks.defaultConfig = null // the neutral config in the APK
        reload()
        assertEquals(0, main { activity.engine.homePins().size })
        assertTrue("tips on an empty first run", main { view.showTips })
        assertEquals(io.github.akonan.tachyon.core.action.Action.None, main { activity.engine.gestureAction(io.github.akonan.tachyon.core.action.Gesture.SWIPE_LEFT) ?: io.github.akonan.tachyon.core.action.Action.None })
        // Any config file ends the first run, even one that pins nothing.
        writeConfig("""{ "home": { "pins": [] } }""")
        assertEquals(0, main { activity.engine.homePins().size })
        assertFalse("no tips once config.json exists", main { view.showTips })
    }
}
