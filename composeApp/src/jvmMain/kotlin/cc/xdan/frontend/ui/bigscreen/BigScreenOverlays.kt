@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package cc.xdan.frontend.ui.bigscreen

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.Image
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import cc.xdan.frontend.AppController
import cc.xdan.frontend.emulators.Launchers
import cc.xdan.frontend.emulators.launchLabel
import cc.xdan.frontend.input.ControllerFamily
import cc.xdan.frontend.input.Nav
import cc.xdan.frontend.input.Pad
import cc.xdan.frontend.model.Game
import cc.xdan.frontend.model.LogoPin
import cc.xdan.frontend.model.Platforms
import cc.xdan.frontend.model.Settings
import cc.xdan.frontend.model.SpotlightMode
import cc.xdan.frontend.ui.components.AchievementsStrip
import cc.xdan.frontend.ui.components.ButtonGlyph
import cc.xdan.frontend.ui.components.CoverArt
import cc.xdan.frontend.ui.components.LocalPressPulse
import cc.xdan.frontend.ui.components.PlacedLogo
import cc.xdan.frontend.ui.components.alignment
import cc.xdan.frontend.ui.components.focusEmphasis
import cc.xdan.frontend.ui.components.formatAgo
import cc.xdan.frontend.ui.components.formatPlayTime
import cc.xdan.frontend.ui.components.heroBlur
import cc.xdan.frontend.ui.components.pressBounce
import cc.xdan.frontend.ui.components.rememberHeroArt
import cc.xdan.frontend.ui.components.rememberImage
import cc.xdan.frontend.ui.components.seasonalSnowCap
import cc.xdan.frontend.ui.library.Collection
import cc.xdan.frontend.ui.library.LibraryQuery
import cc.xdan.frontend.ui.theme.FlexRecipes
import cc.xdan.frontend.ui.theme.LocalApp
import cc.xdan.frontend.ui.theme.reactive

/** One overlay at a time, top of the stack receives controller input. */
internal sealed interface Overlay {
    data class Details(val game: Game, val focus: Int = 0) : Overlay
    data class LaunchWith(val game: Game, val focus: Int = 0) : Overlay
    data class Menu(val focus: Int = 0) : Overlay
    /** Hide / rename / remove for one game (plugin actions snapshotted on open). */
    data class Manage(
        val game: Game,
        val focus: Int = 0,
        val armedRemove: Boolean = false,
        val pluginActions: List<cc.xdan.frontend.plugins.ResolvedGameAction> = emptyList(),
    ) : Overlay
    data class Rename(val game: Game) : Overlay
    data object Search : Overlay
    /** Move the logo between the 3×3 presets with the D-pad; LB/RB size it from its anchor. */
    data class LogoEditor(val game: Game, val pin: LogoPin, val width: Float) : Overlay
    /** Exit, switch mode, fullscreen, sleep/restart/shut down; [confirming] asks before restart/shut down. */
    data class Power(val focus: Int = 0, val confirming: AppController.Power? = null) : Overlay
    /** "This title isn't installed. Add anyway?" */
    data class ConfirmSpotlight(val game: Game, val message: String, val focus: Int = 0) : Overlay
}

