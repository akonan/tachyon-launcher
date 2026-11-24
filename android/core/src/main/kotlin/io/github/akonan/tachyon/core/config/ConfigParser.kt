package io.github.akonan.tachyon.core.config

import io.github.akonan.tachyon.core.action.Action
import io.github.akonan.tachyon.core.action.BuiltinCommand
import io.github.akonan.tachyon.core.action.ExtraValue
import io.github.akonan.tachyon.core.action.Gesture
import io.github.akonan.tachyon.core.action.HardwareKey
import io.github.akonan.tachyon.core.action.IntentTarget
import io.github.akonan.tachyon.core.json.Json
import io.github.akonan.tachyon.core.json.JsonArray
import io.github.akonan.tachyon.core.json.JsonBool
import io.github.akonan.tachyon.core.json.JsonNull
import io.github.akonan.tachyon.core.json.JsonNumber
import io.github.akonan.tachyon.core.json.JsonObject
import io.github.akonan.tachyon.core.json.JsonString
import io.github.akonan.tachyon.core.json.JsonValue
import io.github.akonan.tachyon.core.template.Template
import io.github.akonan.tachyon.core.template.TemplateException

/**
 * Turns a config [JsonObject] into a [LauncherConfig]. Never throws: every problem becomes a
 * [ConfigIssue] with a path, and the affected entry (or whole section if its shape is wrong)
 * falls back to [fallback]. Unknown keys produce warnings so typos are visible.
 */
class ConfigParser(private val fallback: LauncherConfig) {

    private val issues = ArrayList<ConfigIssue>()
    private var keyCodes: Map<Int, Action> = emptyMap()
    private var smartKeyCodes: Set<Int> = emptySet()
    /** `search.fallbacks` was written in this layer (else inherited: dangling refs are dropped silently). */
    private var explicitFallbacks = false

    fun parse(root: JsonObject): Pair<LauncherConfig, List<ConfigIssue>> {
        issues.clear()
        explicitFallbacks = false
        warnUnknown(root, "$", TOP_KEYS)
        val version = root["version"]?.let { v ->
            val n = v.asNumber
            if (n == null || n != Math.floor(n)) { error("$.version", "must be an integer"); null } else n.toInt()
        } ?: 1
        if (version > SUPPORTED_VERSION) warn("$.version", "config version $version is newer than supported $SUPPORTED_VERSION; unknown fields are ignored")

        val home = section(root, "home") { parseHome(it, "$.home") } ?: fallback.home
        val search = section(root, "search") { parseSearch(it, "$.search") } ?: fallback.search
        val gestures = section(root, "gestures") { parseGestures(it, "$.gestures") } ?: fallback.gestures
        keyCodes = fallback.keyCodes
        smartKeyCodes = fallback.smartKeyCodes
        val keys = section(root, "keys") { parseKeys(it, "$.keys") } ?: fallback.keys
        val modes = arraySection(root, "modes") { parseModes(it, "$.modes") } ?: fallback.modes
        val actions = arraySection(root, "actions") { parseCustomActions(it, "$.actions", "action") } ?: fallback.actions
        val commands = arraySection(root, "commands") { parseCustomActions(it, "$.commands", "command") } ?: fallback.commands
        val dashboard = section(root, "dashboard") { parseDashboard(it, "$.dashboard") } ?: fallback.dashboard
        val builtinCommands = root["builtinCommands"]?.let { bool(it, "$.builtinCommands") } ?: fallback.builtinCommands
        val settings = root["settings"]?.let { bool(it, "$.settings") } ?: fallback.settings
        val eink = section(root, "eink") { parseEink(it, "$.eink") } ?: fallback.eink
        val lockscreen = section(root, "lockscreen") { parseLockscreen(it, "$.lockscreen") } ?: fallback.lockscreen
        var defaultMode = when (val v = root["defaultMode"]) {
            null -> fallback.defaultMode
            JsonNull -> null
            else -> str(v, "$.defaultMode")
        }
        if (defaultMode != null && modes.none { it.id == defaultMode }) {
            error("$.defaultMode", "unknown mode \"$defaultMode\"; known: ${modes.joinToString { it.id }}")
            defaultMode = modes.firstOrNull()?.id
        }

        var config = LauncherConfig(
            version = version, home = home, search = search, gestures = gestures, keys = keys,
            modes = modes, defaultMode = defaultMode, actions = actions, commands = commands,
            builtinCommands = builtinCommands, settings = settings, dashboard = dashboard,
            keyCodes = keyCodes, smartKeyCodes = smartKeyCodes, eink = eink, lockscreen = lockscreen,
        )
        config = validateReferences(config)
        return config to issues.toList()
    }

    // ---------------------------------------------------------------- sections

    private inline fun <T> section(root: JsonObject, key: String, parse: (JsonObject) -> T): T? {
        val v = root[key] ?: return null
        val o = v.asObject
        if (o == null) { error("$.$key", "must be an object, got ${v.typeName}; using defaults"); return null }
        return parse(o)
    }

    private inline fun <T> arraySection(root: JsonObject, key: String, parse: (JsonArray) -> T): T? {
        val v = root[key] ?: return null
        val a = v.asArray
        if (a == null) { error("$.$key", "must be an array, got ${v.typeName}; using defaults"); return null }
        return parse(a)
    }

