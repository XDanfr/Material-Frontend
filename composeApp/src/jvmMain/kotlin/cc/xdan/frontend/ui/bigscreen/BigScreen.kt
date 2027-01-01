@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package cc.xdan.frontend.ui.bigscreen

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Gamepad
import androidx.compose.material.icons.outlined.Keyboard
import androidx.compose.material.icons.outlined.PowerSettingsNew
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import cc.xdan.frontend.emulators.Launchers
import cc.xdan.frontend.input.ControllerFamily
import cc.xdan.frontend.input.Nav
import cc.xdan.frontend.input.Pad
import cc.xdan.frontend.model.Game
import cc.xdan.frontend.model.Platforms
import cc.xdan.frontend.model.ThemeMode
import cc.xdan.frontend.model.UiMode
import cc.xdan.frontend.ui.brand.BrandArtwork
import cc.xdan.frontend.ui.brand.BrandMark
import cc.xdan.frontend.ui.brand.Wordmark
import cc.xdan.frontend.ui.components.ArtworkSeedEffect
import cc.xdan.frontend.ui.components.HintBar
import cc.xdan.frontend.ui.components.LocalPressPulse
import cc.xdan.frontend.ui.components.PRESS_DELAY_MS
import cc.xdan.frontend.ui.components.focusEmphasis
import cc.xdan.frontend.ui.components.pressBounce
import cc.xdan.frontend.ui.components.rememberImage
import cc.xdan.frontend.ui.library.SurprisePicker
import cc.xdan.frontend.ui.library.SurprisePool
import cc.xdan.frontend.ui.settings.ControllerSettings
import cc.xdan.frontend.ui.theme.FrontendMotion
import cc.xdan.frontend.ui.theme.LocalApp
import cc.xdan.frontend.ui.theme.flex
import cc.xdan.frontend.ui.theme.reactive
import kotlinx.coroutines.delay
import java.time.LocalTime
import java.time.format.DateTimeFormatter

private enum class Tab(val label: String) { HOME("Home"), LIBRARY("Library"), SETTINGS("Settings") }

private const val NAME_ID = "__username"

