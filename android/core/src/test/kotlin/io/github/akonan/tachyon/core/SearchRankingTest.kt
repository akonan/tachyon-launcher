package io.github.akonan.tachyon.core

import io.github.akonan.tachyon.core.action.Action
import io.github.akonan.tachyon.core.catalog.CatalogBuilder
import io.github.akonan.tachyon.core.config.ConfigLoader
import io.github.akonan.tachyon.core.platform.ShortcutEntry
import io.github.akonan.tachyon.core.search.ItemKind
import io.github.akonan.tachyon.core.search.SearchIndex
import io.github.akonan.tachyon.core.search.SearchItem
import io.github.akonan.tachyon.core.search.SearchResults
import io.github.akonan.tachyon.core.search.Searcher
import io.github.akonan.tachyon.core.search.Tier
import io.github.akonan.tachyon.core.testing.SyntheticCatalog
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource
import kotlin.random.Random

class SearchRankingTest {

    private val obsidianShortcuts = listOf(
        ShortcutEntry("md.obsidian", "new-note", "New note"),
        ShortcutEntry("md.obsidian", "append-inbox", "Append to inbox"),
    )
    private val realIndex = SearchIndex(CatalogBuilder.build(ConfigLoader.BUILTIN, SyntheticCatalog.REAL_APPS, obsidianShortcuts))

    private fun search(q: String, index: SearchIndex = realIndex, limit: Int = 20): List<String> =
        Searcher(index).search(q, ItemKind.ALL, limit, SearchResults(limit)).titles()

    private fun item(title: String, kind: ItemKind = ItemKind.APP, aliases: List<String> = emptyList(), keyword: String? = null) =
        SearchItem("t:$title:$kind", kind, title, Action.None, aliases = aliases, keyword = keyword)

    @Test
    fun designExampleOb() {
        // design/screens/02-search.html, query "ob", best match first.
        assertEquals(
            listOf("Obsidian", "Obsidian: New note", "Obsidian: Append to inbox", "Mobile data", "Audiobookshelf"),
            search("ob"),
        )
    }

    @ParameterizedTest
    @CsvSource(
        "yt, YouTube", "t3, T3 Code", "tc, T3 Code", "1p, 1Password", "pass, 1Password", "wf, Wispr Flow",
        "flow, Wispr Flow", "obs, Obsidian", "tail, Tailscale", "mos, Moshi", "kor, KOReader", "cafe, Café Crème",
        "crème, Café Crème", "CAFE CREME, Café Crème", "areena, Yle Areena", "ya, Yle Areena", "gh, GitHub",
        "wifi, Wi-Fi", "wi fi, Wi-Fi", "bt, Bluetooth", "tt, TickTick", "obsidian new, Obsidian: New note",
        "obnn, Obsidian: New note", "new note, Obsidian: New note", "note obsidian, Obsidian: New note",
        "dnd, Do not disturb", "youtub, YouTube", "ytube, YouTube",
    )
    fun bestMatch(query: String, expected: String) = assertEquals(expected, search(query).firstOrNull(), "query '$query' -> ${search(query)}")

    @Test
    fun tierOrderPrefixWordStartAcronymSubstringFuzzy() {
        val idx = SearchIndex(
            listOf(
                item("Xnote fuzzy n o t e"), // fuzzy only for "note"? contains "note" substring -> tune below
                item("Quick Notebook"),       // word-start "note"
                item("Notes"),                // prefix
                item("Keynote"),              // substring
                item("Nightly Old Tea Emporium"), // acronym n-o-t-e
                item("Nxoxtxe"),              // fuzzy subsequence
            ),
        )
        val s = Searcher(idx)
        fun tier(title: String) = Tier.of(s.scoreOf("note", idx.items.indexOfFirst { it.title == title }))
        assertEquals(Tier.PREFIX, tier("Notes"))
        assertEquals(Tier.WORD_START, tier("Quick Notebook"))
        assertEquals(Tier.ACRONYM, tier("Nightly Old Tea Emporium"))
        assertEquals(Tier.SUBSTRING, tier("Keynote"))
        assertEquals(Tier.FUZZY, tier("Nxoxtxe"))
        val order = search("note", idx)
        assertEquals(listOf("Notes", "Quick Notebook", "Nightly Old Tea Emporium"), order.take(3))
        assertTrue(order.indexOf("Keynote") < order.indexOf("Nxoxtxe"))
    }

    @Test
    fun exactBeatsPrefixAndAliasExactBeatsAll() {
        val idx = SearchIndex(listOf(item("Mail Pro"), item("Mail"), item("Gmail", aliases = listOf("mail"))))
        assertEquals(listOf("Gmail", "Mail", "Mail Pro"), search("mail", idx))
    }

