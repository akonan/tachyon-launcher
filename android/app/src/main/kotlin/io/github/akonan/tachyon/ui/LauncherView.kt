package io.github.akonan.tachyon.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.os.SystemClock
import android.os.Trace
import android.text.Editable
import android.text.InputType
import android.text.Selection
import android.text.SpannableStringBuilder
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputConnection
import io.github.akonan.tachyon.Exp
import io.github.akonan.tachyon.Perf
import io.github.akonan.tachyon.TestHooks
import io.github.akonan.tachyon.core.action.Gesture
import io.github.akonan.tachyon.core.config.Alignment
import kotlin.math.abs

/**
 * The whole launcher UI except the clock block: one custom View, drawn with Canvas calls only
 * (no inflation, no RecyclerView, no EditText, no animation, no ripple). It is also the text
 * editor for the IME (static caret: a blinking cursor would repaint e-ink twice a second).
 *
 * Two layouts, both from the design handoff:
 * - [Mode.HOME] (`01-home.html`): Pinned label, pinned app rows, search bar, hint line.
 * - [Mode.LIST] (`02-search.html`): header, rows stacked upward from the bar with the best
 *   match nearest the bar, one inverted selected row, search field + Actions button, hint.
 *
 * - [Mode.SCREEN] (`03-actions.html`, `04-commands.html`): label + heading, rows stacked upward,
 *   back button + filter field (optionally with a `>` prompt) or a wide button, hint.
 * - [Mode.MODES] (`05-modes.html`): mode cards (active inverted), schedule row, back + Edit modes.
 * - [Mode.DASH] (`06-dashboard.html`): [DashboardLayout] plus back + Edit dashboard.
 *
 * The view holds plain display state that the activity fills in; every state change is one
 * [invalidate] (one frame, one e-ink update). All screens share the same row, bar and button
 * primitives ([drawRows], [drawBar], [drawField], [drawBox]).
 *
 * Damage ([damageRegions], `eink.damage`): in the software window (the default renderer) a
 * dirty rectangle is honoured, so [invalidate] compares the state against what the last frame
 * drew (header, each row slot, bar, hint) and invalidates only the union of what changed: a
 * selection move repaints two rows, a keystroke in argument mode only the bar and the preview
 * row. Hardware windows ignore dirty rectangles (whole view, as before). [coalesceMs] > 0 holds
 * back a frame while the previous one is younger than that (typing bursts, held volume keys).
 */
class LauncherView(context: Context) : View(context) {

    enum class Mode { HOME, LIST, SCREEN, MODES, DASH }

    interface Listener {
        fun onPinTap(index: Int)
        fun onBarTap()
        fun onRowTap(index: Int)
        fun onActionsTap()
        fun onGesture(gesture: Gesture): Boolean
        fun onQueryEdited()
        fun onEditorGo()
        fun onTypedOnHome(text: CharSequence)
        fun onBackTap()
        fun onButtonTap()
        fun onRowLongPress(index: Int)
        fun onPinLongPress(index: Int)
        fun onCardTap(index: Int)
        fun onScheduleTap()
    }

    var listener: Listener? = null
    var ui: Ui? = null
        set(value) { field = value; relayout() }

    var mode = Mode.HOME
        set(value) { if (field != value) { field = value; relayout() } }

    // ---------------------------------------------------------------- Home state
    var pinLabels: Array<String> = emptyArray()
        set(value) { field = value; relayout() }
    /** Per pin: false when the app is not installed (label did not match); drawn dimmed. */
    var pinResolved: BooleanArray = BooleanArray(0)
    /** Pins actually drawn (the rest did not fit above the bar); volume keys stay within these. */
    val visiblePinCount: Int get() = pinCount
    var pinBold = true
    var pinAlignment = Alignment.LEFT
    var pinSelected = -1
    var showPinnedLabel = true
    var homeHint: String? = null
        set(value) { if (field != value) { field = value; relayout() } }
    /** First run (no pins, no config.json): [TIPS] are drawn where the pins would be. */
    var showTips = false
        set(value) { if (field != value) { field = value; relayout() } }

    /** Bottom of the clock block in this view's coordinates; pins never overlap it. */
    var clockBottom = 0f
        set(value) { if (field != value) { field = value; relayout() } }

    /** Gestures bound in config; double-tap detection only runs when bound. */
    var doubleTapEnabled = false

    // ---------------------------------------------------------------- List state
    // Row arrays hold MAX_ROWS until a longer list (all apps) needs more: see [ensureRows].
    var rowTitle = arrayOfNulls<String>(MAX_ROWS)
        private set
    var rowType = arrayOfNulls<String>(MAX_ROWS)
        private set
    var rowVerb = arrayOfNulls<String>(MAX_ROWS)
        private set
    var rowCount = 0
    /** Selected row; setting it lets the list follow the selection again after a touch scroll. */
    var selected = 0
        set(value) { field = value; scrollPinned = false }
    /** True after a touch page-scroll: the drawn window stays put even if the selection is off-screen. */
    private var scrollPinned = false
    var header = ""
    var listHint = "Volume keys move · Smart key opens"
    var actionsLabel: String? = "Actions"
        set(value) { if (field != value) { field = value; relayout() } }
    /** Characters of the query from this index on are drawn as dots (secret values). */
    var maskFrom = -1

    /** Right-hand value of a row (`04-commands`: "Off", "40%"); drawn instead of the type label. */
    var rowValue = arrayOfNulls<String>(MAX_ROWS)
        private set

    /** Row slots available now; [rowCount] must not exceed it. */
    val rowSlots: Int get() = rowTitle.size

    /**
     * Grow the row arrays to [n] slots (the all-apps list). Only lists longer than any grown
     * before allocate; drawing and layout still visit just the rows up to [rowCount].
     */
    fun ensureRows(n: Int) {
        if (n <= rowTitle.size) return
        rowTitle = rowTitle.copyOf(n); rowType = rowType.copyOf(n); rowVerb = rowVerb.copyOf(n); rowValue = rowValue.copyOf(n)
        rowTop = rowTop.copyOf(n); rowBottom = rowBottom.copyOf(n)
        drawnTitle = drawnTitle.copyOf(n); drawnType = drawnType.copyOf(n); drawnVerb = drawnVerb.copyOf(n); drawnValue = drawnValue.copyOf(n)
        drawnFlags = drawnFlags.copyOf(n); drawnTop = drawnTop.copyOf(n); drawnBottom = drawnBottom.copyOf(n)
        nextTop = nextTop.copyOf(n); nextBottom = nextBottom.copyOf(n)
    }
    /** Draw the return glyph in the selected row (search only; 03/04 show just the tag). */
    var selectedGlyph = true
    /** First row drawn (rows below it are scrolled out of view); kept so [selected] is visible. */
    var scroll = 0

    /** Lines the search bar uses (argument mode wraps). */
    val barLineCount: Int get() = barLines
    /** Query text as the last frame drew it (tests: coalescing draws the newest state once). */
    val drawnQueryText: String get() = drawnQuery
    /** Top of the search bar in view coordinates (grows upward when it wraps). */
    val barTop: Float get() = barRect.top
    /** Bottom of the header block / top of the list area. */
    val listAreaTop: Float get() = listTop

    /** Rows actually drawn last frame (the rest did not fit). */
    var visibleRows = 0; private set

    // ---------------------------------------------------------------- Screen state (03-06)
    var screenLabel = ""
    var screenTitle = ""
    /** Wide button instead of the filter field ("Edit modes", "Edit dashboard"). */
    var barButton: String? = null
        set(value) { if (field != value) { field = value; relayout() } }
    /** Prompt drawn before the filter text (">" on Commands). */
    var fieldPrompt: String? = null
        set(value) { if (field != value) { field = value; relayout() } }
    /** Leading characters of [editable] not shown in the field (the ">" already drawn as prompt). */
    var fieldSkip = 0
    var showCaret = true
    var screenHint = ""

    /** Mode cards, bottom-first (card 0 sits directly above the schedule row). */
    var cardTitles: Array<String> = emptyArray()
    var cardKeys: Array<Array<String>> = emptyArray()
    var cardVals: Array<Array<String>> = emptyArray()
    var cardActive = -1
    var scheduleLabel = "Switch on a schedule"
    var scheduleValue = "Off"

    var dashboard: DashboardLayout? = null
    var dashboardData: io.github.akonan.tachyon.core.dashboard.DashboardData? = null
        set(value) { field = value; relayout() }

    // ---------------------------------------------------------------- shared state
    var status: String? = null
    var placeholder = "Search apps and commands"

    /** Black frame for the software full refresh. */
    var flashBlack = false

