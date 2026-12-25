package cc.xdan.frontend

import cc.xdan.frontend.model.Game
import cc.xdan.frontend.model.GameKind
import cc.xdan.frontend.model.LibraryStatsCalculator
import kotlin.test.Test
import kotlin.test.assertEquals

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
        assertEquals(1, stats.favoriteGames)
        assertEquals(1, stats.portGames)
        assertEquals(28800L, stats.totalPlayTimeSeconds)
        assertEquals(listOf("2", "1", "3"), stats.mostPlayed.map { it.id })
        assertEquals(listOf("3", "1", "2"), stats.recentlyPlayed.map { it.id })
        assertEquals("snes", stats.platformBreakdown.first().platformId)
        assertEquals(2, stats.platformBreakdown.first().gameCount)
        assertEquals(25200L, stats.platformBreakdown.first().playTimeSeconds)
    }

    @Test fun handlesEmptyLibraryGracefully() {
        val stats = LibraryStatsCalculator.compute(emptyList())
        assertEquals(0, stats.totalGames)
        assertEquals(0f, stats.playedFraction)
        assertEquals(0L, stats.totalPlayTimeSeconds)
        assertEquals(emptyList(), stats.mostPlayed)
        assertEquals(emptyList(), stats.platformBreakdown)
    }
}
