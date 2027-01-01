@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package cc.xdan.frontend.ui.library

import androidx.compose.material3.NavigationDrawerItem
import cc.xdan.frontend.ui.components.seasonalSnowCap
import cc.xdan.frontend.ui.theme.reactive
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.HelpOutline
import androidx.compose.material.icons.automirrored.outlined.ViewList
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Favorite
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.ImageSearch
import androidx.compose.material.icons.outlined.Insights
import androidx.compose.material.icons.outlined.NewReleases
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Tag
import androidx.compose.material.icons.outlined.Tv
import androidx.compose.material.icons.outlined.ViewCarousel
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingToolbarDefaults
import androidx.compose.material3.HorizontalFloatingToolbar
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.key.utf16CodePoint
import androidx.compose.ui.input.pointer.PointerKeyboardModifiers
import androidx.compose.ui.input.pointer.isCtrlPressed as ptrCtrl
import androidx.compose.ui.input.pointer.isMetaPressed as ptrMeta
import androidx.compose.ui.input.pointer.isShiftPressed as ptrShift
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import cc.xdan.frontend.data.HostOs
import cc.xdan.frontend.model.CustomCollection
import cc.xdan.frontend.model.Game
import cc.xdan.frontend.model.GameKind
import cc.xdan.frontend.model.LibraryStatsCalculator
import cc.xdan.frontend.model.LibraryView
import cc.xdan.frontend.model.UiMode
import cc.xdan.frontend.ui.brand.BrandArtwork
import cc.xdan.frontend.ui.brand.BrandLoader
import cc.xdan.frontend.ui.brand.CartridgeLoader
import cc.xdan.frontend.ui.brand.Wordmark
import cc.xdan.frontend.ui.components.AmbientArtworkBackdrop
import cc.xdan.frontend.ui.components.ArtworkSeedEffect
import cc.xdan.frontend.ui.components.ConnectedSegmentGroup
import cc.xdan.frontend.ui.components.SegmentOption
import cc.xdan.frontend.ui.components.ShortcutsOverlay
import cc.xdan.frontend.ui.components.platformIcon
import cc.xdan.frontend.ui.settings.SettingsScreen
import cc.xdan.frontend.ui.settings.SettingsSection
import cc.xdan.frontend.ui.theme.FrontendEmphasizedType
import cc.xdan.frontend.ui.theme.FrontendMotion
import cc.xdan.frontend.ui.theme.LocalApp
import cc.xdan.frontend.ui.theme.LocalMotionFeel

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun LibraryScreen() {
    val app = LocalApp.current
    val games by app.library.state.collectAsState()
    val settings by app.settings.state.collectAsState()
    val scrape by app.scraper.progress.collectAsState()
    val scan by app.scan.collectAsState()
    val feel = LocalMotionFeel.current

    var collection by remember { mutableStateOf<Collection>(Collection.All) }
    var showStats by remember { mutableStateOf(false) }
    var quickFilter by remember { mutableStateOf(QuickFilter.ALL) }
    var activeTag by remember { mutableStateOf<String?>(null) }
    var activeCollectionId by remember { mutableStateOf<String?>(null) }
    var search by remember { mutableStateOf("") }
    var selectedId by remember { mutableStateOf<String?>(null) }
    val multi = remember { mutableStateListOf<String>() }
    var showSettings by remember { mutableStateOf<SettingsSection?>(null) }
    var showAddPort by remember { mutableStateOf(false) }
    var showPalette by remember { mutableStateOf(false) }
    var showShortcuts by remember { mutableStateOf(false) }
    var showNewCollection by remember { mutableStateOf(false) }
    var editingCollection by remember { mutableStateOf<CustomCollection?>(null) }
    var surprisePickId by remember { mutableStateOf<String?>(null) }
    var surprisePool by remember { mutableStateOf(SurprisePool.CURRENT) }
    val searchFocus = remember { FocusRequester() }

    val activeCustomCollection = remember(settings.collections, activeCollectionId) {
        settings.collections.firstOrNull { it.id == activeCollectionId }
    }
    val visibleGameIds = remember(games) { games.asSequence().filter { !it.hidden }.map { it.id }.toSet() }
    val collectionCounts = remember(settings.collections, visibleGameIds) {
        settings.collections.associate { col -> col.id to col.gameIds.count { it in visibleGameIds } }
    }
    val stats by remember(games) { derivedStateOf { LibraryQuery.stats(games) } }
    val allTags by remember(games) { derivedStateOf { LibraryQuery.tagsIn(games) } }
    val visible by remember(games, collection, search, quickFilter, activeTag, activeCustomCollection, settings.sort, settings.sortDescending) {
        derivedStateOf {
            LibraryQuery.sort(
                LibraryQuery.filter(games, collection, search, quickFilter, activeTag, activeCustomCollection),
                settings.sort,
                settings.sortDescending,
            )
        }
    }
    val selected = games.firstOrNull { it.id == selectedId }
    val surprisePick = games.firstOrNull { it.id == surprisePickId && !it.hidden && it.installed }
    ArtworkSeedEffect(selected)

    fun triggerSurpriseMe(pool: SurprisePool) {
        val picked = SurprisePicker.pick(visible, pool, excludeId = surprisePickId)
            ?: SurprisePicker.pick(games, pool, excludeId = surprisePickId)
        if (picked == null) {
            app.toast("No installed games available to pick")
        } else {
            surprisePickId = picked.id
            selectedId = picked.id
            multi.clear()
            app.toast("Surprise pick: ${picked.title}")
        }
    }

    // Opened from Big Screen / XMB ("edit in Library view").
    val requested by app.openSettings.collectAsState()
    LaunchedEffect(requested) { requested?.let { showSettings = it; app.openSettings.value = null } }
    showSettings?.let { sec -> SettingsScreen(onBack = { showSettings = null }, initial = sec); return }

    val modHint = if (HostOs.current == HostOs.MAC) "⌘K" else "Ctrl+K"

    Box(Modifier.fillMaxSize().onPreviewKeyEvent { e ->
        if (e.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
        val mod = e.isCtrlPressed || e.isMetaPressed
        val typedQuestion = !mod && (e.utf16CodePoint.toChar() == '?' || (e.key == Key.Slash && e.isShiftPressed))
        when {
            mod && e.key == Key.K -> { showPalette = true; true }
            mod && e.key == Key.F -> { searchFocus.requestFocus(); true }
            mod && e.key == Key.Comma -> { showSettings = SettingsSection.APPEARANCE; true }
            e.key == Key.F1 || (typedQuestion && search.isEmpty()) -> { showShortcuts = !showShortcuts; true }
            e.key == Key.Escape && showShortcuts -> { showShortcuts = false; true }
            e.key == Key.Escape && multi.isNotEmpty() -> { multi.clear(); true }
            e.key == Key.Escape && selectedId != null -> { selectedId = null; true }
            else -> false
        }
    }) {
        // Expressive ambient backdrop tinted by the focused game's hero/cover art
        AmbientArtworkBackdrop(game = selected, enabled = settings.ambientBackdrop)

        Row(Modifier.fillMaxSize()) {
            // ---------- Sidebar ----------
            Surface(color = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.94f), modifier = Modifier.width(268.dp).fillMaxHeight()) {
                Column(Modifier.fillMaxSize().padding(12.dp)) {
                    // Brand mark: hover plays the icon cycle.
                    val logoHover = remember { MutableInteractionSource() }
                    val logoHovered by logoHover.collectIsHoveredAsState()
                    Row(
                        Modifier.padding(start = 8.dp, top = 4.dp, bottom = 14.dp).hoverable(logoHover),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        BrandLoader(Modifier.size(52.dp), intervalMillis = 900, running = logoHovered)
                        BrandArtwork(Wordmark.TEXT, Modifier.height(22.dp))
                    }
                    Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        val pickCollection: (Collection) -> Unit = { collection = it; showStats = false }
                        val activeCollection = if (showStats) null else collection
                        Text(
                            "COLLECTIONS",
                            style = FrontendEmphasizedType.eyebrow,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(start = 16.dp, top = 4.dp, bottom = 4.dp),
                        )
                        SidebarItem(Collection.All, Icons.Outlined.Apps, stats.totalGames, activeCollection) { pickCollection(it); activeTag = null }
                        SidebarItem(Collection.Recent, Icons.Outlined.History, games.count { it.lastPlayed != null && !it.hidden }, activeCollection, pickCollection)
                        SidebarItem(Collection.Favorites, Icons.Outlined.Favorite, stats.favoriteCount, activeCollection, pickCollection)
                        SidebarItem(Collection.Unplayed, Icons.Outlined.NewReleases, stats.unplayedCount, activeCollection, pickCollection)
                        val ports = games.count { it.kind == GameKind.PORT && !it.hidden }
                        SidebarItem(Collection.Ports, Icons.Outlined.Build, ports, activeCollection, pickCollection)
                        NavigationDrawerItem(
                            label = { Text("Stats", maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.labelLarge.reactive(showStats) { copy(wght = 700f, rond = 100f) }) },
                            icon = { Icon(Icons.Outlined.Insights, null) },
                            selected = showStats,
                            onClick = { showStats = true },
                            modifier = Modifier.height(46.dp),
                        )

                        if (allTags.isNotEmpty()) {
                            Text(
                                "TAGS",
                                style = FrontendEmphasizedType.eyebrow,
                                color = MaterialTheme.colorScheme.tertiary,
                                modifier = Modifier.padding(start = 16.dp, top = 14.dp, bottom = 4.dp),
                            )
                            allTags.forEach { (tag, count) ->
                                SidebarItem(Collection.OfTag(tag), Icons.Outlined.Tag, count, activeCollection) {
                                    pickCollection(it)
                                    activeTag = null
                                }
                            }
                        }

                        Text(
                            "SYSTEMS",
                            style = FrontendEmphasizedType.eyebrow,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(start = 16.dp, top = 14.dp, bottom = 4.dp),
                        )
                        LibraryQuery.platformsIn(games).forEach { (pid, count) ->
                            SidebarItem(Collection.OfPlatform(pid), platformIcon(pid), count, activeCollection, pickCollection)
                        }
                        if (games.any { it.hidden }) {
                            SidebarItem(Collection.Hidden, Icons.Outlined.VisibilityOff, games.count { it.hidden }, activeCollection, pickCollection)
                        }
                    }

                    // Background work status.
                    AnimatedVisibility(scrape.running || scan.running) {
                        Surface(
                            shape = RoundedCornerShape(22.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                        ) {
                            Column(Modifier.padding(16.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    CartridgeLoader(Modifier.size(28.dp))
                                    Text(
                                        if (scan.running) "Scanning library" else "Fetching artwork ${scrape.done}/${scrape.total}",
                                        style = MaterialTheme.typography.labelLargeEmphasized,
                                    )
                                }
                                Text(
                                    (if (scan.running) scan.current else scrape.current).orEmpty(),
                                    style = MaterialTheme.typography.bodySmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Spacer(Modifier.height(8.dp))
                                if (scan.running) LinearWavyProgressIndicator(Modifier.fillMaxWidth())
                                else LinearWavyProgressIndicator(
                                    progress = { if (scrape.total == 0) 0f else scrape.done / scrape.total.toFloat() },
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                        }
                    }
                }
            }

            // ---------- Main ----------
            Column(Modifier.weight(1f).fillMaxHeight()) {
                // Toolbar
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Column(Modifier.width(200.dp)) {
                        Text(if (showStats) "Library Stats" else collection.label, style = MaterialTheme.typography.headlineSmallEmphasized, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(
                            if (showStats) "${stats.totalGames} titles tracked" else "${visible.size} ${if (visible.size == 1) "game" else "games"}",
                            style = FrontendEmphasizedType.tabularLabel,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    OutlinedTextField(
                        search,
                        { search = it; if (it.isNotEmpty()) showStats = false },
                        Modifier.weight(1f).focusRequester(searchFocus).seasonalSnowCap(cornerInset = 22.dp, maxHeight = 6.dp, seedBias = 5, catchChance = 0.62f),
                        placeholder = { Text("Search title, system, tag…  ·  $modHint", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        leadingIcon = { Icon(Icons.Outlined.Search, null) },
                        trailingIcon = {
                            if (search.isNotEmpty()) {
                                IconButton(shapes = IconButtonDefaults.shapes(), onClick = { search = "" }) {
                                    Icon(Icons.Outlined.Close, "Clear")
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(28.dp),
                    )
                    SortMenu(settings.sort, settings.sortDescending) { o, d -> app.updateSettings { it.copy(sort = o, sortDescending = d) } }
                    // Connected pill Layout toggle (Grid / List)
                    ConnectedSegmentGroup(
                        options = remember {
                            listOf(
                                SegmentOption(LibraryView.GRID, "", Icons.Outlined.GridView),
                                SegmentOption(LibraryView.LIST, "", Icons.AutoMirrored.Outlined.ViewList),
                            )
                        },
                        selected = settings.libraryView,
                        onSelect = { view -> app.updateSettings { it.copy(libraryView = view) } },
                        height = 40.dp,
                        compact = true,
                    )

                    // Connected pill Mode switcher (Library / Big Screen / XMB)
                    ConnectedSegmentGroup(
                        options = remember {
                            listOf(
                                SegmentOption(UiMode.LIST, "Library", Icons.Outlined.Apps),
                                SegmentOption(UiMode.BIGSCREEN, "Big Screen", Icons.Outlined.Tv),
                                SegmentOption(UiMode.XMB, "XMB", Icons.Outlined.ViewCarousel),
                            )
                        },
                        selected = UiMode.LIST,
                        onSelect = { targetMode ->
                            if (targetMode != UiMode.LIST) {
                                app.mode.value = targetMode
                                app.fullscreen.value = true
                            }
                        },
                        height = 40.dp,
                        compact = true,
                    )

                    Tip("Add port / recomp") {
                        IconButton(shapes = IconButtonDefaults.shapes(), onClick = { showAddPort = true }) {
                            Icon(Icons.Outlined.Add, "Add port")
                        }
                    }
                    Tip("Rescan library") {
                        IconButton(shapes = IconButtonDefaults.shapes(), onClick = { app.rescan() }, enabled = !scan.running) {
                            Icon(Icons.Outlined.Refresh, "Rescan")
                        }
                    }
                    Tip("Keyboard & controller shortcuts (? / F1)") {
                        IconButton(shapes = IconButtonDefaults.shapes(), onClick = { showShortcuts = true }) {
                            Icon(Icons.AutoMirrored.Outlined.HelpOutline, "Shortcuts")
                        }
                    }
                    Tip("Settings (Ctrl+,)") {
                        IconButton(shapes = IconButtonDefaults.shapes(), onClick = { showSettings = SettingsSection.APPEARANCE }) {
                            Icon(Icons.Outlined.Settings, "Settings")
                        }
                    }
                }

                val showHeroBanner = !showStats && collection == Collection.All && search.isBlank() && quickFilter == QuickFilter.ALL && activeTag == null && activeCustomCollection == null && stats.totalGames > 0

                // Inline Quick Filter + Custom Collections + Tags bar
                if (!showStats && (games.isNotEmpty() || settings.collections.isNotEmpty())) {
                    QuickFilterBar(
                        activeFilter = quickFilter,
                        onFilterChange = { quickFilter = it },
                        tags = allTags,
                        activeTag = activeTag,
                        onTagChange = { activeTag = it },
                        collections = settings.collections,
                        activeCollectionId = activeCollectionId,
                        collectionCounts = collectionCounts,
                        onCollectionChange = { activeCollectionId = it },
                        onNewCollection = { showNewCollection = true },
                        onEditCollection = { editingCollection = it },
                        onSurpriseMe = if (!showHeroBanner && games.any { it.installed && !it.hidden }) {
                            { triggerSurpriseMe(surprisePool) }
                        } else null,
                        surpriseEnabled = visible.any { it.installed && !it.hidden } || games.any { it.installed && !it.hidden },
                        modifier = Modifier.padding(start = 24.dp, end = 24.dp, bottom = 10.dp),
                    )
                }

                Box(Modifier.weight(1f).fillMaxWidth()) {
                    if (showStats) {
                        LibraryStatsView(
                            games = games,
                            onSelectGame = { selectedId = it.id },
                            onPlayGame = { app.play(it) },
                        )
                    } else if (visible.isEmpty()) {
                        EmptyState(
                            libraryEmpty = games.isEmpty(),
                            searching = search.isNotBlank() || quickFilter != QuickFilter.ALL || activeTag != null || activeCustomCollection != null,
                            onSettings = { showSettings = SettingsSection.LIBRARY },
                            onAddPort = { showAddPort = true },
                        )
                    } else if (settings.libraryView == LibraryView.GRID) {
                        LazyVerticalGrid(
                            GridCells.Adaptive(168.dp),
                            contentPadding = PaddingValues(start = 24.dp, end = 24.dp, top = 4.dp, bottom = 96.dp),
                            horizontalArrangement = Arrangement.spacedBy(20.dp),
                            verticalArrangement = Arrangement.spacedBy(22.dp),
                        ) {
                            if (showHeroBanner) {
                                item(key = "hero-banner", span = { GridItemSpan(maxLineSpan) }, contentType = "hero-banner") {
                                    LibraryHeroBanner(
                                        stats = stats,
                                        onSelect = { selectedId = it.id; multi.clear() },
                                        onPlay = { app.play(it) },
                                        onSurpriseMe = { pool -> triggerSurpriseMe(pool) },
                                        surprisePick = surprisePick,
                                        surprisePool = surprisePool,
                                        onSurprisePoolChange = { surprisePool = it },
                                        onDismissSurprise = { surprisePickId = null },
                                    )
                                }
                            }
                            items(visible, key = { it.id }, contentType = { "game-card" }) { g ->
                                GameCard(
                                    g,
                                    selected = g.id == selectedId || g.id in multi,
                                    onClick = { mods -> handleSelect(g, mods, visible, multi, selectedId) { selectedId = it } },
                                    onDoubleClick = { app.play(g) },
                                    modifier = Modifier.animateItem(),
                                )
                            }
                        }
                    } else {
                        GameTable(
                            visible,
                            selectedId,
                            multi,
                            onSelect = { g, mods -> handleSelect(g, mods, visible, multi, selectedId) { selectedId = it } },
                            onPlay = { app.play(it) },
                            header = if (showHeroBanner) {
                                {
                                    LibraryHeroBanner(
                                        stats = stats,
                                        onSelect = { selectedId = it.id; multi.clear() },
                                        onPlay = { app.play(it) },
                                        onSurpriseMe = { pool -> triggerSurpriseMe(pool) },
                                        surprisePick = surprisePick,
                                        surprisePool = surprisePool,
                                        onSurprisePoolChange = { surprisePool = it },
                                        onDismissSurprise = { surprisePickId = null },
                                    )
                                }
                            } else null,
                        )
                    }

                    // Multi-select floating toolbar
                    androidx.compose.animation.AnimatedVisibility(
                        multi.isNotEmpty(),
                        Modifier.align(Alignment.BottomCenter).padding(bottom = 24.dp),
                        enter = slideInVertically(FrontendMotion.spatial(feel)) { it } + fadeIn(FrontendMotion.effects()),
                        exit = slideOutVertically(FrontendMotion.fastSpatial(feel)) { it } + fadeOut(FrontendMotion.exit()),
                    ) {
                        HorizontalFloatingToolbar(expanded = true, colors = FloatingToolbarDefaults.vibrantFloatingToolbarColors()) {
                            Text("${multi.size} selected", Modifier.padding(horizontal = 12.dp), style = FrontendEmphasizedType.tabularLabel)
                            IconButton(shapes = IconButtonDefaults.shapes(), onClick = { multi.forEach { app.toggleFavorite(it) } }) {
                                Icon(Icons.Outlined.FavoriteBorder, "Favourite")
                            }
                            IconButton(shapes = IconButtonDefaults.shapes(), onClick = { app.scraper.scrape(games.filter { it.id in multi }, force = true) }) {
                                Icon(Icons.Outlined.ImageSearch, "Re-scrape")
                            }
                            IconButton(shapes = IconButtonDefaults.shapes(), onClick = { app.setHidden(multi.toSet(), collection != Collection.Hidden); multi.clear() }) {
                                Icon(Icons.Outlined.VisibilityOff, "Hide")
                            }
                            IconButton(shapes = IconButtonDefaults.shapes(), onClick = { app.removeGames(multi.toSet()); multi.clear() }) {
                                Icon(Icons.Outlined.Delete, "Remove")
                            }
                            IconButton(shapes = IconButtonDefaults.shapes(), onClick = { multi.clear() }) {
                                Icon(Icons.Outlined.Close, "Clear selection")
                            }
                        }
                    }
                }
            }

            // ---------- Details ----------
            AnimatedVisibility(
                selected != null,
                enter = slideInHorizontally(FrontendMotion.spatial(feel)) { it / 2 } + fadeIn(FrontendMotion.effects()),
                exit = slideOutHorizontally(FrontendMotion.fastSpatial(feel)) { it / 2 } + fadeOut(FrontendMotion.exit()),
            ) {
                val g = selected ?: return@AnimatedVisibility
                DetailPane(g, onClose = { selectedId = null }, modifier = Modifier.width(440.dp).fillMaxHeight())
            }
        }
    }

    if (showAddPort) AddPortDialog(onDismiss = { showAddPort = false }) { g -> showAddPort = false; selectedId = g.id; collection = Collection.Ports }
    if (showPalette) CommandPalette(games.filter { !it.hidden }, onDismiss = { showPalette = false }) { g, play -> showPalette = false; selectedId = g.id; if (play) app.play(g) }
    if (showShortcuts) ShortcutsOverlay(onDismiss = { showShortcuts = false })
    if (showNewCollection) {
        CollectionDialog(
            onDismiss = { showNewCollection = false },
            onSave = { name, colorArgb, iconName ->
                val created = app.createCollection(name, colorArgb, iconName)
                showNewCollection = false
                if (created != null) {
                    activeCollectionId = created.id
                    app.toast("Created collection “${created.name}”")
                }
            },
        )
    }
    editingCollection?.let { target ->
        CollectionDialog(
            existing = target,
            onDismiss = { editingCollection = null },
            onSave = { name, _, _ ->
                app.renameCollection(target.id, name)
                editingCollection = null
                app.toast("Renamed collection to “$name”")
            },
            onDelete = {
                app.deleteCollection(target.id)
                if (activeCollectionId == target.id) activeCollectionId = null
                editingCollection = null
                app.toast("Deleted collection “${target.name}”")
            },
        )
    }
}

private fun handleSelect(
    g: Game,
    mods: PointerKeyboardModifiers?,
    visible: List<Game>,
    multi: MutableList<String>,
    current: String?,
    setSelected: (String?) -> Unit,
) {
    val ctrl = mods?.let { it.ptrCtrl || it.ptrMeta } == true
    val shift = mods?.ptrShift == true
    when {
        ctrl -> {
            if (g.id in multi) multi.remove(g.id) else multi.add(g.id)
            current?.let { if (it !in multi) multi.add(it) }
        }
        shift && current != null -> {
            val a = visible.indexOfFirst { it.id == current }
            val b = visible.indexOf(g)
            if (a >= 0 && b >= 0) {
                multi.clear()
                multi.addAll(visible.subList(minOf(a, b), maxOf(a, b) + 1).map { it.id })
            }
        }
        else -> {
            multi.clear()
            setSelected(g.id)
        }
    }
}