    /** `eink.damage` regions: invalidate only what changed (software window only). */
    var damageRegions = true
    /** `eink.coalesceMs`: minimum time between two frames during bursts (0 = off). */
    var coalesceMs = 0
    /** Taps before this uptime (ms) are ignored: an app was just launched (`eink.launchTapGuardMs`). */
    var tapGuardUntil = 0L
    /** Argument mode (after "keyword␣"): the search bar wraps and grows upward instead of scrolling. */
    var barWrap = false

    val editable: QueryEditable = QueryEditable()

    /** Secret value being typed: the IME session uses a password variation (no suggestion strip). */
    var passwordInput = false

    /** Home never uses it (the clock block sits under the status area), so no Home relayout. */
    var topInset = 0f
        set(value) { if (field != value) { field = value; if (mode != Mode.HOME) relayout() } }
    var bottomInset = 0f
        set(value) { if (field != value) { field = value; relayout() } }

    // ---------------------------------------------------------------- layout (px)
    private val pinTop = FloatArray(64)
    private var pinCount = 0
    private var tipCount = 0
    private var tipTop = 0f
    private var tipRow = 0f
    private var tipLabelBase = 0f
    private var pinLabelBase = 0f
    private var pinLabelVisible = false
    private var pinBase = 0f
    private val barRect = RectF()
    private val actionsRect = RectF()
    private var barTextX = 0f
    private var hintBase = 0f
    private var hintTop = 0f
    /** Lines the (wrapping) search bar uses; changing it is a relayout. */
    private var barLines = 1
    private var barTextAvail = 0f
    private var headerBase = 0f
    private var listTop = 0f
    private var listBottom = 0f
    private var rowTop = FloatArray(MAX_ROWS)
    private var rowBottom = FloatArray(MAX_ROWS)
    private var rowBase = 0f
    private var rowTypeBase = 0f
    private var selBase = 0f
    private var selTypeBase = 0f
    private var barTextBase = 0f
    private var placeholderBase = 0f
    private var buttonBase = 0f
    private var ellipsisRow = 0f
    private var ellipsisSel = 0f
    private var ellipsisPin = 0f
    private val backRect = RectF()
    private val fieldRect = RectF()
    private var labelBase = 0f
    private var headingBase = 0f
    private var fieldPromptBase = 0f
    private var fieldTextBase = 0f
    private var bigButtonBase = 0f
    private var rowValueBase = 0f
    private val cardTop = FloatArray(MAX_CARDS)
    private val cardBottom = FloatArray(MAX_CARDS)
    private var cardCount = 0
    private val scheduleRect = RectF()
    private var cardTitleOff = 0f
    private var cardLine0 = 0f
    private var cardLineStep = 0f
    private var scheduleBase = 0f
    private var cardTitleBaseOff = 0f
    private var cardTagBaseOff = 0f
    private var cardTagInvBaseOff = 0f
    private var cardKeyBaseOff = 0f
    private var scheduleValueBase = 0f

    init {
        isFocusable = true
        isFocusableInTouchMode = true
        // No default focus highlight / ripple on e-ink.
        defaultFocusHighlightEnabled = false
        isHapticFeedbackEnabled = false
        isSoundEffectsEnabled = false
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) = relayout()

    fun relayout() {
        layoutGen++
        val ui = ui ?: return
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return
        val hintH = ui.lineHeight(ui.hint)
        ellipsisRow = ui.row.measureText(ELLIPSIS)
        ellipsisSel = ui.selected.measureText(ELLIPSIS)
        ellipsisPin = ui.pinBold.measureText(ELLIPSIS)
        if (mode == Mode.HOME) {
            val bottom = h - bottomInset - ui.px(24f)
            hintTop = bottom - hintH
            hintBase = ui.baselineNormal(ui.hint, hintTop)
            val barBottom = hintTop - ui.labelGap
            barRect.set(ui.homeSide, barBottom - ui.barHeight, w - ui.homeSide, barBottom)
            barTextX = barRect.left + ui.px(2f) + ui.barPad + ui.searchIconSize + ui.barGap
            placeholderBase = ui.baselineCentered(ui.placeholder, barRect.top, ui.barHeight)
            barTextBase = ui.baselineCentered(ui.query, barRect.top, ui.barHeight)
            val pinsBottom = barRect.top - ui.px(28f)
            val labelH = ui.lineHeight(ui.label) + ui.px(8f)
            val minTop = clockBottom + ui.px(12f)
            // Fit as many pins as possible; drop the Pinned label first when space is short.
            val n = minOf(pinLabels.size, pinTop.size)
            var fit = n
            while (fit > 0 && pinsBottom - fit * ui.pinRow < minTop) fit--
            pinCount = fit
            var y = pinsBottom
            for (i in fit - 1 downTo 0) {
                y -= ui.pinRow
                pinTop[i] = y
            }
            pinLabelVisible = showPinnedLabel && fit > 0 && y - labelH >= minTop
            if (showTips && n == 0) {
                // Same block as the pins: lines stacked up from the bar, the label above them.
                tipRow = ui.lineHeight(ui.row) + ui.px(10f)
                var lines = TIPS.size
                while (lines > 0 && pinsBottom - lines * tipRow - labelH < minTop) lines--
                tipCount = lines
                tipTop = pinsBottom - lines * tipRow
                tipLabelBase = ui.baselineNormal(ui.label, tipTop - labelH)
            } else tipCount = 0
            if (pinLabelVisible) pinLabelBase = ui.baselineNormal(ui.label, y - labelH)
            pinBase = ui.baselineCentered(ui.pinBold, 0f, ui.pinRow)
        } else if (mode != Mode.LIST) {
            layoutScreen(ui, w, h, hintH)
        } else {
            val bottom = h - bottomInset - ui.px(14f)
            hintTop = bottom - hintH
            hintBase = ui.baselineNormal(ui.hint, hintTop)
            val barBottom = hintTop - ui.labelGap
            // A wrapping bar (argument mode) grows upward by one text line per extra line.
            val barTop = barBottom - ui.barHeight - (barLines - 1) * ui.lineHeight(ui.query)
            val label = actionsLabel
            if (label != null) {
                val bw = ui.px(2f) * 2 + ui.barPad * 2 + ui.button.measureText(label)
                actionsRect.set(w - ui.searchSide - bw, barBottom - ui.barHeight, w - ui.searchSide, barBottom)
                barRect.set(ui.searchSide, barTop, actionsRect.left - ui.px(8f), barBottom)
            } else {
                actionsRect.setEmpty()
                barRect.set(ui.searchSide, barTop, w - ui.searchSide, barBottom)
            }
            buttonBase = ui.baselineCentered(ui.button, barBottom - ui.barHeight, ui.barHeight)
            barTextX = barRect.left + ui.px(2f) + ui.barPad + ui.searchIconSize + ui.barGap
            barTextBase = ui.baselineCentered(ui.query, barTop, ui.barHeight)
            placeholderBase = ui.baselineCentered(ui.placeholder, barTop, ui.barHeight)
            listBottom = barTop - ui.px(14f)
            val headerTop = topInset + ui.screenTop
            headerBase = ui.baselineNormal(ui.label, headerTop)
            listTop = headerTop + ui.lineHeight(ui.label) + ui.px(8f)
            rowBase = ui.baselineCentered(ui.row, 0f, ui.listRow)
            rowTypeBase = ui.baselineCentered(ui.rowType, 0f, ui.listRow)
            selBase = ui.baselineCentered(ui.selected, 0f, ui.selRow)
            selTypeBase = ui.baselineCentered(ui.selectedType, 0f, ui.selRow)
        }
        invalidate()
    }