@Composable
internal fun DetailsOverlay(
    g: Game,
    focus: Int,
    onAction: (Int) -> Unit,
    onBack: () -> Unit,
    onPlay: () -> Unit,
    onLaunchWith: () -> Unit,
    onMore: () -> Unit,
) {
    val app = LocalApp.current
    val settings by app.settings.state.collectAsState()
    val (heroPath, heroNeedsBlur) = rememberHeroArt(g)
    val hero by rememberImage(heroPath, 1920)
    val logo by rememberImage(g.assets.logo, 800)
    val target = remember(g, settings) { Launchers.resolve(g, settings) }
    AnimatedVisibility(true, enter = fadeIn() + scaleIn(initialScale = 0.96f)) {
        Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface)) {
            hero?.let { Image(it, null, Modifier.fillMaxWidth().fillMaxHeight(0.62f).heroBlur(heroNeedsBlur), contentScale = ContentScale.Crop) }
            Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0.25f to Color.Transparent, 0.62f to MaterialTheme.colorScheme.surface)))
            Row(Modifier.fillMaxSize().padding(64.dp), verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(48.dp)) {
                CoverArt(
                    g,
                    Modifier.width(260.dp).aspectRatio(2f / 3f).clip(RoundedCornerShape(28.dp))
                        .seasonalSnowCap(cornerInset = 22.dp, maxHeight = 4.6.dp, seedBias = g.id.hashCode(), catchChance = 0.50f),
                    maxDim = 600,
                )
                Column(Modifier.weight(1f).padding(bottom = 64.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    val l = logo
                    if (l != null) Image(l, g.title, Modifier.heightIn(max = 140.dp).widthIn(max = 560.dp), contentScale = ContentScale.Fit, alignment = Alignment.BottomStart)
                    else Text(g.title, style = MaterialTheme.typography.displayMediumEmphasized)
                    Text(
                        listOfNotNull(
                            Platforms.get(g.platformId).name,
                            g.meta.releaseYear?.toString(),
                            g.meta.developer,
                            g.lastPlayed?.let { "Played ${formatAgo(it).lowercase()}" } ?: "Never played",
                            formatPlayTime(g.playTimeSeconds).takeIf { g.playTimeSeconds > 0 },
                        ).joinToString("  ·  "),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        BigButton(if (g.installed) "Play" else "Install", focus == 0, primary = true) { onAction(0); onPlay() }
                        BigButton("Favourite", focus == 1, suffix = "d", showSuffix = g.favorite, glyph = Pad.WEST) { onAction(1); app.toggleFavorite(g.id) }
                        BigButton("Launch with…", focus == 2) { onAction(2); onLaunchWith() }
                        BigButton("More…", focus == 3) { onAction(3); onMore() }
                    }
                    Text(launchLabel(target), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.tertiary)
                    AchievementsStrip(g, big = true)
                    g.meta.description?.let { Text(it, style = MaterialTheme.typography.bodyLarge, maxLines = 5, overflow = TextOverflow.Ellipsis, modifier = Modifier.widthIn(max = 900.dp)) }
                }
            }
        }
    }
}

