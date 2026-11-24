package io.github.akonan.tachyon.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.graphics.Path
import io.github.akonan.tachyon.core.config.DashboardConfig
import io.github.akonan.tachyon.core.dashboard.DashboardData
import java.time.LocalDate
import java.util.Locale

/**
 * The dashboard in two variants of one layout:
 * - [Variant.APP] (`06-dashboard.html`): top panel with optional art behind the countdown, three
 *   stat rows with a weekly line, the boxed Remember. Drawn into [LauncherView] (whose bottom bar
 *   and hint the view draws) or off-screen with a footer line.
 * - [Variant.LOCK] (`07-lock-screen.html`): the Boox sleep image. Same [layout]/[draw]; only
 *   metrics and flags differ: 360-unit panel, 176 countdown, date-only header, 72-unit stat rows
 *   with a 44 number and no weekly line, unboxed 28 Remember, rings centred at y=80, footer line.
 *
 * There is deliberately no second renderer, so the in-app screen and the lock image cannot drift
 * apart. All measurements are mockup units scaled by [Ui.px]; layout is computed once per
 * data/size change and drawing allocates nothing.
 */
class DashboardLayout(private val ui: Ui, private val variant: Variant = Variant.APP) {

    enum class Variant { APP, LOCK }

    enum class Art { NONE, RINGS, WAVES, DOTS;
        companion object {
            fun of(id: String?) = when (id?.lowercase()) { "rings" -> RINGS; "waves" -> WAVES; "dots" -> DOTS; else -> NONE }
        }
    }

    private val lock = variant == Variant.LOCK
    private var data: DashboardData? = null
    private var width = 0f
    private var height = 0f
    private var top = 0f
    private var footer = ""
    private var bottomInsetUnits = 0f
    private val p get() = ui.dash

    // Per-variant paints (the LOCK set is created only for the lock render).
    private val headerPaint: Paint get() = if (lock) ui.lock.date else p.label
    private val countPaint: Paint get() = if (lock) ui.lock.countdown else p.countdown
    private val subPaint: Paint get() = if (lock) ui.lock.sub else p.sub
    private val statLabelPaint: Paint get() = if (lock) ui.lock.statLabel else p.statLabel
    private val statNumPaint: Paint get() = if (lock) ui.lock.statNum else p.statNum
    private val rememberPaint: Paint get() = if (lock) ui.lock.remember else p.remember
    private val rememberLabelPaint: Paint get() = if (lock) ui.lock.rememberLabel else ui.label

    // Layout results (px).
    private var panelH = 0f
    private var panelBottom = 0f
    private var labelBase = 0f
    private var countBase = 0f
    private var subBase = 0f
    private var dateBase = 0f
    private var side = 0f
    private var statsTop = 0f
    private var statRowH = 0f
    private var statLabelOff = 0f
    private var statSubOff = 0f
    private var statNumOff = 0f
    private var boxTop = 0f
    private var boxBottom = 0f
    private var boxLabelBase = 0f
    private var rememberLeft = 0f
    private var rememberLines: List<String> = emptyList()
    private var rememberBase0 = 0f
    private var rememberLineH = 0f
    private var footerBase = 0f
    private var artPath: Path? = null
    private var artIsFill = false
    private var disc = false
    private var ringsCy = 0f

    /** Bottom of the Remember box (px); the view checks it against its bottom bar. */
    var contentBottom = 0f; private set

    /** In-app variant: lay out [data] at [top] in a view [width] px wide. */
    fun set(data: DashboardData, width: Float, top: Float) {
        this.data = data
        this.width = width
        this.top = top
        layout(data)
    }

    /** Lock variant: the full image ([width] x [height] px) with [footer] at the bottom, [bottomInset] units kept clear. */
    fun setLock(data: DashboardData, width: Float, height: Float, footer: String, bottomInset: Int) {
        this.data = data
        this.width = width
        this.height = height
        this.top = 0f
        this.footer = footer
        this.bottomInsetUnits = bottomInset.toFloat()
        layout(data)
    }