    private fun parseHome(o: JsonObject, path: String): HomeConfig {
        warnUnknown(o, path, HOME_KEYS)
        val d = fallback.home
        val alignment = o["alignment"]?.let { v ->
            when (str(v, "$path.alignment")?.lowercase()) {
                "left" -> Alignment.LEFT
                "center", "centre" -> Alignment.CENTER
                "right" -> Alignment.RIGHT
                null -> null
                else -> { error("$path.alignment", "must be left, center or right"); null }
            }
        } ?: d.alignment
        val pins = o["pins"]?.let { parsePins(it, "$path.pins") } ?: d.pins
        // `renderer` wins; the legacy boolean `softwareRendering` maps true -> layer, false -> gpu.
        val renderer = o["renderer"]?.let { v ->
            val id = str(v, "$path.renderer")?.lowercase()
            if (id == null) null else Renderer.of(id) ?: run { error("$path.renderer", "must be window, layer or gpu"); null }
        } ?: o["softwareRendering"]?.let { v ->
            bool(v, "$path.softwareRendering")?.let { if (it) Renderer.LAYER else Renderer.GPU }
        } ?: d.renderer
        val theme = o["theme"]?.let { v ->
            val id = str(v, "$path.theme")?.lowercase()
            if (id == null) null else Theme.of(id) ?: run { error("$path.theme", "must be light, dark or system"); null }
        } ?: d.theme
        val volumeKeys = o["volumeKeys"]?.let { v ->
            val id = str(v, "$path.volumeKeys")?.lowercase()
            if (id == null) null else VolumeKeys.of(id) ?: run { error("$path.volumeKeys", "must be auto, select or volume"); null }
        } ?: d.volumeKeys
        return HomeConfig(
            showDate = boolOr(o, "showDate", path, d.showDate),
            showClock = boolOr(o, "showClock", path, d.showClock),
            showBattery = boolOr(o, "showBattery", path, d.showBattery),
            showStatusBar = boolOr(o, "showStatusBar", path, d.showStatusBar),
            alignment = alignment,
            bold = boolOr(o, "bold", path, d.bold),
            dateFormat = dateFormat(o, path, d.dateFormat),
            clock24h = boolOr(o, "clock24h", path, d.clock24h),
            hint = if (o["hint"] == JsonNull) null else o["hint"]?.let { str(it, "$path.hint") } ?: d.hint,
            pins = pins,
            renderer = renderer,
            homeOpensSearch = boolOr(o, "homeOpensSearch", path, d.homeOpensSearch),
            jumpCut = boolOr(o, "jumpCut", path, d.jumpCut),
            theme = theme,
            volumeKeys = volumeKeys,
        )
    }

    /**
     * `home.dateFormat`: a java.time pattern, validated by formatting a sample zoned date-time
     * (zone letters such as z/Z/X/O/V need a zone; the app formats a ZonedDateTime). A pattern
     * that does not compile or format is reported and the default is used, so a typo can never
     * crash the HOME activity on start.
     */
    private fun dateFormat(o: JsonObject, path: String, d: String): String {
        val p = o["dateFormat"]?.let { str(it, "$path.dateFormat") } ?: return d
        val err = DateFormats.check(p) ?: return p
        error("$path.dateFormat", "invalid date pattern \"$p\" ($err); using \"$d\"")
        return d
    }

    private fun parsePins(v: JsonValue, path: String): List<PinSpec>? {
        val arr = v.asArray ?: run { error(path, "must be an array"); return null }
        val out = ArrayList<PinSpec>(arr.size)
        arr.items.forEachIndexed { i, item -> parsePin(item, "$path[$i]")?.let(out::add) }
        if (out.size > 12) warn(path, "${out.size} pins; only the first 12 fit on Home")
        return out
    }

    /** A pin: "Label" (app by label), {label, package, activity} or {label, action}. */
    fun parsePin(v: JsonValue, path: String): PinSpec? {
        when (v) {
            is JsonString -> {
                if (v.value.isBlank()) { error(path, "pin label is empty"); return null }
                return PinSpec(v.value, Action.LaunchApp(null, v.value))
            }
            is JsonObject -> {
                warnUnknown(v, path, PIN_KEYS)
                val label = v["label"]?.let { str(it, "$path.label") }
                val actionJson = v["action"]
                if (actionJson != null) {
                    val action = parseAction(actionJson, "$path.action") ?: return null
                    if (label == null && action !is Action.LaunchApp) { error(path, "a pin with a custom action needs a label"); return null }
                    return PinSpec(label, action)
                }
                val pkg = v["package"]?.let { str(it, "$path.package") }
                val activity = v["activity"]?.let { str(it, "$path.activity") }
                if (pkg == null && label == null) { error(path, "pin needs \"package\", \"label\" or \"action\""); return null }
                return PinSpec(label, Action.LaunchApp(pkg, label, activity))
            }
            else -> { error(path, "pin must be a string or object, got ${v.typeName}"); return null }
        }
    }

    private fun parseSearch(o: JsonObject, path: String): SearchConfig {
        warnUnknown(o, path, SEARCH_KEYS)
        val d = fallback.search
        val hidden = o["hidden"]?.let { stringList(it, "$path.hidden")?.toSet() } ?: d.hidden
        val jumps = o["jumps"]?.let { v ->
            val jo = v.asObject ?: run { error("$path.jumps", "must be an object"); null }
            jo?.let {
                val m = LinkedHashMap<String, JumpTarget>()
                for ((k, tv) in it.members) {
                    val t = str(tv, "$path.jumps.$k")?.let { s -> JumpTarget.fromId(s) ?: run { error("$path.jumps.$k", "unknown target \"$s\"; use commands, modes or dashboard"); null } }
                    if (t != null) {
                        if (k.isBlank()) error("$path.jumps", "empty jump prefix") else m[k.lowercase()] = t
                    }
                }
                m
            }
        } ?: d.jumps
        return SearchConfig(
            autoShowKeyboard = boolOr(o, "autoShowKeyboard", path, d.autoShowKeyboard),
            maxResults = intOr(o, "maxResults", path, d.maxResults, 1..100),
            showRecents = boolOr(o, "showRecents", path, d.showRecents),
            recentCount = intOr(o, "recentCount", path, d.recentCount, 0..50),
            includeShortcuts = boolOr(o, "includeShortcuts", path, d.includeShortcuts),
            hidden = hidden,
            jumps = jumps,
            frecencyHalfLifeDays = o["frecencyHalfLifeDays"]?.let { v ->
                val n = v.asNumber
                if (n == null || n <= 0 || n > 3650) { error("$path.frecencyHalfLifeDays", "must be a number of days in (0, 3650]"); null } else n
            } ?: d.frecencyHalfLifeDays,
            calculator = boolOr(o, "calculator", path, d.calculator),
            autoLaunch = boolOr(o, "autoLaunch", path, d.autoLaunch),
            autoLaunchMinChars = intOr(o, "autoLaunchMinChars", path, d.autoLaunchMinChars, 1..32),
            fallbacks = o["fallbacks"]?.let { explicitFallbacks = true; parseFallbacks(it, "$path.fallbacks") } ?: d.fallbacks,
            learn = boolOr(o, "learn", path, d.learn),
            freezeArgumentList = boolOr(o, "freezeArgumentList", path, d.freezeArgumentList),
        )
    }