@Composable
private fun BigButton(
    label: String,
    focused: Boolean,
    primary: Boolean = false,
    suffix: String? = null,
    showSuffix: Boolean = false,
    glyph: Pad? = null,
    onClick: () -> Unit,
) {
    val scale by animateFloatAsState(if (focused) 1.08f else 1f, MaterialTheme.motionScheme.fastSpatialSpec())
    val corner by animateDpAsState(if (focused) 20.dp else 32.dp, MaterialTheme.motionScheme.fastSpatialSpec())
    val bg = when {
        focused && primary -> MaterialTheme.colorScheme.primary
        focused -> MaterialTheme.colorScheme.secondaryContainer
        else -> MaterialTheme.colorScheme.surfaceContainerHigh
    }
    val fg = when {
        focused && primary -> MaterialTheme.colorScheme.onPrimary
        focused -> MaterialTheme.colorScheme.onSecondaryContainer
        else -> MaterialTheme.colorScheme.onSurface
    }
    val interaction = remember { MutableInteractionSource() }
    var shed by remember { mutableIntStateOf(0) }
    Surface(
        onClick = { shed++; onClick() },
        shape = RoundedCornerShape(corner),
        color = bg,
        interactionSource = interaction,
        modifier = Modifier.height(64.dp).graphicsLayer { scaleX = scale; scaleY = scale }
            .pressBounce(LocalPressPulse.current, focused, interaction)
            .seasonalSnowCap(cornerInset = corner * 0.7f, maxHeight = 5.2.dp, shedVersion = shed, seedBias = label.hashCode()),
    ) {
        val style = MaterialTheme.typography.titleLarge.reactive(focused) { copy(wght = 760f, wdth = 112f, rond = 100f) }
        // The button widens with a spring while an optional suffix (e.g. the "d" of "Favourited") slides in.
        Row(
            Modifier.animateContentSize(MaterialTheme.motionScheme.defaultSpatialSpec()).padding(horizontal = 32.dp).fillMaxHeight(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (glyph != null) {
                ButtonGlyph(glyph, LocalApp.current.controllers.activeFamily.collectAsState().value)
                Spacer(Modifier.width(12.dp))
            }
            Text(label, style = style, color = fg)
            if (suffix != null) {
                AnimatedVisibility(
                    showSuffix,
                    enter = expandHorizontally(MaterialTheme.motionScheme.defaultSpatialSpec(), expandFrom = Alignment.Start) +
                        slideInHorizontally(MaterialTheme.motionScheme.defaultSpatialSpec()) { -it } + fadeIn(MaterialTheme.motionScheme.defaultEffectsSpec()),
                    exit = shrinkHorizontally(MaterialTheme.motionScheme.fastSpatialSpec(), shrinkTowards = Alignment.Start) +
                        slideOutHorizontally(MaterialTheme.motionScheme.fastSpatialSpec()) { -it } + fadeOut(MaterialTheme.motionScheme.fastEffectsSpec()),
                ) {
                    Text(suffix, style = style, color = fg)
                }
            }
        }
    }
}

@Composable
internal fun LaunchWithOverlay(g: Game, focus: Int, onPick: (String) -> Unit) {
    val app = LocalApp.current
    val opts = remember(g) { Launchers.options(g, app.settings.value) }
    SideSheet("Launch ${g.title} with") {
        if (opts.isEmpty()) Text("Nothing can run this game yet. Install a core or add an emulator.", style = MaterialTheme.typography.bodyLarge)
        opts.forEachIndexed { i, (k, t) -> SheetItem(t.label, i == focus) { onPick(k) } }
    }
}

@Composable
internal fun MenuOverlay(items: List<String>, focus: Int, title: String = "Menu", onPick: (Int) -> Unit) {
    SideSheet(title) { items.forEachIndexed { i, s -> SheetItem(s, i == focus) { onPick(i) } } }
}

@Composable
fun SideSheet(title: String, content: @Composable () -> Unit) {
    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.4f))) {
        AnimatedVisibility(
            true,
            Modifier.align(Alignment.CenterEnd),
            enter = slideInHorizontally(MaterialTheme.motionScheme.defaultSpatialSpec()) { it } + fadeIn(),
        ) {
            Surface(
                Modifier.fillMaxHeight().width(440.dp).padding(16.dp)
                    .seasonalSnowCap(cornerInset = 22.dp, maxHeight = 4.4.dp, seedBias = title.hashCode(), catchChance = 0.48f),
                shape = RoundedCornerShape(28.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
            ) {
                Column(Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(title, style = MaterialTheme.typography.headlineSmallEmphasized, modifier = Modifier.padding(bottom = 16.dp))
                    content()
                }
            }
        }
    }
}

@Composable
fun SheetItem(label: String, focused: Boolean, onClick: () -> Unit) {
    val bg by animateFloatAsState(if (focused) 1f else 0f, MaterialTheme.motionScheme.fastEffectsSpec())
    val corner by animateDpAsState(if (focused) 16.dp else 28.dp, MaterialTheme.motionScheme.fastSpatialSpec())
    val interaction = remember { MutableInteractionSource() }
    Text(
        label,
        Modifier.fillMaxWidth().pressBounce(LocalPressPulse.current, focused, interaction, depth = 0.95f)
            .clip(RoundedCornerShape(corner))
            .background(MaterialTheme.colorScheme.secondaryContainer.copy(alpha = bg))
            .clickable(interactionSource = interaction, indication = LocalIndication.current, onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 16.dp),
        style = MaterialTheme.typography.titleMedium.reactive(focused, FlexRecipes.emphasize),
        color = if (focused) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurface,
    )
}

