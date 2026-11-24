package io.github.akonan.tachyon.ui

import android.content.res.Resources
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Typeface
import android.os.Trace
import android.text.TextPaint
import io.github.akonan.tachyon.Perf
import io.github.akonan.tachyon.R

/** Bundled faces, loaded once per process (thread-safe; first load happens on the io thread). */
object Fonts {
    @Volatile var atkRegular: Typeface = Typeface.DEFAULT; private set
    @Volatile var atkBold: Typeface = Typeface.DEFAULT_BOLD; private set
    @Volatile var monoRegular: Typeface = Typeface.MONOSPACE; private set
    @Volatile var monoMedium: Typeface = Typeface.MONOSPACE; private set
    @Volatile private var loaded = false

    fun load(res: Resources) {
        if (loaded) return
        synchronized(this) {
            if (loaded) return
            Trace.beginSection(Perf.FONTS)
            try {
                atkRegular = res.getFont(R.font.atkinson_hyperlegible_regular)
                atkBold = res.getFont(R.font.atkinson_hyperlegible_bold)
                monoRegular = res.getFont(R.font.ibm_plex_mono_regular)
                monoMedium = res.getFont(R.font.ibm_plex_mono_medium)
            } catch (_: Exception) {
                // Fall back to system faces; never block startup on fonts.
            } finally {
                Trace.endSection()
            }
            loaded = true
        }
    }
}

/**
 * Metrics and paints derived from the design handoff (the HTML screens in `design/screens/`, 412 x 824
 * mockup units). Everything is computed in pixels from the screen width: one unit is
 * `width / 412` px, i.e. exactly 2 px on the Palma's 824 px panel (= 1.0667 dp at density 300).
 * No dp or font scale is involved, so the layout matches the mockup on the device by design.
 *
 * Colors are snapped to the nearest of the Onyx panel's 16 gray levels (multiples of 0x11) to
 * avoid dithering: #454545 -> #444444 (Secondary), #C4C4C4 -> #CCCCCC (Divider: 196 is 8 from
 * 204 and 9 from 187), #BDBDBD -> #BBBBBB (Art). Check on the panel as the handoff README asks.
 *
 * Metric helpers reuse one [Paint.FontMetrics] (no allocation); a Ui is used from one thread.
 *
 * [dark] swaps ink and paper (`home.theme`); the grays move to the matching panel levels.
 *
 * [mono] (lock-screen image only): Secondary, Divider and Art become Ink, so a thresholded render
 * keeps gray text and lines instead of dropping them.
 */
class Ui(widthPx: Int, mono: Boolean = false, val dark: Boolean = false) {
    val u: Float = widthPx / 412f
    fun px(units: Float): Float = units * u

    /** Text and line colour, and the background it sits on. Swapped by the dark theme. */
    val ink = if (dark) PAPER else INK
    val paper = if (dark) INK else PAPER
    private val secondary = if (mono) ink else if (dark) SECONDARY_DARK else SECONDARY
    private val dividerColor = if (mono) ink else if (dark) DIVIDER_DARK else DIVIDER
    private val artColor = if (mono) ink else if (dark) DIVIDER_DARK else ART
    private val artStroke = if (mono) 1f else 1.5f

    // Paints. One per style, created once; draw calls never allocate.
    val date = text(Fonts.monoMedium, 13f, ink, tracking = 0.08f)
    val clock = text(Fonts.atkBold, 108f, ink, tracking = -0.03f)
    val battery = text(Fonts.monoRegular, 13f, secondary)
    val label = text(Fonts.monoMedium, 12f, secondary, tracking = 0.08f)
    val pinRegular = text(Fonts.atkRegular, 27f, ink)
    val pinBold = text(Fonts.atkBold, 27f, ink)
    val pinSelected = text(Fonts.atkBold, 27f, paper)
    /** Pins whose app is not installed (label matched nothing): secondary gray. */
    val pinBoldDim = text(Fonts.atkBold, 27f, secondary)
    val pinRegularDim = text(Fonts.atkRegular, 27f, secondary)
    val placeholder = text(Fonts.atkRegular, 18f, secondary)
    val query = text(Fonts.atkBold, 20f, ink)
    val hint = text(Fonts.monoRegular, 12f, secondary).apply { textAlign = Paint.Align.CENTER }
    val status = text(Fonts.monoMedium, 12f, ink).apply { textAlign = Paint.Align.CENTER }
    val row = text(Fonts.atkRegular, 20f, ink)
    val rowType = text(Fonts.monoRegular, 12f, secondary, tracking = 0.06f).apply { textAlign = Paint.Align.RIGHT }
    val selected = text(Fonts.atkBold, 22f, paper)
    val selectedType = text(Fonts.monoMedium, 12f, paper, tracking = 0.06f).apply { textAlign = Paint.Align.RIGHT }
    val button = text(Fonts.atkBold, 16f, ink).apply { textAlign = Paint.Align.CENTER }
    val heading = text(Fonts.atkBold, 44f, ink, tracking = -0.02f)