    /** Shared layout of screens 03-06: header block on top, back + field/button bar at the bottom. */
    private fun layoutScreen(ui: Ui, w: Float, h: Float, hintH: Float) {
        val bottom = h - bottomInset - ui.px(24f)
        hintTop = bottom - hintH
        hintBase = ui.baselineNormal(ui.hint, hintTop)
        val barBottom = hintTop - ui.labelGap
        val barTop = barBottom - ui.barHeight
        backRect.set(ui.searchSide, barTop, ui.searchSide + ui.barHeight, barBottom)
        fieldRect.set(backRect.right + ui.px(8f), barTop, w - ui.searchSide, barBottom)
        barRect.setEmpty()
        actionsRect.setEmpty()
        bigButtonBase = ui.baselineCentered(ui.bigButton, barTop, ui.barHeight)
        fieldPromptBase = ui.baselineCentered(ui.prompt, barTop, ui.barHeight)
        fieldTextBase = ui.baselineCentered(ui.field, barTop, ui.barHeight)
        placeholderBase = ui.baselineCentered(ui.placeholder, barTop, ui.barHeight)

        val headerTop = topInset + ui.screenTop
        labelBase = ui.baselineNormal(ui.label, headerTop)
        val headingTop = headerTop + ui.lineHeight(ui.label) + ui.px(6f)
        val headingH = ui.px(44f * 1.05f)
        headingBase = ui.baselineCentered(ui.heading, headingTop, headingH)
        listTop = headingTop + headingH + ui.px(8f)

        rowBase = ui.baselineCentered(ui.row, 0f, ui.listRow)
        rowTypeBase = ui.baselineCentered(ui.rowType, 0f, ui.listRow)
        rowValueBase = ui.baselineCentered(ui.rowValue, 0f, ui.listRow)
        selBase = ui.baselineCentered(ui.selected, 0f, ui.selRow)
        selTypeBase = ui.baselineCentered(ui.selectedType, 0f, ui.selRow)

        when (mode) {
            Mode.SCREEN -> listBottom = barTop - ui.px(14f)
            Mode.MODES -> {
                // Schedule row (56) 8 above the bar; cards stack upward from 8 above it, gap 12.
                val schedBottom = barTop - ui.px(8f)
                scheduleRect.set(ui.searchSide, schedBottom - ui.listRow, w - ui.searchSide, schedBottom)
                scheduleBase = ui.baselineCentered(ui.row, scheduleRect.top, ui.listRow)
                scheduleValueBase = ui.baselineCentered(ui.rowValue, scheduleRect.top, ui.listRow)
                val titleH = ui.lineHeight(ui.cardTitle)
                val lineH = ui.lineHeight(ui.cardKey)
                cardTitleBaseOff = ui.baselineNormal(ui.cardTitle, 0f)
                cardTagBaseOff = ui.baselineCentered(ui.cardTag, 0f, titleH)
                cardTagInvBaseOff = ui.baselineCentered(ui.cardTagInv, 0f, titleH)
                cardKeyBaseOff = ui.baselineNormal(ui.cardKey, 0f)
                cardTitleOff = ui.px(2f + 16f)
                cardLine0 = cardTitleOff + titleH + ui.px(12f)
                cardLineStep = lineH + ui.px(6f)
                var y = scheduleRect.top - ui.px(8f)
                var n = 0
                for (i in cardTitles.indices) {
                    if (i >= MAX_CARDS) break
                    val lines = cardKeys.getOrNull(i)?.size ?: 0
                    val ch = cardLine0 + lines * lineH + maxOf(0, lines - 1) * ui.px(6f) + ui.px(16f + 2f)
                    if (y - ch < listTop) break
                    cardBottom[i] = y
                    cardTop[i] = y - ch
                    y -= ch + ui.px(12f)
                    n++
                }
                cardCount = n
            }
            Mode.DASH -> {
                val d = dashboardData
                val l = dashboard
                if (d != null && l != null) l.set(d, w, topInset)
            }
            else -> Unit
        }
    }

    // ---------------------------------------------------------------- drawing

    private var firstDraw = true
    /** Set by [invalidate] (a real state change); a draw without it was caused by the clock tick. */
    private var selfDirty = true
    /** The activity sets this just before a minute tick repaints the clock (software window: we redraw too). */
    var clockTickPending = false

    override fun invalidate() {
        selfDirty = true
        // Only while a trace is recorded (benchmarks): the caller, for tachyon.drawCause.
        if ((Trace.isEnabled() || TestHooks.recordDrawCauses) && invalidateCause == null) invalidateCause = callerTag()
        stateGen++
        val c = coalesceMs
        if (c > 0 && lastDrawUptime != 0L) {
            val age = SystemClock.uptimeMillis() - lastDrawUptime
            if (age < c) {
                // Burst: the newest state is drawn once when the window ends.
                if (!coalescePosted) {
                    coalescePosted = true
                    postDelayed(coalesced, c - age)
                }
                return
            }
        }
        invalidateChanged()
    }

    private var invalidateCause: String? = null

    private fun callerTag(): String {
        val st = Throwable().stackTrace
        val sb = StringBuilder()
        var n = 0
        for (i in 2 until st.size) {
            val f = st[i]
            if (f.className.startsWith("android.") || f.className.startsWith("java.")) continue
            if (n > 0) sb.append('<')
            sb.append(f.className.substringAfterLast('.')).append('.').append(f.methodName).append(':').append(f.lineNumber)
            if (++n == 3) break
        }
        return sb.toString()
    }

    private var coalescePosted = false
    /** Bumped by every [invalidate]; [drawnGen] is the generation the last frame drew. */
    private var stateGen = 0
    private var drawnGen = -1
    private val coalesced = Runnable {
        coalescePosted = false
        // Another traversal (insets, the clock, a non-coalesced change) already drew the newest
        // state: no extra frame.
        if (drawnGen == stateGen) return@Runnable
        invalidateChanged()
    }

    /** Drop a pending coalesced repaint (stopped or detached: onStop resets the state anyway). */
    fun cancelCoalesced() {
        if (!coalescePosted) return
        removeCallbacks(coalesced)
        coalescePosted = false
    }

    override fun onDetachedFromWindow() {
        cancelCoalesced()
        super.onDetachedFromWindow()
    }
    private var lastDrawUptime = 0L

    /** Whole view, or (regions) only the union of what differs from the last drawn frame. */
    private fun invalidateChanged() {
        val ui = ui
        if (ui == null || !damageRegions || !drawnValid || isHardwareAccelerated || flashBlack || drawnFlash ||
            mode != drawnMode || layoutGen != drawnLayoutGen || width <= 0 ||
            (mode != Mode.LIST && mode != Mode.SCREEN && mode != Mode.HOME)
        ) {
            Perf.fullInvalidates++
            super.invalidate()
            return
        }
        val d = damageRect
        d.setEmpty()
        collectDamage(ui, d)
        if (d.isEmpty) {
            Perf.skippedInvalidates++
            return
        }
        d.inset(-DAMAGE_PAD, -DAMAGE_PAD)
        dirty.set(d.left.toInt(), d.top.toInt(), kotlin.math.ceil(d.right).toInt(), kotlin.math.ceil(d.bottom).toInt())
        Perf.partialInvalidates++
        @Suppress("DEPRECATION")
        super.invalidate(dirty)
    }

    private val damageRect = RectF()
    private val dirty = Rect()
    private val clip = Rect()

    // ---------------------------------------------------------------- what the last frame drew
    private var layoutGen = 0
    private var drawnLayoutGen = -1
    private var drawnValid = false
    private var drawnMode = Mode.HOME
    private var drawnFlash = false
    private var drawnHeader: String? = null
    private var drawnHeader2: String? = null
    private var drawnRowCount = 0
    private var drawnTitle = arrayOfNulls<String>(MAX_ROWS)
    private var drawnType = arrayOfNulls<String>(MAX_ROWS)
    private var drawnVerb = arrayOfNulls<String>(MAX_ROWS)
    private var drawnValue = arrayOfNulls<String>(MAX_ROWS)
    private var drawnFlags = IntArray(MAX_ROWS)
    private var drawnTop = FloatArray(MAX_ROWS)
    private var drawnBottom = FloatArray(MAX_ROWS)
    private var nextTop = FloatArray(MAX_ROWS)
    private var nextBottom = FloatArray(MAX_ROWS)
    private var drawnQuery = ""
    private var drawnMask = -1
    private var drawnPlaceholder: String? = null
    private var drawnCaret = true
    private var drawnPrompt: String? = null
    private var drawnSkip = 0
    private var drawnButton: String? = null
    private var drawnHint: String? = null
    private var drawnStatus: String? = null
    private val drawnPinFlags = IntArray(64)

    /** Hint/status text of the current mode (what [drawHint] / Home draw under the bar). */
    private fun currentHint(): String? = when (mode) {
        Mode.HOME -> homeHint
        Mode.LIST -> listHint
        else -> screenHint
    }

    private fun headerText(): String? = if (mode == Mode.LIST) header else screenLabel
    private fun header2(): String? = if (mode == Mode.SCREEN) screenTitle else null

    private fun rowFlags(i: Int): Int {
        val sel = i == selected
        var f = if (sel) F_SEL else 0
        if (sel && selectedGlyph) f = f or F_GLYPH
        if (!sel && i > scroll && i - 1 != selected) f = f or F_DIVIDER
        return f
    }

    private fun pinFlags(i: Int): Int {
        var f = if (i == pinSelected) F_SEL else 0
        if (i != pinSelected && i < pinCount - 1 && i + 1 != pinSelected) f = f or F_DIVIDER
        return f
    }

