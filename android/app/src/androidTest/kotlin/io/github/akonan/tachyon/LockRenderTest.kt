package io.github.akonan.tachyon

import android.graphics.Bitmap
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.github.akonan.tachyon.core.config.DashboardConfig
import io.github.akonan.tachyon.core.config.DashboardStat
import io.github.akonan.tachyon.core.dashboard.DashboardData
import io.github.akonan.tachyon.ui.DashboardLayout
import io.github.akonan.tachyon.ui.Fonts
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate
import java.util.Locale

/**
 * WI-2: the 07 lock layout and the black-and-white palette, drawn by the same DashboardLayout
 * as the in-app dashboard. Renders at the Palma panel size (824 x 1648) like the publisher.
 */
@RunWith(AndroidJUnit4::class)
class LockRenderTest {

    private val ctx = InstrumentationRegistry.getInstrumentation().targetContext
    private val cfg = DashboardConfig(
        countdownLabel = "days to the new year", countdownDate = "2027-01-01",
        stats = listOf(DashboardStat("Todos done", 7, 31), DashboardStat("Commits", 23, 96), DashboardStat("Pages read", 41, 212)),
        remember = "[Your mantra or most important to-do]", art = "rings", endpoint = null,
    )
    private val data = DashboardData.of(cfg, LocalDate.of(2026, 11, 12), Locale.ENGLISH)
    private val w = 824
    private val h = 1648
    private val unit = w / 412f

    @Before
    fun fonts() = Fonts.load(ctx.resources)

    private fun pixels(b: Bitmap) = IntArray(b.width * b.height).also { b.getPixels(it, 0, b.width, 0, 0, b.width, b.height) }
    private fun y(units: Float) = (units * unit).toInt()
    private fun inkIn(px: IntArray, x0: Int, y0: Int, x1: Int, y1: Int): Int {
        var n = 0
        for (yy in y0 until y1) for (xx in x0 until x1) if (px[yy * w + xx] == BLACK) n++
        return n
    }

    @Test
    fun monoLockImageIsPureBlackAndWhiteAtPanelSize() {
        val b = DashboardLayout.renderBitmap(w, h, data, "Refreshes every 15 min", DashboardLayout.Variant.LOCK, mono = true)
        assertEquals(w, b.width)
        assertEquals(h, b.height)
        val px = pixels(b)
        val other = px.count { it != BLACK && it != WHITE }
        assertEquals("pixels that are neither #000000 nor #FFFFFF", 0, other)
        // Panel rule: 2 units of ink across the full width at 358..360.
        assertEquals(w * (y(360f) - y(358f)), inkIn(px, 0, y(358f), w, y(360f)))
        // Each 72-unit stat row (from 372) has ink (label and number); the last one ends on a 2-unit rule.
        for (i in 0 until 3) {
            val top = 372f + 72f * i
            assertTrue("stat row $i label", inkIn(px, y(28f), y(top + 10f), w / 2, y(top + 62f)) > 200)
            assertTrue("stat row $i number", inkIn(px, w / 2, y(top + 6f), w - y(28f), y(top + 66f)) > 400)
        }
        val ruleTop = y(372f + 72f * 3 - 2f)
        assertEquals((w - 2 * y(28f)) * 4, inkIn(px, y(28f), ruleTop, w - y(28f), ruleTop + 4))
        // Footer line: ink in the last 24 + 20 units, none in the bottom padding.
        assertTrue("footer", inkIn(px, y(28f), h - y(48f), w / 2, h - y(24f)) > 100)
        assertEquals("bottom padding", 0, inkIn(px, 0, h - y(20f), w, h))
        // Header: date only ("THU 12 NOV") in the top-left; the big countdown under it.
        assertTrue("header", inkIn(px, y(28f), y(40f), y(160f), y(62f)) > 100)
        assertTrue("countdown", inkIn(px, y(28f), y(130f), y(220f), y(280f)) > 5_000)
        b.recycle()
    }

    @Test
    fun grayRenderKeepsGraysAndBottomInsetMovesTheFooter() {
        val gray = DashboardLayout.renderBitmap(w, h, data, "Refreshes every 15 min", DashboardLayout.Variant.LOCK, mono = false)
        val px = pixels(gray)
        assertTrue("anti-aliased / gray art present", px.count { it != BLACK && it != WHITE } > 1_000)
        gray.recycle()
        val inset = DashboardLayout.renderBitmap(w, h, data, "Refreshes every 15 min", DashboardLayout.Variant.LOCK, mono = true, bottomInset = 60)
        val ip = pixels(inset)
        assertEquals("nothing in the Boox bar inset", 0, inkIn(ip, 0, h - y(80f), w, h))
        assertTrue("footer above the inset", inkIn(ip, y(28f), h - y(108f), w / 2, h - y(84f)) > 100)
        inset.recycle()
    }

    @Test
    fun appVariantStillRendersWithFooterAndArtVariants() {
        for (art in listOf("none", "waves", "dots", "rings")) {
            val d = DashboardData.of(cfg.copy(art = art), LocalDate.of(2026, 11, 12), Locale.ENGLISH)
            for (variant in DashboardLayout.Variant.entries) {
                val b = DashboardLayout.renderBitmap(w, h, d, "Updated 10:15", variant, mono = true)
                val px = pixels(b)
                assertEquals("$art $variant mono", 0, px.count { it != BLACK && it != WHITE })
                assertTrue("$art $variant has content", px.count { it == BLACK } > 20_000)
                b.recycle()
            }
        }
        // Empty Remember and no countdown date: still renders, nothing under the stats but the footer.
        val bare = DashboardData.of(cfg.copy(remember = "", countdownDate = null, stats = emptyList()), LocalDate.of(2026, 11, 12), Locale.ENGLISH)
        val b = DashboardLayout.renderBitmap(w, h, bare, "", DashboardLayout.Variant.LOCK, mono = true)
        assertEquals(0, inkIn(pixels(b), 0, y(380f), w, h))
        b.recycle()
    }

    companion object {
        const val BLACK = 0xFF000000.toInt()
        const val WHITE = 0xFFFFFFFF.toInt()
    }
}