    /** `search.fallbacks`: `"action:agent"` (title from the action) or `{ "title": "Ask", "action": ... }`. */
    private fun parseFallbacks(v: JsonValue, path: String): List<Fallback>? {
        val arr = v.asArray ?: run { error(path, "must be an array"); return null }
        val out = ArrayList<Fallback>(arr.size)
        arr.items.forEachIndexed { i, item ->
            val p = "$path[$i]"
            val o = item.asObject
            if (o != null && o["action"] != null) {
                warnUnknown(o, p, FALLBACK_KEYS)
                val action = parseAction(o["action"]!!, "$p.action") ?: return@forEachIndexed
                out += Fallback(o["title"]?.let { str(it, "$p.title") }, action)
            } else {
                val action = parseAction(item, p) ?: return@forEachIndexed
                out += Fallback(null, action)
            }
        }
        if (out.size > 4) warn(path, "${out.size} fallbacks; only the first 4 are shown")
        return out.take(4)
    }

    private fun parseEink(o: JsonObject, path: String): EinkConfig {
        warnUnknown(o, path, EINK_KEYS)
        val d = fallback.eink
        val damage = o["damage"]?.let { v ->
            val id = str(v, "$path.damage")?.lowercase()
            if (id == null) null else Damage.of(id) ?: run { error("$path.damage", "must be regions or full"); null }
        } ?: d.damage
        val panel = o["panel"]?.let { v ->
            val id = str(v, "$path.panel")?.lowercase()
            if (id == null) null else Panel.of(id) ?: run { error("$path.panel", "must be auto, eink or lcd"); null }
        } ?: d.panel
        return EinkConfig(
            panel = panel,
            damage = damage,
            coalesceMs = intOr(o, "coalesceMs", path, d.coalesceMs, 0..2000),
            launchTapGuardMs = intOr(o, "launchTapGuardMs", path, d.launchTapGuardMs, 0..5000),
        )
    }

    private fun parseGestures(o: JsonObject, path: String): Map<Gesture, Action> {
        val out = LinkedHashMap<Gesture, Action>()
        for ((k, v) in o.members) {
            val g = Gesture.fromId(k)
            if (g == null) { error("$path.$k", "unknown gesture; known: ${Gesture.entries.joinToString { it.id }}"); continue }
            parseAction(v, "$path.$k")?.let { out[g] = it }
        }
        return out
    }

    private fun parseKeys(o: JsonObject, path: String): Map<HardwareKey, Action> {
        val out = LinkedHashMap<HardwareKey, Action>()
        val codes = LinkedHashMap<Int, Action>()
        val smart = LinkedHashSet<Int>()
        keyCodes = codes
        smartKeyCodes = smart
        for ((k, v) in o.members) {
            if (k.startsWith("//") || k.startsWith("_")) continue
            if (k == "smartKeyCodes") {
                val a = v.asArray
                if (a == null) { error("$path.$k", "must be an array of Android keycodes"); continue }
                a.items.forEachIndexed { i, item ->
                    val n = item.asNumber
                    if (n == null || n != Math.floor(n) || n < 1 || n > 10_000) error("$path.$k[$i]", "must be a keycode (integer)") else smart.add(n.toInt())
                }
                continue
            }
            if (k.startsWith("code:")) {
                val code = k.substring(5).toIntOrNull()
                if (code == null || code < 1) { error("$path.$k", "use \"code:<Android keycode>\", e.g. \"code:287\""); continue }
                parseAction(v, "$path.$k")?.let { codes[code] = it }
                continue
            }
            val key = HardwareKey.fromId(k)
            if (key == null) { error("$path.$k", "unknown key; known: ${HardwareKey.entries.joinToString { it.id }}"); continue }
            parseAction(v, "$path.$k")?.let { out[key] = it }
        }
        return out
    }

    private fun parseModes(a: JsonArray, path: String): List<ModeConfig> {
        val out = ArrayList<ModeConfig>()
        val seen = HashSet<String>()
        a.items.forEachIndexed { i, v ->
            val p = "$path[$i]"
            val o = v.asObject ?: run { error(p, "mode must be an object"); return@forEachIndexed }
            warnUnknown(o, p, MODE_KEYS)
            val id = o["id"]?.let { str(it, "$p.id") } ?: run { error(p, "mode needs an \"id\""); return@forEachIndexed }
            if (!ID_RE.matches(id)) { error("$p.id", "invalid id \"$id\" (letters, digits, - _ .)"); return@forEachIndexed }
            if (!seen.add(id)) { error("$p.id", "duplicate mode id \"$id\""); return@forEachIndexed }
            val name = o["name"]?.let { str(it, "$p.name") } ?: id
            val summary = o["summary"]?.let { sv ->
                val so = sv.asObject ?: run { error("$p.summary", "must be an object of label -> value"); null }
                so?.members?.mapNotNull { (k, vv) -> str(vv, "$p.summary.$k")?.let { k to it } }
            } ?: emptyList()
            val pins = o["pins"]?.let { parsePins(it, "$p.pins") }
            val gestures = o["gestures"]?.let { gv -> gv.asObject?.let { parseGestures(it, "$p.gestures") } ?: run { error("$p.gestures", "must be an object"); null } } ?: emptyMap()
            val onEnter = o["onEnter"]?.let { parseAction(it, "$p.onEnter") }
            val settings = o["settings"]?.let { sv ->
                val so = sv.asObject ?: run { error("$p.settings", "must be an object of setting -> value"); null }
                so?.members?.mapNotNull { (k, vv) ->
                    if (k.startsWith("//") || k.startsWith("_")) return@mapNotNull null
                    if (k !in MODE_SETTINGS) warn("$p.settings.$k", "unknown setting; known: ${MODE_SETTINGS.joinToString()}")
                    val text = when (vv) {
                        is JsonString -> vv.value
                        is JsonNumber -> Json.stringify(vv)
                        is JsonBool -> if (vv.value) "on" else "off"
                        else -> { error("$p.settings.$k", "must be a string, number or boolean"); null }
                    }
                    text?.let { k to it }
                }
            } ?: emptyList()
            out.add(ModeConfig(id, name, summary, pins, gestures, onEnter, settings))
        }
        return out
    }

