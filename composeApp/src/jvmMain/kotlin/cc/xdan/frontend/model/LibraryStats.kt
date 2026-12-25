package cc.xdan.frontend.model

import kotlin.random.Random

/** Pure aggregated statistics for the user's game library. */
data class LibraryStats(
    val totalGames: Int,
    val installedGames: Int,
    val playedGames: Int,
    val favoriteGames: Int,
    val portGames: Int,
    val totalPlayTimeSeconds: Long,
    val mostPlayed: List<Game>,
    val recentlyPlayed: List<Game>,
    val platformBreakdown: List<PlatformStat>,
) {
    val unplayedGames: Int
        get() = (totalGames - playedGames).coerceAtLeast(0)

    val playedFraction: Float
        get() = if (totalGames == 0) 0f else playedGames.toFloat() / totalGames.toFloat()
}

data class PlatformStat(
    val platformId: String,
    val platformName: String,
    val shortName: String,
    val gameCount: Int,
    val playTimeSeconds: Long,
    val shareOfLibrary: Float,
)

object LibraryStatsCalculator {
    fun compute(games: List<Game>, includeHidden: Boolean = false): LibraryStats {
        val visible = if (includeHidden) games else games.filter { !it.hidden }
        val total = visible.size
        val installed = visible.count { it.installed }
        val played = visible.count { it.playTimeSeconds > 0 || it.lastPlayed != null }
        val favorites = visible.count { it.favorite }
        val ports = visible.count { it.kind == GameKind.PORT }
        val totalSeconds = visible.sumOf { it.playTimeSeconds.coerceAtLeast(0L) }

        val mostPlayed = visible
            .filter { it.playTimeSeconds > 0 }
            .sortedWith(compareByDescending<Game> { it.playTimeSeconds }.thenBy { it.sortKey })
            .take(5)

        val recentlyPlayed = visible
            .filter { it.lastPlayed != null }
            .sortedByDescending { it.lastPlayed }
            .take(5)

        val breakdown = visible
            .groupBy { it.platformId }
            .map { (pid, list) ->
                val p = Platforms.get(pid)
                PlatformStat(
                    platformId = pid,
                    platformName = p.name,
                    shortName = p.shortName,
                    gameCount = list.size,
                    playTimeSeconds = list.sumOf { it.playTimeSeconds.coerceAtLeast(0L) },
                    shareOfLibrary = if (total == 0) 0f else list.size.toFloat() / total.toFloat(),
                )
            }
            .sortedWith(compareByDescending<PlatformStat> { it.gameCount }.thenByDescending { it.playTimeSeconds })

        return LibraryStats(
            totalGames = total,
            installedGames = installed,
            playedGames = played,
            favoriteGames = favorites,
            portGames = ports,
            totalPlayTimeSeconds = totalSeconds,
            mostPlayed = mostPlayed,
            recentlyPlayed = recentlyPlayed,
            platformBreakdown = breakdown,
        )
    }

    /** Picks a random visible game, optionally limited to the unplayed backlog. */
    fun pickRandomGame(
        games: List<Game>,
        unplayedOnly: Boolean = false,
        excludeId: String? = null,
        random: Random = Random.Default,
    ): Game? {
        val pool = games.filter { g ->
            !g.hidden && (!unplayedOnly || (g.lastPlayed == null && g.playTimeSeconds <= 0L))
        }
        if (pool.isEmpty()) return null
        val filtered = if (excludeId != null && pool.size > 1) pool.filter { it.id != excludeId } else pool
        return filtered[random.nextInt(filtered.size)]
    }

    /** Formats a clean Markdown catalog of the user's library and playtime stats. */
    fun exportMarkdownCatalog(games: List<Game>): String {
        val stats = compute(games)
        val visible = games.filter { !it.hidden }
        return buildString {
            appendLine("# Material Frontend Library Catalog")
            appendLine()
            appendLine("- **Total games:** ${stats.totalGames} (${stats.installedGames} installed, ${stats.portGames} ports)")
            appendLine("- **Played:** ${stats.playedGames} (${(stats.playedFraction * 100).toInt()}%) · **Backlog:** ${stats.unplayedGames}")
            appendLine("- **Favourites:** ${stats.favoriteGames}")
            appendLine("- **Total playtime:** ${formatHoursMinutes(stats.totalPlayTimeSeconds)}")
            appendLine()
            if (stats.mostPlayed.isNotEmpty()) {
                appendLine("## Most Played")
                appendLine()
                stats.mostPlayed.forEachIndexed { i, g ->
                    appendLine("${i + 1}. **${g.title}** (${Platforms.get(g.platformId).name}) — ${formatHoursMinutes(g.playTimeSeconds)}")
                }
                appendLine()
            }
            if (stats.platformBreakdown.isNotEmpty()) {
                appendLine("## Systems Breakdown")
                appendLine()
                appendLine("| System | Games | Playtime |")
                appendLine("| --- | ---: | ---: |")
                stats.platformBreakdown.forEach { ps ->
                    appendLine("| ${ps.platformName} | ${ps.gameCount} | ${formatHoursMinutes(ps.playTimeSeconds)} |")
                }
                appendLine()
            }
            if (visible.isNotEmpty()) {
                appendLine("## Games by System")
                appendLine()
                visible.groupBy { it.platformId }
                    .entries
                    .sortedByDescending { it.value.size }
                    .forEach { (pid, list) ->
                        appendLine("### ${Platforms.get(pid).name} (${list.size})")
                        appendLine()
                        list.sortedBy { it.sortKey }.forEach { g ->
                            val star = if (g.favorite) " ★" else ""
                            val time = if (g.playTimeSeconds > 0) " · ${formatHoursMinutes(g.playTimeSeconds)}" else ""
                            appendLine("- ${g.title}$star$time")
                        }
                        appendLine()
                    }
            }
        }
    }

    private fun formatHoursMinutes(seconds: Long): String {
        val mins = (seconds.coerceAtLeast(0L) / 60L)
        val h = mins / 60L
        val m = mins % 60L
        return when {
            h > 0 && m > 0 -> "${h}h ${m}m"
            h > 0 -> "${h}h"
            else -> "${m}m"
        }
    }
}
