@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package cc.xdan.frontend.ui.settings

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.ViewQuilt
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeveloperBoard
import androidx.compose.material.icons.outlined.Extension
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.Gamepad
import androidx.compose.material.icons.outlined.ImageSearch
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.Menu
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.SettingsApplications
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.Tv
import androidx.compose.material.icons.outlined.VideogameAsset
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import cc.xdan.frontend.data.AppPaths
import cc.xdan.frontend.model.UiMode
import cc.xdan.frontend.ui.brand.BrandArtwork
import cc.xdan.frontend.ui.brand.Wordmark
import cc.xdan.frontend.ui.components.ConnectedSegmentGroup
import cc.xdan.frontend.ui.components.SegmentOption
import cc.xdan.frontend.ui.components.seasonalSnowCap
import cc.xdan.frontend.ui.theme.FrontendMotion
import cc.xdan.frontend.ui.theme.FrontendShapes
import cc.xdan.frontend.ui.theme.Spacing
import cc.xdan.frontend.ui.theme.buildExpressiveColorScheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

enum class SettingsSection(val label: String, val icon: ImageVector) {
    APPEARANCE("Appearance", Icons.Outlined.Palette),
    BEHAVIOUR("Behaviour", Icons.Outlined.Tune),
    THEME("This view", Icons.AutoMirrored.Outlined.ViewQuilt),
    LIBRARY("Library", Icons.Outlined.FolderOpen),
    EMULATORS("Emulators", Icons.Outlined.VideogameAsset),
    CORES("Cores", Icons.Outlined.DeveloperBoard),
    PLAYBACK("In-game", Icons.Outlined.Tv),
    CONTROLLERS("Controllers", Icons.Outlined.Gamepad),
    SCRAPING("Scraping", Icons.Outlined.ImageSearch),
    PLUGINS("Plugins", Icons.Outlined.Extension),
    BIOS("BIOS", Icons.Outlined.Memory),
    ABOUT("About", Icons.Outlined.SettingsApplications);

    /** The per-view section is named after the view it belongs to. */
    fun labelFor(mode: UiMode) = if (this != THEME) label else when (mode) {
        UiMode.LIST -> "Library view"; UiMode.BIGSCREEN -> "Big Screen"; UiMode.XMB -> "XMB"
    }
}

private fun matchesQuery(item: SettingItem, section: SettingsSection, query: String): Boolean {
    if (item is HeaderSetting) return false
    val q = query.trim().lowercase()
    if (q.isEmpty()) return true
    if (section.labelFor(UiMode.LIST).lowercase().contains(q)) return true
    if (item.title.lowercase().contains(q)) return true
    if (item.subtitle?.lowercase()?.contains(q) == true) return true
    if (item is PanelSetting && item.summary.lowercase().contains(q)) return true
    return item.keywords.any { it.lowercase().contains(q) }
}