    /** Union into [d] every region whose content differs from the last frame. */
    private fun collectDamage(ui: Ui, d: RectF) {
        val w = width.toFloat()
        val h = height.toFloat()
        if (mode == Mode.HOME) {
            for (i in 0 until pinCount) {
                val diff = pinFlags(i) xor drawnPinFlags[i]
                if (diff == F_DIVIDER) d.union(0f, pinTop[i] + ui.pinRow - ui.divider, w, pinTop[i] + ui.pinRow)
                else if (diff != 0) d.union(0f, pinTop[i] - ui.divider, w, pinTop[i] + ui.pinRow)
            }
            if (barChanged()) d.union(barRect)
        } else {
            if (headerText() != drawnHeader || header2() != drawnHeader2) d.union(0f, 0f, w, listTop)
            // Rows: new layout vs drawn layout, slot by slot.
            layoutRows(ui, nextTop, nextBottom)
            val n = maxOf(rowCount, drawnRowCount).coerceAtMost(rowSlots)
            for (i in 0 until n) {
                val now = i < rowCount && nextTop[i] >= 0f
                val was = i < drawnRowCount && drawnTop[i] >= 0f
                if (!now && !was) continue
                val sameSlot = now && was && nextTop[i] == drawnTop[i] && nextBottom[i] == drawnBottom[i] &&
                    rowTitle[i] == drawnTitle[i] && rowType[i] == drawnType[i] &&
                    rowVerb[i] == drawnVerb[i] && rowValue[i] == drawnValue[i]
                if (sameSlot) {
                    val diff = rowFlags(i) xor drawnFlags[i]
                    if (diff == 0) continue
                    // Only the divider under this row appeared or vanished: a hairline, not the row.
                    if (diff == F_DIVIDER) { d.union(0f, nextBottom[i] - ui.divider, w, nextBottom[i]); continue }
                }
                if (was) d.union(0f, drawnTop[i], w, drawnBottom[i])
                if (now) d.union(0f, nextTop[i], w, nextBottom[i])
            }
            if (barChanged()) {
                if (mode == Mode.LIST) { d.union(barRect); if (!actionsRect.isEmpty) d.union(actionsRect) }
                else { d.union(backRect); d.union(fieldRect) }
            }
        }
        if (status != drawnStatus || currentHint() != drawnHint) d.union(0f, hintTop - ui.px(4f), w, h)
    }

    private fun barChanged(): Boolean =
        !editable.contentEquals(drawnQuery) || maskFrom != drawnMask || placeholder != drawnPlaceholder ||
            showCaret != drawnCaret || fieldPrompt != drawnPrompt || fieldSkip != drawnSkip || barButton != drawnButton

    private fun CharSequence.contentEquals(s: String): Boolean {
        if (length != s.length) return false
        for (i in 0 until length) if (this[i] != s[i]) return false
        return true
    }

    /** Remember what this frame drew (the whole state; pixels outside the dirty rect were already right). */
    private fun snapshotDrawn() {
        drawnValid = true
        drawnMode = mode
        drawnFlash = flashBlack
        drawnLayoutGen = layoutGen
        drawnHeader = headerText()
        drawnHeader2 = header2()
        val n = minOf(rowCount, rowSlots)
        drawnRowCount = n
        for (i in 0 until n) {
            drawnTitle[i] = rowTitle[i]; drawnType[i] = rowType[i]; drawnVerb[i] = rowVerb[i]; drawnValue[i] = rowValue[i]
            drawnFlags[i] = rowFlags(i)
            drawnTop[i] = rowTop[i]; drawnBottom[i] = rowBottom[i]
        }
        for (i in 0 until pinCount) drawnPinFlags[i] = pinFlags(i)
        if (!editable.contentEquals(drawnQuery)) drawnQuery = editable.toString()
        drawnMask = maskFrom
        drawnPlaceholder = placeholder
        drawnCaret = showCaret
        drawnPrompt = fieldPrompt
        drawnSkip = fieldSkip
        drawnButton = barButton
        drawnHint = currentHint()
        drawnStatus = status
    }

    override fun onDraw(canvas: Canvas) {
        Perf.markWindowDrew()
        val ui = ui ?: return
        // Repaints caused only by the minute tick are traced separately so repaint budgets count
        // state changes, not clock ticks.
        val section = when {
            firstDraw -> Perf.FIRST_DRAW
            !selfDirty && clockTickPending -> Perf.DRAW_TICK
            else -> Perf.DRAW
        }
        // Diagnosis of extra repaints (traces only): who asked for this draw.
        if ((Trace.isEnabled() || TestHooks.recordDrawCauses) && section == Perf.DRAW) {
            val cause = if (selfDirty) "tachyon.drawCause:" + (invalidateCause ?: "?") else Perf.DRAW_EXTERNAL
            Trace.beginSection(cause)
            Trace.endSection()
            if (TestHooks.recordDrawCauses) TestHooks.drawCauses += cause
        }
        invalidateCause = null
        selfDirty = false
        clockTickPending = false
        drawnGen = stateGen
        Trace.beginSection(section)
        // Software window: the clip is the dirty rectangle, i.e. the damage this frame reports.
        if (canvas.getClipBounds(clip)) {
            Perf.recordDamage(clip.width().toLong() * clip.height(), width.toLong() * height)
            Perf.lastDamage.set(clip)
        }
        try {
            if (flashBlack) {
                canvas.drawColor(ui.ink)
                return
            }
            when (mode) {
                Mode.HOME -> drawHome(canvas, ui)
                Mode.LIST -> drawList(canvas, ui)
                Mode.SCREEN -> drawScreen(canvas, ui)
                Mode.MODES -> drawModes(canvas, ui)
                Mode.DASH -> drawDash(canvas, ui)
            }
        } finally {
            Trace.endSection()
            snapshotDrawn()
            lastDrawUptime = SystemClock.uptimeMillis()
            Perf.markDrawn()
            // Software window: this draw is the frame (no RenderThread commit callback follows).
            if (!isHardwareAccelerated) Perf.homeFrameCommitted()
            if (firstDraw) {
                firstDraw = false
                firstDrawListener?.invoke()
                firstDrawListener = null
            }
        }
    }

    var firstDrawListener: (() -> Unit)? = null

    private fun drawHome(c: Canvas, ui: Ui) {
        val w = width.toFloat()
        if (pinLabelVisible) c.drawText(PINNED, ui.homeSide, pinLabelBase, ui.label)
        if (tipCount > 0) {
            c.drawText(START, ui.homeSide, tipLabelBase, ui.label)
            val base = ui.baselineCentered(ui.row, 0f, tipRow)
            for (i in 0 until tipCount) drawFitted(c, TIPS[i], ui.homeSide, tipTop + i * tipRow + base, w - 2 * ui.homeSide, ui.row, 0f)
        }
        val normal = if (pinBold) ui.pinBold else ui.pinRegular
        val maxW = w - 2 * ui.homeSide
        for (i in 0 until pinCount) {
            val top = pinTop[i]
            val sel = i == pinSelected
            if (sel) {
                c.drawRoundRect(ui.homeSide - ui.rowPad, top, w - ui.homeSide + ui.rowPad, top + ui.pinRow, ui.selRadius, ui.selRadius, ui.inkFill)
            } else if (i < pinCount - 1 && i + 1 != pinSelected) {
                c.drawRect(ui.homeSide, top + ui.pinRow - ui.divider, w - ui.homeSide, top + ui.pinRow, ui.dividerFill)
            }
            val p = when {
                sel -> ui.pinSelected
                i < pinResolved.size && !pinResolved[i] -> if (pinBold) ui.pinBoldDim else ui.pinRegularDim
                else -> normal
            }
            val label = pinLabels[i]
            val tw = minOf(p.measureText(label), maxW)
            val x = when (pinAlignment) {
                Alignment.LEFT -> ui.homeSide
                Alignment.CENTER -> (w - tw) / 2f
                Alignment.RIGHT -> w - ui.homeSide - tw
            }
            drawFitted(c, label, x, top + pinBase, maxW, p, ellipsisPin)
        }
        drawBar(c, ui, true)
        val s = status
        if (s != null) drawFitted(c, s, w / 2f, hintBase, w - 2 * ui.homeSide, ui.status, 0f, centered = true)
        else homeHint?.let { c.drawText(it, w / 2f, hintBase, ui.hint) }
    }