    private fun layout(d: DashboardData) {
        val u = ui
        panelH = if (lock) PANEL_LOCK else PANEL
        ringsCy = if (lock) RINGS_CY_LOCK else RINGS_CY
        panelBottom = top + u.px(panelH)
        // Panel: header chip at the top, then countdown / label / date stacked on the panel's bottom padding.
        labelBase = u.baselineNormal(headerPaint, top + u.px(if (lock) 40f else 36f) + u.px(2f))
        val chipLabelH = u.lineHeight(headerPaint) + u.px(4f)
        val inner = if (lock) panelBottom - u.px(24f) else panelBottom - u.px(22f)
        val dateTop = if (d.countdownDateLabel != null) inner - chipLabelH else inner
        dateBase = u.baselineNormal(headerPaint, dateTop + u.px(2f))
        val subH = u.lineHeight(subPaint) + u.px(4f)
        val subTop = dateTop - (if (d.countdownDateLabel != null) u.px(4f) else 0f) - subH
        subBase = u.baselineNormal(subPaint, subTop + u.px(2f))
        val countH = if (lock) u.px(176f * 0.88f) else u.px(136f * 0.9f)
        countBase = u.baselineCentered(countPaint, subTop - u.px(if (lock) 10f else 8f) - countH, countH)

        side = if (lock) u.homeSide else u.searchSide
        statsTop = panelBottom + u.px(if (lock) 12f else 10f)
        statRowH = u.px(if (lock) 72f else 66f)
        if (lock) {
            statLabelOff = u.baselineCentered(statLabelPaint, 0f, statRowH)
        } else {
            val l1 = u.lineHeight(p.statLabel)
            val l2 = u.lineHeight(p.statSub)
            val blockTop = (statRowH - (l1 + u.px(2f) + l2)) / 2f
            statLabelOff = u.baselineNormal(p.statLabel, blockTop)
            statSubOff = u.baselineNormal(p.statSub, blockTop + l1 + u.px(2f))
        }
        statNumOff = u.baselineCentered(statNumPaint, 0f, statRowH)
        val statsBottom = statsTop + statRowH * d.stats.size

        if (lock) {
            // Unboxed Remember centred in the space between the stats and the footer (two equal
            // flex gaps in the mockup); the footer sits on the bottom padding plus the Boox inset.
            val footerPaint = u.lock.footer
            val footerH = u.lineHeight(footerPaint)
            val bottom = height - u.px(24f + bottomInsetUnits)
            footerBase = u.baselineNormal(footerPaint, bottom - footerH)
            rememberLeft = side
            rememberLineH = u.px(28f * 1.15f)
            rememberLines = wrap(d.remember, rememberPaint, width - 2 * side)
            val labelH = u.lineHeight(rememberLabelPaint)
            val blockH = if (rememberLines.isEmpty()) 0f else labelH + u.px(8f) + rememberLineH * rememberLines.size
            val free = (bottom - footerH - statsBottom - blockH).coerceAtLeast(0f)
            boxTop = statsBottom + free / 2f
            boxLabelBase = u.baselineNormal(rememberLabelPaint, boxTop)
            rememberBase0 = u.baselineCentered(rememberPaint, boxTop + labelH + u.px(8f), rememberLineH)
            boxBottom = boxTop + blockH
            contentBottom = bottom
        } else {
            boxTop = statsBottom + u.px(10f)
            rememberLeft = side + u.px(2f + 16f)
            val textW = width - side - u.px(2f + 16f) - rememberLeft
            boxLabelBase = u.baselineNormal(u.label, boxTop + u.px(2f + 14f))
            rememberLineH = u.px(22f * 1.2f)
            rememberLines = wrap(d.remember, p.remember, textW)
            val linesTop = boxTop + u.px(2f + 14f) + u.lineHeight(u.label) + u.px(6f)
            rememberBase0 = u.baselineCentered(p.remember, linesTop, rememberLineH)
            boxBottom = linesTop + rememberLineH * rememberLines.size + u.px(14f + 2f)
            contentBottom = if (d.remember.isBlank()) boxTop else boxBottom
        }

        buildArt(Art.of(d.art))
    }