    private fun parseCustomActions(a: JsonArray, path: String, what: String): List<CustomAction> {
        val out = ArrayList<CustomAction>()
        val ids = HashSet<String>()
        a.items.forEachIndexed { i, v ->
            val p = "$path[$i]"
            val o = v.asObject ?: run { error(p, "$what must be an object"); return@forEachIndexed }
            warnUnknown(o, p, CUSTOM_KEYS)
            val id = o["id"]?.let { str(it, "$p.id") } ?: run { error(p, "$what needs an \"id\""); return@forEachIndexed }
            if (!ID_RE.matches(id)) { error("$p.id", "invalid id \"$id\" (letters, digits, - _ .)"); return@forEachIndexed }
            if (!ids.add(id)) { error("$p.id", "duplicate id \"$id\""); return@forEachIndexed }
            val title = o["title"]?.let { str(it, "$p.title") } ?: run { error(p, "$what \"$id\" needs a \"title\""); return@forEachIndexed }
            val keyword = o["keyword"]?.let { str(it, "$p.keyword") }?.trim()?.lowercase()
            if (keyword != null && (keyword.isEmpty() || keyword.any { it.isWhitespace() })) {
                error("$p.keyword", "keyword must be a single word"); return@forEachIndexed
            }
            val aliases = o["aliases"]?.let { stringList(it, "$p.aliases") } ?: emptyList()
            val actionJson = o["action"] ?: run { error(p, "$what \"$id\" needs an \"action\""); return@forEachIndexed }
            val action = parseAction(actionJson, "$p.action") ?: return@forEachIndexed
            if (keyword != null && !action.usesQuery && action !is Action.Ref && action !is Action.Calculate) {
                warn("$p.keyword", "action does not use {query}; the text after \"$keyword\" will be ignored")
            }
            out.add(
                CustomAction(
                    id = id, title = title,
                    subtitle = o["subtitle"]?.let { str(it, "$p.subtitle") },
                    keyword = keyword, aliases = aliases, action = action,
                    hidden = boolOr(o, "hidden", p, false),
                ),
            )
        }
        return out
    }

    private fun parseDashboard(o: JsonObject, path: String): DashboardConfig {
        warnUnknown(o, path, DASH_KEYS)
        val d = fallback.dashboard
        val countdown = o["countdown"]?.asObject
        val date = countdown?.get("date")?.let { str(it, "$path.countdown.date") }
        if (date != null && !Regex("\\d{4}-\\d{2}-\\d{2}").matches(date)) error("$path.countdown.date", "must be YYYY-MM-DD")
        val stats = o["stats"]?.asArray?.items?.mapIndexedNotNull { i, sv ->
            val so = sv.asObject ?: return@mapIndexedNotNull null
            val label = so["label"]?.let { str(it, "$path.stats[$i].label") } ?: return@mapIndexedNotNull null
            DashboardStat(label, so["today"]?.asNumber?.toInt() ?: 0, so["week"]?.asNumber?.toInt() ?: 0)
        } ?: d.stats
        val art = o["art"]?.let { str(it, "$path.art") }?.lowercase()?.let {
            if (it in setOf("none", "rings", "waves", "dots")) it else { error("$path.art", "must be none, rings, waves or dots"); null }
        } ?: d.art
        return DashboardConfig(
            countdownLabel = countdown?.get("label")?.let { str(it, "$path.countdown.label") } ?: d.countdownLabel,
            countdownDate = if (date != null && Regex("\\d{4}-\\d{2}-\\d{2}").matches(date)) date else d.countdownDate,
            stats = stats,
            remember = o["remember"]?.let { str(it, "$path.remember") } ?: d.remember,
            art = art,
            endpoint = when (val e = o["endpoint"]) { null -> d.endpoint; JsonNull -> null; else -> str(e, "$path.endpoint") },
        )
    }

