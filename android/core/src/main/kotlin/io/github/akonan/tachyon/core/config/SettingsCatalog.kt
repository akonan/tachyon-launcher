package io.github.akonan.tachyon.core.config

/**
 * Android settings screens exposed as search results and as `settings` action panels.
 * Data only; :app turns [intentAction] into an Intent. Ids are stable config names.
 */
object SettingsCatalog {
    data class Entry(val id: String, val title: String, val intentAction: String, val aliases: List<String> = emptyList())

    val entries: List<Entry> = listOf(
        Entry("wifi", "Wi-Fi", "android.settings.WIFI_SETTINGS", listOf("wlan", "wireless")),
        Entry("internet", "Internet panel", "android.settings.panel.action.INTERNET_CONNECTIVITY"),
        Entry("bluetooth", "Bluetooth", "android.settings.BLUETOOTH_SETTINGS", listOf("bt")),
        Entry("mobileData", "Mobile data", "android.settings.DATA_ROAMING_SETTINGS", listOf("cellular")),
        Entry("dataUsage", "Data usage", "android.settings.DATA_USAGE_SETTINGS"),
        Entry("airplane", "Airplane mode", "android.settings.AIRPLANE_MODE_SETTINGS", listOf("flight")),
        Entry("hotspot", "Hotspot & tethering", "android.settings.TETHER_SETTINGS"),
        Entry("vpn", "VPN", "android.settings.VPN_SETTINGS"),
        Entry("nfc", "NFC", "android.settings.NFC_SETTINGS"),
        Entry("display", "Display", "android.settings.DISPLAY_SETTINGS", listOf("brightness", "screen")),
        Entry("nightLight", "Night light", "android.settings.NIGHT_DISPLAY_SETTINGS"),
        Entry("sound", "Sound", "android.settings.SOUND_SETTINGS", listOf("volume", "audio")),
        Entry("volume", "Volume panel", "android.settings.panel.action.VOLUME"),
        Entry("dnd", "Do not disturb", "android.settings.ZEN_MODE_SETTINGS", listOf("silent", "zen")),
        Entry("notifications", "Notifications", "android.settings.NOTIFICATION_SETTINGS"),
        Entry("battery", "Battery", "android.intent.action.POWER_USAGE_SUMMARY", listOf("power")),
        Entry("batterySaver", "Battery saver", "android.settings.BATTERY_SAVER_SETTINGS"),
        Entry("storage", "Storage", "android.settings.INTERNAL_STORAGE_SETTINGS"),
        Entry("apps", "Apps", "android.settings.APPLICATION_SETTINGS", listOf("applications")),
        Entry("defaultApps", "Default apps", "android.settings.MANAGE_DEFAULT_APPS_SETTINGS"),
        Entry("home", "Home app", "android.settings.HOME_SETTINGS", listOf("launcher")),
        Entry("location", "Location", "android.settings.LOCATION_SOURCE_SETTINGS", listOf("gps")),
        Entry("security", "Security", "android.settings.SECURITY_SETTINGS", listOf("lock")),
        Entry("privacy", "Privacy", "android.settings.PRIVACY_SETTINGS"),
        Entry("accounts", "Accounts", "android.settings.SYNC_SETTINGS", listOf("sync")),
        Entry("accessibility", "Accessibility", "android.settings.ACCESSIBILITY_SETTINGS", listOf("a11y")),
        Entry("keyboard", "Keyboard", "android.settings.INPUT_METHOD_SETTINGS", listOf("ime", "input")),
        Entry("language", "Language", "android.settings.LOCALE_SETTINGS", listOf("locale")),
        Entry("dateTime", "Date & time", "android.settings.DATE_SETTINGS", listOf("clock", "timezone")),
        Entry("developer", "Developer options", "android.settings.APPLICATION_DEVELOPMENT_SETTINGS", listOf("adb", "debugging")),
        Entry("about", "About device", "android.settings.DEVICE_INFO_SETTINGS", listOf("build", "version")),
        Entry("usageAccess", "Usage access", "android.settings.USAGE_ACCESS_SETTINGS"),
        Entry("overlay", "Display over other apps", "android.settings.action.MANAGE_OVERLAY_PERMISSION"),
        Entry("notificationAccess", "Notification access", "android.settings.ACTION_NOTIFICATION_LISTENER_SETTINGS"),
        Entry("cast", "Cast", "android.settings.CAST_SETTINGS"),
        Entry("print", "Printing", "android.settings.ACTION_PRINT_SETTINGS"),
        Entry("settings", "All settings", "android.settings.SETTINGS", listOf("system")),
    )

    private val byId = entries.associateBy { it.id.lowercase() }

    fun byId(id: String): Entry? = byId[id.lowercase()]

    /** A panel is a catalog id or a raw intent action (contains a dot). */
    fun resolve(panel: String): String? = byId(panel)?.intentAction ?: panel.takeIf { it.contains('.') && !it.contains(' ') }
}