@Composable
fun BigScreen() {
    val app = LocalApp.current
    val games by app.library.state.collectAsState()
    val family by app.controllers.activeFamily.collectAsState()
    val settings by app.settings.state.collectAsState()

    val shelves = remember(games, settings.collections) { buildShelves(games, settings.collections) }
    val nonEmptyCollections = remember(games, settings.collections) {
        settings.collections.filter { col -> games.any { !it.hidden && it.id in col.gameIds } }
    }
    val visibleGameIds = remember(games) { games.asSequence().filter { !it.hidden }.map { it.id }.toSet() }
    val collectionCounts = remember(nonEmptyCollections, visibleGameIds) {
        nonEmptyCollections.associate { col -> col.id to col.gameIds.count { it in visibleGameIds } }
    }
    var tab by remember { mutableStateOf(Tab.HOME) }
    // Home: row -1 is the spotlight carousel; Up from the top of any tab focuses the tab bar.
    val spotSeed = remember { System.nanoTime() } // Random: new picks each launch, stable while open
    val featured = remember(games, settings.spotlight, settings.spotlightGames, settings.spotlightHidden) {
        featuredGames(games, settings.spotlight, settings.spotlightGames, spotSeed, settings.spotlightHidden)
    }
    var row by remember { mutableIntStateOf(-1) }
    var spotIdx by remember { mutableIntStateOf(0) }
    var barFocus by remember { mutableStateOf(false) }
    var powerFocus by remember { mutableStateOf(false) } // the power button at the end of the tab bar
    if (!barFocus) powerFocus = false
    if (row == -1 && featured.isEmpty()) row = 0
    // Shelves can shrink (a game installed/removed, favourites changed): keep focus on a real tile.
    if (row >= shelves.size) row = if (shelves.isEmpty()) -1 else shelves.lastIndex
    val cols = remember { mutableStateMapOf<Int, Int>() }
    // Library tab state
    val platforms = remember(games, nonEmptyCollections) {
        listOf<String?>(null) +
            games.filter { !it.hidden }.map { it.platformId }.distinct().sortedBy { Platforms.all.indexOfFirst { p -> p.id == it } } +
            nonEmptyCollections.map { "$BIGSCREEN_COLLECTION_PREFIX${it.id}" } +
            listOfNotNull(BIGSCREEN_HIDDEN_KEY.takeIf { games.any { it.hidden } })
    }
    var platformIdx by remember { mutableIntStateOf(0) }
    var gridIdx by remember { mutableIntStateOf(0) }
    if (platformIdx > platforms.lastIndex) { platformIdx = 0; gridIdx = 0 }
    var gridCols by remember { mutableIntStateOf(6) }
    val libGames = remember(games, platformIdx, platforms, nonEmptyCollections) {
        val pid = platforms.getOrNull(platformIdx)
        when {
            pid == BIGSCREEN_HIDDEN_KEY -> games.filter { it.hidden }
            pid != null && pid.startsWith(BIGSCREEN_COLLECTION_PREFIX) -> {
                val colId = pid.removePrefix(BIGSCREEN_COLLECTION_PREFIX)
                val ids = nonEmptyCollections.firstOrNull { it.id == colId }?.gameIds.orEmpty()
                games.filter { !it.hidden && it.id in ids }
            }
            else -> games.filter { !it.hidden && (pid == null || it.platformId == pid) }
        }.sortedBy { it.sortKey }
    }
    if (gridIdx > libGames.lastIndex) gridIdx = libGames.lastIndex.coerceAtLeast(0)
    val overlays = remember { mutableStateListOf<Overlay>() }
    var lastSurpriseId by remember { mutableStateOf<String?>(null) }
    val currentLibGames by rememberUpdatedState(libGames)
    val currentTab by rememberUpdatedState(tab)

    fun triggerSurpriseMe() {
        val allGames = app.library.value
        val poolGames = if (currentTab == Tab.LIBRARY && currentLibGames.isNotEmpty()) currentLibGames else allGames
        val picked = SurprisePicker.pick(poolGames, SurprisePool.CURRENT, excludeId = lastSurpriseId)
            ?: SurprisePicker.pick(allGames, SurprisePool.CURRENT, excludeId = lastSurpriseId)
        if (picked == null) {
            app.toast("No installed games available to pick")
        } else {
            lastSurpriseId = picked.id
            app.toast("Surprise pick: ${picked.title}")
            overlays += Overlay.Details(picked)
        }
    }

    val focused: Game? = when (tab) {
        Tab.HOME -> if (row == -1) featured.getOrNull(spotIdx) else shelves.getOrNull(row)?.games?.let { it.getOrNull((cols[row] ?: 0).coerceIn(0, (it.size - 1).coerceAtLeast(0))) }
        Tab.LIBRARY -> libGames.getOrNull(gridIdx)
        Tab.SETTINGS -> null
    }
    ArtworkSeedEffect(focused)

    val menuItems = remember(settings) {
        listOf(
            "Library view" to { app.mode.value = UiMode.LIST; app.fullscreen.value = false },
            "XMB view" to { app.mode.value = UiMode.XMB },
            "Rescan library" to { app.rescan() },
            "Fetch missing artwork" to { app.scraper.scrape(app.library.value) },
            "Theme: ${settings.themeMode.name.lowercase()}" to {
                app.updateSettings { it.copy(themeMode = ThemeMode.entries[(it.themeMode.ordinal + 1) % ThemeMode.entries.size]) }
            },
            "Confirm button: ${if (settings.nintendoConfirm) "right (Nintendo)" else "bottom"}" to { app.updateSettings { it.copy(nintendoConfirm = !it.nintendoConfirm) } },
            "Toggle fullscreen" to { app.fullscreen.value = !app.fullscreen.value },
            "Surprise me!" to { triggerSurpriseMe() },
        )
    }

    // Settings → Your name opens the on-screen keyboard (reusing rename, keyed by a placeholder id).
    val wantsName by app.nameEntry.collectAsState()
    LaunchedEffect(wantsName) {
        if (wantsName) { app.nameEntry.value = false; overlays += Overlay.Rename(Game(NAME_ID, settings.userName, "", path = "")) }
    }
    val currentFocused by rememberUpdatedState(focused)
    val libNow by rememberUpdatedState(libGames)
    val shelvesNow by rememberUpdatedState(shelves)
    val featuredNow by rememberUpdatedState(featured)
    val platformsNow by rememberUpdatedState(platforms)
    var pressPulse by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) {
        app.controllers.events.collect { e ->
            val top = overlays.lastOrNull()
            // Confirm: bounce the focused control, and let it play before the action changes the screen.
            if (e.nav == Nav.CONFIRM && top != Overlay.Search) { pressPulse++; delay(PRESS_DELAY_MS) }
            when (top) {
                is Overlay.Details -> {
                    val actions = 4
                    when (e.nav) {
                        Nav.LEFT -> overlays[overlays.lastIndex] = top.copy(focus = (top.focus - 1).coerceAtLeast(0))
                        Nav.RIGHT -> overlays[overlays.lastIndex] = top.copy(focus = (top.focus + 1).coerceAtMost(actions - 1))
                        Nav.CONFIRM -> when (top.focus) {
                            0 -> { overlays.clear(); app.play(top.game) }
                            1 -> { app.toggleFavorite(top.game.id); overlays[overlays.lastIndex] = top.copy(game = top.game.copy(favorite = !top.game.favorite)) }
                            2 -> overlays += Overlay.LaunchWith(top.game)
                            3 -> {
                                val g = games.firstOrNull { it.id == top.game.id } ?: top.game
                                overlays += Overlay.Manage(g, pluginActions = app.plugins.actionsFor(g))
                            }
                        }
                        Nav.ALT -> { app.toggleFavorite(top.game.id); overlays[overlays.lastIndex] = top.copy(game = top.game.copy(favorite = !top.game.favorite)) }
                        Nav.BACK -> overlays.removeLast()
                        else -> {}
                    }
                }
                is Overlay.LaunchWith -> {
                    val opts = Launchers.options(top.game, app.settings.value)
                    when (e.nav) {
                        Nav.UP -> overlays[overlays.lastIndex] = top.copy(focus = (top.focus - 1).coerceAtLeast(0))
                        Nav.DOWN -> overlays[overlays.lastIndex] = top.copy(focus = (top.focus + 1).coerceAtMost(opts.lastIndex.coerceAtLeast(0)))
                        Nav.CONFIRM -> opts.getOrNull(top.focus)?.let { (k, _) -> overlays.clear(); app.play(top.game, k) }
                        Nav.BACK -> overlays.removeLast()
                        else -> {}
                    }
                }
                is Overlay.Menu -> when (e.nav) {
                    Nav.UP -> overlays[overlays.lastIndex] = top.copy(focus = (top.focus - 1).coerceAtLeast(0))
                    Nav.DOWN -> overlays[overlays.lastIndex] = top.copy(focus = (top.focus + 1).coerceAtMost(menuItems.lastIndex))
                    Nav.CONFIRM -> {
                        val action = menuItems[top.focus]
                        if (top.focus < 2) {
                            overlays.clear()
                            action.second()
                        } else if (action.first == "Surprise me!") {
                            overlays.clear()
                            action.second()
                        } else {
                            action.second()
                        }
                    }
                    Nav.BACK, Nav.MENU, Nav.GUIDE -> overlays.removeLast()
                    else -> {}
                }
                is Overlay.Manage -> {
                    val n = manageItems(top.game, settings, top.pluginActions).size
                    when (e.nav) {
                        Nav.UP -> overlays[overlays.lastIndex] = top.copy(focus = (top.focus - 1).coerceAtLeast(0), armedRemove = false)
                        Nav.DOWN -> overlays[overlays.lastIndex] = top.copy(focus = (top.focus + 1).coerceAtMost(n - 1), armedRemove = false)
                        Nav.CONFIRM -> manageAction(top, app, overlays)
                        Nav.BACK, Nav.MENU -> overlays.removeLast()
                        else -> {}
                    }
                }
                is Overlay.Rename, Overlay.Search -> { /* handled by their own overlay */ }
                is Overlay.LogoEditor -> {
                    fun upd(o: Overlay.LogoEditor) { overlays[overlays.lastIndex] = o }
                    when (e.nav) {
                        Nav.UP -> upd(top.copy(pin = top.pin.moved(-1, 0)))
                        Nav.DOWN -> upd(top.copy(pin = top.pin.moved(1, 0)))
                        Nav.LEFT -> upd(top.copy(pin = top.pin.moved(0, -1)))
                        Nav.RIGHT -> upd(top.copy(pin = top.pin.moved(0, 1)))
                        Nav.PREV_TAB, Nav.PREV_PAGE -> upd(top.copy(width = (top.width - 0.04f).coerceAtLeast(0.12f)))
                        Nav.NEXT_TAB, Nav.NEXT_PAGE -> upd(top.copy(width = (top.width + 0.04f).coerceAtMost(0.9f)))
                        Nav.CONFIRM -> { app.setLogo(top.game.id, top.pin, top.width); closeLogoEditor(overlays, top.game.copy(logoPin = top.pin, logoWidth = top.width)) }
                        Nav.ALT -> { app.setLogo(top.game.id, null, null); closeLogoEditor(overlays, top.game.copy(logoPin = null, logoWidth = null)) }
                        Nav.BACK -> overlays.removeLast()
                        else -> {}
                    }
                }
                is Overlay.Power -> {
                    val n = if (top.confirming != null) 2 else app.powerOptions().size
                    when (e.nav) {
                        Nav.UP -> overlays[overlays.lastIndex] = top.copy(focus = (top.focus - 1).coerceAtLeast(0))
                        Nav.DOWN -> overlays[overlays.lastIndex] = top.copy(focus = (top.focus + 1).coerceAtMost(n - 1))
                        Nav.CONFIRM -> powerAction(top, top.focus, app, overlays)
                        Nav.BACK -> if (top.confirming != null) overlays[overlays.lastIndex] = Overlay.Power() else overlays.removeLast()
                        else -> {}
                    }
                }
                is Overlay.ConfirmSpotlight -> when (e.nav) {
                    Nav.UP, Nav.DOWN -> overlays[overlays.lastIndex] = top.copy(focus = 1 - top.focus)
                    Nav.CONFIRM -> {
                        if (top.focus == 0) app.toggleSpotlight(top.game.id)
                        overlays.removeLast()
                        overlays.lastOrNull()?.let { if (it is Overlay.Manage) overlays.removeLast() }
                    }
                    Nav.BACK -> overlays.removeLast()
                    else -> {}
                }
                null -> if (barFocus) when (e.nav) {
                    Nav.LEFT -> if (powerFocus) powerFocus = false else tab = Tab.entries[(tab.ordinal + Tab.entries.size - 1) % Tab.entries.size]
                    Nav.RIGHT -> if (tab == Tab.entries.last()) powerFocus = true else tab = Tab.entries[tab.ordinal + 1]
                    Nav.PREV_TAB -> { powerFocus = false; tab = Tab.entries[(tab.ordinal + Tab.entries.size - 1) % Tab.entries.size] }
                    Nav.NEXT_TAB -> { powerFocus = false; tab = Tab.entries[(tab.ordinal + 1) % Tab.entries.size] }
                    Nav.CONFIRM -> if (powerFocus) overlays += Overlay.Power() else barFocus = false
                    Nav.DOWN, Nav.BACK -> barFocus = false
                    Nav.MENU, Nav.GUIDE -> overlays += Overlay.Menu()
                    Nav.SEARCH -> overlays += Overlay.Search
                    else -> {}
                } else when (e.nav) {
                    Nav.PREV_TAB -> if (tab != Tab.SETTINGS) tab = Tab.entries[(tab.ordinal + Tab.entries.size - 1) % Tab.entries.size]
                    Nav.NEXT_TAB -> if (tab != Tab.SETTINGS) tab = Tab.entries[(tab.ordinal + 1) % Tab.entries.size]
                    Nav.MENU, Nav.GUIDE -> overlays += Overlay.Menu()
                    Nav.SEARCH -> overlays += Overlay.Search
                    Nav.BACK -> if (tab != Tab.HOME) tab = Tab.HOME
                    Nav.CONFIRM -> if (tab != Tab.SETTINGS) currentFocused?.let { overlays += Overlay.Details(it) }
                    Nav.ALT -> if (tab != Tab.SETTINGS) currentFocused?.let { app.toggleFavorite(it.id) }
                    else -> if (tab == Tab.SETTINGS) { /* ControllerSettings handles its own navigation */ } else if (tab == Tab.HOME) {
                        val top0 = if (featuredNow.isEmpty()) 0 else -1
                        if (row == -1) when (e.nav) {
                            Nav.UP -> barFocus = true
                            Nav.DOWN -> if (shelvesNow.isNotEmpty()) row = 0
                            Nav.LEFT -> spotIdx = (spotIdx - 1).coerceAtLeast(0)
                            Nav.RIGHT -> spotIdx = (spotIdx + 1).coerceAtMost(featuredNow.lastIndex)
                            else -> {}
                        } else when (e.nav) {
                            Nav.UP -> if (row == top0) barFocus = true else row = (row - 1).coerceAtLeast(top0)
                            Nav.DOWN -> row = (row + 1).coerceAtMost((shelvesNow.size - 1).coerceAtLeast(0))
                            Nav.LEFT -> cols[row] = ((cols[row] ?: 0) - 1).coerceAtLeast(0)
                            Nav.RIGHT -> cols[row] = ((cols[row] ?: 0) + 1).coerceAtMost((shelvesNow.getOrNull(row)?.games?.size ?: 1) - 1)
                            Nav.PREV_PAGE -> cols[row] = 0
                            Nav.NEXT_PAGE -> cols[row] = (shelvesNow.getOrNull(row)?.games?.size ?: 1) - 1
                            else -> {}
                        }
                    } else {
                        when (e.nav) {
                            Nav.LEFT -> gridIdx = (gridIdx - 1).coerceAtLeast(0)
                            Nav.RIGHT -> gridIdx = (gridIdx + 1).coerceAtMost(libNow.lastIndex.coerceAtLeast(0))
                            Nav.UP -> if (gridIdx < gridCols) barFocus = true else gridIdx = (gridIdx - gridCols).coerceAtLeast(0)
                            Nav.DOWN -> gridIdx = (gridIdx + gridCols).coerceAtMost(libNow.lastIndex.coerceAtLeast(0))
                            Nav.PREV_PAGE -> { platformIdx = (platformIdx - 1 + platformsNow.size) % platformsNow.size; gridIdx = 0 }
                            Nav.NEXT_PAGE -> { platformIdx = (platformIdx + 1) % platformsNow.size; gridIdx = 0 }
                            else -> {}
                        }
                    }
                }
            }
        }
    }

    CompositionLocalProvider(LocalPressPulse provides pressPulse) {
        Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface)) {
            Backdrop(focused)
            Column(Modifier.fillMaxSize()) {
                TopBar(tab, family, barFocus && !powerFocus, powerFocus, onPower = { overlays += Overlay.Power() }) { tab = it; barFocus = false }
                val motion = MaterialTheme.motionScheme
                AnimatedContent(
                    tab,
                    Modifier.weight(1f),
                    transitionSpec = {
                        (fadeIn(motion.defaultEffectsSpec()) + slideInHorizontally(motion.defaultSpatialSpec()) { it / 10 * (if (targetState > initialState) 1 else -1) })
                            .togetherWith(fadeOut(motion.fastEffectsSpec()))
                    },
                ) { t ->
                    when (t) {
                        Tab.HOME -> HomeTab(
                            shelves, row, cols, focused, featured, spotIdx, !barFocus,
                            onSpot = { i -> if (row == -1 && spotIdx == i) overlays += Overlay.Details(featured[i]) else { row = -1; spotIdx = i } },
                            onClick = { r, c ->
                                if (row == r && (cols[r] ?: 0) == c) shelves[r].games.getOrNull(c)?.let { overlays += Overlay.Details(it) }
                                else { row = r; cols[r] = c }
                            },
                            onSurpriseMe = { triggerSurpriseMe() },
                        )
                        Tab.SETTINGS -> ControllerSettings(
                            UiMode.BIGSCREEN,
                            active = overlays.isEmpty() && !barFocus,
                            modifier = Modifier.fillMaxSize().padding(horizontal = 48.dp),
                            onExitTop = { barFocus = true },
                        )
                        Tab.LIBRARY -> LibraryTab(
                            platforms, platformIdx, libGames, gridIdx, !barFocus,
                            onCols = { gridCols = it },
                            onClick = { i -> if (gridIdx == i) overlays += Overlay.Details(libGames[i]) else gridIdx = i },
                            collections = nonEmptyCollections,
                            collectionCounts = collectionCounts,
                            onSelectFilterIdx = { idx -> platformIdx = idx; gridIdx = 0 },
                        )
                    }
                }
            }

            if (settings.bigScreenHints) {
                HintBar(
                    when (overlays.lastOrNull()) {
                        is Overlay.Details -> listOf(Pad.SOUTH to "Select", Pad.WEST to "Favourite", Pad.EAST to "Back")
                        is Overlay.Manage -> listOf(Pad.SOUTH to "Select", Pad.EAST to "Back")
                        is Overlay.Rename -> listOf(Pad.SOUTH to "Type", Pad.WEST to "Delete", Pad.START to "Save", Pad.EAST to "Cancel")
                        is Overlay.LogoEditor -> listOf(Pad.LEFT to "Move", Pad.LB to "", Pad.RB to "Size", Pad.SOUTH to "Save", Pad.WEST to "Reset to default", Pad.EAST to "Cancel")
                        is Overlay.Menu, is Overlay.LaunchWith, is Overlay.ConfirmSpotlight, is Overlay.Power -> listOf(Pad.SOUTH to "Select", Pad.EAST to "Close")
                        Overlay.Search -> listOf(Pad.SOUTH to "Select", Pad.WEST to "Delete", Pad.START to "Results", Pad.EAST to "Back")
                        null -> if (powerFocus) listOf(Pad.SOUTH to "Power options", Pad.LEFT to "Tabs")
                        else if (barFocus) listOf(Pad.LEFT to "Switch tab", Pad.DOWN to "Back to content")
                        else if (tab == Tab.SETTINGS) listOf(Pad.SOUTH to "Change", Pad.LEFT to "Value", Pad.LB to "", Pad.RB to "Section", Pad.EAST to "Home")
                        else listOf(Pad.SOUTH to "Details", Pad.WEST to "Favourite", Pad.NORTH to "Search", Pad.LB to "", Pad.RB to "Tabs", Pad.START to "Menu")
                    }.map { (p, l) -> (if (settings.nintendoConfirm && p == Pad.SOUTH) Pad.EAST else if (settings.nintendoConfirm && p == Pad.EAST) Pad.SOUTH else p) to l },
                    family,
                    Modifier.align(Alignment.BottomCenter).padding(bottom = 24.dp),
                )
            }

            // Overlays
            overlays.forEach { o ->
                when (o) {
                    is Overlay.Details -> DetailsOverlay(
                        games.firstOrNull { it.id == o.game.id } ?: o.game,
                        o.focus,
                        onAction = { i -> overlays[overlays.indexOf(o)] = o.copy(focus = i) },
                        onBack = { overlays.remove(o) },
                        onPlay = { overlays.clear(); app.play(o.game) },
                        onLaunchWith = { overlays += Overlay.LaunchWith(o.game) },
                        onMore = {
                            val g = games.firstOrNull { it.id == o.game.id } ?: o.game
                            overlays += Overlay.Manage(g, pluginActions = app.plugins.actionsFor(g))
                        },
                    )
                    is Overlay.LaunchWith -> LaunchWithOverlay(o.game, o.focus) { k -> overlays.clear(); app.play(o.game, k) }
                    is Overlay.Menu -> MenuOverlay(menuItems.map { it.first }, o.focus) { i -> overlays.clear(); menuItems[i].second() }
                    is Overlay.Manage -> MenuOverlay(
                        manageItems(o.game, settings, o.pluginActions).map { if (it == "Remove from library" && o.armedRemove) "Press again to remove" else it },
                        o.focus,
                        title = o.game.title,
                    ) { i ->
                        overlays[overlays.indexOf(o)] = o.copy(focus = i)
                        manageAction(o.copy(focus = i), app, overlays)
                    }
                    is Overlay.ConfirmSpotlight -> MenuOverlay(listOf("Add anyway", "Cancel"), o.focus, title = o.message) { i ->
                        if (i == 0) app.toggleSpotlight(o.game.id)
                        overlays.remove(o)
                        overlays.lastOrNull()?.let { if (it is Overlay.Manage) overlays.remove(it) }
                    }
                    is Overlay.Power -> MenuOverlay(
                        if (o.confirming != null) listOf(o.confirming.label, "Cancel") else app.powerOptions().map { it.label },
                        o.focus,
                        title = o.confirming?.confirm ?: "Power",
                    ) { i -> powerAction(o, i, app, overlays) }
                    is Overlay.LogoEditor -> LogoEditorOverlay(
                        o, family, settings.nintendoConfirm,
                        onSave = { app.setLogo(o.game.id, o.pin, o.width); closeLogoEditor(overlays, o.game.copy(logoPin = o.pin, logoWidth = o.width)) },
                        onReset = { app.setLogo(o.game.id, null, null); closeLogoEditor(overlays, o.game.copy(logoPin = null, logoWidth = null)) },
                        onCancel = { overlays.remove(o) },
                    )
                    is Overlay.Rename -> RenameOverlay(o.game, onDone = { t ->
                        if (t == null) { /* cancelled */ }
                        else if (o.game.id == NAME_ID) app.updateSettings { it.copy(userName = t.trim().take(32)) }
                        else if (t.isNotBlank()) app.rename(o.game.id, t.trim())
                        overlays.remove(o)
                    })
                    Overlay.Search -> SearchOverlay(games.filter { !it.hidden }, onClose = { overlays.remove(Overlay.Search) }) { g ->
                        overlays.remove(Overlay.Search)
                        overlays += Overlay.Details(g)
                    }
                }
            }
        }
    }
}