    /**
     * `lockscreen`: a bad value falls back to its default with an error. Because the feature
     * changes a phone setting, any error in the section also keeps it off ([LockscreenConfig.enabled]
     * false) until the section is fixed.
     */
    private fun parseLockscreen(o: JsonObject, path: String): LockscreenConfig {
        warnUnknown(o, path, LOCK_KEYS)
        val d = fallback.lockscreen
        val errorsBefore = issues.count { it.severity == Severity.ERROR }
        val interval = o["intervalMinutes"]?.let { v ->
            val n = v.asNumber
            if (n == null || n != Math.floor(n) || (n.toInt() != 0 && n.toInt() !in 5..240)) {
                error("$path.intervalMinutes", "must be 0 (off) or an integer in 5..240"); null
            } else n.toInt()
        } ?: d.intervalMinutes
        var from = d.hoursFrom
        var to = d.hoursTo
        o["hours"]?.let { hv ->
            val ho = hv.asObject
            if (ho == null) { error("$path.hours", "must be an object { \"from\": \"HH:mm\", \"to\": \"HH:mm\" }"); return@let }
            warnUnknown(ho, "$path.hours", setOf("from", "to"))
            ho["from"]?.let { v -> hhmm(v, "$path.hours.from")?.let { from = it } }
            ho["to"]?.let { v -> hhmm(v, "$path.hours.to")?.let { to = it } }
        }
        val whileAsleep = o["whileAsleep"]?.let { v ->
            when (val s = str(v, "$path.whileAsleep")?.lowercase()) {
                null -> null
                "off" -> "off"
                "live" -> { warn("$path.whileAsleep", "\"live\" (update while asleep) is not built yet; using \"off\""); "off" }
                else -> { error("$path.whileAsleep", "must be off or live, got \"$s\""); null }
            }
        } ?: d.whileAsleep
        val layout = o["layout"]?.let { v ->
            val s = str(v, "$path.layout")?.lowercase()
            if (s == null) null else LockLayout.of(s) ?: run { error("$path.layout", "must be lock or dashboard"); null }
        } ?: d.layout
        val art = when (val v = o["art"]) {
            null, JsonNull -> null
            else -> str(v, "$path.art")?.lowercase()?.let {
                if (it in setOf("none", "rings", "waves", "dots")) it else { error("$path.art", "must be null, none, rings, waves or dots"); null }
            }
        }
        val cfg = LockscreenConfig(
            enabled = boolOr(o, "enabled", path, d.enabled),
            onUnlock = boolOr(o, "onUnlock", path, d.onUnlock),
            intervalMinutes = interval,
            hoursFrom = from,
            hoursTo = to,
            whileAsleep = whileAsleep,
            layout = layout,
            mono = boolOr(o, "mono", path, d.mono),
            art = art,
            minBatteryPercent = intOr(o, "minBatteryPercent", path, d.minBatteryPercent, 0..100),
            bottomInset = intOr(o, "bottomInset", path, d.bottomInset, 0..300),
            settleMs = intOr(o, "settleMs", path, d.settleMs, 0..60_000),
            stampRenderTime = boolOr(o, "stampRenderTime", path, d.stampRenderTime),
        )
        if (cfg.enabled && issues.count { it.severity == Severity.ERROR } > errorsBefore) {
            error("$path.enabled", "lock screen stays off until the errors in this section are fixed")
            return cfg.copy(enabled = false)
        }
        return cfg
    }

    /** "HH:mm" (00:00..23:59) -> minute of the day. */
    private fun hhmm(v: JsonValue, path: String): Int? {
        val s = str(v, path) ?: return null
        val m = HHMM.matchEntire(s.trim())
        if (m == null) { error(path, "must be a time \"HH:mm\" (00:00..23:59), got \"$s\""); return null }
        return m.groupValues[1].toInt() * 60 + m.groupValues[2].toInt()
    }

    // ---------------------------------------------------------------- actions

    /**
     * Parse an action. Accepted forms:
     * - `null` / `"none"` -> [Action.None]
     * - shorthand strings: `"app:<package or label>"`, `"url:<url>"`, `"builtin:<command>"`,
     *   `"mode:<id>"`, `"action:<id>"`, `"settings:<panel>"`, `"calc:<expr>"`
     * - objects with a `"type"` (see docs/architecture.md)
     * - arrays -> [Action.Sequence]
     */
    fun parseAction(v: JsonValue, path: String): Action? {
        return try {
            parseActionInner(v, path, 0)
        } catch (e: SecretPlacementException) {
            error(e.path, e.message ?: SECRET_PLACEMENT); null
        } catch (e: TemplateException) {
            error(path, e.message ?: "bad template"); null
        }
    }

    /**
     * Compile a template outside an http action. `{secret:NAME}` is rejected here: a message,
     * copy, URL or intent would show the secret, put it on the clipboard or hand it to another
     * app. Secrets may only be rendered into an http request's url, headers and body.
     */
    private fun plainTemplate(source: String, path: String): Template {
        val t = Template.compile(source)
        if (t.secretNames.isNotEmpty()) throw SecretPlacementException(path)
        return t
    }

    private class SecretPlacementException(val path: String) : RuntimeException(SECRET_PLACEMENT)

    private fun parseActionInner(v: JsonValue, path: String, depth: Int): Action? {
        if (depth > 8) { error(path, "actions nested too deeply"); return null }
        return when (v) {
            JsonNull -> Action.None
            is JsonString -> parseShorthand(v.value, path)
            is JsonArray -> {
                val list = v.items.mapIndexedNotNull { i, item -> parseActionInner(item, "$path[$i]", depth + 1) }
                if (list.size != v.size) null else Action.Sequence(list)
            }
            is JsonObject -> parseActionObject(v, path, depth)
            else -> { error(path, "action must be an object, string, array or null; got ${v.typeName}"); null }
        }
    }

    private fun parseShorthand(s: String, path: String): Action? {
        if (s == "none" || s.isEmpty()) return Action.None
        val colon = s.indexOf(':')
        if (colon <= 0) { error(path, "unknown action \"$s\"; use e.g. \"app:YouTube\", \"builtin:openSearch\" or an object"); return null }
        val kind = s.substring(0, colon)
        val arg = s.substring(colon + 1).trim()
        if (arg.isEmpty()) { error(path, "\"$kind:\" needs a value"); return null }
        return when (kind) {
            "app" -> if (looksLikePackage(arg)) Action.LaunchApp(arg, null) else Action.LaunchApp(null, arg)
            "url" -> Action.OpenUrl(plainTemplate(arg, path))
            "builtin" -> builtin(arg, null, path)
            "mode" -> Action.SwitchMode(arg)
            "action", "ref" -> Action.Ref(arg)
            "settings" -> settings(arg, path)
            "calc" -> Action.Calculate(plainTemplate(arg, path))
            else -> {
                // "https://..." and custom schemes like "obsidian://new" as shorthand URLs
                if (s.substring(colon).startsWith("://") || kind == "http" || kind == "https" || kind == "mailto" || kind == "tel") Action.OpenUrl(plainTemplate(s, path))
                else { error(path, "unknown action shorthand \"$kind:\""); null }
            }
        }
    }

    private fun looksLikePackage(s: String) = s.contains('.') && s.none { it.isWhitespace() } && s.first().isLetter()

    private fun builtin(name: String, arg: String?, path: String): Action? {
        val cmd = BuiltinCommand.fromId(name)
        if (cmd == null) { error(path, "unknown builtin \"$name\"; known: ${BuiltinCommand.entries.joinToString { it.id }}"); return null }
        return Action.Builtin(cmd, arg)
    }