/** On-screen keyboard search for controllers. */
@Composable
internal fun SearchOverlay(games: List<Game>, onClose: () -> Unit, onOpen: (Game) -> Unit) {
    val app = LocalApp.current
    val family by app.controllers.activeFamily.collectAsState()
    val keys = remember { ("ABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789".map { it.toString() } + listOf("SPACE", "⌫", "RESULTS")).chunked(10) }
    var query by remember { mutableStateOf("") }
    var kr by remember { mutableIntStateOf(0) }
    var kc by remember { mutableIntStateOf(0) }
    var inResults by remember { mutableStateOf(false) }
    var ri by remember { mutableIntStateOf(0) }
    val results = remember(query, games) { if (query.isBlank()) emptyList() else LibraryQuery.filter(games, Collection.All, query).take(8) }
    val resultsNow by rememberUpdatedState(results)
    var keyPulse by remember { mutableIntStateOf(0) }
    fun toResults() { if (resultsNow.isNotEmpty()) { inResults = true; ri = 0 } }
    fun press(k: String) {
        keyPulse++
        when (k) {
            "SPACE" -> query = "$query "
            "⌫" -> query = query.dropLast(1)
            "RESULTS" -> toResults()
            else -> query += k.lowercase()
        }
    }
    // While on the keyboard, the physical keyboard only types (Esc closes, Enter goes to results); in results it navigates.
    DisposableEffect(inResults) {
        app.textInput = if (inResults) null else { c ->
            when (c) {
                '\u001b' -> onClose()
                '\b' -> query = query.dropLast(1)
                '\n' -> toResults()
                else -> query += c.lowercaseChar()
            }
        }
        onDispose { app.textInput = null }
    }
    LaunchedEffect(Unit) {
        app.controllers.events.collect { e ->
            if (inResults) when (e.nav) {
                Nav.UP -> ri = (ri - 1).coerceAtLeast(0)
                Nav.DOWN -> ri = (ri + 1).coerceAtMost(resultsNow.lastIndex.coerceAtLeast(0))
                Nav.CONFIRM -> resultsNow.getOrNull(ri)?.let(onOpen)
                Nav.LEFT, Nav.BACK -> inResults = false
                Nav.SEARCH -> onClose()
                else -> {}
            } else when (e.nav) {
                Nav.UP -> kr = (kr - 1).coerceAtLeast(0)
                Nav.DOWN -> { kr = (kr + 1).coerceAtMost(keys.lastIndex); kc = kc.coerceAtMost(keys[kr].lastIndex) }
                Nav.LEFT -> kc = (kc - 1).coerceAtLeast(0)
                Nav.RIGHT -> if (kc < keys[kr].lastIndex) kc++ else toResults()
                Nav.CONFIRM -> press(keys[kr][kc.coerceAtMost(keys[kr].lastIndex)])
                Nav.ALT -> query = query.dropLast(1)
                Nav.MENU -> toResults()
                Nav.BACK, Nav.SEARCH -> onClose()
                else -> {}
            }
        }
    }
    // Centred until there's a query, then the keyboard slides left and results take the right.
    val bias by animateFloatAsState(if (query.isEmpty()) 0f else -1f, MaterialTheme.motionScheme.defaultSpatialSpec())
    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface.copy(alpha = 0.96f)).padding(64.dp)) {
        Column(
            Modifier.align(BiasAlignment(bias, 0f)),
            verticalArrangement = Arrangement.spacedBy(24.dp),
            horizontalAlignment = BiasAlignment.Horizontal(bias),
        ) {
            Text(
                query.ifEmpty { "Type to search" } + "▏",
                style = MaterialTheme.typography.displaySmallEmphasized,
                color = if (query.isEmpty()) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
            )
            Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.alpha(if (inResults) 0.5f else 1f)) {
                keys.forEachIndexed { r, rowKeys ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        rowKeys.forEachIndexed { c, k ->
                            val f = !inResults && r == kr && c == kc
                            Row(
                                Modifier.size(when { k == "⌫" -> 112.dp; k.length > 1 -> 172.dp; else -> 52.dp }, 52.dp)
                                    .pressBounce(keyPulse, f, depth = 0.85f)
                                    .focusEmphasis(f, 26.dp, 14.dp, 1.1f)
                                    .background(if (f) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh)
                                    .clickable { kr = r; kc = c; press(k) },
                                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                when (k) {
                                    "⌫" -> ButtonGlyph(Pad.WEST, family)
                                    "RESULTS" -> ButtonGlyph(Pad.START, family)
                                }
                                Text(if (k == "RESULTS") "Results" else k, style = MaterialTheme.typography.titleMedium.reactive(f) { copy(wght = 860f, wdth = 114f, rond = 100f) })
                            }
                        }
                    }
                }
            }
        }
        AnimatedVisibility(
            query.isNotEmpty(),
            Modifier.align(Alignment.CenterEnd).width(460.dp),
            enter = fadeIn() + slideInHorizontally { it / 3 },
            exit = fadeOut() + slideOutHorizontally { it / 3 },
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (results.isEmpty()) Text("No matches", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                results.forEachIndexed { i, g ->
                    val f = inResults && i == ri
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                        modifier = Modifier.fillMaxWidth().focusEmphasis(f, 20.dp, 20.dp, 1.03f)
                            .background(if (f) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent)
                            .clickable { onOpen(g) }.padding(8.dp),
                    ) {
                        CoverArt(g, Modifier.size(48.dp, 68.dp).clip(RoundedCornerShape(10.dp)), maxDim = 140)
                        Column {
                            Text(g.title, style = if (f) MaterialTheme.typography.titleLargeEmphasized else MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(Platforms.get(g.platformId).name, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }
}

internal fun powerAction(o: Overlay.Power, i: Int, app: AppController, overlays: MutableList<Overlay>) {
    val idx = overlays.indexOf(o)
    if (o.confirming != null) {
        if (i == 0) { overlays.clear(); app.power(o.confirming) } else if (idx >= 0) overlays[idx] = Overlay.Power()
        return
    }
    val p = app.powerOptions().getOrNull(i) ?: return
    if (p.confirm != null) { if (idx >= 0) overlays[idx] = Overlay.Power(confirming = p) } else { overlays.clear(); app.power(p) }
}

/** Leaves the editor and refreshes the More… menu underneath with the saved placement. */
internal fun closeLogoEditor(overlays: MutableList<Overlay>, updated: Game) {
    overlays.removeLast()
    overlays.indexOfLast { it is Overlay.Manage }.takeIf { it >= 0 }?.let { i -> overlays[i] = (overlays[i] as Overlay.Manage).copy(game = updated) }
}

/** Big 16:9 preview with the nine anchors marked; the logo springs between them and grows from its anchor. */
@Composable
internal fun LogoEditorOverlay(
    o: Overlay.LogoEditor,
    family: ControllerFamily,
    nintendoConfirm: Boolean,
    onSave: () -> Unit,
    onReset: () -> Unit,
    onCancel: () -> Unit,
) {
    val (heroPath, heroNeedsBlur) = rememberHeroArt(o.game)
    val hero by rememberImage(heroPath ?: o.game.assets.cover, 1600)
    val logo by rememberImage(o.game.assets.logo, 800)
    val motion = MaterialTheme.motionScheme
    val width by animateFloatAsState(o.width, motion.fastSpatialSpec())
    val bx by animateFloatAsState((o.pin.col - 1).toFloat(), motion.defaultSpatialSpec())
    val by by animateFloatAsState((o.pin.row - 1).toFloat(), motion.defaultSpatialSpec())
    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface.copy(alpha = 0.97f)), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(20.dp)) {
            Text("Logo · ${o.game.title}", style = MaterialTheme.typography.headlineSmallEmphasized)
            Box(Modifier.width(960.dp).aspectRatio(16f / 9f).clip(RoundedCornerShape(28.dp)).background(MaterialTheme.colorScheme.surfaceContainerHighest)) {
                hero?.let { Image(it, null, Modifier.fillMaxSize().heroBlur(heroNeedsBlur || heroPath == null), contentScale = ContentScale.Crop) }
                Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0.5f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.6f))))
                // The nine anchors.
                LogoPin.entries.forEach { p ->
                    Box(
                        Modifier.align(p.alignment()).padding(28.dp).size(if (p == o.pin) 14.dp else 10.dp).clip(CircleShape)
                            .background(if (p == o.pin) MaterialTheme.colorScheme.primary else Color.White.copy(alpha = 0.45f)),
                    )
                }
                PlacedLogo(
                    logo,
                    o.game.title,
                    o.pin,
                    width,
                    Modifier.padding(28.dp),
                    titleStyle = MaterialTheme.typography.displaySmallEmphasized,
                    align = BiasAlignment(bx, by),
                    showBounds = true,
                )
            }
            Text("${o.pin.label} · ${(o.width * 100).toInt()}% wide", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(horizontalArrangement = Arrangement.spacedBy(28.dp), verticalAlignment = Alignment.CenterVertically) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    ButtonGlyph(Pad.UP, family); ButtonGlyph(Pad.LEFT, family); Text("Move", style = MaterialTheme.typography.labelLarge)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    ButtonGlyph(Pad.LB, family); ButtonGlyph(Pad.RB, family); Text("Size", style = MaterialTheme.typography.labelLarge)
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                val confirm = if (nintendoConfirm) Pad.EAST else Pad.SOUTH
                val back = if (nintendoConfirm) Pad.SOUTH else Pad.EAST
                HudButton("Cancel", back, family, onClick = onCancel)
                HudButton("Reset to default", Pad.WEST, family, onClick = onReset)
                HudButton("Save", confirm, family, primary = true, onClick = onSave)
            }
        }
    }
}