    private fun drawBar(c: Canvas, ui: Ui, home: Boolean) {
        val half = ui.border.strokeWidth / 2f
        c.drawRoundRect(barRect.left + half, barRect.top + half, barRect.right - half, barRect.bottom - half, ui.barRadius - half, ui.barRadius - half, ui.border)
        val iconX = barRect.left + ui.px(2f) + ui.barPad
        val iconY = barRect.top + (ui.barHeight - ui.searchIconSize) / 2f
        c.save()
        c.translate(iconX, iconY)
        c.drawPath(ui.searchIcon, ui.searchIconPaint)
        c.restore()
        val avail = barRect.right - ui.px(2f) - ui.barPad - barTextX
        val len = editable.length
        if (len == 0) {
            drawFitted(c, placeholder, barTextX, placeholderBase, avail, ui.placeholder, ui.placeholder.measureText(ELLIPSIS))
            if (!home) drawCaret(c, ui, barTextX - ui.px(5f))
            return
        }
        val text: CharSequence = if (maskFrom in 0 until len) maskedQuery() else editable
        if (!home && barLines > 1) {
            drawWrapped(c, ui, text, avail)
            return
        }
        val tw = ui.query.measureText(text, 0, text.length)
        if (tw <= avail - ui.px(4f)) {
            c.drawText(text, 0, text.length, barTextX, barTextBase, ui.query)
            drawCaret(c, ui, barTextX + tw + ui.px(2f))
        } else {
            // Keep the end of the query (where typing happens) visible.
            c.save()
            c.clipRect(barTextX, barRect.top, barTextX + avail, barRect.bottom)
            val x = barTextX + avail - ui.px(4f) - tw
            c.drawText(text, 0, text.length, x, barTextBase, ui.query)
            c.restore()
            drawCaret(c, ui, barTextX + avail - ui.px(2f))
        }
    }

    /** Line starts of [text] broken to [avail] px, at spaces when possible; returns the line count. */
    private fun breakLines(ui: Ui, text: CharSequence, avail: Float, starts: IntArray): Int {
        var start = 0
        var n = 0
        val len = text.length
        while (start < len && n < starts.size) {
            starts[n++] = start
            val fit = ui.query.breakText(text, start, len, true, avail, null)
            if (start + fit >= len) return n
            var cut = start + fit
            var sp = cut
            while (sp > start && text[sp - 1] != ' ') sp--
            if (sp > start) cut = sp
            start = maxOf(cut, start + 1)
        }
        return maxOf(n, 1)
    }

    private val lineStarts = IntArray(64)

    /** Argument mode: the query on several lines, the last lines visible, caret after the text. */
    private fun drawWrapped(c: Canvas, ui: Ui, text: CharSequence, avail: Float) {
        val total = breakLines(ui, text, avail - ui.px(4f), lineStarts)
        val first = maxOf(0, total - barLines)
        val lineH = ui.lineHeight(ui.query)
        var base = barTextBase
        var lastEnd = barTextX
        for (k in first until total) {
            val a = lineStarts[k]
            val b = if (k + 1 < total) lineStarts[k + 1] else text.length
            c.drawText(text, a, b, barTextX, base, ui.query)
            lastEnd = barTextX + ui.query.measureText(text, a, b)
            if (k + 1 < total) base += lineH
        }
        // Caret on the last line, at the same height relative to its baseline as on a single line.
        val ch = ui.px(24f)
        val top = base - (barTextBase - (barRect.top + (ui.barHeight - ch) / 2f))
        c.drawRect(lastEnd + ui.px(2f), top, lastEnd + ui.px(4f), top + ch, ui.caret)
    }

    /**
     * Argument mode: recompute how many lines the bar needs (max [MAX_BAR_LINES]); a change
     * relayouts (the list moves up), otherwise only the bar repaints.
     */
    fun updateBarLines() {
        val ui = ui ?: return
        val want = if (mode != Mode.LIST || !barWrap || editable.isEmpty()) 1 else {
            val avail = barRect.right - ui.px(2f) - ui.barPad - barTextX - ui.px(4f)
            if (avail <= 0f) 1 else minOf(MAX_BAR_LINES, breakLines(ui, editable, avail, lineStarts))
        }
        if (want != barLines) {
            barLines = want
            relayout()
        }
    }

    private fun maskedQuery(): String {
        val m = maskFrom.coerceIn(0, editable.length)
        val sb = StringBuilder(editable.length)
        sb.append(editable, 0, m)
        repeat(editable.length - m) { sb.append('•') }
        return sb.toString()
    }

    private fun drawCaret(c: Canvas, ui: Ui, x: Float, box: RectF = barRect) {
        val h = ui.px(24f)
        val top = box.top + (ui.barHeight - h) / 2f
        c.drawRect(x, top, x + ui.px(2f), top + h, ui.caret)
    }

    private fun drawList(c: Canvas, ui: Ui) {
        val w = width.toFloat()
        c.drawText(header, ui.searchSide + ui.rowPad, headerBase, ui.label)
        drawRows(c, ui)
        drawBar(c, ui, false)
        val label = actionsLabel
        if (label != null) {
            drawBox(c, ui, actionsRect, ui.border)
            c.drawText(label, actionsRect.centerX(), buttonBase, ui.button)
        }
        drawHint(c, ui, w, listHint)
    }

    private fun drawHint(c: Canvas, ui: Ui, w: Float, hint: String) {
        val s = status
        val maxW = w - 2 * ui.searchSide
        if (s != null && ui.status.measureText(s) > maxW) {
            // Long status (e.g. skipped mode settings): two centered lines, the second in the
            // bottom padding, instead of cutting the message.
            var cut = ui.status.breakText(s, true, maxW, null)
            val space = s.lastIndexOf(' ', cut)
            if (space > 0) cut = space
            c.drawText(s, 0, cut, w / 2f, hintBase, ui.status)
            drawFitted(c, s.substring(cut).trim(), w / 2f, hintBase + ui.lineHeight(ui.status), maxW, ui.status, 0f, centered = true)
        } else if (s != null) drawFitted(c, s, w / 2f, hintBase, maxW, ui.status, 0f, centered = true)
        else drawFitted(c, hint, w / 2f, hintBase, w - 2 * ui.searchSide, ui.hint, 0f, centered = true)
    }

    /** Number of rows that fit between [listTop] and [listBottom] when one of them is selected. */
    private fun rowCapacity(ui: Ui): Int {
        val space = listBottom - listTop
        if (space < ui.selRow) return if (space >= ui.listRow) 1 else 0
        return 1 + ((space - ui.selRow) / ui.listRow).toInt()
    }

    /** Keep [selected] inside the drawn window (volume keys can walk past the top row). */
    private fun clampScroll(ui: Ui) {
        val cap = maxOf(1, rowCapacity(ui))
        if (scroll > rowCount - 1) scroll = maxOf(0, rowCount - 1)
        if (selected >= 0 && !scrollPinned) {
            if (selected < scroll) scroll = selected
            if (selected >= scroll + cap) scroll = selected - cap + 1
        }
        if (scroll < 0) scroll = 0
    }

    /**
     * Row slots stacked upward from [listBottom] (row 0 nearest the bar, the selected row taller):
     * fills [tops]/[bottoms] (-1 = not drawn) and returns the number of rows that fit.
     */
    private fun layoutRows(ui: Ui, tops: FloatArray, bottoms: FloatArray): Int {
        clampScroll(ui)
        val n = minOf(rowCount, rowSlots)
        var y = listBottom
        var drawn = 0
        for (k in 0 until minOf(scroll, n)) { tops[k] = -1f; bottoms[k] = -1f }
        var i = scroll
        while (i < n) {
            val h = if (i == selected) ui.selRow else ui.listRow
            val top = y - h
            if (top < listTop) break
            tops[i] = top
            bottoms[i] = y
            y = top
            drawn++
            i++
        }
        while (i < n) { tops[i] = -1f; bottoms[i] = -1f; i++ }
        return drawn
    }