    private fun settings(panel: String, path: String): Action? {
        val intent = SettingsCatalog.resolve(panel)
        if (intent == null) { error(path, "unknown settings panel \"$panel\"; use an id (${SettingsCatalog.entries.take(6).joinToString { it.id }}, ...) or a full intent action"); return null }
        return Action.OpenSettings(panel, intent)
    }

    private fun parseActionObject(o: JsonObject, path: String, depth: Int): Action? {
        val type = o["type"]?.let { str(it, "$path.type") } ?: run { error(path, "action object needs a \"type\""); return null }
        val keys = ACTION_KEYS[type] ?: run { error("$path.type", "unknown action type \"$type\"; known: ${ACTION_KEYS.keys.joinToString()}"); return null }
        warnUnknown(o, path, keys + "type")
        fun s(key: String) = o[key]?.let { str(it, "$path.$key") }
        fun req(key: String): String? = s(key) ?: run { error(path, "\"$type\" action needs \"$key\""); null }
        /** Non-http template field: secrets are rejected (see [plainTemplate]). */
        fun tpl(key: String): Template? = s(key)?.let { plainTemplate(it, "$path.$key") }
        return when (type) {
            "launchApp" -> {
                val pkg = s("package"); val label = s("label")
                if (pkg == null && label == null) { error(path, "launchApp needs \"package\" or \"label\""); null } else Action.LaunchApp(pkg, label, s("activity"))
            }
            "launchShortcut" -> {
                val id = req("shortcutId") ?: return null
                val pkg = s("package"); val app = s("app")
                if (pkg == null && app == null) { error(path, "launchShortcut needs \"package\" or \"app\" (label)"); null } else Action.LaunchShortcut(pkg, app, id)
            }
            "openUrl" -> Action.OpenUrl(plainTemplate(req("url") ?: return null, "$path.url"), s("package"))
            "intent" -> {
                val target = when (s("target")?.lowercase()) {
                    null, "activity" -> IntentTarget.ACTIVITY
                    "broadcast" -> IntentTarget.BROADCAST
                    "service" -> IntentTarget.SERVICE
                    else -> { error("$path.target", "must be activity, broadcast or service"); return null }
                }
                val action = s("action")
                val component = s("component")
                var pkg = s("package")
                var cls = s("class")
                if (component != null) {
                    val slash = component.indexOf('/')
                    if (slash <= 0) { error("$path.component", "must be \"package/class\""); return null }
                    pkg = component.substring(0, slash)
                    val c = component.substring(slash + 1)
                    cls = if (c.startsWith(".")) pkg + c else c
                }
                if (action == null && pkg == null) { error(path, "intent needs at least \"action\", \"package\" or \"component\""); return null }
                Action.RawIntent(
                    action = action, data = tpl("data"), mimeType = s("mimeType"), packageName = pkg, className = cls,
                    categories = o["categories"]?.let { stringList(it, "$path.categories") } ?: emptyList(),
                    extras = o["extras"]?.let { parseExtras(it, "$path.extras") } ?: emptyMap(),
                    flags = o["flags"]?.let { stringList(it, "$path.flags") } ?: emptyList(),
                    target = target,
                )
            }
            "calculate" -> Action.Calculate(plainTemplate(s("expression") ?: "{query}", "$path.expression"))
            "http" -> {
                val method = (s("method") ?: "POST").uppercase()
                if (method !in HTTP_METHODS) { error("$path.method", "unsupported method $method"); return null }
                val url = req("url") ?: return null
                if (!url.startsWith("https://") && !url.startsWith("http://") && !url.startsWith("{")) {
                    error("$path.url", "must start with https:// or http://"); return null
                }
                if (url.startsWith("http://")) {
                    val host = when (val h = cleartextHost(url)) {
                        is HttpHost.Ok -> h.host
                        is HttpHost.Bad -> { error("$path.url", h.reason); return null }
                    }
                    if (CleartextPolicy.allows(host)) warn("$path.url", "plain http sends data unencrypted; prefer https")
                    else { error("$path.url", "Android blocks plain http to \"$host\" (only ${CleartextPolicy.DESCRIPTION} may use http); use https"); return null }
                }
                val headers = LinkedHashMap<String, Template>()
                o["headers"]?.let { hv ->
                    val ho = hv.asObject ?: run { error("$path.headers", "must be an object"); return null }
                    for ((k, value) in ho.members) {
                        val sv = str(value, "$path.headers.$k") ?: return null
                        headers[k] = Template.compile(sv)
                        if (k.equals("authorization", true) && !sv.contains("{secret:")) {
                            warn("$path.headers.$k", "looks like a credential written inline; use {secret:NAME} so it stays on the device")
                        }
                    }
                }
                Action.Http(
                    method = method, url = Template.compile(url), headers = headers, body = s("body")?.let { Template.compile(it) },
                    contentType = s("contentType"),
                    timeoutMs = o["timeoutMs"]?.asNumber?.toInt()?.coerceIn(500, 120_000) ?: 15_000,
                    showResponse = o["showResponse"]?.let { bool(it, "$path.showResponse") } ?: false,
                    successMessage = s("successMessage"),
                )
            }
            "settings" -> settings(req("panel") ?: return null, path)
            "builtin" -> builtin(req("command") ?: return null, s("argument"), path)
            "switchMode" -> Action.SwitchMode(req("mode") ?: return null)
            "sequence" -> {
                val arr = o["actions"]?.asArray ?: run { error(path, "sequence needs an \"actions\" array"); return null }
                val list = arr.items.mapIndexedNotNull { i, item -> parseActionInner(item, "$path.actions[$i]", depth + 1) }
                if (list.size != arr.size) return null
                Action.Sequence(list, o["stopOnError"]?.let { bool(it, "$path.stopOnError") } ?: true)
            }
            "ref" -> Action.Ref(req("id") ?: return null)
            "copy" -> Action.Copy(plainTemplate(req("text") ?: return null, "$path.text"))
            "message" -> Action.Message(plainTemplate(req("text") ?: return null, "$path.text"))
            "none" -> Action.None
            else -> null
        }
    }

