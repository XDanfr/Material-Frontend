@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package cc.xdan.frontend.ui.library

import androidx.compose.runtime.mutableIntStateOf
import cc.xdan.frontend.ui.components.seasonalSnowCap
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Favorite
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.NoteAlt
import androidx.compose.material.icons.outlined.SportsEsports
import androidx.compose.material.icons.outlined.Tag
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.IconToggleButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SplitButtonDefaults
import androidx.compose.material3.SplitButtonLayout
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import cc.xdan.frontend.emulators.Launchers
import cc.xdan.frontend.emulators.launchLabel
import cc.xdan.frontend.model.Game
import cc.xdan.frontend.model.Platforms
import cc.xdan.frontend.ui.components.AchievementsStrip
import cc.xdan.frontend.ui.components.CoverArt
import cc.xdan.frontend.ui.components.ExpressiveShapeBadge
import cc.xdan.frontend.ui.components.MorphShape
import cc.xdan.frontend.ui.components.PlacedLogo
import cc.xdan.frontend.ui.components.SegmentedCardGroup
import cc.xdan.frontend.ui.components.alignment
import cc.xdan.frontend.ui.components.formatAgo
import cc.xdan.frontend.ui.components.formatPlayTime
import cc.xdan.frontend.ui.components.heroBlur
import cc.xdan.frontend.ui.components.platformIcon
import cc.xdan.frontend.ui.components.pressBounce
import cc.xdan.frontend.ui.components.rememberHeroArt
import cc.xdan.frontend.ui.components.rememberImage
import cc.xdan.frontend.ui.components.rememberLogoPin
import cc.xdan.frontend.ui.components.rememberMorph
import cc.xdan.frontend.ui.theme.ExpressiveShapes
import cc.xdan.frontend.ui.theme.FlexRecipes
import cc.xdan.frontend.ui.theme.FrontendEmphasizedType
import cc.xdan.frontend.ui.theme.FrontendShapes
import cc.xdan.frontend.ui.theme.LocalApp
import cc.xdan.frontend.ui.theme.reactive
import java.io.File

@OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalLayoutApi::class)
@Composable
fun DetailPane(game: Game, onClose: () -> Unit, modifier: Modifier = Modifier) {
    val app = LocalApp.current
    val settings by app.settings.state.collectAsState()
    val options = remember(game, settings) { Launchers.options(game, settings) }
    val current = remember(game, settings) { Launchers.resolve(game, settings) }
    var menuOpen by remember { mutableStateOf(false) }
    var moreOpen by remember { mutableStateOf(false) }
    var renaming by remember { mutableStateOf(false) }
    var editingMeta by remember { mutableStateOf(false) }
    var addingTag by remember { mutableStateOf(false) }
    var addingCollection by remember { mutableStateOf(false) }
    var adjustingLogo by remember { mutableStateOf(false) }
    val (heroPath, heroNeedsBlur) = rememberHeroArt(game)
    val hero by rememberImage(heroPath, 1280)
    val logo by rememberImage(game.assets.logo, 600)
    val platform = Platforms.get(game.platformId)
    val cs = MaterialTheme.colorScheme
    val outerRadius = FrontendShapes.CornerExtraLarge // 28.dp
    val heroInnerRadius = FrontendShapes.nestedRadius(outerRadius, 8.dp) // 20.dp

    Surface(
        modifier.padding(12.dp),
        color = cs.surfaceContainerLow,
        shape = RoundedCornerShape(outerRadius),
    ) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
            // Hero with logo overlay & optical nested corners
            Box(
                Modifier.fillMaxWidth().padding(8.dp).aspectRatio(16f / 9f)
                    .clip(RoundedCornerShape(heroInnerRadius)),
            ) {
                val h = hero
                if (h != null) Image(h, null, Modifier.fillMaxSize().heroBlur(heroNeedsBlur), contentScale = ContentScale.Crop)
                else CoverArt(game, Modifier.fillMaxSize(), preferWide = true)
                Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0.35f to Color.Transparent, 1f to cs.surfaceContainerLow.copy(alpha = 0.96f))))
                PlacedLogo(logo, game.title, rememberLogoPin(game), game.effectiveLogoWidth(), Modifier.padding(16.dp), showTitle = false)
                // Platform pill badge (top-start)
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = cs.surfaceContainerHighest.copy(alpha = 0.88f),
                    modifier = Modifier.align(Alignment.TopStart).padding(10.dp),
                ) {
                    Row(
                        Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(platformIcon(game.platformId), null, Modifier.size(14.dp), tint = cs.primary)
                        Text(platform.shortName, style = MaterialTheme.typography.labelMediumEmphasized, color = cs.onSurface)
                    }
                }
                IconButton(shapes = IconButtonDefaults.shapes(), onClick = onClose, modifier = Modifier.align(Alignment.TopEnd).padding(6.dp)) {
                    Icon(Icons.Outlined.Close, "Close", Modifier.background(cs.surfaceContainerHighest.copy(alpha = 0.85f), RoundedCornerShape(50)).padding(6.dp))
                }
            }

            Column(Modifier.padding(horizontal = 18.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(game.title, style = MaterialTheme.typography.headlineSmallEmphasized)
                    Text(
                        listOfNotNull(platform.name, game.meta.releaseYear?.toString(), game.meta.developer).joinToString("  ·  "),
                        style = MaterialTheme.typography.bodyMedium,
                        color = cs.onSurfaceVariant,
                    )
                }

                // Primary CTA + Favourite morph + Edit + Folder + More
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box {
                        var playShed by remember { mutableIntStateOf(0) }
                        SplitButtonLayout(
                            modifier = Modifier.seasonalSnowCap(cornerInset = 18.dp, maxHeight = 4.8.dp, shedVersion = playShed, seedBias = 5),
                            leadingButton = {
                                val playInteraction = remember { MutableInteractionSource() }
                                val playHovered by playInteraction.collectIsHoveredAsState()
                                val playPressed by playInteraction.collectIsPressedAsState()
                                SplitButtonDefaults.LeadingButton(onClick = { playShed++; app.play(game) }, interactionSource = playInteraction) {
                                    Icon(Icons.Filled.PlayArrow, null, Modifier.size(SplitButtonDefaults.LeadingIconSize))
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        if (game.installed) "Play" else "Install",
                                        style = MaterialTheme.typography.labelLarge.reactive(playHovered || playPressed) {
                                            if (playPressed) FlexRecipes.press(this) else copy(wdth = 118f, wght = 700f, rond = 100f)
                                        },
                                    )
                                }
                            },
                            trailingButton = {
                                SplitButtonDefaults.TrailingButton(checked = menuOpen, onCheckedChange = { menuOpen = it }, enabled = options.size > 1) {
                                    val r by animateFloatAsState(if (menuOpen) 180f else 0f, MaterialTheme.motionScheme.fastSpatialSpec())
                                    Icon(Icons.Outlined.KeyboardArrowDown, "Launch with", Modifier.size(SplitButtonDefaults.TrailingIconSize).graphicsLayer { rotationZ = r })
                                }
                            },
                        )
                        DropdownMenu(menuOpen, { menuOpen = false }) {
                            Text("Launch with", Modifier.padding(horizontal = 16.dp, vertical = 8.dp), style = MaterialTheme.typography.labelLarge, color = cs.primary)
                            options.forEach { (key, target) ->
                                DropdownMenuItem(
                                    text = { Text(target.label) },
                                    leadingIcon = { if (target == current) Icon(Icons.Outlined.Check, null) else Spacer(Modifier.size(24.dp)) },
                                    onClick = { app.setLauncher(game.id, key); menuOpen = false },
                                )
                            }
                            HorizontalDivider()
                            DropdownMenuItem(text = { Text("Make default for ${platform.shortName}") }, onClick = {
                                options.firstOrNull { it.second == current }?.let { (k, _) ->
                                    app.updateSettings { s -> s.copy(defaultLauncher = s.defaultLauncher + (game.platformId to k)) }
                                }
                                menuOpen = false
                            })
                        }
                    }
                    FavoriteToggle(game.favorite) { app.toggleFavorite(game.id) }
                    IconButton(shapes = IconButtonDefaults.shapes(), onClick = { editingMeta = true }) {
                        Icon(Icons.Outlined.Edit, "Edit metadata")
                    }
                    if (File(game.path).exists()) {
                        IconButton(shapes = IconButtonDefaults.shapes(), onClick = { Launchers.reveal(File(game.path)) }) {
                            Icon(Icons.Outlined.FolderOpen, "Open folder")
                        }
                    }
                    Box {
                        IconButton(shapes = IconButtonDefaults.shapes(), onClick = { moreOpen = true }) { Icon(Icons.Outlined.MoreVert, "More") }
                        DropdownMenu(moreOpen, { moreOpen = false }) {
                            DropdownMenuItem(text = { Text("Edit metadata & notes…") }, leadingIcon = { Icon(Icons.Outlined.Edit, null) }, onClick = { editingMeta = true; moreOpen = false })
                            DropdownMenuItem(text = { Text("Rename") }, onClick = { renaming = true; moreOpen = false })
                            DropdownMenuItem(text = { Text("Adjust logo…") }, onClick = { adjustingLogo = true; moreOpen = false })
                            if (game.logoPin != null || game.logoWidth != null) {
                                DropdownMenuItem(text = { Text("Reset logo to default") }, onClick = { app.setLogo(game.id, null, null); moreOpen = false })
                            }
                            DropdownMenuItem(text = { Text("Re-fetch artwork") }, onClick = { app.scraper.scrape(listOf(game), force = true); moreOpen = false })
                            if (File(game.path).exists()) {
                                DropdownMenuItem(text = { Text("Show in folder") }, onClick = { Launchers.reveal(File(game.path)); moreOpen = false })
                            }
                            val loadedPlugins by app.plugins.plugins.collectAsState()
                            val pluginActions = remember(game.id, loadedPlugins, settings.pluginConfigs) {
                                app.plugins.actionsFor(game)
                            }
                            if (pluginActions.isNotEmpty()) {
                                HorizontalDivider()
                                pluginActions.forEach { act ->
                                    DropdownMenuItem(text = { Text(act.label) }, onClick = { act.run(); moreOpen = false })
                                }
                                HorizontalDivider()
                            }
                            DropdownMenuItem(text = { Text(if (game.hidden) "Unhide" else "Hide") }, onClick = { app.setHidden(setOf(game.id), !game.hidden); moreOpen = false })
                            DropdownMenuItem(text = { Text("Remove from library") }, onClick = { app.removeGames(setOf(game.id)); moreOpen = false; onClose() })
                        }
                    }
                }

                // Launcher / Emulator status pill
                Surface(shape = RoundedCornerShape(16.dp), color = cs.tertiaryContainer.copy(alpha = 0.72f)) {
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        ExpressiveShapeBadge(
                            icon = Icons.Outlined.SportsEsports,
                            contentDescription = null,
                            shape = ExpressiveShapes.Clover4,
                            containerColor = cs.tertiary,
                            contentColor = cs.onTertiary,
                            size = 28.dp,
                            iconSize = 15.dp,
                        )
                        Text(launchLabel(current), style = MaterialTheme.typography.labelLarge, color = cs.onTertiaryContainer, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }

                // Expressive tabular stats row (Playtime · Last played · Plays)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    DetailStatCell(
                        label = "PLAYTIME",
                        value = if (game.playTimeSeconds > 0) formatPlayTime(game.playTimeSeconds) else "—",
                        modifier = Modifier.weight(1f),
                    )
                    DetailStatCell(
                        label = "LAST PLAYED",
                        value = formatAgo(game.lastPlayed),
                        modifier = Modifier.weight(1f),
                    )
                    DetailStatCell(
                        label = "SESSIONS",
                        value = game.playCount.toString(),
                        modifier = Modifier.weight(0.75f),
                    )
                }

                // Custom Collections
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("COLLECTIONS", style = FrontendEmphasizedType.eyebrow, color = cs.primary)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        settings.collections.forEach { col ->
                            val member = game.id in col.gameIds
                            val tonal = rememberCollectionScheme(col.colorArgb)
                            androidx.compose.material3.FilterChip(
                                selected = member,
                                onClick = { app.toggleGameInCollection(col.id, game.id) },
                                label = { Text(col.name) },
                                leadingIcon = {
                                    Icon(
                                        if (member) Icons.Outlined.Check else collectionIcon(col.iconName),
                                        null,
                                        Modifier.size(15.dp),
                                    )
                                },
                                shape = RoundedCornerShape(if (member) 20.dp else 14.dp),
                                colors = androidx.compose.material3.FilterChipDefaults.filterChipColors(
                                    containerColor = tonal.primaryContainer.copy(alpha = 0.28f),
                                    selectedContainerColor = tonal.primaryContainer,
                                    selectedLabelColor = tonal.onPrimaryContainer,
                                    selectedLeadingIconColor = tonal.onPrimaryContainer,
                                ),
                            )
                        }
                        AssistChip(
                            onClick = { addingCollection = true },
                            label = { Text(if (settings.collections.isEmpty()) "Add to collection" else "New collection") },
                            leadingIcon = { Icon(Icons.Outlined.Add, null, Modifier.size(16.dp)) },
                            shape = RoundedCornerShape(20.dp),
                        )
                    }
                }

                // Custom Tags & Genres
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("TAGS & GENRES", style = FrontendEmphasizedType.eyebrow, color = cs.primary)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        game.tags.forEach { tag ->
                            InputChip(
                                selected = true,
                                onClick = { app.removeTag(game.id, tag) },
                                label = { Text(tag) },
                                leadingIcon = { Icon(Icons.Outlined.Tag, null, Modifier.size(15.dp)) },
                                trailingIcon = { Icon(Icons.Outlined.Close, "Remove $tag", Modifier.size(14.dp)) },
                                shape = RoundedCornerShape(20.dp),
                            )
                        }
                        AssistChip(
                            onClick = { addingTag = true },
                            label = { Text("Add tag") },
                            leadingIcon = { Icon(Icons.Outlined.Add, null, Modifier.size(16.dp)) },
                            shape = RoundedCornerShape(20.dp),
                        )
                        game.meta.genres.forEach { AssistChip(onClick = {}, label = { Text(it) }, shape = RoundedCornerShape(14.dp)) }
                        game.meta.players?.let { AssistChip(onClick = {}, label = { Text("$it players") }, shape = RoundedCornerShape(14.dp)) }
                    }
                }

                AchievementsStrip(game, big = false)

                // Segmented Notes & Metadata card group (outer 26dp / inner 6dp)
                val infoCards = buildList<Pair<String, @Composable () -> Unit>> {
                    add("notes" to {
                        Row(
                            Modifier.fillMaxWidth().clickable { editingMeta = true }.padding(14.dp),
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(Icons.Outlined.NoteAlt, null, Modifier.size(18.dp).padding(top = 2.dp), tint = cs.primary)
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text("Personal notes", style = MaterialTheme.typography.labelLargeEmphasized, color = cs.onSurface)
                                Text(
                                    game.notes ?: "Tap to add notes, controller tweaks, or progression reminders…",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (game.notes != null) cs.onSurfaceVariant else cs.outline,
                                )
                            }
                        }
                    })
                    game.meta.description?.let { desc ->
                        add("desc" to {
                            Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text("About", style = MaterialTheme.typography.labelLargeEmphasized, color = cs.onSurface)
                                Text(desc, style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant)
                            }
                        })
                    }
                    add("details" to {
                        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            game.meta.publisher?.let { Text("Publisher · $it", style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant) }
                            game.meta.region?.let { Text("Region · $it", style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant) }
                            Text(game.path, style = MaterialTheme.typography.bodySmall, color = cs.outline, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        }
                    })
                }
                SegmentedCardGroup(infoCards.size, outer = 22.dp, inner = 6.dp) { idx, shape ->
                    Surface(shape = shape, color = cs.surfaceContainerHigh, modifier = Modifier.fillMaxWidth()) {
                        infoCards[idx].second()
                    }
                }

                Spacer(Modifier.height(16.dp))
            }
        }
    }

    if (renaming) {
        var t by remember { mutableStateOf(game.title) }
        AlertDialog(
            onDismissRequest = { renaming = false },
            title = { Text("Rename") },
            text = { OutlinedTextField(t, { t = it }, singleLine = true) },
            confirmButton = {
                Button(shapes = ButtonDefaults.shapes(), onClick = { app.rename(game.id, t.trim()); renaming = false }, enabled = t.isNotBlank()) {
                    Text("Save")
                }
            },
            dismissButton = { TextButton(shapes = ButtonDefaults.shapes(), onClick = { renaming = false }) { Text("Cancel") } },
        )
    }
    if (addingTag) {
        var tagInput by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { addingTag = false },
            title = { Text("Add tag") },
            text = {
                OutlinedTextField(
                    tagInput,
                    { tagInput = it },
                    placeholder = { Text("e.g. Backlog, Co-op, Completed") },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                )
            },
            confirmButton = {
                Button(
                    shapes = ButtonDefaults.shapes(),
                    enabled = tagInput.isNotBlank(),
                    onClick = { app.addTag(game.id, tagInput); addingTag = false },
                ) { Text("Add") }
            },
            dismissButton = { TextButton(shapes = ButtonDefaults.shapes(), onClick = { addingTag = false }) { Text("Cancel") } },
        )
    }
    if (addingCollection) {
        CollectionDialog(
            onDismiss = { addingCollection = false },
            onSave = { name, colorArgb, iconName ->
                val created = app.createCollection(name, colorArgb, iconName)
                if (created != null) {
                    app.toggleGameInCollection(created.id, game.id)
                    app.toast("Added ${game.title} to “${created.name}”")
                }
                addingCollection = false
            },
        )
    }
    if (editingMeta) MetadataEditorDialog(game, onDismiss = { editingMeta = false })
    if (adjustingLogo) LogoDialog(game, hero, logo, onClose = { adjustingLogo = false })
}

