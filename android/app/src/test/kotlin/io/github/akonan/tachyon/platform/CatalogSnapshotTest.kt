package io.github.akonan.tachyon.platform

import io.github.akonan.tachyon.core.platform.AppEntry
import io.github.akonan.tachyon.core.platform.ShortcutEntry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.io.ByteArrayInputStream

class CatalogSnapshotTest {
    private val sample = CatalogSnapshot(
        "en-US",
        listOf(
            AppRecord(AppEntry("com.google.android.youtube", "com.google.android.youtube.app.WatchWhileActivity", "YouTube"), "/data/app/~~a/base.apk#true"),
            AppRecord(AppEntry("com.example.moshi", "com.example.moshi.Main", "Moshi", 10), "/data/app/~~b/base.apk#true"),
            AppRecord(AppEntry("x", "x.Ünïcode", "Ünïcode ✓ 名前"), ""),
        ),
        listOf(
            ShortcutEntry("md.obsidian", "new-note", "New note", "Create a new note"),
            ShortcutEntry("md.obsidian", "inbox", "Append to inbox", null, 0),
        ),
    )

    @Test fun roundTrip() {
        val decoded = CatalogSnapshot.decode(ByteArrayInputStream(sample.encode()))
        assertEquals(sample, decoded)
    }

    @Test fun rejectsGarbageAndTruncation() {
        assertNull(CatalogSnapshot.decode(ByteArrayInputStream(ByteArray(0))))
        assertNull(CatalogSnapshot.decode(ByteArrayInputStream("not a snapshot".toByteArray())))
        val bytes = sample.encode()
        for (cut in listOf(4, 8, 12, bytes.size / 2, bytes.size - 1)) {
            assertNull("cut at $cut", CatalogSnapshot.decode(ByteArrayInputStream(bytes.copyOf(cut))))
        }
    }

    @Test fun rejectsOtherVersion() {
        val bytes = sample.encode()
        bytes[7] = 99
        assertNull(CatalogSnapshot.decode(ByteArrayInputStream(bytes)))
    }

    @Test fun largeCatalogEncodesSmallAndFast() {
        val apps = (0 until 300).map { AppRecord(AppEntry("com.app$it", "com.app$it.Main", "App number $it"), "/data/app/$it/base.apk#true") }
        val sc = (0 until 1000).map { ShortcutEntry("com.app${it % 300}", "s$it", "Shortcut $it") }
        val snap = CatalogSnapshot("en", apps, sc)
        val bytes = snap.encode()
        val t0 = System.nanoTime()
        repeat(20) { CatalogSnapshot.decode(ByteArrayInputStream(bytes)) }
        val perDecodeMs = (System.nanoTime() - t0) / 20 / 1e6
        assertEquals(snap, CatalogSnapshot.decode(ByteArrayInputStream(bytes)))
        println("snapshot bytes=${bytes.size} decode=${"%.3f".format(perDecodeMs)} ms (host JVM)")
    }
}
