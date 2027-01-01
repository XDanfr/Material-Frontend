@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package cc.xdan.frontend.ui.bigscreen

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import cc.xdan.frontend.input.Pad
import cc.xdan.frontend.model.CustomCollection
import cc.xdan.frontend.model.Game
import cc.xdan.frontend.model.Platforms
import cc.xdan.frontend.ui.components.ButtonGlyph
import cc.xdan.frontend.ui.components.CoverArt
import cc.xdan.frontend.ui.components.ExpressiveShapeBadge
import cc.xdan.frontend.ui.components.LocalPressPulse
import cc.xdan.frontend.ui.components.focusEmphasis
import cc.xdan.frontend.ui.components.pressBounce
import cc.xdan.frontend.ui.components.seasonalSnowCap
import cc.xdan.frontend.ui.library.CollectionFilterChip
import cc.xdan.frontend.ui.library.collectionIcon
import cc.xdan.frontend.ui.library.rememberCollectionScheme
import cc.xdan.frontend.ui.theme.ExpressiveShapes
import cc.xdan.frontend.ui.theme.FrontendEmphasizedType
import cc.xdan.frontend.ui.theme.LocalApp

internal const val BIGSCREEN_HIDDEN_KEY = "__hidden"
internal const val BIGSCREEN_COLLECTION_PREFIX = "__col:"
private val FilterChipSelectedShape = RoundedCornerShape(20.dp)
private val FilterChipShape = RoundedCornerShape(12.dp)

@Composable
internal fun LibraryTab(
    platforms: List<String?>,
    platformIdx: Int,
    games: List<Game>,
    index: Int,
    active: Boolean,
    onCols: (Int) -> Unit,
    onClick: (Int) -> Unit,
    collections: List<CustomCollection> = emptyList(),
    collectionCounts: Map<String, Int> = emptyMap(),
    onSelectFilterIdx: ((Int) -> Unit)? = null,
) {
    val family by LocalApp.current.controllers.activeFamily.collectAsState()
    val currentKey = platforms.getOrNull(platformIdx)
    val activeCollection = if (currentKey != null && currentKey.startsWith(BIGSCREEN_COLLECTION_PREFIX)) {
        val colId = currentKey.removePrefix(BIGSCREEN_COLLECTION_PREFIX)
        collections.firstOrNull { it.id == colId }
    } else null

    Column(Modifier.fillMaxSize().padding(horizontal = 48.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.padding(bottom = if (collections.isNotEmpty()) 10.dp else 16.dp),
        ) {
            ButtonGlyph(Pad.LT, family)
            if (activeCollection != null) {
                val tonal = rememberCollectionScheme(activeCollection.colorArgb)
                ExpressiveShapeBadge(
                    icon = collectionIcon(activeCollection.iconName),
                    contentDescription = null,
                    shape = ExpressiveShapes.Cookie9,
                    containerColor = tonal.primaryContainer,
                    contentColor = tonal.onPrimaryContainer,
                    size = 32.dp,
                    iconSize = 17.dp,
                )
            }
            Text(
                when {
                    activeCollection != null -> activeCollection.name
                    currentKey == BIGSCREEN_HIDDEN_KEY -> "Hidden games"
                    currentKey != null -> Platforms.get(currentKey).name
                    else -> "All systems"
                },
                style = MaterialTheme.typography.headlineMediumEmphasized,
            )
            ButtonGlyph(Pad.RT, family)
            Text("${games.size} games", style = FrontendEmphasizedType.tabularLabel, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }

        if (collections.isNotEmpty()) {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(bottom = 14.dp),
            ) {
                item(key = "all-systems-pill") {
                    val isAll = currentKey == null
                    FilterChip(
                        selected = isAll,
                        onClick = { onSelectFilterIdx?.invoke(0) },
                        label = { Text("All systems", style = FrontendEmphasizedType.tabularLabel) },
                        shape = if (isAll) FilterChipSelectedShape else FilterChipShape,
                    )
                }
                items(collections, key = { it.id }) { col ->
                    val targetIdx = platforms.indexOf("$BIGSCREEN_COLLECTION_PREFIX${col.id}")
                    val selected = activeCollection?.id == col.id
                    CollectionFilterChip(
                        collection = col,
                        selected = selected,
                        count = collectionCounts[col.id] ?: col.gameIds.size,
                        onClick = {
                            if (targetIdx >= 0) {
                                onSelectFilterIdx?.invoke(if (selected) 0 else targetIdx)
                            }
                        },
                    )
                }
            }
        }
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val n = (maxWidth / 180.dp).toInt().coerceAtLeast(3)
            LaunchedEffect(n) { onCols(n) }
            val state = rememberLazyGridState()
            LaunchedEffect(index) { state.animateScrollToItem(index) }
            LazyVerticalGrid(
                GridCells.Fixed(n),
                state = state,
                contentPadding = PaddingValues(top = 12.dp, bottom = 140.dp),
                horizontalArrangement = Arrangement.spacedBy(20.dp),
                verticalArrangement = Arrangement.spacedBy(24.dp),
            ) {
                itemsIndexed(games, key = { _, g -> g.id }, contentType = { _, _ -> "grid-cover" }) { i, g ->
                    val isFocused = active && i == index
                    Box(
                        Modifier.aspectRatio(2f / 3f)
                            .pressBounce(LocalPressPulse.current, isFocused)
                            .focusEmphasis(isFocused, 16.dp, 28.dp, 1.08f)
                            .seasonalSnowCap(
                                cornerInset = 14.dp,
                                maxHeight = 3.8.dp,
                                shedVersion = if (isFocused) LocalPressPulse.current else 0,
                                seedBias = g.id.hashCode(),
                                catchChance = 0.42f,
                            )
                            .clickable { onClick(i) },
                    ) {
                        CoverArt(g, Modifier.fillMaxSize())
                    }
                }
            }
        }
    }
}