    private fun parseExtras(v: JsonValue, path: String): Map<String, ExtraValue>? {
        val o = v.asObject ?: run { error(path, "extras must be an object"); return null }
        val out = LinkedHashMap<String, ExtraValue>()
        for ((k, ev) in o.members) {
            out[k] = when (ev) {
                is JsonString -> ExtraValue.Str(plainTemplate(ev.value, "$path.$k"))
                is JsonBool -> ExtraValue.Bool(ev.value)
                is JsonNumber -> {
                    val d = ev.value
                    when {
                        d != Math.floor(d) -> ExtraValue.DoubleV(d)
                        d >= Int.MIN_VALUE && d <= Int.MAX_VALUE -> ExtraValue.IntV(d.toInt())
                        else -> ExtraValue.LongV(d.toLong())
                    }
                }
                is JsonArray -> ExtraValue.StrList(stringList(ev, "$path.$k") ?: continue)
                is JsonObject -> {
                    // typed form: {"long": 5} / {"double": 1} / {"string": "x"}
                    when {
                        ev["long"] != null -> ExtraValue.LongV(ev["long"]!!.asNumber?.toLong() ?: run { error("$path.$k", "long must be a number"); continue })
                        ev["double"] != null -> ExtraValue.DoubleV(ev["double"]!!.asNumber ?: run { error("$path.$k", "double must be a number"); continue })
                        ev["int"] != null -> ExtraValue.IntV(ev["int"]!!.asNumber?.toInt() ?: run { error("$path.$k", "int must be a number"); continue })
                        ev["string"] != null -> ExtraValue.Str(plainTemplate(ev["string"]!!.asString ?: run { error("$path.$k", "string must be a string"); continue }, "$path.$k.string"))
                        else -> { error("$path.$k", "typed extra needs one of long, double, int, string"); continue }
                    }
                }
                JsonNull -> { error("$path.$k", "extra value cannot be null"); continue }
            }
        }
        return out
    }

    // ---------------------------------------------------------------- cross references

    private fun validateReferences(config: LauncherConfig): LauncherConfig {
        val modeIds = config.modes.map { it.id }.toSet()
        val customIds = (config.actions + config.commands).associateBy { it.id }

        fun check(action: Action, path: String, stack: List<String>): Boolean {
            return when (action) {
                is Action.SwitchMode -> if (action.modeId !in modeIds) { error(path, "unknown mode \"${action.modeId}\""); false } else true
                is Action.Ref -> {
                    val target = customIds[action.id]
                    when {
                        target == null -> { error(path, "unknown action id \"${action.id}\""); false }
                        action.id in stack -> { error(path, "reference cycle: ${(stack + action.id).joinToString(" -> ")}"); false }
                        else -> check(target.action, path, stack + action.id)
                    }
                }
                is Action.Sequence -> action.actions.withIndex().all { (i, a) -> check(a, "$path.actions[$i]", stack) }
                else -> true
            }
        }

        val validActions = config.actions.filterIndexed { i, a -> check(a.action, "$.actions[$i].action", listOf(a.id)) }
        val validCommands = config.commands.filterIndexed { i, a -> check(a.action, "$.commands[$i].action", listOf(a.id)) }
        val gestures = config.gestures.filter { (g, a) -> check(a, "$.gestures.${g.id}", emptyList()) }
        val keys = config.keys.filter { (k, a) -> check(a, "$.keys.${k.id}", emptyList()) }
        val codes = config.keyCodes.filter { (k, a) -> check(a, "$.keys.code:$k", emptyList()) }
        val modes = config.modes.mapIndexed { i, m ->
            m.copy(
                onEnter = m.onEnter?.takeIf { check(it, "$.modes[$i].onEnter", emptyList()) },
                gestures = m.gestures.filter { (g, a) -> check(a, "$.modes[$i].gestures.${g.id}", emptyList()) },
                pins = m.pins?.filterIndexed { j, p -> check(p.action, "$.modes[$i].pins[$j]", emptyList()) },
            )
        }
        val pins = config.home.pins.filterIndexed { j, p -> check(p.action, "$.home.pins[$j]", emptyList()) }
        // A fallback needs a title: its own, or that of the custom action it refers to.
        val fallbacks = config.search.fallbacks.filterIndexed { j, f ->
            val p = "$.search.fallbacks[$j]"
            when {
                // Inherited defaults ("action:agent") whose action an override removed: just skip.
                !explicitFallbacks && f.action is Action.Ref && customIds[f.action.id] == null -> false
                !check(f.action, p, emptyList()) -> false
                f.title == null && f.action !is Action.Ref -> { error(p, "a fallback that is not \"action:<id>\" needs a title"); false }
                else -> true
            }
        }

        // keyword uniqueness (first wins) and collisions with jump prefixes
        val seenKeywords = HashMap<String, String>()
        (validActions + validCommands).forEach { a ->
            val k = a.keyword ?: return@forEach
            val prev = seenKeywords.putIfAbsent(k, a.id)
            if (prev != null) warn("$.actions", "keyword \"$k\" is used by both \"$prev\" and \"${a.id}\"; \"$prev\" wins")
            if (config.search.jumps.containsKey(k)) warn("$.actions", "keyword \"$k\" of \"${a.id}\" is shadowed by a search jump")
        }
        return config.copy(
            actions = validActions, commands = validCommands, gestures = gestures, keys = keys, modes = modes,
            keyCodes = codes,
            home = config.home.copy(pins = pins),
            search = config.search.copy(fallbacks = fallbacks),
        )
    }

    // ---------------------------------------------------------------- primitives

    private fun error(path: String, msg: String) { issues.add(ConfigIssue(path, msg, Severity.ERROR)) }
    private fun warn(path: String, msg: String) { issues.add(ConfigIssue(path, msg, Severity.WARNING)) }

    private fun warnUnknown(o: JsonObject, path: String, known: Set<String>) {
        for (k in o.keys) if (k !in known && !k.startsWith("//") && !k.startsWith("_")) {
            warn("$path.$k", "unknown key (ignored)")
        }
    }

