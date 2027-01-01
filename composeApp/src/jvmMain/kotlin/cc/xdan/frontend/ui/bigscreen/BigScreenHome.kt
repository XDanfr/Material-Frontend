@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package cc.xdan.frontend.ui.bigscreen

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.graphics.painter.ColorPainter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import cc.xdan.frontend.model.CustomCollection
import cc.xdan.frontend.model.Game
import cc.xdan.frontend.model.GameKind
import cc.xdan.frontend.model.Platforms
import cc.xdan.frontend.model.SpotlightMode
import cc.xdan.frontend.ui.brand.BrandLoader
import cc.xdan.frontend.ui.components.CoverArt
import cc.xdan.frontend.ui.components.ExpressiveShapeBadge
import cc.xdan.frontend.ui.components.LocalPressPulse
import cc.xdan.frontend.ui.components.PlacedLogo
import cc.xdan.frontend.ui.components.focusEmphasis
import cc.xdan.frontend.ui.components.formatAgo
import cc.xdan.frontend.ui.components.formatPlayTime
import cc.xdan.frontend.ui.components.heroBlur
import cc.xdan.frontend.ui.components.pressBounce
import cc.xdan.frontend.ui.components.rememberHeroArt
import cc.xdan.frontend.ui.components.rememberImage
import cc.xdan.frontend.ui.components.rememberLogoPin
import cc.xdan.frontend.ui.components.seasonalSnowCap
import cc.xdan.frontend.ui.library.SurpriseMePillButton
import cc.xdan.frontend.ui.library.collectionIcon
import cc.xdan.frontend.ui.library.rememberCollectionScheme
import cc.xdan.frontend.ui.theme.ExpressiveShapes
import cc.xdan.frontend.ui.theme.LocalApp
import cc.xdan.frontend.ui.theme.flex
import cc.xdan.frontend.ui.theme.reactive
import java.time.LocalTime
import kotlin.math.abs
import kotlin.random.Random

private val ClearPainter = ColorPainter(Color.Transparent)
private val ShelfCardScrimBrush = Brush.verticalGradient(0.5f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.7f))
private val SpotlightShape = RoundedCornerShape(28.dp)
private val SpotlightScrimBrush = Brush.verticalGradient(0.45f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.75f))

@Immutable
data class Shelf(
    val title: String,
    val games: List<Game>,
    val colorArgb: Long? = null,
    val iconName: String? = null,
)

fun buildShelves(games: List<Game>, collections: List<CustomCollection> = emptyList()): List<Shelf> {
    val visible = games.filter { !it.hidden && it.installed } // Home is what you can play now; Library shows everything
    val out = ArrayList<Shelf>()
    visible.filter { it.lastPlayed != null }.sortedByDescending { it.lastPlayed }.take(15).takeIf { it.isNotEmpty() }?.let { out += Shelf("Continue playing", it) }
    visible.filter { it.favorite }.sortedBy { it.sortKey }.takeIf { it.isNotEmpty() }?.let { out += Shelf("Favourites", it) }
    collections.forEach { col ->
        val colGames = visible.filter { it.id in col.gameIds }.sortedBy { it.sortKey }
        if (colGames.isNotEmpty()) {
            out += Shelf(col.name, colGames, colorArgb = col.colorArgb, iconName = col.iconName)
        }
    }
    visible.filter { it.installed }.sortedByDescending { it.addedAt }.take(15).takeIf { it.isNotEmpty() }?.let { out += Shelf("Recently added", it) }
    visible.filter { it.kind == GameKind.PORT }.takeIf { it.isNotEmpty() }?.let { out += Shelf("Ports & recomps", it) }
    visible.groupBy { it.platformId }.toList().sortedByDescending { it.second.size }.forEach { (pid, list) ->
        out += Shelf(Platforms.get(pid).name, list.sortedBy { it.sortKey })
    }
    return out
}

