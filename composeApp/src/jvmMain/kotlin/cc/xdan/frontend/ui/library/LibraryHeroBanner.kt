@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package cc.xdan.frontend.ui.library

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Devices
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Favorite
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.SportsEsports
import androidx.compose.material.icons.outlined.Tag
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import cc.xdan.frontend.model.CustomCollection
import cc.xdan.frontend.model.Game
import cc.xdan.frontend.model.Platforms
import cc.xdan.frontend.ui.components.ConnectedSegmentGroup
import cc.xdan.frontend.ui.components.CoverArt
import cc.xdan.frontend.ui.components.ExpressiveShapeBadge
import cc.xdan.frontend.ui.components.SegmentOption
import cc.xdan.frontend.ui.components.focusEmphasis
import cc.xdan.frontend.ui.components.formatAgo
import cc.xdan.frontend.ui.components.formatPlayTime
import cc.xdan.frontend.ui.components.pressBounce
import cc.xdan.frontend.ui.theme.ExpressiveShapes
import cc.xdan.frontend.ui.theme.FrontendEmphasizedType
import cc.xdan.frontend.ui.theme.FrontendMotion
import cc.xdan.frontend.ui.theme.FrontendShapes
import cc.xdan.frontend.ui.theme.LocalMotionFeel

/**
 * Expressive Hero Banner for Library view:
 * - Playtime & library stats with tabular numerals (`tnum`) and decorative M3E shape badges
 * - Quick-resume strip for recently played games with one-click Launch pill CTA
 */
