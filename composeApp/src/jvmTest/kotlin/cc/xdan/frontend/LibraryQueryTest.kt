package cc.xdan.frontend

import cc.xdan.frontend.model.Game
import cc.xdan.frontend.model.GameKind
import cc.xdan.frontend.model.GameMeta
import cc.xdan.frontend.model.SortOrder
import cc.xdan.frontend.ui.library.Collection
import cc.xdan.frontend.ui.library.LibraryQuery
import cc.xdan.frontend.ui.library.QuickFilter
import kotlin.test.Test
import kotlin.test.assertEquals

/** Covers smart collections, quick filters, custom tag search, multi-sort, and aggregate stats. */
class LibraryQueryTest {
    private val sample = listOf(
        Game(
            id = "g1", title = "The Legend of Zelda", platformId = "snes", path = "/roms/zelda.sfc",
            lastPlayed = 5000L, playTimeSeconds = 7200L, favorite = true, addedAt = 100L,
            meta = GameMeta(developer = "Nintendo", releaseYear = 1991, genres = listOf("Adventure"), rating = 0.96f),
            tags = listOf("Classic", "Completed"),
            notes = "Use 16:9 widescreen patch",
        ),
        Game(
            id = "g2", title = "Hades", platformId = "steam", kind = GameKind.STEAM, path = "1145360",
            lastPlayed = 9000L, playTimeSeconds = 18000L, favorite = true, addedAt = 300L,
            meta = GameMeta(developer = "Supergiant Games", releaseYear = 2020, genres = listOf("Roguelike"), rating = 0.94f),
            tags = listOf("Co-op?", "completed"),
        ),
        Game(
            id = "g3", title = "Ship of Harkinian", platformId = "n64", kind = GameKind.PORT, path = "/ports/soh",
            lastPlayed = null, playTimeSeconds = 0L, favorite = false, addedAt = 400L,
            meta = GameMeta(developer = "Harbour Masters", releaseYear = 1998, genres = listOf("Action"), rating = 0.91f),
            tags = listOf("Backlog"),
        ),
        Game(
            id = "g4", title = "Uninstalled Steam Gem", platformId = "steam", kind = GameKind.STEAM, path = "999",
            installed = false, addedAt = 200L,
        ),
        Game(
            id = "g5", title = "Secret Hidden Game", platformId = "gba", path = "/roms/secret.gba",
            hidden = true, favorite = true, tags = listOf("HiddenTag"),
        ),
    )

    @Test fun collectionsAndQuickFilters() {
        assertEquals(listOf("g1", "g2", "g3", "g4"), LibraryQuery.filter(sample, Collection.All, "").map { it.id })
        assertEquals(listOf("g3", "g4"), LibraryQuery.filter(sample, Collection.Unplayed, "").map { it.id })
        assertEquals(listOf("g3"), LibraryQuery.filter(sample, Collection.Ports, "").map { it.id })
        assertEquals(listOf("g5"), LibraryQuery.filter(sample, Collection.Hidden, "").map { it.id })
        assertEquals(listOf("g1", "g2"), LibraryQuery.filter(sample, Collection.OfTag("completed"), "").map { it.id })

        // Combined quick filters
        assertEquals(listOf("g3"), LibraryQuery.filter(sample, Collection.All, "", QuickFilter.UNPLAYED, tagFilter = "Backlog").map { it.id })
        assertEquals(listOf("g1", "g2", "g3"), LibraryQuery.filter(sample, Collection.All, "", QuickFilter.INSTALLED).map { it.id })
        assertEquals(listOf("g1", "g2"), LibraryQuery.filter(sample, Collection.All, "", QuickFilter.FAVORITES).map { it.id })
    }

    @Test fun searchMatchesTitleDeveloperGenreTagAndNotes() {
        assertEquals(listOf("g2"), LibraryQuery.filter(sample, Collection.All, "supergiant").map { it.id })
        assertEquals(listOf("g2"), LibraryQuery.filter(sample, Collection.All, "roguelike").map { it.id })
        assertEquals(listOf("g3"), LibraryQuery.filter(sample, Collection.All, "backlog").map { it.id })
        assertEquals(listOf("g1"), LibraryQuery.filter(sample, Collection.All, "widescreen").map { it.id })
    }

    @Test fun multiSortOrdersAndDirection() {
        val visible = LibraryQuery.filter(sample, Collection.All, "")
        assertEquals(listOf("g2", "g1", "g3", "g4"), LibraryQuery.sort(visible, SortOrder.TITLE, false).map { it.id })
        assertEquals(listOf("g4", "g3", "g1", "g2"), LibraryQuery.sort(visible, SortOrder.TITLE, true).map { it.id })
        assertEquals(listOf("g2", "g1", "g3", "g4"), LibraryQuery.sort(visible, SortOrder.LAST_PLAYED, false).map { it.id })
        assertEquals(listOf("g2", "g1", "g3", "g4"), LibraryQuery.sort(visible, SortOrder.PLAY_TIME, false).map { it.id })
        assertEquals(listOf("g2", "g3", "g1", "g4"), LibraryQuery.sort(visible, SortOrder.RELEASE, false).map { it.id })
    }

    @Test fun statsAndTagAggregation() {
        val stats = LibraryQuery.stats(sample)
        assertEquals(4, stats.totalGames)
        assertEquals(3, stats.installedGames)
        assertEquals(3, stats.platformCount)
        assertEquals(25200L, stats.totalPlayTimeSeconds)
        assertEquals(2, stats.favoriteCount)
        assertEquals(2, stats.unplayedCount)
        assertEquals(listOf("g2", "g1"), stats.recentlyPlayed.map { it.id })

        val tags = LibraryQuery.tagsIn(sample)
        assertEquals("Completed" to 2, tags.first(), "Case-insensitive tags merge and sort by frequency")
        assertEquals(4, tags.size, "Hidden game tags are excluded")
    }
}
