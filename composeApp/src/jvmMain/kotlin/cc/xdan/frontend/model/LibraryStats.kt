package cc.xdan.frontend.model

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
}