    @Test
    fun keywordsNeverOutrankTheAppBeingTyped() {
        val idx = SearchIndex(listOf(item("YouTube"), item("YouTube search", ItemKind.ACTION, keyword = "yt"), item("Obsidian"), item("Obsidian new note", ItemKind.ACTION, keyword = "ob")))
        assertEquals("YouTube", search("yt", idx)[0])
        assertEquals("YouTube search", search("yt", idx)[1])
        assertEquals("Obsidian", search("ob", idx)[0])
    }

    @Test
    fun appsBeatOtherKindsOnEqualMatch() {
        val idx = SearchIndex(listOf(item("Camera", ItemKind.SETTING), item("Camera", ItemKind.COMMAND), item("Camera", ItemKind.APP)))
        val r = Searcher(idx).search("cam", ItemKind.ALL, 5, SearchResults(5))
        assertEquals(ItemKind.APP, r[0].kind)
    }

    @Test
    fun shorterTitleWinsWithinPrefixTier() {
        val idx = SearchIndex(listOf(item("Telegram X"), item("Telegram"), item("Tele")))
        assertEquals(listOf("Tele", "Telegram", "Telegram X"), search("tel", idx))
    }

    @Test
    fun stableAlphabeticalTieBreak() {
        val idx = SearchIndex(listOf(item("Bzz"), item("Bxx"), item("Byy")))
        assertEquals(listOf("Bxx", "Byy", "Bzz"), search("b", idx))
        // insertion order must not matter
        val idx2 = SearchIndex(listOf(item("Byy"), item("Bzz"), item("Bxx")))
        assertEquals(listOf("Bxx", "Byy", "Bzz"), search("b", idx2))
    }

    @Test
    fun boostReordersWithinTierButNotAcrossTiers() {
        val idx = SearchIndex(listOf(item("Spotify"), item("Speedtest"), item("Wasp")))
        val boostSpeed = { id: String -> if (id.contains("Speedtest")) 400_000 else if (id.contains("Wasp")) 500_000 else 0 }
        idx.applyBoosts(boostSpeed)
        assertEquals(listOf("Speedtest", "Spotify", "Wasp"), search("sp", idx))
    }

    @Test
    fun junkFuzzyGatedForShortQueries() {
        // 2-char fuzzy must start at a word start: "do not disturb" should not match "ob".
        assertFalse(search("ob").contains("Do not disturb"))
    }

    @Test
    fun kindMaskFilters() {
        val r = Searcher(realIndex).search("", ItemKind.COMMAND.bit, 50, SearchResults(50))
        assertTrue(r.count > 5)
        assertTrue(r.toList().all { it.kind == ItemKind.COMMAND })
        val r2 = Searcher(realIndex).search("re", ItemKind.COMMAND.bit, 50, SearchResults(50))
        assertTrue(r2.titles().contains("Full refresh"), r2.titles().toString())
    }

    @Test
    fun noMatchGivesEmpty() {
        assertEquals(emptyList<String>(), search("zzqx"))
    }

    @Test
    fun topKMatchesFullSortOnLargeCatalog() {
        val apps = SyntheticCatalog.apps(300)
        val idx = SearchIndex(CatalogBuilder.build(ConfigLoader.BUILTIN, apps, SyntheticCatalog.shortcuts(apps, 1000)))
        val s = Searcher(idx)
        for (q in listOf("n", "no", "not", "note", "mu", "sc", "new", "ta", "e", "cl")) {
            val top = s.search(q, ItemKind.ALL, 10, SearchResults(10))
            val all = s.search(q, ItemKind.ALL, idx.size, SearchResults(idx.size))
            assertEquals(all.titles().take(10), top.titles(), "q=$q")
            assertEquals(all.totalMatches, top.totalMatches)
            for (k in 1 until all.count) assertTrue(all.scores[k - 1] >= all.scores[k])
        }
    }

    @Test
    fun incrementalNarrowingEqualsFullScan() {
        val apps = SyntheticCatalog.apps(300)
        val idx = SearchIndex(CatalogBuilder.build(ConfigLoader.BUILTIN, apps, SyntheticCatalog.shortcuts(apps, 1000)))
        val incremental = Searcher(idx)
        val r = Random(1)
        val words = idx.items.map { it.title.lowercase() }
        repeat(200) {
            val target = words[r.nextInt(words.size)]
            var q = ""
            for (c in target.take(1 + r.nextInt(minOf(10, target.length)))) {
                q += c
                val a = incremental.search(q, ItemKind.ALL, 8, SearchResults(8))
                val b = Searcher(idx).search(q, ItemKind.ALL, 8, SearchResults(8))
                assertEquals(b.titles(), a.titles(), "q='$q'")
                assertEquals(b.totalMatches, a.totalMatches, "q='$q'")
            }
            // backspace / unrelated query must reset correctly
            val c = incremental.search(q.dropLast(1), ItemKind.ALL, 8, SearchResults(8))
            val d = Searcher(idx).search(q.dropLast(1), ItemKind.ALL, 8, SearchResults(8))
            assertEquals(d.titles(), c.titles())
        }
    }