    /** Rows stacked upward from [listBottom]: row 0 nearest the bar, one inverted selected row. */
    private fun drawRows(c: Canvas, ui: Ui) {
        val w = width.toFloat()
        val left = ui.searchSide
        val right = w - ui.searchSide
        visibleRows = layoutRows(ui, rowTop, rowBottom)
        for (i in scroll until minOf(rowCount, rowSlots)) {
            val top = rowTop[i]
            if (top < 0f) break
            val y = rowBottom[i]
            val sel = i == selected
            val h = y - top
            val title = rowTitle[i] ?: ""
            if (sel) {
                c.drawRoundRect(left, top, right, y, ui.selRadius, ui.selRadius, ui.inkFill)
                var tagRight = right - ui.selPad
                if (selectedGlyph) {
                    val iconLeft = tagRight - ui.returnIconSize
                    c.save()
                    c.translate(iconLeft, top + (h - ui.returnIconSize) / 2f)
                    c.drawPath(ui.returnIcon, ui.returnIconPaint)
                    c.restore()
                    tagRight = iconLeft - ui.px(8f)
                }
                val verb = rowVerb[i] ?: if (selectedGlyph) OPEN else null
                var maxW = tagRight - (left + ui.selPad)
                if (verb != null) {
                    c.drawText(verb, tagRight, top + selTypeBase, ui.selectedType)
                    maxW -= ui.selectedType.measureText(verb) + ui.barGap
                }
                drawFitted(c, title, left + ui.selPad, top + selBase, maxW, ui.selected, ellipsisSel)
            } else {
                if (i > scroll && i - 1 != selected) {
                    c.drawRect(left, y - ui.divider, right, y, ui.dividerFill)
                }
                var maxW = right - ui.rowPad - (left + ui.rowPad)
                val value = rowValue[i]
                val type = rowType[i]
                if (value != null) {
                    c.drawText(value, right - ui.rowPad, top + rowValueBase, ui.rowValue)
                    maxW -= ui.rowValue.measureText(value) + ui.barGap
                } else if (type != null) {
                    c.drawText(type, right - ui.rowPad, top + rowTypeBase, ui.rowType)
                    maxW -= ui.rowType.measureText(type) + ui.barGap
                }
                drawFitted(c, title, left + ui.rowPad, top + rowBase, maxW, ui.row, ellipsisRow)
            }
        }
    }

    private fun drawBox(c: Canvas, ui: Ui, r: RectF, paint: Paint) {
        val half = paint.strokeWidth / 2f
        c.drawRoundRect(r.left + half, r.top + half, r.right - half, r.bottom - half, ui.barRadius - half, ui.barRadius - half, paint)
    }

    private fun drawScreenHeader(c: Canvas, ui: Ui, w: Float) {
        val x = ui.searchSide + ui.rowPad
        c.drawText(screenLabel, x, labelBase, ui.label)
        drawFitted(c, screenTitle, x, headingBase, w - x - ui.searchSide - ui.rowPad, ui.heading, 0f)
    }

    /** Back button + filter field or wide button (03-06). */
    private fun drawScreenBar(c: Canvas, ui: Ui) {
        drawBox(c, ui, backRect, ui.border)
        c.save()
        c.translate(backRect.centerX() - ui.backIconSize / 2f, backRect.centerY() - ui.backIconSize / 2f)
        c.drawPath(ui.backIcon, ui.backIconPaint)
        c.restore()
        drawBox(c, ui, fieldRect, ui.border)
        val button = barButton
        if (button != null) {
            c.drawText(button, fieldRect.centerX(), bigButtonBase, ui.bigButton)
        } else {
            drawField(c, ui)
        }
    }

    private fun drawField(c: Canvas, ui: Ui) {
        var x = fieldRect.left + ui.px(2f) + ui.barPad
        val right = fieldRect.right - ui.px(2f) - ui.barPad
        val p = fieldPrompt
        if (p != null) {
            c.drawText(p, x, fieldPromptBase, ui.prompt)
            x += ui.prompt.measureText(p) + ui.px(10f)
        }
        var start = minOf(fieldSkip, editable.length)
        while (start < editable.length && editable[start] == ' ') start++
        val len = editable.length - start
        val avail = right - x
        if (len <= 0) {
            drawFitted(c, placeholder, x, placeholderBase, avail, ui.placeholder, ui.placeholder.measureText(ELLIPSIS))
            if (showCaret) drawCaret(c, ui, x - ui.px(3f), fieldRect)
            return
        }
        val tw = ui.field.measureText(editable, start, editable.length)
        if (tw <= avail - ui.px(4f)) {
            c.drawText(editable, start, editable.length, x, fieldTextBase, ui.field)
            if (showCaret) drawCaret(c, ui, x + tw + ui.px(2f), fieldRect)
        } else {
            c.save()
            c.clipRect(x, fieldRect.top, x + avail, fieldRect.bottom)
            c.drawText(editable, start, editable.length, x + avail - ui.px(4f) - tw, fieldTextBase, ui.field)
            c.restore()
            if (showCaret) drawCaret(c, ui, x + avail - ui.px(2f), fieldRect)
        }
    }

    private fun drawScreen(c: Canvas, ui: Ui) {
        val w = width.toFloat()
        drawScreenHeader(c, ui, w)
        drawRows(c, ui)
        drawScreenBar(c, ui)
        drawHint(c, ui, w, screenHint)
    }

    private fun drawModes(c: Canvas, ui: Ui) {
        val w = width.toFloat()
        drawScreenHeader(c, ui, w)
        val left = ui.searchSide
        val right = w - ui.searchSide
        val tmp = cardRect
        for (i in 0 until cardCount) {
            val active = i == cardActive
            tmp.set(left, cardTop[i], right, cardBottom[i])
            if (active) {
                c.drawRoundRect(tmp, ui.barRadius, ui.barRadius, ui.inkFill)
            } else {
                drawBox(c, ui, tmp, if (i == selected) ui.borderThick else ui.border)
            }
            val inL = left + ui.px(2f + 16f)
            val inR = right - ui.px(2f + 16f)
            val titleBase = tmp.top + cardTitleOff + cardTitleBaseOff
            val tag = if (active) ACTIVE else SWITCH
            val tagP = if (active) ui.cardTagInv else ui.cardTag
            c.drawText(tag, inR, tmp.top + cardTitleOff + (if (active) cardTagInvBaseOff else cardTagBaseOff), tagP)
            drawFitted(c, cardTitles[i], inL, titleBase, inR - inL - tagP.measureText(tag) - ui.barGap, if (active) ui.cardTitleInv else ui.cardTitle, 0f)
            val keys = cardKeys[i]
            val vals = cardVals[i]
            for (k in keys.indices) {
                val base = tmp.top + cardLine0 + k * cardLineStep + cardKeyBaseOff
                val kp = if (active) ui.cardKeyInv else ui.cardKey
                val vp = if (active) ui.cardValInv else ui.cardVal
                c.drawText(keys[k], inL, base, kp)
                val kw = kp.measureText(keys[k]) + ui.barGap
                val v = vals.getOrElse(k) { "" }
                val maxV = inR - inL - kw
                if (vp.measureText(v) <= maxV) c.drawText(v, inR, base, vp)
                else {
                    // Right-aligned paint: ellipsis at the right edge, the cut text just left of it.
                    val e = vp.measureText(ELLIPSIS)
                    val n = vp.breakText(v, true, maxV - e, null)
                    c.drawText(ELLIPSIS, inR, base, vp)
                    c.drawText(v, 0, n, inR - e, base, vp)
                }
            }
        }
        // Switch on a schedule.
        c.drawText(scheduleLabel, scheduleRect.left + ui.rowPad, scheduleBase, ui.row)
        c.drawText(scheduleValue, scheduleRect.right - ui.rowPad, scheduleValueBase, ui.rowValue)
        drawScreenBar(c, ui)
        drawHint(c, ui, w, screenHint)
    }

    private val cardRect = RectF()

    private fun drawDash(c: Canvas, ui: Ui) {
        val w = width.toFloat()
        dashboard?.draw(c)
        drawScreenBar(c, ui)
        drawHint(c, ui, w, screenHint)
    }

    /** Draw [text] within [maxW], ellipsizing without allocation. */
    private fun drawFitted(c: Canvas, text: String, x: Float, base: Float, maxW: Float, p: Paint, ellW: Float, centered: Boolean = false) {
        val tw = p.measureText(text)
        if (tw <= maxW) {
            c.drawText(text, x, base, p)
            return
        }
        val e = if (ellW > 0f) ellW else p.measureText(ELLIPSIS)
        val n = p.breakText(text, true, maxW - e, null)
        if (centered) {
            // Centered paint: center the cut text + ellipsis as one block, without concatenating.
            val wc = p.measureText(text, 0, n)
            val left = x - (wc + e) / 2f
            c.drawText(text, 0, n, left + wc / 2f, base, p)
            c.drawText(ELLIPSIS, left + wc + e / 2f, base, p)
            return
        }
        c.drawText(text, 0, n, x, base, p)
        c.drawText(ELLIPSIS, x + p.measureText(text, 0, n), base, p)
    }

    // ---------------------------------------------------------------- touch