@Composable
fun LibraryHeroBanner(
    stats: LibraryStats,
    onSelect: (Game) -> Unit,
    onPlay: (Game) -> Unit,
    onSurpriseMe: ((SurprisePool) -> Unit)? = null,
    surprisePick: Game? = null,
    surprisePool: SurprisePool = SurprisePool.CURRENT,
    onSurprisePoolChange: ((SurprisePool) -> Unit)? = null,
    onDismissSurprise: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val cs = MaterialTheme.colorScheme
    val feel = LocalMotionFeel.current
    val outer = FrontendShapes.CornerExtraLarge // 28.dp
    val pad = 16.dp
    val inner = FrontendShapes.nestedRadius(outer, pad) // 12.dp -> optical nested radius
    val playTimeLabel = if (stats.totalPlayTimeSeconds == 0L) "0h" else formatPlayTime(stats.totalPlayTimeSeconds)

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(outer),
        color = cs.surfaceContainerLow,
    ) {
        Box(
            Modifier.fillMaxWidth().background(
                Brush.horizontalGradient(
                    0f to cs.primaryContainer.copy(alpha = 0.28f),
                    0.55f to cs.surfaceContainerLow,
                    1f to cs.tertiaryContainer.copy(alpha = 0.24f),
                )
            )
        ) {
            Column(Modifier.padding(pad), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    HeroStatTile(
                        value = stats.totalGames.toString(),
                        label = "Games",
                        icon = Icons.Outlined.SportsEsports,
                        shape = ExpressiveShapes.Cookie7,
                        containerColor = cs.primaryContainer,
                        contentColor = cs.onPrimaryContainer,
                        tileRadius = inner,
                        modifier = Modifier.weight(1f),
                    )
                    HeroStatTile(
                        value = stats.platformCount.toString(),
                        label = "Systems",
                        icon = Icons.Outlined.Devices,
                        shape = ExpressiveShapes.Clover4,
                        containerColor = cs.secondaryContainer,
                        contentColor = cs.onSecondaryContainer,
                        tileRadius = inner,
                        modifier = Modifier.weight(1f),
                    )
                    HeroStatTile(
                        value = playTimeLabel,
                        label = "Playtime",
                        icon = Icons.Outlined.Schedule,
                        shape = ExpressiveShapes.Sunny,
                        containerColor = cs.tertiaryContainer,
                        contentColor = cs.onTertiaryContainer,
                        tileRadius = inner,
                        modifier = Modifier.weight(1f),
                    )
                    HeroStatTile(
                        value = stats.favoriteCount.toString(),
                        label = "Favourites",
                        icon = Icons.Outlined.Favorite,
                        shape = ExpressiveShapes.Cookie9,
                        containerColor = cs.surfaceContainerHighest,
                        contentColor = cs.primary,
                        tileRadius = inner,
                        modifier = Modifier.weight(1f),
                    )
                }

                if (onSurpriseMe != null) {
                    Row(
                        Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        SurpriseMePillButton(
                            onClick = { onSurpriseMe(surprisePool) },
                            enabled = stats.installedGames > 0,
                        )
                        if (onSurprisePoolChange != null) {
                            ConnectedSegmentGroup(
                                options = remember { SurprisePool.entries.map { SegmentOption(it, it.label) } },
                                selected = surprisePool,
                                onSelect = onSurprisePoolChange,
                                height = 34.dp,
                                compact = true,
                            )
                        }
                        Spacer(Modifier.weight(1f))
                    }
                }

                AnimatedVisibility(
                    visible = surprisePick != null,
                    enter = expandVertically(FrontendMotion.spatial(feel)) + fadeIn(FrontendMotion.effects()),
                    exit = shrinkVertically(FrontendMotion.fastSpatial(feel)) + fadeOut(FrontendMotion.exit()),
                ) {
                    val pick = surprisePick ?: return@AnimatedVisibility
                    SurprisePickHighlightCard(
                        game = pick,
                        onSelect = { onSelect(pick) },
                        onPlay = { onPlay(pick) },
                        onReroll = { onSurpriseMe?.invoke(surprisePool) },
                        onDismiss = onDismissSurprise,
                    )
                }

                AnimatedVisibility(stats.recentlyPlayed.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.padding(start = 4.dp),
                        ) {
                            Icon(Icons.Outlined.History, null, Modifier.size(16.dp), tint = cs.primary)
                            Text("QUICK RESUME", style = FrontendEmphasizedType.eyebrow, color = cs.primary)
                        }
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            contentPadding = PaddingValues(end = 4.dp),
                        ) {
                            items(stats.recentlyPlayed, key = { "qr-${it.id}" }, contentType = { "quick-resume" }) { game ->
                                QuickResumeCard(
                                    game = game,
                                    onSelect = { onSelect(game) },
                                    onPlay = { onPlay(game) },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HeroStatTile(
    value: String,
    label: String,
    icon: ImageVector,
    shape: Shape,
    containerColor: Color,
    contentColor: Color,
    tileRadius: androidx.compose.ui.unit.Dp,
    modifier: Modifier = Modifier,
) {
    val cs = MaterialTheme.colorScheme
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(tileRadius.coerceAtLeast(16.dp)),
        color = cs.surfaceContainerHigh.copy(alpha = 0.72f),
    ) {
        Row(
            Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            ExpressiveShapeBadge(
                icon = icon,
                contentDescription = label,
                shape = shape,
                containerColor = containerColor,
                contentColor = contentColor,
                size = 38.dp,
                iconSize = 19.dp,
            )
            Column(Modifier.weight(1f)) {
                Text(value, style = FrontendEmphasizedType.tabularStat, color = cs.onSurface, maxLines = 1)
                Text(label, style = MaterialTheme.typography.labelMedium, color = cs.onSurfaceVariant, maxLines = 1)
            }
        }
    }
}

@Composable
private fun QuickResumeCard(
    game: Game,
    onSelect: () -> Unit,
    onPlay: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = cs.surfaceContainerHigh,
        modifier = Modifier
            .width(268.dp)
            .pressBounce(interaction = interaction, depth = FrontendMotion.PressedScale)
            .focusEmphasis(hovered, baseCorner = 18.dp, focusedCorner = 22.dp, scale = 1.02f)
            .clickable(interactionSource = interaction, indication = null, onClick = onSelect),
    ) {
        Row(
            Modifier.padding(8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            CoverArt(
                game,
                Modifier.size(44.dp, 58.dp).clip(RoundedCornerShape(10.dp)),
                maxDim = 160,
            )
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    game.title,
                    style = MaterialTheme.typography.titleSmallEmphasized,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    listOfNotNull(
                        Platforms.get(game.platformId).shortName,
                        formatAgo(game.lastPlayed),
                    ).joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall,
                    color = cs.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (game.playTimeSeconds > 0) {
                    Text(
                        formatPlayTime(game.playTimeSeconds),
                        style = FrontendEmphasizedType.tabularLabel,
                        color = cs.tertiary,
                        maxLines = 1,
                    )
                }
            }
            val playInteraction = remember { MutableInteractionSource() }
            Surface(
                onClick = onPlay,
                shape = CircleShape,
                color = cs.primary,
                contentColor = cs.onPrimary,
                interactionSource = playInteraction,
                modifier = Modifier.size(36.dp).pressBounce(interaction = playInteraction, depth = 0.9f),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(Icons.Filled.PlayArrow, "Play ${game.title}", Modifier.size(20.dp))
                }
            }
        }
    }
}

/** Springy highlight card shown after "Surprise Me!" selects a game, allowing instant launch or reroll. */
@Composable
fun SurprisePickHighlightCard(
    game: Game,
    onSelect: () -> Unit,
    onPlay: () -> Unit,
    onReroll: (() -> Unit)? = null,
    onDismiss: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val cs = MaterialTheme.colorScheme
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .border(1.5.dp, cs.primary.copy(alpha = 0.45f), RoundedCornerShape(20.dp)),
        shape = RoundedCornerShape(20.dp),
        color = cs.primaryContainer.copy(alpha = 0.45f),
    ) {
        Row(
            Modifier.clickable(onClick = onSelect).padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            CoverArt(game, Modifier.size(44.dp, 58.dp).clip(RoundedCornerShape(10.dp)), maxDim = 160)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Outlined.AutoAwesome, null, Modifier.size(14.dp), tint = cs.primary)
                    Text("SURPRISE PICK", style = FrontendEmphasizedType.eyebrow, color = cs.primary)
                }
                Text(
                    game.title,
                    style = MaterialTheme.typography.titleMediumEmphasized,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    listOfNotNull(
                        Platforms.get(game.platformId).name,
                        game.meta.releaseYear?.toString(),
                        if (game.playTimeSeconds > 0) formatPlayTime(game.playTimeSeconds) else "Unplayed",
                    ).joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall,
                    color = cs.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (onReroll != null) {
                ButtonDefaults.shapes()
                AssistChip(
                    onClick = onReroll,
                    label = { Text("Reroll") },
                    shape = RoundedCornerShape(20.dp),
                )
            }
            Button(
                shapes = ButtonDefaults.shapes(),
                onClick = onPlay,
            ) {
                Icon(Icons.Filled.PlayArrow, null, Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Play now")
            }
            if (onDismiss != null) {
                IconButton(shapes = IconButtonDefaults.shapes(), onClick = onDismiss) {
                    Icon(Icons.Outlined.Close, "Dismiss pick")
                }
            }
        }
    }
}