/** A pill button that shows which controller button triggers it. */
@Composable
private fun HudButton(label: String, pad: Pad, family: ControllerFamily, primary: Boolean = false, onClick: () -> Unit) {
    var shed by remember { mutableIntStateOf(0) }
    Surface(
        onClick = { shed++; onClick() },
        shape = RoundedCornerShape(50),
        color = if (primary) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier.seasonalSnowCap(cornerInset = 18.dp, maxHeight = 4.2.dp, shedVersion = shed, seedBias = label.hashCode()),
    ) {
        Row(Modifier.padding(horizontal = 20.dp, vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            ButtonGlyph(pad, family)
            Text(label, style = MaterialTheme.typography.titleMedium, color = if (primary) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface)
        }
    }
}

internal fun manageItems(
    g: Game,
    s: Settings,
    pluginActions: List<cc.xdan.frontend.plugins.ResolvedGameAction> = emptyList(),
) = listOf(
    if (g.hidden) "Show in library" else "Hide from library",
    "Rename",
    "Remove from library",
    // Chosen mode: you pick the list. Other modes: you can only keep a game out.
    if (s.spotlight == SpotlightMode.CHOSEN) { if (g.id in s.spotlightGames) "Remove from spotlight" else "Add to spotlight" }
    else { if (g.id in s.spotlightHidden) "Show in spotlight" else "Hide from spotlight" },
    "Adjust logo…",
) + listOfNotNull("Reset logo to default".takeIf { g.logoPin != null || g.logoWidth != null }) +
    pluginActions.map { it.label }

internal fun manageAction(o: Overlay.Manage, app: AppController, overlays: MutableList<Overlay>) {
    val hasResetLogo = o.game.logoPin != null || o.game.logoWidth != null
    val pluginStart = if (hasResetLogo) 6 else 5
    when {
        o.focus == 0 -> { app.setHidden(setOf(o.game.id), !o.game.hidden); overlays.clear() }
        o.focus == 1 -> overlays += Overlay.Rename(o.game)
        o.focus == 2 -> if (o.armedRemove) { app.removeGames(setOf(o.game.id)); overlays.clear() }
        else overlays.indexOfFirst { it is Overlay.Manage }.takeIf { it >= 0 }?.let { overlays[it] = o.copy(armedRemove = true) }
        o.focus == 3 -> {
            val s = app.settings.value
            if (s.spotlight != SpotlightMode.CHOSEN) { app.toggleSpotlightHidden(o.game.id); overlays.removeAt(overlays.lastIndex) }
            else if (o.game.id !in s.spotlightGames && app.isUnplayable(o.game))
                overlays += Overlay.ConfirmSpotlight(o.game, if (!o.game.installed) "This title isn't installed. Add anyway?" else "There's no emulator for this title. Add anyway?")
            else { app.toggleSpotlight(o.game.id); overlays.removeAt(overlays.lastIndex) }
        }
        o.focus == 4 -> overlays += Overlay.LogoEditor(o.game, o.game.effectiveLogoPin(app.settings.value.logoPin), o.game.effectiveLogoWidth())
        hasResetLogo && o.focus == 5 -> {
            app.setLogo(o.game.id, null, null)
            overlays.indexOfFirst { it is Overlay.Manage }.takeIf { it >= 0 }?.let { overlays[it] = o.copy(game = o.game.copy(logoPin = null, logoWidth = null), focus = 4) }
        }
        o.focus >= pluginStart -> {
            o.pluginActions.getOrNull(o.focus - pluginStart)?.run?.invoke()
            overlays.removeAt(overlays.lastIndex)
        }
    }
}

/** Rename with an on-screen keyboard (aA switches case). [onDone] gets the new text, or null when cancelled. */
@Composable
internal fun RenameOverlay(g: Game, onDone: (String?) -> Unit) {
    val app = LocalApp.current
    var upper by remember { mutableStateOf(false) }
    val letters = "abcdefghijklmnopqrstuvwxyz0123456789".map { it.toString() }
    val keys = (letters.map { if (upper) it.uppercase() else it } + listOf(":", "-", "'", "&", "aA", "SPACE", "⌫", "SAVE")).chunked(10)
    var text by remember { mutableStateOf(g.title) }
    var kr by remember { mutableIntStateOf(0) }
    var kc by remember { mutableIntStateOf(0) }
    var keyPulse by remember { mutableIntStateOf(0) }
    val latestKeys by rememberUpdatedState(keys)
    fun press(k: String) {
        keyPulse++
        when (k) {
            "aA" -> upper = !upper
            "SPACE" -> text += " "
            "⌫" -> text = text.dropLast(1)
            "SAVE" -> onDone(text)
            else -> text += k
        }
    }
    // A physical keyboard types too (Esc cancels, Enter saves).
    DisposableEffect(Unit) {
        app.textInput = { c ->
            when (c) {
                '\u001b' -> onDone(null)
                '\n' -> onDone(text)
                '\b' -> text = text.dropLast(1)
                else -> text += c
            }
        }
        onDispose { app.textInput = null }
    }
    LaunchedEffect(Unit) {
        app.controllers.events.collect { e ->
            val ks = latestKeys
            when (e.nav) {
                Nav.UP -> kr = (kr - 1).coerceAtLeast(0)
                Nav.DOWN -> { kr = (kr + 1).coerceAtMost(ks.lastIndex); kc = kc.coerceAtMost(ks[kr].lastIndex) }
                Nav.LEFT -> kc = (kc - 1).coerceAtLeast(0)
                Nav.RIGHT -> kc = (kc + 1).coerceAtMost(ks[kr].lastIndex)
                Nav.CONFIRM -> press(ks[kr][kc.coerceAtMost(ks[kr].lastIndex)])
                Nav.ALT -> text = text.dropLast(1)
                Nav.MENU -> onDone(text)
                Nav.BACK -> onDone(null)
                else -> {}
            }
        }
    }
    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface.copy(alpha = 0.96f)).padding(64.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(24.dp)) {
            Text("Rename", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(text + "▏", style = MaterialTheme.typography.displaySmallEmphasized, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                keys.forEachIndexed { r, rowKeys ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        rowKeys.forEachIndexed { c, k ->
                            val f = r == kr && c == kc
                            Box(
                                Modifier.size(if (k.length > 2) 112.dp else 52.dp, 52.dp)
                                    .pressBounce(keyPulse, f, depth = 0.85f)
                                    .focusEmphasis(f, 26.dp, 14.dp, 1.1f)
                                    .background(
                                        if (f) MaterialTheme.colorScheme.primaryContainer
                                        else if (k == "SAVE") MaterialTheme.colorScheme.tertiaryContainer
                                        else MaterialTheme.colorScheme.surfaceContainerHigh,
                                    )
                                    .clickable { kr = r; kc = c; press(k) },
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(k, style = MaterialTheme.typography.titleMedium.reactive(f) { copy(wght = 860f, wdth = 114f, rond = 100f) })
                            }
                        }
                    }
                }
            }
        }
    }
}