/** Settings for the Library view: responsive rail/drawer, search, per-section scroll memory. */
@Composable
fun SettingsScreen(onBack: () -> Unit, initial: SettingsSection = SettingsSection.APPEARANCE) {
    val groups = settingsGroups(UiMode.LIST)
    var section by remember { mutableStateOf(initial) }
    var search by remember { mutableStateOf("") }
    var highlightKey by remember { mutableStateOf<String?>(null) }
    val scrollStates = remember { mutableMapOf<SettingsSection, ScrollState>() }
    val searchScroll = rememberScrollState()

    if (groups.none { it.section == section }) section = SettingsSection.APPEARANCE

    LaunchedEffect(highlightKey) {
        if (highlightKey != null) {
            delay(2000L)
            highlightKey = null
        }
    }

    @Composable
    fun RailContent(onSelectSection: (SettingsSection) -> Unit) {
        Column(
            Modifier.padding(Spacing.md).fillMaxHeight(),
            verticalArrangement = Arrangement.spacedBy(Spacing.xs),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(shapes = IconButtonDefaults.shapes(), onClick = onBack) {
                    Icon(Icons.AutoMirrored.Outlined.ArrowBack, "Back")
                }
                Text("Settings", style = MaterialTheme.typography.titleLargeEmphasized)
            }
            OutlinedTextField(
                value = search,
                onValueChange = { search = it },
                placeholder = { Text("Search settings") },
                leadingIcon = { Icon(Icons.Outlined.Search, null, Modifier.size(18.dp)) },
                trailingIcon = if (search.isNotEmpty()) {
                    {
                        IconButton(onClick = { search = "" }) {
                            Icon(Icons.Outlined.Close, "Clear search", Modifier.size(18.dp))
                        }
                    }
                } else null,
                singleLine = true,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier.fillMaxWidth().padding(vertical = Spacing.xs),
            )
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                groups.forEach { g ->
                    NavigationDrawerItem(
                        label = { Text(g.section.labelFor(UiMode.LIST)) },
                        icon = { Icon(g.section.icon, null) },
                        selected = search.isBlank() && g.section == section,
                        onClick = {
                            search = ""
                            onSelectSection(g.section)
                        },
                    )
                }
            }
        }
    }

    @Composable
    fun MainPane(contentPadding: androidx.compose.ui.unit.Dp) {
        if (search.isNotBlank()) {
            val matches = groups.mapNotNull { g ->
                val items = g.items.filter { matchesQuery(it, g.section, search) }
                if (items.isEmpty()) null else g.section to items
            }
            Box(Modifier.fillMaxSize().verticalScroll(searchScroll).padding(contentPadding)) {
                Column(Modifier.widthIn(max = 860.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Search results", style = MaterialTheme.typography.headlineMediumEmphasized, modifier = Modifier.padding(bottom = Spacing.sm))
                    if (matches.isEmpty()) {
                        Text(
                            "No settings match “${search.trim()}”.",
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else {
                        matches.forEach { (sec, items) ->
                            Text(
                                sec.labelFor(UiMode.LIST),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(top = Spacing.md, bottom = Spacing.xs),
                            )
                            items.forEach { item ->
                                ListItem(
                                    headlineContent = { Text(item.title) },
                                    supportingContent = item.subtitle?.let { { Text(it) } },
                                    trailingContent = { Text("Go", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary) },
                                    colors = rowColors(),
                                    modifier = Modifier
                                        .clip(MaterialTheme.shapes.medium)
                                        .clickable {
                                            section = sec
                                            highlightKey = item.key
                                            search = ""
                                        },
                                )
                            }
                        }
                    }
                }
            }
        } else {
            val motion = MaterialTheme.motionScheme
            AnimatedContent(
                section,
                transitionSpec = { fadeIn(motion.defaultEffectsSpec()) togetherWith fadeOut(motion.fastEffectsSpec()) },
                modifier = Modifier.fillMaxSize(),
            ) { sec ->
                val group = groups.firstOrNull { it.section == sec } ?: return@AnimatedContent
                val scrollState = scrollStates.getOrPut(sec) { ScrollState(0) }
                Box(Modifier.fillMaxSize().verticalScroll(scrollState).padding(contentPadding)) {
                    Column(Modifier.widthIn(max = 860.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            sec.labelFor(UiMode.LIST),
                            style = MaterialTheme.typography.headlineMediumEmphasized,
                            modifier = Modifier.padding(bottom = Spacing.md),
                        )
                        if (sec == SettingsSection.ABOUT) {
                            BrandArtwork(Wordmark.STACKED, Modifier.height(180.dp))
                            Spacer(Modifier.height(Spacing.sm))
                        }
                        // Group consecutive non-header/non-panel settings into M3E segmented card stacks (outer 26dp / inner 6dp)
                        val segments = mutableListOf<List<SettingItem>>()
                        var currentRun = mutableListOf<SettingItem>()
                        group.items.forEach { item ->
                            if (item is PanelSetting || item is HeaderSetting) {
                                if (currentRun.isNotEmpty()) { segments += currentRun; currentRun = mutableListOf() }
                                segments += listOf(item)
                            } else {
                                currentRun += item
                            }
                        }
                        if (currentRun.isNotEmpty()) segments += currentRun

                        segments.forEachIndexed { segIdx, run ->
                            if (segIdx > 0 && run[0] !is HeaderSetting) Spacer(Modifier.height(10.dp))
                            if (run.size == 1 && (run[0] is PanelSetting || run[0] is HeaderSetting)) {
                                SettingRow(run[0], highlighted = highlightKey == run[0].key, shape = RoundedCornerShape(FrontendShapes.CornerExtraLarge))
                            } else {
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    run.forEachIndexed { i, item ->
                                        SettingRow(
                                            item,
                                            highlighted = highlightKey == item.key,
                                            shape = FrontendShapes.segmentedItemShape(i, run.size, outer = 26.dp, inner = 6.dp),
                                        )
                                    }
                                }
                            }
                        }
                        if (sec == SettingsSection.ABOUT) {
                            Spacer(Modifier.height(Spacing.md))
                            Text("Data folder: ${AppPaths.root}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(
                                "Runtime: Java ${System.getProperty("java.version")} · ${System.getProperty("os.name")} ${System.getProperty("os.arch")}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                "Set in Google Sans Flex (SIL Open Font License). Icons built from Material 3 Expressive shapes.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
    }

    // Own surface so text colours are right wherever Settings is shown.
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val compact = maxWidth < 900.dp
            if (!compact) {
                Row(Modifier.fillMaxSize()) {
                    Surface(color = MaterialTheme.colorScheme.surfaceContainer, modifier = Modifier.width(260.dp).fillMaxHeight()) {
                        RailContent(onSelectSection = { section = it })
                    }
                    Box(Modifier.weight(1f).fillMaxHeight()) {
                        MainPane(contentPadding = Spacing.xxl)
                    }
                }
            } else {
                val drawerState = rememberDrawerState(DrawerValue.Closed)
                val scope = rememberCoroutineScope()
                ModalNavigationDrawer(
                    drawerState = drawerState,
                    drawerContent = {
                        ModalDrawerSheet(modifier = Modifier.width(280.dp)) {
                            RailContent(onSelectSection = {
                                section = it
                                scope.launch { drawerState.close() }
                            })
                        }
                    },
                ) {
                    Column(Modifier.fillMaxSize()) {
                        Surface(color = MaterialTheme.colorScheme.surfaceContainer, modifier = Modifier.fillMaxWidth()) {
                            Row(
                                Modifier.fillMaxWidth().padding(horizontal = Spacing.sm, vertical = Spacing.sm),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
                            ) {
                                IconButton(shapes = IconButtonDefaults.shapes(), onClick = { scope.launch { drawerState.open() } }) {
                                    Icon(Icons.Outlined.Menu, "Open sections")
                                }
                                IconButton(shapes = IconButtonDefaults.shapes(), onClick = onBack) {
                                    Icon(Icons.AutoMirrored.Outlined.ArrowBack, "Back")
                                }
                                Text(
                                    section.labelFor(UiMode.LIST),
                                    style = MaterialTheme.typography.titleMediumEmphasized,
                                    modifier = Modifier.weight(1f),
                                )
                                OutlinedTextField(
                                    value = search,
                                    onValueChange = { search = it },
                                    placeholder = { Text("Search") },
                                    leadingIcon = { Icon(Icons.Outlined.Search, null, Modifier.size(18.dp)) },
                                    trailingIcon = if (search.isNotEmpty()) {
                                        {
                                            IconButton(onClick = { search = "" }) {
                                                Icon(Icons.Outlined.Close, "Clear search", Modifier.size(18.dp))
                                            }
                                        }
                                    } else null,
                                    singleLine = true,
                                    shape = MaterialTheme.shapes.medium,
                                    modifier = Modifier.width(220.dp),
                                )
                            }
                        }
                        Box(Modifier.weight(1f).fillMaxWidth()) {
                            MainPane(contentPadding = Spacing.lg)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun rowColors(highlighted: Boolean = false) = ListItemDefaults.colors(
    containerColor = if (highlighted) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f)
    else MaterialTheme.colorScheme.surfaceContainerLow,
)

/** One setting, mouse/keyboard style. */
@Composable
fun SettingRow(item: SettingItem, highlighted: Boolean = false, shape: RoundedCornerShape = RoundedCornerShape(16.dp)) {
    val highlightBorder = if (highlighted) Modifier.border(2.dp, MaterialTheme.colorScheme.primary, shape) else Modifier
    when (item) {
        is HeaderSetting -> Column(Modifier.fillMaxWidth().padding(top = Spacing.lg, bottom = Spacing.xs)) {
            if (item.danger) {
                HorizontalDivider(color = MaterialTheme.colorScheme.error.copy(alpha = 0.35f), modifier = Modifier.padding(bottom = Spacing.sm))
            }
            Text(
                item.title,
                style = MaterialTheme.typography.titleSmallEmphasized,
                color = if (item.danger) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
            )
            item.subtitle?.let {
                Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        is ToggleSetting -> ListItem(
            headlineContent = { Text(item.title) },
            supportingContent = item.subtitle?.let { { Text(it) } },
            trailingContent = { Switch(checked = item.value, onCheckedChange = null, enabled = item.enabled) },
            colors = rowColors(highlighted),
            modifier = Modifier
                .clip(shape)
                .then(highlightBorder)
                .alpha(if (item.enabled) 1f else 0.55f)
                .toggleable(
                    value = item.value,
                    enabled = item.enabled,
                    role = Role.Switch,
                    onValueChange = item.onChange,
                ),
        )
        is ChoiceSetting -> Column(
            Modifier
                .fillMaxWidth()
                .clip(shape)
                .then(highlightBorder)
                .background(
                    if (highlighted) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f)
                    else MaterialTheme.colorScheme.surfaceContainerLow,
                )
                .padding(Spacing.lg),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(item.title, style = MaterialTheme.typography.bodyLarge)
            item.subtitle?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            when {
                item.style == ChoiceStyle.ACCENT -> AccentChips(item)
                item.labels.size <= 4 -> ConnectedSegmentGroup(
                    options = item.labels.mapIndexed { i, label -> SegmentOption(i, label) },
                    selected = item.selected,
                    onSelect = item.onSelect,
                )
                else -> ChoiceDropdown(item)
            }
        }
        is ActionSetting -> ActionRow(item, highlighted, shape)
        is InfoSetting -> ListItem(
            headlineContent = { Text(item.title) },
            supportingContent = item.subtitle?.let { { Text(it) } },
            colors = rowColors(highlighted),
            modifier = Modifier.clip(shape).then(highlightBorder),
        )
        is PanelSetting -> Column(
            Modifier.fillMaxWidth().padding(vertical = Spacing.sm)
                .then(if (highlighted) Modifier.clip(shape).border(2.dp, MaterialTheme.colorScheme.primary, shape).padding(Spacing.sm) else Modifier),
        ) {
            Text(item.title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
            item.subtitle?.let {
                Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(bottom = Spacing.sm))
            }
            item.panel()
        }
    }
}

@Composable
private fun ChoiceDropdown(item: ChoiceSetting) {
    var open by remember { mutableStateOf(false) }
    Box {
        OutlinedButton(shapes = ButtonDefaults.shapes(), onClick = { open = true }) {
            Text(item.selectedLabel); Spacer(Modifier.width(Spacing.sm)); Icon(Icons.Outlined.KeyboardArrowDown, null)
        }
        DropdownMenu(open, { open = false }) {
            item.labels.forEachIndexed { i, l ->
                DropdownMenuItem(
                    text = { Text(l) },
                    onClick = { item.onSelect(i); open = false },
                    leadingIcon = { if (i == item.selected) Icon(Icons.Outlined.Check, null) else Spacer(Modifier.size(Spacing.xl)) },
                )
            }
        }
    }
}

@Composable
private fun ActionRow(item: ActionSetting, highlighted: Boolean = false, shape: RoundedCornerShape = RoundedCornerShape(16.dp)) {
    var confirming by remember { mutableStateOf(false) }
    val highlightBorder = if (highlighted) Modifier.border(2.dp, MaterialTheme.colorScheme.primary, shape) else Modifier
    val canClick = item.enabled && !item.busy
    Column(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .then(highlightBorder)
            .background(
                if (highlighted) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f)
                else MaterialTheme.colorScheme.surfaceContainerLow,
            ),
    ) {
        ListItem(
            headlineContent = { Text(item.title) },
            supportingContent = (item.subtitle ?: item.status)?.let { { Text(it) } },
            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
            modifier = Modifier.seasonalSnowCap(cornerInset = 16.dp, maxHeight = 5.4.dp, seedBias = item.key.hashCode(), catchChance = 0.48f),
            trailingContent = {
                var shed by remember { mutableIntStateOf(0) }
                if (item.destructive) {
                    OutlinedButton(
                        shapes = ButtonDefaults.shapes(),
                        enabled = canClick,
                        onClick = { shed++; confirming = true },
                        modifier = Modifier.seasonalSnowCap(cornerInset = 14.dp, maxHeight = 4.dp, shedVersion = shed, seedBias = item.key.hashCode()),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                    ) {
                        if (item.busy) {
                            CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                            Spacer(Modifier.width(Spacing.sm))
                        }
                        Text(item.button)
                    }
                } else {
                    FilledTonalButton(
                        shapes = ButtonDefaults.shapes(),
                        enabled = canClick,
                        onClick = { shed++; item.run() },
                        modifier = Modifier.seasonalSnowCap(cornerInset = 14.dp, maxHeight = 4.dp, shedVersion = shed, seedBias = item.key.hashCode()),
                    ) {
                        if (item.busy) {
                            CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                            Spacer(Modifier.width(Spacing.sm))
                        }
                        Text(item.button)
                    }
                }
            },
        )
        if (item.busy && item.progress != null) {
            LinearWavyProgressIndicator(
                progress = { item.progress.coerceIn(0f, 1f) },
                modifier = Modifier.fillMaxWidth().padding(horizontal = Spacing.lg).padding(bottom = Spacing.md),
            )
        }
    }
    if (confirming) AlertDialog(
        onDismissRequest = { confirming = false },
        title = { Text("${item.title}?") },
        text = { Text(item.confirm ?: item.subtitle ?: "") },
        confirmButton = {
            Button(
                shapes = ButtonDefaults.shapes(),
                onClick = { confirming = false; item.run() },
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error, contentColor = MaterialTheme.colorScheme.onError),
            ) { Text(item.title) }
        },
        dismissButton = { TextButton(shapes = ButtonDefaults.shapes(), onClick = { confirming = false }) { Text("Cancel") } },
    )
}

/**
 * Pixel-style colour chips: each shows the scheme a seed produces — primary on the top half,
 * secondary bottom-left, tertiary bottom-right — for the current light/dark mode.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AccentChips(item: ChoiceSetting, chip: androidx.compose.ui.unit.Dp = 64.dp) {
    val dark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(Spacing.md),
        verticalArrangement = Arrangement.spacedBy(Spacing.md),
        modifier = Modifier.selectableGroup(),
    ) {
        item.values.forEachIndexed { i, seed ->
            AccentChip(seed, dark, i == item.selected, item.labels[i], chip) { item.onSelect(i) }
        }
    }
}

@Composable
fun AccentChip(seed: Long, dark: Boolean, selected: Boolean, name: String, size: androidx.compose.ui.unit.Dp = 64.dp, onClick: () -> Unit) {
    val scheme = remember(seed, dark) { buildExpressiveColorScheme(seedColor = Color(seed), isDark = dark, isAmoled = false, vibrant = true) }
    val cs = MaterialTheme.colorScheme
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val corner by animateDpAsState(if (selected) 20.dp else size / 2, MaterialTheme.motionScheme.fastSpatialSpec())
    val bg by animateColorAsState(if (selected) cs.secondaryContainer else cs.surfaceContainerHigh, FrontendMotion.effects())
    val shape = RoundedCornerShape(corner)
    val borderMod = when {
        focused -> Modifier.border(3.dp, cs.primary, shape)
        selected -> Modifier.border(2.dp, cs.primary, shape)
        else -> Modifier
    }
    Box(
        Modifier
            .size(size)
            .clip(shape)
            .background(bg)
            .then(borderMod)
            .selectable(
                selected = selected,
                role = Role.RadioButton,
                interactionSource = interaction,
                indication = null,
                onClick = onClick,
            )
            .semantics { contentDescription = name },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.size(size * 0.66f)) {
            val d = Size(this.size.minDimension, this.size.minDimension)
            drawArc(scheme.primary, 180f, 180f, useCenter = true, size = d)
            drawArc(scheme.tertiary, 0f, 90f, useCenter = true, size = d)
            drawArc(scheme.secondary, 90f, 90f, useCenter = true, size = d)
        }
        if (selected) Box(Modifier.align(Alignment.Center).size(size * 0.3f).clip(CircleShape).background(cs.primaryContainer), contentAlignment = Alignment.Center) {
            Icon(Icons.Outlined.Check, null, Modifier.size(size * 0.2f), tint = cs.onPrimaryContainer)
        }
    }
}
