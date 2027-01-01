package cc.xdan.frontend.ui.library

import cc.xdan.frontend.data.TitleCleaner
import cc.xdan.frontend.model.CustomCollection
import cc.xdan.frontend.model.Game
import cc.xdan.frontend.model.GameKind
import cc.xdan.frontend.model.Platforms
import cc.xdan.frontend.model.SortOrder
import kotlin.random.Random

/** Sidebar collections. */
sealed class Collection(val key: String, val label: String) {
    data object All : Collection("all", "All games")
    data object Recent : Collection("recent", "Recently played")
    data object Favorites : Collection("fav", "Favourites")
    data object Unplayed : Collection("unplayed", "Unplayed")
    data object Ports : Collection("ports", "Ports & recomps")
    data object Hidden : Collection("hidden", "Hidden")
    data class OfPlatform(val id: String) : Collection("p:$id", Platforms.get(id).name)
    data class OfTag(val tag: String) : Collection("t:${tag.lowercase()}", tag)
}

/** Inline quick-filter facets applied on top of the selected sidebar collection. */
enum class QuickFilter(val label: String) {
    ALL("All"),
    FAVORITES("Favourites"),
    RECENT("Recent"),
    UNPLAYED("Unplayed"),
    INSTALLED("Installed"),
}

/** Aggregate library snapshot for the expressive hero stats banner. */
data class LibraryStats(
    val totalGames: Int,
    val installedGames: Int,
    val platformCount: Int,
    val totalPlayTimeSeconds: Long,
    val favoriteCount: Int,
    val unplayedCount: Int,
    val recentlyPlayed: List<Game>,
)

object LibraryQuery {
    fun filter(
        games: List<Game>,
        c: Collection,
        search: String,
        quickFilter: QuickFilter = QuickFilter.ALL,
        tagFilter: String? = null,
        customCollection: CustomCollection? = null,
    ): List<Game> {
        val base = when (c) {
            Collection.All -> games.filter { !it.hidden }
            Collection.Recent -> games.filter { !it.hidden && it.lastPlayed != null }
            Collection.Favorites -> games.filter { !it.hidden && it.favorite }
            Collection.Unplayed -> games.filter { !it.hidden && it.lastPlayed == null && it.playTimeSeconds == 0L }
            Collection.Ports -> games.filter { !it.hidden && it.kind == GameKind.PORT }
            Collection.Hidden -> games.filter { it.hidden }
            is Collection.OfPlatform -> games.filter { !it.hidden && it.platformId == c.id }
            is Collection.OfTag -> games.filter { !it.hidden && it.tags.any { t -> t.equals(c.tag, ignoreCase = true) } }
        }
        val quickFiltered = when (quickFilter) {
            QuickFilter.ALL -> base
            QuickFilter.FAVORITES -> base.filter { it.favorite }
            QuickFilter.RECENT -> base.filter { it.lastPlayed != null }
            QuickFilter.UNPLAYED -> base.filter { it.lastPlayed == null && it.playTimeSeconds == 0L }
            QuickFilter.INSTALLED -> base.filter { it.installed }
        }
        val tagFiltered = if (tagFilter.isNullOrBlank()) quickFiltered else {
            quickFiltered.filter { g -> g.tags.any { it.equals(tagFilter, ignoreCase = true) } }
        }
        val collectionFiltered = if (customCollection == null) tagFiltered else {
            tagFiltered.filter { it.id in customCollection.gameIds }
        }
        if (search.isBlank()) return collectionFiltered
        val q = search.trim().lowercase()
        val qKey = TitleCleaner.key(q)
        return collectionFiltered.filter { g ->
            g.title.lowercase().contains(q) ||
                (qKey.isNotEmpty() && TitleCleaner.key(g.title).contains(qKey)) ||
                Platforms.get(g.platformId).shortName.lowercase() == q ||
                Platforms.get(g.platformId).name.lowercase().contains(q) ||
                g.meta.developer?.lowercase()?.contains(q) == true ||
                g.meta.genres.any { it.lowercase().contains(q) } ||
                g.tags.any { it.lowercase().contains(q) } ||
                g.notes?.lowercase()?.contains(q) == true
        }
    }