    private fun buildArt(art: Art) {
        val u = ui
        disc = false
        artIsFill = false
        artPath = when (art) {
            Art.NONE -> null
            Art.WAVES -> Path().apply {
                // design/art/waves.svg: M-10 y C60 y-a 130 y+a 200 y S340 y+a 422 y, y = 30 + 28k, a = 8 + 3k
                for (k in 0 until 12) {
                    val y = 30f + 28f * k
                    val a = 8f + 3f * k
                    moveTo(u.px(-10f), top + u.px(y))
                    cubicTo(u.px(60f), top + u.px(y - a), u.px(130f), top + u.px(y + a), u.px(200f), top + u.px(y))
                    cubicTo(u.px(270f), top + u.px(y - a), u.px(340f), top + u.px(y + a), u.px(422f), top + u.px(y))
                }
            }
            Art.RINGS -> Path().apply {
                // design/art/rings.svg: circles r = 30 + 26k around (330, 80) in the 360-high lock
                // panel, plus a solid r=14 disc; the in-app render (06-dashboard-art-rings.png)
                // has the centre at y=70.
                for (k in 0 until 16) addCircle(u.px(330f), top + u.px(ringsCy), u.px(30f + 26f * k), Path.Direction.CW)
                disc = true
            }
            Art.DOTS -> Path().apply {
                // design/art/dots.svg: r = 1.3 dots on a 14-unit grid.
                artIsFill = true
                var y = 7f
                while (y < panelH) {
                    var x = 7f
                    while (x < 412f) { addCircle(u.px(x), top + u.px(y), u.px(1.3f), Path.Direction.CW); x += 14f }
                    y += 14f
                }
            }
        }
    }

    fun draw(c: Canvas) {
        val d = data ?: return
        val u = ui
        val w = width
        // Art: top panel only (clipped), never behind the stats.
        val art = artPath
        if (art != null) {
            c.save()
            c.clipRect(0f, top, w, panelBottom)
            c.drawPath(art, if (artIsFill) p.artFill else p.artLine)
            if (disc) c.drawCircle(u.px(330f), top + u.px(ringsCy), u.px(14f), p.inkDisc)
            c.restore()
        }
        val x = u.homeSide
        chip(c, if (lock) d.dateLabel else d.headerLabel, x, labelBase, headerPaint)
        c.drawText(d.countdown, x, countBase, countPaint)
        chip(c, d.countdownLabel, x, subBase, subPaint)
        d.countdownDateLabel?.let { chip(c, it, x, dateBase, headerPaint) }
        c.drawRect(0f, panelBottom - u.px(2f), w, panelBottom, p.rule)

        val left = side
        val right = w - side
        val last = d.stats.size - 1
        for (i in d.stats.indices) {
            val s = d.stats[i]
            val t = statsTop + statRowH * i
            if (lock) {
                c.drawText(s.label, left, t + statLabelOff, statLabelPaint)
                c.drawText(s.number, right, t + statNumOff, statNumPaint)
                // 1 unit divider between rows, a 2 unit ink rule under the last one.
                if (i < last) c.drawRect(left, t + statRowH - u.divider, right, t + statRowH, u.dividerFill)
                else c.drawRect(left, t + statRowH - u.px(2f), right, t + statRowH, p.rule)
            } else {
                c.drawText(s.label, left + u.rowPad, t + statLabelOff, statLabelPaint)
                c.drawText(s.sub, left + u.rowPad, t + statSubOff, p.statSub)
                c.drawText(s.number, right - u.rowPad, t + statNumOff, statNumPaint)
                if (i < last) c.drawRect(left, t + statRowH - u.divider, right, t + statRowH, u.dividerFill)
            }
        }
        if (d.remember.isNotBlank()) {
            if (!lock) {
                val half = u.border.strokeWidth / 2f
                c.drawRoundRect(left + half, boxTop + half, right - half, boxBottom - half, u.barRadius - half, u.barRadius - half, u.border)
            }
            c.drawText(REMEMBER, rememberLeft, boxLabelBase, rememberLabelPaint)
            for (i in rememberLines.indices) {
                c.drawText(rememberLines[i], rememberLeft, rememberBase0 + rememberLineH * i, rememberPaint)
            }
        }
        if (lock && footer.isNotEmpty()) c.drawText(footer, left, footerBase, u.lock.footer)
    }

