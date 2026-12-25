@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package cc.xdan.frontend.ui.library

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Casino
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Favorite
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Insights
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.SportsEsports
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import java.io.File
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import cc.xdan.frontend.model.Game
import cc.xdan.frontend.model.LibraryStatsCalculator
import cc.xdan.frontend.model.Platforms
import cc.xdan.frontend.ui.components.CoverArt
import cc.xdan.frontend.ui.components.formatAgo
import cc.xdan.frontend.ui.components.formatPlayTime
import cc.xdan.frontend.ui.components.seasonalSnowCap

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LibraryStatsView(
    games: List<Game>,
    onSelectGame: (Game) -> Unit,
    onPlayGame: (Game) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val stats = remember(games) { LibraryStatsCalculator.compute(games) }
    val scroll = rememberScrollState()
    var unplayedOnly by remember { mutableStateOf(false) }
    var randomPick by remember(games, unplayedOnly) {
        mutableStateOf(LibraryStatsCalculator.pickRandomGame(games, unplayedOnly = unplayedOnly))
    }
    var exportStatus by remember { mutableStateOf<String?>(null) }

    Column(
        modifier
            .fillMaxSize()
            .verticalScroll(scroll)
            .padding(horizontal = 24.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        // Bento KPI cards
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            StatKpiCard(
                icon = Icons.Outlined.SportsEsports,
                label = "Total games",
                value = stats.totalGames.toString(),
                detail = "${stats.installedGames} installed · ${stats.portGames} ports",
                container = MaterialTheme.colorScheme.primaryContainer,
                content = MaterialTheme.colorScheme.onPrimaryContainer,
                seed = 101,
                modifier = Modifier.weight(1f),
            )
            StatKpiCard(
                icon = Icons.Outlined.Schedule,
                label = "Time played",
                value = if (stats.totalPlayTimeSeconds > 0) formatPlayTime(stats.totalPlayTimeSeconds) else "0m",
                detail = "${stats.playedGames} tried · ${stats.unplayedGames} in backlog",
                container = MaterialTheme.colorScheme.secondaryContainer,
                content = MaterialTheme.colorScheme.onSecondaryContainer,
                seed = 103,
                modifier = Modifier.weight(1f),
            )
            StatKpiCard(
                icon = Icons.Outlined.Favorite,
                label = "Favourites",
                value = stats.favoriteGames.toString(),
                detail = "${stats.platformBreakdown.size} systems represented",
                container = MaterialTheme.colorScheme.tertiaryContainer,
                content = MaterialTheme.colorScheme.onTertiaryContainer,
                seed = 107,
                modifier = Modifier.weight(1f),
            )
        }

        // Random Picker ("What should I play?") + Catalog Export
        if (stats.totalGames > 0) {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier
                    .fillMaxWidth()
                    .seasonalSnowCap(cornerInset = 22.dp, maxHeight = 4.6.dp, seedBias = 109, catchChance = 0.44f),
            ) {
                Row(
                    Modifier.padding(20.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(18.dp),
                ) {
                    val picked = randomPick
                    if (picked != null) {
                        CoverArt(
                            picked,
                            Modifier
                                .size(68.dp, 96.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { onSelectGame(picked) },
                            maxDim = 220,
                        )
                    }
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Outlined.Casino, null, tint = MaterialTheme.colorScheme.primary)
                            Text("What should I play?", style = MaterialTheme.typography.titleMediumEmphasized)
                            FilterChip(
                                selected = unplayedOnly,
                                onClick = { unplayedOnly = !unplayedOnly },
                                label = { Text("Backlog only (${stats.unplayedGames})") },
                            )
                        }
                        if (picked != null) {
                            Text(picked.title, style = MaterialTheme.typography.titleLargeEmphasized, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                "${Platforms.get(picked.platformId).name}${if (picked.playTimeSeconds > 0) " · ${formatPlayTime(picked.playTimeSeconds)} played" else " · Unplayed"}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        } else {
                            Text("No unplayed games left — nice work!", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (picked != null) {
                                Button(onClick = { onPlayGame(picked) }) {
                                    Icon(Icons.Outlined.PlayArrow, null, Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Play")
                                }
                                FilledTonalButton(onClick = { onSelectGame(picked) }) {
                                    Text("Details")
                                }
                            }
                            OutlinedButton(onClick = {
                                randomPick = LibraryStatsCalculator.pickRandomGame(
                                    games,
                                    unplayedOnly = unplayedOnly,
                                    excludeId = randomPick?.id,
                                )
                            }) {
                                Icon(Icons.Outlined.Casino, null, Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Roll again")
                            }
                            OutlinedButton(onClick = {
                                val markdown = LibraryStatsCalculator.exportMarkdownCatalog(games)
                                val home = System.getProperty("user.home")
                                val downloads = File(home, "Downloads").takeIf { it.isDirectory } ?: File(home)
                                val out = File(downloads, "material-frontend-catalog.md")
                                exportStatus = runCatching {
                                    out.writeText(markdown)
                                    "Saved to ${out.absolutePath}"
                                }.getOrElse { "Export failed: ${it.message}" }
                            }) {
                                Icon(Icons.Outlined.Download, null, Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Export catalog (.md)")
                            }
                        }
                        exportStatus?.let { msg ->
                            Text(msg, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
            }
        }

        // Most played podium
        if (stats.mostPlayed.isNotEmpty()) {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier
                    .fillMaxWidth()
                    .seasonalSnowCap(cornerInset = 22.dp, maxHeight = 4.6.dp, seedBias = 113, catchChance = 0.44f),
            ) {
                Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Icon(Icons.Outlined.Insights, null, tint = MaterialTheme.colorScheme.primary)
                        Text("Most played", style = MaterialTheme.typography.titleLargeEmphasized)
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        stats.mostPlayed.forEachIndexed { idx, g ->
                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = MaterialTheme.colorScheme.surfaceContainer,
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(18.dp))
                                    .clickable { onSelectGame(g) }
                                    .seasonalSnowCap(cornerInset = 14.dp, maxHeight = 3.6.dp, seedBias = g.id.hashCode(), catchChance = 0.40f),
                            ) {
                                Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Box {
                                        CoverArt(
                                            g,
                                            Modifier.fillMaxWidth().aspectRatio(2f / 3f).clip(RoundedCornerShape(12.dp)),
                                            maxDim = 320,
                                        )
                                        Surface(
                                            shape = RoundedCornerShape(999.dp),
                                            color = MaterialTheme.colorScheme.primary,
                                            contentColor = MaterialTheme.colorScheme.onPrimary,
                                            modifier = Modifier.align(Alignment.TopStart).padding(6.dp),
                                        ) {
                                            Text("#${idx + 1}", style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp))
                                        }
                                    }
                                    Text(g.title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(
                                        "${formatPlayTime(g.playTimeSeconds)} · ${Platforms.get(g.platformId).shortName}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                        maxLines = 1,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // System breakdown
        if (stats.platformBreakdown.isNotEmpty()) {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier
                    .fillMaxWidth()
                    .seasonalSnowCap(cornerInset = 22.dp, maxHeight = 4.6.dp, seedBias = 127, catchChance = 0.44f),
            ) {
                Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Systems breakdown", style = MaterialTheme.typography.titleLargeEmphasized)
                    val maxCount = stats.platformBreakdown.maxOf { it.gameCount }.coerceAtLeast(1)
                    stats.platformBreakdown.take(10).forEach { ps ->
                        val frac = ps.gameCount.toFloat() / maxCount.toFloat()
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Text(ps.platformName, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                val timeSuffix = if (ps.playTimeSeconds > 0) " · ${formatPlayTime(ps.playTimeSeconds)}" else ""
                                Text("${ps.gameCount} ${if (ps.gameCount == 1) "game" else "games"}$timeSuffix", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Box(
                                Modifier
                                    .fillMaxWidth()
                                    .height(10.dp)
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(MaterialTheme.colorScheme.surfaceContainerHighest),
                            ) {
                                Box(
                                    Modifier
                                        .fillMaxHeight()
                                        .fillMaxWidth(frac.coerceIn(0.03f, 1f))
                                        .clip(RoundedCornerShape(999.dp))
                                        .background(MaterialTheme.colorScheme.primary),
                                )
                            }
                        }
                    }
                }
            }
        }

        // Recently played list
        if (stats.recentlyPlayed.isNotEmpty()) {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier
                    .fillMaxWidth()
                    .seasonalSnowCap(cornerInset = 22.dp, maxHeight = 4.4.dp, seedBias = 131, catchChance = 0.42f),
            ) {
                Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Icon(Icons.Outlined.History, null, tint = MaterialTheme.colorScheme.secondary)
                        Text("Recent sessions", style = MaterialTheme.typography.titleLargeEmphasized)
                    }
                    stats.recentlyPlayed.forEach { g ->
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { onSelectGame(g) }
                                .padding(horizontal = 8.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            CoverArt(g, Modifier.size(36.dp, 50.dp).clip(RoundedCornerShape(8.dp)), maxDim = 100)
                            Column(Modifier.weight(1f)) {
                                Text(g.title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(Platforms.get(g.platformId).name, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(formatAgo(g.lastPlayed), style = MaterialTheme.typography.labelMedium)
                                if (g.playTimeSeconds > 0) {
                                    Text(formatPlayTime(g.playTimeSeconds), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                }
                            }
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(48.dp))
    }
}

@Composable
private fun StatKpiCard(
    icon: ImageVector,
    label: String,
    value: String,
    detail: String,
    container: Color,
    content: Color,
    seed: Int,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = container,
        contentColor = content,
        modifier = modifier.seasonalSnowCap(cornerInset = 20.dp, maxHeight = 4.6.dp, seedBias = seed, catchChance = 0.50f),
    ) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(icon, null, Modifier.size(20.dp))
                Text(label, style = MaterialTheme.typography.labelLarge)
            }
            Text(value, style = MaterialTheme.typography.displaySmallEmphasized, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(detail, style = MaterialTheme.typography.bodySmall, color = content.copy(alpha = 0.8f), maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}