    // Screens 03-06 (actions, commands, modes, dashboard).
    val rowValue = text(Fonts.monoRegular, 13f, secondary).apply { textAlign = Paint.Align.RIGHT }
    val field = text(Fonts.atkRegular, 18f, ink)
    val prompt = text(Fonts.monoMedium, 20f, ink)
    val bigButton = text(Fonts.atkBold, 18f, ink).apply { textAlign = Paint.Align.CENTER }
    val cardTitle = text(Fonts.atkBold, 26f, ink)
    val cardTitleInv = text(Fonts.atkBold, 26f, paper)
    val cardTag = text(Fonts.monoMedium, 12f, ink, tracking = 0.06f).apply { textAlign = Paint.Align.RIGHT }
    val cardTagInv = text(Fonts.monoMedium, 12f, paper, tracking = 0.06f).apply { textAlign = Paint.Align.RIGHT }
    val cardKey = text(Fonts.monoRegular, 13f, secondary)
    val cardKeyInv = text(Fonts.monoRegular, 13f, paper)
    val cardVal = text(Fonts.monoRegular, 13f, ink).apply { textAlign = Paint.Align.RIGHT }
    val cardValInv = text(Fonts.monoRegular, 13f, paper).apply { textAlign = Paint.Align.RIGHT }
    val paperFill = Paint().apply { color = paper; style = Paint.Style.FILL }
    val borderThick = Paint().apply { color = ink; style = Paint.Style.STROKE; strokeWidth = px(4f); isAntiAlias = true }

    // Dashboard (06-dashboard); lazily created so Home/Search startup does not pay for them.
    val dash: DashPaints by lazy(LazyThreadSafetyMode.NONE) { DashPaints() }