private val TopBarPillShape = RoundedCornerShape(50)

@Composable
private fun Backdrop(game: Game?) {
    val cs = MaterialTheme.colorScheme
    val surface = cs.surface
    val primary = cs.primary
    val tertiary = cs.tertiary
    val vScrim = remember(surface) {
        Brush.verticalGradient(0f to surface.copy(alpha = 0.28f), 0.55f to surface.copy(alpha = 0.85f), 1f to surface)
    }
    val hScrim = remember(surface) {
        Brush.horizontalGradient(0f to surface.copy(alpha = 0.85f), 0.6f to Color.Transparent)
    }
    Crossfade(game?.assets?.hero ?: game?.assets?.screenshot ?: game?.assets?.cover, animationSpec = FrontendMotion.effects()) { path ->
        val img by rememberImage(path, 1600)
        Box(
            Modifier.fillMaxSize().drawBehind {
                drawRect(surface)
                // Hearth-parity dual ambient radial focus bloom (zero extra layout nodes)
                drawRect(
                    brush = Brush.radialGradient(
                        0f to primary.copy(alpha = 0.28f),
                        0.55f to primary.copy(alpha = 0.10f),
                        1f to Color.Transparent,
                        center = Offset(size.width * 0.24f, size.height * 0.14f),
                        radius = size.maxDimension * 0.72f,
                    ),
                )
                drawRect(
                    brush = Brush.radialGradient(
                        0f to tertiary.copy(alpha = 0.18f),
                        0.65f to tertiary.copy(alpha = 0.05f),
                        1f to Color.Transparent,
                        center = Offset(size.width * 0.84f, size.height * 0.12f),
                        radius = size.maxDimension * 0.56f,
                    ),
                )
            },
        ) {
            img?.let {
                Image(
                    it,
                    null,
                    Modifier.fillMaxSize().alpha(0.54f).let { m -> if (path == game?.assets?.cover) m.blur(40.dp) else m },
                    contentScale = ContentScale.Crop,
                )
            }
            Box(
                Modifier.fillMaxSize().drawBehind {
                    drawRect(vScrim)
                    drawRect(hScrim)
                },
            )
        }
    }
}

