package cc.xdan.frontend

import cc.xdan.frontend.model.Game
import cc.xdan.frontend.model.GameKind
import cc.xdan.frontend.model.LibraryStatsCalculator
import cc.xdan.frontend.ui.library.Collection
import cc.xdan.frontend.ui.library.LibraryQuery
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class LibraryStatsTest {
    @Test fun computesTotalsPodiumAndPlatformBreakdownExcludingHidden() {
        val games = listOf(
            Game("1", "Super Mario World", "snes", GameKind.ROM, "/r/smw.sfc", playTimeSeconds = 7200, lastPlayed = 300L, favorite = true),
            Game("2", "Chrono Trigger", "snes", GameKind.ROM, "/r/ct.sfc", playTimeSeconds = 18000, lastPlayed = 200L),
            Game("3", "Zelda OoT", "n64", GameKind.ROM, "/r/oot.z64", playTimeSeconds = 3600, lastPlayed = 400L),
            Game("4", "Ship of Harkinian", "pc", GameKind.PORT, "/p/soh", playTimeSeconds = 0, installed = true),
            Game("5", "Uninstalled Cloud", "pc", GameKind.STEAM, "/p/cloud", installed = false),
            Game("6", "Hidden Game", "snes", GameKind.ROM, "/r/h.sfc", playTimeSeconds = 99999, hidden = true),
        )

        val stats = LibraryStatsCalculator.compute(games)
        assertEquals(5, stats.totalGames)
        assertEquals(4, stats.installedGames)
        assertEquals(3, stats.playedGames)
        assertEquals(2, stats.unplayedGames)
        assertEquals(1, stats.favoriteGames)
        assertEquals(1, stats.portGames)
        assertEquals(28800L, stats.totalPlayTimeSeconds)
        assertEquals(listOf("2", "1", "3"), stats.mostPlayed.map { it.id })
        assertEquals(listOf("3", "1", "2"), stats.recentlyPlayed.map { it.id })
        assertEquals("snes", stats.platformBreakdown.first().platformId)
        assertEquals(2, stats.platformBreakdown.first().gameCount)
        assertEquals(25200L, stats.platformBreakdown.first().playTimeSeconds)
    }

    @Test fun filtersUnplayedBacklogAndPicksRandomlyWithoutHidden() {
        val games = listOf(
            Game("1", "Played", "snes", GameKind.ROM, "/r/1.sfc", playTimeSeconds = 600, lastPlayed = 100L),
            Game("2", "Backlog A", "n64", GameKind.ROM, "/r/2.z64"),
            Game("3", "Backlog B", "gba", GameKind.ROM, "/r/3.gba"),
            Game("4", "Hidden Backlog", "gba", GameKind.ROM, "/r/4.gba", hidden = true),
        )
        val unplayed = LibraryQuery.filter(games, Collection.Unplayed, "")
        assertEquals(listOf("2", "3"), unplayed.map { it.id })

        val picked = LibraryStatsCalculator.pickRandomGame(games, unplayedOnly = true, excludeId = "2", random = Random(42))
        assertNotNull(picked)
        assertEquals("3", picked.id)
        assertNotEquals("4", picked.id)
    }

    @Test fun exportsMarkdownCatalogWithStatsAndSystems() {
        val games = listOf(
            Game("1", "Super Mario World", "snes", GameKind.ROM, "/r/smw.sfc", playTimeSeconds = 5400, lastPlayed = 300L, favorite = true),
            Game("2", "Metroid Zero Mission", "gba", GameKind.ROM, "/r/mzm.gba"),
        )
        val md = LibraryStatsCalculator.exportMarkdownCatalog(games)
        assertTrue(md.contains("# Material Frontend Library Catalog"))
        assertTrue(md.contains("Super Mario World"))
        assertTrue(md.contains("1h 30m"))
        assertTrue(md.contains("## Systems Breakdown"))
        assertTrue(md.contains("Metroid Zero Mission"))
    }

    @Test fun handlesEmptyLibraryGracefully() {
        val stats = LibraryStatsCalculator.compute(emptyList())
        assertEquals(0, stats.totalGames)
        assertEquals(0, stats.unplayedGames)
        assertEquals(0f, stats.playedFraction)
        assertEquals(0L, stats.totalPlayTimeSeconds)
        assertEquals(emptyList(), stats.mostPlayed)
        assertEquals(emptyList(), stats.platformBreakdown)
    }
}