/** Spotlight picks: what you're playing, favourites, then new arrivals — preferring games with wide art. */
internal fun featuredGames(
    games: List<Game>,
    mode: SpotlightMode = SpotlightMode.RECENT,
    chosen: List<String> = emptyList(),
    seed: Long = 0,
    excluded: Set<String> = emptySet(),
): List<Game> {
    val visible = games.filter { !it.hidden && it.installed && it.id !in excluded }
    val recent = visible.filter { it.lastPlayed != null }.sortedByDescending { it.lastPlayed }
    val fallback = (recent + visible.filter { it.favorite } + visible.sortedByDescending { it.addedAt }).distinctBy { it.id }
    val picked = when (mode) {
        SpotlightMode.RECENT -> recent
        SpotlightMode.FAVOURITES -> visible.filter { it.favorite }.sortedBy { it.sortKey }
        SpotlightMode.RANDOM -> visible.shuffled(Random(seed))
        // Chosen titles show even if not installed / no emulator (the user confirmed that when adding).
        SpotlightMode.CHOSEN -> {
            val byId = games.filter { !it.hidden }.associateBy { it.id }
            chosen.mapNotNull { byId[it] }
        }
    }
    if (mode == SpotlightMode.CHOSEN && picked.isNotEmpty()) return picked
    val ordered = picked.ifEmpty { fallback }
    val wide = ordered.filter { it.assets.hero != null || it.assets.screenshot != null }
    return (wide.ifEmpty { ordered }).take(8)
}