@Composable
private fun DetailStatCell(label: String, value: String, modifier: Modifier = Modifier) {
    val cs = MaterialTheme.colorScheme
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = cs.surfaceContainerHigh,
    ) {
        Column(Modifier.padding(horizontal = 12.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(label, style = FrontendEmphasizedType.eyebrow, color = cs.onSurfaceVariant, maxLines = 1)
            Text(value, style = FrontendEmphasizedType.tabularLabel, color = cs.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

/** Mouse/keyboard logo editor: preview, the nine anchors as buttons, a size slider, Reset / Cancel / Save. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun LogoDialog(game: Game, hero: androidx.compose.ui.graphics.ImageBitmap?, logo: androidx.compose.ui.graphics.ImageBitmap?, onClose: () -> Unit) {
    val app = LocalApp.current
    val global = app.settings.state.collectAsState().value.logoPin
    var pin by remember { mutableStateOf(game.effectiveLogoPin(global)) }
    var width by remember { mutableStateOf(game.effectiveLogoWidth()) }
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text("Logo") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Box(Modifier.width(520.dp).aspectRatio(16f / 9f).clip(RoundedCornerShape(20.dp)).background(MaterialTheme.colorScheme.surfaceContainerHighest)) {
                    hero?.let { Image(it, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) }
                    PlacedLogo(logo, game.title, pin, width, Modifier.padding(16.dp), showBounds = true)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(24.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        (0..2).forEach { r ->
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                (0..2).forEach { c ->
                                    val p = cc.xdan.frontend.model.LogoPin.entries.first { it.row == r && it.col == c }
                                    val sel = p == pin
                                    Box(
                                        Modifier.size(40.dp, 28.dp).clip(RoundedCornerShape(8.dp))
                                            .background(if (sel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHigh)
                                            .clickable { pin = p },
                                    )
                                }
                            }
                        }
                    }
                    Column(Modifier.weight(1f)) {
                        Text("${pin.label} · ${(width * 100).toInt()}% wide", style = FrontendEmphasizedType.tabularLabel)
                        androidx.compose.material3.Slider(width, { width = it }, valueRange = 0.12f..0.9f)
                    }
                }
            }
        },
        confirmButton = { Button(shapes = ButtonDefaults.shapes(), onClick = { app.setLogo(game.id, pin, width); onClose() }) { Text("Save") } },
        dismissButton = {
            Row {
                TextButton(shapes = ButtonDefaults.shapes(), onClick = { app.setLogo(game.id, null, null); onClose() }) { Text("Reset to default") }
                TextButton(shapes = ButtonDefaults.shapes(), onClick = onClose) { Text("Cancel") }
            }
        },
    )
}

/** Favourite toggle whose container morphs circle → cookie on select (one of the few "hero" micro-interactions). */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun FavoriteToggle(checked: Boolean, onToggle: () -> Unit) {
    val morph = rememberMorph(MaterialShapes.Circle, MaterialShapes.Cookie9Sided)
    val p by animateFloatAsState(if (checked) 1f else 0f, MaterialTheme.motionScheme.defaultSpatialSpec())
    val bg = if (checked) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHighest
    val interaction = remember { MutableInteractionSource() }
    IconToggleButton(
        checked,
        { onToggle() },
        Modifier.size(48.dp).pressBounce(interaction = interaction, depth = 0.85f).graphicsLayer { rotationZ = p * 40f }.clip(MorphShape(morph, p)).background(bg),
        interactionSource = interaction,
    ) {
        Icon(
            if (checked) Icons.Outlined.Favorite else Icons.Outlined.FavoriteBorder,
            "Favourite",
            Modifier.graphicsLayer { rotationZ = -p * 40f },
            tint = if (checked) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