    inner class DashPaints {
        val label = text(Fonts.monoMedium, 12f, ink, tracking = 0.08f)
        val countdown = text(Fonts.atkBold, 136f, ink, tracking = -0.04f)
        val sub = text(Fonts.atkBold, 22f, ink)
        val statLabel = text(Fonts.atkRegular, 20f, ink)
        val statSub = text(Fonts.monoRegular, 12f, secondary)
        val statNum = text(Fonts.atkBold, 36f, ink, tracking = -0.02f).apply { textAlign = Paint.Align.RIGHT }
        val remember = text(Fonts.atkBold, 22f, ink)
        val artLine = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = artColor; style = Paint.Style.STROKE; strokeWidth = px(artStroke) }
        val artFill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = artColor; style = Paint.Style.FILL }
        val inkDisc = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = ink; style = Paint.Style.FILL }
        val rule = Paint().apply { color = ink; style = Paint.Style.FILL }
    }

    // Lock screen (07-lock-screen); created only for the off-screen lock render.
    val lock: LockPaints by lazy(LazyThreadSafetyMode.NONE) { LockPaints() }

    inner class LockPaints {
        val date = text(Fonts.monoMedium, 13f, ink, tracking = 0.08f)
        val countdown = text(Fonts.atkBold, 176f, ink, tracking = -0.04f)
        val sub = text(Fonts.atkBold, 24f, ink)
        val statLabel = text(Fonts.atkRegular, 22f, ink)
        val statNum = text(Fonts.atkBold, 44f, ink, tracking = -0.02f).apply { textAlign = Paint.Align.RIGHT }
        val rememberLabel = text(Fonts.monoMedium, 12f, secondary, tracking = 0.08f)
        val remember = text(Fonts.atkBold, 28f, ink)
        val footer = text(Fonts.monoRegular, 12f, secondary)
    }

    val inkFill = Paint().apply { color = ink; style = Paint.Style.FILL; isAntiAlias = true }
    val dividerFill = Paint().apply { color = dividerColor; style = Paint.Style.FILL }
    val border = Paint().apply { color = ink; style = Paint.Style.STROKE; strokeWidth = px(2f); isAntiAlias = true }
    val caret = Paint().apply { color = ink; style = Paint.Style.FILL }

    // Glyphs (the only three in the app): search, return, back. Paths in pixel space at origin.
    val searchIconSize = px(22f)
    val searchIcon = Path().apply {
        val s = searchIconSize / 24f
        addCircle(11f * s, 11f * s, 7f * s, Path.Direction.CW)
        moveTo(16.5f * s, 16.5f * s); lineTo(21f * s, 21f * s)
    }
    val searchIconPaint = iconPaint(ink, 2.2f * searchIconSize / 24f)
    val returnIconSize = px(18f)
    val returnIcon = Path().apply {
        val s = returnIconSize / 24f
        moveTo(20f * s, 5f * s); lineTo(20f * s, 13f * s); lineTo(5f * s, 13f * s)
        moveTo(9f * s, 9f * s); lineTo(5f * s, 13f * s); lineTo(9f * s, 17f * s)
    }
    val returnIconPaint = iconPaint(paper, 2.2f * returnIconSize / 24f)
    val backIconSize = px(22f)
    val backIcon = Path().apply {
        val s = backIconSize / 24f
        moveTo(14f * s, 6f * s); lineTo(8f * s, 12f * s); lineTo(14f * s, 18f * s)
    }
    val backIconPaint = iconPaint(ink, 2.2f * backIconSize / 24f)

    // Sizes (px).
    val screenTop = px(36f)
    val homeSide = px(28f)
    val searchSide = px(20f)
    val rowPad = px(8f)
    val selPad = px(16f)
    val pinRow = px(58f)
    val listRow = px(56f)
    val selRow = px(60f)
    val selRadius = px(12f)
    val barHeight = px(60f)
    val barRadius = px(14f)
    val barPad = px(16f)
    val barGap = px(12f)
    val divider = maxOf(1f, px(1f))
    val labelGap = px(12f)

    private val fm = Paint.FontMetrics()

    fun lineHeight(p: Paint): Float {
        p.getFontMetrics(fm)
        return fm.descent - fm.ascent + fm.leading
    }

    /** Baseline that vertically centers the glyph box of [p] in a box at [top] of [height]. */
    fun baselineCentered(p: Paint, top: Float, height: Float): Float {
        p.getFontMetrics(fm)
        return top + height / 2f - (fm.ascent + fm.descent) / 2f
    }

    /** Baseline for a CSS "line-height: normal" line starting at [top]. */
    fun baselineNormal(p: Paint, top: Float): Float {
        p.getFontMetrics(fm)
        return top + fm.leading / 2f - fm.ascent
    }

    private fun text(face: Typeface, sizeUnits: Float, color: Int, tracking: Float = 0f) =
        TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = face
            textSize = px(sizeUnits)
            this.color = color
            letterSpacing = tracking
        }

    private fun iconPaint(color: Int, stroke: Float) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        this.color = color
        style = Paint.Style.STROKE
        strokeWidth = stroke
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }

    companion object {
        const val PAPER = 0xFFFFFFFF.toInt()
        const val INK = 0xFF000000.toInt()
        const val SECONDARY = 0xFF444444.toInt()
        const val DIVIDER = 0xFFCCCCCC.toInt()
        /** Dark theme: secondary text and dividers at the same distance from the background. */
        const val SECONDARY_DARK = 0xFFBBBBBB.toInt()
        const val DIVIDER_DARK = 0xFF444444.toInt()
        /** Art line #BDBDBD snapped to the nearest panel gray level. */
        const val ART = 0xFFBBBBBB.toInt()
    }
}