@Composable
internal fun Greeting(modifier: Modifier = Modifier) {
    val app = LocalApp.current
    val s by app.settings.state.collectAsState()
    // New line each hour; stable within it.
    val hour = LocalTime.now().hour
    val seed = remember(hour) { System.currentTimeMillis() / 3_600_000 }
    val text = Greetings.line(Greetings.forHour(hour, seed), if (s.greetingName) s.userName.ifBlank { app.steamName ?: "" } else null)
    Text(text, modifier, style = MaterialTheme.typography.headlineMediumEmphasized, color = MaterialTheme.colorScheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
}

@Composable
internal fun HomeTab(
    shelves: List<Shelf>,
    row: Int,
    cols: Map<Int, Int>,
    focused: Game?,
    featured: List<Game>,
    spotIdx: Int,
    contentFocus: Boolean,
    onSpot: (Int) -> Unit,
    onClick: (Int, Int) -> Unit,
    onSurpriseMe: (() -> Unit)? = null,
) {
    if (shelves.isEmpty()) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(24.dp)) {
                BrandLoader(Modifier.size(180.dp), intervalMillis = 2600)
                Text("Your library is empty — add folders from the Library view.", style = MaterialTheme.typography.headlineSmall)
            }
        }
        return
    }
    Column(Modifier.fillMaxSize()) {
        // Hero info for the focused game
        Box(Modifier.fillMaxWidth().weight(0.42f).padding(horizontal = 56.dp), contentAlignment = Alignment.BottomStart) {
            val motion = MaterialTheme.motionScheme
            // The top area is the spotlight while it has focus, and describes the focused game otherwise.
            AnimatedContent(
                if (row == -1 || !contentFocus) null else focused,
                transitionSpec = {
                    (fadeIn(motion.defaultEffectsSpec()) + slideInVertically(motion.defaultSpatialSpec()) { it / 8 })
                        .togetherWith(fadeOut(motion.fastEffectsSpec()))
                },
                contentKey = { it?.id ?: "spotlight" },
            ) { g ->
                if (g != null) HeroInfo(g)
                else Column {
                    val showGreeting = LocalApp.current.settings.state.collectAsState().value.showGreeting
                    if (showGreeting || onSurpriseMe != null) {
                        Row(
                            Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            if (showGreeting) Greeting(Modifier.weight(1f)) else Spacer(Modifier.weight(1f))
                            if (onSurpriseMe != null) {
                                SurpriseMePillButton(onClick = onSurpriseMe, compact = true)
                            }
                        }
                    }
                    if (featured.isNotEmpty()) Box(Modifier.weight(1f)) { Spotlight(featured, spotIdx, row == -1 && contentFocus, onSpot) }
                }
            }
        }
        val listState = rememberLazyListState()
        LaunchedEffect(row) { listState.animateScrollToItem(row.coerceAtLeast(0)) }
        LazyColumn(Modifier.fillMaxWidth().weight(0.58f), state = listState, contentPadding = PaddingValues(bottom = 120.dp), userScrollEnabled = true) {
            itemsIndexed(shelves, key = { _, s -> s.title }, contentType = { _, _ -> "shelf" }) { r, shelf ->
                val active = r == row
                Column(Modifier.padding(vertical = 8.dp).alpha(if (active || row == -1) 1f else 0.7f)) {
                    Row(
                        Modifier.padding(start = 56.dp, bottom = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        if (shelf.colorArgb != null) {
                            val tonal = rememberCollectionScheme(shelf.colorArgb)
                            ExpressiveShapeBadge(
                                icon = collectionIcon(shelf.iconName ?: "folder"),
                                contentDescription = null,
                                shape = ExpressiveShapes.Cookie9,
                                containerColor = tonal.primaryContainer,
                                contentColor = tonal.onPrimaryContainer,
                                size = 28.dp,
                                iconSize = 15.dp,
                            )
                        }
                        Text(
                            shelf.title,
                            style = MaterialTheme.typography.titleLarge.flex { copy(wdth = 90f, wght = 430f) }.reactive(active) { copy(wght = 720f, wdth = 108f, rond = 100f) },
                        )
                    }
                    val rowState = rememberLazyListState()
                    val col = cols[r] ?: 0
                    LaunchedEffect(col) { rowState.animateScrollToItem((col - 1).coerceAtLeast(0)) }
                    LazyRow(state = rowState, contentPadding = PaddingValues(horizontal = 56.dp, vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                        itemsIndexed(shelf.games, key = { _, g -> g.id }, contentType = { _, _ -> "shelf-card" }) { c, g ->
                            val f = active && c == col
                            ShelfCard(g, active, f) { onClick(r, c) }
                        }
                    }
                }
            }
        }
    }
}

/**
 * A shelf tile. The focused one widens from box art to a 16:9 card with the game's wide art and logo
 * (no wide art → its box art, blurred, behind the logo); moving on shrinks it back as the next one opens.
 */
@Composable
private fun ShelfCard(g: Game, rowActive: Boolean, focused: Boolean, onClick: () -> Unit) {
    val motion = MaterialTheme.motionScheme
    val (wideArt, wideNeedsBlur) = rememberHeroArt(g)
    val expand = focused
    val h = if (rowActive) 252.dp else 198.dp
    val w by animateDpAsState(if (expand) h * 16f / 9f else h * 2f / 3f, motion.defaultSpatialSpec())
    val wideAlpha by animateFloatAsState(if (expand) 1f else 0f, motion.defaultEffectsSpec())
    Box(
        Modifier.width(w).height(h).pressBounce(LocalPressPulse.current, focused)
            .focusEmphasis(focused, baseCorner = 16.dp, focusedCorner = 28.dp, scale = if (expand) 1.02f else 1.1f)
            .seasonalSnowCap(
                cornerInset = if (expand) 20.dp else 14.dp,
                maxHeight = 4.0.dp,
                shedVersion = if (focused) LocalPressPulse.current else 0,
                seedBias = g.id.hashCode(),
                catchChance = 0.42f,
            )
            .clickable(onClick = onClick),
    ) {
        // Box art stays underneath (cropped) so the change never shows an empty frame.
        // The wide layer is always in the tree (only its images/alpha change): adding and removing
        // nodes inside a scrolling row while it resizes trips a Compose layout crash.
        CoverArt(g, Modifier.fillMaxSize())
        val loadWide = expand || wideAlpha > 0f
        val hero by rememberImage(if (loadWide) wideArt ?: g.assets.cover else null, if (wideArt != null) 1280 else 400)
        val logo by rememberImage(if (loadWide) g.assets.logo else null, 600)
        Box(
            Modifier.fillMaxSize()
                .graphicsLayer { alpha = wideAlpha }
                .background(MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = if (loadWide) 1f else 0f)),
        ) {
            Image(
                hero?.let { BitmapPainter(it) } ?: ClearPainter,
                g.title,
                Modifier.fillMaxSize().heroBlur(wideArt == null || wideNeedsBlur),
                contentScale = ContentScale.Crop,
            )
            Box(Modifier.fillMaxSize().background(ShelfCardScrimBrush))
            PlacedLogo(logo, g.title, rememberLogoPin(g), g.effectiveLogoWidth(), Modifier.padding(20.dp))
        }
    }
}