    private val touchSlop = ViewConfiguration.get(context).scaledTouchSlop
    /** The platform's distance for committing to a paging drag (2 touch slops, 16 dp). */
    private val pagingSlop = ViewConfiguration.get(context).scaledPagingTouchSlop
    private val longPressMs = ViewConfiguration.getLongPressTimeout().toLong()
    private val doubleTapMs = ViewConfiguration.getDoubleTapTimeout().toLong()
    private var downX = 0f
    private var downY = 0f
    private var moved = false
    private var fired = false
    private var lastEmptyTapTime = 0L
    private var lastEmptyTapX = 0f
    private var lastEmptyTapY = 0f
    private var pressRow = -1
    private val longPress = Runnable {
        if (!moved && !fired) {
            fired = true
            when {
                pressRow >= 0 -> listener?.onRowLongPress(pressRow)
                pressRow <= -2 -> listener?.onPinLongPress(-2 - pressRow)
                else -> listener?.onGesture(Gesture.LONG_PRESS)
            }
        }
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downX = e.x; downY = e.y; moved = false; fired = false
                pressRow = -1
                Perf.markTouchDown(e.downTime)
                // Home gestures are recognised from single events, not once per display frame: the
                // moves of this touch are delivered as they arrive instead of batched to the next
                // vsync (up to 16 ms later). Nothing is drawn while the finger moves.
                if (mode == Mode.HOME) requestUnbufferedDispatch(e)
                val pin = hitPin(e.x, e.y)
                if (mode == Mode.HOME && pin >= 0) {
                    // Hold a pin: its Actions (Unpin, App info, ...).
                    pressRow = -2 - pin
                    postDelayed(longPress, longPressMs)
                } else if (mode == Mode.HOME && !barRect.contains(e.x, e.y)) {
                    postDelayed(longPress, longPressMs)
                } else if (mode == Mode.LIST) {
                    // Hold a result: Actions for that row (03-actions "hold ... on any result").
                    pressRow = hitRow(e.x, e.y)
                    if (pressRow >= 0) postDelayed(longPress, longPressMs)
                }
            }
            MotionEvent.ACTION_MOVE -> {
                val dx = e.x - downX
                val dy = e.y - downY
                if (!moved && (abs(dx) > touchSlop || abs(dy) > touchSlop)) {
                    moved = true
                    removeCallbacks(longPress)
                }
                if (moved && !fired && (mode == Mode.LIST || mode == Mode.SCREEN) && downY >= listTop && downY < listBottom &&
                    abs(dy) > abs(dx) * 1.3f && abs(dy) > (ui?.listRow ?: Float.MAX_VALUE)
                ) {
                    // Vertical drag on the rows: one page per gesture (one e-ink update). Past the
                    // end of the list a downward drag still means "swipe down" (Home).
                    fired = true
                    if (!pageScroll(down = dy > 0)) listener?.onGesture(if (dy < 0) Gesture.SWIPE_UP else Gesture.SWIPE_DOWN)
                }
                if (moved && !fired) {
                    val w = width.toFloat()
                    val edge = EDGE_DP * resources.displayMetrics.density
                    if (abs(dx) > abs(dy) * 1.3f && abs(dx) > w * 0.2f && downX > edge && downX < w - edge) {
                        fired = true
                        listener?.onGesture(if (dx < 0) Gesture.SWIPE_LEFT else Gesture.SWIPE_RIGHT)
                    } else if (abs(dy) > abs(dx) * 1.3f && (abs(dy) > height * 0.12f || isFlick(abs(dy), e.eventTime - e.downTime))) {
                        fired = true
                        listener?.onGesture(if (dy < 0) Gesture.SWIPE_UP else Gesture.SWIPE_DOWN)
                    }
                }
            }
            MotionEvent.ACTION_UP -> {
                removeCallbacks(longPress)
                if (!moved && !fired) onTap(e.x, e.y, e.eventTime)
                pressRow = -1
            }
            MotionEvent.ACTION_CANCEL -> removeCallbacks(longPress)
        }
        return true
    }

    /**
     * A fast vertical flick on Home is a swipe as soon as it is unmistakable: more than the
     * platform's paging slop (16 dp) travelled at an average of [FLICK_DP_PER_S] or more since the
     * finger went down. A slow drag (a sloppy tap, a finger resting on the glass) still needs the
     * full 12 % of the height, so this rule only ever fires earlier than the distance rule, never
     * for a movement that rule would not also have accepted as it continued.
     */
    private fun isFlick(dist: Float, ms: Long): Boolean =
        mode == Mode.HOME && dist > pagingSlop &&
            dist * 1000f >= FLICK_DP_PER_S * resources.displayMetrics.density * maxOf(1L, ms)

    /**
     * Scroll the row window by a page. Rows stack upward from the bar, so dragging down reveals
     * the rows above (higher indices). Returns false when there is nothing more in that direction.
     */
    fun pageScroll(down: Boolean): Boolean {
        val ui = ui ?: return false
        val cap = maxOf(1, rowCapacity(ui))
        val maxScroll = maxOf(0, rowCount - cap)
        val page = maxOf(1, cap - 1)
        val next = if (down) minOf(maxScroll, scroll + page) else maxOf(0, scroll - page)
        if (next == scroll) return false
        scroll = next
        scrollPinned = true
        invalidate()
        return true
    }

    private fun hitPin(x: Float, y: Float): Int {
        if (mode != Mode.HOME) return -1
        for (i in 0 until pinCount) if (y >= pinTop[i] && y < pinTop[i] + (ui?.pinRow ?: 0f)) return i
        return -1
    }

    private fun onTap(x: Float, y: Float, time: Long) {
        val l = listener ?: return
        // Just launched an app: the panel still shows the old screen, so a second tap would hit
        // the next row or land in the opening app.
        if (SystemClock.uptimeMillis() < tapGuardUntil) { Perf.swallowedTaps++; return }
        if (mode == Mode.HOME) {
            val pin = hitPin(x, y)
            if (pin >= 0) { l.onPinTap(pin); return }
            if (barRect.contains(x, y)) { l.onBarTap(); return }
            if (doubleTapEnabled && time - lastEmptyTapTime < doubleTapMs &&
                abs(x - lastEmptyTapX) < touchSlop * 4 && abs(y - lastEmptyTapY) < touchSlop * 4
            ) {
                lastEmptyTapTime = 0L
                l.onGesture(Gesture.DOUBLE_TAP)
                return
            }
            lastEmptyTapTime = time; lastEmptyTapX = x; lastEmptyTapY = y
            clockRegionTap?.invoke(x, y)
            return
        }
        if (mode != Mode.LIST) {
            if (backRect.contains(x, y)) { l.onBackTap(); return }
            if (fieldRect.contains(x, y)) { if (barButton != null) l.onButtonTap() else l.onBarTap(); return }
            if (mode == Mode.MODES) {
                if (scheduleRect.contains(x, y)) { l.onScheduleTap(); return }
                for (i in 0 until cardCount) if (y >= cardTop[i] && y < cardBottom[i]) { l.onCardTap(i); return }
                return
            }
            if (mode == Mode.DASH) return
        } else {
            if (barRect.contains(x, y)) { l.onBarTap(); return }
            if (!actionsRect.isEmpty && actionsRect.contains(x, y)) { l.onActionsTap(); return }
        }
        val row = hitRow(x, y)
        if (row >= 0) l.onRowTap(row)
    }

    private fun hitRow(x: Float, y: Float): Int {
        val side = ui?.searchSide ?: 0f
        if (x < side || x > width - side) return -1
        for (i in 0 until minOf(rowCount, rowSlots)) {
            if (rowTop[i] >= 0f && y >= rowTop[i] && y < rowBottom[i]) return i
        }
        return -1
    }

    /** Index of the row/card drawn at the top of the visible window (for volume-key bounds). */
    val lastVisibleIndex: Int get() = when (mode) {
        Mode.MODES -> cardCount - 1
        else -> scroll + visibleRows - 1
    }

    /** Tap on Home outside pins/bar (clock/date/battery regions are resolved by the activity). */
    var clockRegionTap: ((Float, Float) -> Unit)? = null

    /**
     * Layout for benchmarks and tests (`dumpsys activity ... LauncherActivity` prints it):
     * "<kind> <index> <centerX> <centerY> <label>" in screen pixels.
     */
    fun describeLayout(out: MutableList<String>) {
        val loc = IntArray(2)
        getLocationOnScreen(loc)
        val ox = loc[0]
        val oy = loc[1]
        val ui = ui ?: return
        fun line(kind: String, i: Int, cx: Float, cy: Float, label: String?) {
            out += "$kind $i ${(ox + cx).toInt()} ${(oy + cy).toInt()} ${label ?: ""}"
        }
        when (mode) {
            Mode.HOME -> {
                for (i in 0 until pinCount) line("pin", i, width / 2f, pinTop[i] + ui.pinRow / 2f, pinLabels[i])
                line("bar", 0, barRect.centerX(), barRect.centerY(), placeholder)
            }
            Mode.LIST -> {
                for (i in 0 until minOf(rowCount, rowSlots)) {
                    if (rowTop[i] >= 0f) line("row", i, width / 2f, (rowTop[i] + rowBottom[i]) / 2f, rowTitle[i])
                }
                line("bar", 0, barRect.centerX(), barRect.centerY(), null)
            }
            else -> {
                for (i in 0 until minOf(rowCount, rowSlots)) {
                    if (rowTop[i] >= 0f) line("row", i, width / 2f, (rowTop[i] + rowBottom[i]) / 2f, rowTitle[i])
                }
                line("back", 0, backRect.centerX(), backRect.centerY(), null)
                line("field", 0, fieldRect.centerX(), fieldRect.centerY(), barButton)
            }
        }
    }

    // ---------------------------------------------------------------- accessibility
    //
    // The search field is exposed as an EditText-like node so dictation tools that work through
    // an accessibility service (Wispr Flow) and TalkBack can find, read and set the query.

    private val fieldEditable get() = mode != Mode.MODES && mode != Mode.DASH

    override fun getAccessibilityClassName(): CharSequence = android.widget.EditText::class.java.name

    override fun onInitializeAccessibilityNodeInfo(info: AccessibilityNodeInfo) {
        super.onInitializeAccessibilityNodeInfo(info)
        if (!fieldEditable) return
        info.isEditable = true
        info.isFocusable = true
        info.isFocused = isFocused
        info.isMultiLine = false
        info.inputType = InputType.TYPE_CLASS_TEXT
        info.isPassword = passwordInput
        info.text = if (passwordInput) maskedQuery() else editable.toString()
        info.hintText = placeholder
        info.isShowingHintText = editable.isEmpty()
        info.setTextSelection(Selection.getSelectionStart(editable).coerceAtLeast(0), Selection.getSelectionEnd(editable).coerceAtLeast(0))
        info.addAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_SET_TEXT)
        info.addAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_PASTE)
        info.addAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_SET_SELECTION)
        info.addAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_CLICK)
        // Bounds = the search field, not the whole screen: tools that tap a node's center to
        // focus it (or place a dictation bubble next to it) must land on the field, not a row.
        val r = if (!barRect.isEmpty) barRect else fieldRect
        if (!r.isEmpty) {
            val loc = IntArray(2)
            getLocationOnScreen(loc)
            @Suppress("DEPRECATION")
            info.setBoundsInParent(android.graphics.Rect(r.left.toInt(), r.top.toInt(), r.right.toInt(), r.bottom.toInt()))
            info.setBoundsInScreen(android.graphics.Rect(loc[0] + r.left.toInt(), loc[1] + r.top.toInt(), loc[0] + r.right.toInt(), loc[1] + r.bottom.toInt()))
        }
    }

    override fun onPopulateAccessibilityEvent(event: AccessibilityEvent) {
        super.onPopulateAccessibilityEvent(event)
        if (fieldEditable) event.text.add(if (passwordInput) maskedQuery() else editable.toString())
    }

    override fun performAccessibilityAction(action: Int, arguments: android.os.Bundle?): Boolean {
        if (fieldEditable) when (action) {
            AccessibilityNodeInfo.ACTION_SET_TEXT -> {
                setTextExternally(arguments?.getCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE) ?: "")
                return true
            }
            AccessibilityNodeInfo.ACTION_PASTE -> {
                val cm = context.getSystemService(android.content.ClipboardManager::class.java)
                val clip = cm?.primaryClip?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.coerceToText(context) ?: return false
                setTextExternally(editable.toString() + clip)
                return true
            }
            AccessibilityNodeInfo.ACTION_SET_SELECTION -> {
                val len = editable.length
                val a = arguments?.getInt(AccessibilityNodeInfo.ACTION_ARGUMENT_SELECTION_START_INT, len) ?: len
                val b = arguments?.getInt(AccessibilityNodeInfo.ACTION_ARGUMENT_SELECTION_END_INT, len) ?: len
                Selection.setSelection(editable, a.coerceIn(0, len), b.coerceIn(0, len))
                return true
            }
            AccessibilityNodeInfo.ACTION_CLICK -> {
                listener?.onBarTap()
                return true
            }
        }
        return super.performAccessibilityAction(action, arguments)
    }

    /** Replace the query from outside the IME (accessibility dictation): same path as typing. */
    fun setTextExternally(text: CharSequence) {
        if (mode == Mode.HOME) {
            if (text.isNotEmpty()) listener?.onTypedOnHome(text)
            return
        }
        Perf.markInput()
        editable.replace(0, editable.length, text)
        Selection.setSelection(editable, editable.length)
        context.getSystemService(android.view.inputmethod.InputMethodManager::class.java)?.restartInput(this)
        onEditableChanged()
    }

    // ---------------------------------------------------------------- text input

    override fun onCheckIsTextEditor(): Boolean = true

    override fun onCreateInputConnection(outAttrs: EditorInfo): InputConnection {
        outAttrs.inputType = if (passwordInput) {
            // Secret value only: password variation, so the keyboard neither learns nor suggests it.
            // Never VISIBLE_PASSWORD (on Gboard-class IMEs it also drops glide typing and voice
            // input, and can change the layout); the normal field keeps NO_SUGGESTIONS only.
            InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
        } else {
            InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
        }
        outAttrs.imeOptions = EditorInfo.IME_ACTION_GO or EditorInfo.IME_FLAG_NO_EXTRACT_UI or
            EditorInfo.IME_FLAG_NO_FULLSCREEN or EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING
        outAttrs.initialSelStart = Selection.getSelectionStart(editable).coerceAtLeast(editable.length)
        outAttrs.initialSelEnd = outAttrs.initialSelStart
        // The keyboard gets the text around the cursor with the editor description, so it does not
        // have to ask for it over the connection before it draws: its first frame comes one display
        // tick earlier (perf/report.md, K1). Never for a secret value.
        if (Exp.EDITOR_INITIAL_TEXT && !passwordInput) outAttrs.setInitialSurroundingText(editable)
        return QueryInputConnection(this)
    }

    internal fun onEditableChanged() {
        listener?.onQueryEdited()
        if (fieldEditable) sendAccessibilityEvent(AccessibilityEvent.TYPE_VIEW_TEXT_CHANGED)
    }

    internal fun onGo() {
        listener?.onEditorGo()
    }

    /** Hardware / injected key events that reach the view (IME absent or passing them on). */
    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean {
        if (keyCode == KeyEvent.KEYCODE_DEL) {
            if (mode != Mode.HOME && mode != Mode.MODES && mode != Mode.DASH && editable.isNotEmpty()) {
                Perf.markInput()
                editable.delete(editable.length - 1, editable.length)
                Selection.setSelection(editable, editable.length)
                onEditableChanged()
            }
            return true
        }
        val ch = event.unicodeChar
        if (ch != 0 && !event.isCtrlPressed && !event.isAltPressed && (ch and KeyCharacterMapCombining) == 0) {
            val s = String(Character.toChars(ch))
            Perf.markInput()
            if (mode == Mode.HOME) {
                listener?.onTypedOnHome(s)
            } else {
                editable.append(s)
                Selection.setSelection(editable, editable.length)
                onEditableChanged()
            }
            return true
        }
        return super.onKeyDown(keyCode, event)
    }

    companion object {
        const val MAX_ROWS = 48
        const val MAX_CARDS = 8
        const val ACTIVE = "ACTIVE"
        const val SWITCH = "SWITCH"
        const val ELLIPSIS = "…"
        const val PINNED = "PINNED"
        const val START = "START HERE"
        /** First-run lines on an empty Home; short enough for one line each at the design width. */
        val TIPS = arrayOf(
            "Type to find an app.",
            "Hold a result to pin it here.",
            "Type > for commands.",
            "> Edit config has every setting.",
        )
        const val OPEN = "OPEN"
        const val EDGE_DP = 24f
        /** Flick rule (see [isFlick]): minimum average speed since the finger went down. */
        const val FLICK_DP_PER_S = 600f
        const val MAX_BAR_LINES = 6
        private const val F_SEL = 1
        private const val F_DIVIDER = 2
        private const val F_GLYPH = 4
        /** Antialiased edges and strokes reach a pixel or two past a region's nominal bounds. */
        private const val DAMAGE_PAD = 2f
        private const val KeyCharacterMapCombining = android.view.KeyCharacterMap.COMBINING_ACCENT
    }
}
