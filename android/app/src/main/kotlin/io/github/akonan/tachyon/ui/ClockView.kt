package io.github.akonan.tachyon.ui

import android.content.Context
import android.graphics.Canvas
import android.os.Trace
import android.view.View
import io.github.akonan.tachyon.Perf

/**
 * Date, large clock and battery/Wi-Fi line of Home (`01-home.html`, top block). A separate
 * View so a minute tick re-records only this display list and the e-ink damage region stays
 * the clock area instead of the whole screen. It never handles touches; [LauncherView]
 * underneath owns gestures and tap regions.
 */
class ClockView(context: Context) : View(context) {
    var ui: Ui? = null
        set(value) { field = value; computeLayout() }

    /** Drawn only on Home; other screens leave this area to [LauncherView]. */
    var visibleOnScreen = true
        set(value) { if (field != value) { field = value; invalidate() } }

    var showDate = true
    var showClock = true
    var showBattery = true

    private var dateText = ""
    private var timeText = ""
    private var batteryText = ""

    // Layout (px, relative to this view).
    private var dateBase = 0f
    private var clockBase = 0f
    private var batteryBase = 0f
    private var x = 0f
    var dateBottom = 0f; private set
    var clockBottom = 0f; private set
    var contentBottom = 0f; private set

    var topInset = 0f
        set(value) { if (field != value) { field = value; computeLayout(); invalidate() } }

    /** Update texts; repaints only when something visible changed. Returns true if it did. */
    fun setTexts(date: String, time: String, battery: String): Boolean {
        if (date == dateText && time == timeText && battery == batteryText) return false
        dateText = date; timeText = time; batteryText = battery
        if (visibleOnScreen) invalidate()
        return true
    }

    private fun computeLayout() {
        val ui = ui ?: return
        x = ui.homeSide
        var y = topInset + ui.screenTop
        if (showDate) {
            dateBase = ui.baselineNormal(ui.date, y)
            y += ui.lineHeight(ui.date)
            dateBottom = y
            y += ui.px(6f)
        }
        if (showClock) {
            val h = ui.px(108f) // line-height: 1
            clockBase = ui.baselineCentered(ui.clock, y, h)
            y += h
            clockBottom = y
            y += ui.px(6f)
        }
        if (showBattery) {
            batteryBase = ui.baselineNormal(ui.battery, y)
            y += ui.lineHeight(ui.battery)
        }
        contentBottom = y
    }

    fun preferredHeight(): Int = (contentBottom + (ui?.px(4f) ?: 0f)).toInt() + 1

    override fun onDraw(canvas: Canvas) {
        Perf.markWindowDrew()
        if (!visibleOnScreen) return
        val ui = ui ?: return
        Trace.beginSection(Perf.CLOCK_DRAW)
        if (showDate) canvas.drawText(dateText, x, dateBase, ui.date)
        if (showClock) canvas.drawText(timeText, x, clockBase, ui.clock)
        if (showBattery) canvas.drawText(batteryText, x, batteryBase, ui.battery)
        Trace.endSection()
    }
}