@Composable
private fun HeroInfo(g: Game) {
    val logo by rememberImage(g.assets.logo, 800)
    Column(Modifier.widthIn(max = 720.dp).padding(bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        val l = logo
        if (l != null) Image(l, g.title, Modifier.heightIn(max = 120.dp).widthIn(max = 480.dp), contentScale = ContentScale.Fit, alignment = Alignment.BottomStart)
        else {
            // The title "inflates" as a game gains focus: thin & condensed → heavy, wide and round.
            var entered by remember(g.id) { mutableStateOf(false) }
            LaunchedEffect(g.id) { entered = true }
            Text(
                g.title,
                style = MaterialTheme.typography.displayMedium.flex { copy(wght = 260f, wdth = 82f, rond = 0f, opsz = 144f) }
                    .reactive(entered) { copy(wght = 760f, wdth = 104f, rond = 100f) },
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Text(
            listOfNotNull(
                Platforms.get(g.platformId).name,
                g.meta.releaseYear?.toString(),
                g.meta.genres.firstOrNull(),
                formatPlayTime(g.playTimeSeconds).takeIf { g.playTimeSeconds > 0 },
            ).joinToString("  ·  "),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        g.meta.description?.let { Text(it, style = MaterialTheme.typography.bodyLarge, maxLines = 3, overflow = TextOverflow.Ellipsis) }
    }
}

/**
 * Featured games in an M3 center-aligned hero carousel: one large item with smaller previews either
 * side (28dp corners, 8dp spacing per the spec). The controller moves it one item at a time.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalMaterial3Api::class)
@Composable
private fun Spotlight(games: List<Game>, index: Int, focused: Boolean, onPick: (Int) -> Unit) {
    // One spring drives both scroll and widths, so they can't disagree mid-move.
    val pos by animateFloatAsState(index.toFloat(), spring(1f, 300f))
    BoxWithConstraints(Modifier.fillMaxSize().padding(top = 8.dp, bottom = 16.dp).clipToBounds()) {
        val wide = maxWidth * 0.62f
        val slim = maxWidth * 0.17f
        val gap = 8.dp
        fun widthOf(i: Int) = slim + (wide - slim) * (1f - abs(i - pos)).coerceIn(0f, 1f)
        // Left edge of item i, minus left edge of the (fractional) current item.
        fun left(i: Int): Dp {
            var x = 0.dp
            for (j in 0 until i) x += widthOf(j) + gap
            val k = pos.toInt()
            var base = 0.dp
            for (j in 0 until k) base += widthOf(j) + gap
            return x - (base + (widthOf(k) + gap) * (pos - k))
        }
        for (i in games.indices) {
            val x = left(i)
            val w = widthOf(i)
            key(games[i].id) {
                Box(Modifier.offset(x = x).width(w).fillMaxHeight()) {
                    val g = games[i]
                    val (heroPath, heroNeedsBlur) = rememberHeroArt(g)
                    val art by rememberImage(heroPath ?: g.assets.cover, 1600)
                    val logo by rememberImage(g.assets.logo, 600)
                    val current = i == index
                    Box(
                        Modifier.fillMaxSize().clip(SpotlightShape)
                            .then(if (current && focused) Modifier.border(3.dp, MaterialTheme.colorScheme.primary, SpotlightShape) else Modifier)
                            .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                            .clickable { onPick(i) },
                    ) {
                        art?.let { Image(it, g.title, Modifier.fillMaxSize().heroBlur(heroNeedsBlur || heroPath == null), contentScale = ContentScale.Crop) }
                        Box(Modifier.fillMaxSize().background(SpotlightScrimBrush))
                        val pin = rememberLogoPin(g)
                        AnimatedVisibility(current, Modifier.fillMaxSize(), enter = fadeIn(), exit = fadeOut()) {
                            Box(Modifier.fillMaxSize()) {
                                // Logo at its anchor; the bottom row sits above the info line.
                                PlacedLogo(
                                    logo,
                                    g.title,
                                    pin,
                                    g.effectiveLogoWidth(),
                                    Modifier.padding(start = 28.dp, end = 28.dp, top = 28.dp, bottom = if (pin.row == 2) 60.dp else 28.dp),
                                    titleStyle = MaterialTheme.typography.headlineMediumEmphasized,
                                )
                                Column(Modifier.align(Alignment.BottomStart).padding(28.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(
                                        listOfNotNull(
                                            Platforms.get(g.platformId).name,
                                            g.lastPlayed?.let { "Played ${formatAgo(it).lowercase()}" } ?: if (g.favorite) "Favourite" else "New",
                                        ).joinToString("  ·  "),
                                        style = MaterialTheme.typography.titleSmall,
                                        color = Color.White.copy(alpha = 0.85f),
                                        maxLines = 1,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