    @Test
    fun incrementalPathIsActuallyUsed() {
        val s = Searcher(realIndex)
        s.search("o", ItemKind.ALL, 8, SearchResults(8))
        assertFalse(s.lastWasIncremental)
        s.search("ob", ItemKind.ALL, 8, SearchResults(8))
        assertTrue(s.lastWasIncremental)
        assertTrue(s.lastScanned < realIndex.size)
        s.search("x", ItemKind.ALL, 8, SearchResults(8))
        assertFalse(s.lastWasIncremental)
    }

    @Test
    fun reusedResultsClearStaleRows() {
        val s = Searcher(realIndex)
        val out = SearchResults(8)
        s.search("o", ItemKind.ALL, 8, out)
        assertTrue(out.count > 2)
        s.search("obsidian new", ItemKind.ALL, 8, out)
        assertEquals(1, out.count)
        assertEquals(null, out.items[1])
    }

    // ------------------------------------------------------------------ typo fallback

    private val typoIndex = SearchIndex(listOf(item("Marlin Ferry"), item("Maple Notes"), item("Viking Kettle"), item("Quiet Orrery")))

    private fun typoSearch(q: String): SearchResults = Searcher(typoIndex).search(q, ItemKind.ALL, 8, SearchResults(8))

    @ParameterizedTest
    @CsvSource(
        "mqrlin, Marlin Ferry",  // wrong letter (the benchmark's q6)
        "malrin, Marlin Ferry",  // two letters swapped
        "marrlin, Marlin Ferry", // extra letter
        "marlim, Marlin Ferry",  // wrong last letter
        "fwrry, Marlin Ferry",   // second word
        "kettel, Viking Kettle",
    )
    fun oneTypoFindsTheApp(query: String, expected: String) {
        val r = typoSearch(query)
        assertEquals(listOf(expected), r.titles(), "query '$query'")
        assertTrue(r.typo)
        assertEquals(Tier.TYPO, Tier.of(r.scores[0]))
    }

    @Test
    fun aMissingLetterIsAlreadyAnOrdinaryFuzzyMatch() {
        for ((q, title) in listOf("mrlin" to "Marlin Ferry", "ketle" to "Viking Kettle")) {
            val r = typoSearch(q)
            assertEquals(listOf(title), r.titles(), q)
            assertFalse(r.typo, q)
            assertEquals(Tier.FUZZY, Tier.of(r.scores[0]), q)
        }
    }

    @ParameterizedTest
    @CsvSource("mqr", "narlin", "mqrlxn", "mqrlinferry", "zzqx")
    fun typoFallbackStaysNarrow(query: String) {
        // Too short, wrong first letter, two mistakes, a mistake plus a missing space, nothing close.
        val r = typoSearch(query)
        assertEquals(emptyList<String>(), r.titles(), "query '$query'")
        assertFalse(r.typo)
    }

    @Test
    fun typoFallbackNeverRunsWhenSomethingMatches() {
        // "marl" also sits one letter from "Maple"; a real match keeps near misses out.
        val r = typoSearch("marl")
        assertEquals(listOf("Marlin Ferry"), r.titles())
        assertFalse(r.typo)
        // Every normal result of the real catalog is above the typo tier.
        for (q in listOf("ob", "yt", "wifi", "youtub", "note obsidian")) {
            val n = Searcher(realIndex).search(q, ItemKind.ALL, 20, SearchResults(20))
            assertFalse(n.typo, q)
            assertTrue((0 until n.count).all { Tier.of(n.scores[it]) > Tier.TYPO }, q)
        }
    }

    @Test
    fun typingOnAfterATypoResultStaysCorrect() {
        val s = Searcher(typoIndex)
        val r = SearchResults(8)
        assertEquals(listOf("Marlin Ferry"), s.search("mqrlin", ItemKind.ALL, 8, r).titles())
        assertEquals(emptyList<String>(), s.search("mqrlinx", ItemKind.ALL, 8, r).titles())
        assertFalse(r.typo)
        assertEquals(listOf("Maple Notes", "Marlin Ferry"), s.search("ma", ItemKind.ALL, 8, r).titles())
        assertFalse(r.typo)
    }
}