    fun sort(games: List<Game>, order: SortOrder, descending: Boolean): List<Game> {
        val sorted = when (order) {
            SortOrder.TITLE -> games.sortedBy { it.sortKey }
            SortOrder.LAST_PLAYED -> games.sortedByDescending { it.lastPlayed ?: 0 }
            SortOrder.PLAY_TIME -> games.sortedByDescending { it.playTimeSeconds }
            SortOrder.ADDED -> games.sortedByDescending { it.addedAt }
            SortOrder.RELEASE -> games.sortedByDescending { it.meta.releaseYear ?: 0 }
            SortOrder.RATING -> games.sortedByDescending { it.meta.rating ?: -1f }
            SortOrder.PLATFORM -> games.sortedWith(compareBy({ Platforms.get(it.platformId).name }, { it.sortKey }))
        }
        return if (descending) sorted.reversed() else sorted
    }

    fun platformsIn(games: List<Game>): List<Pair<String, Int>> =
        games.filter { !it.hidden }.groupingBy { it.platformId }.eachCount().toList()
            .sortedWith(compareBy({ Platforms.all.indexOfFirst { p -> p.id == it.first }.let { i -> if (i < 0) 999 else i } }))

    fun tagsIn(games: List<Game>): List<Pair<String, Int>> {
        val canonical = LinkedHashMap<String, String>()
        val counts = LinkedHashMap<String, Int>()
        games.asSequence().filter { !it.hidden }.forEach { g ->
            g.tags.forEach { raw ->
                val trimmed = raw.trim()
                if (trimmed.isNotEmpty()) {
                    val key = trimmed.lowercase()
                    canonical.putIfAbsent(key, trimmed)
                    counts[key] = (counts[key] ?: 0) + 1
                }
            }
        }
        return counts.entries
            .sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { it.key })
            .map { (k, count) -> canonical.getValue(k) to count }
    }

    fun stats(games: List<Game>): LibraryStats {
        val visible = games.filter { !it.hidden }
        val recent = visible
            .filter { it.lastPlayed != null && it.installed }
            .sortedByDescending { it.lastPlayed }
            .take(5)
        return LibraryStats(
            totalGames = visible.size,
            installedGames = visible.count { it.installed },
            platformCount = visible.map { it.platformId }.distinct().size,
            totalPlayTimeSeconds = visible.sumOf { it.playTimeSeconds },
            favoriteCount = visible.count { it.favorite },
            unplayedCount = visible.count { it.lastPlayed == null && it.playTimeSeconds == 0L },
            recentlyPlayed = recent,
        )
    }
}

/** Candidate pool options for the "Surprise Me!" random game picker. */
enum class SurprisePool(val label: String) {
    CURRENT("Current list"),
    UNPLAYED("Unplayed"),
    FAVORITES("Favourites"),
}

/** Pure, deterministic-when-seeded random game picker for "Surprise Me!". */
object SurprisePicker {
    /**
     * Picks a random installed, non-hidden game from [candidates] matching [pool].
     * Avoids repeating [excludeId] when more than one eligible choice exists.
     * Falls back to any installed, non-hidden game in [candidates] if the requested sub-pool has no matches;
     * returns null only when no installed, non-hidden game exists.
     */
    fun pick(
        candidates: List<Game>,
        pool: SurprisePool = SurprisePool.CURRENT,
        excludeId: String? = null,
        random: Random = Random.Default,
    ): Game? {
        val installed = candidates.filter { it.installed && !it.hidden }
        if (installed.isEmpty()) return null
        val preferred = when (pool) {
            SurprisePool.CURRENT -> installed
            SurprisePool.UNPLAYED -> installed.filter { it.lastPlayed == null && it.playTimeSeconds == 0L }.ifEmpty { installed }
            SurprisePool.FAVORITES -> installed.filter { it.favorite }.ifEmpty { installed }
        }
        val choices = if (excludeId != null && preferred.size > 1) {
            preferred.filterNot { it.id == excludeId }.ifEmpty { preferred }
        } else {
            preferred
        }
        return choices[random.nextInt(choices.size)]
    }
}