/**
 * Connected quick-filter strip + custom collection chips + tag filter pills above the game grid/table.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun QuickFilterBar(
    activeFilter: QuickFilter,
    onFilterChange: (QuickFilter) -> Unit,
    tags: List<Pair<String, Int>>,
    activeTag: String?,
    onTagChange: (String?) -> Unit,
    collections: List<CustomCollection> = emptyList(),
    activeCollectionId: String? = null,
    collectionCounts: Map<String, Int> = emptyMap(),
    onCollectionChange: ((String?) -> Unit)? = null,
    onNewCollection: (() -> Unit)? = null,
    onEditCollection: ((CustomCollection) -> Unit)? = null,
    onSurpriseMe: (() -> Unit)? = null,
    surpriseEnabled: Boolean = true,
    modifier: Modifier = Modifier,
) {
    val cs = MaterialTheme.colorScheme
    val options = remember {
        QuickFilter.entries.map { SegmentOption(it, it.label) }
    }
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            ConnectedSegmentGroup(
                options = options,
                selected = activeFilter,
                onSelect = onFilterChange,
                height = 34.dp,
                compact = true,
            )
            if (onSurpriseMe != null) {
                SurpriseMePillButton(
                    onClick = onSurpriseMe,
                    enabled = surpriseEnabled,
                    compact = true,
                )
            }
            if (tags.isNotEmpty()) {
                Spacer(Modifier.width(4.dp))
                tags.take(8).forEach { (tag, count) ->
                    val selected = activeTag.equals(tag, ignoreCase = true)
                    FilterChip(
                        selected = selected,
                        onClick = { onTagChange(if (selected) null else tag) },
                        label = {
                            Text(
                                "$tag · $count",
                                style = FrontendEmphasizedType.tabularLabel,
                            )
                        },
                        leadingIcon = { Icon(Icons.Outlined.Tag, null, Modifier.size(16.dp)) },
                        shape = RoundedCornerShape(if (selected) 20.dp else 12.dp),
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = cs.tertiaryContainer,
                            selectedLabelColor = cs.onTertiaryContainer,
                            selectedLeadingIconColor = cs.onTertiaryContainer,
                        ),
                    )
                }
            }
        }

        if (collections.isNotEmpty() || onNewCollection != null) {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                collections.forEach { col ->
                    val selected = activeCollectionId == col.id
                    val count = collectionCounts[col.id] ?: col.gameIds.size
                    CollectionFilterChip(
                        collection = col,
                        selected = selected,
                        count = count,
                        onClick = { onCollectionChange?.invoke(if (selected) null else col.id) },
                        trailingIcon = if (selected && onEditCollection != null) {
                            {
                                Icon(
                                    Icons.Outlined.Edit,
                                    contentDescription = "Edit ${col.name}",
                                    modifier = Modifier
                                        .size(15.dp)
                                        .clickable { onEditCollection(col) },
                                )
                            }
                        } else null,
                    )
                }
                if (onNewCollection != null) {
                    AssistChip(
                        onClick = onNewCollection,
                        label = { Text("New Collection") },
                        leadingIcon = { Icon(Icons.Outlined.Add, null, Modifier.size(16.dp)) },
                        shape = CircleShape,
                        colors = AssistChipDefaults.assistChipColors(
                            containerColor = cs.secondaryContainer.copy(alpha = 0.72f),
                            labelColor = cs.onSecondaryContainer,
                            leadingIconContentColor = cs.onSecondaryContainer,
                        ),
                    )
                }
            }
        }
    }
}
