@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package cc.xdan.frontend.ui.library

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Sort
import androidx.compose.material.icons.outlined.Favorite
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material3.Badge
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.PlainTooltip
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TooltipAnchorPosition
import androidx.compose.material3.TooltipBox
import androidx.compose.material3.TooltipDefaults
import androidx.compose.material3.rememberTooltipState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerKeyboardModifiers
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import cc.xdan.frontend.model.Game
import cc.xdan.frontend.model.GameKind
import cc.xdan.frontend.model.Platforms
import cc.xdan.frontend.model.SortOrder
import cc.xdan.frontend.ui.brand.BrandLoader
import cc.xdan.frontend.ui.components.CoverArt
import cc.xdan.frontend.ui.components.focusEmphasis
import cc.xdan.frontend.ui.components.formatAgo
import cc.xdan.frontend.ui.components.formatPlayTime
import cc.xdan.frontend.ui.components.pressBounce
import cc.xdan.frontend.ui.components.seasonalSnowCap
import cc.xdan.frontend.ui.theme.ExpressiveShapes
import cc.xdan.frontend.ui.theme.FlexRecipes
import cc.xdan.frontend.ui.theme.FrontendEmphasizedType
import cc.xdan.frontend.ui.theme.FrontendMotion
import cc.xdan.frontend.ui.theme.reactive