@Composable
private fun TopBar(tab: Tab, family: ControllerFamily, barFocus: Boolean, powerFocus: Boolean, onPower: () -> Unit, onTab: (Tab) -> Unit) {
    val app = LocalApp.current
    val pads by app.controllers.controllers.collectAsState()
    val time by produceState(LocalTime.now()) { while (true) { value = LocalTime.now(); delay(1000) } }
    Row(Modifier.fillMaxWidth().padding(horizontal = 48.dp, vertical = 24.dp), verticalAlignment = Alignment.CenterVertically) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            BrandMark(Modifier.size(64.dp))
            BrandArtwork(Wordmark.TEXT, Modifier.height(26.dp).padding(end = 16.dp))
            Tab.entries.forEach { t ->
                val sel = t == tab
                val bg by animateFloatAsState(if (sel) 1f else 0f, FrontendMotion.effects())
                Text(
                    t.label,
                    Modifier.pressBounce(LocalPressPulse.current, sel && barFocus)
                        .focusEmphasis(sel && barFocus, 50.dp, 50.dp, 1.06f)
                        .clip(TopBarPillShape)
                        .background(MaterialTheme.colorScheme.secondaryContainer.copy(alpha = bg))
                        .clickable { onTab(t) }
                        .padding(horizontal = 20.dp, vertical = 10.dp),
                    // Selected tab widens and rounds; others sit condensed.
                    style = MaterialTheme.typography.titleLarge.flex { copy(wdth = 92f) }.reactive(sel) { copy(wght = 760f, wdth = 114f, rond = 100f) },
                    color = if (sel) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Spacer(Modifier.weight(1f))
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
            if (pads.isEmpty()) Icon(Icons.Outlined.Keyboard, "Keyboard", tint = MaterialTheme.colorScheme.onSurfaceVariant)
            pads.forEach { p ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.Gamepad, p.typeLabel, tint = MaterialTheme.colorScheme.primary)
                    p.battery?.let { Text(" $it%", style = MaterialTheme.typography.labelMedium) }
                }
            }
            if (LocalApp.current.settings.state.collectAsState().value.bigScreenClock) {
                Text(
                    time.format(DateTimeFormatter.ofPattern("HH:mm")),
                    style = MaterialTheme.typography.titleLarge.flex { copy(wdth = 76f, wght = 560f, rond = 60f) }.copy(fontFeatureSettings = "tnum"),
                )
            }
            Box(
                Modifier.size(48.dp).pressBounce(LocalPressPulse.current, powerFocus)
                    .focusEmphasis(powerFocus, 24.dp, 24.dp, 1.1f)
                    .clip(CircleShape)
                    .background(if (powerFocus) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent)
                    .clickable(onClick = onPower),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Outlined.PowerSettingsNew, "Power", tint = if (powerFocus) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