    /** Text on a white chip (padding 2 6), so labels stay readable over the art. */
    private fun chip(c: Canvas, text: String, x: Float, base: Float, paint: Paint) {
        val fm = paint.fontMetrics
        val top = base + fm.ascent - fm.leading / 2f - ui.px(2f)
        val bottom = base + fm.descent + fm.leading / 2f + ui.px(2f)
        c.drawRect(x - ui.px(6f), top, x + paint.measureText(text) + ui.px(6f), bottom, ui.paperFill)
        c.drawText(text, x, base, paint)
    }

    private fun wrap(text: String, paint: Paint, maxW: Float): List<String> {
        if (text.isBlank()) return emptyList()
        val out = ArrayList<String>()
        var line = StringBuilder()
        for (word in text.trim().split(Regex("\\s+"))) {
            val candidate = if (line.isEmpty()) word else "$line $word"
            if (paint.measureText(candidate) <= maxW || line.isEmpty()) {
                line = StringBuilder(candidate)
            } else {
                out.add(line.toString())
                line = StringBuilder(word)
            }
            if (out.size == MAX_REMEMBER_LINES) break
        }
        if (out.size < MAX_REMEMBER_LINES && line.isNotEmpty()) out.add(line.toString())
        return out.map { if (paint.measureText(it) <= maxW) it else it.substring(0, paint.breakText(it, true, maxW - paint.measureText("…"), null)) + "…" }
    }

    companion object {
        /** In-app top panel height (units). */
        const val PANEL = 300f
        /** Lock-screen top panel height (units, 07-lock-screen). */
        const val PANEL_LOCK = 360f
        private const val RINGS_CY = 70f
        private const val RINGS_CY_LOCK = 80f
        private const val MAX_REMEMBER_LINES = 4
        private const val REMEMBER = "REMEMBER"

        /** Build display data from config; [today] injectable for tests. */
        fun data(cfg: DashboardConfig, today: LocalDate = LocalDate.now(), locale: Locale = Locale.getDefault()): DashboardData =
            DashboardData.of(cfg, today, locale)

        /**
         * Render off-screen at [width] x [height] px (native resolution). Safe on any thread: it
         * creates its own [Ui]. [Variant.APP] draws the in-app layout with [footer] centred at the
         * bottom instead of the buttons; [Variant.LOCK] the 07 layout with its own footer line.
         * [mono]: every pixel ends up exactly #000000 or #FFFFFF (anti-aliased drawing in a layer,
         * thresholded at 50 % luminance when the layer is composited).
         */
        fun renderBitmap(
            width: Int,
            height: Int,
            data: DashboardData,
            footer: String,
            variant: Variant = Variant.APP,
            mono: Boolean = false,
            bottomInset: Int = 0,
        ): Bitmap {
            val ui = Ui(width, mono)
            val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            val c = Canvas(bmp)
            c.drawColor(Ui.PAPER)
            if (mono) c.saveLayer(null, thresholdPaint())
            c.drawColor(Ui.PAPER)
            val l = DashboardLayout(ui, variant)
            if (variant == Variant.LOCK) {
                l.setLock(data, width.toFloat(), height.toFloat(), footer, bottomInset)
                l.draw(c)
            } else {
                l.set(data, width.toFloat(), 0f)
                l.draw(c)
                val hintBase = height - ui.px(24f + bottomInset) - ui.hint.fontMetrics.descent
                c.drawText(footer, width / 2f, hintBase, ui.hint)
            }
            if (mono) c.restore()
            return bmp
        }

        /**
         * Threshold filter: each channel becomes K * (R + G + B - 382.5) on the 0..255 scale, clamped.
         * R + G + B is an integer, so the result is at least K / 2 away from 0 and K = 1000 clamps
         * every pixel to pure black or white (the layer is opaque, alpha stays 255).
         */
        private fun thresholdPaint(): Paint {
            val k = 1000f
            val t = -1.5f * k * 255f
            val m = ColorMatrix(
                floatArrayOf(
                    k, k, k, 0f, t,
                    k, k, k, 0f, t,
                    k, k, k, 0f, t,
                    0f, 0f, 0f, 1f, 0f,
                ),
            )
            return Paint().apply { colorFilter = ColorMatrixColorFilter(m) }
        }
    }
}