@Composable
internal fun SidebarItem(
    c: Collection,
    icon: ImageVector,
    count: Int,
    current: Collection?,
    onClick: (Collection) -> Unit,
) {
    val selected = c.key == current?.key
    NavigationDrawerItem(
        label = {
            Text(
                c.label,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.labelLarge.reactive(selected) { copy(wght = 700f, rond = 100f) },
            )
        },
        icon = { Icon(icon, null) },
        badge = { Text(count.toString(), style = FrontendEmphasizedType.tabularLabel) },
        selected = selected,
        onClick = { onClick(c) },
        modifier = Modifier.height(46.dp),
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun Tip(text: String, content: @Composable () -> Unit) {
    TooltipBox(
        TooltipDefaults.rememberTooltipPositionProvider(TooltipAnchorPosition.Below),
        tooltip = { PlainTooltip { Text(text) } },
        state = rememberTooltipState(),
    ) { content() }
}

@Composable
internal fun SortMenu(order: SortOrder, desc: Boolean, onChange: (SortOrder, Boolean) -> Unit) {
    var open by remember { mutableStateOf(false) }
    var shed by remember { mutableIntStateOf(0) }
    Box {
        FilledTonalButton(
            shapes = ButtonDefaults.shapes(),
            onClick = { shed++; open = true },
            modifier = Modifier.seasonalSnowCap(cornerInset = 14.dp, maxHeight = 4.2.dp, shedVersion = shed, seedBias = 7),
        ) {
            Icon(Icons.AutoMirrored.Outlined.Sort, null)
            Spacer(Modifier.width(8.dp))
            Text(order.label + if (desc) " ↓" else "")
        }
        DropdownMenu(open, { open = false }) {
            SortOrder.entries.forEach { o ->
                DropdownMenuItem(
                    text = { Text(o.label) },
                    onClick = { onChange(o, if (o == order) !desc else false); open = false },
                    trailingIcon = { if (o == order) Text(if (desc) "↓" else "↑", style = FrontendEmphasizedType.tabularLabel) },
                )
            }
        }
    }
}

private val PlayTimeBadgeShape = RoundedCornerShape(12.dp)

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun GameCard(
    g: Game,
    selected: Boolean,
    onClick: (PointerKeyboardModifiers?) -> Unit,
    onDoubleClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val windowInfo = LocalWindowInfo.current
    val cs = MaterialTheme.colorScheme
    var cardShed by remember { mutableIntStateOf(0) }
    Column(modifier.hoverable(interaction)) {
        Box(
            Modifier.fillMaxWidth().aspectRatio(2f / 3f)
                .pressBounce(interaction = interaction, depth = 0.94f)
                .focusEmphasis(hovered || selected, baseCorner = 16.dp, focusedCorner = 28.dp, scale = if (selected) 1.0f else 1.04f)
                .seasonalSnowCap(cornerInset = 14.dp, maxHeight = 3.8.dp, shedVersion = cardShed, seedBias = g.id.hashCode(), catchChance = 0.42f)
                .combinedClickable(
                    interactionSource = interaction,
                    indication = null,
                    onClick = { cardShed++; onClick(windowInfo.keyboardModifiers) },
                    onDoubleClick = { cardShed++; onDoubleClick() },
                ),
        ) {
            CoverArt(g, Modifier.fillMaxSize())
            if (g.favorite) {
                Box(
                    Modifier.align(Alignment.TopEnd).padding(8.dp).size(28.dp)
                        .clip(ExpressiveShapes.Cookie9)
                        .background(cs.primaryContainer.copy(alpha = 0.92f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Outlined.Favorite, "Favourite", Modifier.size(15.dp), tint = cs.onPrimaryContainer)
                }
            }
            if (g.kind == GameKind.PORT) {
                Badge(Modifier.align(Alignment.TopStart).padding(8.dp), containerColor = cs.tertiary) {
                    Text("PORT")
                }
            }
            if (g.playTimeSeconds > 0 && (hovered || selected)) {
                Surface(
                    shape = PlayTimeBadgeShape,
                    color = cs.inverseSurface.copy(alpha = 0.88f),
                    modifier = Modifier.align(Alignment.BottomStart).padding(8.dp),
                ) {
                    Text(
                        formatPlayTime(g.playTimeSeconds),
                        style = FrontendEmphasizedType.tabularLabel,
                        color = cs.inverseOnSurface,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                    )
                }
            }
        }
        Text(
            g.title,
            style = MaterialTheme.typography.titleSmall.reactive(hovered || selected, FlexRecipes.hover),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 8.dp),
        )
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                Platforms.get(g.platformId).shortName,
                style = MaterialTheme.typography.bodySmall,
                color = cs.onSurfaceVariant,
                maxLines = 1,
            )
            g.meta.releaseYear?.let { year ->
                Text(
                    "· $year",
                    style = FrontendEmphasizedType.tabularLabel.copy(fontSize = MaterialTheme.typography.bodySmall.fontSize),
                    color = cs.outline,
                    maxLines = 1,
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun GameTable(
    games: List<Game>,
    selectedId: String?,
    multi: List<String>,
    onSelect: (Game, PointerKeyboardModifiers?) -> Unit,
    onPlay: (Game) -> Unit,
    header: (@Composable () -> Unit)? = null,
) {
    val windowInfo = LocalWindowInfo.current
    val cs = MaterialTheme.colorScheme
    LazyColumn(contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 96.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        if (header != null) {
            item(key = "hero-header", contentType = "header") {
                Box(Modifier.padding(horizontal = 8.dp, vertical = 8.dp)) { header() }
            }
        }
        items(games, key = { it.id }, contentType = { "game-row" }) { g ->
            val sel = g.id == selectedId || g.id in multi
            val bg by animateFloatAsState(if (sel) 1f else 0f, FrontendMotion.effects())
            Row(
                Modifier.fillMaxWidth().animateItem().clip(RoundedCornerShape(16.dp))
                    .background(cs.secondaryContainer.copy(alpha = bg))
                    .combinedClickable(
                        onClick = { onSelect(g, windowInfo.keyboardModifiers) },
                        onDoubleClick = { onPlay(g) },
                    )
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                CoverArt(g, Modifier.size(40.dp, 56.dp).clip(RoundedCornerShape(10.dp)), maxDim = 120)
                Column(Modifier.weight(1f)) {
                    Text(g.title, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    val subtitle = (listOfNotNull(g.meta.releaseYear?.toString(), g.meta.developer) + g.tags.take(2).map { "#$it" })
                        .joinToString(" · ")
                    if (subtitle.isNotEmpty()) {
                        Text(subtitle, style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                Text(Platforms.get(g.platformId).shortName, Modifier.width(90.dp), style = MaterialTheme.typography.bodyMedium)
                Text(formatAgo(g.lastPlayed), Modifier.width(120.dp), style = FrontendEmphasizedType.tabularLabel, color = cs.onSurfaceVariant)
                Text(formatPlayTime(g.playTimeSeconds), Modifier.width(110.dp), style = FrontendEmphasizedType.tabularLabel, color = cs.onSurfaceVariant)
                Icon(
                    if (g.favorite) Icons.Outlined.Favorite else Icons.Outlined.FavoriteBorder,
                    null,
                    tint = if (g.favorite) cs.primary else cs.outlineVariant,
                )
            }
        }
    }
}

@Composable
internal fun EmptyState(libraryEmpty: Boolean, searching: Boolean, onSettings: () -> Unit, onAddPort: () -> Unit) {
    Column(Modifier.fillMaxSize().padding(48.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        BrandLoader(Modifier.size(160.dp), intervalMillis = 2600)
        Spacer(Modifier.height(24.dp))
        Text(
            when {
                searching -> "No matches"
                libraryEmpty -> "Your library is empty"
                else -> "Nothing here yet"
            },
            style = MaterialTheme.typography.headlineSmallEmphasized,
        )
        Text(
            if (libraryEmpty) "Add a game folder, import Steam, or add a recompiled/decompiled port."
            else "Try another collection, quick filter, or search.",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 8.dp),
        )
        if (libraryEmpty) {
            Row(Modifier.padding(top = 24.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                FilledTonalButton(shapes = ButtonDefaults.shapes(), onClick = onSettings, modifier = Modifier.seasonalSnowCap(seedBias = 21)) { Text("Add game folders") }
                TextButton(shapes = ButtonDefaults.shapes(), onClick = onAddPort) { Text("Add a port") }
            }
        }
    }
}