    private fun str(v: JsonValue, path: String): String? =
        v.asString ?: run { error(path, "must be a string, got ${v.typeName}"); null }

    private fun bool(v: JsonValue, path: String): Boolean? =
        v.asBoolean ?: run { error(path, "must be true or false, got ${v.typeName}"); null }

    private fun boolOr(o: JsonObject, key: String, path: String, d: Boolean) = o[key]?.let { bool(it, "$path.$key") } ?: d
    private fun strOr(o: JsonObject, key: String, path: String, d: String) = o[key]?.let { str(it, "$path.$key") } ?: d

    private fun intOr(o: JsonObject, key: String, path: String, d: Int, range: IntRange): Int {
        val v = o[key] ?: return d
        val n = v.asNumber
        if (n == null || n != Math.floor(n) || n.toInt() !in range) {
            error("$path.$key", "must be an integer in ${range.first}..${range.last}")
            return d
        }
        return n.toInt()
    }

    private fun stringList(v: JsonValue, path: String): List<String>? {
        val a = v.asArray ?: run { error(path, "must be an array of strings"); return null }
        return a.items.mapIndexedNotNull { i, item -> str(item, "$path[$i]") }
    }

    companion object {
        const val SUPPORTED_VERSION = 1
        private val ID_RE = Regex("[A-Za-z0-9_.-]+")
        private val HTTP_METHODS = setOf("GET", "POST", "PUT", "PATCH", "DELETE")
        const val SECRET_PLACEMENT = "{secret:NAME} is not allowed here: secrets are only allowed in http actions (in \"url\", \"headers\" and \"body\"), so they are never shown, copied or handed to another app"
        private val TOP_KEYS = setOf(
            "\$schema", "version", "home", "search", "gestures", "keys", "modes", "defaultMode",
            "actions", "commands", "builtinCommands", "settings", "dashboard", "eink", "lockscreen",
        )
        private val HHMM = Regex("([01]\\d|2[0-3]):([0-5]\\d)")
        private val LOCK_KEYS = setOf(
            "enabled", "onUnlock", "intervalMinutes", "hours", "whileAsleep", "layout", "mono", "art",
            "minBatteryPercent", "bottomInset", "settleMs", "stampRenderTime",
        )
        private val HOME_KEYS = setOf("showDate", "showClock", "showBattery", "showStatusBar", "alignment", "bold", "dateFormat", "clock24h", "hint", "pins", "softwareRendering", "renderer", "homeOpensSearch", "jumpCut", "theme", "volumeKeys")
        private val PIN_KEYS = setOf("label", "package", "activity", "action")
        private val SEARCH_KEYS = setOf("autoShowKeyboard", "maxResults", "showRecents", "recentCount", "includeShortcuts", "hidden", "jumps", "frecencyHalfLifeDays", "calculator",
            "autoLaunch", "autoLaunchMinChars", "fallbacks", "learn", "freezeArgumentList",
        )
        private val FALLBACK_KEYS = setOf("title", "action")
        private val EINK_KEYS = setOf("damage", "coalesceMs", "launchTapGuardMs", "panel")
        private val MODE_KEYS = setOf("id", "name", "summary", "pins", "gestures", "onEnter", "settings")
        /** Device settings a mode may set (see ActionExecutor.applyModeSettings). */
        val MODE_SETTINGS = setOf("wifi", "bluetooth", "frontLight", "refresh", "notifications")
        private val CUSTOM_KEYS = setOf("id", "title", "subtitle", "keyword", "aliases", "action", "hidden")
        private val DASH_KEYS = setOf("countdown", "stats", "remember", "art", "endpoint")
        private val ACTION_KEYS: Map<String, Set<String>> = mapOf(
            "launchApp" to setOf("package", "label", "activity"),
            "launchShortcut" to setOf("package", "app", "shortcutId"),
            "openUrl" to setOf("url", "package"),
            "intent" to setOf("action", "data", "mimeType", "package", "class", "component", "categories", "extras", "flags", "target"),
            "calculate" to setOf("expression"),
            "http" to setOf("method", "url", "headers", "body", "contentType", "timeoutMs", "showResponse", "successMessage"),
            "settings" to setOf("panel"),
            "builtin" to setOf("command", "argument"),
            "switchMode" to setOf("mode"),
            "sequence" to setOf("actions", "stopOnError"),
            "ref" to setOf("id"),
            "copy" to setOf("text"),
            "message" to setOf("text"),
            "none" to emptySet(),
        )
        val ACTION_TYPES: Set<String> get() = ACTION_KEYS.keys
    }
}

private sealed interface HttpHost {
    data class Ok(val host: String) : HttpHost
    data class Bad(val reason: String) : HttpHost
}

/**
 * Host of a literal `http://` URL, parsed the way an HTTP client will see it (RFC 3986 via
 * [java.net.URI]): the authority ends at the first `/`, `?` or `#`, userinfo before `@` is
 * dropped, the port and IPv6 brackets are stripped, and the result is lowercased. Only the
 * authority is handed to [java.net.URI] so `{placeholders}` in the path or query don't trip it.
 * A placeholder inside the authority is refused: the cleartext check needs a host fixed at
 * config time, and a rendered value could point plain http anywhere.
 */
private fun cleartextHost(url: String): HttpHost {
    val rest = url.removePrefix("http://")
    val end = rest.indexOfFirst { it == '/' || it == '?' || it == '#' }.let { if (it < 0) rest.length else it }
    val authority = rest.substring(0, end)
    if ('{' in authority || '}' in authority) {
        return HttpHost.Bad("plain http needs a fixed host; a {placeholder} in the host, port or user part is not allowed (use https, or put placeholders in the path/query)")
    }
    val host = try {
        java.net.URI("http://$authority/").parseServerAuthority().host
    } catch (e: java.net.URISyntaxException) {
        null
    }
    if (host.isNullOrEmpty()) return HttpHost.Bad("not a valid http URL: cannot read a host from \"$authority\"")
    return HttpHost.Ok(host.removePrefix("[").removeSuffix("]").lowercase())
}
